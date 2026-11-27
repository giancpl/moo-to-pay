package it.bitpolito.mootopay.ui.pay

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import it.bitpolito.mootopay.R
import it.bitpolito.mootopay.bip321.PaymentInputParser
import it.bitpolito.mootopay.bip321.PaymentTarget
import it.bitpolito.mootopay.nfc.NfcReaderController
import it.bitpolito.mootopay.security.BiometricAuth
import it.bitpolito.mootopay.ui.common.MooAmountDisplay
import it.bitpolito.mootopay.ui.common.MooAmountPresets
import it.bitpolito.mootopay.ui.common.MooCard
import it.bitpolito.mootopay.ui.common.MooCleanKeypad
import it.bitpolito.mootopay.ui.common.MooDivider
import it.bitpolito.mootopay.ui.common.MooGradientCard
import it.bitpolito.mootopay.ui.common.MooNotice
import it.bitpolito.mootopay.ui.common.MooPageBackground
import it.bitpolito.mootopay.ui.common.MooPill
import it.bitpolito.mootopay.ui.common.MooPrimaryButton
import it.bitpolito.mootopay.ui.common.MooSecondaryButton
import it.bitpolito.mootopay.ui.common.MooSubscreenTopBar
import it.bitpolito.mootopay.ui.common.NfcPulse
import it.bitpolito.mootopay.ui.common.NoticeTone
import it.bitpolito.mootopay.ui.common.PillTone
import it.bitpolito.mootopay.ui.common.appendSatsToken
import it.bitpolito.mootopay.ui.common.mooTextFieldColors
import it.bitpolito.mootopay.ui.common.playPaymentChime
import it.bitpolito.mootopay.ui.theme.BpAccentLine
import it.bitpolito.mootopay.ui.theme.BpBg
import it.bitpolito.mootopay.ui.theme.BpBlue
import it.bitpolito.mootopay.ui.theme.BpBlueInk
import it.bitpolito.mootopay.ui.theme.BpBlueSoft
import it.bitpolito.mootopay.ui.theme.BpInk
import it.bitpolito.mootopay.ui.theme.BpLine
import it.bitpolito.mootopay.ui.theme.BpMuted
import it.bitpolito.mootopay.ui.theme.BpSurface
import it.bitpolito.mootopay.ui.theme.BpSurface2
import it.bitpolito.mootopay.wallet.WalletRepository
import java.text.NumberFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayScreen(
    nfcReader: NfcReaderController,
    onBack: () -> Unit,
    isAppUnlocked: Boolean = true,
    initialPrefill: String? = null,
    onPrefillConsumed: () -> Unit = {},
    vm: PayViewModel = viewModel()
) {
    val state by vm.state.collectAsState()
    val readHint by vm.readHint.collectAsState()
    val manualError by vm.manualError.collectAsState()
    val prefilledInput by vm.prefilledInput.collectAsState()
    val estimating by vm.estimating.collectAsState()
    val paymentDataStale by vm.paymentDataStale.collectAsState()
    val payAuthEnabled by BiometricAuth.payAuthEnabled.collectAsState()
    val balanceSats by WalletRepository.balanceSats.collectAsState()
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val haptic = LocalHapticFeedback.current

    var showQrScanner by remember { mutableStateOf(false) }
    var pendingOpenScanner by remember { mutableStateOf(false) }
    var cameraPermissionError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill != null) {
            vm.openManualEntry(initialPrefill)
            onPrefillConsumed()
        }
    }

    LaunchedEffect(state) {
        if (state !is PayViewModel.State.Scanning) {
            showQrScanner = false
        }
    }

    BackHandler(enabled = state is PayViewModel.State.Scanning && showQrScanner) {
        showQrScanner = false
    }

    BackHandler(enabled = state is PayViewModel.State.ManualEntry) {
        vm.backToScanning()
    }

    var lastBackdropState by remember { mutableStateOf<PayViewModel.State>(PayViewModel.State.Scanning) }
    val displayState = if (state is PayViewModel.State.Confirming) {
        lastBackdropState
    } else {
        lastBackdropState = state
        state
    }

    val hasCameraHardware = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            cameraPermissionError = null
            if (pendingOpenScanner) showQrScanner = true
        } else {
            cameraPermissionError = "Camera permission is needed to scan QR codes."
        }
        pendingOpenScanner = false
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scanning = isAppUnlocked && state == PayViewModel.State.Scanning
    DisposableEffect(lifecycle, nfcReader, scanning) {
        if (!scanning) return@DisposableEffect onDispose {}
        var reading = false
        fun startReading() {
            if (reading) return
            reading = true
            nfcReader.start(
                onUri = {
                    if (reading) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        vm.onUriRead(it)
                    }
                },
                onError = { if (reading) vm.onReadError(it) }
            )
        }

        fun stopReading() {
            if (!reading) return
            reading = false
            nfcReader.stop()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> startReading()
                Lifecycle.Event.ON_PAUSE -> stopReading()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            startReading()
        }
        onDispose {
            lifecycle.removeObserver(observer)
            stopReading()
        }
    }

    Scaffold(
        containerColor = BpBg,
        topBar = {
            MooSubscreenTopBar(
                title = "Pay",
                backLabel = when {
                    state is PayViewModel.State.ManualEntry -> "Back"
                    state is PayViewModel.State.Scanning && showQrScanner -> "NFC"
                    else -> "Home"
                },
                onBack = {
                    when {
                        state is PayViewModel.State.ManualEntry -> vm.backToScanning()
                        state is PayViewModel.State.Scanning && showQrScanner -> showQrScanner = false
                        else -> onBack()
                    }
                }
            )
        }
    ) { padding ->
        MooPageBackground {
            AnimatedContent(
                targetState = displayState,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "payState",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) { s ->
                val centerVertically = s is PayViewModel.State.Sending ||
                    s is PayViewModel.State.Sent ||
                    s is PayViewModel.State.Pending ||
                    s is PayViewModel.State.Error
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = if (centerVertically) Arrangement.Center else Arrangement.Top
                ) {
                    if (estimating && (s is PayViewModel.State.Scanning || s is PayViewModel.State.ManualEntry)) {
                        MooPill(
                            text = "Preparing payment…",
                            tone = PillTone.ACCENT,
                            showDot = true,
                            pulseDot = true
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    when (s) {
                        is PayViewModel.State.Scanning -> PayScanning(
                            availability = nfcReader.availability(),
                            readHint = readHint ?: cameraPermissionError,
                            hasCameraHardware = hasCameraHardware,
                            showQrScanner = showQrScanner && hasCameraHardware && hasCameraPermission,
                            scannerPaused = state !is PayViewModel.State.Scanning,
                            onOpenQrScanner = {
                                cameraPermissionError = null
                                if (hasCameraPermission) {
                                    showQrScanner = true
                                } else {
                                    pendingOpenScanner = true
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            onCloseQrScanner = { showQrScanner = false },
                            onQr = { raw ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.onUriRead(raw)
                            },
                            onEnableNfc = {
                                context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                            },
                            onPasteAddress = { vm.openManualEntry(null) }
                        )
                        is PayViewModel.State.ManualEntry -> PayManualEntry(
                            initialInput = prefilledInput,
                            balanceSats = balanceSats,
                            error = manualError,
                            estimating = estimating,
                            onSubmit = vm::onManualSubmit,
                            onBack = vm::backToScanning
                        )
                        is PayViewModel.State.Sending -> {
                            MooCard(cornerRadius = 22.dp, contentPadding = PaddingValues(32.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(color = BpBlue)
                                    Spacer(Modifier.height(18.dp))
                                    Text(
                                        "Sending payment…",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = BpBlueInk
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Dispatching payment over Signet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BpMuted
                                    )
                                }
                            }
                        }
                        is PayViewModel.State.Sent -> PaySuccess(s, paymentDataStale, onDone = onBack)
                        is PayViewModel.State.Pending -> PayPending(s, vm::checkPending, onBack)
                        is PayViewModel.State.Error -> PayError(s.message, onRetry = vm::retry, onBack = onBack)
                        is PayViewModel.State.Confirming -> Unit
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    (state as? PayViewModel.State.Confirming)?.let { confirming ->
        ModalBottomSheet(
            onDismissRequest = vm::cancel,
            containerColor = BpSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            ConfirmPaymentSheet(
                state = confirming,
                balanceSats = balanceSats,
                payAuthEnabled = payAuthEnabled,
                activity = activity,
                onConfirm = vm::confirm,
                onCancel = vm::cancel
            )
        }
    }
}

@Composable
private fun PayScanning(
    availability: NfcReaderController.Availability,
    readHint: String?,
    hasCameraHardware: Boolean,
    showQrScanner: Boolean,
    scannerPaused: Boolean,
    onOpenQrScanner: () -> Unit,
    onCloseQrScanner: () -> Unit,
    onQr: (String) -> Unit,
    onEnableNfc: () -> Unit,
    onPasteAddress: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val windowInfo = LocalWindowInfo.current
    var clipText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            clipText = clipboard.getText()?.text?.trim()
        }
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                clipText = clipboard.getText()?.text?.trim()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val detectedClipboard = remember(clipText) {
        val raw = clipText?.takeIf { it.isNotBlank() } ?: return@remember null
        runCatching { PaymentInputParser.parse(raw, null) }
            .getOrNull()
            ?.takeIf {
                it.rail != PaymentTarget.Rail.ARK || WalletRepository.isValidSignetAddress(it.destination)
            }
            ?.let { raw to it }
    }

    AnimatedContent(
        targetState = showQrScanner,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
        label = "payScanMode"
    ) { scanningQr ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!scanningQr) {
                val nfcReady = availability == NfcReaderController.Availability.READY
                Spacer(Modifier.height(10.dp))
                MooPill(
                    text = when (availability) {
                        NfcReaderController.Availability.READY -> "NFC ready"
                        NfcReaderController.Availability.DISABLED -> "NFC off"
                        NfcReaderController.Availability.NO_HARDWARE -> "QR & manual"
                    },
                    tone = when (availability) {
                        NfcReaderController.Availability.READY -> PillTone.ACCENT
                        NfcReaderController.Availability.DISABLED -> PillTone.WARN
                        NfcReaderController.Availability.NO_HARDWARE -> PillTone.DEFAULT
                    },
                    showDot = true,
                    pulseDot = nfcReady
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = when (availability) {
                        NfcReaderController.Availability.READY -> "Tap to pay"
                        NfcReaderController.Availability.DISABLED -> "NFC is turned off"
                        NfcReaderController.Availability.NO_HARDWARE -> "Pay via QR or address"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = BpBlueInk,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))

                when (availability) {
                    NfcReaderController.Availability.READY -> {
                        NfcPulse(size = 216.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Hold your phone near the receiver",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BpMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                    NfcReaderController.Availability.DISABLED -> {
                        MooCard(cornerRadius = 22.dp, contentPadding = PaddingValues(20.dp)) {
                            Text(
                                text = "Turn on NFC in Android settings to tap phones together, or scan a QR code below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BpMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(14.dp))
                            MooSecondaryButton(text = "Open NFC settings", height = 48.dp, onClick = onEnableNfc)
                        }
                    }
                    NfcReaderController.Availability.NO_HARDWARE -> {
                        MooCard(cornerRadius = 22.dp, contentPadding = PaddingValues(20.dp)) {
                            Text(
                                text = "This device has no NFC hardware. Scan a QR code or paste an address.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BpMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                readHint?.let {
                    Spacer(Modifier.height(14.dp))
                    MooNotice(it, tone = NoticeTone.DANGER)
                }

                detectedClipboard?.let { (rawClip, target) ->
                    Spacer(Modifier.height(16.dp))
                    ClipboardPayCard(
                        target = target,
                        onClick = { onQr(rawClip) }
                    )
                }

                Spacer(Modifier.height(26.dp))
                if (hasCameraHardware) {
                    MooPrimaryButton(text = "Scan QR code", onClick = onOpenQrScanner)
                    Spacer(Modifier.height(10.dp))
                    MooSecondaryButton(text = "Enter address or invoice", onClick = onPasteAddress)
                } else {
                    MooPrimaryButton(text = "Enter address or invoice", onClick = onPasteAddress)
                }
            } else {
                Spacer(Modifier.height(4.dp))
                MooPill(
                    text = if (availability == NfcReaderController.Availability.READY) "QR + NFC ready" else "QR scanner",
                    tone = PillTone.ACCENT,
                    showDot = true,
                    pulseDot = true
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Scan QR code",
                    style = MaterialTheme.typography.headlineSmall,
                    color = BpBlueInk
                )
                Spacer(Modifier.height(14.dp))

                MooCard(
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.width(292.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(268.dp)
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        QrScanner(
                            onQr = onQr,
                            paused = scannerPaused,
                            modifier = Modifier.fillMaxSize()
                        )
                        ScannerCornerBrackets(modifier = Modifier.fillMaxSize())
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (availability == NfcReaderController.Availability.READY)
                        "Point at Ark, Lightning, or Signet QR (NFC stays active)"
                    else
                        "Point camera at Ark, Lightning, or Signet QR",
                    style = MaterialTheme.typography.bodySmall,
                    color = BpMuted,
                    textAlign = TextAlign.Center
                )

                readHint?.let {
                    Spacer(Modifier.height(12.dp))
                    MooNotice(it, tone = NoticeTone.DANGER)
                }

                detectedClipboard?.let { (rawClip, target) ->
                    Spacer(Modifier.height(14.dp))
                    ClipboardPayCard(
                        target = target,
                        onClick = { onQr(rawClip) }
                    )
                }

                Spacer(Modifier.height(18.dp))
                MooSecondaryButton(text = "Back to NFC tap", onClick = onCloseQrScanner)
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onPasteAddress) {
                    Text(
                        "Enter address or invoice",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = BpBlue
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannerCornerBrackets(modifier: Modifier = Modifier) {
    val scanTransition = rememberInfiniteTransition(label = "qrScanBeam")
    val scanProgress by scanTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.86f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "qrScanProgress"
    )

    Canvas(modifier = modifier) {
        val inset = 16.dp.toPx()
        val leg = 26.dp.toPx()
        val stroke = 3.5.dp.toPx()
        val w = size.width
        val h = size.height

        val beamY = h * scanProgress
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, BpBlue, Color.Transparent)
            ),
            start = Offset(inset + 6.dp.toPx(), beamY),
            end = Offset(w - inset - 6.dp.toPx(), beamY),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        drawLine(BpBlue, Offset(inset, inset), Offset(inset + leg, inset), stroke, StrokeCap.Round)
        drawLine(BpBlue, Offset(inset, inset), Offset(inset, inset + leg), stroke, StrokeCap.Round)

        drawLine(BpBlue, Offset(w - inset - leg, inset), Offset(w - inset, inset), stroke, StrokeCap.Round)
        drawLine(BpBlue, Offset(w - inset, inset), Offset(w - inset, inset + leg), stroke, StrokeCap.Round)

        drawLine(BpBlue, Offset(inset, h - inset), Offset(inset + leg, h - inset), stroke, StrokeCap.Round)
        drawLine(BpBlue, Offset(inset, h - inset - leg), Offset(inset, h - inset), stroke, StrokeCap.Round)

        drawLine(BpBlue, Offset(w - inset - leg, h - inset), Offset(w - inset, h - inset), stroke, StrokeCap.Round)
        drawLine(BpBlue, Offset(w - inset, h - inset - leg), Offset(w - inset, h - inset), stroke, StrokeCap.Round)
    }
}

@Composable
private fun ClipboardPayCard(
    target: PaymentTarget,
    onClick: () -> Unit,
) {
    val fmt = remember { NumberFormat.getIntegerInstance() }
    MooCard(
        highlighted = true,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MooPill(text = target.rail.badge, tone = PillTone.ACCENT)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = target.amountSats?.let { "${fmt.format(it.toLong())} sats" }
                            ?: "Pay from clipboard",
                        style = MaterialTheme.typography.titleMedium,
                        color = BpBlueInk
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = target.destination,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = BpMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(BpBlueSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Pay",
                    tint = BpBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PayManualEntry(
    initialInput: String?,
    balanceSats: ULong?,
    error: String?,
    estimating: Boolean,
    onSubmit: (String, ULong?) -> Unit,
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val fmt = remember { NumberFormat.getIntegerInstance() }

    var addressText by remember(initialInput) { mutableStateOf(initialInput ?: "") }
    var amountText by remember { mutableStateOf("") }
    var destError by remember(addressText) { mutableStateOf<String?>(null) }
    var amountStep by remember(initialInput) { mutableStateOf(!initialInput.isNullOrBlank()) }

    val parsedPreview = remember(addressText) {
        runCatching { PaymentInputParser.parse(addressText, null) }
            .getOrNull()
            ?.takeIf {
                it.rail != PaymentTarget.Rail.ARK || WalletRepository.isValidSignetAddress(it.destination)
            }
    }
    val lockedAmount = parsedPreview?.amountSats
    val enteredAmount = amountText.toULongOrNull()?.takeIf { it > 0uL }
    val effectiveAmount = lockedAmount ?: enteredAmount

    BackHandler(enabled = amountStep && initialInput.isNullOrBlank()) {
        amountStep = false
    }

    AnimatedContent(
        targetState = amountStep,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
        label = "payManualStep"
    ) { isAmountStep ->
        if (!isAmountStep) {
            MooCard(cornerRadius = 22.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Send to",
                        style = MaterialTheme.typography.headlineSmall,
                        color = BpBlueInk
                    )
                    parsedPreview?.let {
                        MooPill(text = it.rail.badge, tone = PillTone.DEFAULT, showDot = true)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Paste an Ark address (tark1…), Lightning invoice (lntbs… / user@domain), or Signet address (tb1…).",
                    style = MaterialTheme.typography.bodySmall,
                    color = BpMuted
                )
                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = addressText,
                    onValueChange = { addressText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Destination or invoice") },
                    shape = RoundedCornerShape(14.dp),
                    colors = mooTextFieldColors(),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    minLines = 3,
                    trailingIcon = {
                        TextButton(onClick = { clipboard.getText()?.let { addressText = it.text.trim() } }) {
                            Text("Paste", style = MaterialTheme.typography.labelLarge, color = BpBlue)
                        }
                    }
                )

                val displayDestError = destError ?: error
                displayDestError?.let {
                    Spacer(Modifier.height(12.dp))
                    MooNotice(it, tone = NoticeTone.DANGER)
                }

                Spacer(Modifier.height(20.dp))
                MooPrimaryButton(
                    text = if (estimating) "Preparing…" else "Continue",
                    enabled = !estimating && addressText.isNotBlank(),
                    onClick = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        val target = try {
                            PaymentInputParser.parse(addressText, fallbackAmountSats = null)
                        } catch (e: it.bitpolito.mootopay.bip321.Bip321.InvalidUriException) {
                            destError = e.message ?: "Invalid payment request"
                            return@MooPrimaryButton
                        } catch (_: Exception) {
                            destError = "Could not validate the payment request"
                            return@MooPrimaryButton
                        }
                        if (target.rail == PaymentTarget.Rail.ARK &&
                            !WalletRepository.isValidSignetAddress(target.destination)
                        ) {
                            destError = "Use a valid Signet Ark address"
                            return@MooPrimaryButton
                        }
                        val amt = target.amountSats
                        if (amt != null) {
                            onSubmit(addressText, amt)
                        } else {
                            amountStep = true
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
                MooSecondaryButton(text = "Back", onClick = onBack)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Compact destination pill bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BpSurface2)
                        .border(1.dp, BpLine, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        parsedPreview?.let {
                            MooPill(text = it.rail.badge, tone = PillTone.DEFAULT)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = addressText.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = BpInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelMedium,
                        color = BpBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (initialInput.isNullOrBlank()) amountStep = false else onBack()
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                MooAmountDisplay(
                    amountText = amountText,
                    emptyHint = "Enter amount to send",
                    bottomSlot = balanceSats?.let { avail ->
                        {
                            MooPill(
                                text = "Available: ${fmt.format(avail.toLong())} sats",
                                tone = PillTone.DEFAULT
                            )
                        }
                    }
                )

                Spacer(Modifier.height(10.dp))

                MooAmountPresets(
                    amountText = amountText,
                    maxSats = balanceSats,
                    onSelect = { amountText = it }
                )

                Spacer(Modifier.height(10.dp))

                MooCleanKeypad(
                    onDigit = { token -> amountText = appendSatsToken(amountText, token) },
                    onBackspace = {
                        if (amountText.isNotEmpty()) amountText = amountText.dropLast(1)
                    },
                    onClearAll = { amountText = "" }
                )

                error?.let {
                    Spacer(Modifier.height(10.dp))
                    MooNotice(it, tone = NoticeTone.DANGER)
                }

                Spacer(Modifier.height(14.dp))
                MooPrimaryButton(
                    text = if (estimating) "Preparing…" else "Review payment",
                    enabled = !estimating && effectiveAmount != null,
                    onClick = { onSubmit(addressText, effectiveAmount) }
                )
            }
        }
    }
}

@Composable
private fun ConfirmPaymentSheet(
    state: PayViewModel.State.Confirming,
    balanceSats: ULong?,
    payAuthEnabled: Boolean,
    activity: FragmentActivity?,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val fmt = remember { NumberFormat.getIntegerInstance() }
    val totalSats = state.amountSats + state.feeSats
    val insufficientBalance = balanceSats != null && totalSats > balanceSats
    val useBiometrics = payAuthEnabled && activity != null && BiometricAuth.canAuthenticate(activity)
    var authError by remember(state) { mutableStateOf<String?>(null) }
    var authInProgress by remember(state) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MooPill(text = "Confirm · ${state.target.rail.badge}", tone = PillTone.ACCENT)
        Spacer(Modifier.height(14.dp))
        Text(
            text = "${fmt.format(state.amountSats.toLong())} sats",
            style = MaterialTheme.typography.displayMedium,
            color = BpBlueInk
        )
        state.target.label?.let {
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
                        "${fmt.format(state.feeSats.toLong())} sats",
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
                        text = state.target.destination,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = BpInk,
                        maxLines = 4,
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
            authError?.let {
                Spacer(Modifier.height(12.dp))
                MooNotice(it, tone = NoticeTone.DANGER)
            }
        }

        Spacer(Modifier.height(22.dp))
        MooPrimaryButton(
            text = "Confirm & pay",
            enabled = !insufficientBalance && !authInProgress,
            onClick = {
                if (authInProgress) return@MooPrimaryButton
                authError = null
                if (useBiometrics && activity != null) {
                    authInProgress = true
                    BiometricAuth.authenticate(
                        activity = activity,
                        title = "Authorize payment",
                        subtitle = "Send ${fmt.format(state.amountSats.toLong())} sats via ${state.target.rail.badge}",
                        onSuccess = {
                            authInProgress = false
                            onConfirm()
                        },
                        onCancelOrError = { err ->
                            authInProgress = false
                            if (err != null) authError = err
                        }
                    )
                } else {
                    onConfirm()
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
        MooSecondaryButton(text = "Cancel", onClick = onCancel)
    }
}

@Composable
private fun PaySuccess(state: PayViewModel.State.Sent, stale: Boolean, onDone: () -> Unit) {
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
                text = "Sent!",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "-${fmt.format(state.amountSats.toLong())} sats",
                style = MaterialTheme.typography.displayMedium,
                color = Color.White
            )
            if (stale) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Balance and activity are refreshing in the background.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(28.dp))
            MooPrimaryButton(text = "Done", onClick = onDone, inverted = true)
        }
    }
}

@Composable
private fun PayPending(
    state: PayViewModel.State.Pending,
    onCheck: () -> Unit,
    onBack: () -> Unit
) {
    val fmt = remember { NumberFormat.getIntegerInstance() }
    val amount = fmt.format(state.payment.amountSats.toLong())
    MooCard(cornerRadius = 22.dp, contentPadding = PaddingValues(24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MooPill(text = "Payment pending", tone = PillTone.WARN, showDot = true, pulseDot = true)
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Check payment outcome",
                style = MaterialTheme.typography.headlineSmall,
                color = BpBlueInk,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "$amount sats",
                style = MaterialTheme.typography.titleLarge,
                color = BpBlue
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BpSurface2)
                    .border(1.dp, BpLine, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = state.payment.address,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        color = BpInk,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Check the wallet before starting another payment.",
                style = MaterialTheme.typography.bodySmall,
                color = BpMuted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))
            MooPrimaryButton(
                text = if (state.checking) "Checking…" else "Check payment status",
                enabled = !state.checking,
                onClick = onCheck
            )
            Spacer(Modifier.height(10.dp))
            MooSecondaryButton(text = "Back", onClick = onBack)
        }
    }
}

@Composable
private fun PayError(message: String, onRetry: () -> Unit, onBack: () -> Unit) {
    MooCard(cornerRadius = 22.dp, contentPadding = PaddingValues(24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Payment failed",
                style = MaterialTheme.typography.headlineSmall,
                color = BpBlueInk
            )
            Spacer(Modifier.height(12.dp))
            MooNotice(message, tone = NoticeTone.DANGER)
            Spacer(Modifier.height(22.dp))
            MooPrimaryButton(text = "Try again", onClick = onRetry)
            Spacer(Modifier.height(10.dp))
            MooSecondaryButton(text = "Back", onClick = onBack)
        }
    }
}
