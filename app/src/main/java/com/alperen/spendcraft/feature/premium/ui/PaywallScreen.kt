package com.alperen.spendcraft.feature.premium.ui

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alperen.spendcraft.R
import com.alperen.spendcraft.core.billing.PremiumOffer
import com.alperen.spendcraft.feature.premium.PaywallMessage
import com.alperen.spendcraft.feature.premium.PremiumViewModel

/**
 * Abonelik satın alma ekranı.
 *
 * Fiyatlar Play'den yerelleştirilmiş olarak gelir; ekranda hiçbir yerde sabit
 * fiyat yazmaz. Play politikası gereği burada abonelik dönemi, fiyatı ve
 * ücretsiz deneme süresi satın almadan önce açıkça belirtilir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(
    onBack: () -> Unit,
    viewModel: PremiumViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val offers by viewModel.offers.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isPremium by viewModel.isPremium.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var selectedProductId by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedOffer = offers.firstOrNull { it.productId == selectedProductId } ?: offers.firstOrNull()

    LaunchedEffect(Unit) { viewModel.onPaywallShown("app") }

    // Varsayılan seçim: listedeki ilk teklif (aylık).
    LaunchedEffect(offers) {
        if (selectedProductId == null) selectedProductId = offers.firstOrNull()?.productId
    }

    // Satın alma tamamlandığında ekranı kapat.
    LaunchedEffect(isPremium) {
        if (isPremium) onBack()
    }

    val messageText = uiState.message?.let { stringResource(it.stringRes()) }
    LaunchedEffect(messageText) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.paywall_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.paywall_headline),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.paywall_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))

            PremiumBenefits()

            Spacer(Modifier.height(24.dp))

            when {
                uiState.isLoading && offers.isEmpty() -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                offers.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.paywall_offers_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = viewModel::refresh) {
                        Text(stringResource(R.string.paywall_retry))
                    }
                }

                else -> {
                    Column(Modifier.selectableGroup()) {
                        offers.forEach { offer ->
                            OfferRow(
                                offer = offer,
                                selected = offer.productId == selectedOffer?.productId,
                                onSelect = { selectedProductId = offer.productId }
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    val activity = context as? Activity ?: return@Button
                    selectedOffer?.let { viewModel.purchase(activity, it) }
                },
                enabled = selectedOffer != null && !uiState.isPurchasing,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isPurchasing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        text = selectedOffer?.freeTrialDays?.let {
                            stringResource(R.string.paywall_cta_with_trial, it)
                        } ?: stringResource(R.string.paywall_cta)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            TextButton(
                onClick = viewModel::restorePurchases,
                enabled = !uiState.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.paywall_restore))
            }

            Spacer(Modifier.height(16.dp))

            // Play politikası: yenilenme ve iptal koşulları satın almadan önce görünmeli.
            Text(
                text = stringResource(R.string.paywall_terms),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PremiumBenefits() {
    val benefits = listOf(
        R.string.paywall_benefit_no_ads,
        R.string.paywall_benefit_unlimited_budgets,
        R.string.paywall_benefit_ai,
        R.string.paywall_benefit_recurring,
        R.string.paywall_benefit_sharing
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        benefits.forEach { benefit ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.size(12.dp))
                Text(
                    text = stringResource(benefit),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

@Composable
private fun OfferRow(
    offer: PremiumOffer,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val periodLabel = when {
        offer.isMonthly -> stringResource(R.string.paywall_period_monthly)
        offer.isYearly -> stringResource(R.string.paywall_period_yearly)
        else -> offer.billingPeriod
    }

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            // selectable(): TalkBack'in "seçili" durumunu ve radyo düğmesi rolünü
            // duyurabilmesi için satırın tamamı tek bir erişilebilirlik hedefi.
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = null)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = periodLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                offer.freeTrialDays?.let { days ->
                    Text(
                        text = stringResource(R.string.paywall_free_trial, days),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                text = offer.formattedPrice,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun PaywallMessage.stringRes(): Int = when (this) {
    PaywallMessage.Activated -> R.string.paywall_msg_activated
    PaywallMessage.Restored -> R.string.paywall_msg_restored
    PaywallMessage.NothingToRestore -> R.string.paywall_msg_nothing_to_restore
    PaywallMessage.Pending -> R.string.paywall_msg_pending
    PaywallMessage.Unavailable -> R.string.paywall_msg_unavailable
    PaywallMessage.Error -> R.string.paywall_msg_error
}
