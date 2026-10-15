package com.alperen.spendcraft.feature.ai

import com.alperen.spendcraft.core.ui.CollapsingLargeTitle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alperen.spendcraft.core.ui.*
import com.alperen.spendcraft.data.repository.AIRepository
import kotlinx.coroutines.launch
import android.app.Activity
import android.content.Context
import kotlinx.coroutines.delay

private const val MINIMUM_AI_TRANSACTION_COUNT = 5

private fun resolveAiErrorMessage(context: Context, throwable: Throwable?): String {
    return when ((throwable as? AIRepository.UserFacingException)?.reason) {
        AIRepository.UserFacingException.Reason.NETWORK_UNAVAILABLE -> {
            context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_error_network)
        }

        AIRepository.UserFacingException.Reason.TEMPORARILY_UNAVAILABLE -> {
            context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_error_temporarily_unavailable)
        }

        null -> throwable?.message
            ?: context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_error_temporarily_unavailable)
    }
}

/**
 * iOS AISuggestionsView'in birebir Android karşılığı
 * 
 * Özellikler:
 * - Gradient background
 * - Sparkles icon (gradient renkli)
 * - Advice type selection (card based)
 * - Financial stats cards (4 tane)
 * - AI advice display
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AISuggestionsScreen(
    aiRepository: AIRepository,
    onNavigateToHistory: () -> Unit = {},
    transactionCount: Int,
    categoryBreakdown: Map<String, Long>,
    totalExpense: Long,
    income: Long,
    expenses: Long,
    savings: Long,
    isPremium: Boolean = false, // iOS'ta premium yok, her zaman false
    onUpgrade: () -> Unit = {}, // iOS'ta kullanılmıyor
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    var isLoading by remember { mutableStateOf(false) }
    var currentAdvice by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedAdviceType by remember { mutableStateOf<AdviceType?>(null) }
    val coroutineScope = rememberCoroutineScope()
    var weeklyQuota by remember { mutableStateOf(2) }
    var usedThisWeek by remember { mutableStateOf(0) }
    var showMinimumDataDialog by remember { mutableStateOf(false) }
    val hasMinimumData = transactionCount >= MINIMUM_AI_TRANSACTION_COUNT
    val minimumDataHint = context.getString(
        com.alperen.spendcraft.feature.ai.R.string.ai_minimum_entries_hint,
        MINIMUM_AI_TRANSACTION_COUNT,
        transactionCount
    )
    
    LaunchedEffect(Unit) {
        aiRepository.getUsageInfo().collect { info ->
            weeklyQuota = info.weeklyQuota
            usedThisWeek = info.usedThisWeek
        }
    }
    
    // iOS'taki interstitial ad entegrasyonu
    // iosApp/SpendCraftiOS/AISuggestionsView.swift:290-298
    val interstitialManager = rememberInterstitialAdLoader(isPremium = isPremium)
    
    // Ekran açıldıktan 5 saniye sonra interstitial ad göster - iOS ile birebir aynı
    LaunchedEffect(isPremium, hasMinimumData) {
        if (!isPremium && hasMinimumData) {
            android.util.Log.d("AISuggestionsScreen", "🎯 Attempting to show interstitial ad in 5 seconds...")
            delay(5000L) // iOS: .now() + 5.0
            
            val activity = context as? Activity
            if (activity != null) {
                android.util.Log.d("AISuggestionsScreen", "🚀 Showing interstitial ad now...")
                interstitialManager.showInterstitialAd(
                    activity = activity,
                    isPremium = isPremium,
                    onAdClosed = {
                        android.util.Log.d("AISuggestionsScreen", "✅ Interstitial ad closed, loading new ad")
                    }
                )
            } else {
                android.util.Log.e("AISuggestionsScreen", "❌ Could not get activity for interstitial ad")
            }
        } else {
            android.util.Log.d("AISuggestionsScreen", "⚠️ Interstitial ad skipped for premium user or insufficient data")
        }
    }
    
    // Scroll behavior ekleyerek iOS gibi collapsible davranış sağlıyoruz
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState()
    )
    
    
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            Box {
                LargeTopAppBar(
                    title = { Spacer(modifier = Modifier) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(id = com.alperen.spendcraft.core.ui.R.drawable.ic_chevron_left),
                            contentDescription = context.getString(com.alperen.spendcraft.feature.ai.R.string.back)
                        )
                    }
                },
                // Gecmis AI onerileri
                actions = {
                    IconButton(onClick = onNavigateToHistory) {
                        Icon(
                            painter = painterResource(id = com.alperen.spendcraft.core.ui.R.drawable.ic_history_vector),
                            contentDescription = context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_history_title)
                        )
                    }
                },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.largeTopAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    )
                )
                
                CollapsingLargeTitle(
                    title = androidx.compose.ui.platform.LocalContext.current.getString(com.alperen.spendcraft.feature.ai.R.string.ai_suggestions_title),
                    collapsedFraction = { scrollBehavior.state.collapsedFraction },
                    modifier = Modifier.matchParentSize()
                )
            }
        }
    ) { paddingValues ->
        // iOS-style gradient background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            IOSColors.Purple.copy(alpha = 0.1f),
                            IOSColors.Blue.copy(alpha = 0.1f)
                        )
                    )
                )
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Header with Sparkles Icon
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Gradient Sparkles Icon
                        Icon(
                            painter = painterResource(id = com.alperen.spendcraft.core.ui.R.drawable.ic_sparkles),
                            contentDescription = null,
                            modifier = Modifier.size(60.dp),
                            tint = IOSColors.Purple
                        )
                        
                        Text(
                            text = context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_financial_advisor),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        
                        Text(
                            text = context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                
                // Advice Type Selection - iOS Card Style
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_select_advice_type),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        
                        AdviceType.values().forEach { adviceType ->
                            IOSAdviceTypeCard(
                                adviceType = adviceType,
                                isSelected = selectedAdviceType == adviceType,
                                onClick = { selectedAdviceType = adviceType }
                            )
                        }
                    }
                }

                if (!hasMinimumData) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            color = IOSColors.Blue.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = com.alperen.spendcraft.core.ui.R.drawable.ic_sparkles),
                                    contentDescription = null,
                                    tint = IOSColors.Blue,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = minimumDataHint,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            
                // Generate Button - iOS Style
                item {
                    Button(
                        onClick = {
                            if (!hasMinimumData) {
                                showMinimumDataDialog = true
                                return@Button
                            }

                            if (selectedAdviceType != null) {
                                isLoading = true
                                errorMessage = null
                                currentAdvice = null
                                
                                coroutineScope.launch {
                                    try {
                                        val result = when (selectedAdviceType) {
                                            AdviceType.SPENDING_ANALYSIS -> {
                                                aiRepository.generateSpendingAdvice(categoryBreakdown, totalExpense)
                                            }
                                            AdviceType.BUDGET_OPTIMIZATION -> {
                                                aiRepository.generateBudgetAdvice(income, expenses, savings)
                                            }
                                            AdviceType.SAVINGS_ADVICE -> {
                                                aiRepository.generateAdvice("Tasarruf yapmak için bana öneriler ver. Gelirim: ${income/100} TL, Giderim: ${expenses/100} TL, Tasarrufum: ${savings/100} TL")
                                            }
                                            null -> return@launch
                                        }
                                        
                                        if (result.isSuccess) {
                                            currentAdvice = result.getOrNull()
                                            errorMessage = null
                                            // Kullanici sonradan gecmisten tekrar okuyabilsin.
                                            selectedAdviceType?.let { type ->
                                                currentAdvice?.let { advice ->
                                                    AIHistoryStore.get(context).add(type, advice)
                                                }
                                            }
                                        } else {
                                            errorMessage = resolveAiErrorMessage(context, result.exceptionOrNull())
                                            currentAdvice = null
                                        }
                                    } catch (e: Exception) {
                                        errorMessage = resolveAiErrorMessage(context, e)
                                        currentAdvice = null
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            }
                        },
                        enabled = selectedAdviceType != null && !isLoading && (isPremium || (weeklyQuota - usedThisWeek) > 0),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedAdviceType == null) Color.Gray else IOSColors.Blue,
                            disabledContainerColor = Color.Gray
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = com.alperen.spendcraft.core.ui.R.drawable.ic_sparkles),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isLoading) context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_generating) else context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_get_advice),
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            
                // AI Advice Display - iOS Style
                currentAdvice?.let { advice ->
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            tonalElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(id = com.alperen.spendcraft.core.ui.R.drawable.ic_lightbulb_fill),
                                        contentDescription = null,
                                        tint = IOSColors.Yellow,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_advice_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                
                                Text(
                                    text = advice,
                                    style = MaterialTheme.typography.bodyLarge,
                                    lineHeight = 24.sp
                                )
                            }
                        }
                    }
                }
                
                // Error Message
                errorMessage?.let { error ->
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            color = IOSColors.Red.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = IOSColors.Red
                                )
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = IOSColors.Red
                                )
                            }
                        }
                    }
                }
                
                // Financial Stats Cards - iOS Style (4 cards in 2x2 grid)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_financial_summary),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        
                        // First Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FinancialStatCard(
                                title = context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_income),
                                value = "₺${income / 100}",
                                icon = com.alperen.spendcraft.core.ui.R.drawable.ic_arrow_down_circle_fill,
                                color = IOSColors.Green,
                                modifier = Modifier.weight(1f)
                            )
                            
                            FinancialStatCard(
                                title = context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_expense),
                                value = "₺${expenses / 100}",
                                icon = com.alperen.spendcraft.core.ui.R.drawable.ic_arrow_up_circle_fill,
                                color = IOSColors.Red,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        
                        // Second Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FinancialStatCard(
                                title = context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_balance),
                                value = "₺${(income - expenses) / 100}",
                                icon = com.alperen.spendcraft.core.ui.R.drawable.ic_banknote,
                                color = IOSColors.Blue,
                                modifier = Modifier.weight(1f)
                            )
                            
                            FinancialStatCard(
                                title = context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_categories),
                                value = "${categoryBreakdown.size}",
                                icon = com.alperen.spendcraft.core.ui.R.drawable.ic_folder_fill,
                                color = IOSColors.Orange,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMinimumDataDialog) {
        AlertDialog(
            onDismissRequest = { showMinimumDataDialog = false },
            icon = {
                Icon(
                    painter = painterResource(id = com.alperen.spendcraft.core.ui.R.drawable.ic_sparkles),
                    contentDescription = null,
                    tint = IOSColors.Blue
                )
            },
            title = {
                Text(
                    text = context.getString(com.alperen.spendcraft.feature.ai.R.string.ai_minimum_entries_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = context.getString(
                        com.alperen.spendcraft.feature.ai.R.string.ai_minimum_entries_message,
                        MINIMUM_AI_TRANSACTION_COUNT
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { showMinimumDataDialog = false }) {
                    Text(text = context.getString(android.R.string.ok))
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }
}

// iOS-style Advice Type Card
@Composable
private fun IOSAdviceTypeCard(
    adviceType: AdviceType,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val gradientColors = when (adviceType) {
        AdviceType.SPENDING_ANALYSIS -> listOf(IOSColors.Blue, IOSColors.Purple)
        AdviceType.BUDGET_OPTIMIZATION -> listOf(IOSColors.Green, IOSColors.Blue)
        AdviceType.SAVINGS_ADVICE -> listOf(IOSColors.Purple, IOSColors.Pink)
    }
    
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = if (isSelected) 4.dp else 1.dp,
        shadowElevation = if (isSelected) 8.dp else 0.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon Circle with Gradient
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) {
                            Brush.linearGradient(colors = gradientColors)
                        } else {
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.Gray.copy(alpha = 0.2f),
                                    Color.Gray.copy(alpha = 0.2f)
                                )
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(
                        id = when (adviceType) {
                            AdviceType.SPENDING_ANALYSIS -> com.alperen.spendcraft.core.ui.R.drawable.ic_chart_bar_fill
                            AdviceType.BUDGET_OPTIMIZATION -> com.alperen.spendcraft.core.ui.R.drawable.ic_pie_chart_vector
                            AdviceType.SAVINGS_ADVICE -> com.alperen.spendcraft.core.ui.R.drawable.ic_banknote
                        }
                    ),
                    contentDescription = null,
                    tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            // Text Content
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = context.getString(adviceType.titleResId),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                
                Text(
                    text = context.getString(adviceType.descriptionResId),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            
            // Checkmark
            if (isSelected) {
                Icon(
                    painter = painterResource(id = com.alperen.spendcraft.core.ui.R.drawable.ic_checkmark_circle_fill),
                    contentDescription = null,
                    tint = IOSColors.Blue,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

// iOS-style Financial Stat Card
@Composable
private fun FinancialStatCard(
    title: String,
    value: String,
    icon: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(28.dp)
            )
            
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

enum class AdviceType(
    val titleResId: Int,
    val descriptionResId: Int
) {
    SPENDING_ANALYSIS(
        com.alperen.spendcraft.feature.ai.R.string.ai_advice_type_spending_analysis,
        com.alperen.spendcraft.feature.ai.R.string.ai_advice_type_spending_analysis_desc
    ),
    BUDGET_OPTIMIZATION(
        com.alperen.spendcraft.feature.ai.R.string.ai_advice_type_budget_optimization,
        com.alperen.spendcraft.feature.ai.R.string.ai_advice_type_budget_optimization_desc
    ),
    SAVINGS_ADVICE(
        com.alperen.spendcraft.feature.ai.R.string.ai_advice_type_savings_advice,
        com.alperen.spendcraft.feature.ai.R.string.ai_advice_type_savings_advice_desc
    )
}


// Preview removed due to kapt compatibility issues
// @Preview(name = "AI Suggestions - Light")
// @Composable
// private fun AISuggestionsScreenPreview() {
//     AISuggestionsScreen(onBack = {})
// }
