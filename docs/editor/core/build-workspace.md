# Build workspace

Open the game, then choose **Build → Build & Publish...**. The workspace builds a distribution of the current game. Run the project once before packaging so you know its entry script and assets work together.

![Build workspace with the package format and target selection](../../assets/images/core/build-workspace.png)

| Page | Use it for |
| --- | --- |
| **Package** | Choose the format and target. Check the project name, version, entry and configuration paths. |
| **Checks** | Scan dependencies and run selected checks. Open the source associated with a finding to correct a missing path. |
| **Release** | Inspect the plan for the release profile selected on Package. Check which signing, notarization or publish commands that profile configures before running it. |
| **Artifacts** | Inspect the output directory and generated artifacts. Check the command preview or copy it for a terminal build. |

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

1. On **Package**, choose **Portable Zip** for a player with Java 21, or **Desktop Bundle** to include a runtime. Select the target operating system and architecture. **Native installer** uses `jpackage` on the current host.
2. On **Checks**, run the dependency scan. If a background is missing, check the path and capitalization in the declaration, fix the file or script, then scan again. Review unused media separately before removing anything.
3. Build the selected target. Follow the Gradle task in the Run workspace. The first desktop bundle for a target can take longer while JVN obtains its runtime.
4. On **Artifacts**, open the output and smoke-test a fresh extraction. Start a game, save, return to the title menu and load the slot. Test on the target operating system before distributing a cross-target bundle.

The Build window reports the Gradle exit result and refreshes the package list. Select a file on **Artifacts** to copy its path. Each row shows its size and whether a SHA-256 sidecar exists. Choosing a game icon generates PNG, ICO and ICNS files from the same artwork.

The default artifact directory is `build/distributions/games/` in the engine workspace. A configured `jvnBuildDir` changes the base directory. For Gradle commands, native formats and release profile keys, use the [build system reference](../../project-setup/release/build-system.md).

[Release checklist](../../project-setup/release/deployment.md) · [Run workspace](run-console.md)
