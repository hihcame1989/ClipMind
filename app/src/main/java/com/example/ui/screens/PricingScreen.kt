package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PaymentMethodType
import com.example.data.PaymentRecord
import com.example.data.PlanStatus
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.generatePaymentReference
import com.example.ui.components.ClipMindFooter
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.LocalClipMindGradients

@Composable
fun PricingScreen(
    strings: AppStrings,
    isSignedIn: Boolean,
    profile: UserProfile?,
    paymentsState: UiState<List<PaymentRecord>>,
    paymentActionState: UiState<String>,
    onStartChargilyCheckout: (PaymentMethodType, String) -> Unit,
    onSubmitBaridiMobProof: (referenceCode: String, txRef: String, note: String) -> Unit,
    onClearPaymentAction: () -> Unit,
    onOpenCheckoutUrl: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onRequireSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradients = LocalClipMindGradients.current
    var selectedMethod by remember { mutableStateOf(PaymentMethodType.EDAHABIA) }
    var activeCheckoutRef by remember { mutableStateOf<String?>(null) }
    val isLifetime = profile?.parsedPlan == PlanStatus.LIFETIME
    val recentPayments = (paymentsState as? UiState.Success)?.data.orEmpty()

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
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = strings.pricingBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = strings.pricingTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.pricingSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(20.dp))

                // Lifetime Access Flagship Card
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
                                .height(150.dp)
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
                                            listOf(Color(0x33090D16), Color(0xDD090D16))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(18.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = null,
                                        tint = Color(0xFFA78BFA),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = strings.lifetimePlanName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = strings.lifetimePrice,
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = strings.lifetimeOneTime,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Column(modifier = Modifier.padding(20.dp)) {
                            strings.lifetimePerks.forEach { perk ->
                                Row(
                                    modifier = Modifier.padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = gradients.successAccent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = perk,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            Spacer(Modifier.height(18.dp))

                            if (isLifetime) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = gradients.successAccent.copy(alpha = 0.16f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = gradients.successAccent
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = strings.planActiveLifetime,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = gradients.successAccent
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = strings.selectPaymentMethod,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(10.dp))

                                PaymentMethodOption(
                                    title = strings.methodEdahabia,
                                    subtitle = strings.methodEdahabiaSub,
                                    icon = Icons.Outlined.CreditCard,
                                    selected = selectedMethod == PaymentMethodType.EDAHABIA,
                                    onClick = { selectedMethod = PaymentMethodType.EDAHABIA },
                                    modifier = Modifier.testTag("payment_method_edahabia")
                                )
                                Spacer(Modifier.height(8.dp))
                                PaymentMethodOption(
                                    title = strings.methodCib,
                                    subtitle = strings.methodCibSub,
                                    icon = Icons.Outlined.CreditCard,
                                    selected = selectedMethod == PaymentMethodType.CIB,
                                    onClick = { selectedMethod = PaymentMethodType.CIB },
                                    modifier = Modifier.testTag("payment_method_cib")
                                )
                                Spacer(Modifier.height(8.dp))
                                PaymentMethodOption(
                                    title = strings.methodBaridiMob,
                                    subtitle = strings.methodBaridiMobSub,
                                    icon = Icons.Outlined.AccountBalance,
                                    selected = selectedMethod == PaymentMethodType.BARIDIMOB,
                                    onClick = { selectedMethod = PaymentMethodType.BARIDIMOB },
                                    modifier = Modifier.testTag("payment_method_baridimob")
                                )

                                Spacer(Modifier.height(16.dp))

                                val ctaLabel = when {
                                    !isSignedIn -> strings.signIn
                                    selectedMethod == PaymentMethodType.BARIDIMOB -> strings.payWithBaridiMobBtn
                                    else -> strings.payWithChargilyBtn
                                }

                                GradientPrimaryButton(
                                    text = ctaLabel,
                                    icon = if (selectedMethod == PaymentMethodType.BARIDIMOB) {
                                        Icons.Outlined.AccountBalance
                                    } else {
                                        Icons.Rounded.Payment
                                    },
                                    onClick = {
                                        if (isSignedIn) {
                                            onClearPaymentAction()
                                            val prefix = if (selectedMethod == PaymentMethodType.BARIDIMOB) "BM" else "CM"
                                            activeCheckoutRef = generatePaymentReference(prefix)
                                        } else {
                                            onRequireSignIn()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("proceed_payment_button")
                                )

                                Spacer(Modifier.height(12.dp))
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (selectedMethod == PaymentMethodType.BARIDIMOB) {
                                            strings.baridiMobVerificationNote
                                        } else {
                                            strings.chargilyWebhookNote
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Bounded Recent Payment History
                if (recentPayments.isNotEmpty()) {
                    Spacer(Modifier.height(22.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.recentPaymentsTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        recentPayments.take(10).forEach { pay ->
                            val statusColor = when (pay.status) {
                                "PAID" -> gradients.successAccent
                                "REJECTED", "FAILED" -> MaterialTheme.colorScheme.error
                                "AWAITING_VERIFICATION" -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (pay.checkoutUrl.isNotBlank()) {
                                            onOpenCheckoutUrl(pay.checkoutUrl)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (pay.provider == "BARIDIMOB") {
                                                "BaridiMob"
                                            } else {
                                                "Chargily Pay · ${pay.paymentMethod}"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = buildString {
                                                append("${pay.amountDzd} DZD")
                                                if (pay.referenceCode.isNotBlank()) {
                                                    append(" · ${pay.referenceCode}")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = if (pay.referenceCode.isNotBlank()) FontFamily.Monospace else FontFamily.Default,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (pay.transactionReference.isNotBlank()) {
                                            Text(
                                                text = "ID: ${pay.transactionReference}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = statusColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = localizedPaymentStatus(pay.status, strings),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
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

    val openRef = activeCheckoutRef
    if (isSignedIn && openRef != null) {
        PaymentCheckoutSheet(
            method = selectedMethod,
            referenceCode = openRef,
            strings = strings,
            paymentActionState = paymentActionState,
            payments = recentPayments,
            onCreateChargilyIntent = { method, ref ->
                onStartChargilyCheckout(method, ref)
            },
            onSubmitBaridiMobProof = { ref, txRef, note ->
                onSubmitBaridiMobProof(ref, txRef, note)
            },
            onOpenCheckoutUrl = onOpenCheckoutUrl,
            onCopyMessage = onShowMessage,
            onDismiss = {
                activeCheckoutRef = null
                onClearPaymentAction()
            }
        )
    }
}

@Composable
private fun PaymentMethodOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RadioButton(selected = selected, onClick = onClick)
        }
    }
}
