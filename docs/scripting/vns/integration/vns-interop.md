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
- `with k=v` — properties sent to `init` while loading the scene. Numbers and booleans arrive as typed values. Put a dialogue line before the return label so the script waits before reading the result.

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
[wait 1]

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
[java com.jvn.game.GameHooks#beginEncounter goblin 3]
[java com.jvn.game.Analytics#logEvent chapter_start]
[java com.jvn.game.DebugTools#dumpState]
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

Use one action per line. In a VNS character track, `x` and `y` are pixel offsets from
the current stage position. A zero offset brings the character back to that mark.

```vns
[show hero center neutral]
timeline {
  move "hero" { x: -240 dur: 0 }
  fade "hero" { alpha: 0 dur: 0 }
  wait 50
  playAudio "assets/audio/sfx/whoosh.ogg" { volume: 0.8 }
  move "hero" { x: 0 dur: 600 easing: ease_out_quad }
  fade "hero" { alpha: 1 dur: 400 }
}
hero: I've arrived!
```

### Timeline Actions

| Action | What to supply |
|---|---|
| `move`, `fade`, `rotate`, `scale` | A quoted target, then a block with the destination and `dur` in milliseconds |
| `scale` | `sx` and `sy` are horizontal and vertical factors |
| `playAudio` | A quoted asset path and a block of sound settings |
| `wait` | Milliseconds to advance the start time for subsequent actions |

### Entity Keyframes

In the example the move and fade start together at 50 ms. The fade ends at 450 ms,
the move at 650 ms. Only `wait` advances the cursor here. See the
[Puppeteer action reference](../../../editor/puppeteer/puppeteer-jes-dsl.md) for more channels.

### Camera Keyframes

The desktop runtime applies camera tracks to a JES scene. A VNS story has no active camera.
Puppeteer can preview and export the keys, but they have no effect during ordinary story playback.
To bring a character closer in VNS, animate its scale.

### Examples

A slight change of scale can emphasize a reaction without moving the background.

```vns
timeline {
  scale "hero" { sx: 1.08 sy: 1.08 dur: 100 }
  wait 100
  scale "hero" { sx: 1 sy: 1 dur: 180 }
}
```

For a full-screen shake use `[screen shake 4 200]`.

### Named Registry Timelines

For reusable animation clips, register them in the `TimelineRegistry` (typically via Puppeteer) and play them by name:

```vns
[call jes_timeline hero_entrance]
[call jes_timeline hero_reaction wait]
```

Use inline blocks for one-off animations close to story text; use named timelines for reusable clips.

### Blocking vs. Non-Blocking Playback

By default, an inline `timeline { ... }` block **blocks** — the script waits for the timeline to finish before moving to the next line. A named `[call jes_timeline name]` defaults the other way: it starts the timeline and **immediately continues** without waiting.

Put a modifier before the opening brace of an inline block or after the name in a registered timeline call. The parser rejects modifiers after the closing brace.

| Modifier | Effect |
|----------|--------|
| `wait`, `sync`, `block`, `await`, `wait=true` | Block until the timeline finishes |
| `async`, `nowait`, `no_wait`, `fire`, `fire_and_forget`, `wait=false` | Start the timeline and continue immediately |

```vns
timeline wait=false {
  move "hero" { x: 140 dur: 600 easing: ease_out_back }
}
hero: I'm already moving while I say this.

[call jes_timeline hero_entrance wait]
hero: That entrance is done now.
```

---

## Menu Commands

### Opening Menu Scenes

```vns
# open settings
[menu settings]
# open save screen
[menu save]
# open load screen
[menu load]
# return to main menu
[menu main]
# open custom menu by ID
[menu extras]
```

### Shorthand Commands

```vns
# open settings
[settings]
# return to main menu
[mainmenu]
# main menu with script override
[mainmenu scripts/story/start.vns]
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
# open the home view (thread list or app grid)
[phone open]
# explicit home open
[phone open home]
# open directly to a thread
[phone open chat mc_lily]
# open directly to a call surface
[phone open call lily_video]
# shorthand for opening a thread
[phone chat mc_lily]
# shorthand for opening a call surface
[phone call lily_video]
# request close if a phone overlay is active
[phone close]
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
