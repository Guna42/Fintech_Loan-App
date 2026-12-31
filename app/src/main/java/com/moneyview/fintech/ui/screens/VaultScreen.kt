package com.moneyview.fintech.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyview.fintech.data.network.ApiTrafficEntry
import com.moneyview.fintech.ui.theme.DangerRed
import com.moneyview.fintech.ui.theme.EmeraldContainer
import com.moneyview.fintech.ui.theme.ForestGreen
import com.moneyview.fintech.ui.theme.SlateInk
import com.moneyview.fintech.ui.theme.SlateMuted
import com.moneyview.fintech.ui.theme.SoftTileGrey
import com.moneyview.fintech.ui.theme.SurfaceBg

@Composable
fun VaultScreen(
    biometricEnabled: Boolean,
    encryptedCiphertext: String?,
    decryptedPlaintext: String?,
    apiTrafficLogs: List<ApiTrafficEntry>,
    onToggleBiometric: (Boolean) -> Unit,
    onBiometricVerify: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onLogout: () -> Unit
) {
    var revealedToken by remember { mutableStateOf<String?>(null) }
    var bioError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceBg)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Android Keystore Card (Forest Green)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ForestGreen)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = Color.White)
                        Text("Android Keystore Vault", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Hardware-backed AES-256-GCM encryption via CryptoKeystoreHelper.java.",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.22f))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Stored Ciphertext", color = Color.White.copy(alpha = 0.7f), fontSize = 10.5.sp)
                        Text(
                            text = encryptedCiphertext?.take(72)?.plus("...") ?: "No encrypted token stored",
                            color = Color(0xFFFDE68A),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }

                    revealedToken?.let { plain ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Decrypted Plaintext", color = SlateMuted, fontSize = 10.5.sp)
                            Text(plain, color = SlateInk, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                        }
                    }

                    bioError?.let {
                        Text(it, color = Color(0xFFFECACA), fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            bioError = null
                            if (revealedToken != null) {
                                revealedToken = null
                            } else {
                                onBiometricVerify(
                                    { revealedToken = decryptedPlaintext ?: "No session token" },
                                    { err -> bioError = err }
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = ForestGreen),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null)
                        Text(if (revealedToken != null) " Hide Token" else " Decrypt with Biometric", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Security Controls
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE7ECE9))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Biometric App Lock", fontWeight = FontWeight.Bold, color = SlateInk)
                            Text("BIOMETRIC_STRONG | DEVICE_CREDENTIAL", fontSize = 11.5.sp, color = SlateMuted)
                        }
                        Switch(checked = biometricEnabled, onCheckedChange = onToggleBiometric)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SoftTileGrey)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = ForestGreen)
                        Text("FLAG_SECURE blocks screenshots on MPIN dialog.", fontSize = 12.sp, color = SlateInk)
                    }

                    OutlinedButton(
                        onClick = onLogout,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFD5DED9)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = DangerRed)
                        Text(" Sign Out & Wipe Session", color = DangerRed, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Architecture Summary
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE7ECE9))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ARCHITECTURE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SlateMuted, letterSpacing = 0.7.sp)
                    StackRow("core-finance (Java)", "BigDecimal EMI, FOIR & APR")
                    StackRow("core-upi-sdk (Java)", "Idempotent PSP Callback SDK")
                    StackRow("core-security (Java/Kt)", "Keystore AES-GCM + Biometric")
                    StackRow("core-data (Kotlin)", "Retrofit + Room + callbackFlow")
                }
            }
        }

        // Live HTTP Traffic
        item {
            Text(
                "RETROFIT TRAFFIC (${apiTrafficLogs.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = SlateMuted,
                letterSpacing = 0.7.sp
            )
        }

        if (apiTrafficLogs.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE7ECE9)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        "Use Loans, UPI, Gold, or FD to inspect live HTTP requests here.",
                        modifier = Modifier.padding(14.dp),
                        fontSize = 12.sp,
                        color = SlateMuted
                    )
                }
            }
        } else {
            items(apiTrafficLogs, key = { it.id }) { log ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE7ECE9)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "${log.method} ${log.endpoint} → ${log.statusCode} (${log.durationMs}ms)",
                            fontWeight = FontWeight.Bold,
                            color = if (log.statusCode in 200..299) ForestGreen else DangerRed,
                            fontSize = 11.5.sp
                        )
                        log.idempotencyKey?.let {
                            Text("Idempotency: ${it.take(18)}...", fontSize = 10.5.sp, color = SlateMuted)
                        }
                        if (log.responseBody.isNotBlank()) {
                            Text(log.responseBody.take(150), fontSize = 10.5.sp, color = SlateInk)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StackRow(module: String, desc: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(module, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ForestGreen)
        Text(desc, fontSize = 11.5.sp, color = SlateMuted)
    }
}
