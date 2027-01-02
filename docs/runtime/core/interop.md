# Interop Guide

Interop is how stories (VNS), scenes (JES), menus and Java code work together in a running game. This page lists every
command provider and what it does.

- `modules/core/src/main/java/com/jvn/core/vn/DefaultVnInterop.java` has the providers that always exist.
- `modules/runtime/src/main/java/com/jvn/runtime/RuntimeVnInterop.java` adds those that need a running game.

For the syntax of story commands, see the [VNS Commands Reference](../../scripting/vns/language/vns-commands.md).

## Command Routing Model

`[call <provider> <payload>]` sends a command to a provider. This long form works for every provider on this page. Most
commands also have a short form, such as `[set score 5]` for `[call var set score 5]`.

When the story reaches the command, the provider receives the payload and returns one of three results:

| Result | What the story does |
| --- | --- |
| `advance` | Goes on with the next step at once |
| `stay` | Goes on at the position to which the command has moved it, for example after a jump |
| `block` | Stops until something else moves it on |

A provider name that doesn't exist shows the command as a HUD message, and the story goes on.

> [!NOTE]
> Write comments on a line of their own. Text after a command on the same line is a syntax error.

## Default Providers (`DefaultVnInterop`)

### `hud`

Shows a message for 2 seconds: `[hud Saved!]`

### `java`

Calls a **public static** method and shows what it returns as a HUD message.

```vns
[java com.jvn.mygame.GameUtils#addScore 100]
[java com.jvn.mygame.Debug#logEvent "chapter start"]
```

- The class must be in `com.jvn` or a package below it. Other classes are refused with an error.
- `true` and `false` become booleans and numbers become int or double. Everything else is text. Use quotes for text with spaces.

Java blocks inside a script (`[java]`, `[init java]`, `$`) are described in
[VNS Interop & Integration](../../scripting/vns/integration/vns-interop.md). They need a full JDK when the game runs.

### `var`

| Command | Effect |
|-----------|--------|
| `[set key value]` | Sets a variable to a number, a boolean or a text |
| `[inc key 2]`, `[dec key 2]` | Adds or subtracts; 1 if no number is given |
| `[mul key 2]`, `[div key 2]` | Multiplies or divides. Dividing by 0 logs a warning and keeps the value. |
| `[flag key]`, `[unflag key]` | Sets `true` or `false` |
| `[toggle key]` | Switches between `true` and `false` |
| `[clear key]` | Removes the variable |

### `eval`

Calculates an expression: `[eval total = price * 3 + tax]`

### `persistent`

Values shared by all saves of the game, in `persistent.json`. `[persistent set ending_a true]` accepts `set`, `inc`, `dec`,
`flag`, `unflag`, `toggle`, `clear`, `load`, `store`, `reload` and `reset`.

### `cond`

Jumps if a condition is true: `[if score > 3 goto good_end]`

A condition that can't be read, or a label that doesn't exist, never stops the story. It goes on with the next step.

### `settings`

Changes the player's settings at once:

```vns
[textspeed 20]
[autodelay 1500]
[volume bgm 0.5]
[volume sfx 0.6]
[volume voice 0.8]
```

Text speed is in milliseconds per character, and the delay in milliseconds. Volumes go from 0 to 1. The short forms
stand for `[call settings textspeed 20]` and so on. `[settings]` without a payload opens the settings menu and accepts no
arguments. Other settings can't be changed from a story.

### `save`

| Command | Effect |
| --- | --- |
| `[save]` | Quick save |
| `[quickload]` | Loads the quick save |
| `[call save auto]` | Saves to the next autosave slot and leaves the quick save alone |

A HUD message tells whether it worked, and otherwise why not.

### `mode`

Skip mode, auto-play and the form of the dialogue:

```vns
[mode skip]
[mode skip on]
[mode auto off]
[mode dialogue nvl]
[mode dialogue bubble]
[mode dialogue standard]
```

- `skip` and `auto` accept `on`, `off` and `toggle`, which is the default. Switching one on switches the other off.
- `dialogue` accepts `standard`, `nvl` and `bubble`. `[mode presentation …]` and `[mode say …]` mean the same. `normal`, `say` and
  `adv` stand for `standard`, as does any unknown name.
- `[mode nvl on]` and `[mode bubble on]` switch a form on, and `off` returns to the standard textbox.

The form stays active until it is changed, also in the next script. Begin scripts that need the normal textbox with
`[mode dialogue standard]`.

`standard` still uses the textbox images from `config/ui/dialogue.layout`. These variables turn parts of the project's design
off:

| Command | Effect |
| --- | --- |
| `[set ui.dialogueUi default]` | No custom images, buttons, fonts, colors or clipping for standard dialogue |
| `[set ui.textBoxAsset default]` | Only the textbox images are turned off. `builtin`, `solid`, `fill`, `none`, `off`, `false`, `0` and `no` work too. |
| `[set ui.textBoxButtons off]` | Only the custom textbox buttons are turned off |

### `ui`

`[ui]` hides or shows the interface. `[ui hide]`, `[ui show]` and `[ui toggle]` are explicit forms.

`[ui viz …]` or `[ui visualizer …]` controls the audio visualizer:

```vns
[ui viz on bars=32]
[ui viz set color=#7de2ff glow=off]
[ui viz off]
```

`on`, `off` and `toggle` switch it. `set` changes options without switching it. `reset` restores the default options, and `status`
shows the current ones as a HUD message.

| Option | Values | Default |
| --- | --- | --- |
| `bars` | 8 to 96 | 48 |
| `color`, `accent` | CSS color or `auto` | `auto` |
| `alpha` | 0.1 to 1 | 0.86 |
| `glow` | `on`, `off` | `on` |
| `style` | `dynamic`, `minimal` | `dynamic` |
| `height` | 0.2 to 1, part of the space above the textbox | 0.84 |
| `z` or `z-index` | Order among the characters | -100 |

The options are kept in variables such as `ui.audioVisualizerBars`, so they are part of saves.

### `history`

`[history]` shows or hides the dialogue log. `show`, `hide` and `toggle` do the same explicitly. `[history scroll 5]` scrolls by 5 lines,
and `[history clear]` scrolls back to the newest line.

### `audio`

| Payload | Effect |
|---------|--------|
| `pause`, `resume` | Music only. `pause all` and `resume all` also affect sounds and voices. |
| `stop bgm`, `stop sfx`, `stop voice`, `stop all` | Stops a channel or everything |
| `volume bgm 0.5` | Sets the volume of `bgm`, `sfx` or `voice` |
| `seek 12.5` | Jumps to this second of the music |
| `crossfade <track> <ms> [loop]` | Changes the music gradually. It loops unless `false` is given. |

```vns
[audio crossfade assets/audio/bgm/calm.ogg 2000]
[audio crossfade assets/audio/bgm/calm.ogg 2000 false]
```

`music` can be written for `bgm` and `sound` for `sfx`. For playing files, see
[VNS Audio Commands](../../scripting/vns/presentation/vns-audio.md).

### `screen`

| Command | Effect |
| --- | --- |
| `[screen shake 12 500]` | Shakes with strength 12 for 500 ms. Defaults: 8 and 300 ms |
| `[screen flash 0.8 200 1.0 0.0 0.0]` | Flashes with strength 0.8 for 200 ms in red. Defaults: 0.7, 180 ms and white. Colors go from 0 to 1. |
| `[screen show status]` | Opens an overlay screen or Facet, and the story goes on |
| `[screen call status]` | Opens it and waits until it is closed |
| `[screen hide status]` | Closes it. Without a name, the topmost one is closed. |
| `[screen clear]` | Ends shake and flash, and closes all overlay screens |

See [Reactive Overlay Screens](../../scripting/ui/menus/reactive-screens.md).

### `char`

Moves and changes a character. `[character …]` means the same.

| Command | Effect |
|---------|--------|
| `[char hero show center happy]` | Shows the character. `at 0.3,0.5` can stand in place of a position name. |
| `[char hero move right smile ease_out_quad 500]` | Slides to a position. Expression, easing and duration are optional. |
| `[char hero expression angry]` | Changes the expression at once. `dur=180` fades to it. Short form: `expr` |
| `[char hero hide]` | Hides the character |
| `[char hero at left]` | Sets the position at which the character appears next |
| `[char hero global on]` | The character keeps its position between `[show]` commands and slides instead of entering again. See [Global Position Mode](../../scripting/vns/presentation/vns-characters.md#global-position-mode). |
| `[char hero bubble left]` | Prefers a side for speech bubbles; `auto` forgets it |
| `[char hero bubble_offset 10 -20]` | Moves the speech bubble |

`show`, `move`, `expression`, `at` and `hide` accept `slot=<name>` for [display slots](../../scripting/vns/presentation/vns-display-slots.md).

### `eye_focus`

Lets a character look at another one. The short form is `[lookat …]`; see the
[VNS Commands Reference](../../scripting/vns/language/vns-commands.md).

### `stage`

`[stage night]` switches on a [stage preset](../../scripting/vns/language/vns-directives.md), and `[stage clear]` switches it off.

### `jes_timeline` / `jes_timeline_inline`

`[jes_timeline hero_intro_pan]` plays an animation that was registered under this name. A `timeline { … }` block in the
script plays the animation written in it. By default, the story goes on while the animation plays. See
[Puppeteer Animation Timelines](../../scripting/timeline/animation/timeline-animation.md).

In a story, a timeline moves characters, their layers and groups, plays audio cues and carries out event cues. Camera
keyframes need a JES scene. They have no effect in a story.

## Runtime-Only Providers (`RuntimeVnInterop`)

These need the running game. The editor preview supports `phone` and `vns`, but shows the other commands only as a HUD
message. Run the game to try them.

### `jes`

| Command | Effect |
|---------|--------|
| `[jes push <script> [label L] [with k=v …]]` | Opens a scene on top of the story |
| `[jes replace <script> [label L] [with k=v …]]` | Opens a scene in place of the story |
| `[jes pop]` | Closes the topmost scene |
| `[jes call <name> k=v …]` | Runs a call handler of the scene, if a JES scene is on top |

```vns
[jes push scripts/minigames/puzzle.jes label after_puzzle with difficulty=hard lives=3]
```

`label` is where the story goes on when the scene returns. The values after `with` go to the scene's `init` handler, if it
has one.

> [!IMPORTANT]
> The story doesn't wait at `[jes push]`. It carries out the following commands until one that waits, such as a dialogue
> line, while the scene is already open. Put what depends on the result after the return label.

### `menu`

```vns
[menu settings]
[menu save]
[menu load]
[menu main]
[menu extras]
```

Any other name opens your own menu with this id. After `load`, `main` or your own id, a script can follow. Items such as
**New Game** then start it instead of the current script.

### `phone`

Opens and changes the phone. See [Phone Commands](../../scripting/vns/integration/vns-interop.md#phone-commands).

### `vns`

Opens another story or jumps to a label:

| Command | Effect |
| --- | --- |
| `[call vns push story/side.vns label start]` | Plays another script on top of this one |
| `[load story/chapter2.vns]`, `[load story/chapter2.vns label act2]` | Replaces this script by another one |
| `[goto chapter_end]` | Jumps to a label in this script |
| `[goto Chapter3:start]` | Jumps to a label in another script |

There is no `[vns …]` short form.

In `Chapter3:start`, the first part is looked up as an arc in the project's Story Map. If there is no such arc, `.vns` is
appended, unless the name contains a dot.

Variables, settings, music and the audio backend carry over to the new script.

### `plugin`

`[plugin <command> arguments…]` runs a command added by a [plugin](../../plugins/extension-points.md#script-commands). An unknown
command is logged, and the story goes on.

---

## JES ↔ VNS Bridge

### JES → VN (call handlers)

A scene opened with `[jes push]` or `[jes replace]` can use these calls:

| Call | Properties | Effect |
|-----------|-------|-------------|
| `"return"` or `"vns"` | `label` or `goto`, and any others | Closes the scene and returns to the story |
| `"hud"` | `msg` | Shows a HUD message for 1.5 seconds |
| `"pop"` | | Closes the scene without returning values |

`return` works in this order:

1. The properties other than `label` and `goto` become story variables.
2. The scene closes.
3. The story jumps to `label`, or to the label given with `[jes push]`. Without either, it goes on where it was.

### JES → VNS Scene Launch (JesVnBridge)

A scene can also start a story, for example for a conversation in a game world:

```jes
call "startVns" { script: "story/dialogue.vns" label: "npc_chat" }
```

| Property | Default | Description |
|------|---------|-------------|
| `script` or `name` | The story below the scene, or else the game's first script | Story to play |
| `label` | The beginning | Where to start |
| `replace` | `false` | Closes the scene instead of keeping it below the story |
| `popOnExit` | `true`, or `false` with `replace: true` | Closes the story when its script ends |

The scene is paused meanwhile. When the story closes, the scene goes on and receives the call `"vnsEnded"` with `script` and
`label`.

In a game that starts with a scene (`--jes` or `type=jes`), `"vns"` means the same as `"startVns"`, and `"return"`, `"hud"` and
`"pop"` don't exist, because there is no story to return to.

### VN Character Proxy for Timelines

A timeline that runs in a story finds characters by their id. Its `x` and `y` values are **offsets in pixels** from the
character's place on stage, not positions.

## Data Type Conventions

- `true` and `false` become booleans.
- Numbers become integers or decimal numbers.
- Everything else is text. Quotes keep spaces together: `"chapter start"`.

## Practical Patterns

### Pattern: launch minigame, return score

```vns
[jes push scripts/minigames/aim.jes label after_game with stage=2]

@label after_game
Narrator: Your final score was ${score}.
```

Inside the scene, for example in a key binding or at the end of a timeline:

```jes
call "return" { score: 987 }
```

### Pattern: reusable Puppeteer timeline from VNS

```vns
[jes_timeline hero_intro_pan]
```

## Safety Notes

- Java in scripts runs with all rights of the player's account. The `com.jvn` rule is no sandbox. Only run scripts that you
  trust.
- Prefer a few small static methods for stories over calling engine classes directly.
