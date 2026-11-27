# Moo to Pay

**Tap. Pay. Moo.**

Moo to Pay is an experimental, self-custodial Android Bitcoin wallet maintained by **BitPolito**, the student association at Politecnico di Torino. It uses the Bark SDK for Ark payments and supports Lightning invoices and on-chain sends. Use Signet and test bitcoin when trying this build.

The wallet can share an Ark payment request over QR or NFC, create a Lightning invoice, scan or paste a payment request, and show recent movements and VTXOs. Review the destination, amount, and fee details before confirming a send.

## Android test APK

[Open the debug APK from a built local checkout](app/build/outputs/apk/debug/app-debug.apk). The APK is a local build artifact. Build it with the commands below if you are starting from a fresh clone.

Requires Android 7.0 (API 24) or newer. Use disposable wallets and select **Signet** in the wallet settings before testing.

## Build from source

Use JDK 17 and Android SDK Platform 35. Set `JAVA_HOME` to JDK 17 and point Android Studio, `ANDROID_HOME`, or a local `local.properties` at the SDK. The Gradle wrapper resolves dependencies from Google, Maven Central, and Bark’s GitLab Maven registry.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The app ID `it.bitpolito.mootopay` installs alongside Bark to Pay with separate wallet storage. Keep the original app installed if you still need its wallet. Moo to Pay supports recovery from an existing valid phrase.

For a signed release, have the BitPolito signing-key custodian set `storeFile`, `keyAlias`, `storePassword`, and `keyPassword` in a local, gitignored `keystore.properties`, then run `./gradlew :app:assembleRelease`. Store signing keys and credentials outside the repository. Release signing, device verification, and the licensing checks below precede distribution.

## Try it on Signet

1. Select **Signet** and create disposable wallets on two test devices. In the payer’s wallet, open **Receive**, choose **Or show Ark address (any amount)**, and copy the address. Request an Ark payout from the [Second Signet faucet](https://signet.2nd.dev/).
2. On the payee, open **Receive**, enter an amount, and choose **Ready for NFC tap**. On the payer, open **Pay**, tap the two NFC-capable phones together or scan the QR code, and confirm the payment.
3. Check the payee’s receive screen and both wallets’ history. For testing without NFC, use the QR code or Android’s share sheet to send the receive request to the payer and paste it into **Pay**.

An emulator can exercise QR or pasted requests. NFC and HCE require compatible physical devices. Second’s public Ark and Esplora endpoints must be reachable. Out-of-round receipts can appear as settling pending a round. A send with an uncertain outcome pauses further sends until Bark history supplies a definitive result. Use the recovery phrase backup flow in wallet settings. Android backup and device transfer exclude wallet and recovery data.

## Attribution and licensing

Moo to Pay is based on [Bark to Pay](https://github.com/TumaBitcoiner/bark-to-pay) by TumaBitcoiner. The historical Bark to Pay dog sound was trimmed from [Barking of a dog by Amada44](https://commons.wikimedia.org/wiki/File:Barking_of_a_dog.ogg) under [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/). Moo to Pay uses the device notification sound and temporary cow artwork.

[MIT](https://opensource.org/license/mit) is the proposed application license. Before public distribution, record the upstream authorization to license the inherited code under MIT, include the approved license and notices, and verify the redistribution terms and notices for the pinned SDK and bundled dependencies.

See [architecture](docs/ARCHITECTURE.md), [contributing](CONTRIBUTING.md), [security](SECURITY.md), and the [roadmap](ROADMAP.md).
