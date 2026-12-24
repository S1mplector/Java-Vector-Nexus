# Desktop release checks

## Installed engine

Build each installer on its target OS and architecture. The Hub packages the Editor and Runtime classpaths produced by `prepareFastLaunch`. The two Java argument files use relative paths under `.jvn-desktop`. The installed Editor starts in the engine workspace. Run on a VN project passes arguments directly to the bundled JVM, including spaces, apostrophes and Unicode. The Hub checks for releases in the background. An unavailable feed does not block startup.

Source checkouts retain the Gradle workflow. Profiling, arbitrary Gradle projects, source rebuilds and release exports can require a network connection. A successful Java dry run only proves that Java resolves the entry point.

## Recovery

- If the installed desktop payload fails its checksum check, relaunch the packaged Hub. It stages and checks a fresh copy before moving the previous workspace to a sibling backup. The installer cache is separate from user game projects. Keep projects outside the engine cache.
- Use Update Engine to open the release list and install a newer or older build. Keep the previous installer and a project backup before upgrading. No downloaded installer runs automatically.
- While the Editor is running, dirty file tabs are sampled every 15 seconds. Under File, open the save submenu and choose Open Recovery Draft. Choose the copy by filename and time, inspect it and use Save As. Drafts are local plaintext under `~/.jvn-editor/drafts`. Saving or discarding clears the current session's draft. Recovered copies remain until removed. A crash can lose edits since the last completed snapshot.
- VN saves with a newer schema are refused on load and overwrite. For an older JSON slot, the first migration keeps the original beside it with a `.pre-migration` suffix. Back up the entire save folder before restoring. Close the game before replacing a slot.

## Signing a native build

Run `scripts/package-native-hub.py` on a trusted release host with the signing credentials already provisioned. Set `JVN_REQUIRE_SIGNING=1` for Windows or macOS publisher builds.

- On Windows set `JVN_WIN_SIGN_SHA1` to the certificate thumbprint in the signing account's store. Optional overrides are `JVN_SIGNTOOL` and `JVN_TIMESTAMP_URL`. The packaging script signs and verifies the launcher and installer.
- On macOS set `JVN_MAC_SIGN_IDENTITY` to the Developer ID Application identity. Set `JVN_MAC_NOTARY_PROFILE` to a configured notarytool keychain profile for disk image submission and stapling. Signing alone does not verify notarization. Test the downloaded installer on a clean machine.

## Release evidence

Build from a clean checkout with JDK 21. Run `./gradlew :hub:test :hub:packageEngineHubLiteJar` and start the Engine Hub packages workflow on a feature branch from the Actions tab. That workflow never publishes. Do not use a release branch for a rehearsal.

The packaging checks resolve the installed Editor, Launcher and Runtime and verify a fixture with the bundled runtime. Linux also exercises the new project wizard, previews an edited VNS file, saves, reopens, exports and verifies the extracted portable game. The wizard course and editable shipping fixture are separate projects.

Before publishing, independently start each installed GUI with networking off and empty Gradle caches. Create a project, preview an edit, reopen it, force a draft recovery in a disposable copy, then reconnect for export. Confirm the shipped game runs outside the checkout. Record OS, architecture, startup time, package digest and the result. Check older projects, plugin loading, VNS and JES parsing and save migration against the previous supported release. These checks do not establish a blanket 1.0 compatibility guarantee.
