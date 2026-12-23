package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ClipMindFooter
import com.example.ui.components.ExplainerScene
import com.example.ui.components.ExplainerVideoCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.PlatformChipsRow
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.LocalClipMindGradients

@Composable
fun LandingScreen(
    strings: AppStrings,
    onStartNow: () -> Unit,
    onTryDemo: () -> Unit,
    onOpenPricing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradients = LocalClipMindGradients.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(gradients.heroGlowGradient),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 780.dp)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Hero Brand & Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.heroBadge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Modern Cartoon Hero Banner (creator + AI robot transforming film into reels)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(225.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(1.5.dp, gradients.cardBorderGradient, RoundedCornerShape(28.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_mascot_hero),
                        contentDescription = strings.heroTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0x110E1326),
                                        Color(0x330E1326),
                                        Color(0xCC0E1326)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.clipmind_logo_fg),
                                contentDescription = strings.appName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                            )
                            Text(
                                text = strings.platformsLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.94f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xDD10B981)
                        ) {
                            Text(
                                text = "Viral 96/100",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = strings.heroTitle,
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = strings.heroSubtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.widthIn(max = 600.dp)
                )

                Spacer(Modifier.height(20.dp))

                // CTA Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GradientPrimaryButton(
                        text = strings.ctaStartNow,
                        onClick = onStartNow,
                        icon = Icons.Rounded.RocketLaunch,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_start_button")
                    )
                    OutlinedButton(
                        onClick = onTryDemo,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("hero_demo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = strings.ctaTryDemo,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                PlatformChipsRow(
                    platforms = listOf("TikTok", "Instagram Reels", "YouTube Shorts")
                )

                Spacer(Modifier.height(30.dp))

                // Two Explainer Videos: (1) Paid Workflow, (2) How to Pay
                SectionHeader(title = strings.explainerSectionTitle)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.explainerSectionSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 600.dp)
                )
                Spacer(Modifier.height(14.dp))

                val paidScenes = remember(strings.paidVideoScenes) {
                    val images = listOf(
                        R.drawable.img_mascot_workspace,
                        R.drawable.img_mascot_steps,
                        R.drawable.img_explainer_paid_cut,
                        R.drawable.img_mascot_hero
                    )
                    val accents = listOf(
                        Color(0xFF8B5CF6),
                        Color(0xFF38BDF8),
                        Color(0xFF10B981),
                        Color(0xFFA78BFA)
                    )
                    val icons = listOf(
                        Icons.Rounded.VideoLibrary,
                        Icons.Outlined.AutoAwesome,
                        Icons.Rounded.ContentCut,
                        Icons.Rounded.Download
                    )
                    strings.paidVideoScenes.mapIndexed { i, text ->
                        ExplainerScene(
                            imageRes = images.getOrElse(i) { R.drawable.img_explainer_paid_cut },
                            accent = accents.getOrElse(i) { Color(0xFF8B5CF6) },
                            icon = icons.getOrElse(i) { Icons.Rounded.PlayArrow },
                            text = text
                        )
                    }
                }

                val paymentScenes = remember(strings.paymentVideoScenes) {
                    val images = listOf(
                        R.drawable.img_lifetime_prism,
                        R.drawable.img_explainer_payment,
                        R.drawable.img_thumb_creator,
                        R.drawable.img_explainer_paid_cut
                    )
                    val accents = listOf(
                        Color(0xFFF59E0B),
                        Color(0xFF8B5CF6),
                        Color(0xFF38BDF8),
                        Color(0xFF10B981)
                    )
                    val icons = listOf(
                        Icons.Outlined.CreditCard,
                        Icons.Rounded.Payments,
                        Icons.Rounded.ReceiptLong,
                        Icons.Rounded.Verified
                    )
                    strings.paymentVideoScenes.mapIndexed { i, text ->
                        ExplainerScene(
                            imageRes = images.getOrElse(i) { R.drawable.img_explainer_payment },
                            accent = accents.getOrElse(i) { Color(0xFF10B981) },
                            icon = icons.getOrElse(i) { Icons.Rounded.CheckCircle },
                            text = text
                        )
                    }
                }

                ExplainerVideoCard(
                    title = strings.videoPaidTitle,
                    subtitle = strings.videoPaidSubtitle,
                    scenes = paidScenes,
                    strings = strings,
                    testTagPrefix = "landing_video_paid"
                )

                Spacer(Modifier.height(14.dp))

                ExplainerVideoCard(
                    title = strings.videoPaymentTitle,
                    subtitle = strings.videoPaymentSubtitle,
                    scenes = paymentScenes,
                    strings = strings,
                    testTagPrefix = "landing_video_payment"
                )

                Spacer(Modifier.height(30.dp))

                // Visual Cartoon Storytelling: How It Works in 3 Steps
                SectionHeader(title = strings.howItWorksTitle)
                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.dp, gradients.cardBorderGradient, RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_mascot_steps),
                        contentDescription = strings.howItWorksTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StepCard(
                        number = "1",
                        badgeColor = Color(0xFF8B5CF6),
                        icon = Icons.Outlined.Link,
                        title = strings.step1Title,
                        desc = strings.step1Desc
                    )
                    StepCard(
                        number = "2",
                        badgeColor = Color(0xFF38BDF8),
                        icon = Icons.Outlined.AutoAwesome,
                        title = strings.step2Title,
                        desc = strings.step2Desc
                    )
                    StepCard(
                        number = "3",
                        badgeColor = Color(0xFF10B981),
                        icon = Icons.Rounded.Download,
                        title = strings.step3Title,
                        desc = strings.step3Desc
                    )
                }

                Spacer(Modifier.height(32.dp))

                // Key Features Bento Grid
                SectionHeader(title = strings.featuresTitle)
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FeatureCard(
                            icon = Icons.Rounded.TrendingUp,
                            accent = Color(0xFF10B981),
                            title = strings.feat1Title,
                            desc = strings.feat1Desc,
                            modifier = Modifier.weight(1f)
                        )
                        FeatureCard(
                            icon = Icons.Outlined.Translate,
                            accent = Color(0xFF38BDF8),
                            title = strings.feat2Title,
                            desc = strings.feat2Desc,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FeatureCard(
                            icon = Icons.Outlined.CreditCard,
                            accent = Color(0xFFA78BFA),
                            title = strings.feat3Title,
                            desc = strings.feat3Desc,
                            modifier = Modifier.weight(1f)
                        )
                        FeatureCard(
                            icon = Icons.Outlined.CloudDone,
                            accent = Color(0xFFF59E0B),
                            title = strings.feat4Title,
                            desc = strings.feat4Desc,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))

                // Pricing Preview Card
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, gradients.cardBorderGradient, RoundedCornerShape(26.dp))
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(136.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_lifetime_prism),
                                contentDescription = strings.lifetimePlanName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0x330E1326), Color(0xDD0E1326))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = strings.pricingBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFA78BFA)
                                )
                                Text(
                                    text = "${strings.lifetimePlanName} — ${strings.lifetimePrice}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = strings.lifetimeOneTime,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(10.dp))
                            strings.lifetimePerks.take(3).forEach { perk ->
                                Row(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = gradients.successAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = perk,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GradientPrimaryButton(
                                    text = strings.payWithChargilyBtn,
                                    onClick = onOpenPricing,
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .testTag("landing_pricing_cta")
                                )
                                OutlinedButton(
                                    onClick = onTryDemo,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .height(52.dp)
                                        .testTag("landing_pricing_demo_button")
                                ) {
                                    Text(
                                        text = strings.navDemo,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(32.dp))

                // FAQ Accordion
                SectionHeader(title = strings.faqTitle)
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    strings.faqs.forEachIndexed { idx, faq ->
                        var expanded by remember { mutableStateOf(idx == 0) }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { expanded = !expanded }
                                .testTag("faq_item_$idx")
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = faq.question,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                AnimatedVisibility(visible = expanded) {
                                    Text(
                                        text = faq.answer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                ClipMindFooter(strings = strings)
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun StepCard(
    number: String,
    badgeColor: Color,
    icon: ImageVector,
    title: String,
    desc: String
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.16f))
                    .border(1.5.dp, badgeColor.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = number,
                    tint = badgeColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FeatureCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    desc: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
