package com.moneyview.fintech.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.moneyview.fintech.data.local.ActiveLoanEntity
import com.moneyview.fintech.data.local.EmiInstallmentEntity
import com.moneyview.fintech.finance.EligibilityEngine
import com.moneyview.fintech.finance.MoneyUtils
import com.moneyview.fintech.ui.theme.BrandOrange
import com.moneyview.fintech.ui.theme.DangerRed
import com.moneyview.fintech.ui.theme.EmeraldContainer
import com.moneyview.fintech.ui.theme.ForestGreen
import com.moneyview.fintech.ui.theme.SlateInk
import com.moneyview.fintech.ui.theme.SlateMuted
import com.moneyview.fintech.ui.theme.SoftTileGrey
import com.moneyview.fintech.ui.theme.SurfaceBg
import com.moneyview.fintech.ui.viewmodel.LendingUiState
import kotlin.math.roundToInt

@Composable
fun LendingScreen(
    eligibility: EligibilityEngine.EligibilityResult?,
    lendingState: LendingUiState,
    activeLoan: ActiveLoanEntity?,
    installments: List<EmiInstallmentEntity>,
    onUpdateOffer: (Long, Int) -> Unit,
    onAcceptLoan: () -> Unit,
    onPayEmiViaUpi: (String, EmiInstallmentEntity) -> Unit
) {
    var showKfs by remember { mutableStateOf(true) }
    var showAmortizationTable by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceBg)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Eligibility Hero Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ForestGreen)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (eligibility?.isEligible == true) eligibility.lenderPartner else "Personal Loan",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(BrandOrange)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = eligibility?.tierLabel ?: "PENDING",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = if (eligibility?.isEligible == true) {
                            "Eligible up to ${MoneyUtils.formatInr(eligibility.maxLoanAmount)}"
                        } else {
                            eligibility?.reason ?: "Complete KYC to unlock loan limit"
                        },
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "FOIR used: ${eligibility?.foirUsedPercent ?: "0"}% • BigDecimal HALF_EVEN engine",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        // Offer Customizer Card
        item {
            val maxLimit = (eligibility?.maxLoanAmount?.toLong() ?: 500000L).coerceAtLeast(50000L)
            val quote = lendingState.quote

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE7ECE9))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "CUSTOMIZE OFFER",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateMuted,
                        letterSpacing = 0.7.sp
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Loan Amount", color = SlateMuted, fontSize = 13.sp)
                        Text(
                            MoneyUtils.formatInr(lendingState.selectedAmountInr.toBigDecimal()),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = ForestGreen
                        )
                    }
                    Slider(
                        value = lendingState.selectedAmountInr.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 5000f).roundToInt() * 5000L).coerceIn(10000L, maxLimit)
                            onUpdateOffer(snapped, lendingState.selectedTenureMonths)
                        },
                        valueRange = 10000f..maxLimit.toFloat(),
                        colors = SliderDefaults.colors(thumbColor = ForestGreen, activeTrackColor = ForestGreen)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6, 12, 24, 36).forEach { months ->
                            FilterChip(
                                selected = lendingState.selectedTenureMonths == months,
                                onClick = { onUpdateOffer(lendingState.selectedAmountInr, months) },
                                label = { Text("${months}M", fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = ForestGreen
                                )
                            )
                        }
                    }

                    if (quote != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SoftTileGrey)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Monthly EMI", fontSize = 11.sp, color = SlateMuted)
                                Text(
                                    MoneyUtils.formatInrExact(quote.monthlyEmi),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SlateInk
                                )
                            }
                            Row {
                                TextButton(onClick = { showKfs = !showKfs }) {
                                    Text(if (showKfs) "Hide KFS" else "KFS", color = ForestGreen, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = { showAmortizationTable = !showAmortizationTable }) {
                                    Text(if (showAmortizationTable) "Hide" else "Schedule", color = ForestGreen, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        AnimatedVisibility(visible = showKfs) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFF8FAF9))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Key Fact Statement (RBI KFS)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SlateInk)
                                KfsRow("Interest Rate (Reducing)", "${quote.annualInterestRatePercent}% p.a.")
                                KfsRow("Fee + 18% GST", "${MoneyUtils.formatInrExact(quote.processingFee)} + ${MoneyUtils.formatInrExact(quote.processingFeeGst)}")
                                KfsRow("Net Disbursed", MoneyUtils.formatInrExact(quote.netDisbursedAmount))
                                KfsRow("Total Interest", MoneyUtils.formatInrExact(quote.totalInterest))
                                KfsRow("Total Payable", MoneyUtils.formatInrExact(quote.totalPayable))
                                KfsRow("Effective APR (IRR)", "${quote.effectiveAprPercent}%")
                            }
                        }

                        AnimatedVisibility(visible = showAmortizationTable) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFF8FAF9))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Amortization Schedule", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SlateInk)
                                Row(Modifier.fillMaxWidth()) {
                                    Text("Mo", fontSize = 10.5.sp, color = SlateMuted, modifier = Modifier.weight(0.5f))
                                    Text("Principal", fontSize = 10.5.sp, color = SlateMuted, modifier = Modifier.weight(1f))
                                    Text("Interest", fontSize = 10.5.sp, color = SlateMuted, modifier = Modifier.weight(1f))
                                    Text("Balance", fontSize = 10.5.sp, color = SlateMuted, modifier = Modifier.weight(1f))
                                }
                                HorizontalDivider(color = Color(0xFFE7ECE9))
                                quote.schedule.forEach { row ->
                                    Row(Modifier.fillMaxWidth()) {
                                        Text("${row.monthNumber}", fontSize = 11.sp, modifier = Modifier.weight(0.5f))
                                        Text("₹${row.principalComponent}", fontSize = 11.sp, modifier = Modifier.weight(1f))
                                        Text("₹${row.interestComponent}", fontSize = 11.sp, modifier = Modifier.weight(1f))
                                        Text(
                                            "₹${row.closingBalance}",
                                            fontSize = 11.sp,
                                            fontWeight = if (row.monthNumber == quote.tenureMonths) FontWeight.Bold else FontWeight.Normal,
                                            color = if (row.monthNumber == quote.tenureMonths) ForestGreen else SlateInk,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        lendingState.message?.let {
                            Text(it, color = ForestGreen, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        lendingState.error?.let {
                            Text(it, color = DangerRed, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = onAcceptLoan,
                            enabled = !lendingState.isDisbursing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                        ) {
                            if (lendingState.isDisbursing) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            } else {
                                Text("Accept & Disburse Loan", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Active Loan Tracker
        if (activeLoan != null) {
            item {
                val progress = if (activeLoan.tenureMonths > 0) {
                    activeLoan.paidInstallments.toFloat() / activeLoan.tenureMonths.toFloat()
                } else 0f

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE7ECE9))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Active • ${activeLoan.loanId}", fontWeight = FontWeight.Bold, color = SlateInk)
                            Text("${activeLoan.paidInstallments}/${activeLoan.tenureMonths} Paid", color = ForestGreen, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                            color = ForestGreen,
                            trackColor = EmeraldContainer
                        )
                        Text(
                            "${activeLoan.lenderPartner} • EMI ${MoneyUtils.formatPaise(activeLoan.emiPaise)}",
                            fontSize = 12.sp,
                            color = SlateMuted
                        )
                    }
                }
            }

            item {
                Text(
                    "EMI SCHEDULE",
                    modifier = Modifier.padding(start = 2.dp, top = 4.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateMuted,
                    letterSpacing = 0.7.sp
                )
            }

            items(installments, key = { it.id }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE7ECE9))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("EMI #${item.installmentNumber} • ${item.dueDateLabel}", fontWeight = FontWeight.SemiBold, color = SlateInk)
                            Text(
                                "P: ${MoneyUtils.formatPaise(item.principalPaise)} • I: ${MoneyUtils.formatPaise(item.interestPaise)}",
                                fontSize = 11.sp,
                                color = SlateMuted
                            )
                            Text(MoneyUtils.formatPaise(item.emiPaise), fontWeight = FontWeight.ExtraBold, color = SlateInk)
                        }
                        if (item.paid) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(EmeraldContainer)
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text("PAID ✓", color = ForestGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onPayEmiViaUpi(activeLoan.loanId, item) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ForestGreen)
                            ) {
                                Text("Pay UPI", color = ForestGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private val CircleShape = RoundedCornerShape(50)

@Composable
private fun KfsRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 11.5.sp, color = SlateMuted)
        Text(value, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = SlateInk)
    }
}
