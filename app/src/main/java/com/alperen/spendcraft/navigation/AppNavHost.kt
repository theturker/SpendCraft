package com.alperen.spendcraft.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.alperen.spendcraft.feature.transactions.TransactionsViewModel
import com.alperen.spendcraft.feature.reports.ReportsScreen
import com.alperen.spendcraft.feature.reports.ExportReportScreen
import com.alperen.spendcraft.feature.settings.ui.SettingsScreen
import com.alperen.spendcraft.feature.settings.ui.CategoryManagementScreen
import com.alperen.spendcraft.feature.ai.AISuggestionsScreen
import com.alperen.spendcraft.feature.accounts.AccountsScreen
import com.alperen.spendcraft.feature.recurrence.RecurringListScreen
import com.alperen.spendcraft.feature.recurrence.AddRecurringRuleScreen
import com.alperen.spendcraft.feature.recurrence.RecurringEditorScreen
import com.alperen.spendcraft.feature.sharing.SharingScreen
import com.alperen.spendcraft.feature.notifications.NotificationsScreen
import com.alperen.spendcraft.feature.onboarding.OnboardingScreen
import com.alperen.spendcraft.feature.achievements.AchievementsScreen
import com.alperen.spendcraft.feature.premium.PremiumViewModel
import com.alperen.spendcraft.feature.premium.ui.PaywallScreen
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alperen.spendcraft.core.ui.LocalIsPremium
import kotlinx.coroutines.flow.map

object Routes {
    const val MAIN_TABS = "main_tabs" // iOS-style tab navigation
    const val LIST = "list" // Legacy route - redirects to MAIN_TABS
    const val ADD = "add"
    const val ADD_INCOME = "add_income"
    const val ADD_EXPENSE = "add_expense"
    const val REPORTS = "reports"
    const val EXPORT_REPORT = "export_report"
    const val REPORT_PREVIEW = "report_preview/{uri}"
    const val SETTINGS = "settings"
    const val CATEGORY_MANAGEMENT = "category_management"
    const val BUDGET_MANAGEMENT = "budget_management"
    const val ALL_TRANSACTIONS = "all_transactions"
    const val AI_SUGGESTIONS = "ai_suggestions"
    const val AI_HISTORY = "ai_history"
    // AI_SETTINGS removed - API key is hardcoded
    const val PAYWALL = "paywall"
    const val ACCOUNTS = "accounts"
    const val RECURRING = "recurring"
    const val ADD_RECURRING_RULE = "add_recurring_rule"
    const val EDIT_RECURRING_RULE = "edit_recurring_rule"
    const val SHARING = "sharing"
    const val NOTIFICATIONS = "notifications"
    const val ONBOARDING = "onboarding"
    const val ACHIEVEMENTS = "achievements"
    const val USER_PROFILING = "user_profiling"  // iOS UserProfilingView
    // const val ACCOUNT_INFO = "account_info"  // iOS AccountInfoView
    const val NOTIFICATION_SETTINGS = "notification_settings"  // iOS NotificationSettingsView
    const val CURRENCY_PICKER = "currency_picker"  // iOS CurrencyPickerView
    const val LANGUAGE_PICKER = "language_picker"  // Language Picker
    const val ADD_CATEGORY = "add_category/{isIncome}"  // iOS AddCategoryView
}

@Composable
fun AppNavHost(
    navController: NavHostController = rememberNavController(),
    deepLinkUri: android.net.Uri? = null
) {
    val vm: TransactionsViewModel = hiltViewModel()
    val context = LocalContext.current

    val premiumViewModel: PremiumViewModel = hiltViewModel()
    val isPremium by premiumViewModel.isPremium.collectAsStateWithLifecycle()

    // Abonelik durumunun tek dogruluk kaynagi Google Play. Uygulama her on plana
    // geldiginde yeniden dogrula: abonelik iptal/iade edildiyse ya da baska bir
    // cihazdan alindiysa erisim burada guncellenir.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) premiumViewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    
    // Handle deep links
    LaunchedEffect(deepLinkUri) {
        deepLinkUri?.let { uri ->
            val intent = DeepLinkHandler.handleDeepLink(context, uri)
            intent?.let { deepLinkIntent ->
                when (deepLinkIntent.data?.toString()) {
                    "app://add?type=expense" -> navController.navigate(Routes.ADD_EXPENSE)
                    "app://add?type=income" -> navController.navigate(Routes.ADD_INCOME)
                    "app://add" -> navController.navigate(Routes.ADD)
                    "app://reports" -> navController.navigate(Routes.REPORTS)
                    "app://settings" -> navController.navigate(Routes.SETTINGS)
                    "app://quickadd" -> {
                        // Handle quick add - could show a dialog or navigate to quick add screen
                        navController.navigate(Routes.ADD)
                    }
                }
            }
        }
    }
    
    // Yeni kategori ekranı artık ayrı bir sayfa değil, bulunulan ekranın üstünde açılan
    // bottom sheet. null = kapalı, true/false = gelir/gider tipiyle açık.
    var addCategorySheetIsIncome by remember { mutableStateOf<Boolean?>(null) }

    CompositionLocalProvider(LocalIsPremium provides isPremium) {
    NavHost(navController = navController, startDestination = Routes.MAIN_TABS) {
        // Main Tab Navigation (iOS-style 5 tabs)
        composable(Routes.MAIN_TABS) {
            MainTabNavigation(
                onNavigateToAddTransaction = { isIncome ->
                    when (isIncome) {
                        true -> navController.navigate(Routes.ADD_INCOME)
                        false -> navController.navigate(Routes.ADD_EXPENSE)
                        null -> navController.navigate(Routes.ADD)
                    }
                },
                onNavigateToEditTransaction = { transactionId ->
                    navController.navigate("edit_transaction/$transactionId")
                },
                onNavigateToNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                onNavigateToAchievements = { navController.navigate(Routes.ACHIEVEMENTS) },
                onNavigateToAISettings = { navController.navigate(Routes.AI_SUGGESTIONS) },
                onNavigateToCategoryManagement = { navController.navigate(Routes.CATEGORY_MANAGEMENT) },
                onNavigateToBudgetManagement = { navController.navigate(Routes.BUDGET_MANAGEMENT) },
                onNavigateToAccounts = { navController.navigate(Routes.ACCOUNTS) },
                onNavigateToRecurring = { navController.navigate(Routes.RECURRING) },
                onNavigateToSharing = { navController.navigate(Routes.SHARING) },
                onNavigateToExport = { navController.navigate(Routes.EXPORT_REPORT) },
                onNavigateToUserProfiling = { navController.navigate(Routes.USER_PROFILING) },  // iOS UserProfilingView
                // onNavigateToAccountInfo = { navController.navigate(Routes.ACCOUNT_INFO) },  // iOS AccountInfoView
                onNavigateToNotificationSettings = { navController.navigate(Routes.NOTIFICATION_SETTINGS) },  // iOS NotificationSettingsView
                onNavigateToCurrencyPicker = { navController.navigate(Routes.CURRENCY_PICKER) },  // iOS CurrencyPickerView
                onNavigateToLanguagePicker = { navController.navigate(Routes.LANGUAGE_PICKER) },  // Language Picker
                onNavigateToPaywall = { navController.navigate(Routes.PAYWALL) },
                isPremium = isPremium
            )
        }
        
        // Keep old route for backward compatibility
        composable(Routes.LIST) {
            // Redirect to main tabs
            LaunchedEffect(Unit) {
                navController.navigate(Routes.MAIN_TABS) {
                    popUpTo(Routes.LIST) { inclusive = true }
                }
            }
        }
        composable(Routes.ADD) {
            val categories by vm.categories.collectAsState()
            
            // iOS: Reload categories when returning from AddCategoryView
            // AddTransactionView.swift:265-273
            LaunchedEffect(navController.currentBackStackEntry) {
                vm.loadCategories()
            }
            
            val accounts by vm.accounts.collectAsState()
            
            com.alperen.spendcraft.feature.transactions.ui.IOSAddTransactionScreen(
                categories = categories,
                accounts = accounts.map { com.alperen.spendcraft.data.db.entities.AccountEntity(
                    id = it.id ?: 0, 
                    name = it.name, 
                    type = "CASH", 
                    currency = it.currency,
                    isDefault = it.isDefault,
                    archived = it.archived
                ) },
                initialTransactionType = null,
                onSave = { amountMinor, note, categoryId, accountId, date, isIncome, isRecurring, recurringFrequency ->
                    vm.saveTransaction(amountMinor, note, categoryId, accountId, isIncome, date, isRecurring, recurringFrequency)
                    navController.popBackStack()
                },
                onDismiss = { navController.popBackStack() },
                onNavigateToAddCategory = { isIncome ->
                    // iOS: AddCategoryView(initialType: isIncome ? "income" : "expense")
                    addCategorySheetIsIncome = isIncome
                }
            )
        }
        composable(Routes.ADD_INCOME) {
            val categories by vm.categories.collectAsState()
            val accounts by vm.accounts.collectAsState()
            
            // iOS: Reload categories when returning from AddCategoryView
            LaunchedEffect(navController.currentBackStackEntry) {
                vm.loadCategories()
            }
            
            com.alperen.spendcraft.feature.transactions.ui.IOSAddTransactionScreen(
                categories = categories,
                accounts = accounts.map { com.alperen.spendcraft.data.db.entities.AccountEntity(
                    id = it.id ?: 0, 
                    name = it.name, 
                    type = "CASH", 
                    currency = it.currency,
                    isDefault = it.isDefault,
                    archived = it.archived
                ) },
                initialTransactionType = true,
                onSave = { amountMinor, note, categoryId, accountId, date, isIncome, isRecurring, recurringFrequency ->
                    vm.saveTransaction(amountMinor, note, categoryId, accountId, isIncome, date, isRecurring, recurringFrequency)
                    navController.popBackStack()
                },
                onDismiss = { navController.popBackStack() },
                onNavigateToAddCategory = { isIncome ->
                    // iOS: AddCategoryView(initialType: isIncome ? "income" : "expense")
                    addCategorySheetIsIncome = isIncome
                }
            )
        }
        composable(Routes.ADD_EXPENSE) {
            val categories by vm.categories.collectAsState()
            val accounts by vm.accounts.collectAsState()
            
            // iOS: Reload categories when returning from AddCategoryView
            LaunchedEffect(navController.currentBackStackEntry) {
                vm.loadCategories()
            }
            
            com.alperen.spendcraft.feature.transactions.ui.IOSAddTransactionScreen(
                categories = categories,
                accounts = accounts.map { com.alperen.spendcraft.data.db.entities.AccountEntity(
                    id = it.id ?: 0, 
                    name = it.name, 
                    type = "CASH", 
                    currency = it.currency,
                    isDefault = it.isDefault,
                    archived = it.archived
                ) },
                initialTransactionType = false,
                onSave = { amountMinor, note, categoryId, accountId, date, isIncome, isRecurring, recurringFrequency ->
                    vm.saveTransaction(amountMinor, note, categoryId, accountId, isIncome, date, isRecurring, recurringFrequency)
                    navController.popBackStack()
                },
                onDismiss = { navController.popBackStack() },
                onNavigateToAddCategory = { isIncome ->
                    // iOS: AddCategoryView(initialType: isIncome ? "income" : "expense")
                    addCategorySheetIsIncome = isIncome
                }
            )
        }
        
        // Edit Transaction - iOS: EditTransactionView
        composable("edit_transaction/{transactionId}") { backStackEntry ->
            val transactionId = backStackEntry.arguments?.getString("transactionId")?.toLongOrNull()
            val categories by vm.categories.collectAsState()
            val accounts by vm.accounts.collectAsState()
            val transactions by vm.items.collectAsState()
            
            val transaction = transactions.find { it.id == transactionId }
            
            if (transaction != null) {
                com.alperen.spendcraft.feature.transactions.ui.IOSEditTransactionScreen(
                    transaction = transaction,
                    categories = categories,
                    accounts = accounts.map { com.alperen.spendcraft.data.db.entities.AccountEntity(
                        id = it.id ?: 0, 
                        name = it.name, 
                        type = "CASH", 
                        currency = it.currency,
                        isDefault = it.isDefault,
                        archived = it.archived
                    ) },
                    onSave = { updatedTx ->
                        vm.updateTransaction(updatedTx)
                        navController.popBackStack()
                    },
                    onDelete = {
                        transactionId?.let { vm.deleteTransaction(it) }
                        navController.popBackStack()
                    },
                    onDismiss = { navController.popBackStack() }
                )
            } else {
                // Transaction not found, go back
                LaunchedEffect(Unit) {
                    navController.popBackStack()
                }
            }
        }
        
        composable(Routes.REPORTS) {
            ReportsScreen(
                transactionsFlow = vm.items,
                categoriesFlow = vm.categories,
                onBack = { navController.popBackStack() },
                onExport = { navController.navigate(Routes.EXPORT_REPORT) },
                isPremium = isPremium
            )
        }
        composable(Routes.EXPORT_REPORT) {
            ExportReportScreen(
                transactions = vm.items.collectAsState().value,
                categories = vm.categories.collectAsState().value,
                onNavigateBack = { navController.popBackStack() },
                onExport = { format, dateRange, startDate, endDate ->
                    // TODO: Implement export functionality
                },
                onPreview = { uri ->
                    val encoded = java.net.URLEncoder.encode(uri.toString(), "UTF-8")
                    val route = Routes.REPORT_PREVIEW.replace("{uri}", encoded)
                    navController.navigate(route)
                }
            )
        }
        composable(Routes.REPORT_PREVIEW) { backStackEntry ->
            val uriArg = backStackEntry.arguments?.getString("uri") ?: ""
            com.alperen.spendcraft.feature.reports.ReportPreviewScreen(
                uriString = uriArg,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                categories = vm.categories.collectAsState().value,
                onAddCategory = { name -> 
                    vm.addCategory(name)
                },
                onDeleteCategory = { id -> 
                    vm.removeCategory(id)
                },
                onNavigateToCategories = { 
                    navController.navigate(Routes.CATEGORY_MANAGEMENT) 
                },
                onNavigateToBudgets = { 
                    navController.navigate(Routes.BUDGET_MANAGEMENT) 
                },
                // iOS'ta Premium Debug yok - kaldırıldı
                onNavigateToPremiumDebug = { /* iOS'ta yok */ },
                onNavigateToAISuggestions = {
                    navController.navigate(Routes.AI_SUGGESTIONS)
                },
                onNavigateToAccounts = {
                    navController.navigate(Routes.ACCOUNTS)
                },
                onNavigateToRecurring = {
                    navController.navigate(Routes.RECURRING)
                },
                onNavigateToSharing = {
                    navController.navigate(Routes.SHARING)
                },
                onNavigateToNotifications = {
                    navController.navigate(Routes.NOTIFICATIONS)
                },
                onNavigateToAchievements = {
                    navController.navigate(Routes.ACHIEVEMENTS)
                },
                onBack = { navController.popBackStack() },
                // header bilgileri örnek doldurma
                userName = null,
                userAvatar = null,
                defaultAccountName = vm.accounts.collectAsState().value.firstOrNull()?.name,
                defaultAccountBalance = null,
                onChangeThemeStyle = {},
                isPremium = isPremium,
                // premium ile üst banner ve kilitler
                // (SettingsScreen içinde AdMobBanner zaten isPremium ile devre dışı bırakılıyor)
            )
        }
        composable(Routes.PAYWALL) {
            PaywallScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.CATEGORY_MANAGEMENT) {
            CategoryManagementScreen(
                categories = vm.categories.collectAsState().value,
                onAddCategory = { name -> 
                    vm.addCategory(name)
                },
                onDeleteCategory = { id -> 
                    vm.removeCategory(id)
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.BUDGET_MANAGEMENT) {
            val budgetViewModel: com.alperen.spendcraft.feature.budget.BudgetViewModel = hiltViewModel()
            
            android.util.Log.d("AppNavHost", "Budget Management - isPremium: $isPremium")
            
            com.alperen.spendcraft.feature.budget.ui.BudgetManagementScreen(
                budgets = budgetViewModel.budgets.collectAsState().value,
                categories = budgetViewModel.categories.collectAsState().value,
                spentAmounts = budgetViewModel.spentAmounts.collectAsState().value,
                isPremium = isPremium,
                onAddBudget = { budget -> budgetViewModel.addBudgetWithLimit(budget, isPremium) },
                onUpdateBudget = { budget -> budgetViewModel.updateBudget(budget) },
                onDeleteBudget = { categoryId -> budgetViewModel.deleteBudget(categoryId) },
                onBack = { navController.popBackStack() },
                onNavigateToPaywall = { navController.navigate(Routes.PAYWALL) }
                // onCalculateSpentAmounts artık gerekli değil - otomatik güncelleniyor (iOS pattern)
            )
        }
        composable(Routes.ALL_TRANSACTIONS) {
            com.alperen.spendcraft.feature.transactions.ui.AllTransactionsScreen(
                transactions = vm.items.collectAsState(initial = emptyList()).value,
                categories = vm.categories.collectAsState(initial = emptyList()).value,
                onBack = { navController.popBackStack() },
                onAddCategoryToTransaction = { transactionId, categoryId ->
                    vm.updateTransactionCategory(transactionId, categoryId)
                }
            )
        }
        // iOS'ta Paywall yok - route kaldırıldı
        // composable(Routes.PAYWALL) { ... }
        // composable(Routes.PREMIUM_DEBUG) { ... }
        composable(Routes.AI_SUGGESTIONS) {
            val aiViewModel: com.alperen.spendcraft.feature.ai.AIViewModel = hiltViewModel()
            
            // Get transaction data for AI analysis
            val transactions = vm.items.collectAsState(initial = emptyList()).value
            val categories = vm.categories.collectAsState(initial = emptyList()).value
            
            // Calculate category breakdown
            val categoryBreakdown = transactions
                .filter { it.type == com.alperen.spendcraft.core.model.TransactionType.EXPENSE }
                .groupBy { it.categoryId }
                .mapValues { (categoryId, transactions) ->
                    transactions.sumOf { it.amount.minorUnits }
                }
                .mapKeys { (categoryId, _) ->
                    categories.find { it.id == categoryId }?.name ?: "Bilinmeyen"
                }
            
            val totalExpense = transactions.filter { it.type == com.alperen.spendcraft.core.model.TransactionType.EXPENSE }.sumOf { it.amount.minorUnits }
            val totalIncome = transactions.filter { it.type == com.alperen.spendcraft.core.model.TransactionType.INCOME }.sumOf { it.amount.minorUnits }
            val savings = totalIncome - totalExpense
            
            AISuggestionsScreen(
                aiRepository = aiViewModel.aiRepository,
                transactionCount = transactions.size,
                categoryBreakdown = categoryBreakdown,
                totalExpense = totalExpense,
                income = totalIncome,
                expenses = totalExpense,
                savings = savings,
                isPremium = isPremium,
                onUpgrade = { navController.navigate(Routes.PAYWALL) },
                onNavigateToHistory = { navController.navigate(Routes.AI_HISTORY) },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.AI_HISTORY) {
            com.alperen.spendcraft.feature.ai.AIHistoryScreen(
                onBack = { navController.popBackStack() }
            )
        }
        // AI Settings removed - API key is hardcoded
        composable(Routes.ACCOUNTS) {
            val context = androidx.compose.ui.platform.LocalContext.current
            // ✅ iOS: Use AccountMapper to convert Account → AccountEntity
            val accountsFlow = vm.accounts
                .map { list ->
                    list.map { acc ->
                        com.alperen.spendcraft.data.repository.AccountMapper.toEntity(acc)
                    }
                }
            AccountsScreen(
                accountsFlow = accountsFlow,
                onAddAccount = { name, type, currency ->
                    // iOS: accountsViewModel.addAccount(name: name, type: type, currency: currency)
                    vm.addAccount(name, type, currency)
                },
                onEditAccount = { account -> 
                    // ✅ iOS: Update all fields (name, type, currency)
                    val accountModel = com.alperen.spendcraft.core.model.Account(
                        id = account.id,
                        name = account.name,
                        type = account.type,
                        currency = account.currency,
                        isDefault = account.isDefault,
                        archived = account.archived
                    )
                    vm.updateAccountFull(accountModel)
                },
                onArchiveAccount = { account -> vm.removeAccount(account.id) },
                onSetDefaultAccount = { _ -> /* TODO: implement set default when repo supports */ },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.RECURRING) {
            val recurringViewModel: com.alperen.spendcraft.feature.recurrence.RecurringViewModel = hiltViewModel()

            RecurringListScreen(
                recurringTransactionsFlow = recurringViewModel.recurringTransactions,
                onAddRule = { 
                    // Navigate to add recurring rule screen
                    navController.navigate(Routes.ADD_RECURRING_RULE)
                },
                onEditRule = { transaction ->
                    // Navigate to edit recurring rule screen
                    navController.navigate("${Routes.EDIT_RECURRING_RULE}/${transaction.id}")
                },
                onDeleteRule = { transaction ->
                    // TODO: Implement delete functionality
                },
                isPremium = isPremium,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.ADD_RECURRING_RULE) {
            val recurringViewModel: com.alperen.spendcraft.feature.recurrence.RecurringViewModel = hiltViewModel()
            AddRecurringRuleScreen(
                categories = vm.categories.collectAsState().value,
                onSave = { ruleData ->
                    println("🔍 DEBUG: onSave callback çağrıldı, recurring transaction kaydediliyor")
                    // RecurringViewModel'e kaydet
                    recurringViewModel.addRecurringTransaction(
                        name = ruleData.title,
                        amount = (ruleData.amount * 100).toLong(), // Convert to minor units
                        categoryId = ruleData.categoryId,
                        accountId = 1L, // TODO: Get from accounts or use default
                        type = if (ruleData.type == com.alperen.spendcraft.feature.recurrence.TransactionType.INCOME) 
                            com.alperen.spendcraft.core.model.TransactionType.INCOME 
                        else 
                            com.alperen.spendcraft.core.model.TransactionType.EXPENSE,
                        frequency = when (ruleData.frequency) {
                            com.alperen.spendcraft.feature.recurrence.Frequency.DAILY -> com.alperen.spendcraft.data.db.entities.RecurringFrequency.DAILY
                            com.alperen.spendcraft.feature.recurrence.Frequency.WEEKLY -> com.alperen.spendcraft.data.db.entities.RecurringFrequency.WEEKLY
                            com.alperen.spendcraft.feature.recurrence.Frequency.MONTHLY -> com.alperen.spendcraft.data.db.entities.RecurringFrequency.MONTHLY
                            com.alperen.spendcraft.feature.recurrence.Frequency.YEARLY -> com.alperen.spendcraft.data.db.entities.RecurringFrequency.YEARLY
                        },
                        startDate = ruleData.startDate,
                        endDate = ruleData.endDate,
                        note = ruleData.description
                    )
                    navController.popBackStack()
                },
                onCancel = { navController.popBackStack() },
                viewModel = recurringViewModel
            )
        }
        composable("${Routes.EDIT_RECURRING_RULE}/{ruleId}") { backStackEntry ->
            val ruleId = backStackEntry.arguments?.getString("ruleId")?.toLongOrNull() ?: 0L
            val recurringViewModel: com.alperen.spendcraft.feature.recurrence.RecurringViewModel = hiltViewModel()
            RecurringEditorScreen(
                templateTransaction = null, // TODO: Get transaction from ViewModel
                onSave = { /* TODO: Implement save functionality */ },
                onCancel = { navController.popBackStack() },
                isPremium = isPremium
            )
        }
        composable(Routes.SHARING) {
            val sharingViewModel: com.alperen.spendcraft.feature.sharing.SharingViewModel = hiltViewModel()
            
            SharingScreen(
                membersFlow = kotlinx.coroutines.flow.flowOf(emptyList()),
                onInviteMember = { /* TODO: Implement */ },
                onUpdateRole = { _, _ -> /* TODO: Implement */ },
                onRemoveMember = { /* TODO: Implement */ },
                isPremium = isPremium,
                onUpgrade = { navController.navigate(Routes.PAYWALL) },
                onBack = { navController.popBackStack() }
            )
        }
        // Dashboard route removed
        composable(Routes.NOTIFICATIONS) {
            val notificationsViewModel: com.alperen.spendcraft.feature.notifications.NotificationsViewModel = hiltViewModel()
            NotificationsScreen(
                onBack = { navController.popBackStack() },
                viewModel = notificationsViewModel
            )
        }
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onFinish = { navController.popBackStack() }
            )
        }
        composable(Routes.ACHIEVEMENTS) {
            val achievementsViewModel: com.alperen.spendcraft.feature.achievements.AchievementsViewModel = hiltViewModel()
            AchievementsScreen(
                onBack = { navController.popBackStack() },
                viewModel = achievementsViewModel
            )
        }
        
        // iOS UserProfilingView - Ana sayfadan açılır
        composable(Routes.USER_PROFILING) {
            val ctx = LocalContext.current
            com.alperen.spendcraft.feature.ai.UserProfilingScreen(
                onComplete = {
                    // iOS: @AppStorage("userProfilingCompleted") = true
                    val prefs = ctx.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
                    prefs.edit().putBoolean("profilingCompleted", true).apply()
                    navController.popBackStack()
                },
                onDismiss = { navController.popBackStack() }
            )
        }
        
        // iOS AccountInfoView - Settings'den açılır
        // composable(Routes.ACCOUNT_INFO) {
        //     com.alperen.spendcraft.feature.settings.ui.AccountInfoScreen(
        //         onBack = { navController.popBackStack() }
        //     )
        // }
        
        // iOS NotificationSettingsView - Settings > Bildirim Ayarları
        composable(Routes.NOTIFICATION_SETTINGS) {
            com.alperen.spendcraft.feature.settings.ui.NotificationSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        
        // iOS CurrencyPickerView - Settings > Para Birimi
        composable(Routes.CURRENCY_PICKER) {
            com.alperen.spendcraft.feature.settings.ui.CurrencyPickerScreen(
                onBack = { navController.popBackStack() }
            )
        }
        
        // Language Picker - Settings > Dil
        composable(Routes.LANGUAGE_PICKER) {
            com.alperen.spendcraft.feature.settings.ui.LanguagePickerScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }

    addCategorySheetIsIncome?.let { isIncome ->
        com.alperen.spendcraft.core.ui.AddCategorySheet(
            initialIsIncome = isIncome,
            onSave = { name, icon, color, isIncomeType ->
                vm.addCategory(name, icon, color, isIncomeType)
                addCategorySheetIsIncome = null
            },
            onDismiss = { addCategorySheetIsIncome = null }
        )
    }
    } // CompositionLocalProvider
}



