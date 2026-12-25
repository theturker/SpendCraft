package com.alperen.spendcraft.core.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import org.json.JSONObject
import org.json.JSONArray
import javax.inject.Inject
import javax.inject.Singleton

data class GroqMessage(
    val role: String,
    val content: String
)

data class GroqRequest(
    val messages: List<GroqMessage>,
    val model: String,
    // gpt-oss gibi muhakeme modellerinde düşünme token'ları da bu limite dahil;
    // düşük tutulursa cevap boş döner.
    val max_tokens: Int = 2000,
    val temperature: Double = 0.7
)

sealed class GroqApiException(message: String? = null, cause: Throwable? = null) : Exception(message, cause) {
    class ServiceUnavailable(
        val statusCode: Int? = null,
        val responseBody: String? = null
    ) : GroqApiException(responseBody)

    class NetworkUnavailable(cause: Throwable) : GroqApiException(cause.message, cause)

    class UnknownFailure(cause: Throwable) : GroqApiException(cause.message, cause)
}

@Singleton
class GroqClient @Inject constructor(
    private val remoteConfig: AIRemoteConfig
) {
    
    suspend fun generateAdvice(
        apiKey: String,
        messages: List<GroqMessage>
    ): Result<String> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val formatRules = GroqMessage(role = "system", content = AdviceText.FORMAT_RULES)
            val request = GroqRequest(messages = listOf(formatRules) + messages, model = remoteConfig.aiModel)
            val jsonRequest = buildJsonRequest(request)
            
            val url = URL("https://api.groq.com/openai/v1/chat/completions")
            connection = url.openConnection() as HttpURLConnection
            
            connection.requestMethod = "POST"
            connection.setRequestProperty("Authorization", "Bearer $apiKey")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            
            connection.outputStream.use { outputStream ->
                outputStream.write(jsonRequest.toByteArray())
            }
            
            val responseCode = connection.responseCode
            if (responseCode == 200) {
                val response = connection.inputStream.bufferedReader().readText()
                val content = AdviceText.plain(parseResponse(response))
                if (content.isBlank()) {
                    android.util.Log.w("GroqClient", "Groq boş cevap döndü (model=${request.model}): ${response.take(200)}")
                    Result.failure(GroqApiException.ServiceUnavailable(statusCode = 200, responseBody = response))
                } else {
                    Result.success(content)
                }
            } else {
                val errorBody = connection.errorStream?.bufferedReader()?.use { it.readText() }
                // Kullaniciya gosterilen mesaj bilinctli olarak genel; ama gelistirici
                // sebebi gorebilmeli. 401 (gecersiz anahtar) ile 503 (saglayici
                // arizasi) arasindaki farki loglamadan ayirt etmek mumkun degildi.
                android.util.Log.w(
                    "GroqClient",
                    "Groq isteği başarısız: HTTP $responseCode ${errorBody?.take(200).orEmpty()}"
                )
                Result.failure(mapHttpError(responseCode, errorBody))
            }
        } catch (e: UnknownHostException) {
            Result.failure(GroqApiException.NetworkUnavailable(e))
        } catch (e: SocketTimeoutException) {
            Result.failure(GroqApiException.NetworkUnavailable(e))
        } catch (e: IOException) {
            Result.failure(GroqApiException.NetworkUnavailable(e))
        } catch (e: GroqApiException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(GroqApiException.UnknownFailure(e))
        } finally {
            connection?.disconnect()
        }
    }
    
    suspend fun generateSpendingAdvice(
        categoryBreakdown: Map<String, Long>,
        totalExpense: Long,
        apiKey: String
    ): Result<String> {
        val prompt = buildString {
            appendLine("Harcama analizim:")
            appendLine("Toplam harcama: ${formatCurrency(totalExpense)}")
            appendLine()
            appendLine("Kategori bazında harcamalar:")
            categoryBreakdown.forEach { (category, amount) ->
                val percentage = if (totalExpense > 0) (amount.toFloat() / totalExpense.toFloat() * 100) else 0f
                appendLine("- $category: ${formatCurrency(amount)} (%${"%.1f".format(percentage)})")
            }
            appendLine()
            appendLine("Bu harcama alışkanlıklarım hakkında önerilerin neler?")
        }
        
        val messages = listOf(
            GroqMessage(
                role = "system",
                content = "Sen bir kişisel finans uzmanısın. Türkçe olarak kısa, net ve uygulanabilir finansal öneriler ver."
            ),
            GroqMessage(
                role = "user",
                content = prompt
            )
        )
        
        return generateAdvice(apiKey, messages)
    }
    
    suspend fun generateBudgetAdvice(
        income: Long,
        expenses: Long,
        savings: Long,
        apiKey: String
    ): Result<String> {
        val prompt = buildString {
            appendLine("Finansal durumum:")
            appendLine("Gelir: ${formatCurrency(income)}")
            appendLine("Gider: ${formatCurrency(expenses)}")
            appendLine("Tasarruf: ${formatCurrency(savings)}")
            appendLine()
            appendLine("Bu durumda nasıl daha iyi bütçe yönetimi yapabilirim?")
        }
        
        val messages = listOf(
            GroqMessage(
                role = "system",
                content = "Sen bir kişisel finans uzmanısın. Türkçe olarak kısa, net ve uygulanabilir finansal öneriler ver."
            ),
            GroqMessage(
                role = "user",
                content = prompt
            )
        )
        
        return generateAdvice(apiKey, messages)
    }
    
    private fun buildJsonRequest(request: GroqRequest): String {
        val json = JSONObject()
        json.put("model", request.model)
        json.put("max_completion_tokens", request.max_tokens)
        json.put("temperature", request.temperature)
        if (request.model.startsWith("openai/gpt-oss")) {
            // Varsayılan "medium" muhakeme önerileri gereksiz yavaşlatıyor.
            json.put("reasoning_effort", "low")
            json.put("include_reasoning", false)
        }
        
        val messagesArray = JSONArray()
        request.messages.forEach { message ->
            val messageObj = JSONObject()
            messageObj.put("role", message.role)
            messageObj.put("content", message.content)
            messagesArray.put(messageObj)
        }
        json.put("messages", messagesArray)
        
        return json.toString()
    }
    
    private fun parseResponse(response: String): String {
        return try {
            val json = JSONObject(response)
            val choices = json.getJSONArray("choices")
            if (choices.length() > 0) {
                val firstChoice = choices.getJSONObject(0)
                val message = firstChoice.getJSONObject("message")
                message.getString("content")
            } else {
                ""
            }
        } catch (e: Exception) {
            ""
        }
    }

    private fun mapHttpError(responseCode: Int, errorBody: String?): GroqApiException {
        val normalizedBody = errorBody.orEmpty().lowercase()
        val isQuotaIssue = normalizedBody.contains("quota") ||
            normalizedBody.contains("rate limit") ||
            normalizedBody.contains("rate_limit") ||
            normalizedBody.contains("insufficient_quota")

        return when {
            responseCode == 401 || responseCode == 403 || responseCode == 429 || isQuotaIssue -> {
                GroqApiException.ServiceUnavailable(statusCode = responseCode, responseBody = errorBody)
            }

            responseCode in 500..599 -> {
                GroqApiException.ServiceUnavailable(statusCode = responseCode, responseBody = errorBody)
            }

            else -> {
                GroqApiException.ServiceUnavailable(statusCode = responseCode, responseBody = errorBody)
            }
        }
    }
    
    private fun formatCurrency(amount: Long): String {
        return "₺${"%.2f".format(amount / 100.0)}"
    }
}
