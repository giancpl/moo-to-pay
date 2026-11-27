# Contributing to Moo to Pay

Moo to Pay is maintained by BitPolito at Politecnico di Torino. Students and maintainers can propose changes with a short explanation of what the change does, how to reproduce it on Signet, and which tests cover it.

1. Follow the local setup in [the README](README.md) and verify the current checkout builds.
2. Keep changes focused. Follow the existing Kotlin and Compose conventions, keep payment logic testable, and retain upstream and asset notices.
3. Run the debug build, unit tests, and lint. For wallet, QR, or NFC changes, include the hardware, Android version, and Signet scenarios exercised.
4. In your review handoff, list the tests run, failures or environment limits, and any new dependency or compatibility requirement. Use the private reporting process in [SECURITY.md](SECURITY.md) for vulnerabilities.
