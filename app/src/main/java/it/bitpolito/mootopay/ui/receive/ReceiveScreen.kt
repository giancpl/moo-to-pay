package it.bitpolito.mootopay.ui.receive

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import it.bitpolito.mootopay.R
import it.bitpolito.mootopay.bip321.Bip321
import it.bitpolito.mootopay.nfc.HcePayloadStore
import it.bitpolito.mootopay.nfc.NfcAvailability
import it.bitpolito.mootopay.ui.common.MooAmountDisplay
import it.bitpolito.mootopay.ui.common.MooAmountPresets
import it.bitpolito.mootopay.ui.common.MooCard
import it.bitpolito.mootopay.ui.common.MooCleanKeypad
import it.bitpolito.mootopay.ui.common.MooGradientCard
import it.bitpolito.mootopay.ui.common.MooNotice
import it.bitpolito.mootopay.ui.common.MooPageBackground
import it.bitpolito.mootopay.ui.common.MooPill
import it.bitpolito.mootopay.ui.common.MooPrimaryButton
import it.bitpolito.mootopay.ui.common.MooQrCard
import it.bitpolito.mootopay.ui.common.MooSecondaryButton
import it.bitpolito.mootopay.ui.common.MooSegmentedTabs
import it.bitpolito.mootopay.ui.common.MooSubscreenTopBar
import it.bitpolito.mootopay.ui.common.NfcPulse
import it.bitpolito.mootopay.ui.common.NoticeTone
import it.bitpolito.mootopay.ui.common.PillTone
import it.bitpolito.mootopay.ui.common.appendSatsToken
import it.bitpolito.mootopay.ui.common.mooTextFieldColors
import it.bitpolito.mootopay.ui.common.playPaymentChime
import it.bitpolito.mootopay.ui.common.rememberQrBitmap
import it.bitpolito.mootopay.ui.theme.BpAccentLine
import it.bitpolito.mootopay.ui.theme.BpBg
import it.bitpolito.mootopay.ui.theme.BpBlue
import it.bitpolito.mootopay.ui.theme.BpBlueInk
import it.bitpolito.mootopay.ui.theme.BpBlueSoft
import it.bitpolito.mootopay.ui.theme.BpInk
import it.bitpolito.mootopay.ui.theme.BpLine
import it.bitpolito.mootopay.ui.theme.BpMuted
import it.bitpolito.mootopay.ui.theme.BpSuccess
import it.bitpolito.mootopay.ui.theme.BpSurface
import it.bitpolito.mootopay.ui.theme.BpSurface2
import java.text.NumberFormat

private enum class ReceiveMode { ARK, LIGHTNING }

@Composable
fun ReceiveScreen(
    onBack: () -> Unit,
    isAppUnlocked: Boolean = true,
    vm: ReceiveViewModel = viewModel()
) {
    val state by vm.state.collectAsState()
    val active = state as? ReceiveViewModel.State.Active
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    DisposableEffect(lifecycle, active, isAppUnlocked) {
        if (!isAppUnlocked || active == null) {
            HcePayloadStore.clear()
            return@DisposableEffect onDispose { HcePayloadStore.clear() }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (isAppUnlocked && vm.state.value == active) HcePayloadStore.publish(active.uri)
                }
                Lifecycle.Event.ON_PAUSE -> HcePayloadStore.clear()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            HcePayloadStore.publish(active.uri)
        }
        onDispose {
            lifecycle.removeObserver(observer)
            HcePayloadStore.clear()
        }
    }

    val close = {
        HcePayloadStore.clear()
        onBack()
    }

    val canStepBackToForm = state is ReceiveViewModel.State.Active ||
        state is ReceiveViewModel.State.Address ||
        state is ReceiveViewModel.State.Lightning
    BackHandler(enabled = canStepBackToForm) {
        HcePayloadStore.clear()
        vm.backToEditing()
    }

    Scaffold(
        containerColor = BpBg,
        topBar = {
            MooSubscreenTopBar(
                title = "Receive",
                backLabel = if (canStepBackToForm) "Edit" else "Home",
                onBack = {
                    if (canStepBackToForm) {
                        HcePayloadStore.clear()
                        vm.backToEditing()
                    } else {
                        close()
                    }
                }
            )
        }
    ) { padding ->
        MooPageBackground {
            AnimatedContent(
                targetState = state,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "receiveState",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) { s ->
                val centerVertically = s is ReceiveViewModel.State.Generating ||
                    s is ReceiveViewModel.State.Received ||
                    s is ReceiveViewModel.State.Error
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = if (centerVertically) Arrangement.Center else Arrangement.Top
                ) {
                    when (s) {
                        is ReceiveViewModel.State.Editing -> ReceiveForm(
                            onReady = vm::arm,
                            onShowAddress = { sats, label -> vm.showAddress(sats, label) },
                            onCreateLightning = vm::createLightning
                        )
                        ReceiveViewModel.State.Generating -> {
                            CircularProgressIndicator(color = BpBlue)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "Preparing payment request…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BpMuted
                            )
                        }
                        is ReceiveViewModel.State.Active -> ReceiveActive(s, onCancel = {
                            HcePayloadStore.clear()
                            vm.backToEditing()
                        })
                        is ReceiveViewModel.State.Address -> ReceiveAddress(s, onCancel = vm::backToEditing)
                        is ReceiveViewModel.State.Lightning -> ReceiveLightning(s, onCancel = vm::backToEditing)
                        is ReceiveViewModel.State.Received -> ReceiveSuccess(s, onDone = close)
                        is ReceiveViewModel.State.Error -> ReceiveError(s.message, onRetry = vm::backToEditing)
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun ReceiveForm(
    onReady: (ULong, String?) -> Unit,
    onShowAddress: (ULong?, String?) -> Unit,
    onCreateLightning: (ULong, String?) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var mode by remember { mutableStateOf(ReceiveMode.ARK) }
    var amountText by remember { mutableStateOf("") }
    var labelText by remember { mutableStateOf("") }
    var showNoteDialog by remember { mutableStateOf(false) }

    val amountSats = amountText.toULongOrNull()?.takeIf { it in 1uL..Bip321.MAX_MONEY_SATS }
    val label = labelText.ifBlank { null }

    if (showNoteDialog) {
        var draft by remember(labelText) { mutableStateOf(labelText) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            containerColor = BpSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    if (mode == ReceiveMode.ARK) "Payment note" else "Invoice description",
                    style = MaterialTheme.typography.titleLarge,
                    color = BpBlueInk
                )
            },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(80) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Optional note") },
                    shape = RoundedCornerShape(12.dp),
                    colors = mooTextFieldColors(),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    labelText = draft.trim()
                    showNoteDialog = false
                }) {
                    Text("Save", color = BpBlue, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    labelText = ""
                    showNoteDialog = false
                }) {
                    Text("Clear", color = BpMuted)
                }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MooSegmentedTabs(
            options = listOf("Ark · NFC", "Lightning"),
            selectedIndex = mode.ordinal,
            onSelect = { idx ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                mode = if (idx == 0) ReceiveMode.ARK else ReceiveMode.LIGHTNING
            }
        )

        Spacer(Modifier.height(14.dp))

        MooAmountDisplay(
            amountText = amountText,
            emptyHint = if (mode == ReceiveMode.ARK) "Enter amount to request" else "Enter invoice amount",
            bottomSlot = {
                val noteShape = RoundedCornerShape(99.dp)
                Box(
                    modifier = Modifier
                        .clip(noteShape)
                        .background(if (label != null) BpBlueSoft else BpSurface)
                        .border(1.dp, if (label != null) BpAccentLine else BpLine, noteShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showNoteDialog = true
                        }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label?.let { "✎ $it" } ?: "+ Add note",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (label != null) BpBlue else BpMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        )

        Spacer(Modifier.height(10.dp))

        MooAmountPresets(
            amountText = amountText,
            onSelect = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                amountText = it
            }
        )

        Spacer(Modifier.height(10.dp))

        MooCleanKeypad(
            onDigit = { token -> amountText = appendSatsToken(amountText, token) },
            onBackspace = {
                if (amountText.isNotEmpty()) amountText = amountText.dropLast(1)
            },
            onClearAll = { amountText = "" }
        )

        Spacer(Modifier.height(14.dp))

        if (mode == ReceiveMode.ARK) {
            MooPrimaryButton(
                text = "Ready for NFC tap",
                enabled = amountSats != null,
                onClick = { onReady(amountSats!!, label) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_bp_cow),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            Spacer(Modifier.height(4.dp))
            TextButton(
                enabled = amountText.isBlank() || amountSats != null,
                onClick = { onShowAddress(amountSats, label) }
            ) {
                Text(
                    text = if (amountSats != null) "Or show Ark address QR" else "Or show Ark address (any amount)",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = BpBlue
                )
            }
        } else {
            MooPrimaryButton(
                text = "Create Lightning invoice",
                enabled = amountSats != null,
                onClick = { onCreateLightning(amountSats!!, label) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_bp_lightning),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun ReceiveActive(state: ReceiveViewModel.State.Active, onCancel: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val qr = rememberQrBitmap(state.uri)
    val fmt = remember { NumberFormat.getIntegerInstance() }

    var nfcState by remember { mutableStateOf(NfcAvailability.check(context)) }
    var showQr by remember(state.uri) { mutableStateOf(nfcState != NfcAvailability.State.READY) }
    var copied by remember(state.uri) { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val updated = NfcAvailability.check(context)
                if (nfcState != NfcAvailability.State.READY && updated == NfcAvailability.State.READY) {
                    showQr = false
                } else if (updated != NfcAvailability.State.READY) {
                    showQr = true
                }
                nfcState = updated
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val nfcReady = nfcState == NfcAvailability.State.READY

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${fmt.format(state.amountSats.toLong())} sats",
            style = MaterialTheme.typography.displayMedium,
            color = BpBlueInk,
            textAlign = TextAlign.Center
        )
        state.label?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.titleMedium,
                color = BpMuted,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(10.dp))
        WaitingForPaymentRow()

        Spacer(Modifier.height(22.dp))

        AnimatedContent(
            targetState = showQr || !nfcReady,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            label = "receiveQrOrNfc"
        ) { showingQr ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!showingQr) {
                    NfcPulse(size = 216.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Hold payer's phone near yours",
                        style = MaterialTheme.typography.titleMedium,
                        color = BpBlueInk,
                        textAlign = TextAlign.Center
                    )
                } else {
                    MooQrCard(
                        bitmap = qr,
                        contentDescription = "Payment request QR code",
                        qrSize = 212.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                clipboard.setText(AnnotatedString(state.uri))
                                copied = true
                            }
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = when {
                            copied -> "Payment request copied"
                            nfcReady -> "Scan QR to pay · Tap QR to copy (NFC active)"
                            else -> "Scan QR to pay · Tap QR to copy"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (copied) BpBlue else BpMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        when (nfcState) {
            NfcAvailability.State.DISABLED -> {
                Spacer(Modifier.height(16.dp))
                MooNotice("NFC is off — the other phone can't tap you.", tone = NoticeTone.WARN)
                Spacer(Modifier.height(10.dp))
                MooSecondaryButton(
                    text = "Open NFC settings",
                    height = 48.dp,
                    onClick = { context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
                )
            }
            NfcAvailability.State.NO_HARDWARE -> {
                Spacer(Modifier.height(14.dp))
                MooNotice("This device has no NFC — let the payer scan the QR code.", tone = NoticeTone.INFO)
            }
            NfcAvailability.State.READY -> Unit
        }

        Spacer(Modifier.height(26.dp))

        if (nfcReady) {
            MooSecondaryButton(
                text = if (showQr) "Back to NFC tap" else "Show QR code",
                onClick = { showQr = !showQr }
            )
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            TextButton(onClick = { sharePaymentDetails(context, state.uri) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_bp_share),
                    contentDescription = null,
                    tint = BpBlue,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Share", style = MaterialTheme.typography.labelLarge, color = BpBlue)
            }
            TextButton(onClick = onCancel) {
                Text("Edit amount", style = MaterialTheme.typography.labelLarge, color = BpMuted)
            }
        }
    }
}

@Composable
private fun ReceiveLightning(state: ReceiveViewModel.State.Lightning, onCancel: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val fmt = remember { NumberFormat.getIntegerInstance() }
    val qr = rememberQrBitmap("LIGHTNING:${state.invoice.uppercase()}")
    var copied by remember { mutableStateOf(false) }

    Spacer(Modifier.height(4.dp))
    MooPill(text = "Lightning · BOLT11", tone = PillTone.ACCENT, showDot = true, pulseDot = true)
    Spacer(Modifier.height(10.dp))
    Text(
        text = "${fmt.format(state.amountSats.toLong())} sats",
        style = MaterialTheme.typography.displayMedium,
        color = BpBlueInk
    )
    state.description?.let {
        Spacer(Modifier.height(4.dp))
        Text(
            text = it,
            style = MaterialTheme.typography.titleMedium,
            color = BpMuted
        )
    }
    if (state.feeSats > 0uL) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Claim fee: ${fmt.format(state.feeSats.toLong())} sats",
            style = MaterialTheme.typography.bodySmall,
            color = BpMuted
        )
    }

    Spacer(Modifier.height(16.dp))
    MooQrCard(
        bitmap = qr,
        contentDescription = "Lightning invoice QR code",
        qrSize = 204.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                clipboard.setText(AnnotatedString(state.invoice))
                copied = true
            }
    )
    Spacer(Modifier.height(12.dp))
    WaitingForPaymentRow()
    Spacer(Modifier.height(12.dp))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BpSurface2)
            .border(1.dp, BpLine, RoundedCornerShape(14.dp))
    ) {
        SelectionContainer {
            Text(
                text = state.invoice,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = BpInk,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(14.dp)
            )
        }
    }

    Spacer(Modifier.height(16.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MooPrimaryButton(
            text = if (copied) "Copied!" else "Copy invoice",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                clipboard.setText(AnnotatedString(state.invoice))
                copied = true
            },
            modifier = Modifier.weight(1f)
        )
        MooSecondaryButton(
            text = "Share",
            onClick = { sharePaymentDetails(context, state.invoice) },
            modifier = Modifier.weight(1f),
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_bp_share),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        )
    }
    Spacer(Modifier.height(10.dp))
    Text(
        text = "Waiting for payment — funds claim automatically into Ark.",
        style = MaterialTheme.typography.bodySmall,
        color = BpMuted,
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(12.dp))
    TextButton(onClick = onCancel) {
        Text("Edit amount", style = MaterialTheme.typography.labelLarge, color = BpMuted)
    }
}

@Composable
private fun ReceiveAddress(state: ReceiveViewModel.State.Address, onCancel: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val qr = rememberQrBitmap(state.uri)
    val fmt = remember { NumberFormat.getIntegerInstance() }
    var copied by remember { mutableStateOf(false) }

    Spacer(Modifier.height(4.dp))
    Text(
        text = "Your Ark address",
        style = MaterialTheme.typography.headlineSmall,
        color = BpBlueInk
    )
    Spacer(Modifier.height(8.dp))
    MooPill(
        text = if (state.amountSats != null)
            "${fmt.format(state.amountSats.toLong())} sats" +
                (state.label?.let { " · $it" } ?: "")
        else "Any amount",
        tone = PillTone.DEFAULT
    )
    Spacer(Modifier.height(16.dp))

    MooQrCard(
        bitmap = qr,
        contentDescription = "Ark address QR code",
        qrSize = 204.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                clipboard.setText(AnnotatedString(state.address))
                copied = true
            }
    )
    Spacer(Modifier.height(16.dp))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BpSurface2)
            .border(1.dp, BpLine, RoundedCornerShape(14.dp))
    ) {
        SelectionContainer {
            Text(
                text = state.address,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = BpInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(14.dp)
            )
        }
    }

    Spacer(Modifier.height(16.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MooPrimaryButton(
            text = if (copied) "Copied!" else "Copy address",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                clipboard.setText(AnnotatedString(state.address))
                copied = true
            },
            modifier = Modifier.weight(1f)
        )
        MooSecondaryButton(
            text = "Share",
            onClick = {
                val details = if (state.amountSats != null || state.label != null) state.uri else state.address
                sharePaymentDetails(context, details)
            },
            modifier = Modifier.weight(1f),
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_bp_share),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        )
    }
    Spacer(Modifier.height(10.dp))
    Text(
        text = "Paste this address into signet.2nd.dev or the sender's wallet.",
        style = MaterialTheme.typography.bodySmall,
        color = BpMuted,
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(12.dp))
    TextButton(onClick = onCancel) {
        Text("Back", style = MaterialTheme.typography.labelLarge, color = BpMuted)
    }
}

@Composable
private fun WaitingForPaymentRow() {
    val pulse = rememberInfiniteTransition(label = "waitingPulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "waitingDotAlpha"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(BpSuccess.copy(alpha = dotAlpha))
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Waiting for payment…",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = BpSuccess
        )
    }
}

private fun sharePaymentDetails(context: Context, details: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, details)
    }
    context.startActivity(Intent.createChooser(send, null))
}

@Composable
private fun ReceiveSuccess(state: ReceiveViewModel.State.Received, onDone: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val fmt = remember { NumberFormat.getIntegerInstance() }
    LaunchedEffect(Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        playPaymentChime(context)
    }

    MooGradientCard(cornerRadius = 24.dp, contentPadding = PaddingValues(28.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.18f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bp_party),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Received!",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "+${fmt.format(state.amountSats)} sats",
                style = MaterialTheme.typography.displayMedium,
                color = Color.White
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Settling into Ark in the background",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f)
            )
            Spacer(Modifier.height(26.dp))
            MooPrimaryButton(text = "Done", onClick = onDone, inverted = true)
        }
    }
}

@Composable
private fun ReceiveError(message: String, onRetry: () -> Unit) {
    MooCard(cornerRadius = 22.dp, contentPadding = PaddingValues(24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Something went wrong",
                style = MaterialTheme.typography.headlineSmall,
                color = BpBlueInk
            )
            Spacer(Modifier.height(12.dp))
            MooNotice(message, tone = NoticeTone.DANGER)
            Spacer(Modifier.height(22.dp))
            MooPrimaryButton(text = "Try again", onClick = onRetry)
        }
    }
}
