package com.moneyview.fintech

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneyview.fintech.security.BiometricAuthManager
import com.moneyview.fintech.ui.screens.HomeDashboardScreen
import com.moneyview.fintech.ui.screens.LendingScreen
import com.moneyview.fintech.ui.screens.OnboardingScreen
import com.moneyview.fintech.ui.screens.UpiScreen
import com.moneyview.fintech.ui.screens.VaultScreen
import com.moneyview.fintech.ui.screens.WealthScreen
import com.moneyview.fintech.ui.theme.BrandAmberText
import com.moneyview.fintech.ui.theme.DangerRed
import com.moneyview.fintech.ui.theme.EmeraldContainer
import com.moneyview.fintech.ui.theme.EmeraldPrimary
import com.moneyview.fintech.ui.theme.ForestGreen
import com.moneyview.fintech.ui.theme.MoneyviewTheme
import com.moneyview.fintech.ui.theme.SlateInk
import com.moneyview.fintech.ui.theme.SlateMuted
import com.moneyview.fintech.ui.viewmodel.MoneyviewMainViewModel
import dagger.hilt.android.AndroidEntryPoint

private enum class AppTab(val label: String) {
    HOME("Home"),
    LOANS("Loans"),
    UPI("UPI"),
    WEALTH("Wealth"),
    VAULT("Vault")
}

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MoneyviewTheme {
                MoneyviewRootApp(
                    onPromptBiometric = { onUnlocked, onError ->
                        if (BiometricAuthManager.canAuthenticate(this)) {
                            BiometricAuthManager.authenticate(
                                activity = this,
                                onSuccess = onUnlocked,
                                onError = onError
                            )
                        } else {
                            onUnlocked()
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoneyviewRootApp(
    viewModel: MoneyviewMainViewModel = hiltViewModel(),
    onPromptBiometric: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit
) {
    val isAuthenticated by viewModel.isAuthenticated.collectAsStateWithLifecycle()
    val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()

    val onboardingState by viewModel.onboardingState.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val activeLoan by viewModel.activeLoan.collectAsStateWithLifecycle()
    val installments by viewModel.activeInstallments.collectAsStateWithLifecycle()
    val lendingState by viewModel.lendingState.collectAsStateWithLifecycle()
    val upiState by viewModel.upiState.collectAsStateWithLifecycle()
    val upiTransactions by viewModel.upiTransactions.collectAsStateWithLifecycle()
    val liveGoldPrice by viewModel.liveGoldPricePerGram.collectAsStateWithLifecycle()
    val goldHolding by viewModel.goldHolding.collectAsStateWithLifecycle()
    val fixedDeposits by viewModel.fixedDeposits.collectAsStateWithLifecycle()
    val wealthState by viewModel.wealthState.collectAsStateWithLifecycle()
    val biometricEnabled by viewModel.biometricEnabled.collectAsStateWithLifecycle()
    val analyticsEvents by viewModel.analyticsEvents.collectAsStateWithLifecycle()
    val apiTrafficLogs by viewModel.apiTrafficLogs.collectAsStateWithLifecycle()
    val homeBanner by viewModel.homeStatusBanner.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var lockError by remember { mutableStateOf<String?>(null) }
    var showApiInspector by remember { mutableStateOf(false) }

    if (!isAuthenticated) {
        OnboardingScreen(state = onboardingState, viewModel = viewModel)
        return
    }

    if (isAppLocked) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = EmeraldPrimary)
            Spacer(Modifier.height(12.dp))
            Text("Moneyview Vault Locked", style = MaterialTheme.typography.headlineSmall, color = SlateInk)
            Text("Authenticate with Biometrics or Device PIN", color = SlateMuted)
            lockError?.let { Text(it, color = DangerRed, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    onPromptBiometric(
                        { viewModel.unlockApp() },
                        { err -> lockError = err }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Text("Unlock App")
            }
        }
        return
    }

    val eligibility = remember(profile) { viewModel.currentEligibility() }
    val bankBalancePaise = profile?.bankBalancePaise ?: 25_000_00L

    val isHomeTab = currentTab == AppTab.HOME
    val topBarBg = if (isHomeTab) ForestGreen else Color.White
    val topBarFg = if (isHomeTab) Color.White else SlateInk

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (isHomeTab) Color.White else ForestGreen),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "M",
                                    color = if (isHomeTab) ForestGreen else Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                )
                            }
                            Text(
                                text = "moneyview",
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isHomeTab) Color.White else SlateInk,
                                fontSize = 19.sp
                            )
                        }
                    },
                    actions = {
                        if (isHomeTab) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(BrandAmberText)
                                )
                                Text(
                                    text = "538",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(onClick = { showApiInspector = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = "Backend HTTP API Logs",
                                tint = topBarFg
                            )
                        }
                        IconButton(onClick = viewModel::toggleOfflineMode) {
                            Icon(
                                imageVector = if (isOffline) Icons.Rounded.WifiOff else Icons.Rounded.Wifi,
                                contentDescription = "Toggle offline simulation",
                                tint = if (isOffline) Color(0xFFFCA5A5) else topBarFg
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = topBarBg)
                )
                if (isOffline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DangerRed)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Offline Simulation Active • Showing Room cached data",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                shadowElevation = 10.dp
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFE5EBE7))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val icon = when (tab) {
                                AppTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                                AppTab.LOANS -> if (selected) Icons.Rounded.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
                                AppTab.UPI -> if (selected) Icons.Rounded.QrCodeScanner else Icons.Outlined.QrCodeScanner
                                AppTab.WEALTH -> if (selected) Icons.Rounded.Savings else Icons.Outlined.Savings
                                AppTab.VAULT -> if (selected) Icons.Rounded.Shield else Icons.Outlined.Shield
                            }
                            val pillColor by animateColorAsState(
                                targetValue = if (selected) EmeraldContainer else Color.Transparent,
                                animationSpec = tween(220),
                                label = "navPillColor"
                            )
                            val tintColor by animateColorAsState(
                                targetValue = if (selected) ForestGreen else SlateMuted,
                                animationSpec = tween(200),
                                label = "navTintColor"
                            )
                            val pillWidth by animateDpAsState(
                                targetValue = if (selected) 52.dp else 36.dp,
                                animationSpec = tween(220),
                                label = "navPillWidth"
                            )
                            val interactionSource = remember { MutableInteractionSource() }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null
                                    ) { currentTab = tab }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(pillWidth)
                                        .height(30.dp)
                                        .clip(CircleShape)
                                        .background(pillColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = tab.label,
                                        tint = tintColor,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Text(
                                    text = tab.label,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = tintColor,
                                    letterSpacing = 0.15.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = currentTab,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { if (forward) it / 16 else -it / 16 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { if (forward) -it / 20 else it / 20 })
            },
            label = "tabTransition"
        ) { tab ->
            when (tab) {
                AppTab.HOME -> HomeDashboardScreen(
                    profile = profile,
                    eligibility = eligibility,
                    activeLoan = activeLoan,
                    goldHolding = goldHolding,
                    liveGoldPrice = liveGoldPrice,
                    statusBanner = homeBanner,
                    onNavigateLoans = { currentTab = AppTab.LOANS },
                    onNavigateUpi = { currentTab = AppTab.UPI },
                    onNavigateWealth = { currentTab = AppTab.WEALTH },
                    onNavigateVault = { currentTab = AppTab.VAULT },
                    onAddBankMoney = viewModel::addBankMoney,
                    onWithdrawEwa = viewModel::withdrawEwa,
                    onDismissBanner = viewModel::clearHomeBanner
                )

                AppTab.LOANS -> LendingScreen(
                    eligibility = eligibility,
                    lendingState = lendingState,
                    activeLoan = activeLoan,
                    installments = installments,
                    onUpdateOffer = viewModel::updateLoanOffer,
                    onAcceptLoan = viewModel::acceptLoanOffer,
                    onPayEmiViaUpi = { loanId, inst ->
                        viewModel.prepareEmiPaymentViaUpi(loanId, inst)
                        currentTab = AppTab.UPI
                    }
                )

                AppTab.UPI -> UpiScreen(
                    bankBalancePaise = bankBalancePaise,
                    state = upiState,
                    transactions = upiTransactions,
                    viewModel = viewModel
                )

                AppTab.WEALTH -> WealthScreen(
                    bankBalancePaise = bankBalancePaise,
                    liveGoldPrice = liveGoldPrice,
                    goldHolding = goldHolding,
                    fixedDeposits = fixedDeposits,
                    fdOffers = viewModel.fdOffers,
                    wealthState = wealthState,
                    viewModel = viewModel
                )

                AppTab.VAULT -> VaultScreen(
                    biometricEnabled = biometricEnabled,
                    encryptedCiphertext = viewModel.getEncryptedTokenCiphertext(),
                    decryptedPlaintext = viewModel.getDecryptedTokenPlaintext(),
                    apiTrafficLogs = apiTrafficLogs,
                    onToggleBiometric = viewModel::setBiometricLockEnabled,
                    onBiometricVerify = onPromptBiometric,
                    onLogout = viewModel::logout
                )
            }
        }
    }

    if (showApiInspector) {
        AlertDialog(
            onDismissRequest = { showApiInspector = false },
            title = { Text("Retrofit / HTTP API Inspector") },
            text = {
                if (apiTrafficLogs.isEmpty()) {
                    Text("Perform any action (OTP, Loan Disbursal, UPI Pay, FD Book) to inspect live Retrofit & HTTP calls.")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(apiTrafficLogs, key = { it.id }) { log ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        "${log.method} ${log.endpoint} → ${log.statusCode} (${log.durationMs}ms)",
                                        fontWeight = FontWeight.Bold,
                                        color = if (log.statusCode in 200..299) EmeraldPrimary else DangerRed,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    log.idempotencyKey?.let {
                                        Text("Idempotency: ${it.take(14)}...", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                                    }
                                    if (log.responseBody.isNotBlank()) {
                                        Text(
                                            log.responseBody.take(140),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SlateInk
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showApiInspector = false }) { Text("Close") }
            }
        )
    }
}
