//
//  AIManager.swift
//  SpendCraftiOS
//
//  AI Yönetim Sistemi - Groq API
//

import Foundation

private struct GroqErrorEnvelope: Decodable {
    let error: GroqErrorPayload?
}

private struct GroqErrorPayload: Decodable {
    let message: String?
    let type: String?
    let code: String?
}

enum AdviceType: String, CaseIterable, Identifiable {
    case spendingAnalysis = "ai.expense.analysis"
    case budgetOptimization = "ai.budget.optimization"
    case savingsAdvice = "ai.savings.suggestions"
    
    var id: String { self.rawValue }
    
    var icon: String {
        switch self {
        case .spendingAnalysis: return "chart.pie.fill"
        case .budgetOptimization: return "chart.line.uptrend.xyaxis"
        case .savingsAdvice: return "banknote.fill"
        }
    }
    
    var description: String {
        switch self {
        case .spendingAnalysis:
            return NSLocalizedString("ai.expense.analysis.description", comment: "Analyzes your spending habits in detail based on categories")
        case .budgetOptimization:
            return NSLocalizedString("ai.budget.optimization.description", comment: "Provides suggestions to optimize your income-expense balance")
        case .savingsAdvice:
            return NSLocalizedString("ai.savings.suggestions.description", comment: "Offers practical suggestions to save more")
        }
    }
}

class AIManager: ObservableObject {
    @Published var isLoading = false
    @Published var currentAdvice: String?
    @Published var errorMessage: String?
    
    /// Groq anahtarı Firebase Remote Config'ten gelir; koda gömülü değildir.
    /// Konsolda `groq_api_key` boşsa nil döner ve istek hiç yapılmaz.
    private var apiKey: String? { AIRemoteConfig.shared.groqApiKey }
    private let apiURL = "https://api.groq.com/openai/v1/chat/completions"
    
    // MARK: - User Profiling Data
    
    private func getUserProfilingData() -> [String: String]? {
        let isCompleted = UserDefaults.standard.bool(forKey: "userProfilingCompleted")
        guard isCompleted else { return nil }
        
        var profileData: [String: String] = [:]
        let keys = ["income_frequency", "spending_habit", "savings_goal", "biggest_expense", 
                    "budget_management", "financial_goal", "debt_status"]
        
        for key in keys {
            if let value = UserDefaults.standard.string(forKey: "profiling_\(key)") {
                profileData[key] = value
            }
        }
        
        return profileData.isEmpty ? nil : profileData
    }
    
    private func buildProfilingContext() -> String? {
        guard let profileData = getUserProfilingData() else { return nil }
        
        let isEnglish = LanguageHelper.shared.getCurrentLanguage() == "en"
        
        var context = isEnglish ? "\n\nUser Profile:" : "\n\nKullanıcı Profili:"
        
        if let incomeFreq = profileData["income_frequency"] {
            context += isEnglish ? "\n- Income Frequency: \(incomeFreq)" : "\n- Gelir Sıklığı: \(incomeFreq)"
        }
        if let spendingHabit = profileData["spending_habit"] {
            context += isEnglish ? "\n- Spending Habit: \(spendingHabit)" : "\n- Harcama Alışkanlığı: \(spendingHabit)"
        }
        if let savingsGoal = profileData["savings_goal"] {
            context += isEnglish ? "\n- Savings Goal: \(savingsGoal)" : "\n- Tasarruf Hedefi: \(savingsGoal)"
        }
        if let biggestExpense = profileData["biggest_expense"] {
            context += isEnglish ? "\n- Biggest Expense Area: \(biggestExpense)" : "\n- En Çok Harcama Yapılan Alan: \(biggestExpense)"
        }
        if let budgetMgmt = profileData["budget_management"] {
            context += isEnglish ? "\n- Budget Management Level: \(budgetMgmt)" : "\n- Bütçe Yönetimi Seviyesi: \(budgetMgmt)"
        }
        if let financialGoal = profileData["financial_goal"] {
            context += isEnglish ? "\n- Main Financial Goal: \(financialGoal)" : "\n- Ana Finansal Hedef: \(financialGoal)"
        }
        if let debtStatus = profileData["debt_status"] {
            context += isEnglish ? "\n- Debt Status: \(debtStatus)" : "\n- Borç Durumu: \(debtStatus)"
        }
        
        return context
    }
    
    // MARK: - Generate Advice
    
    func generateAdvice(
        type: AdviceType,
        income: Double,
        expenses: Double,
        categoryBreakdown: [(category: String, amount: Double)]
    ) async {
        await MainActor.run {
            isLoading = true
            errorMessage = nil
        }
        
        let prompt = buildPrompt(
            type: type,
            income: income,
            expenses: expenses,
            categoryBreakdown: categoryBreakdown
        )
        
        do {
            let advice = try await callGroqAPI(prompt: prompt)
            await MainActor.run {
                currentAdvice = advice
                isLoading = false
                // Kullanici sonradan gecmisten tekrar okuyabilsin.
                AIHistoryStore.shared.add(type: type, content: advice)
            }
        } catch {
            await MainActor.run {
                errorMessage = userFriendlyMessage(for: error)
                currentAdvice = nil
                isLoading = false
            }
        }
    }
    
    // MARK: - Build Prompt
    
    private func buildPrompt(
        type: AdviceType,
        income: Double,
        expenses: Double,
        categoryBreakdown: [(category: String, amount: Double)]
    ) -> String {
        let savings = income - expenses
        let isEnglish = LanguageHelper.shared.getCurrentLanguage() == "en"
        let currencySymbol = isEnglish ? "$" : "₺"
        let categoryText = categoryBreakdown.map { "\($0.category): \(currencySymbol)\($0.amount)" }.joined(separator: ", ")
        let profilingContext = buildProfilingContext() ?? ""
        
        switch type {
        case .spendingAnalysis:
            if isEnglish {
                return """
                You are a financial advisor. Analyze the following spending data and provide a detailed analysis in English:
                
                Income: \(currencySymbol)\(income)
                Expenses: \(currencySymbol)\(expenses)
                Savings: \(currencySymbol)\(savings)
                
                Category-based Expenses:
                \(categoryText)\(profilingContext)
                
                Please:
                1. Identify the categories with highest spending
                2. Suggest which categories need attention
                3. Comment on spending balance
                4. Provide personalized recommendations based on user profile if available
                5. Write concisely, bullet points (maximum 200 words)
                """
            } else {
                return """
                Sen bir finansal danışmansın. Aşağıdaki harcama verilerini analiz et ve Türkçe olarak detaylı bir analiz sun:
                
                Gelir: \(currencySymbol)\(income)
                Gider: \(currencySymbol)\(expenses)
                Tasarruf: \(currencySymbol)\(savings)
                
                Kategori Bazlı Harcamalar:
                \(categoryText)\(profilingContext)
                
                Lütfen:
                1. En çok harcama yapılan kategorileri belirt
                2. Hangi kategorilerde dikkat edilmeli
                3. Harcama dengesi hakkında yorum yap
                4. Kullanıcı profili varsa ona göre özel öneriler ver
                5. Kısa ve öz, madde madde yaz (maksimum 200 kelime)
                """
            }
            
        case .budgetOptimization:
            if isEnglish {
                return """
                You are a budget expert. Analyze the following financial situation and provide budget optimization recommendations in English:
                
                Monthly Income: \(currencySymbol)\(income)
                Monthly Expenses: \(currencySymbol)\(expenses)
                Net Balance: \(currencySymbol)\(savings)
                
                Category Distribution:
                \(categoryText)\(profilingContext)
                
                Please:
                1. Evaluate income-expense balance
                2. Suggest which categories can reduce budget
                3. Recommend savings target
                4. Provide customized recommendations based on user's financial goals and situation
                5. Provide 3-4 actionable recommendations (maximum 200 words)
                """
            } else {
                return """
                Sen bir bütçe uzmanısın. Aşağıdaki finansal durumu incele ve Türkçe olarak bütçe optimizasyon önerileri sun:
                
                Aylık Gelir: \(currencySymbol)\(income)
                Aylık Gider: \(currencySymbol)\(expenses)
                Net Bakiye: \(currencySymbol)\(savings)
                
                Kategori Dağılımı:
                \(categoryText)\(profilingContext)
                
                Lütfen:
                1. Gelir-gider dengesini değerlendir
                2. Hangi kategorilerde bütçe azaltılabilir
                3. Tasarruf hedefi öner
                4. Kullanıcının finansal hedef ve durumuna göre özelleştirilmiş öneriler ver
                5. Uygulanabilir 3-4 öneri sun (maksimum 200 kelime)
                """
            }
            
        case .savingsAdvice:
            if isEnglish {
                return """
                You are a savings consultant. Based on the following financial situation, provide practical savings advice in English:
                
                Income: \(currencySymbol)\(income)
                Expenses: \(currencySymbol)\(expenses)
                Current Savings: \(currencySymbol)\(savings)
                
                Expense Categories:
                \(categoryText)\(profilingContext)
                
                Please:
                1. Short-term savings techniques
                2. Practical recommendations for daily life
                3. Which categories can be reduced
                4. Consider user's savings goals and debt status
                5. Bullet points, practical recommendations (maximum 200 words)
                """
            } else {
                return """
                Sen bir tasarruf danışmanısın. Aşağıdaki finansal duruma göre Türkçe olarak pratik tasarruf önerileri sun:
                
                Gelir: \(currencySymbol)\(income)
                Gider: \(currencySymbol)\(expenses)
                Mevcut Tasarruf: \(currencySymbol)\(savings)
                
                Harcama Kategorileri:
                \(categoryText)\(profilingContext)
                
                Lütfen:
                1. Kısa vadeli tasarruf teknikleri
                2. Günlük hayatta uygulanabilir öneriler
                3. Hangi kategorilerde kesinti yapılabilir
                4. Kullanıcının tasarruf hedefi ve borç durumunu göz önünde bulundur
                5. Madde madde, pratik öneriler (maksimum 200 kelime)
                """
            }
        }
    }
    
    // MARK: - Groq API Call
    
    private func callGroqAPI(prompt: String) async throws -> String {
        guard let url = URL(string: apiURL) else {
            throw AIError.serviceTemporarilyUnavailable
        }

        // AI uzaktan kapatildiysa veya anahtar tanimli degilse bosuna istek atma.
        guard AIRemoteConfig.shared.isAiEnabled else {
            throw AIError.serviceTemporarilyUnavailable
        }
        guard let apiKey, !apiKey.isEmpty else {
            print("⚠️ Groq anahtari yok. Firebase > Remote Config > groq_api_key dolu mu?")
            throw AIError.serviceTemporarilyUnavailable
        }

        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("Bearer \(apiKey)", forHTTPHeaderField: "Authorization")
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        
        let model = AIRemoteConfig.shared.aiModel
        var body: [String: Any] = [
            "model": model,
            "messages": [
                [
                    "role": "user",
                    "content": prompt
                ]
            ],
            "temperature": 0.7,
            // gpt-oss gibi muhakeme modellerinde düşünme token'ları da bu limite dahil;
            // düşük tutulursa cevap boş döner.
            "max_completion_tokens": 2000
        ]
        if model.hasPrefix("openai/gpt-oss") {
            body["reasoning_effort"] = "low"
            body["include_reasoning"] = false
        }
        
        request.httpBody = try JSONSerialization.data(withJSONObject: body)
        
        let (data, response): (Data, URLResponse)
        do {
            (data, response) = try await URLSession.shared.data(for: request)
        } catch is URLError {
            throw AIError.networkUnavailable
        } catch {
            throw AIError.serviceTemporarilyUnavailable
        }
        
        guard let httpResponse = response as? HTTPURLResponse else {
            throw AIError.serviceTemporarilyUnavailable
        }
        
        guard httpResponse.statusCode == 200 else {
            print("⚠️ Groq isteği başarısız: HTTP \(httpResponse.statusCode) \(String(data: data.prefix(200), encoding: .utf8) ?? "")")
            throw mapAPIError(statusCode: httpResponse.statusCode, data: data)
        }
        
        let json = try JSONSerialization.jsonObject(with: data) as? [String: Any]
        guard let choices = json?["choices"] as? [[String: Any]],
              let firstChoice = choices.first,
              let message = firstChoice["message"] as? [String: Any],
              let content = message["content"] as? String,
              !content.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            print("⚠️ Groq boş/beklenmeyen cevap döndü (model=\(model))")
            throw AIError.serviceTemporarilyUnavailable
        }
        
        return content.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private func mapAPIError(statusCode: Int, data: Data) -> AIError {
        let payload = parseAPIErrorPayload(from: data)
        let errorType = payload?.type?.lowercased() ?? ""
        let errorCode = payload?.code?.lowercased() ?? ""
        let errorMessage = payload?.message?.lowercased() ?? ""
        let isQuotaIssue = errorType.contains("rate_limit") ||
            errorType.contains("quota") ||
            errorCode.contains("quota") ||
            errorMessage.contains("quota") ||
            errorMessage.contains("rate limit") ||
            errorMessage.contains("insufficient_quota")

        if statusCode == 401 || statusCode == 403 || statusCode == 429 || statusCode >= 500 || isQuotaIssue {
            return .serviceTemporarilyUnavailable
        }

        return .serviceTemporarilyUnavailable
    }

    private func parseAPIErrorPayload(from data: Data) -> GroqErrorPayload? {
        guard let envelope = try? JSONDecoder().decode(GroqErrorEnvelope.self, from: data) else {
            return nil
        }

        return envelope.error
    }

    private func userFriendlyMessage(for error: Error) -> String {
        if let aiError = error as? AIError {
            return aiError.localizedDescription
        }

        if error is URLError {
            return AIError.networkUnavailable.localizedDescription
        }

        return AIError.serviceTemporarilyUnavailable.localizedDescription
    }
}

// MARK: - AI Error

enum AIError: LocalizedError {
    case serviceTemporarilyUnavailable
    case networkUnavailable
    
    var errorDescription: String? {
        switch self {
        case .serviceTemporarilyUnavailable:
            return NSLocalizedString("ai.error.temporarily.unavailable", comment: "AI temporarily unavailable")
        case .networkUnavailable:
            return NSLocalizedString("ai.error.network", comment: "AI network error")
        }
    }
}
