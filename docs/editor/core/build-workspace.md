# Build workspace

Open the game, then choose **Build → Build & Publish...**. The workspace builds a distribution of the current game. Run the project once before packaging so you know its entry script and assets work together.

![Build workspace with the package format and target selection](../../assets/images/core/build-workspace.png)

| Page | Use it for |
| --- | --- |
| **Package** | Choose the format and target. Check the project name, version, entry and configuration paths. |
| **Checks** | Scan dependencies and run selected checks. Open the source associated with a finding to correct a missing path. |
| **Release** | Inspect the plan for the release profile selected on Package. Check which signing, notarization or publish commands that profile configures before running it. |
| **Artifacts** | Select one package to verify and export, copy its path or inspect the build command. |

## Inspect project health

Save your changes, then choose **Project → Actions → Inspect Project Health**. The editor opens **Checks** and scans the project on disk in the background. You can also choose **Scan Game Content** from **Checks**. Neither action starts a build.

Use the severity selector or search by file, label, category or message. Each page shows up to 20 findings. The badges and **Copy Report** cover the entire scan. Choose **Open** on a VNS line to jump to the source. The build window minimizes so you can edit. For other findings, **Open** reveals the related file or directory. Scan again after saving a fix.

| Finding | How to use it |
| --- | --- |
| Script errors | Fix each undefined jump, call or choice target at the indicated line. A script included by another can reference its parent's labels. |
| Flow | Check local `[goto]` targets. A label with no static path from the script start may still be used by another script, a story map or Java. Check those entry points before removing it. |
| Assets | Resolve missing files and match the exact capitalization on disk. Review unreferenced assets for dynamic uses before deleting them. |
| Packaging | Resolve file or folder names that differ only in case. Rename Windows device names such as `CON.png` and paths containing characters Windows cannot extract. |

The flow check explores both outcomes of conditions, all choices, jumps and calls. It assumes a call can return and does not execute game code. Unreachable labels are informational. File portability and missing local `[goto]` findings are warnings. **Fail dependency checks on warnings** also makes warnings block the selected dependency check.

## Package a test build

1. On **Package**, choose **Portable ZIP** for a player with Java 21, or **Desktop bundle** to include a runtime. Select the target operating system and architecture. **Native installer** uses `jpackage` on the current host. Choosing a game icon generates PNG, ICO and ICNS files from the same artwork.
2. On **Checks**, run the dependency scan. If a background is missing, check the path and capitalization in the declaration, fix the file or script, then scan again. Review unused media separately before removing anything.
3. Choose **Ship Portable**, **Ship Desktop** or **Ship Native**. Follow the Gradle task in the [Run workspace](run-console.md). The first desktop bundle can take longer while JVN obtains its runtime.
4. Wait for a successful build. The Build window refreshes **Artifacts**. Check the filename and target before selecting a package. Earlier builds can still appear in this list.

## Export a verified package

1. On **Artifacts**, select the package for the tester’s platform. **SHA-256 available** means the companion file exists. Verification happens during export.
2. Choose **Export verified package…** and select an empty folder outside the build output. You can create a new folder in the picker.
3. Wait for **SHA-256 verified**. JVN checks the filename and compares the copied bytes against the build checksum. Share both files together, for example `My Game.zip` and `My Game.zip.sha256`.

**Copy package path** copies only the location. **Zip Output Folder** archives the whole output directory, which may include older builds and reports.

| If you see | Next step |
| --- | --- |
| **No checksum** or a disabled export button | Select a package with a checksum. If yours is missing, rebuild that target and choose **Refresh Artifacts**. |
| Invalid checksum, SHA-256 mismatch or a changed build | Wait for any active build to finish. Rebuild the affected target, refresh the list and select the new package. |
| The destination must be empty | Choose a fresh folder. Hidden files also count. Existing files stay in place. |

The checksum confirms that the copy matches the build. Test it on the target operating system. Extract the ZIP into a fresh folder or run the installer. Start a game, save, return to the title menu and [load the slot](../../runtime/systems/save-system.md). Check the [distribution checklist](../../project-setup/release/deployment.md#distribution-checklist) before publishing.

The default artifact directory is `build/distributions/games/` in the engine workspace. A configured `jvnBuildDir` changes the base directory. For Gradle commands, native formats and release profile keys, use the [build system reference](../../project-setup/release/build-system.md).

[Deployment and packaging](../../project-setup/release/deployment.md) · [Editor help](../README.md#troubleshooting)
