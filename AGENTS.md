# Working on Moo to Pay

- Keep the Android app on Signet. Preserve the public Second endpoints, NFC AID, and pinned Bark SDK unless a task explicitly changes them.
- Use JDK 17, Android SDK 35, and the project’s Gradle wrapper. Run `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` after code changes and record any unavailable checks.
- Put Android and Bark integration behind the wallet repository. Keep payment validation and state transitions testable. Use integer sats and require confirmation for every send.
- Keep mnemonics, private keys, signing credentials, and wallet files out of logs, fixtures, screenshots, Git, and issue reports. Use disposable Signet wallets for testing.
- Preserve upstream and asset attribution. Confirm the approved license and notices before public distribution.
- Preserve Git history and existing user edits. Create commits, push, or publish only with explicit authorization.
