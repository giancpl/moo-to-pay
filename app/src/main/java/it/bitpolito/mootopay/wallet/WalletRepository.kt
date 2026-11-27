package it.bitpolito.mootopay.wallet

import android.annotation.SuppressLint
import android.content.Context
import it.bitpolito.mootopay.bip321.Bip321
import it.bitpolito.mootopay.bip321.PaymentTarget
import it.bitpolito.mootopay.sync.SyncWorker
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import tech.second.bark.notificationsFlow
import uniffi.bark.LightningSendStatus
import uniffi.bark.Movement
import uniffi.bark.Vtxo
import uniffi.bark.VtxoState
import uniffi.bark.Wallet
import uniffi.bark.WalletNotification
import uniffi.bark.WalletOpenArgs
import uniffi.bark.generateMnemonic
import uniffi.bark.validateArkAddress
import uniffi.bark.validateMnemonic

@SuppressLint("StaticFieldLeak") // Application context only.
object WalletRepository : PayWallet, ReceiveWallet {

    enum class Status { UNINITIALIZED, OPENING, READY, ERROR }

    class InvalidRecoveryPhrase : IllegalArgumentException()

    private const val OPEN_ATTEMPTS = 3
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val walletMutex = Mutex()

    private lateinit var appContext: Context
    private val mnemonicStore by lazy { MnemonicStore(appContext) }
    private lateinit var pendingStore: PendingPaymentStore
    private var pendingEntry: PendingPaymentStore.Entry? = null
    private var pendingReadFailed = false
    private var wallet: Wallet? = null
    private var notificationJob: Job? = null
    private var maintenanceJob: Job? = null

    private val _status = MutableStateFlow(Status.UNINITIALIZED)
    val status = _status.asStateFlow()
    private val _balanceSats = MutableStateFlow<ULong?>(null)
    val balanceSats = _balanceSats.asStateFlow()
    private val _balanceSummary = MutableStateFlow<BalanceSummary?>(null)
    val balanceSummary = _balanceSummary.asStateFlow()
    private val _history = MutableStateFlow<List<Movement>>(emptyList())
    val history = _history.asStateFlow()
    private val _vtxos = MutableStateFlow<List<VtxoItem>>(emptyList())
    val vtxos = _vtxos.asStateFlow()
    private val _vtxoHealth = MutableStateFlow(VtxoHealth())
    val vtxoHealth = _vtxoHealth.asStateFlow()
    private val _serverInfo = MutableStateFlow<ServerInfo?>(null)
    val serverInfo = _serverInfo.asStateFlow()
    private val _isBackedUp = MutableStateFlow(false)
    val isBackedUp = _isBackedUp.asStateFlow()
    private val _receipts = MutableStateFlow<List<Receipt>>(emptyList())
    override val receipts = _receipts.asStateFlow()
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError = _lastError.asStateFlow()
    private val _paymentDataStale = MutableStateFlow(false)
    override val paymentDataStale = _paymentDataStale.asStateFlow()
    private val _pendingPayment = MutableStateFlow<PendingPayment?>(null)
    override val pendingPayment = _pendingPayment.asStateFlow()

    /** WorkManager can start the process before an activity runs. */
    @Synchronized
    fun init(context: Context) {
        if (::appContext.isInitialized) return
        val application = context.applicationContext
        pendingStore = PendingPaymentStore(application)
        try {
            updatePending(pendingStore.read())
        } catch (_: Exception) {
            pendingReadFailed = true
        }
        appContext = application
        runCatching { _isBackedUp.value = mnemonicStore.isBackedUp() }
    }

    fun shouldShowWallet(): Boolean = try {
        mnemonicStore.exists() || walletDir().exists()
    } catch (_: Exception) {
        true
    }

    suspend fun createWallet() = withWalletLock {
        provisionWallet(generateMnemonic(), backedUp = false)
    }

    suspend fun restoreWallet(mnemonic: String) = withWalletLock {
        val normalized = mnemonic.trim().lowercase().split(Regex("\\s+")).joinToString(" ")
        if (!validateMnemonic(normalized)) throw InvalidRecoveryPhrase()
        provisionWallet(normalized, backedUp = true)
    }

    /** Reads recovery words on demand for the FLAG_SECURE backup flow; never cached or logged. */
    suspend fun readRecoveryWords(): List<String> = withWalletLock {
        val phrase = checkNotNull(mnemonicStore.get()) { "No recovery phrase stored" }
        phrase.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    }

    suspend fun confirmBackupCompleted() = withWalletLock {
        mnemonicStore.markBackedUp()
        _isBackedUp.value = true
    }

    suspend fun openStored(): Boolean = withWalletLock { openStoredLocked() }

    suspend fun retryOpen() {
        check(openStored()) { "No stored wallet" }
    }

    suspend fun resetWallet() = withWalletLock {
        withContext(NonCancellable) {
            try {
                SyncWorker.cancel(appContext)
                closeWallet()
                check(walletDir().deleteRecursively()) { "Could not remove wallet data" }
                pendingStore.clear()
                updatePending(null)
                pendingReadFailed = false
                mnemonicStore.clear()
                _isBackedUp.value = false
                _balanceSats.value = null
                _balanceSummary.value = null
                _history.value = emptyList()
                _vtxos.value = emptyList()
                _vtxoHealth.value = VtxoHealth()
                _serverInfo.value = null
                _receipts.value = emptyList()
                _paymentDataStale.value = false
                _lastError.value = null
                _status.value = Status.UNINITIALIZED
            } catch (e: Exception) {
                _status.value = Status.ERROR
                _lastError.value = "Could not reset wallet. Try again."
                throw e
            }
        }
    }

    suspend fun syncOnce() = withWalletLock {
        if (!openStoredLocked()) return@withWalletLock
        val current = requireWallet()
        current.sync()
        runCatching { current.tryClaimAllLightningReceives(false) }
        refreshData(current)
        requestMaintenance(current)
    }

    suspend fun refreshWalletData() = withWalletLock {
        val current = wallet ?: return@withWalletLock
        refreshData(current)
    }

    suspend fun estimateVtxoRefresh(): Pair<Int, ULong> = withWalletLock {
        val current = requireWallet()
        val toRefresh = current.getVtxosToRefresh()
        if (toRefresh.isEmpty()) return@withWalletLock 0 to 0uL
        val fee = runCatching { current.estimateRefreshFee(toRefresh.map { it.id }).feeSats }
            .getOrDefault(0uL)
        toRefresh.size to fee
    }

    suspend fun refreshVtxosInRound() = withWalletLock {
        val current = requireWallet()
        current.maintenanceRefresh()
        refreshData(current)
    }

    suspend fun estimateRefreshAllSpendableFee(): Pair<Int, ULong> = withWalletLock {
        val current = requireWallet()
        val spendable = current.spendableVtxos()
        if (spendable.isEmpty()) return@withWalletLock 0 to 0uL
        val fee = runCatching { current.estimateRefreshFee(spendable.map { it.id }).feeSats }
            .getOrDefault(0uL)
        spendable.size to fee
    }

    suspend fun estimateSingleVtxoRefreshFee(vtxoId: String): ULong = withWalletLock {
        val current = requireWallet()
        runCatching { current.estimateRefreshFee(listOf(vtxoId)).feeSats }
            .getOrDefault(0uL)
    }

    suspend fun refreshAllSpendableVtxos() = withWalletLock {
        val current = requireWallet()
        val ids = current.spendableVtxos().map { it.id }
        if (ids.isNotEmpty()) {
            current.refreshVtxos(ids)
            refreshData(current)
        }
    }

    suspend fun refreshSingleVtxo(vtxoId: String) = withWalletLock {
        val current = requireWallet()
        current.refreshVtxos(listOf(vtxoId))
        refreshData(current)
    }

    override suspend fun newAddress(): String = withWalletLock { requireWallet().newAddress() }

    override suspend fun sync() = withWalletLock {
        val current = requireWallet()
        current.sync()
        refreshData(current)
    }

    override suspend fun createLightningInvoice(
        amountSats: ULong,
        description: String?
    ): LightningInvoiceInfo = withWalletLock {
        val current = requireWallet()
        val fee = runCatching { current.estimateLightningReceiveFee(amountSats).feeSats }
            .getOrDefault(0uL)
        val invoice = current.bolt11Invoice(amountSats, description, null)
        LightningInvoiceInfo(
            invoice = invoice.invoice,
            paymentHash = invoice.paymentHash,
            amountSats = invoice.amountSats,
            feeSats = fee
        )
    }

    override suspend fun checkLightningReceiveClaimed(paymentHash: String): Long? = withWalletLock {
        val current = requireWallet()
        runCatching { current.sync() }
        runCatching { current.tryClaimAllLightningReceives(false) }
        val receive = runCatching { current.lightningReceiveState(paymentHash) }.getOrNull()
        val claimed = receive != null && (
            receive.settledAt != null ||
                receive.state.contains("settled", ignoreCase = true) ||
                receive.state.contains("claimed", ignoreCase = true) ||
                receive.state.contains("finished", ignoreCase = true)
            )
        if (claimed) {
            refreshData(current)
            (receive?.amountSats ?: 0uL).toLong()
        } else {
            null
        }
    }

    override fun isValidSignetAddress(address: String): Boolean =
        address.startsWith("tark1", ignoreCase = true) && validateArkAddress(address)

    override suspend fun estimateFee(address: String, amountSats: ULong): ULong = withWalletLock {
        val current = requireWallet()
        if (!current.validateArkoorAddress(address)) {
            throw Bip321.InvalidUriException("This wallet cannot pay that Ark address")
        }
        current.estimateArkoorPaymentFee(amountSats).feeSats
    }

    override suspend fun estimateTargetFee(target: PaymentTarget, amountSats: ULong): ULong =
        when (target.rail) {
            PaymentTarget.Rail.ARK -> estimateFee(target.destination, amountSats)
            PaymentTarget.Rail.LIGHTNING_INVOICE,
            PaymentTarget.Rail.LIGHTNING_ADDRESS -> withWalletLock {
                requireWallet().estimateLightningSendFee(amountSats).feeSats
            }
            PaymentTarget.Rail.ONCHAIN -> withWalletLock {
                requireWallet().estimateSendOnchainFee(target.destination, amountSats).feeSats
            }
        }

    override suspend fun sendPayment(target: PaymentTarget, amountSats: ULong): SendOutcome =
        when (target.rail) {
            PaymentTarget.Rail.ARK -> sendArkoor(target.destination, amountSats)
            PaymentTarget.Rail.LIGHTNING_INVOICE -> withWalletLock {
                check(!pendingReadFailed && pendingEntry == null) { "Pending payment must be checked first" }
                val current = requireWallet()
                val overrideAmount = if (target.invoiceHasEmbeddedAmount) null else amountSats
                val status = try {
                    current.payLightningInvoice(target.destination, overrideAmount, true)
                } finally {
                    scheduleDataRefresh(current)
                }
                when (status) {
                    is LightningSendStatus.Paid,
                    is LightningSendStatus.InProgress -> SendOutcome.Sent(amountSats)
                    LightningSendStatus.Unknown -> SendOutcome.Failed
                }
            }
            PaymentTarget.Rail.LIGHTNING_ADDRESS -> withWalletLock {
                check(!pendingReadFailed && pendingEntry == null) { "Pending payment must be checked first" }
                val current = requireWallet()
                val status = try {
                    current.payLightningAddress(target.destination, amountSats, target.label, true)
                } finally {
                    scheduleDataRefresh(current)
                }
                when (status) {
                    is LightningSendStatus.Paid,
                    is LightningSendStatus.InProgress -> SendOutcome.Sent(amountSats)
                    LightningSendStatus.Unknown -> SendOutcome.Failed
                }
            }
            PaymentTarget.Rail.ONCHAIN -> withWalletLock {
                check(!pendingReadFailed && pendingEntry == null) { "Pending payment must be checked first" }
                val current = requireWallet()
                try {
                    current.sendOnchain(target.destination, amountSats)
                } finally {
                    scheduleDataRefresh(current)
                }
                SendOutcome.Sent(amountSats)
            }
        }

    override suspend fun sendArkoor(address: String, amountSats: ULong): SendOutcome = withWalletLock {
        check(!pendingReadFailed) { "Could not read the previous payment record" }
        pendingEntry?.let { return@withWalletLock SendOutcome.Pending(it.payment) }
        val current = requireWallet()
        require(isValidSignetAddress(address) && amountSats in 1uL..Bip321.MAX_MONEY_SATS) {
            "Invalid Signet payment"
        }
        if (!current.validateArkoorAddress(address)) return@withWalletLock SendOutcome.Failed
        val payment = PendingPayment(address, amountSats)
        val ids = current.history().asSequence()
            .filter { it.sentToAddresses.any { destination -> destination.equals(address, ignoreCase = true) } }
            .map { it.id }.toSet()
        val entry = PendingPaymentStore.Entry(payment, ids)
        currentCoroutineContext().ensureActive()

        withContext(NonCancellable) {
            pendingStore.write(entry)
            updatePending(entry)
            try {
                current.sendArkoorPayment(address, amountSats)
            } catch (_: Exception) {
                return@withContext SendOutcome.Pending(payment)
            }

            acknowledgePending()
            scheduleDataRefresh(current)
            SendOutcome.Sent(amountSats)
        }
    }

    override suspend fun checkPendingPayment(): SendOutcome? = withWalletLock {
        val entry = pendingEntry ?: return@withWalletLock null
        val current = requireWallet()
        current.sync()
        val movements = current.history()
        publishHistory(movements)
        val payment = entry.payment
        val outcome = reconcilePendingPayment(
            payment, entry.seenMovementIds, movements.map { it.toOutgoingMovement() }
        )
        if (outcome !is SendOutcome.Pending) acknowledgePending()
        outcome
    }

    private fun acknowledgePending() {
        try {
            pendingStore.clear()
            updatePending(null)
        } catch (_: IllegalStateException) {
            // The payment result remains authoritative even when clearing the record fails.
        }
    }

    private fun updatePending(entry: PendingPaymentStore.Entry?) {
        pendingEntry = entry
        _pendingPayment.value = entry?.payment
    }

    private fun scheduleInitialSync(current: Wallet) {
        _paymentDataStale.value = true
        scope.launch {
            withWalletLock {
                if (current !== wallet) return@withWalletLock
                runCatching { current.tryClaimAllLightningReceives(false) }
                refreshDataInBackground(current)
            }
        }
    }

    private fun scheduleDataRefresh(current: Wallet) {
        _paymentDataStale.value = true
        scope.launch {
            withWalletLock {
                if (current !== wallet) return@withWalletLock
                refreshDataInBackground(current)
            }
        }
    }

    private suspend fun provisionWallet(mnemonic: String, backedUp: Boolean) {
        check(!mnemonicStore.exists() && !walletDir().exists()) { "Wallet data already exists" }
        try {
            openWallet(mnemonic, creating = true, backedUp = backedUp)
        } catch (e: Exception) {
            withContext(NonCancellable) {
                if (!mnemonicStore.exists()) walletDir().deleteRecursively()
            }
            throw e
        }
    }

    private suspend fun openStoredLocked(): Boolean {
        if (wallet != null && _status.value == Status.READY) return true
        try {
            closeWallet()
            val mnemonic = mnemonicStore.get()
            if (mnemonic == null) {
                check(!walletDir().exists()) { "Wallet data exists without a recovery phrase" }
                return false
            }
            _isBackedUp.value = mnemonicStore.isBackedUp()
            openWallet(mnemonic, creating = false, backedUp = _isBackedUp.value)
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _status.value = Status.ERROR
            _lastError.value = walletOpenMessage()
            throw e
        }
    }

    private suspend fun openWallet(mnemonic: String, creating: Boolean, backedUp: Boolean) {
        _status.value = Status.OPENING
        _lastError.value = null
        try {
            val current = openWithRetry(mnemonic)
            wallet = current
            if (creating) {
                mnemonicStore.put(mnemonic, backedUp = backedUp)
                _isBackedUp.value = backedUp
            }
            _status.value = Status.READY
            observeNotifications(current)
            runCatching { SyncWorker.schedule(appContext) }
            scheduleInitialSync(current)
        } catch (e: Exception) {
            withContext(NonCancellable) {
                try {
                    closeWallet()
                } catch (closeError: Exception) {
                    e.addSuppressed(closeError)
                }
            }
            _status.value = if (e is CancellationException) Status.UNINITIALIZED else Status.ERROR
            _lastError.value = walletOpenMessage()
            throw e
        }
    }

    private suspend fun openWithRetry(mnemonic: String): Wallet {
        for (attempt in 1..OPEN_ATTEMPTS) {
            check(Connectivity.isOnline(appContext)) { "No internet connection" }
            try {
                return Wallet.open(
                    network = WalletConfig.NETWORK,
                    mnemonicOrSeed = mnemonic,
                    config = WalletConfig.barkConfig(),
                    args = WalletOpenArgs(
                        runDaemon = true,
                        datadir = walletDir().apply { mkdirs() }.absolutePath,
                        onchain = null,
                        createIfNotExists = true,
                        createWithoutServer = false,
                        skipRecovery = false
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (attempt == OPEN_ATTEMPTS) throw e
                delay(1_000L * (1 shl (attempt - 1)))
            }
        }
        error("Could not open wallet")
    }

    fun walletOpenMessage(): String = if (Connectivity.isOnline(appContext)) {
        "Could not open wallet. Check the recovery phrase or try again."
    } else {
        "No internet connection"
    }

    private fun observeNotifications(current: Wallet) {
        notificationJob = scope.launch {
            current.notificationsFlow().collect { notification ->
                withWalletLock {
                    if (current !== wallet) return@withWalletLock
                    if (notification is WalletNotification.MovementCreated &&
                        notification.movement.effectiveBalanceSats > 0
                    ) requestMaintenance(current)
                    refreshDataInBackground(current)
                }
            }
        }
    }

    private fun requestMaintenance(current: Wallet) {
        if (maintenanceJob?.isActive == true) return
        maintenanceJob = scope.launch {
            try {
                current.maintenanceRefresh()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The next sync can try again.
            }
        }
    }

    private suspend fun closeWallet() {
        notificationJob?.cancelAndJoin()
        notificationJob = null
        maintenanceJob?.cancelAndJoin()
        maintenanceJob = null
        wallet?.let { current ->
            current.stopDaemonWait()
            current.close()
        }
        wallet = null
    }

    private suspend fun refreshDataInBackground(current: Wallet) {
        try {
            refreshData(current)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _paymentDataStale.value = true
        }
    }

    private suspend fun refreshData(current: Wallet) {
        val bal = current.balance()
        _balanceSats.value = bal.spendableSats
        _balanceSummary.value = BalanceSummary(
            spendableSats = bal.spendableSats,
            pendingInRoundSats = bal.pendingInRoundSats,
            pendingBoardSats = bal.pendingBoardSats,
            pendingLightningSendSats = bal.pendingLightningSendSats,
            claimableLightningReceiveSats = bal.claimableLightningReceiveSats,
            pendingExitSats = bal.pendingExitSats,
        )
        publishHistory(current.history())

        runCatching {
            val refreshIds = current.getVtxosToRefresh().map { it.id }.toSet()
            val mapped = current.vtxos()
                .sortedByDescending { it.amountSats }
                .map { it.toVtxoItem(refreshIds) }
            _vtxos.value = mapped
            val nextRefresh = runCatching { current.getNextRequiredRefreshBlockheight() }.getOrNull()
            val firstExpiry = runCatching { current.getFirstExpiringVtxoBlockheight() }.getOrNull()
            _vtxoHealth.value = VtxoHealth(
                spendableCount = mapped.count { it.isSpendable },
                refreshNeededCount = refreshIds.size,
                nextRefreshHeight = nextRefresh,
                firstExpiryHeight = firstExpiry,
            )
        }

        if (_serverInfo.value == null) {
            runCatching {
                val info = current.arkInfo()
                val fp = current.fingerprint()
                if (info != null) {
                    _serverInfo.value = ServerInfo(
                        walletFingerprint = fp,
                        serverPubkey = info.serverPubkey,
                        roundIntervalSecs = info.roundIntervalSecs,
                        vtxoLifetimeBlocks = info.vtxoLifetime,
                        vtxoExitDeltaBlocks = info.vtxoExitDelta,
                    )
                }
            }
        }

        _paymentDataStale.value = false
    }

    private fun Vtxo.toVtxoItem(refreshIds: Set<String>): VtxoItem {
        val stateName = when (state) {
            is VtxoState.Spendable -> "Spendable"
            is VtxoState.Locked -> "Locked"
            is VtxoState.Spent -> "Spent"
            is VtxoState.Exited -> "Exited"
        }
        return VtxoItem(
            id = id,
            amountSats = amountSats,
            expiryHeight = expiryHeight,
            kind = kind.replace('_', ' '),
            stateLabel = stateName,
            isSpendable = state is VtxoState.Spendable,
            needsRefresh = id in refreshIds,
        )
    }

    private fun publishHistory(movements: List<Movement>) {
        _history.value = movements.sortedByDescending { it.createdAt }
        _receipts.value = movements.asSequence()
            .filter { it.effectiveBalanceSats > 0 }
            .map { Receipt(it.receivedOnAddresses, it.effectiveBalanceSats) }
            .toList()
    }

    private fun Movement.toOutgoingMovement() = OutgoingMovement(
        id, sentToAddresses, intendedBalanceSats, effectiveBalanceSats, offchainFeeSats, status
    )

    private suspend fun <T> withWalletLock(action: suspend () -> T): T =
        withContext(Dispatchers.IO) { walletMutex.withLock { action() } }

    private fun walletDir() = File(appContext.filesDir, "wallet")
    private fun requireWallet(): Wallet = checkNotNull(wallet) { "Wallet not open yet" }
}
