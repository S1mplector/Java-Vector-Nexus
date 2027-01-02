# VNS Save System

Complete reference for the VN save/load system, including named slots, autosave, quick save/load, schema versioning, migration, JSON format, atomic writes, sidecar thumbnails, and RPG state passthrough.

Manager: `modules/core/src/main/java/com/jvn/core/vn/save/VnSaveManager.java`
Data model: `modules/core/src/main/java/com/jvn/core/vn/save/VnSaveData.java`
Migration: `modules/core/src/main/java/com/jvn/core/vn/save/VnSaveMigration.java`
Quick save: `modules/core/src/main/java/com/jvn/core/vn/VnQuickSaveManager.java`

---

## Overview

The VN save system persists the complete playback state of a visual novel to disk and restores it later. It supports:

- **Named save slots** - arbitrary slot names (e.g., `"slot_1"`, `"chapter_3_save"`)
- **Quick save/load** - instant save and restore from a script or a key you bind yourself
- **Autosave** - rotating autosave slots (3 by default)
- **Schema migration** - automatic upgrade of older saves to the current format
- **Atomic writes** - crash-safe persistence via temp-file + rename
- **Legacy compatibility** reads old `.sav` Java serialization files and migrates to JSON

---

## Save Directory

Default: `~/.jvn/games/<game-id>/saves/`

The runtime gets `<game-id>` from `jvn.project`. Older manifests without an
explicit `id` derive the same value from `author` and `name`, so moving an
installation does not move its saves.

Custom:

```java
VnSaveManager manager = new VnSaveManager("/path/to/saves");
```

The directory is created automatically if it does not exist.

---

## Save Data Model

`VnSaveData` captures the complete playback state:

| Field | Type | Description |
|-------|------|-------------|
| `schemaVersion` | int | Schema version (current: 13) |
| `scenarioId` | String | Script identifier (`@scenario` ID) |
| `currentNodeIndex` | int | Position in the node list |
| `scriptOutline` | String | Checksums of all steps of the script, used to find the position again [after the script changed](../../../runtime/systems/save-system.md#saves-after-a-script-change). Null in saves from before schema 13 |
| `currentBackgroundId` | String | Active background |
| `musicTrack` | String | Music that was playing, empty for silence. Null in saves from before schema 8, which leave the music as it is when loaded |
| `musicLoop` | boolean | Whether the music repeats |
| `musicVolume` | double | The track's own volume (0–1), multiplied by the player's `bgmVolume` |
| `variables` | Map<String, Object> | Script variables |
| `readNodes` | Set<Integer> | Which nodes have been visited |
| `visibleCharacters` | Map<String, String[]> | Render position → [charId, expression, layerOrder, displaySlot, basePosition, x, y, custom] |
| `detachedCharacters` | Map<String, String[]> | Characters that a timeline had moved away before another one took their position, with the same values as `visibleCharacters` |
| `timelinePoses` | Map<String, String[]> | Character id → what timelines did to the whole character: [x, y, scaleX, scaleY, rotation, pivotX, pivotY, alpha, visible, effects], empty when not set. Effects are text such as `depth=5.0;effect.blur=3.0`; saves from before schema 11 have none |
| `particles` | Map<String, String> | Active particle effect with its options and remaining time, empty for none |
| `dynamicGroups` | Map<String, String> | Parent group for each target assigned by `[group]` |
| `overlayScreens` | List<OverlayRef> | Screens from bottom to top. Each entry holds the screen id, script node and timer in milliseconds |
| `callStack` | List<Integer> | Subroutine return addresses |
| `globalPositionCharacters` | Set<String> | Characters with global positioning enabled |
| `characterDefinedPositions` | Map<String, String> | Character → last assigned position |
| `skipMode` | boolean | Skip mode active |
| `autoPlayMode` | boolean | Auto-play mode active |
| `autoPlayTimer` | long | Current auto-play countdown |
| `uiHidden` | boolean | UI visibility toggle state |
| `settings` | SettingsData | All VnSettings values |
| `rpgState` | Object | Optional RPG state passthrough. If it can't be serialized, saving fails and the slot keeps its old contents |
| `saveTimestamp` | long | Epoch millis when saved |
| `saveName` | String | Slot name |

### Settings Data

Nested `SettingsData` preserves all player preferences:

| Field | Default | Description |
|-------|---------|-------------|
| `textSpeed` | 30 | Ms per character |
| `bgmVolume` | 0.7 | BGM volume (0–1) |
| `sfxVolume` | 0.8 | SFX volume (0–1) |
| `voiceVolume` | 1.0 | Voice volume (0–1) |
| `autoPlayDelay` | 2000 | Ms to wait before auto-advancing |
| `skipUnreadText` | false | Allow skipping unread dialogue |
| `skipAfterChoices` | false | Continue skip mode after choices |
| `clickRevealBeforeAdvance` | true | First click reveals full text, second advances |
| `physicsFixedStepMs` | 0 | JES physics step (0 = variable) |
| `physicsMaxSubSteps` | 4 | Max physics sub-steps |
| `physicsDefaultFriction` | 0.2 | Default friction |
| `inputProfilePath` | `~/.jvn/input-bindings.properties` | Input bindings file |
| `inputProfileSerialized` | `""` | Serialized bindings |
| `displayWidth` | 1920 | Preferred display width |
| `displayHeight` | 1080 | Preferred display height |
| `autoFitResolution` | false | Fit the game viewport to the display |
| `accessibilityTheme` | `none` | Active accessibility theme |
| `textToSpeechEnabled` | false | Self-voice new dialogue nodes |
| `uiFontScale` | 1.0 | VN and settings-menu text scale |

---

## Saving

### Named Save

```java
VnSaveManager manager = new VnSaveManager();
manager.save(state, "slot_1");
```

This captures all state fields from `VnState` and writes to `~/.jvn/games/<game-id>/saves/slot_1.json`.

### Quick Save

```java
VnQuickSaveManager qsm = new VnQuickSaveManager();
qsm.quickSave(state);
```

Writes to the reserved `_quicksave` slot.

### Autosave

```java
// Automatic rotating slot selection
qsm.autoSave(state);

// Explicit slot index
manager.autosave(state, 0); // _autosave_0
manager.autosave(state, 1); // _autosave_1
manager.autosave(state, 2); // _autosave_2
```

Autosave rotates through three slots by default. It skips newer schemas and incompatible game data.
Rotation leaves damaged slots with a backup available for recovery. When reusing a slot with malformed JSON, the engine copies it to `<slot>.json.corrupt` before reusing the slot.
Later recoveries use numbered names such as `<slot>.json.corrupt-2` so earlier backups survive.

### From VNS Script

```vns
# Quick save from script
[save]

# Trigger autosave
[call save auto]
```

---

## Loading

### Named Load

```java
VnSaveData data = manager.load("slot_1");
manager.applyToState(data, state);
```

### Quick Load

```java
boolean ok = qsm.applyQuickLoad(state, scenario);
```

Verifies the scenario ID matches before applying. Scripts without an `@scenario` line all share the ID `untitled`, so their script names must also match. This includes scripts launched from JES. An older untitled save with no source name cannot quick-load into a named script.

### Latest Autosave

```java
boolean ok = qsm.applyLatestAutoSave(state, scenario);
```

Selects the autosave with the newest timestamp.

### From VNS Script

```vns
# Quick load
[quickload]
```

---

## State Restoration

When a save is loaded, `applyToState()` restores:

1. **Node position** - `currentNodeIndex`, moved to the same step if the script has changed
2. **Background** - `currentBackgroundId`
3. **Variables** - full variable map
4. **Read nodes** - which dialogue has been seen
5. **Call stack** - subroutine return addresses
6. **Characters** - visible characters with positions, expressions, and layer order, including those that a timeline had moved away before another character took their position. After a save during a move, a character has the expression it was changing to
7. **Global positioning** - character position memory
8. **UI state** - skip mode, auto-play, UI hidden
9. **Settings** - all VnSettings values
10. **RPG state** - optional game state payload
11. **Audio** - volumes are re-applied to audio facade
12. **Particles** - the effect that was active, such as rain, or none. Saves from before schema 10 load without one
13. **Groups and screens** - saves from schema 12 onward restore the active group assignments and VNS screens. Earlier saves start with neither.

A loaded screen gets its buttons and other settings from the game's `[screen show]` or
`[screen call]` command. Screens with no matching command are skipped. Called screens
continue waiting for a result with their remaining time. Java-only overlays without a
script node can be restored by rollback, but are omitted from disk saves.

Loading clears flashes, shakes and transitions. If a transition was running when you saved,
the destination background is shown and the following command runs next.

After restoration, `processCurrentNode()` is called to sync visuals with the loaded state.

---

## Listing and Managing Saves

```java
// List all save slot names
List<String> saves = manager.listSaves();

// List only autosave slots
List<String> autos = manager.listAutoSaves();

// Delete a save
manager.deleteSave("slot_1");

// Rename a save (returns false if another save already uses the new name)
manager.renameSave("slot_1", "chapter_3_checkpoint");

// Check quick save exists
boolean has = qsm.hasQuickSave();

// Check autosave exists
boolean hasAuto = qsm.hasAutoSave();
```

---

## Schema Migration

Saves are automatically migrated when loaded:

| Version | Changes |
|---------|---------|
| 1 → 2 | Added `saveTimestamp`, `settings` |
| 2 → 3 | Added `callStack`, `globalPositionCharacters`, `characterDefinedPositions` |
| 3 → 4 | Format normalization |
| 4 → 5 | Display slots and custom positions |
| 5 → 6 | Display and accessibility settings |
| 6 → 7 | Timeline poses |
| 7 → 8 | Music playback |
| 8 → 9 | Detached characters |
| 9 → 10 | Particle effect and remaining time |
| 10 → 11 | Additional timeline effects and depth |
| 11 → 12 | Dynamic groups and VNS overlay screens |
| 12 → 13 | Outline of the script, to find positions after it changed |

Migration is performed by `VnSaveMigration.migrateInPlace()`:

- Upgrades schema version step-by-step
- Normalizes null fields to empty defaults
- Sets missing timestamps to current time
- Writes back the migrated data to disk

The loader rejects saves from newer schemas. Already-current saves with valid fields pass through unchanged.

---

## File Format

### JSON (Current)

Saves are stored as `.json` files using `VnSaveSerializer`:

```text
~/.jvn/games/<game-id>/saves/slot_1.json
~/.jvn/games/<game-id>/saves/_quicksave.json
~/.jvn/games/<game-id>/saves/_autosave_0.json
```

### Legacy `.sav` (Backward Compatible)

Older saves using Java serialization (`.sav` extension) are read and automatically migrated to JSON. The legacy file is deleted after successful migration. A legacy save containing an [object type that is not allowed](../../../runtime/systems/save-system.md#allowed-object-types) is refused.

---

## Atomic Writes

All saves use atomic write-and-rename:

1. Write the complete JSON payload to a unique temporary file beside the slot.
2. Replace `<slot>.json` with the completed file, using an atomic move when the filesystem supports it.
3. If atomic rename is not supported, fall back to `REPLACE_EXISTING` move

Before replacing a readable slot, the engine keeps the previous generation as `<slot>.json.bak`.
The primary and backup are replaced separately, so a crash between writes can leave two
copies of the same generation. See [save recovery](../../../runtime/systems/save-system.md#previous-generation-and-recovery).

---

## Sidecar Thumbnails

Save slots can have associated screenshot thumbnails:

```text
~/.jvn/games/<game-id>/saves/slot_1.json      # Save data
~/.jvn/games/<game-id>/saves/slot_1.png       # Screenshot thumbnail
```

- Thumbnails are managed alongside saves
- `deleteSave()` removes the save, its `.json.bak` backup and its `.png` thumbnail
- `renameSave()` moves the backup and thumbnail with the save
- Menu UI uses `slotPreviewEnabled` to display thumbnails inline

---

## RPG State Passthrough

The `rpgState` field holds an optional serializable game state object (e.g., `RpgState`) that is saved and restored alongside VN state:

```java
state.setRpgState(myRpgState);
manager.save(state, "slot_1");

// Later...
VnSaveData data = manager.load("slot_1");
manager.applyToState(data, state);
RpgState restored = (RpgState) state.getRpgState();
```

Engine types such as `RpgState` work as they are. Register your own types at startup, before saving or loading:

```java
VnSaveTypes.allow(MyGameState.class);
```

---

## VNS Save Commands Reference

| Command | Description |
|---------|-------------|
| `[save]` | Quick save |
| `[call save auto]` | Trigger autosave |
| `[quickload]` | Quick load |

For a named slot, use the [save and load menus](../../ui/layout/screens/save-load-screens.md) or the Java API above. The `[save]` command takes no arguments.

---

## Common Patterns

### Checkpoint Save at Act Boundaries

```vns
@label act2_start
[call save auto]
[bg city_night]
narrator: Act 2 begins...
```

### Pre-Choice Autosave

```vns
narrator: A critical choice approaches...
[call save auto]

> Trust the stranger -> trust
> Walk away -> leave
```

### Save and Load Keys

The runtime binds these by default:

| Key | Action |
|-----|--------|
| **F5** / **F6** | Open the save menu |
| **F9** | Open the load menu |

In the desktop Load menu, select a slot marked `(damaged, backup available)` and
confirm recovery. The original damaged file is archived. Select the slot again to play.
Quick load never falls back to an older generation on its own.

The load menu also lists saves that cannot be loaded, marked as `(damaged)`, `(incompatible game data)`, `(needs a newer version)` or
`(cannot be opened)`. They can be deleted there. In a save folder shared by several games they are left out, because
the engine cannot tell which game they belong to.

---

## Related Docs

- [VNS Overview](../overview/vns-scripting.md)
- [Settings & Playback Modes](vns-settings-modes.md)
- [Rollback & History](vns-rollback-history.md)
- [Scene Lifecycle & State](vns-scene-lifecycle.md)
- [Runtime Save System](../../../runtime/systems/save-system.md)
