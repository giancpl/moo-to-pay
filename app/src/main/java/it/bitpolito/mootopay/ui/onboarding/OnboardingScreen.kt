package it.bitpolito.mootopay.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.bitpolito.mootopay.R
import it.bitpolito.mootopay.ui.common.MooCard
import it.bitpolito.mootopay.ui.common.MooEyebrow
import it.bitpolito.mootopay.ui.common.MooNotice
import it.bitpolito.mootopay.ui.common.MooPageBackground
import it.bitpolito.mootopay.ui.common.MooPill
import it.bitpolito.mootopay.ui.common.MooPrimaryButton
import it.bitpolito.mootopay.ui.common.MooSecondaryButton
import it.bitpolito.mootopay.ui.common.NoticeTone
import it.bitpolito.mootopay.ui.common.PillTone
import it.bitpolito.mootopay.ui.common.mooTextFieldColors
import it.bitpolito.mootopay.ui.theme.BpAccentLine
import it.bitpolito.mootopay.ui.theme.BpBg
import it.bitpolito.mootopay.ui.theme.BpBlue
import it.bitpolito.mootopay.ui.theme.BpBlueInk
import it.bitpolito.mootopay.ui.theme.BpMuted
import it.bitpolito.mootopay.ui.theme.MooTheme
import it.bitpolito.mootopay.wallet.WalletRepository
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    var restoreMode by remember { mutableStateOf(false) }
    var mnemonicInput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(containerColor = BpBg) { padding ->
        MooPageBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_bitpolito_logo),
                        contentDescription = "BitPolito",
                        tint = Color.Unspecified,
                        modifier = Modifier.width(108.dp)
                    )
                    MooPill(text = "Signet", tone = PillTone.DEFAULT, showDot = true)
                }

                Column(
                    modifier = Modifier.padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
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
                        text = "Moo to Pay",
                        style = MaterialTheme.typography.displaySmall,
                        color = BpBlueInk,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.tagline),
                        style = MaterialTheme.typography.titleMedium,
                        color = BpBlue,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Self-custodial Ark & Lightning wallet for your phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BpMuted,
                        textAlign = TextAlign.Center
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    MooCard(cornerRadius = 22.dp) {
                        AnimatedContent(
                            targetState = Triple(busy, restoreMode, Unit),
                            label = "onboardingCard"
                        ) { (isBusy, isRestore, _) ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (isBusy) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        CircularProgressIndicator(color = BpBlue)
                                        Spacer(Modifier.height(16.dp))
                                        Text(
                                            "Opening wallet…",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = BpBlueInk
                                        )
                                    }
                                } else if (!isRestore) {
                                    MooPrimaryButton(
                                        text = "Create wallet",
                                        onClick = {
                                            busy = true
                                            error = null
                                            scope.launch {
                                                runCatching { WalletRepository.createWallet() }
                                                    .onSuccess { onDone() }
                                                    .onFailure {
                                                        error = WalletRepository.walletOpenMessage()
                                                        busy = false
                                                    }
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_bp_wallet),
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    MooSecondaryButton(
                                        text = "Restore from recovery phrase",
                                        onClick = {
                                            error = null
                                            restoreMode = true
                                        }
                                    )
                                } else {
                                    Text(
                                        "Restore wallet",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = BpBlueInk
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Paste your 12-word Signet recovery phrase to reopen your wallet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BpMuted
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    OutlinedTextField(
                                        value = mnemonicInput,
                                        onValueChange = { mnemonicInput = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Recovery phrase") },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = mooTextFieldColors(),
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        minLines = 2
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    MooPrimaryButton(
                                        text = "Restore wallet",
                                        enabled = mnemonicInput.isNotBlank(),
                                        onClick = {
                                            busy = true
                                            error = null
                                            scope.launch {
                                                runCatching { WalletRepository.restoreWallet(mnemonicInput) }
                                                    .onSuccess {
                                                        mnemonicInput = ""
                                                        onDone()
                                                    }
                                                    .onFailure {
                                                        error = if (it is WalletRepository.InvalidRecoveryPhrase) {
                                                            "Invalid recovery phrase"
                                                        } else {
                                                            WalletRepository.walletOpenMessage()
                                                        }
                                                        busy = false
                                                    }
                                            }
                                        }
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    MooSecondaryButton(
                                        text = "Back",
                                        onClick = {
                                            mnemonicInput = ""
                                            error = null
                                            restoreMode = false
                                        }
                                    )
                                }
                            }
                        }

                        error?.let { msg ->
                            Spacer(Modifier.height(14.dp))
                            MooNotice(msg, tone = NoticeTone.DANGER)
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.network_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = BpMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
