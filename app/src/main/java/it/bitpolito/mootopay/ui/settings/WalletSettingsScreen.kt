package it.bitpolito.mootopay.ui.settings

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.fragment.app.FragmentActivity
import it.bitpolito.mootopay.R
import it.bitpolito.mootopay.security.BiometricAuth
import it.bitpolito.mootopay.ui.common.MooCard
import it.bitpolito.mootopay.ui.common.MooDangerButton
import it.bitpolito.mootopay.ui.common.MooDivider
import it.bitpolito.mootopay.ui.common.MooEyebrow
import it.bitpolito.mootopay.ui.common.MooNotice
import it.bitpolito.mootopay.ui.common.MooPageBackground
import it.bitpolito.mootopay.ui.common.MooPill
import it.bitpolito.mootopay.ui.common.MooPrimaryButton
import it.bitpolito.mootopay.ui.common.MooSecondaryButton
import it.bitpolito.mootopay.ui.common.MooSubscreenTopBar
import it.bitpolito.mootopay.ui.common.NoticeTone
import it.bitpolito.mootopay.ui.common.PillTone
import it.bitpolito.mootopay.ui.theme.BpAccentLine
import it.bitpolito.mootopay.ui.theme.BpBg
import it.bitpolito.mootopay.ui.theme.BpBlue
import it.bitpolito.mootopay.ui.theme.BpBlueInk
import it.bitpolito.mootopay.ui.theme.BpBlueSoft
import it.bitpolito.mootopay.ui.theme.BpDanger
import it.bitpolito.mootopay.ui.theme.BpInk
import it.bitpolito.mootopay.ui.theme.BpLine
import it.bitpolito.mootopay.ui.theme.BpMuted
import it.bitpolito.mootopay.ui.theme.BpSurface
import it.bitpolito.mootopay.ui.theme.BpSurface2
import it.bitpolito.mootopay.wallet.BalanceSummary
import it.bitpolito.mootopay.wallet.ServerInfo
import it.bitpolito.mootopay.wallet.VtxoHealth
import it.bitpolito.mootopay.wallet.VtxoItem
import it.bitpolito.mootopay.wallet.WalletConfig
import it.bitpolito.mootopay.wallet.WalletRepository
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.launch

private enum class SettingsSubscreen { OVERVIEW, BACKUP_WARNING, BACKUP_WORDS, BACKUP_VERIFY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletSettingsScreen(
    onBack: () -> Unit,
    onWalletReset: () -> Unit,
) {
    val isBackedUp by WalletRepository.isBackedUp.collectAsState()
    val vtxos by WalletRepository.vtxos.collectAsState()
    val vtxoHealth by WalletRepository.vtxoHealth.collectAsState()
    val serverInfo by WalletRepository.serverInfo.collectAsState()
    val balanceSummary by WalletRepository.balanceSummary.collectAsState()
    val appLockEnabled by BiometricAuth.appLockEnabled.collectAsState()
    val payAuthEnabled by BiometricAuth.payAuthEnabled.collectAsState()
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val biometricsSupported = remember(context) { BiometricAuth.canAuthenticate(context) }
    val scope = rememberCoroutineScope()

    var subscreen by remember { mutableStateOf(SettingsSubscreen.OVERVIEW) }
    var recoveryWords by remember { mutableStateOf<List<String>>(emptyList()) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var syncingWallet by remember { mutableStateOf(false) }
    var refreshingVtxos by remember { mutableStateOf(false) }
    var selectedVtxo by remember { mutableStateOf<VtxoItem?>(null) }
    var statusBanner by remember { mutableStateOf<Pair<String, NoticeTone>?>(null) }

    val closeBackup = {
        recoveryWords = emptyList()
        subscreen = SettingsSubscreen.OVERVIEW
    }

    BackHandler(enabled = subscreen != SettingsSubscreen.OVERVIEW) {
        closeBackup()
    }

    LaunchedEffect(Unit) {
        runCatching { WalletRepository.refreshWalletData() }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = BpSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text("Reset wallet?", style = MaterialTheme.typography.titleLarge, color = BpBlueInk)
            },
            text = {
                Text(
                    if (isBackedUp)
                        "This deletes the wallet from this phone. Make sure you still have your recovery phrase saved."
                    else
                        "Warning: you have not marked your recovery phrase as saved yet. Deleting this wallet permanently erases access to its funds.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BpMuted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    scope.launch {
                        runCatching { WalletRepository.resetWallet() }
                            .onSuccess { onWalletReset() }
                            .onFailure { statusBanner = "Could not reset wallet. Try again." to NoticeTone.DANGER }
                    }
                }) {
                    Text("Delete wallet", color = BpDanger, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel", color = BpMuted)
                }
            }
        )
    }

    Scaffold(
        containerColor = BpBg,
        topBar = {
            MooSubscreenTopBar(
                title = when (subscreen) {
                    SettingsSubscreen.OVERVIEW -> "Wallet & Security"
                    else -> "Recovery Phrase"
                },
                backLabel = if (subscreen == SettingsSubscreen.OVERVIEW) "Home" else "Back",
                onBack = {
                    if (subscreen == SettingsSubscreen.OVERVIEW) onBack() else closeBackup()
                }
            )
        }
    ) { padding ->
        MooPageBackground {
            AnimatedContent(
                targetState = subscreen,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "settingsSubscreen",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) { screen ->
                when (screen) {
                    SettingsSubscreen.OVERVIEW -> OverviewContent(
                        isBackedUp = isBackedUp,
                        appLockEnabled = appLockEnabled,
                        payAuthEnabled = payAuthEnabled,
                        biometricsSupported = biometricsSupported,
                        onToggleAppLock = { BiometricAuth.setAppLockEnabled(context, it) },
                        onTogglePayAuth = { BiometricAuth.setPayAuthEnabled(context, it) },
                        vtxos = vtxos,
                        vtxoHealth = vtxoHealth,
                        balanceSummary = balanceSummary,
                        serverInfo = serverInfo,
                        syncingWallet = syncingWallet,
                        refreshingVtxos = refreshingVtxos,
                        statusBanner = statusBanner,
                        onSyncWallet = {
                            if (!syncingWallet) {
                                syncingWallet = true
                                statusBanner = null
                                scope.launch {
                                    runCatching { WalletRepository.syncOnce() }
                                        .onSuccess { statusBanner = "Wallet synced & pending receives checked." to NoticeTone.SUCCESS }
                                        .onFailure { statusBanner = "Could not sync wallet right now." to NoticeTone.DANGER }
                                    syncingWallet = false
                                }
                            }
                        },
                        onCopyAddress = {
                            scope.launch {
                                runCatching { WalletRepository.newAddress() }
                                    .onSuccess { addr ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        clipboard.setText(AnnotatedString(addr))
                                        statusBanner = "Ark address copied (${addr.take(12)}…)." to NoticeTone.INFO
                                    }
                                    .onFailure {
                                        statusBanner = "Could not generate Ark address." to NoticeTone.DANGER
                                    }
                            }
                        },
                        onOpenBackup = {
                            statusBanner = null
                            subscreen = SettingsSubscreen.BACKUP_WARNING
                        },
                        onRefreshExpiring = {
                            if (!refreshingVtxos) {
                                refreshingVtxos = true
                                statusBanner = null
                                scope.launch {
                                    runCatching { WalletRepository.refreshVtxosInRound() }
                                        .onSuccess { statusBanner = "Expiring VTXOs refreshed in round." to NoticeTone.SUCCESS }
                                        .onFailure { statusBanner = "Could not refresh VTXOs right now." to NoticeTone.DANGER }
                                    refreshingVtxos = false
                                }
                            }
                        },
                        onConsolidateAll = {
                            if (!refreshingVtxos) {
                                refreshingVtxos = true
                                statusBanner = null
                                scope.launch {
                                    runCatching { WalletRepository.refreshAllSpendableVtxos() }
                                        .onSuccess { statusBanner = "All spendable VTXOs consolidated in round." to NoticeTone.SUCCESS }
                                        .onFailure { statusBanner = "Could not consolidate VTXOs right now." to NoticeTone.DANGER }
                                    refreshingVtxos = false
                                }
                            }
                        },
                        onVtxoClick = { selectedVtxo = it },
                        onResetClick = { showResetConfirm = true }
                    )

                    SettingsSubscreen.BACKUP_WARNING -> BackupWarningContent(
                        onReveal = {
                            val loadWords = {
                                scope.launch {
                                    runCatching { WalletRepository.readRecoveryWords() }
                                        .onSuccess { words ->
                                            recoveryWords = words
                                            subscreen = SettingsSubscreen.BACKUP_WORDS
                                        }
                                        .onFailure {
                                            statusBanner = "Could not read recovery phrase." to NoticeTone.DANGER
                                            subscreen = SettingsSubscreen.OVERVIEW
                                        }
                                }
                            }
                            if (activity != null && BiometricAuth.canAuthenticate(activity)) {
                                BiometricAuth.authenticate(
                                    activity = activity,
                                    title = "View recovery phrase",
                                    subtitle = "Verify your identity to reveal your 12 words",
                                    onSuccess = { loadWords() },
                                    onCancelOrError = { err ->
                                        if (err != null) statusBanner = err to NoticeTone.DANGER
                                    }
                                )
                            } else {
                                loadWords()
                            }
                        },
                        onCancel = closeBackup
                    )

                    SettingsSubscreen.BACKUP_WORDS -> SecureBackupWordsContent(
                        words = recoveryWords,
                        isAlreadyBackedUp = isBackedUp,
                        onMarkSaved = {
                            scope.launch {
                                runCatching { WalletRepository.confirmBackupCompleted() }
                                statusBanner = "Recovery phrase marked as saved." to NoticeTone.SUCCESS
                                closeBackup()
                            }
                        },
                        onStartVerify = { subscreen = SettingsSubscreen.BACKUP_VERIFY },
                        onDone = closeBackup
                    )

                    SettingsSubscreen.BACKUP_VERIFY -> SecureBackupVerifyContent(
                        words = recoveryWords,
                        onVerified = {
                            scope.launch {
                                runCatching { WalletRepository.confirmBackupCompleted() }
                                statusBanner = "Recovery phrase saved." to NoticeTone.SUCCESS
                                closeBackup()
                            }
                        },
                        onBackToWords = { subscreen = SettingsSubscreen.BACKUP_WORDS }
                    )
                }
            }
        }
    }

    selectedVtxo?.let { vtxo ->
        ModalBottomSheet(
            onDismissRequest = { if (!refreshingVtxos) selectedVtxo = null },
            containerColor = BpSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            VtxoDetailSheet(
                vtxo = vtxo,
                refreshing = refreshingVtxos,
                onRefreshThis = {
                    if (!refreshingVtxos) {
                        refreshingVtxos = true
                        scope.launch {
                            runCatching { WalletRepository.refreshSingleVtxo(vtxo.id) }
                                .onSuccess {
                                    statusBanner = "VTXO refreshed in round." to NoticeTone.SUCCESS
                                    selectedVtxo = null
                                }
                                .onFailure {
                                    statusBanner = "Could not refresh this VTXO right now." to NoticeTone.DANGER
                                    selectedVtxo = null
                                }
                            refreshingVtxos = false
                        }
                    }
                },
                onDismiss = { if (!refreshingVtxos) selectedVtxo = null }
            )
        }
    }
}

@Composable
private fun OverviewContent(
    isBackedUp: Boolean,
    appLockEnabled: Boolean,
    payAuthEnabled: Boolean,
    biometricsSupported: Boolean,
    onToggleAppLock: (Boolean) -> Unit,
    onTogglePayAuth: (Boolean) -> Unit,
    vtxos: List<VtxoItem>,
    vtxoHealth: VtxoHealth,
    balanceSummary: BalanceSummary?,
    serverInfo: ServerInfo?,
    syncingWallet: Boolean,
    refreshingVtxos: Boolean,
    statusBanner: Pair<String, NoticeTone>?,
    onSyncWallet: () -> Unit,
    onCopyAddress: () -> Unit,
    onOpenBackup: () -> Unit,
    onRefreshExpiring: () -> Unit,
    onConsolidateAll: () -> Unit,
    onVtxoClick: (VtxoItem) -> Unit,
    onResetClick: () -> Unit,
) {
    val fmt = remember { NumberFormat.getIntegerInstance() }
    var expiringFeeEstimate by remember { mutableStateOf<Pair<Int, ULong>?>(null) }
    var allFeeEstimate by remember { mutableStateOf<Pair<Int, ULong>?>(null) }

    LaunchedEffect(vtxos) {
        if (vtxos.isNotEmpty()) {
            expiringFeeEstimate = runCatching { WalletRepository.estimateVtxoRefresh() }.getOrNull()
            allFeeEstimate = runCatching { WalletRepository.estimateRefreshAllSpendableFee() }.getOrNull()
        } else {
            expiringFeeEstimate = null
            allFeeEstimate = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        statusBanner?.let { (message, tone) ->
            MooNotice(message = message, tone = tone)
        }

        // 1. Quick Wallet Management Card
        MooCard(cornerRadius = 20.dp) {
            MooEyebrow("Quick actions")
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MooSecondaryButton(
                    text = if (syncingWallet) "Syncing…" else "Sync wallet",
                    enabled = !syncingWallet,
                    height = 48.dp,
                    onClick = onSyncWallet,
                    modifier = Modifier.weight(1f),
                    leadingIcon = {
                        if (syncingWallet) {
                            CircularProgressIndicator(
                                color = BpBlue,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                )
                MooPrimaryButton(
                    text = "Copy Ark addr",
                    height = 48.dp,
                    onClick = onCopyAddress,
                    modifier = Modifier.weight(1f),
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_bp_wallet),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }

        // 2. Balance Breakdown (when pending buckets exist)
        balanceSummary?.let { bal ->
            if (bal.totalPendingSats > 0uL) {
                MooCard(cornerRadius = 20.dp) {
                    MooEyebrow("Balance breakdown")
                    Spacer(Modifier.height(12.dp))
                    InfoRow("Spendable", "${fmt.format(bal.spendableSats.toLong())} sats")
                    if (bal.pendingInRoundSats > 0uL) {
                        InfoRow("In round", "${fmt.format(bal.pendingInRoundSats.toLong())} sats")
                    }
                    if (bal.pendingBoardSats > 0uL) {
                        InfoRow("Boarding", "${fmt.format(bal.pendingBoardSats.toLong())} sats")
                    }
                    if (bal.claimableLightningReceiveSats > 0uL) {
                        InfoRow("Claimable Lightning", "${fmt.format(bal.claimableLightningReceiveSats.toLong())} sats")
                    }
                    if (bal.pendingLightningSendSats > 0uL) {
                        InfoRow("Pending Lightning send", "${fmt.format(bal.pendingLightningSendSats.toLong())} sats")
                    }
                    if (bal.pendingExitSats > 0uL) {
                        InfoRow("Pending exit", "${fmt.format(bal.pendingExitSats.toLong())} sats")
                    }
                    Spacer(Modifier.height(12.dp))
                    MooSecondaryButton(
                        text = if (syncingWallet) "Syncing…" else "Sync & claim pending",
                        enabled = !syncingWallet,
                        height = 46.dp,
                        onClick = onSyncWallet
                    )
                }
            }
        }

        // 3. Easy VTXO Management Card
        MooCard(cornerRadius = 20.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MooEyebrow("Ark VTXOs")
                MooPill(text = "${vtxos.size} total", tone = PillTone.DEFAULT)
            }
            Spacer(Modifier.height(10.dp))

            // Health summary strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(BpSurface2)
                    .border(1.dp, BpLine, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                VtxoStatCell(
                    label = "Spendable",
                    value = vtxoHealth.spendableCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                VtxoStatCell(
                    label = "To refresh",
                    value = vtxoHealth.refreshNeededCount.toString(),
                    highlight = vtxoHealth.refreshNeededCount > 0,
                    modifier = Modifier.weight(1f)
                )
                VtxoStatCell(
                    label = "Next expiry",
                    value = vtxoHealth.firstExpiryHeight?.let { "#$it" } ?: "—",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = when {
                    vtxos.isEmpty() ->
                        "No VTXOs yet. Receive sats or request a payout from signet.2nd.dev."
                    vtxoHealth.refreshNeededCount > 0 ->
                        "${vtxoHealth.refreshNeededCount} VTXO(s) should be refreshed in a round. Tap any VTXO to inspect."
                    else ->
                        "All spendable VTXOs are healthy. Tap any VTXO to inspect or refresh individually."
                },
                style = MaterialTheme.typography.bodySmall,
                color = BpMuted
            )

            if (vtxos.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                vtxos.take(10).forEachIndexed { idx, v ->
                    if (idx > 0) {
                        MooDivider(modifier = Modifier.padding(vertical = 8.dp))
                    }
                    VtxoRow(v, fmt, onClick = { onVtxoClick(v) })
                }
                if (vtxos.size > 10) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "+${vtxos.size - 10} more VTXOs",
                        style = MaterialTheme.typography.bodySmall,
                        color = BpMuted
                    )
                }

                if (vtxoHealth.refreshNeededCount > 0) {
                    val expFee = expiringFeeEstimate?.second ?: 0uL
                    val expFeeSuffix = if (expFee > 0uL) " (~${fmt.format(expFee.toLong())} sats)" else ""
                    Spacer(Modifier.height(14.dp))
                    MooPrimaryButton(
                        text = if (refreshingVtxos) "Refreshing…" else "Refresh expiring (${vtxoHealth.refreshNeededCount})$expFeeSuffix",
                        enabled = !refreshingVtxos,
                        height = 48.dp,
                        onClick = onRefreshExpiring
                    )
                    if (vtxoHealth.spendableCount > 1) {
                        Spacer(Modifier.height(8.dp))
                        MooSecondaryButton(
                            text = "Consolidate all spendable (${vtxoHealth.spendableCount})",
                            enabled = !refreshingVtxos,
                            height = 46.dp,
                            onClick = onConsolidateAll
                        )
                    }
                } else if (vtxoHealth.spendableCount > 0) {
                    val allFee = allFeeEstimate?.second ?: 0uL
                    val allFeeSuffix = if (allFee > 0uL) " (~${fmt.format(allFee.toLong())} sats)" else ""
                    Spacer(Modifier.height(14.dp))
                    MooSecondaryButton(
                        text = if (refreshingVtxos) "Refreshing…" else if (vtxoHealth.spendableCount > 1)
                            "Consolidate all VTXOs (${vtxoHealth.spendableCount})$allFeeSuffix"
                        else
                            "Refresh VTXO in round$allFeeSuffix",
                        enabled = !refreshingVtxos,
                        height = 48.dp,
                        onClick = onConsolidateAll
                    )
                }
            }
        }

        // 4. Recovery Backup Card (optional verification)
        MooCard(highlighted = !isBackedUp, cornerRadius = 22.dp, contentPadding = PaddingValues(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BpBlueSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(if (isBackedUp) R.drawable.ic_bp_lock else R.drawable.ic_bp_key),
                            contentDescription = null,
                            tint = BpBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Recovery phrase",
                        style = MaterialTheme.typography.titleLarge,
                        color = BpBlueInk
                    )
                }
                MooPill(
                    text = if (isBackedUp) "Saved" else "Optional",
                    tone = if (isBackedUp) PillTone.SUCCESS else PillTone.DEFAULT,
                    showDot = isBackedUp
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (isBackedUp)
                    "Your 12-word recovery phrase is saved. Keep your offline copy safe."
                else
                    "View and save your 12 recovery words anytime. Seed quiz verification is optional.",
                style = MaterialTheme.typography.bodyMedium,
                color = BpMuted
            )
            Spacer(Modifier.height(16.dp))
            MooSecondaryButton(
                text = if (isBackedUp) "View recovery phrase" else "View or back up phrase",
                onClick = onOpenBackup,
                height = 48.dp
            )
        }

        // 5. Security & Biometrics Card
        MooCard(cornerRadius = 20.dp) {
            MooEyebrow("Security & Biometrics")
            Spacer(Modifier.height(12.dp))
            if (!biometricsSupported) {
                Text(
                    "Set up a fingerprint or screen lock in Android Settings to enable biometric protection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BpMuted
                )
            } else {
                BiometricSwitchRow(
                    title = "App unlock",
                    subtitle = "Require fingerprint or screen lock when opening Moo to Pay",
                    checked = appLockEnabled,
                    onCheckedChange = onToggleAppLock
                )
                MooDivider(modifier = Modifier.padding(vertical = 10.dp))
                BiometricSwitchRow(
                    title = "Payment authorization",
                    subtitle = "Verify fingerprint or screen lock before every send",
                    checked = payAuthEnabled,
                    onCheckedChange = onTogglePayAuth
                )
            }
        }

        // 6. Network & Server Info
        MooCard(cornerRadius = 20.dp) {
            MooEyebrow("Signet & Ark Server")
            Spacer(Modifier.height(12.dp))
            InfoRow("Network", "Bitcoin Signet")
            InfoRow("Faucet", "signet.2nd.dev")
            InfoRow("Ark server", WalletConfig.ARK_SERVER.removePrefix("https://"))
            InfoRow("Esplora", WalletConfig.ESPLORA_SERVER.removePrefix("https://"))
            serverInfo?.let { info ->
                InfoRow("Wallet ID", info.walletFingerprint.take(16))
                InfoRow("Round interval", "${info.roundIntervalSecs}s")
                InfoRow("VTXO lifetime", "${info.vtxoLifetimeBlocks} blocks")
            }
        }

        // 7. Danger Zone
        MooCard(cornerRadius = 20.dp) {
            MooEyebrow("Wallet reset", color = BpDanger)
            Spacer(Modifier.height(6.dp))
            Text(
                "Removes this Signet wallet and its stored recovery phrase from this device.",
                style = MaterialTheme.typography.bodySmall,
                color = BpMuted
            )
            Spacer(Modifier.height(14.dp))
            MooDangerButton(
                text = "Reset wallet",
                height = 48.dp,
                onClick = onResetClick
            )
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun VtxoStatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = if (highlight) BpBlue else BpBlueInk
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = BpMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun BiometricSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = BpBlueInk)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = BpMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = BpBlue,
                checkedBorderColor = BpBlue,
                uncheckedThumbColor = BpMuted,
                uncheckedTrackColor = BpSurface2,
                uncheckedBorderColor = BpLine,
            )
        )
    }
}

@Composable
private fun VtxoRow(vtxo: VtxoItem, fmt: NumberFormat, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${fmt.format(vtxo.amountSats.toLong())} sats",
                style = MaterialTheme.typography.titleMedium,
                color = BpBlueInk
            )
            Text(
                text = "${vtxo.kind} · exp #${vtxo.expiryHeight} · ${vtxo.id.take(10)}…",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = BpMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        val tone = when {
            vtxo.needsRefresh -> PillTone.WARN
            vtxo.isSpendable -> PillTone.SUCCESS
            else -> PillTone.DEFAULT
        }
        MooPill(
            text = if (vtxo.needsRefresh) "Refresh" else vtxo.stateLabel,
            tone = tone
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Inspect VTXO",
            tint = BpMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun VtxoDetailSheet(
    vtxo: VtxoItem,
    refreshing: Boolean,
    onRefreshThis: () -> Unit,
    onDismiss: () -> Unit,
) {
    val fmt = remember { NumberFormat.getIntegerInstance() }
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var copiedId by remember(vtxo.id) { mutableStateOf(false) }
    var feeEstimate by remember(vtxo.id) { mutableStateOf<ULong?>(null) }

    LaunchedEffect(vtxo.id, vtxo.isSpendable) {
        if (vtxo.isSpendable) {
            feeEstimate = runCatching { WalletRepository.estimateSingleVtxoRefreshFee(vtxo.id) }.getOrNull()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val tone = when {
            vtxo.needsRefresh -> PillTone.WARN
            vtxo.isSpendable -> PillTone.SUCCESS
            else -> PillTone.DEFAULT
        }
        MooPill(text = if (vtxo.needsRefresh) "Needs refresh" else vtxo.stateLabel, tone = tone)
        Spacer(Modifier.height(12.dp))
        Text(
            text = "${fmt.format(vtxo.amountSats.toLong())} sats",
            style = MaterialTheme.typography.displayMedium,
            color = BpBlueInk
        )
        Spacer(Modifier.height(18.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(BpSurface2)
                .border(1.dp, BpLine, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                InfoRow("Kind", vtxo.kind)
                InfoRow("Expiry height", "#${vtxo.expiryHeight}")
                if (vtxo.isSpendable) {
                    InfoRow(
                        "Est. refresh fee",
                        feeEstimate?.let { "${fmt.format(it.toLong())} sats" } ?: "Estimating…"
                    )
                }
                MooDivider(modifier = Modifier.padding(vertical = 10.dp))
                Text("VTXO ID", style = MaterialTheme.typography.labelMedium, color = BpMuted)
                Spacer(Modifier.height(4.dp))
                SelectionContainer {
                    Text(
                        text = vtxo.id,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = BpInk
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        if (vtxo.isSpendable) {
            MooPrimaryButton(
                text = if (refreshing) "Refreshing in round…" else "Refresh this VTXO",
                enabled = !refreshing,
                onClick = onRefreshThis
            )
            Spacer(Modifier.height(10.dp))
        }
        MooSecondaryButton(
            text = if (copiedId) "VTXO ID copied!" else "Copy VTXO ID",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                clipboard.setText(AnnotatedString(vtxo.id))
                copiedId = true
            }
        )
        Spacer(Modifier.height(10.dp))
        MooSecondaryButton(text = "Close", enabled = !refreshing, onClick = onDismiss)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = BpMuted)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = BpInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BackupWarningContent(
    onReveal: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MooCard(cornerRadius = 22.dp, contentPadding = PaddingValues(24.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BpBlueSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bp_key),
                    contentDescription = null,
                    tint = BpBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Keep your recovery phrase private",
                style = MaterialTheme.typography.headlineSmall,
                color = BpBlueInk
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "• Write all words down on paper in exact order.\n" +
                    "• Never share them or save them in screenshots or cloud notes.\n" +
                    "• Screenshots are disabled while viewing.",
                style = MaterialTheme.typography.bodyMedium,
                color = BpMuted
            )
            Spacer(Modifier.height(24.dp))
            MooPrimaryButton(text = "Reveal recovery phrase", onClick = onReveal)
            Spacer(Modifier.height(10.dp))
            MooSecondaryButton(text = "Cancel", onClick = onCancel)
        }
    }
}

/** Applies FLAG_SECURE while mounted so Android blocks screenshots and screen recording. */
@Composable
private fun SecureWindowFlag() {
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

@Composable
private fun SecureBackupWordsContent(
    words: List<String>,
    isAlreadyBackedUp: Boolean,
    onMarkSaved: () -> Unit,
    onStartVerify: () -> Unit,
    onDone: () -> Unit,
) {
    SecureWindowFlag()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MooPill(text = "Screenshots blocked", tone = PillTone.ACCENT, showDot = true)
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Your ${words.size} recovery words",
            style = MaterialTheme.typography.headlineSmall,
            color = BpBlueInk,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Numbered in exact recovery order.",
            style = MaterialTheme.typography.bodySmall,
            color = BpMuted
        )
        Spacer(Modifier.height(18.dp))

        MooCard(cornerRadius = 22.dp) {
            val rows = words.chunked(2)
            rows.forEachIndexed { rowIndex, pair ->
                if (rowIndex > 0) Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEachIndexed { colIndex, word ->
                        val wordNumber = rowIndex * 2 + colIndex + 1
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BpSurface2)
                                .border(1.dp, BpLine, RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%02d", wordNumber),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BpMuted,
                                    modifier = Modifier.width(26.dp)
                                )
                                Text(
                                    text = word,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = BpBlueInk
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        if (!isAlreadyBackedUp) {
            MooPrimaryButton(text = "I saved my phrase", onClick = onMarkSaved)
            if (words.size >= 4) {
                Spacer(Modifier.height(10.dp))
                MooSecondaryButton(text = "Verify words (optional)", onClick = onStartVerify)
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onDone) {
                Text("Later", color = BpMuted, style = MaterialTheme.typography.labelLarge)
            }
        } else {
            MooPrimaryButton(text = "Done", onClick = onDone)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SecureBackupVerifyContent(
    words: List<String>,
    onVerified: () -> Unit,
    onBackToWords: () -> Unit,
) {
    SecureWindowFlag()

    // Pick 2 distinct indices to verify offline recall.
    val quizIndices = remember(words) {
        words.indices.shuffled().take(2).sorted()
    }
    var step by remember { mutableIntStateOf(0) }
    var wrongChoice by remember { mutableStateOf(false) }

    val targetIdx = quizIndices.getOrElse(step) { 0 }
    val correctWord = words.getOrElse(targetIdx) { "" }
    val options = remember(words, targetIdx) {
        val distractors = words.filterIndexed { idx, w -> idx != targetIdx && w != correctWord }
            .distinct()
            .shuffled()
            .take(3)
        (distractors + correctWord).shuffled()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MooCard(cornerRadius = 22.dp, contentPadding = PaddingValues(24.dp)) {
            MooPill(text = "Optional check ${step + 1} of ${quizIndices.size}", tone = PillTone.DEFAULT)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Select word #${targetIdx + 1}",
                style = MaterialTheme.typography.headlineSmall,
                color = BpBlueInk
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tap the matching word from your written backup.",
                style = MaterialTheme.typography.bodySmall,
                color = BpMuted
            )
            Spacer(Modifier.height(18.dp))

            options.forEach { candidate ->
                val optionShape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(optionShape)
                        .background(BpSurface2)
                        .border(1.dp, BpAccentLine, optionShape)
                        .clickable {
                            if (candidate == correctWord) {
                                wrongChoice = false
                                if (step + 1 < quizIndices.size) {
                                    step++
                                } else {
                                    onVerified()
                                }
                            } else {
                                wrongChoice = true
                            }
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = candidate,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        color = BpBlueInk,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (wrongChoice) {
                Spacer(Modifier.height(12.dp))
                MooNotice(
                    "That's not word #${targetIdx + 1}. Check your written list and try again.",
                    tone = NoticeTone.DANGER
                )
            }

            Spacer(Modifier.height(16.dp))
            MooSecondaryButton(text = "View words again", onClick = onBackToWords)
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onVerified,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Skip verification & mark saved", color = BpMuted, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
