# VNS Interop & Integration

Complete reference for integrating VNS scripts with JES scenes, Java code, inline timelines, menu systems, and the phone UI layer.

Interop classes:
- `modules/core/src/main/java/com/jvn/core/vn/DefaultVnInterop.java`
- `modules/runtime/src/main/java/com/jvn/runtime/RuntimeVnInterop.java`

---

## How Interop Works

When the VNS parser sees `[call <provider> <payload>]` (or shorthand forms like `[jes ...]`, `[java ...]`), it emits a `VnExternalCommand` node.

At runtime:
1. `VnScene` reaches the external command node.
2. The active `VnInterop` implementation receives the provider name and payload.
3. The interop handler returns `advance` (move to next node) or `stay` (flow already changed).

---

## Dialogue Presentation Modes

The built-in `mode` and `char` providers control dialogue presentation without custom hacks. `mode` changes the active runtime presentation mode, while `char` controls per-speaker bubble placement.

### Standard / NVL / Bubble

```vns
[mode dialogue standard]
[mode dialogue nvl]
[mode dialogue bubble]
[mode bubble on]
[mode bubble off]
[mode nvl on]
[mode nvl toggle]
```

Supported forms:

- `[mode dialogue standard|nvl|bubble]`
- `[mode presentation standard|nvl|bubble]`
- `[mode say standard|nvl|bubble]`
- `[mode nvl on|off|toggle]`
- `[mode bubble on|off|toggle]`

`standard` is the default ADV textbox. Use it at the top of standalone scripts, tutorials, and scene-entry labels that should not inherit a prior NVL or bubble presentation mode:

```vns
@label start
[mode dialogue standard]
[textspeed 28]
```

Runtime aliases for standard mode are `standard`, `normal`, `say`, and `adv`. The mode is stored in the VN state variable `ui.dialogueMode`, so saves and scripted transitions preserve the current presentation until another `[mode ...]` command changes it.

`standard` does not automatically bypass a custom `textBoxAsset` from `config/ui/dialogue.layout`. If a script must use the built-in filled textbox regardless of the project's UI skin, add the textbox asset override:

```vns
@label start
[mode dialogue standard]
[set ui.dialogueUi default]
[set ui.textBoxAsset default]
[textspeed 28]
```

`ui.dialogueUi=default` is the broad override: it disables custom textbox/namebox images, custom textbox action buttons, custom dialogue/name text colors and fonts, and custom dialogue clipping for standard dialogue. Detached previews seed this automatically for scripts under `scripts/tutorial/` and for `scripts/story/tutorial_hub.vns`.

`ui.textBoxAsset` values `default`, `builtin`, `solid`, `fill`, `none`, `off`, `false`, `0`, and `no` only disable the configured textbox and narration textbox images at runtime. To re-enable the configured asset later, set `ui.textBoxAsset` to `custom` or set `ui.textBoxAssetEnabled` to `true`. Custom textbox action buttons can be disabled independently with `[set ui.textBoxButtons off]`.

### Bubble Placement Overrides

Use the `char` provider to override per-speaker bubble placement:

```vns
[char lavender bubble left]
[char lavender bubble center]
[char lavender bubble right]
[char lavender bubble auto]
[char lavender bubble_offset 12 -8]
[char lavender bubble clear]
```

Supported forms:

- `[char <id> bubble left|center|right|auto]`
- `[char <id> bubble clear|reset]`
- `[char <id> bubble_offset <x> <y>]`

These settings persist through the VN state variable layer, so they behave consistently with saves and runtime mode changes.

---

## JES Scene Integration

### Pushing a JES Scene

Launch a JES scene and return to VNS afterward:

```vns
[jes push game/minigames/puzzle.jes label after_puzzle]
```

With launch properties:

```vns
[jes push game/minigames/arena.jes label after_arena with difficulty=hard round=2]
```

- `label` — the VNS label to jump to when JES returns.
- `with k=v` — properties passed to JES via `call "init" { ... }`.

### Replacing the Current Scene

Replace the VNS scene with a JES scene (no return):

```vns
[jes replace game/scenes/credits.jes]
```

### Popping a JES Scene

Return from JES back to VNS manually:

```vns
[jes pop]
```

### Calling JES Handlers

Invoke registered call handlers on the current JES scene:

```vns
[jes call spawnWave count=5 speed=120]
[jes call resetLevel]
```

### Alternative Shorthand Forms

```vns
[jes_push game/minigames/arena.jes]
[jes_replace game/scenes/boss.jes]
[jes_pop]
[jes_call spawnWave count=5]
```

### JES -> VNS Return

Inside a JES scene, return to VNS with data:

```jes
call "return" { label: "after_game" score: 1200 rank: "A" }
```

Return behavior:
- Pops the JES scene.
- Copies all props (except `label`/`goto`) into VN variables.
- Jumps to the return label.

`call "vns" { ... }` is a supported alias for `call "return"`.

### End-to-End Example

**VNS script:**

```vns
@scenario minigame_demo
@character narrator "Narrator"

@label start
narrator: Time for a challenge!
[jes push game/minigames/aim.jes label after_game with stage=2]

@label after_game
narrator: Your score was ${score}. Rank: ${rank}.
[if score >= 1000 goto great]
[jump okay]

@label great
narrator: Amazing performance!
[end]

@label okay
narrator: Not bad, try again sometime.
[end]
```

**JES scene (when challenge completes):**

```jes
call "return" { label: "after_game" score: 1320 rank: "S" }
```

---

## Java Interop

### Static Method Calls

Call a public static Java method via reflection:

```vns
[java com.example.GameHooks#beginEncounter goblin 3]
[java com.example.Analytics#logEvent chapter_start]
[java com.example.DebugTools#dumpState]
```

### Syntax

```text
[java fully.qualified.Class#methodName arg1 arg2 ...]
```

### Argument Coercion

Arguments are automatically coerced:
- `true` / `false` -> `boolean`
- Numeric tokens -> `int` or `double`
- Everything else -> `String`

The runtime matches the method by name and parameter count, then coerces arguments to match the method signature.

### Security

- Only classes with allowed prefixes can be called (default: `com.jvn.`).
- Prefer thin, stable wrapper methods over exposing deep internals.
- Treat Java interop as trusted-script functionality.

### Example Java Hook

```java
package com.jvn.game;

public class GameHooks {
    public static String beginEncounter(String enemyType, int count) {
        // Start encounter logic
        return "encounter_started";
    }

    public static void logEvent(String eventName) {
        System.out.println("[Event] " + eventName);
    }
}
```

```vns
[java com.jvn.game.GameHooks#beginEncounter dragon 1]
[java com.jvn.game.GameHooks#logEvent boss_defeated]
```

---

## Inline Timelines (Puppeteer-Compatible)

VNS supports inline JES timeline blocks for one-off animations near story text.

### Syntax

```vns
timeline {
  entity "entityName" {
    0ms { x: 640, y: 396 }
    300ms { x: 780, y: 396, easing: ease_out }
  }
  cameraMove 300ms 0 0 0.92
  playAudio "assets/audio/sfx/whoosh.ogg"
}
```

### Timeline Actions

| Action | Description |
|--------|-------------|
| `entity "name" { ... }` | Entity keyframe animation |
| `cameraMove <ms> <x> <y> <zoom>` | Camera position/zoom change |
| `cameraZoom <ms> <zoom>` | Camera zoom only |
| `playAudio "path"` | Play audio cue |

### Entity Keyframes

```vns
timeline {
  entity "hero" {
    0ms { x: 400, y: 300, alpha: 0.0 }
    500ms { x: 640, y: 300, alpha: 1.0, easing: ease_out }
  }
}
```

Supported properties: `x`, `y`, `alpha`, `rotation`, `scaleX`, `scaleY`

### Camera Keyframes

```vns
timeline {
  cameraMove 0ms 0 0 1.0
  cameraMove 400ms 100 0 0.92
}
```

### Examples

**Slide character in with camera zoom:**

```vns
[show hero center neutral]
timeline {
  entity "hero" {
    0ms { x: -200, alpha: 0.0 }
    600ms { x: 640, alpha: 1.0, easing: ease_out }
  }
  cameraMove 0ms 0 0 1.0
  cameraMove 600ms 0 0 0.95
}
hero: I've arrived!
```

**Quick camera shake effect:**

```vns
timeline {
  cameraMove 0ms 0 0 1.0
  cameraMove 50ms 5 3 1.0
  cameraMove 100ms -4 -2 1.0
  cameraMove 150ms 3 1 1.0
  cameraMove 200ms 0 0 1.0
}
```

**Dramatic entrance with audio:**

```vns
timeline {
  entity "villain" {
    0ms { alpha: 0.0, y: 420 }
    800ms { alpha: 1.0, y: 360, easing: ease_out }
  }
  playAudio "assets/audio/sfx/dark_whoosh.ogg"
  cameraMove 800ms 0 -20 0.9
}
```

### Named Registry Timelines

For reusable animation clips, register them in the `TimelineRegistry` (typically via Puppeteer) and play them by name:

```vns
[call jes_timeline hero_entrance]
[call jes_timeline camera_pan_left]
[call jes_timeline dramatic_zoom]
```

Use inline blocks for one-off animations close to story text; use named timelines for reusable clips.

### Blocking vs. Non-Blocking Playback

By default, an inline `timeline { ... }` block **blocks** — the script waits for the timeline to finish before moving to the next line. A named `[call jes_timeline name]` defaults the other way: it starts the timeline and **immediately continues** without waiting.

Add a modifier keyword right after the block (or after the timeline name) to override the default:

| Modifier | Effect |
|----------|--------|
| `wait`, `sync`, `block`, `await`, `wait=true` | Block until the timeline finishes |
| `async`, `nowait`, `no_wait`, `fire`, `fire_and_forget`, `wait=false` | Start the timeline and continue immediately |

```vns
timeline wait=false {
  move "hero" { x: 640 dur: 600 easing: ease_out_back }
}
hero: I'm already moving while I say this.

[call jes_timeline hero_entrance wait]
hero: That entrance is done now.
```

---

## Menu Commands

### Opening Menu Scenes

```vns
[menu settings]     # open settings
[menu save]         # open save screen
[menu load]         # open load screen
[menu main]         # return to main menu
[menu extras]       # open custom menu by ID
```

### Shorthand Commands

```vns
[settings]                          # open settings
[mainmenu]                          # return to main menu
[mainmenu scripts/story/start.vns]  # main menu with script override
```

---

## Phone Commands

The phone system reads its seed data from:

- `config/phone/phone.properties`
- `game/config/phone/phone.properties`

At runtime, phone mutations are persisted through the VN variable layer, so save/load and rollback keep the same chat state.

### Phone Seed Config

`phone.properties` can seed more than a simple thread list. The runtime reads:

- `home.mode` (`threads` or `apps`)
- `status.time`, `status.mode`, `status.signal`, `status.battery`
- `chat.<id>.composerText`, `chat.<id>.composerHint`
- `home.apps` plus `phoneapp.<id>.title`, `icon`, `badge`, `accent`, `page`, `target`, `targetValue`
- `calls` plus `call.<id>.title`, `subtitle`, `avatar`, `status`, `participant`, `video`

### Author Phone Assets And Data

Phone content is maintained directly in `phone.properties` and the project's asset folders. A
practical workflow is:

1. Put shared phone images under `assets/phone/` or `assets/ui/phone/`.
2. Use project-relative forward-slash paths in `phone.properties`.
3. Define contacts before threads, and threads before initial messages.
4. Keep identifiers lowercase and stable; saved games refer to these IDs.
5. Launch the scene that opens the phone and verify every avatar, icon, call, and message asset.

Minimal seed file:

```properties
home.mode=apps
status.time=08:14
status.signal=5G
status.battery=82

contacts=mc,ll
contact.mc.name=John
contact.mc.self=true
contact.ll.name=Lily
contact.ll.avatar=assets/phone/contacts/lily.png

chats=mc_lily
chat.mc_lily.title=LostVarnacola
chat.mc_lily.participants=mc,ll
chat.mc_lily.icon=assets/phone/contacts/lily.png

home.apps=messages
phoneapp.messages.title=Messages
phoneapp.messages.icon=assets/ui/phone/apps/messages.png
phoneapp.messages.target=chat
phoneapp.messages.targetValue=mc_lily
```

Use VNS `[phone ...]` commands for story-time mutations. Keep reusable contacts, skins, and initial
navigation in the properties file so scripts only describe events that happen during the story.

When an asset does not appear, check filename case, the project-relative path, and whether the file is
included in packaging. The [Asset Management guide](../../../runtime/systems/asset-management.md)
documents path resolution and release checks.

### Phone `app.*` Skin Keys

`phone.properties` supports optional skin-driven renderer keys for 1:1 chrome overlays:

- `app.skin` (`sms`, `discord`, or custom id)
- `app.skin.background`
- `app.skin.topBar`
- `app.skin.bottomBar`
- `app.skin.messageField`
- `app.skin.nav.leading`
- `app.skin.nav.trailingPrimary`
- `app.skin.nav.trailingSecondary`
- `app.skin.composer.leading`
- `app.skin.composer.trailingPrimary`
- `app.skin.composer.trailingSecondary`
- `app.skin.statusBackdrop`
- `app.skin.statusIcon`
- `app.skin.floatingAction`
- `app.skin.bubbleIncoming`
- `app.skin.bubbleOutgoing`

Legacy aliases `app.bubbleIncomingImage` and `app.bubbleOutgoingImage` are still read.

### Opening the Phone

```vns
[phone open]                  # open the home view (thread list or app grid)
[phone open home]             # explicit home open
[phone open chat mc_lily]     # open directly to a thread
[phone open call lily_video]  # open directly to a call surface
[phone chat mc_lily]          # shorthand for opening a thread
[phone call lily_video]       # shorthand for opening a call surface
[phone close]                 # request close if a phone overlay is active
```

### Seeding Contacts, Threads, Apps, and Calls

```vns
[phone contact mc name="John" self=true]
[phone contact ll name="Lily" avatar="assets/phone/lily.png"]
[phone thread mc_lily title="LostVarnacola" participants=mc,ll icon="assets/phone/lily.png" composer="typing..." composerHint="Message"]
[phone app messages title="Messages" icon="assets/ui/phone/apps/messages.png" badge=3 page=0 chat=mc_lily]
[phone call lily_video title="Lily" subtitle="LostVarnacola" participant=ll video=true]
```

Supported options:

- `contact`: `name=`, `avatar=`, `color=`, `self=`
- `thread`: `title=`, `icon=`, `participants=mc,ll`, `unread=true|false`, `composer=`, `composerHint=` / `hint=`
- `app`: `title=`, `icon=`, `badge=`, `accent=`, `page=`, `target=`, `targetValue=`, shorthand `chat=` / `call=`
- `call`: `title=`, `subtitle=`, `avatar=`, `status=`, `participant=`, `video=`, `open=`

### Appending and Mutating Messages

```vns
[phone message mc_lily ll "You awake?" time=08:14]
[phone message mc_lily type=image asset="assets/phone/messages/lily_photo.png" caption="Look at this" time=08:15]
[phone message mc_lily type=audio asset="assets/audio/voice/lily_note.ogg" caption="Voice note" duration=0:12]
[phone message mc_lily type=date "Friday, 8 March"]
[phone message mc_lily ll "Choose one" menu="Meet now|Later"]
[phone unread mc_lily true]
[phone clear mc_lily]
```

Notes:

- `message` accepts either `<chatId> "text"` or `<chatId> <senderId> "text"` plus options.
- If the first token after `<chatId>` is an option like `type=image`, no sender is used.
- The text may contain colons and equals signs, as in `"See you at 10:30"`. Only the option names above count as options. An unknown name written like an option, such as `tiem=08:14`, is ignored with a notice.
- `type=` accepts `text`, `image`, `audio`, `menu`, `date`, and `label`.
- `asset=` is the generic media path. `image=` and `audio=` are shorthands that also force the matching message type.
- `menu=` / `choices=` / `options=` split entries on `|`.
- `[phone call <id>]` with no options opens an existing call. Add `open=true` to mutate and open in the same command.
- Missing contacts, threads, apps, and calls are created on demand.
- New messages move the thread to the top of the phone list.

---

## HUD Messages

```vns
[hud Saved!]
[hud Chapter 2 Complete]
[hud Score: ${score}]
```

Shows a temporary on-screen message (auto-expires after ~2 seconds). Supports `${var}` interpolation.

---

## Provider Reference Summary

### Default Providers (always available)

| Provider | Purpose |
|----------|---------|
| `hud` | Temporary HUD message |
| `java` | Reflection-based static method call |
| `var` | Variable operations (set/inc/dec/mul/div/flag/unflag/toggle/clear) |
| `cond` | Conditional jump logic |
| `settings` | Live settings changes |
| `save` | Quick save/load |
| `mode` | Skip/auto mode control |
| `ui` | UI visibility + visualizer |
| `history` | History overlay control |
| `audio` | Advanced audio control |
| `screen` | Shake/flash effects |
| `char` | Character choreography |
| `persistent` | Cross-save persistent variable operations |
| `stage` | Stage lighting preset activation |
| `jes_timeline` | Named timeline playback |
| `jes_timeline_inline` | Inline timeline playback |

### Runtime-Only Providers (when launched via runtime)

| Provider | Purpose |
|----------|---------|
| `jes` | Push/replace/pop/call JES scenes |
| `menu` | Open menu scenes |
| `phone` | Open the phone overlay and mutate contacts, threads, apps, calls, and typed messages |
| `vns` | Script flow transitions |

---

## Related Docs

- [VNS Overview](../overview/vns-scripting.md)
- [VNS ↔ JES Architecture](vns-jes-architecture.md) — runtime bridge internals and scene stack coordination
- [Java + JES Cross Development](java-jes-cross-development.md) — hybrid patterns
- [Commands Reference](../language/vns-commands.md) — full command catalog
- [Runtime Interop Guide](../../../runtime/core/interop.md) — runtime provider details
- [Puppeteer](../../../editor/puppeteer/puppeteer.md) — visual timeline editor
