package com.moneyview.fintech.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ContactPage
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyview.fintech.R
import com.moneyview.fintech.data.local.ActiveLoanEntity
import com.moneyview.fintech.data.local.GoldHoldingEntity
import com.moneyview.fintech.data.local.UserProfileEntity
import com.moneyview.fintech.finance.EligibilityEngine
import com.moneyview.fintech.finance.MoneyUtils
import com.moneyview.fintech.ui.theme.BrandAmberBg
import com.moneyview.fintech.ui.theme.BrandAmberText
import com.moneyview.fintech.ui.theme.BrandOrange
import com.moneyview.fintech.ui.theme.BrandPurple
import com.moneyview.fintech.ui.theme.CardBorder
import com.moneyview.fintech.ui.theme.EmeraldContainer
import com.moneyview.fintech.ui.theme.EmeraldDark
import com.moneyview.fintech.ui.theme.EmeraldPrimary
import com.moneyview.fintech.ui.theme.ForestGreen
import com.moneyview.fintech.ui.theme.ForestGreenDark
import com.moneyview.fintech.ui.theme.GoldAccent
import com.moneyview.fintech.ui.theme.GoldContainer
import com.moneyview.fintech.ui.theme.SlateInk
import com.moneyview.fintech.ui.theme.SlateMuted
import com.moneyview.fintech.ui.theme.SoftTileGrey
import com.moneyview.fintech.ui.theme.SurfaceBg
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun HomeDashboardScreen(
    profile: UserProfileEntity?,
    eligibility: EligibilityEngine.EligibilityResult?,
    activeLoan: ActiveLoanEntity?,
    goldHolding: GoldHoldingEntity?,
    liveGoldPrice: BigDecimal,
    statusBanner: String?,
    onNavigateLoans: () -> Unit,
    onNavigateUpi: () -> Unit,
    onNavigateWealth: () -> Unit,
    onNavigateVault: () -> Unit,
    onAddBankMoney: (Long) -> Unit,
    onWithdrawEwa: (Long) -> Unit,
    onDismissBanner: () -> Unit
) {
    val creditScore = profile?.creditScore ?: 774
    val gramsOwned = BigDecimal(goldHolding?.totalGramsMilli ?: 0L)
        .divide(BigDecimal("10000"), 4, RoundingMode.DOWN)
    val goldValue = MoneyUtils.scaleCurrency(gramsOwned.multiply(liveGoldPrice))

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val pillScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.85f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "scanPillScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceBg)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 92.dp)
        ) {
            // 1. Forest Green Hero Header with crisp Personal Loan card & user's hero.png
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(320)) + slideInVertically(tween(360)) { -it / 6 }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(ForestGreen, ForestGreenDark)
                                )
                            )
                            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 22.dp)
                    ) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                // Hero banner artwork anchored nicely on the right
                                Image(
                                    painter = painterResource(id = R.drawable.hero_banner),
                                    contentDescription = "Personal loan offer",
                                    contentScale = ContentScale.Crop,
                                    alignment = Alignment.TopCenter,
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .fillMaxHeight()
                                        .width(172.dp)
                                )

                                // Smooth white fade overlay so headline text stays razor sharp
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                colorStops = arrayOf(
                                                    0.0f to Color.White,
                                                    0.50f to Color.White,
                                                    0.68f to Color.White.copy(alpha = 0.72f),
                                                    1.0f to Color.Transparent
                                                )
                                            )
                                        )
                                )

                                // Left concise offer copy & CTA
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .fillMaxWidth(0.66f)
                                        .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(EmeraldContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.VerifiedUser,
                                                contentDescription = null,
                                                tint = ForestGreen,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                        Text(
                                            text = if (activeLoan != null) "ACTIVE LOAN" else "PERSONAL LOAN",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ForestGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Spacer(Modifier.height(6.dp))

                                    Text(
                                        text = if (activeLoan != null) {
                                            "${MoneyUtils.formatPaise(activeLoan.principalPaise)}\n${activeLoan.paidInstallments}/${activeLoan.tenureMonths} EMIs Paid"
                                        } else if (eligibility?.isEligible == true) {
                                            "Get up to\n${MoneyUtils.formatInr(eligibility.maxLoanAmount)}"
                                        } else {
                                            "Get up to\n₹10,00,000"
                                        },
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = SlateInk,
                                        lineHeight = 27.sp
                                    )

                                    Text(
                                        text = if (activeLoan != null) "Track & pay on time" else "In 10 mins • Zero paperwork",
                                        fontSize = 11.sp,
                                        color = SlateMuted
                                    )

                                    Spacer(Modifier.height(10.dp))

                                    Button(
                                        onClick = onNavigateLoans,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = ForestGreen),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Text(
                                            text = if (activeLoan != null) "Pay EMI" else "Apply now",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Optional status toast banner
            statusBanner?.let { msg ->
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = EmeraldContainer),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                msg,
                                modifier = Modifier.weight(1f),
                                color = EmeraldDark,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = onDismissBanner) { Text("OK", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }

            // 2. MONEYVIEW UPI Card
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(400, delayMillis = 80)) + slideInVertically(tween(400, delayMillis = 80)) { it / 8 }
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "MONEYVIEW UPI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateInk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(BrandAmberBg)
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Stars,
                                        contentDescription = null,
                                        tint = BrandAmberText,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Pay EMI & earn ₹10",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BrandAmberText
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                UpiShortcut(Icons.Rounded.ContactPage, "Pay contact", onNavigateUpi)
                                UpiShortcut(Icons.AutoMirrored.Rounded.ReceiptLong, "Pay bills", onNavigateUpi)
                                UpiShortcut(Icons.Rounded.GridView, "My UPI", onNavigateUpi)
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SoftTileGrey)
                                    .clickable(onClick = onNavigateUpi)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("UPI ID:", fontSize = 11.5.sp, color = SlateMuted)
                                    Text(
                                        "arjun@moneyview",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlateInk
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("POWERED BY", fontSize = 7.sp, color = SlateMuted, letterSpacing = 0.5.sp)
                                    Text("UPI▸", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = SlateInk)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Bold Two-Column Feature Cards (Purple + Terracotta Orange)
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(420, delayMillis = 150)) + slideInVertically(tween(420, delayMillis = 150)) { it / 8 }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BoldAccentTile(
                            modifier = Modifier.weight(1f),
                            background = BrandPurple,
                            badgeLabel = "Fixed Deposit",
                            badgeIcon = Icons.Rounded.Shield,
                            subtitle = "Insured bank FDs up to",
                            headline = "9.0% p.a.",
                            footnote = "DICGC ₹5L insured",
                            ctaText = "Book FD",
                            onClick = onNavigateWealth
                        )
                        BoldAccentTile(
                            modifier = Modifier.weight(1f),
                            background = BrandOrange,
                            badgeLabel = "Credit Tracker",
                            badgeIcon = Icons.Rounded.Stars,
                            subtitle = "Personalized score tips",
                            headline = "$creditScore / 900",
                            footnote = "FOIR ${eligibility?.foirUsedPercent ?: "14.1"}% used",
                            ctaText = "Check score",
                            onClick = onNavigateLoans
                        )
                    }
                }
            }

            // 4. MY PRODUCTS Section
            item {
                Text(
                    text = "MY PRODUCTS",
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted,
                    fontSize = 11.sp
                )
            }

            item {
                ProductRowCard(
                    icon = Icons.Rounded.Stars,
                    iconBg = GoldContainer,
                    iconTint = GoldAccent,
                    title = "GOLD LOCKER",
                    primaryValue = MoneyUtils.formatInrExact(goldValue),
                    rightMeta = "Weight ${gramsOwned.toPlainString()} g",
                    rightAction = "Add more",
                    onClick = onNavigateWealth
                )
            }

            item {
                ProductRowCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    iconBg = EmeraldContainer,
                    iconTint = EmeraldPrimary,
                    title = "HDFC BANK ••4821",
                    primaryValue = MoneyUtils.formatPaise(profile?.bankBalancePaise ?: 25_000_00L),
                    rightMeta = "Linked A/c",
                    rightAction = "+ Add ₹10k",
                    onClick = { onAddBankMoney(10_000L) }
                )
            }

            item {
                val maxEwa = eligibility?.earnedWageLimit ?: BigDecimal("25000")
                val withdrawn = MoneyUtils.paiseToRupees(profile?.ewaWithdrawnPaise ?: 0L)
                val available = (maxEwa - withdrawn).max(BigDecimal.ZERO)

                ProductRowCard(
                    icon = Icons.Rounded.Bolt,
                    iconBg = EmeraldContainer,
                    iconTint = ForestGreen,
                    title = "SALARY ADVANCE",
                    primaryValue = MoneyUtils.formatInr(available),
                    rightMeta = "0% interest",
                    rightAction = if (available >= BigDecimal("5000")) "Draw ₹5k" else "Used",
                    onClick = { if (available >= BigDecimal("5000")) onWithdrawEwa(5000L) }
                )
            }

            // 5. EXPLORE MORE Section
            item {
                Text(
                    text = "EXPLORE MORE",
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted,
                    fontSize = 11.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Card(
                        modifier = Modifier
                            .weight(1.25f)
                            .clickable(onClick = onNavigateVault),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                                Text("Security\nVault", fontWeight = FontWeight.Bold, color = SlateInk, lineHeight = 18.sp)
                                Text("Keystore & Biometric", fontSize = 10.5.sp, color = SlateMuted)
                                Spacer(Modifier.height(2.dp))
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = ForestGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EmeraldContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = ForestGreen,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(0.75f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = SlateMuted.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            "4.7 ★ Play store",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateMuted
                        )
                        Text(
                            "Trusted finance",
                            fontSize = 10.sp,
                            color = SlateMuted.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        // Floating Centered "Scan & Pay" Pill Button with spring entrance
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
                .scale(pillScale)
                .clickable(onClick = onNavigateUpi),
            shape = CircleShape,
            color = ForestGreen,
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.QrCodeScanner,
                    contentDescription = "Scan & Pay",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "Scan & Pay",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp
                )
            }
        }
    }
}

@Composable
private fun UpiShortcut(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SoftTileGrey),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = BrandOrange, modifier = Modifier.size(22.dp))
        }
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = SlateInk
        )
    }
}

@Composable
private fun BoldAccentTile(
    modifier: Modifier = Modifier,
    background: Color,
    badgeLabel: String,
    badgeIcon: ImageVector,
    subtitle: String,
    headline: String,
    footnote: String,
    ctaText: String,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = background),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(badgeIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
                Text(
                    badgeLabel,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                Text(
                    headline,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Text(footnote, color = Color.White.copy(alpha = 0.8f), fontSize = 10.5.sp)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(ctaText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = background,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductRowCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    primaryValue: String,
    rightMeta: String,
    rightAction: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelSmall,
                    color = ForestGreen,
                    fontSize = 10.sp
                )
                Text(
                    primaryValue,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = SlateInk
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(SoftTileGrey)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(rightMeta, fontSize = 10.sp, color = SlateMuted)
                }
                Text(
                    rightAction,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ForestGreen
                )
            }
        }
    }
}
