# Save System

```mermaid
flowchart LR
  accTitle: Session snapshots and persistent progress have different lifetimes
  accDescr: Live state produces rollback checkpoints and disk saves. Loading restores a snapshot. Persistent unlocks live in a separate store across playthroughs.
  Live["Live VN / game state"] --> Roll["Rollback checkpoint"]
  Roll --> Live
  Live --> Save["Save snapshot"]
  Save --> Temp["Unique temporary file"]
  Temp --> Disk["Replace save file"]
  Disk --> Load["Read and migrate"]
  Load --> Live
  Story["Explicit persistent command"] --> Unlock["Cross-playthrough unlock store"]
```

> [!IMPORTANT]
> Save/load, rollback, and persistent unlocks are separate contracts. External side effects are not automatically reversed when story state rewinds.

**Verification:** save before and after a choice, change character presentation, then load both snapshots. Check variables, visible characters, settings, phone data, and any game-specific state you registered.

Saves keep working when the save format or your script changes, and an interrupted write doesn't destroy them. This page
explains the files, recovery, migration and what happens when a script changes. For the story side, such as quick saves and
autosave commands, see the [VNS Save System](../../scripting/vns/runtime/vns-save-system.md).

Primary classes:
- `modules/core/src/main/java/com/jvn/core/vn/save/VnSaveData.java`
- `modules/core/src/main/java/com/jvn/core/vn/save/VnSaveMigration.java`
- `modules/core/src/main/java/com/jvn/core/vn/save/VnSaveManager.java`
- `modules/core/src/main/java/com/jvn/core/vn/save/VnSaveSerializer.java`

## Storage Format

Save slots are stored as JSON files:

- `<slot>.json`, with the picture for the menu in `<slot>.png`
- `<slot>.json.bak`, the [previous generation](#previous-generation-and-recovery)
- `<slot>.json.pre-migration`, the original of a save from an older format
- a temporary file while a save is written

Legacy `.sav` files are still readable and are migrated forward to JSON on load.

Default save directory:

```text
~/.jvn/games/<game-id>/saves
```

The runtime reads `id` from `jvn.project`. For older manifests without `id`,
it derives a stable ID from `author` and `name`. This keeps slots, quick saves,
and autosaves isolated between installed games. A process with no active game
retains the legacy `~/.jvn/saves` location.

Start the game with `-Djvn.storage.root=<folder>` to keep saves, settings and persistent values in another folder. In your own
code, `new VnSaveManager("/custom/path")` chooses the folder for saves only.

## Current Schema

Current schema version:
- `CURRENT_SCHEMA_VERSION = 13`

`VnSaveData` persists:
- identity: `schemaVersion`, `scenarioId`, `saveName`, `saveTimestamp`
- progression: `currentNodeIndex`, `readNodes`, `scriptOutline`
- scene state: `currentBackgroundId`, `visibleCharacters`, `detachedCharacters`, `timelinePoses`, `particles`, `dynamicGroups`, `overlayScreens`
- music: `musicTrack`, `musicLoop`, `musicVolume`
- state variables: `variables`
- call/return flow: `callStack`
- character-global-position metadata:
  - `globalPositionCharacters`
  - `characterDefinedPositions`
- UX modes:
  - `skipMode`
  - `autoPlayMode`
  - `autoPlayTimer`
  - `uiHidden`
- settings snapshot:
  - text/audio/autoplay flags
  - physics defaults (`physicsFixedStepMs`, `physicsMaxSubSteps`, `physicsDefaultFriction`)
  - input profile fields (`inputProfilePath`, `inputProfileSerialized`)
  - display fields (`displayWidth`, `displayHeight`, `autoFitResolution`)
  - accessibility fields (`accessibilityTheme`, `textToSpeechEnabled`, `uiFontScale`)
- optional RPG payload: `rpgState` (serialized to base64; saving fails if that is not possible)

## Example Save Payload (Abbreviated)

```json
{
  "schemaVersion": 13,
  "scenarioId": "prologue",
  "nodeIndex": 42,
  "scriptOutline": "Fa1p0CWyo8AG...",
  "backgroundId": "field_day",
  "callStack": [13, 27],
  "dynamicGroups": {"hero": "party"},
  "overlayScreens": [{"id": "status", "node": 19, "remainingMs": 1200}],
  "globalPositionCharacters": ["codel"],
  "characterDefinedPositions": {
    "codel": "RIGHT"
  },
  "skipMode": false,
  "autoPlayMode": true,
  "autoPlayTimer": 834,
  "uiHidden": false,
  "settings": {
    "textSpeed": 28,
    "bgmVolume": 0.7,
    "clickRevealBeforeAdvance": true
  },
  "rpgStateSerialized": "..."
}
```

## Migration Behavior

`VnSaveMigration.migrateInPlace(...)` handles:
- legacy/null schema normalization
- `v1 -> v2`
- `v2 -> v3`
- `v3 -> v4`
- `v4 -> v11` for character slots, settings, timeline poses, music, detached characters and particles
- `v11 -> v12` for dynamic groups and VNS overlay screens
- `v12 -> v13` for the script outline, which older saves don't have
- null collection/object normalization
- save-name and timestamp recovery
- schema bump to current

Migration is run on:
- save write path (normalization before writing)
- load path (normalization after reading)

If migration changes a save while it is loaded, the migrated JSON is written back. The original stays beside it as
`<slot>.json.pre-migration`.

## Write Reliability

`VnSaveManager` uses failure-safe writes:

1. write the complete JSON payload to a unique temporary file beside the slot
2. move temp -> final with `ATOMIC_MOVE` when available
3. fallback to replace move when atomic move is unsupported
4. on Windows, retry for a fraction of a second if another program holds the slot open
5. cleanup temp residue

### Previous generation and recovery

Before a manual, quick or automatic save replaces a readable JSON slot, JVN validates
the new save and writes the old JSON to `<slot>.json.bak`. There is one such backup per
slot. The backup and the primary use separate temporary files and replacements. A failed
backup write leaves the primary untouched. The two moves are separate operations, so
an interruption between them can leave both copies at the same generation.

An ordinary load never substitutes the backup. In the desktop **Load** menu, select a
slot marked **damaged, backup available** and confirm **Restore backup**. JVN keeps
the damaged bytes in a numbered `.corrupt` archive and removes the stale thumbnail.
The menu stays open. Select the restored slot again to enter the story.
This prompt appears in game-specific folders, where JVN can identify the owner of a damaged save.

For a custom menu, call `manager.canRecover(slot)` before offering recovery. After the
player confirms, call `manager.recoverSave(slot)` and refresh the list. Recovery rechecks
both files and only replaces malformed JSON. A readable slot, an unsupported version,
unregistered game data or an unusable backup cancels recovery. Quick-save and quick-load
controls can display `VnQuickSaveManager.getLastFailure()` when an operation fails.

Renaming a slot also moves its rolling backup. Deleting the slot removes the backup.
Damage archives and original `.pre-migration` copies remain separate. A legacy-only
`.sav` slot must be loaded and migrated before replacement.

## Allowed Object Types

Loading a Java object can run code, and players share save files. Legacy `.sav` files and the
`rpgState` payload therefore accept only engine save data, `com.jvn.core.rpg` types, plain values and
standard collections. Register a game's own types once at startup:

```java
VnSaveTypes.allow(MyGameState.class);
```

Types nested inside a registered class are included. Saving or loading any other type fails with an
error that names it, and leaves the existing save file unchanged.

## Autosave

Autosave defaults:
- prefix: `_autosave_`
- slots: `3`
- policy: first empty or malformed slot without a backup, then the oldest replaceable slot
- malformed JSON is kept beside the slot as `<slot>.json.corrupt`, then `.corrupt-2`, `.corrupt-3` and so on
- rotation skips slots with newer schemas, unavailable files or incompatible game data, including unregistered types
- automatic rotation leaves damaged slots with a backup available for recovery
- an explicit autosave to a malformed slot archives the damage and preserves the existing backup
- writing over newer or incompatible game data by index fails and leaves the file in place

Main APIs:
- `autosave(state)`
- `autosave(state, slotIndex)`
- `listAutoSaves()`
- `loadLatestAutoSave()`

## Applying Save Data Back to Runtime

`VnSaveManager.applyToState(...)` restores:
- node index/background/variables/read nodes
- call stack
- visible characters (+ their layer orders)
- dynamic group assignments and the active particle effect
- screens opened by VNS, in stack order, including the remaining time on each timer
- global character position model
- skip/auto/ui mode values (including autoplay timer)
- full settings snapshot
- optional RPG state

Important detail:
- global character position metadata is applied after visible characters are restored, so authored character anchors are retained.

### Saves after a script change

A save refers to steps of the script by index, and it holds an outline of the script it was made with. If the script
has changed when the save is loaded, JVN compares both versions and continues at the same step. Read text, open calls
and VNS screens move along with it.

| Change to the script | Where the save continues |
|---|---|
| Lines or commands added, removed or moved elsewhere | At the same line |
| The saved line was edited | At the edited line |
| The saved line was removed | At the step that follows the last one before it |
| The passage around it was rewritten with a different number of steps | At the beginning of that passage |
| The script was translated without adding or removing steps | At the translated line |

Commands at the beginning of a rewritten passage can run a second time. Variables keep their saved values, so check
passages that add to a variable. Text in rewritten passages counts as unread. Changing a speaker's name, a voice
recording, an expression or a position doesn't count as an edit.

Saves from before schema 13 have no outline. They continue at their old index, which can be another line if the script
has changed. Saving again adds the outline.

The comparison is in `ScriptRelocation`, and `ScriptOutline` decides what makes a step recognizable. Its values are part
of the save format. Changing how they are calculated requires a new schema version.

## Rollback vs Save/Load

Rollback (`VnRollbackEntry`) and save/load both restore state, but they are for different scopes:

- rollback: short-lived in-session history stack (undo/redo style)
- save/load: persistent disk snapshots across sessions

Both preserve the call stack, character position metadata, groups, particles and VNS screens.
A save records each screen's script node, id and remaining time. The game supplies the
definition and button actions when the save is loaded. Missing or mismatched references are skipped.
Screens added directly through Java without a script node survive in-memory rollback only.

Both paths clear flashes, shakes and background transitions. A save made during a transition
resumes at the destination background and the command following that transition.

## Operational Best Practices

- Keep custom `rpgState` compact and serializable, and register its types with `VnSaveTypes.allow`.
- Use autosave at chapter/label checkpoints instead of every line.
- Keep save slot naming stable and machine-safe. The manager keeps letters and digits from any script
  and replaces other characters except `.`, `_`, and `-` with `_`.
- Add migration tests whenever schema is bumped.

## Schema Evolution Checklist

When adding save fields:

1. Update `VnSaveData`.
2. Bump `CURRENT_SCHEMA_VERSION`.
3. Add migration step in `VnSaveMigration`.
4. Update serializer read/write in `VnSaveSerializer`.
5. Update manager apply/save paths if needed.
6. Add/extend tests (`VnSavePersistenceTest`, robustness tests).
