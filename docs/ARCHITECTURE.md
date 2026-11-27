# Architecture

Moo to Pay is a single Android application module. `MainActivity` hosts Compose navigation. Pay and Receive ViewModels use narrow wallet interfaces. The default implementation, `WalletRepository`, owns the native Bark wallet and exposes flows for status, balance, history, and receipt evidence.

## Wallet lifecycle

Onboarding asks Bark to generate or validate a recovery phrase. Wallet creation opens Bark against Signet and commits the phrase to encrypted preferences before exposing the wallet as ready. Bark’s data directory lives in app-private storage. Open, reset, send, and foreground and WorkManager sync use the same repository lock. Long-running round maintenance runs in a separate job and is stopped before the wallet closes. Background sync and native Bark notifications update balance and history.

## Pay

QR and NFC supply a BIP 321-style URI. The paste path can also supply a plain Ark address and amount. The parser accepts Ark query payments and performs decimal conversion using bounded integer arithmetic. The ViewModel validates the destination for Signet, requests a fee estimate, and presents the recipient, amount, and fee for approval.

The repository records the pending attempt before dispatching an out-of-round payment. A successful Bark call determines the send result. Balance and history refresh separately. If the SDK result is uncertain, **Check payment status** syncs and looks for a single new, matching outgoing movement with decisive status and balance evidence. The app preserves unresolved attempts across restarts and never resubmits them automatically.

## Receive

Receive derives a fresh Ark address and formats a BIP 321-style request. It can render the request as a QR code or share an address or URI. A foreground tap request also publishes the URI to an in-memory store used by the HCE service. It emulates an NFC Forum Type 4 NDEF tag with AID `D2760000850101`. The payer’s IsoDep reader validates the read size and reads the file in bounded chunks. The service serves the request only while armed and unlocked.

The repository presents positive Bark movements as receipt evidence. A receive request completes only when a movement identifies its address as the sole destination and its amount matches when specified. Other movements remain visible in history. The receive screen triggers lightweight sync while waiting, and round status remains a separate aspect of settlement.

## Verification

JVM tests cover URI parsing, NFC record encoding and lifecycle storage, receipt matching, reconciliation, and ViewModel payment states. Verify actual SDK movement fields, wallet lifecycle, HCE, and device-lock behavior on Signet with a signed APK and two physical devices. See the [README](../README.md) for build commands.


For the device handoff, use disposable Signet wallets. Verify these scenarios:

- Install on the oldest supported Android version and upgrade an existing Moo to Pay installation while retaining its wallet.
- Create, reopen, and restore a wallet. Try an invalid recovery phrase and verify a failed reset leaves its error visible.
- Confirm and cancel one request through each input path. Check that repeated callbacks and repeated taps on the confirmation button produce one send.
- During a receive session, send an unrelated movement or a mismatched amount and check that it appears in history without completing the request.
- Lock the receiver, background it, and leave the receive route. Verify that HCE is inactive throughout those states and that QR works after returning to the request.
- Interrupt connectivity during a send, reopen the app, and check the pending result. Exercise reset while a wallet sync is queued with an empty, disposable wallet.
