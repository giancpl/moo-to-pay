package it.bitpolito.mootopay.ui.home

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import it.bitpolito.mootopay.R
import it.bitpolito.mootopay.ui.common.MooCard
import it.bitpolito.mootopay.ui.common.MooDivider
import it.bitpolito.mootopay.ui.common.MooGradientCard
import it.bitpolito.mootopay.ui.common.MooPageBackground
import it.bitpolito.mootopay.ui.common.MooPill
import it.bitpolito.mootopay.ui.common.MooPrimaryButton
import it.bitpolito.mootopay.ui.common.MooSecondaryButton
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
import it.bitpolito.mootopay.ui.theme.BpSuccess
import it.bitpolito.mootopay.ui.theme.BpSuccessBg
import it.bitpolito.mootopay.ui.theme.BpSurface
import it.bitpolito.mootopay.ui.theme.BpSurface2
import it.bitpolito.mootopay.ui.theme.BpWarnBg
import it.bitpolito.mootopay.ui.theme.BpWarnInk
import it.bitpolito.mootopay.ui.theme.BpWarnLine
import it.bitpolito.mootopay.wallet.BalanceSummary
import it.bitpolito.mootopay.wallet.VtxoHealth
import it.bitpolito.mootopay.wallet.WalletRepository
import java.text.NumberFormat
import kotlinx.coroutines.launch
import uniffi.bark.Movement

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onReceive: () -> Unit,
    onPay: () -> Unit,
    onOpenSettings: () -> Unit,
    onReset: () -> Unit,
) {
    val status by WalletRepository.status.collectAsState()
    val balance by WalletRepository.balanceSats.collectAsState()
    val balanceSummary by WalletRepository.balanceSummary.collectAsState()
    val vtxoHealth by WalletRepository.vtxoHealth.collectAsState()
    val isBackedUp by WalletRepository.isBackedUp.collectAsState()
    val pendingPayment by WalletRepository.pendingPayment.collectAsState()
    val lastError by WalletRepository.lastError.collectAsState()
    val history by WalletRepository.history.collectAsState()
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var showResetConfirm by remember { mutableStateOf(false) }
    var backupBannerDismissed by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var selectedMovement by remember { mutableStateOf<Movement?>(null) }

    LaunchedEffect(status) {
        if (status == WalletRepository.Status.READY) {
            runCatching { WalletRepository.refreshWalletData() }
        }
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch { runCatching { WalletRepository.refreshWalletData() } }
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = BpSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Reset wallet?", style = MaterialTheme.typography.titleLarge, color = BpBlueInk) },
            text = {
                Text(
                    "This deletes the wallet and its recovery phrase from this phone. Access to its funds may be lost.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BpMuted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    scope.launch {
                        runCatching { WalletRepository.resetWallet() }.onSuccess { onReset() }
                    }
                }) { Text("Reset", color = BpDanger, style = MaterialTheme.typography.labelLarge) }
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
        bottomBar = {
            HomeActionDock(
                enabled = status == WalletRepository.Status.READY,
                onReceive = onReceive,
                onPay = onPay
            )
        }
    ) { padding ->
        MooPageBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(6.dp))
                HomeHeader(
                    isBackedUp = isBackedUp,
                    settingsEnabled = status == WalletRepository.Status.READY,
                    onOpenSettings = onOpenSettings
                )
                Spacer(Modifier.height(14.dp))

                BalanceHeroCard(
                    status = status,
                    balance = balance,
                    balanceSummary = balanceSummary,
                    vtxoHealth = vtxoHealth,
                    lastError = lastError,
                    refreshing = refreshing,
                    onRefresh = {
                        if (!refreshing) {
                            refreshing = true
                            scope.launch {
                                runCatching { WalletRepository.syncOnce() }
                                refreshing = false
                            }
                        }
                    },
                    onManageWallet = onOpenSettings,
                    onRetry = { scope.launch { runCatching { WalletRepository.retryOpen() } } },
                    onResetClick = { showResetConfirm = true }
                )

                if (status == WalletRepository.Status.READY) {
                    if (pendingPayment != null) {
                        Spacer(Modifier.height(10.dp))
                        PendingPaymentBanner(onClick = onPay)
                    }
                    if (!isBackedUp && !backupBannerDismissed) {
                        Spacer(Modifier.height(10.dp))
                        BackupPromptBanner(
                            onClick = onOpenSettings,
                            onDismiss = { backupBannerDismissed = true }
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Activity",
                            style = MaterialTheme.typography.titleLarge,
                            color = BpBlueInk
                        )
                        MooPill(text = history.size.toString(), tone = PillTone.DEFAULT)
                    }
                    Spacer(Modifier.height(10.dp))

                    if (history.isEmpty()) {
                        EmptyActivityState(modifier = Modifier.weight(1f))
                    } else {
                        val numberFormat = remember { NumberFormat.getIntegerInstance() }
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(history, key = { it.id }) { movement ->
                                val row = remember(
                                    movement.id,
                                    movement.status,
                                    movement.effectiveBalanceSats,
                                    movement.intendedBalanceSats
                                ) {
                                    MovementUiMapper.map(movement)
                                }
                                MovementRowView(
                                    row = row,
                                    fmt = numberFormat,
                                    onClick = { selectedMovement = movement }
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    selectedMovement?.let { movement ->
        ModalBottomSheet(
            onDismissRequest = { selectedMovement = null },
            containerColor = BpSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            MovementDetailSheet(
                movement = movement,
                onDismiss = { selectedMovement = null }
            )
        }
    }
}

@Composable
private fun HomeHeader(
    isBackedUp: Boolean,
    settingsEnabled: Boolean,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_bitpolito_logo),
                contentDescription = "BitPolito",
                tint = Color.Unspecified,
                modifier = Modifier.width(108.dp)
            )
            Spacer(Modifier.width(10.dp))
            MooPill(text = "Signet", tone = PillTone.DEFAULT, showDot = true)
        }

        Box {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .shadow(
                        elevation = 4.dp,
                        shape = RoundedCornerShape(14.dp),
                        ambientColor = BpBlue.copy(alpha = 0.08f),
                        spotColor = BpBlue.copy(alpha = 0.10f)
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(BpSurface)
                    .border(1.dp, BpLine, RoundedCornerShape(14.dp))
                    .clickable(enabled = settingsEnabled, onClick = onOpenSettings),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(if (isBackedUp) R.drawable.ic_bp_lock else R.drawable.ic_bp_key),
                    contentDescription = "Wallet & Security",
                    tint = BpBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (!isBackedUp && settingsEnabled) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(BpWarnInk)
                        .border(1.5.dp, BpSurface, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun PendingPaymentBanner(onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BpWarnBg)
            .border(1.dp, BpWarnLine, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_bp_clock),
                contentDescription = null,
                tint = BpWarnInk,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Pending payment needs status check",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = BpWarnInk
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Check",
            tint = BpWarnInk,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun BackupPromptBanner(
    onClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BpBlueSoft)
            .border(1.dp, BpAccentLine, shape)
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_bp_key),
                contentDescription = null,
                tint = BpBlue,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Save recovery phrase (optional)",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = BpBlueInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Back up",
            tint = BpBlue,
            modifier = Modifier.size(18.dp)
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Dismiss reminder",
                tint = BpMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun BalanceHeroCard(
    status: WalletRepository.Status,
    balance: ULong?,
    balanceSummary: BalanceSummary?,
    vtxoHealth: VtxoHealth,
    lastError: String?,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onManageWallet: () -> Unit,
    onRetry: () -> Unit,
    onResetClick: () -> Unit,
) {
    val pulseTransition = rememberInfiniteTransition(label = "vaultDot")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vaultDotAlpha"
    )

    MooGradientCard(
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(20.dp),
        watermark = {
            Icon(
                painter = painterResource(R.drawable.ic_bp_cow_full),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.10f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 18.dp, y = 16.dp)
                    .size(width = 164.dp, height = 104.dp)
            )
        }
    ) {
        AnimatedContent(
            targetState = status,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "balanceStatus"
        ) { currentStatus ->
            Column(modifier = Modifier.fillMaxWidth()) {
                when (currentStatus) {
                    WalletRepository.Status.READY -> {
                        val numberFormat = remember { NumberFormat.getIntegerInstance() }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_bp_bitcoin),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.90f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = "Moo to Pay · Ark",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(99.dp))
                                    .clickable(enabled = !refreshing, onClick = onRefresh)
                                    .padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (refreshing) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(12.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Sync wallet",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (refreshing) "Syncing" else "Sync",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = balance?.let { numberFormat.format(it.toLong()) } ?: "…",
                                style = MaterialTheme.typography.displayLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "sats",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.82f),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        val pendingTotal = balanceSummary?.totalPendingSats ?: 0uL
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .clickable(onClick = onManageWallet)
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        (if (vtxoHealth.refreshNeededCount > 0) Color(0xFFFFD873) else Color(0xFF7CF2B9))
                                            .copy(alpha = dotAlpha)
                                    )
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    pendingTotal > 0uL ->
                                        "+${numberFormat.format(pendingTotal.toLong())} sats pending · Manage"
                                    vtxoHealth.refreshNeededCount > 0 ->
                                        "${vtxoHealth.refreshNeededCount} VTXO(s) ready to refresh · Manage"
                                    vtxoHealth.spendableCount > 0 ->
                                        "NFC tap ready · ${vtxoHealth.spendableCount} VTXO(s)"
                                    else ->
                                        "NFC tap ready · hold any phone"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.90f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    WalletRepository.Status.ERROR -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = lastError ?: "Wallet error",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            MooPrimaryButton(
                                text = "Try again",
                                onClick = onRetry,
                                inverted = true,
                                height = 48.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            TextButton(onClick = onResetClick) {
                                Text("Reset wallet", color = Color.White.copy(alpha = 0.86f))
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = "Opening wallet…",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyActivityState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        MooCard(cornerRadius = 20.dp, contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bp_cow_full),
                    contentDescription = null,
                    tint = BpBlue.copy(alpha = 0.35f),
                    modifier = Modifier.size(width = 72.dp, height = 48.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "No activity yet",
                    style = MaterialTheme.typography.titleLarge,
                    color = BpBlueInk
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tap Receive to fund from the Signet faucet, Lightning, or NFC tap.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BpMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun HomeActionDock(
    enabled: Boolean,
    onReceive: () -> Unit,
    onPay: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BpSurface.copy(alpha = 0.96f))
    ) {
        MooDivider(color = BpLine)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MooSecondaryButton(
                text = "Receive",
                onClick = onReceive,
                enabled = enabled,
                height = 52.dp,
                modifier = Modifier.weight(1f),
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_bp_wallet),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )

            MooPrimaryButton(
                text = "Pay",
                onClick = onPay,
                enabled = enabled,
                height = 52.dp,
                modifier = Modifier.weight(1f),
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
private fun MovementRowView(
    row: MovementRow,
    fmt: NumberFormat,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 2.dp,
                shape = shape,
                ambientColor = BpBlue.copy(alpha = 0.06f),
                spotColor = BpBlue.copy(alpha = 0.08f)
            )
            .clip(shape)
            .background(BpSurface)
            .border(1.dp, BpLine, shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (row.isIncoming) BpSuccessBg else BpBlueSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (row.isIncoming) "↓" else "↑",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (row.isIncoming) BpSuccess else BpBlue
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = (row.kindLabel ?: if (row.isIncoming) "Received" else "Sent")
                        .replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleMedium,
                    color = BpBlueInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = row.timeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = BpMuted
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (row.isIncoming) "+" else "-") + fmt.format(row.amountSats) + " sats",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (row.isIncoming) BpSuccess else BpInk
                )
                Spacer(Modifier.height(4.dp))
                if (!row.settled) {
                    MooPill(
                        text = row.statusLabel.replaceFirstChar { it.uppercase() },
                        tone = PillTone.WARN,
                        showDot = true,
                        pulseDot = true
                    )
                } else {
                    Text(
                        text = row.statusLabel.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall,
                        color = BpMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun MovementDetailSheet(
    movement: Movement,
    onDismiss: () -> Unit,
) {
    val fmt = remember { NumberFormat.getIntegerInstance() }
    val row = remember(movement) { MovementUiMapper.map(movement) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MooPill(
            text = (row.kindLabel ?: if (row.isIncoming) "Received" else "Sent")
                .replaceFirstChar { it.uppercase() },
            tone = if (row.isIncoming) PillTone.SUCCESS else PillTone.DEFAULT
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = (if (row.isIncoming) "+" else "-") + fmt.format(row.amountSats) + " sats",
            style = MaterialTheme.typography.displayMedium,
            color = BpBlueInk
        )
        Spacer(Modifier.height(8.dp))
        MooPill(
            text = row.statusLabel.replaceFirstChar { it.uppercase() },
            tone = if (row.settled) PillTone.SUCCESS else PillTone.WARN,
            showDot = !row.settled,
            pulseDot = !row.settled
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
                DetailLine("Movement ID", "#${movement.id}")
                DetailLine("Created", row.timeLabel)
                DetailLine("Subsystem", "${movement.subsystemName} · ${movement.subsystemKind}")
                if (row.feeSats > 0uL) {
                    DetailLine("Fee", "${fmt.format(row.feeSats.toLong())} sats")
                }

                val addresses = if (row.isIncoming) movement.receivedOnAddresses else movement.sentToAddresses
                if (addresses.isNotEmpty()) {
                    MooDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Text(
                        text = if (row.isIncoming) "Received on" else "Sent to",
                        style = MaterialTheme.typography.labelMedium,
                        color = BpMuted
                    )
                    Spacer(Modifier.height(4.dp))
                    SelectionContainer {
                        Text(
                            text = addresses.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = BpInk
                        )
                    }
                }

                movement.paymentHash?.takeIf { it.isNotBlank() }?.let { hash ->
                    MooDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Text(
                        text = "Lightning payment hash",
                        style = MaterialTheme.typography.labelMedium,
                        color = BpMuted
                    )
                    Spacer(Modifier.height(4.dp))
                    SelectionContainer {
                        Text(
                            text = hash,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = BpInk
                        )
                    }
                }

                val vtxos = (movement.outputVtxoIds + movement.inputVtxoIds).distinct()
                if (vtxos.isNotEmpty()) {
                    MooDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Text(
                        text = "VTXOs (${vtxos.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = BpMuted
                    )
                    Spacer(Modifier.height(4.dp))
                    SelectionContainer {
                        Text(
                            text = vtxos.take(4).joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = BpInk
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        MooSecondaryButton(text = "Close", onClick = onDismiss)
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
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
