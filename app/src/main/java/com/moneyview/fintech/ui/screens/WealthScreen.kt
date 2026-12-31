package com.moneyview.fintech.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.moneyview.fintech.data.local.FixedDepositEntity
import com.moneyview.fintech.data.local.GoldHoldingEntity
import com.moneyview.fintech.finance.MoneyUtils
import com.moneyview.fintech.finance.WealthCalculator
import com.moneyview.fintech.ui.theme.BrandPurple
import com.moneyview.fintech.ui.theme.DangerRed
import com.moneyview.fintech.ui.theme.EmeraldContainer
import com.moneyview.fintech.ui.theme.ForestGreen
import com.moneyview.fintech.ui.theme.GoldAccent
import com.moneyview.fintech.ui.theme.GoldContainer
import com.moneyview.fintech.ui.theme.SlateInk
import com.moneyview.fintech.ui.theme.SlateMuted
import com.moneyview.fintech.ui.theme.SoftTileGrey
import com.moneyview.fintech.ui.theme.SurfaceBg
import com.moneyview.fintech.ui.viewmodel.FdPartnerOffer
import com.moneyview.fintech.ui.viewmodel.MoneyviewMainViewModel
import com.moneyview.fintech.ui.viewmodel.WealthUiState
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun WealthScreen(
    bankBalancePaise: Long,
    liveGoldPrice: BigDecimal,
    goldHolding: GoldHoldingEntity?,
    fixedDeposits: List<FixedDepositEntity>,
    fdOffers: List<FdPartnerOffer>,
    wealthState: WealthUiState,
    viewModel: MoneyviewMainViewModel
) {
    var selectedGoldBudget by remember { mutableLongStateOf(1000L) }
    var fdPrincipal by remember { mutableLongStateOf(10000L) }
    var fdTenureMonths by remember { mutableIntStateOf(12) }
    var seniorCitizen by remember { mutableStateOf(false) }

    val goldPreview = remember(selectedGoldBudget, liveGoldPrice) {
        WealthCalculator.calculateGoldFromInr(BigDecimal.valueOf(selectedGoldBudget), liveGoldPrice)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceBg)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ForestGreen)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Available Balance", color = Color.White.copy(alpha = 0.8f), fontSize = 12.5.sp)
                    Text(MoneyUtils.formatPaise(bankBalancePaise), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        wealthState.message?.let { msg ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = EmeraldContainer), shape = RoundedCornerShape(12.dp)) {
                    Text(msg, modifier = Modifier.fillMaxWidth().padding(12.dp), color = ForestGreen, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                }
            }
        }
        wealthState.error?.let { err ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFEE2E2)), shape = RoundedCornerShape(12.dp)) {
                    Text(err, modifier = Modifier.fillMaxWidth().padding(12.dp), color = DangerRed, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                }
            }
        }

        // Gold Locker Card
        item {
            val gramsOwned = BigDecimal(goldHolding?.totalGramsMilli ?: 0L)
                .divide(BigDecimal("10000"), 4, RoundingMode.DOWN)
            val currentValue = MoneyUtils.scaleCurrency(gramsOwned.multiply(liveGoldPrice))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE7ECE9))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("GOLD LOCKER • 24K", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GoldAccent, letterSpacing = 0.6.sp)
                            Text("99.9% Pure Digital Gold", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SlateInk)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(GoldContainer)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("₹$liveGoldPrice / g", fontWeight = FontWeight.Bold, color = GoldAccent, fontSize = 12.sp)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SoftTileGrey)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Weight", fontSize = 11.sp, color = SlateMuted)
                            Text("${gramsOwned.toPlainString()} g", fontWeight = FontWeight.ExtraBold, color = SlateInk)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Current Value", fontSize = 11.sp, color = SlateMuted)
                            Text(MoneyUtils.formatInrExact(currentValue), fontWeight = FontWeight.ExtraBold, color = ForestGreen)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(500L, 1000L, 2500L, 5000L).forEach { amt ->
                            FilterChip(
                                selected = selectedGoldBudget == amt,
                                onClick = { selectedGoldBudget = amt },
                                label = { Text("₹$amt") },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GoldContainer, selectedLabelColor = GoldAccent)
                            )
                        }
                    }

                    Text(
                        "Allocates ${goldPreview.grams}g (incl. 3% GST ₹${goldPreview.gstInr})",
                        fontSize = 11.5.sp,
                        color = SlateMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Monthly Gold SIP (₹1,000)", fontSize = 13.sp, color = SlateInk)
                        Switch(checked = goldHolding?.sipEnabled ?: false, onCheckedChange = { viewModel.toggleGoldSip(it) })
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { viewModel.buyGold(selectedGoldBudget) },
                            enabled = !wealthState.isProcessing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent)
                        ) {
                            Text("Buy ₹$selectedGoldBudget", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = viewModel::sellAllGold,
                            enabled = !wealthState.isProcessing && (goldHolding?.totalGramsMilli ?: 0L) > 0L,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(46.dp)
                        ) {
                            Text("Sell All", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Active FDs
        val activeFds = fixedDeposits.filter { it.status == "ACTIVE" }
        if (activeFds.isNotEmpty()) {
            item {
                Text(
                    "ACTIVE FIXED DEPOSITS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateMuted,
                    letterSpacing = 0.7.sp
                )
            }
            items(activeFds, key = { it.fdId }) { fd ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = EmeraldContainer)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fd.bankName, fontWeight = FontWeight.Bold, color = SlateInk)
                            Text("${MoneyUtils.formatPaise(fd.principalPaise)} @ ${fd.effectiveRatePercent}% (${fd.tenureMonths}M)", fontSize = 11.5.sp, color = SlateMuted)
                            Text("Maturity: ${MoneyUtils.formatPaise(fd.maturityPaise)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ForestGreen)
                        }
                        OutlinedButton(onClick = { viewModel.withdrawFd(fd) }, shape = RoundedCornerShape(10.dp)) {
                            Text("Withdraw", color = ForestGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // FD Marketplace Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE7ECE9))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("FIXED DEPOSIT MARKETPLACE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandPurple, letterSpacing = 0.7.sp)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5000L, 10000L, 25000L).forEach { amt ->
                            FilterChip(
                                selected = fdPrincipal == amt,
                                onClick = { fdPrincipal = amt },
                                label = { Text(MoneyUtils.formatInr(amt.toBigDecimal())) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldContainer, selectedLabelColor = ForestGreen)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6, 12, 24, 36).forEach { m ->
                            FilterChip(
                                selected = fdTenureMonths == m,
                                onClick = { fdTenureMonths = m },
                                label = { Text("${m}M") },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldContainer, selectedLabelColor = ForestGreen)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Senior Citizen (+0.50% p.a.)", fontSize = 13.sp, color = SlateInk)
                        Switch(checked = seniorCitizen, onCheckedChange = { seniorCitizen = it })
                    }
                }
            }
        }

        items(fdOffers) { offer ->
            val maturity = viewModel.calculateFdMaturity(fdPrincipal, offer.baseRatePercent, fdTenureMonths, seniorCitizen)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE7ECE9))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(offer.bankName, fontWeight = FontWeight.Bold, color = SlateInk)
                            Text("${offer.rating} • Min ₹${offer.minDepositInr}", fontSize = 11.sp, color = SlateMuted)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(BrandPurple.copy(alpha = 0.12f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("${maturity.effectiveAnnualRatePercent}%", fontWeight = FontWeight.ExtraBold, color = BrandPurple, fontSize = 12.5.sp)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Maturity: ${MoneyUtils.formatInr(maturity.maturityAmount)} (+${MoneyUtils.formatInr(maturity.interestEarned)})",
                            fontSize = 12.sp,
                            color = ForestGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                        Button(
                            onClick = { viewModel.bookFd(offer, fdPrincipal, fdTenureMonths, seniorCitizen) },
                            enabled = !wealthState.isProcessing,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                        ) {
                            Text("Book FD", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
