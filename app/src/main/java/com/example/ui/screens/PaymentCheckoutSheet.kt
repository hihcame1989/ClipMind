package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PaymentMethodType
import com.example.data.PaymentRecord
import com.example.data.UiState
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.LocalClipMindGradients

// Configurable merchant placeholder details — replace with your real Algérie Poste RIP/CCP before publishing.
private const val MERCHANT_BARIDIMOB_RIP_PLACEHOLDER = "00799999000000000000"
private const val MERCHANT_BARIDIMOB_CCP_PLACEHOLDER = "0000000000 Clé 00"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentCheckoutSheet(
    method: PaymentMethodType,
    referenceCode: String,
    strings: AppStrings,
    paymentActionState: UiState<String>,
    payments: List<PaymentRecord>,
    onCreateChargilyIntent: (PaymentMethodType, String) -> Unit,
    onSubmitBaridiMobProof: (referenceCode: String, txRef: String, note: String) -> Unit,
    onOpenCheckoutUrl: (String) -> Unit,
    onCopyMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val gradients = LocalClipMindGradients.current

    val isBaridiMob = method == PaymentMethodType.BARIDIMOB
    val totalSteps = if (isBaridiMob) 3 else 2

    var step by remember(method, referenceCode) { mutableIntStateOf(1) }
    var txRefInput by remember(method, referenceCode) { mutableStateOf("") }
    var noteInput by remember(method, referenceCode) { mutableStateOf("") }
    var validationError by remember(method, referenceCode) { mutableStateOf<String?>(null) }

    val matchingRecord = remember(payments, referenceCode, paymentActionState) {
        val createdId = (paymentActionState as? UiState.Success)?.data
        payments.firstOrNull { pay ->
            (createdId != null && pay.id == createdId) ||
                (referenceCode.isNotBlank() && pay.referenceCode == referenceCode)
        }
    }

    val effectiveStep = if (paymentActionState is UiState.Success || matchingRecord != null) {
        totalSteps
    } else {
        step
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Step indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isBaridiMob) Icons.Outlined.AccountBalance else Icons.Rounded.Payment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = when (method) {
                                PaymentMethodType.EDAHABIA -> strings.methodEdahabia
                                PaymentMethodType.CIB -> strings.methodCib
                                PaymentMethodType.BARIDIMOB -> strings.methodBaridiMob
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${strings.checkoutStepLabel} $effectiveStep / $totalSteps · ${strings.lifetimePrice}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Progress dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (i in 1..totalSteps) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .background(
                                color = if (i <= effectiveStep) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(999.dp)
                            )
                    )
                }
            }

            if (isBaridiMob) {
                when (effectiveStep) {
                    1 -> {
                        Text(
                            text = strings.baridiMobStep1Title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        // Explicit placeholder warning banner
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.baridiMobPlaceholderNotice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        CopyableDetailRow(
                            label = strings.baridiMobRipLabel,
                            value = MERCHANT_BARIDIMOB_RIP_PLACEHOLDER,
                            copyContentDescription = strings.copyLabel,
                            testTag = "baridimob_copy_rip_button",
                            onCopy = {
                                clipboard.setText(AnnotatedString(MERCHANT_BARIDIMOB_RIP_PLACEHOLDER))
                                onCopyMessage(strings.copiedMsg)
                            }
                        )

                        CopyableDetailRow(
                            label = strings.baridiMobCcpLabel,
                            value = MERCHANT_BARIDIMOB_CCP_PLACEHOLDER,
                            copyContentDescription = strings.copyLabel,
                            testTag = "baridimob_copy_ccp_button",
                            onCopy = {
                                clipboard.setText(AnnotatedString(MERCHANT_BARIDIMOB_CCP_PLACEHOLDER))
                                onCopyMessage(strings.copiedMsg)
                            }
                        )

                        CopyableDetailRow(
                            label = strings.referenceCodeLabel,
                            value = referenceCode,
                            copyContentDescription = strings.copyLabel,
                            testTag = "baridimob_copy_ref_button",
                            onCopy = {
                                clipboard.setText(AnnotatedString(referenceCode))
                                onCopyMessage(strings.copiedMsg)
                            }
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = strings.baridiMobAmountNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.baridiMobInstructions,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        GradientPrimaryButton(
                            text = strings.baridiMobPaidNextBtn,
                            icon = Icons.Outlined.ReceiptLong,
                            onClick = { step = 2 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("baridimob_next_step_button")
                        )
                    }

                    2 -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { step = 1 },
                                modifier = Modifier.testTag("baridimob_back_step_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = strings.backLabel
                                )
                            }
                            Text(
                                text = strings.baridiMobStep2Title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        CopyableDetailRow(
                            label = strings.referenceCodeLabel,
                            value = referenceCode,
                            copyContentDescription = strings.copyLabel,
                            testTag = "baridimob_step2_copy_ref",
                            onCopy = {
                                clipboard.setText(AnnotatedString(referenceCode))
                                onCopyMessage(strings.copiedMsg)
                            }
                        )

                        OutlinedTextField(
                            value = txRefInput,
                            onValueChange = {
                                txRefInput = it.take(80)
                                validationError = null
                            },
                            label = { Text(strings.baridiMobTxRefLabel) },
                            placeholder = { Text(strings.baridiMobTxRefPlaceholder) },
                            isError = validationError != null,
                            supportingText = validationError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("baridimob_tx_ref_input")
                        )

                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it.take(240) },
                            label = { Text(strings.baridiMobNoteLabel) },
                            placeholder = { Text(strings.baridiMobNotePlaceholder) },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("baridimob_note_input")
                        )

                        if (paymentActionState is UiState.Error) {
                            Text(
                                text = paymentActionState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        GradientPrimaryButton(
                            text = strings.baridiMobSubmitBtn,
                            icon = Icons.Rounded.CheckCircle,
                            isLoading = paymentActionState is UiState.Loading,
                            onClick = {
                                val trimmed = txRefInput.trim()
                                if (trimmed.length < 4) {
                                    validationError = strings.baridiMobTxRefError
                                } else {
                                    onSubmitBaridiMobProof(
                                        referenceCode,
                                        trimmed,
                                        noteInput.trim()
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("baridimob_submit_proof_button")
                        )
                    }

                    else -> {
                        PaymentSubmittedStep(
                            title = strings.baridiMobStep3Title,
                            note = strings.baridiMobVerificationNote,
                            statusLabel = localizedPaymentStatus(
                                matchingRecord?.status ?: "AWAITING_VERIFICATION",
                                strings
                            ),
                            statusColor = if (matchingRecord?.status == "PAID") {
                                gradients.successAccent
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            referenceCode = matchingRecord?.referenceCode?.ifBlank { referenceCode } ?: referenceCode,
                            transactionReference = matchingRecord?.transactionReference?.ifBlank { txRefInput.trim() }
                                ?: txRefInput.trim(),
                            checkoutUrl = "",
                            strings = strings,
                            onCopy = {
                                clipboard.setText(AnnotatedString(referenceCode))
                                onCopyMessage(strings.copiedMsg)
                            },
                            onOpenCheckoutUrl = onOpenCheckoutUrl,
                            onClose = onDismiss
                        )
                    }
                }
            } else {
                // Chargily Pay (EDAHABIA / CIB) 2-step flow
                when (effectiveStep) {
                    1 -> {
                        Text(
                            text = strings.checkoutConfirmTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = strings.lifetimePlanName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = strings.lifetimePrice,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = strings.chargilyWebhookNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        CopyableDetailRow(
                            label = strings.referenceCodeLabel,
                            value = referenceCode,
                            copyContentDescription = strings.copyLabel,
                            testTag = "chargily_copy_ref_button",
                            onCopy = {
                                clipboard.setText(AnnotatedString(referenceCode))
                                onCopyMessage(strings.copiedMsg)
                            }
                        )

                        if (paymentActionState is UiState.Error) {
                            Text(
                                text = paymentActionState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        GradientPrimaryButton(
                            text = strings.checkoutCreateIntentBtn,
                            icon = Icons.Rounded.Payment,
                            isLoading = paymentActionState is UiState.Loading,
                            onClick = { onCreateChargilyIntent(method, referenceCode) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chargily_confirm_intent_button")
                        )
                    }

                    else -> {
                        val liveUrl = matchingRecord?.checkoutUrl.orEmpty()
                        PaymentSubmittedStep(
                            title = strings.checkoutAwaitingWebhookTitle,
                            note = if (liveUrl.isNotBlank()) {
                                strings.chargilyWebhookNote
                            } else {
                                strings.backendNotConfiguredNote
                            },
                            statusLabel = localizedPaymentStatus(
                                matchingRecord?.status ?: "PENDING",
                                strings
                            ),
                            statusColor = if (matchingRecord?.status == "PAID") {
                                gradients.successAccent
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            referenceCode = matchingRecord?.referenceCode?.ifBlank { referenceCode } ?: referenceCode,
                            transactionReference = "",
                            checkoutUrl = liveUrl,
                            strings = strings,
                            onCopy = {
                                clipboard.setText(AnnotatedString(referenceCode))
                                onCopyMessage(strings.copiedMsg)
                            },
                            onOpenCheckoutUrl = onOpenCheckoutUrl,
                            onClose = onDismiss
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyableDetailRow(
    label: String,
    value: String,
    copyContentDescription: String,
    testTag: String,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            }
            IconButton(
                onClick = onCopy,
                modifier = Modifier.testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = copyContentDescription,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun PaymentSubmittedStep(
    title: String,
    note: String,
    statusLabel: String,
    statusColor: androidx.compose.ui.graphics.Color,
    referenceCode: String,
    transactionReference: String,
    checkoutUrl: String,
    strings: AppStrings,
    onCopy: () -> Unit,
    onOpenCheckoutUrl: (String) -> Unit,
    onClose: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.HourglassTop,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = statusColor.copy(alpha = 0.16f)
        ) {
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = statusColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }

        CopyableDetailRow(
            label = strings.referenceCodeLabel,
            value = referenceCode,
            copyContentDescription = strings.copyLabel,
            testTag = "checkout_result_copy_ref",
            onCopy = onCopy
        )

        if (transactionReference.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = strings.baridiMobTxRefLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = transactionReference,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (checkoutUrl.startsWith("https://") || checkoutUrl.startsWith("http://")) {
            GradientPrimaryButton(
                text = strings.checkoutOpenGatewayBtn,
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                onClick = { onOpenCheckoutUrl(checkoutUrl) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chargily_open_url_button")
            )
        }

        OutlinedButton(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("checkout_close_button")
        ) {
            Text(text = strings.closeBtn)
        }
    }
}

fun localizedPaymentStatus(rawStatus: String, strings: AppStrings): String = when (rawStatus) {
    "PENDING" -> strings.statusPending
    "AWAITING_VERIFICATION" -> strings.statusAwaitingVerification
    "PAID" -> strings.statusPaid
    "REJECTED", "FAILED" -> strings.statusRejected
    else -> rawStatus
}
