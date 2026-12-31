package com.moneyview.fintech.ui.screens

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyview.fintech.data.local.UpiTxnEntity
import com.moneyview.fintech.finance.MoneyUtils
import com.moneyview.fintech.security.ScreenSecurityHelper
import com.moneyview.fintech.ui.theme.DangerRed
import com.moneyview.fintech.ui.theme.EmeraldContainer
import com.moneyview.fintech.ui.theme.ForestGreen
import com.moneyview.fintech.ui.theme.SlateInk
import com.moneyview.fintech.ui.theme.SlateMuted
import com.moneyview.fintech.ui.theme.SurfaceBg
import com.moneyview.fintech.ui.theme.WarningAmber
import com.moneyview.fintech.ui.viewmodel.MoneyviewMainViewModel
import com.moneyview.fintech.ui.viewmodel.UpiUiState
import com.moneyview.fintech.upisdk.UpiTransactionState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UpiScreen(
    bankBalancePaise: Long,
    state: UpiUiState,
    transactions: List<UpiTxnEntity>,
    viewModel: MoneyviewMainViewModel
) {
    var showMpinDialog by remember { mutableStateOf(false) }
    var showQrScanDialog by remember { mutableStateOf(false) }
    var showMyQrDialog by remember { mutableStateOf(false) }
    var mpinInput by remember { mutableStateOf("") }
    var historyFilter by remember { mutableStateOf("ALL") }

    val context = LocalContext.current

    DisposableEffect(showMpinDialog) {
        val activity = context as? Activity
        if (showMpinDialog && activity != null) {
            ScreenSecurityHelper.enableScreenProtection(activity)
        }
        onDispose {
            if (activity != null) {
                ScreenSecurityHelper.disableScreenProtection(activity)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceBg)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Forest Green Balance + QR Actions Card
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
                    Column {
                        Text("HDFC ••4821", fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.78f))
                        Text(
                            MoneyUtils.formatPaise(bankBalancePaise),
                            fontSize = 20.sp,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showQrScanDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                            Text(" Scan", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showMyQrDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                            Text(" My QR", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Quick Scenarios Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.payeeVpa == "swiggy@okicici",
                        onClick = { viewModel.applyQuickPayPreset("swiggy@okicici", "Swiggy", "499", "Lunch Order") },
                        label = { Text("Success ₹499") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldContainer, selectedLabelColor = ForestGreen)
                    )
                }
                item {
                    FilterChip(
                        selected = state.payeeVpa == "deemed.store@okaxis",
                        onClick = { viewModel.applyQuickPayPreset("deemed.store@okaxis", "Deemed Store", "499", "Deemed Switch Poll") },
                        label = { Text("Deemed → Poll") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldContainer, selectedLabelColor = ForestGreen)
                    )
                }
                item {
                    FilterChip(
                        selected = state.payeeVpa == "fail.bank@oksbi",
                        onClick = { viewModel.applyQuickPayPreset("fail.bank@oksbi", "Fail Bank", "499", "Debit Fail U30") },
                        label = { Text("Fail (U30)") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldContainer, selectedLabelColor = ForestGreen)
                    )
                }
                item {
                    FilterChip(
                        selected = state.payeeVpa == "bescom.bill@okhdfcbank",
                        onClick = { viewModel.applyQuickPayPreset("bescom.bill@okhdfcbank", "BESCOM Electricity", "1240", "Electricity Bill") },
                        label = { Text("BESCOM ₹1,240") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldContainer, selectedLabelColor = ForestGreen)
                    )
                }
            }
        }

        // Live UPI State Machine Pipeline
        item {
            AnimatedVisibility(visible = state.liveStage != null || state.stageLogs.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE7ECE9))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "LIVE PAYMENT STATE MACHINE",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateMuted,
                            letterSpacing = 0.7.sp
                        )

                        val terminalLabel = when (state.liveStage) {
                            UpiTransactionState.FAILED -> "FAILED"
                            UpiTransactionState.DEEMED -> "DEEMED"
                            else -> "SUCCESS"
                        }
                        val step1Active = state.liveStage != null
                        val step2Active = state.liveStage == UpiTransactionState.PENDING ||
                            state.liveStage == UpiTransactionState.SUCCESS ||
                            state.liveStage == UpiTransactionState.FAILED ||
                            state.liveStage == UpiTransactionState.DEEMED
                        val step3Active = state.liveStage == UpiTransactionState.SUCCESS ||
                            state.liveStage == UpiTransactionState.FAILED ||
                            state.liveStage == UpiTransactionState.DEEMED

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PipelineNode("INITIATED", step1Active, ForestGreen)
                            PipelineNode("PENDING", step2Active, WarningAmber)
                            PipelineNode(
                                terminalLabel,
                                step3Active,
                                when (state.liveStage) {
                                    UpiTransactionState.FAILED -> DangerRed
                                    UpiTransactionState.DEEMED -> WarningAmber
                                    else -> ForestGreen
                                }
                            )
                        }

                        state.stageLogs.forEach { (st, detail) ->
                            Text(
                                "• [$st] $detail",
                                fontSize = 11.sp,
                                color = SlateMuted
                            )
                        }
                    }
                }
            }
        }

        // Clean Pay Form Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE7ECE9))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "SEND MONEY",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateMuted,
                        letterSpacing = 0.7.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = state.payeeVpa,
                            onValueChange = viewModel::updatePayeeVpa,
                            label = { Text("UPI ID") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = viewModel::verifyVpa,
                            enabled = !state.isValidating,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ForestGreen)
                        ) {
                            Text(if (state.isValidating) "..." else "Verify", color = ForestGreen, fontWeight = FontWeight.Bold)
                        }
                    }

                    state.verifiedDetails?.let { details ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(EmeraldContainer)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = ForestGreen, modifier = Modifier.size(16.dp))
                            Text(
                                "${details.verifiedName} (${details.bankHandle})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateInk
                            )
                        }
                    }

                    state.vpaError?.let { Text(it, color = DangerRed, fontSize = 12.sp) }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = state.amountInr,
                            onValueChange = viewModel::updateUpiAmount,
                            label = { Text("Amount (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = state.note,
                            onValueChange = viewModel::updateUpiNote,
                            label = { Text("Note") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.3f)
                        )
                    }

                    Text(
                        "Idempotency Key: ${state.currentIdempotencyKey.take(16)}...",
                        fontSize = 11.sp,
                        color = SlateMuted
                    )

                    state.error?.let {
                        Text(it, color = DangerRed, fontSize = 12.5.sp)
                    }

                    Button(
                        onClick = {
                            mpinInput = ""
                            showMpinDialog = true
                        },
                        enabled = !state.isPaying,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                    ) {
                        if (state.isPaying) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        } else {
                            Text("Pay Securely (MPIN)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Active Transaction Result Card + Idempotency Retry
        state.activeTxn?.let { txn ->
            item {
                val (bg, tint, icon) = when (txn.state) {
                    "SUCCESS" -> Triple(EmeraldContainer, ForestGreen, Icons.Default.CheckCircle)
                    "DEEMED", "PENDING" -> Triple(Color(0xFFFEF3C7), WarningAmber, Icons.Default.HourglassTop)
                    else -> Triple(Color(0xFFFEE2E2), DangerRed, Icons.Default.Error)
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = bg)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                                Text("${txn.state} (${txn.responseCode})", fontWeight = FontWeight.Bold, color = tint)
                            }
                            if (state.isIdempotencyReplay) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(ForestGreen)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                    Text("NO DOUBLE DEBIT", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(
                            "${if (txn.isCredit) "Received" else "Paid"} ${MoneyUtils.formatPaise(txn.amountPaise)} ${if (txn.isCredit) "from" else "to"} ${txn.payeeName}",
                            fontWeight = FontWeight.SemiBold,
                            color = SlateInk
                        )
                        Text(
                            if (state.isIdempotencyReplay) {
                                "Idempotency hit! Returned original ${txn.transactionId} — balance unchanged."
                            } else {
                                txn.statusMessage
                            },
                            fontSize = 12.sp,
                            color = SlateInk
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (txn.state == "DEEMED" || txn.state == "PENDING") {
                                Button(
                                    onClick = viewModel::pollActiveTxnStatus,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber)
                                ) {
                                    Text("Poll Status")
                                }
                            } else if (!txn.isCredit) {
                                OutlinedButton(
                                    onClick = viewModel::retryWithSameIdempotencyKey,
                                    enabled = !state.isPaying,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text(" Retry Same Key", fontSize = 12.sp)
                                }
                            }
                            OutlinedButton(onClick = viewModel::clearActiveTxn, shape = RoundedCornerShape(10.dp)) {
                                Text("New Pay", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Clean History Header + Filters
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "HISTORY",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateMuted,
                    letterSpacing = 0.7.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("ALL", "SUCCESS", "DEEMED", "FAILED").forEach { tag ->
                        FilterChip(
                            selected = historyFilter == tag,
                            onClick = { historyFilter = tag },
                            label = { Text(tag, fontSize = 10.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldContainer, selectedLabelColor = ForestGreen)
                        )
                    }
                }
            }
        }

        val filtered = if (historyFilter == "ALL") transactions else transactions.filter { it.state == historyFilter }
        items(filtered, key = { it.transactionId }) { item ->
            UpiHistoryRow(item)
        }
    }

    if (showMpinDialog) {
        AlertDialog(
            onDismissRequest = { showMpinDialog = false },
            title = { Text("Enter 4-Digit UPI MPIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "FLAG_SECURE enabled. Enter any 4 digits (0000 tests ZM failure).",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                    OutlinedTextField(
                        value = mpinInput,
                        onValueChange = { mpinInput = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("MPIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMpinDialog = false
                        viewModel.submitUpiPayment(mpinInput.ifBlank { "1234" })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                ) {
                    Text("Authorize Pay")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMpinDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showQrScanDialog) {
        AlertDialog(
            onDismissRequest = { showQrScanDialog = false },
            title = { Text("Scan Merchant QR") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.applyQuickPayPreset("blue.tokai@okicici", "Blue Tokai Coffee", "340", "QR Coffee")
                            showQrScanDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Blue Tokai Coffee • ₹340") }
                    OutlinedButton(
                        onClick = {
                            viewModel.applyQuickPayPreset("apollo.pharma@oksbi", "Apollo Pharmacy", "875", "QR Pharmacy")
                            showQrScanDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Apollo Pharmacy • ₹875") }
                }
            },
            confirmButton = { TextButton(onClick = { showQrScanDialog = false }) { Text("Close") } }
        )
    }

    if (showMyQrDialog) {
        AlertDialog(
            onDismissRequest = { showMyQrDialog = false },
            title = { Text("arjun@moneyview") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(110.dp).clip(RoundedCornerShape(12.dp)).background(EmeraldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, tint = ForestGreen, modifier = Modifier.size(72.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.receiveMoneyViaQr(1500L)
                                showMyQrDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.CallReceived, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(" +₹1,500")
                        }
                        Button(
                            onClick = {
                                viewModel.receiveMoneyViaQr(5000L)
                                showMyQrDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                        ) {
                            Text("+₹5,000")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMyQrDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun PipelineNode(label: String, active: Boolean, activeColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(if (active) activeColor else Color(0xFFCBD5E1))
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            color = if (active) activeColor else SlateMuted
        )
    }
}

@Composable
private fun UpiHistoryRow(item: UpiTxnEntity) {
    val fmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    val statusColor = when (item.state) {
        "SUCCESS" -> ForestGreen
        "DEEMED", "PENDING" -> WarningAmber
        else -> DangerRed
    }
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
                Text(item.payeeName, fontWeight = FontWeight.SemiBold, color = SlateInk)
                Text("${item.payeeVpa} • ${fmt.format(Date(item.timestampEpochMs))}", fontSize = 11.sp, color = SlateMuted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (item.isCredit) "+" else "-") + MoneyUtils.formatPaise(item.amountPaise),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (item.isCredit) ForestGreen else SlateInk
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(statusColor.copy(alpha = 0.12f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(item.state, fontSize = 10.sp, color = statusColor, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
