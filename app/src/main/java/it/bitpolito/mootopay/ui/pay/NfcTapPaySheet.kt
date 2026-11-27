package it.bitpolito.mootopay.ui.pay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import it.bitpolito.mootopay.R
import it.bitpolito.mootopay.bip321.Bip321
import it.bitpolito.mootopay.bip321.PaymentInputParser
import it.bitpolito.mootopay.bip321.PaymentTarget
import it.bitpolito.mootopay.security.BiometricAuth
import it.bitpolito.mootopay.ui.common.MooDivider
import it.bitpolito.mootopay.ui.common.MooGradientCard
import it.bitpolito.mootopay.ui.common.MooNotice
import it.bitpolito.mootopay.ui.common.MooPill
import it.bitpolito.mootopay.ui.common.MooPrimaryButton
import it.bitpolito.mootopay.ui.common.MooSecondaryButton
import it.bitpolito.mootopay.ui.common.NoticeTone
import it.bitpolito.mootopay.ui.common.PillTone
import it.bitpolito.mootopay.ui.common.playPaymentChime
import it.bitpolito.mootopay.ui.theme.BpBlue
import it.bitpolito.mootopay.ui.theme.BpBlueInk
import it.bitpolito.mootopay.ui.theme.BpInk
import it.bitpolito.mootopay.ui.theme.BpLine
import it.bitpolito.mootopay.ui.theme.BpMuted
import it.bitpolito.mootopay.ui.theme.BpSurface
import it.bitpolito.mootopay.ui.theme.BpSurface2
import it.bitpolito.mootopay.wallet.PendingPayment
import it.bitpolito.mootopay.wallet.SendOutcome
import it.bitpolito.mootopay.wallet.WalletRepository
import java.text.NumberFormat
import kotlinx.coroutines.launch

private sealed interface TapUiState {
    data object Loading : TapUiState
    data class AmountRequired(val target: PaymentTarget) : TapUiState
    data class Confirming(
        val target: PaymentTarget,
        val amountSats: ULong,
        val feeSats: ULong,
        val authError: String? = null,
    ) : TapUiState
    data object Sending : TapUiState
    data class Sent(val amountSats: ULong) : TapUiState
    data class Pending(val payment: PendingPayment) : TapUiState
    data class Error(val message: String) : TapUiState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NfcTapPaySheet(
    uri: String,
    activity: FragmentActivity,
    onOpenInPay: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val payAuthEnabled by BiometricAuth.payAuthEnabled.collectAsState()
    val balanceSats by WalletRepository.balanceSats.collectAsState()
    val fmt = remember { NumberFormat.getIntegerInstance() }
    var uiState by remember(uri) { mutableStateOf<TapUiState>(TapUiState.Loading) }
    var authInProgress by remember(uri) { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(uri) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        WalletRepository.pendingPayment.value?.let {
            uiState = TapUiState.Pending(it)
            return@LaunchedEffect
        }
        val target = try {
            PaymentInputParser.parse(uri, fallbackAmountSats = null)
        } catch (e: Bip321.InvalidUriException) {
            uiState = TapUiState.Error(e.message ?: "Invalid payment request")
            return@LaunchedEffect
        } catch (_: Exception) {
            uiState = TapUiState.Error("Could not read payment request")
            return@LaunchedEffect
        }

        if (target.rail == PaymentTarget.Rail.ARK &&
            !WalletRepository.isValidSignetAddress(target.destination)
        ) {
            uiState = TapUiState.Error("Use a valid Signet Ark address")
            return@LaunchedEffect
        }

        val amount = target.amountSats
        if (amount == null) {
            uiState = TapUiState.AmountRequired(target)
            return@LaunchedEffect
        }
        if (amount !in 1uL..Bip321.MAX_MONEY_SATS) {
            uiState = TapUiState.Error("Invalid payment amount")
            return@LaunchedEffect
        }

        uiState = try {
            val fee = WalletRepository.estimateTargetFee(target, amount)
            TapUiState.Confirming(target, amount, fee)
        } catch (e: Bip321.InvalidUriException) {
            TapUiState.Error(e.message ?: "Invalid payment request")
        } catch (_: Exception) {
            val currentBalance = balanceSats
            if (currentBalance != null && currentBalance < amount) {
                TapUiState.Error("Insufficient balance (${fmt.format(currentBalance.toLong())} sats available)")
            } else {
                TapUiState.Error("Could not estimate the fee. Check your balance and connection.")
            }
        }
    }

    fun dispatchPayment(target: PaymentTarget, amountSats: ULong) {
        if (uiState !is TapUiState.Confirming) return
        uiState = TapUiState.Sending
        scope.launch {
            uiState = try {
                when (val outcome = WalletRepository.sendPayment(target, amountSats)) {
                    is SendOutcome.Sent -> TapUiState.Sent(outcome.amountSats)
                    is SendOutcome.Pending -> TapUiState.Pending(outcome.payment)
                    SendOutcome.Failed -> TapUiState.Error("Payment did not complete.")
                }
            } catch (_: Exception) {
                val pending = WalletRepository.pendingPayment.value
                if (pending != null) {
                    TapUiState.Pending(pending)
                } else {
                    TapUiState.Error("Could not send payment. Check your balance and connection.")
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (uiState !is TapUiState.Sending) onDismiss()
        },
        sheetState = sheetState,
        containerColor = BpSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (val s = uiState) {
                TapUiState.Loading -> {
                    Spacer(Modifier.height(12.dp))
                    CircularProgressIndicator(color = BpBlue)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Reading NFC payment request…",
                        style = MaterialTheme.typography.titleMedium,
                        color = BpBlueInk
                    )
                    Spacer(Modifier.height(16.dp))
                }

                is TapUiState.AmountRequired -> {
                    MooPill(text = "NFC tap · ${s.target.rail.badge}", tone = PillTone.ACCENT, showDot = true)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Amount required",
                        style = MaterialTheme.typography.headlineSmall,
                        color = BpBlueInk
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "This NFC tag does not specify an amount. Open Pay to enter sats.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BpMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(22.dp))
                    MooPrimaryButton(
                        text = "Open in Pay to enter amount",
                        onClick = { onOpenInPay(s.target.destination) }
                    )
                    Spacer(Modifier.height(10.dp))
                    MooSecondaryButton(text = "Cancel", onClick = onDismiss)
                }

                is TapUiState.Confirming -> {
                    val totalSats = s.amountSats + s.feeSats
                    val insufficientBalance = balanceSats != null && totalSats > balanceSats!!
                    val useBiometrics = payAuthEnabled && BiometricAuth.canAuthenticate(activity)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MooPill(text = "NFC tap", tone = PillTone.ACCENT, showDot = true)
                        MooPill(text = s.target.rail.badge, tone = PillTone.DEFAULT)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "${fmt.format(s.amountSats.toLong())} sats",
                        style = MaterialTheme.typography.displayMedium,
                        color = BpBlueInk
                    )
                    s.target.label?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = it,
                            style = MaterialTheme.typography.titleMedium,
                            color = BpMuted
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(BpSurface2)
                            .border(1.dp, BpLine, RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Estimated fee",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BpMuted
                                )
                                Text(
                                    "${fmt.format(s.feeSats.toLong())} sats",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BpBlueInk
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Total",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BpMuted
                                )
                                Text(
                                    "${fmt.format(totalSats.toLong())} sats",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BpBlueInk
                                )
                            }
                            MooDivider(modifier = Modifier.padding(vertical = 12.dp))
                            Text(
                                "Destination",
                                style = MaterialTheme.typography.labelMedium,
                                color = BpMuted
                            )
                            Spacer(Modifier.height(6.dp))
                            SelectionContainer {
                                Text(
                                    text = s.target.destination,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = BpInk,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (insufficientBalance) {
                        Spacer(Modifier.height(12.dp))
                        MooNotice(
                            "Insufficient balance (available ${fmt.format(balanceSats!!.toLong())} sats)",
                            tone = NoticeTone.DANGER
                        )
                    } else {
                        s.authError?.let {
                            Spacer(Modifier.height(12.dp))
                            MooNotice(it, tone = NoticeTone.DANGER)
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    MooPrimaryButton(
                        text = "Confirm & pay",
                        enabled = !insufficientBalance && !authInProgress,
                        onClick = {
                            if (authInProgress) return@MooPrimaryButton
                            if (useBiometrics) {
                                authInProgress = true
                                BiometricAuth.authenticate(
                                    activity = activity,
                                    title = "Authorize payment",
                                    subtitle = "Send ${fmt.format(s.amountSats.toLong())} sats via ${s.target.rail.badge}",
                                    onSuccess = {
                                        authInProgress = false
                                        dispatchPayment(s.target, s.amountSats)
                                    },
                                    onCancelOrError = { err ->
                                        authInProgress = false
                                        uiState = s.copy(authError = err)
                                    }
                                )
                            } else {
                                dispatchPayment(s.target, s.amountSats)
                            }
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(
                                    if (useBiometrics) R.drawable.ic_bp_lock else R.drawable.ic_bp_lightning
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    MooSecondaryButton(text = "Cancel", onClick = onDismiss)
                }

                TapUiState.Sending -> {
                    Spacer(Modifier.height(12.dp))
                    CircularProgressIndicator(color = BpBlue)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Sending payment…",
                        style = MaterialTheme.typography.titleLarge,
                        color = BpBlueInk
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Dispatching transfer over Signet",
                        style = MaterialTheme.typography.bodySmall,
                        color = BpMuted
                    )
                    Spacer(Modifier.height(16.dp))
                }

                is TapUiState.Sent -> {
                    LaunchedEffect(Unit) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        playPaymentChime(context)
                    }
                    MooGradientCard(cornerRadius = 24.dp, contentPadding = PaddingValues(24.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_bp_party),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text("Sent!", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "-${fmt.format(s.amountSats.toLong())} sats",
                                style = MaterialTheme.typography.displayMedium,
                                color = Color.White
                            )
                            Spacer(Modifier.height(22.dp))
                            MooPrimaryButton(text = "Done", onClick = onDismiss, inverted = true)
                        }
                    }
                }

                is TapUiState.Pending -> {
                    MooPill(text = "Payment pending", tone = PillTone.WARN, showDot = true, pulseDot = true)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Check pending payment",
                        style = MaterialTheme.typography.headlineSmall,
                        color = BpBlueInk
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${fmt.format(s.payment.amountSats.toLong())} sats payment needs status check before starting a new send.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BpMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(22.dp))
                    MooPrimaryButton(text = "Open Pay", onClick = { onOpenInPay(null) })
                    Spacer(Modifier.height(10.dp))
                    MooSecondaryButton(text = "Close", onClick = onDismiss)
                }

                is TapUiState.Error -> {
                    MooNotice(s.message, tone = NoticeTone.DANGER)
                    Spacer(Modifier.height(18.dp))
                    MooPrimaryButton(text = "Open Pay", onClick = { onOpenInPay(null) })
                    Spacer(Modifier.height(10.dp))
                    MooSecondaryButton(text = "Close", onClick = onDismiss)
                }
            }
        }
    }
}
