package com.moneyview.fintech.ui.screens

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyview.fintech.finance.EligibilityEngine
import com.moneyview.fintech.ui.theme.DangerRed
import com.moneyview.fintech.ui.theme.EmeraldContainer
import com.moneyview.fintech.ui.theme.ForestGreen
import com.moneyview.fintech.ui.theme.SlateInk
import com.moneyview.fintech.ui.theme.SlateMuted
import com.moneyview.fintech.ui.theme.SurfaceBg
import com.moneyview.fintech.ui.viewmodel.MoneyviewMainViewModel
import com.moneyview.fintech.ui.viewmodel.OnboardingUiState

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    viewModel: MoneyviewMainViewModel
) {
    val activity = LocalContext.current as? Activity

    Scaffold(
        containerColor = SurfaceBg
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            // Moneyview Forest Green brand header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ForestGreen)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "M",
                            color = ForestGreen,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp
                        )
                    }
                    Text(
                        text = "moneyview",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (!state.kycStep) "Loans, UPI & Gold.\nAll in one simple app." else "Quick paperless KYC",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 30.sp
                )
                Text(
                    text = if (!state.kycStep) "Step 1 of 2 • Verify mobile number" else "Step 2 of 2 • PAN & income details",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 13.sp
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedVisibility(visible = state.infoMessage != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = EmeraldContainer)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = ForestGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = state.infoMessage.orEmpty(),
                                color = SlateInk,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE7ECE9))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!state.kycStep) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "MOBILE LOGIN",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateMuted,
                                    letterSpacing = 0.7.sp
                                )
                                if (state.otpSent) {
                                    TextButton(onClick = viewModel::editPhoneNumber) {
                                        Text("Edit", color = ForestGreen, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = state.phone,
                                onValueChange = viewModel::updatePhone,
                                label = { Text("Mobile Number") },
                                placeholder = { Text("10-digit number") },
                                prefix = {
                                    if (!state.phone.startsWith("+")) {
                                        Text("+91 ", fontWeight = FontWeight.SemiBold, color = SlateInk)
                                    }
                                },
                                enabled = !state.otpSent && !state.isLoading,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (state.otpSent) {
                                OutlinedTextField(
                                    value = state.otp,
                                    onValueChange = viewModel::updateOtp,
                                    label = { Text("6-Digit OTP") },
                                    placeholder = { Text("Enter SMS code") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (state.resendSecondsLeft > 0) {
                                            "Resend in ${state.resendSecondsLeft}s"
                                        } else {
                                            "Didn't receive SMS?"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SlateMuted
                                    )
                                    TextButton(
                                        onClick = { viewModel.sendRealSmsOtp(activity, forceResend = true) },
                                        enabled = state.resendSecondsLeft == 0 && !state.isLoading
                                    ) {
                                        Text("Resend OTP", color = ForestGreen, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            state.error?.let {
                                Text(it, color = DangerRed, style = MaterialTheme.typography.bodyMedium)
                            }

                            Button(
                                onClick = {
                                    if (state.otpSent) {
                                        viewModel.verifyRealSmsOtp()
                                    } else {
                                        viewModel.sendRealSmsOtp(activity, forceResend = false)
                                    }
                                },
                                enabled = !state.isLoading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                            ) {
                                if (state.isLoading) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Text(
                                        if (state.otpSent) "Verify & Continue" else "Send OTP",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            Text(
                                "PAN & INCOME",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateMuted,
                                letterSpacing = 0.7.sp
                            )
                            OutlinedTextField(
                                value = state.fullName,
                                onValueChange = viewModel::updateName,
                                label = { Text("Full Name (as per PAN)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = state.pan,
                                onValueChange = viewModel::updatePan,
                                label = { Text("PAN Number (e.g. ABCDE1234F)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    EligibilityEngine.EmploymentType.SALARIED to "Salaried",
                                    EligibilityEngine.EmploymentType.SELF_EMPLOYED to "Self-Employed"
                                ).forEach { (type, label) ->
                                    FilterChip(
                                        selected = state.employmentType == type,
                                        onClick = { viewModel.updateEmployment(type) },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = EmeraldContainer,
                                            selectedLabelColor = ForestGreen
                                        )
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = state.monthlyIncome,
                                onValueChange = viewModel::updateIncome,
                                label = { Text("Monthly Net Income (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = state.existingEmis,
                                onValueChange = viewModel::updateExistingEmis,
                                label = { Text("Existing Monthly EMIs (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            state.error?.let {
                                Text(it, color = DangerRed, style = MaterialTheme.typography.bodyMedium)
                            }

                            Button(
                                onClick = viewModel::submitKyc,
                                enabled = !state.isLoading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                            ) {
                                if (state.isLoading) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Text("Check Eligibility", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = viewModel::quickDemoLogin,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFD5DED9)),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Text("Quick Demo Login", color = ForestGreen, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
