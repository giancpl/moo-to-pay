package it.bitpolito.mootopay

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import it.bitpolito.mootopay.nfc.NfcReaderController
import it.bitpolito.mootopay.security.BiometricAuth
import it.bitpolito.mootopay.ui.common.MooEyebrow
import it.bitpolito.mootopay.ui.common.MooNotice
import it.bitpolito.mootopay.ui.common.MooPageBackground
import it.bitpolito.mootopay.ui.common.MooPill
import it.bitpolito.mootopay.ui.common.MooPrimaryButton
import it.bitpolito.mootopay.ui.common.NoticeTone
import it.bitpolito.mootopay.ui.common.PillTone
import it.bitpolito.mootopay.ui.home.HomeScreen
import it.bitpolito.mootopay.ui.onboarding.OnboardingScreen
import it.bitpolito.mootopay.ui.pay.NfcTapPaySheet
import it.bitpolito.mootopay.ui.pay.PayScreen
import it.bitpolito.mootopay.ui.receive.ReceiveScreen
import it.bitpolito.mootopay.ui.settings.WalletSettingsScreen
import it.bitpolito.mootopay.ui.theme.BpAccentLine
import it.bitpolito.mootopay.ui.theme.BpBlue
import it.bitpolito.mootopay.ui.theme.BpBlueInk
import it.bitpolito.mootopay.ui.theme.BpMuted
import it.bitpolito.mootopay.ui.theme.MooTheme
import it.bitpolito.mootopay.ui.theme.MooToPayTheme
import it.bitpolito.mootopay.wallet.WalletRepository
import kotlinx.coroutines.delay

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val RECEIVE = "receive"
    const val PAY = "pay"
    const val SETTINGS = "settings"
}

private const val NAV_ANIM_MS = 220
private const val LOCK_GRACE_MS = 15_000L

class MainActivity : FragmentActivity() {

    private lateinit var nfcReader: NfcReaderController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        WalletRepository.init(applicationContext)
        BiometricAuth.init(applicationContext)
        nfcReader = NfcReaderController(this)

        setContent {
            MooToPayTheme {
                val navController = rememberNavController()
                val hasWallet = remember { WalletRepository.shouldShowWallet() }
                val appLockEnabled by BiometricAuth.appLockEnabled.collectAsState()
                val walletStatus by WalletRepository.status.collectAsState()
                val lifecycle = LocalLifecycleOwner.current.lifecycle

                var unlocked by remember {
                    mutableStateOf(!(hasWallet && appLockEnabled && BiometricAuth.canAuthenticate(this@MainActivity)))
                }
                var lockError by remember { mutableStateOf<String?>(null) }
                var nfcPopupUri by remember { mutableStateOf<String?>(null) }
                var pendingPayPrefill by remember { mutableStateOf<String?>(null) }

                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route

                // Re-lock after backgrounding for > 15s when biometric app lock is enabled.
                DisposableEffect(lifecycle, appLockEnabled) {
                    var lastBackgroundMs = 0L
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_STOP -> lastBackgroundMs = System.currentTimeMillis()
                            Lifecycle.Event.ON_START -> {
                                val elapsed = System.currentTimeMillis() - lastBackgroundMs
                                if (lastBackgroundMs > 0L &&
                                    elapsed > LOCK_GRACE_MS &&
                                    WalletRepository.shouldShowWallet() &&
                                    appLockEnabled &&
                                    BiometricAuth.canAuthenticate(this@MainActivity)
                                ) {
                                    nfcPopupUri = null
                                    lockError = null
                                    unlocked = false
                                }
                            }
                            else -> Unit
                        }
                    }
                    lifecycle.addObserver(observer)
                    onDispose { lifecycle.removeObserver(observer) }
                }

                // Open stored wallet in the background so Home appears immediately upon unlock.
                LaunchedEffect(Unit) {
                    if (hasWallet) runCatching { WalletRepository.openStored() }
                }

                // Global NFC tap-to-pay popup listener when NOT in Pay or Receive.
                val armGlobalNfc = unlocked &&
                    walletStatus == WalletRepository.Status.READY &&
                    currentRoute != Routes.PAY &&
                    currentRoute != Routes.RECEIVE &&
                    nfcPopupUri == null

                DisposableEffect(lifecycle, nfcReader, armGlobalNfc) {
                    if (!armGlobalNfc) return@DisposableEffect onDispose {}
                    var reading = false
                    fun startReading() {
                        if (reading) return
                        reading = true
                        nfcReader.start(
                            onUri = { uri -> if (reading) nfcPopupUri = uri },
                            onError = {}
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

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = if (hasWallet) Routes.HOME else Routes.ONBOARDING,
                        enterTransition = {
                            slideInHorizontally(
                                animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing),
                                initialOffsetX = { it / 5 }
                            ) + fadeIn(animationSpec = tween(NAV_ANIM_MS))
                        },
                        exitTransition = {
                            slideOutHorizontally(
                                animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing),
                                targetOffsetX = { -it / 10 }
                            ) + fadeOut(animationSpec = tween(NAV_ANIM_MS / 2))
                        },
                        popEnterTransition = {
                            slideInHorizontally(
                                animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing),
                                initialOffsetX = { -it / 10 }
                            ) + fadeIn(animationSpec = tween(NAV_ANIM_MS))
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing),
                                targetOffsetX = { it / 5 }
                            ) + fadeOut(animationSpec = tween(NAV_ANIM_MS / 2))
                        }
                    ) {
                        composable(
                            route = Routes.ONBOARDING,
                            enterTransition = { fadeIn(tween(NAV_ANIM_MS)) },
                            exitTransition = { fadeOut(tween(NAV_ANIM_MS)) }
                        ) {
                            OnboardingScreen(onDone = {
                                unlocked = true
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                    launchSingleTop = true
                                }
                            })
                        }
                        composable(Routes.HOME) {
                            HomeScreen(
                                onReceive = {
                                    navController.navigate(Routes.RECEIVE) {
                                        launchSingleTop = true
                                    }
                                },
                                onPay = {
                                    navController.navigate(Routes.PAY) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenSettings = {
                                    navController.navigate(Routes.SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                                onReset = {
                                    unlocked = true
                                    nfcPopupUri = null
                                    pendingPayPrefill = null
                                    navController.navigate(Routes.ONBOARDING) {
                                        popUpTo(0) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                        composable(Routes.RECEIVE) {
                            ReceiveScreen(
                                onBack = { navController.popBackStack() },
                                isAppUnlocked = unlocked
                            )
                        }
                        composable(Routes.PAY) {
                            PayScreen(
                                nfcReader = nfcReader,
                                onBack = { navController.popBackStack() },
                                isAppUnlocked = unlocked,
                                initialPrefill = pendingPayPrefill,
                                onPrefillConsumed = { pendingPayPrefill = null }
                            )
                        }
                        composable(Routes.SETTINGS) {
                            WalletSettingsScreen(
                                onBack = { navController.popBackStack() },
                                onWalletReset = {
                                    unlocked = true
                                    nfcPopupUri = null
                                    pendingPayPrefill = null
                                    navController.navigate(Routes.ONBOARDING) {
                                        popUpTo(0) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                    }

                    nfcPopupUri?.let { tappedUri ->
                        NfcTapPaySheet(
                            uri = tappedUri,
                            activity = this@MainActivity,
                            onOpenInPay = { prefill ->
                                nfcPopupUri = null
                                pendingPayPrefill = prefill
                                navController.navigate(Routes.PAY) {
                                    launchSingleTop = true
                                }
                            },
                            onDismiss = { nfcPopupUri = null }
                        )
                    }

                    if (!unlocked) {
                        AppLockOverlay(
                            error = lockError,
                            onUnlockClick = {
                                lockError = null
                                BiometricAuth.authenticate(
                                    activity = this@MainActivity,
                                    title = "Unlock Moo to Pay",
                                    subtitle = "Verify your fingerprint or screen lock to open your wallet",
                                    onSuccess = {
                                        lockError = null
                                        unlocked = true
                                    },
                                    onCancelOrError = { err -> lockError = err }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppLockOverlay(
    error: String?,
    onUnlockClick: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentUnlock = androidx.compose.runtime.rememberUpdatedState(onUnlockClick)

    // Wait until Activity window is resumed before triggering BiometricPrompt on cold launch.
    LaunchedEffect(lifecycleOwner) {
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            while (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                delay(50)
            }
        }
        delay(180)
        currentUnlock.value()
    }

    MooPageBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MooPill(text = "Wallet locked", tone = PillTone.DEFAULT, showDot = true)

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(28.dp),
                            ambientColor = BpBlue.copy(alpha = 0.14f),
                            spotColor = BpBlue.copy(alpha = 0.18f)
                        )
                        .clip(RoundedCornerShape(28.dp))
                        .background(MooTheme.palette.emblemGradient)
                        .border(1.dp, BpAccentLine, RoundedCornerShape(28.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_bp_cow_full),
                        contentDescription = stringResource(R.string.app_name),
                        tint = BpBlue,
                        modifier = Modifier.size(width = 64.dp, height = 56.dp)
                    )
                }
                Spacer(Modifier.height(22.dp))
                MooEyebrow(text = "BitPolito Wallet")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Unlock wallet",
                    style = MaterialTheme.typography.displaySmall,
                    color = BpBlueInk,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Verify your fingerprint or screen lock to continue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BpMuted,
                    textAlign = TextAlign.Center
                )
                error?.let {
                    Spacer(Modifier.height(16.dp))
                    MooNotice(it, tone = NoticeTone.DANGER)
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                MooPrimaryButton(
                    text = "Unlock wallet",
                    onClick = onUnlockClick,
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_bp_lock),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }
    }
}
