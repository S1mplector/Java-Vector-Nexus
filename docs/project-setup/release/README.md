# JVN Build And Release Docs

```mermaid
flowchart TD
  accTitle: Release a tested project with matching documentation
  accDescr: Validate source and assets, test the full runtime, check source availability, build the chosen target, verify the package, then publish notes and synchronize documentation.
  Source["Scripts, configuration, assets"] --> Validate["Validate and test"]
  Validate --> Runtime["Play full runtime and both routes"]
  Runtime --> Terms["Check notices and source availability"]
  Terms --> Build["Build selected target"]
  Build --> Verify["Verify package and target behavior"]
  Verify --> Publish["Publish version and release notes"]
  Publish --> Docs["Sync website from matching source"]
```

> [!IMPORTANT]
> Native packages need their target environment. Passing a source build is not evidence that every installer or backend has been verified.

Use this hub when the question is "how do we ship this game?"

For a guided desktop build, follow the [Build workspace walkthrough](../../editor/core/build-workspace.md).

## Pick The Output First

| Output | Best For | Player Needs Java? | Built From One Machine For Multiple Targets? |
|---|---|---:|---:|
| Portable zip | Internal handoff, debug drops, teams that already control the runtime | Java 21+, full JDK for inline Java | Yes |
| Desktop bundle | Normal desktop shipping, itch uploads, QA builds, external testers | No | Yes |
| Native package | Final installer/app-bundle polish | No | Not locally; use matching host or CI |

## Start Here

- [Build System](build-system.md) - commands, targets, runtime cache, release profiles
- [Deployment & Packaging](deployment.md) - broader packaging strategy, asset bundling, distribution tradeoffs

- [Game Licensing and JVN Attribution](licensing.md) - optional credit, packaged notices and MPL 2.0 source requirements
- [License Acceptance and Receipts](license-acceptance.md) - optional local records and verification

## Common Routes

### I want to build from the editor

1. Open the game and save your changes. If another program changed a script, [resolve the save conflict](../../editor/core/editor.md#save-conflicts-and-recovery) first.
2. Choose **Build → Build & Publish...** or the project root’s **Build** button. Follow the [test build walkthrough](../../editor/core/build-workspace.md#package-a-test-build).
3. On **Artifacts**, [export one verified package](../../editor/core/build-workspace.md#export-a-verified-package) with its matching checksum. Test that copy on the target platform.

### I want a self-contained cross-target build

1. Use [Build System](build-system.md#desktop-bundles)
2. Prefer `./jvnw dist-runtime-all -PjvnGameProject=/path/to/game`
3. Use `./jvnw runtime-cache` and `./jvnw runtime-cache-clear` to manage cached runtimes

### I want to catch broken assets before shipping

1. In **Build & Publish...**, choose **Checks → Scan Game Content** for the [project health report](../../editor/core/build-workspace.md#inspect-project-health), or run `./gradlew validateJvnGameDependencies -PjvnGameProject=<dir> -PjvnShowInfo=true`.
2. Fix errors first. They block packaging.
3. Review warnings for missing media and broken references. Check whether game code loads an asset dynamically before removing it.

### I want native installers or app bundles

1. Read [Build System](build-system.md#local-native-packaging)
2. Use [Build System](build-system.md#cross-host-native-builds) for matching-host CI builds
3. Configure signing, notarization, and publish hooks under [Release Profiles](build-system.md#release-profiles)

## Practical Rules

- Prefer **Desktop Bundle** as the default release artifact for most teams
- Use **Portable Zip** for internal engineering workflows or when the Java requirement is acceptable
- Use **Native Package** when platform-native installation, signing, or store-ready polish matters enough to justify the host-specific path

## Related Docs

- [Documentation Index](../../INDEX.md)
- [Editor Guide](../../editor/core/editor.md#game-build-publish)
- [New Project Wizard](../onboarding/new-project-wizard.md)

## Release Notes

- [What’s New in JVN 0.13.0](whats-new-0.13.0.md) - playtesting, replay and Story Map tracking
- [What’s New in JVN 0.12.0](whats-new-0.12.0.md) - safer saves, live editing and game distribution
- [What’s New in JVN 0.11.0](whats-new-0.11.0.md) - offline editing, recovery drafts and safer save migration
- [What’s New in JVN 0.10.1](whats-new-0.10.1.md) - consistent sidebar tools and filters that fit the dock
- [What’s New in JVN 0.10.0](whats-new-0.10.0.md) - self-paced tutorial and desktop game packaging
- [What's New in JVN 0.9.6](whats-new-0.9.6.md) - watercolor tutorial menus and continuous music
- [What's New in JVN 0.9.5](whats-new-0.9.5.md) - tutorial title screen and live script examples
- [What's New in JVN 0.9.4](whats-new-0.9.4.md) - visual layouts, script editing, and the tutorial
- [What's New in JVN 0.9.3](whats-new-0.9.3.md) - Ginger, choice routing and in-game menus
- [What's New in JVN 0.9.2](whats-new-0.9.2.md) - Pip tutorial selection and graphite workspace colors
- [What's New in JVN 0.9.1](whats-new-0.9.1.md) - Build workspace, launch cache and Tutorial Workspace fixes
- [What's New in JVN 0.9.0](whats-new-0.9.0.md) - desktop installers, Run workspace, and scene lighting
- [What's New in JVN 0.8.0](whats-new-0.8.0.md) - authoring, asset loading, persistence, and live-reload reliability
- [What's New in JVN 0.7.0](whats-new-0.7.0.md) - licensing, Settings credit, and release verification
