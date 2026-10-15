package com.alperen.spendcraft.feature.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Geçmişte alınmış tek bir AI önerisi.
 *
 * [adviceTypeName] `AdviceType` sabitinin adı; başlık gösterilirken oradan
 * çözülür, böylece kullanıcı dili değiştirdiğinde geçmiş de doğru dilde görünür.
 */
data class AIHistoryItem(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val adviceTypeName: String,
    val content: String
) {
    val adviceType: AdviceType?
        get() = runCatching { AdviceType.valueOf(adviceTypeName) }.getOrNull()
}

/**
 * AI geçmişini cihazda saklar.
 *
 * Neden Room değil: yeni bir tablo, veritabanı sürümünü artırıp migration
 * yazmayı gerektirir. Geçmiş, kaybı kritik olmayan yardımcı bir veri; bunun
 * için şema geçişi riski almaya değmez. iOS tarafı da aynı nedenle JSON dosyası
 * kullanıyor, böylece iki platform aynı davranıyor.
 */
class AIHistoryStore private constructor(context: Context) {

    private val file = File(context.filesDir, FILE_NAME)

    private val _items = MutableStateFlow<List<AIHistoryItem>>(emptyList())
    val items: StateFlow<List<AIHistoryItem>> = _items.asStateFlow()

    init {
        _items.value = read()
    }

    private fun read(): List<AIHistoryItem> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                AIHistoryItem(
                    id = o.getString("id"),
                    timestamp = o.getLong("timestamp"),
                    adviceTypeName = o.getString("adviceTypeName"),
                    content = o.getString("content")
                )
            }
        }.getOrElse { emptyList() }
    }

    private suspend fun persist(items: List<AIHistoryItem>) = withContext(Dispatchers.IO) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("timestamp", item.timestamp)
                    put("adviceTypeName", item.adviceTypeName)
                    put("content", item.content)
                }
            )
        }
        runCatching { file.writeText(array.toString()) }
    }

    /** Yeni bir öneriyi en üste ekler. */
    suspend fun add(type: AdviceType, content: String) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return

        val updated = (listOf(AIHistoryItem(adviceTypeName = type.name, content = trimmed)) + _items.value)
            .take(MAX_ITEMS)
        _items.value = updated
        persist(updated)
    }

    suspend fun delete(id: String) {
        val updated = _items.value.filterNot { it.id == id }
        _items.value = updated
        persist(updated)
    }

    suspend fun deleteAll() {
        _items.value = emptyList()
        persist(emptyList())
    }

    companion object {
        private const val FILE_NAME = "ai_history.json"

        /** Sınırsız büyümesin: en yeni bu kadar kayıt tutulur. */
        private const val MAX_ITEMS = 100

        @Volatile
        private var instance: AIHistoryStore? = null

        fun get(context: Context): AIHistoryStore =
            instance ?: synchronized(this) {
                instance ?: AIHistoryStore(context.applicationContext).also { instance = it }
            }
    }
}
