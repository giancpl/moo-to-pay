# Security

Moo to Pay is experimental Signet software. Use disposable wallets and test bitcoin. The wallet contacts Second’s public Signet Ark and Esplora servers. Out-of-round payments have a sender and server collusion trust assumption until their VTXOs are refreshed in a round.

Recovery phrases are stored using Android Keystore-backed encrypted preferences. Wallet files, encrypted recovery data, and pending payment records are excluded from Android backup and device transfer. Wallet creation currently has no recovery-phrase export. Resetting or uninstalling may permanently remove access to a wallet. Keep recovery phrases and signing material private.

Each send requires an explicit confirmation. If a payment’s outcome is uncertain, use **Check payment status** to refresh Bark history. An unresolved send can block new sends, including after a restart, until the wallet can reconcile it.

## Report a vulnerability

Contact a BitPolito maintainer privately through the association’s established internal channels. A verified public-facing private reporting channel is required before public release. Share the app version, Android version, affected behavior, and reproducible steps using disposable Signet wallets. Omit recovery phrases, private keys, signing credentials, and wallet databases from any report.
