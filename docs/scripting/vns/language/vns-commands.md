# VNS Commands Reference

All commands of the story language. A command stands on a line of its own, in the form `[command arguments]`. Names of commands aren't case sensitive.

- Separate arguments with spaces. Put double quotes around an argument that contains spaces: `[sfx "audio/door open.ogg"]`.
- Where a command has named options, write them as `name=value`.
- Unknown commands are errors when the script is loaded.

> [!WARNING]
> Put comments on their own line. VNS has no comments at the end of a command, a label or a dialogue line: `[bg forest] # night` is a syntax error, and `hero: Hi # wave` shows the `#` to the player. Free-form commands keep the text as part of their arguments, so `@external jes_timeline wave # wait for both` starts a timeline that blocks the story, because `wait` is one of its arguments. Only `@background`, `@charimg` and `@charlayer` accept a comment after the path.

Parser source: `modules/core/src/main/java/com/jvn/core/vn/script/VnScriptParser.java`

---

## Scene & Background

### `[background <bgId>]` / `[bg <bgId>]`

Changes the current background instantly.

```vns
[bg classroom]
[background forest_night]
```

The `bgId` is the ID of a declared [`@background`](vns-directives.md#background). Use [`[transition]`](#transition-type-durationms-bgid) to change the background with an effect.

---

## Flow Control

### `[jump <label>]`

Goes to a label in the same script or a script it includes. An undefined label is an error when the script is loaded.

```vns
[jump chapter2]
[jump ending_a]
```

### `[end]`

Ends the story. The game stays on its end screen; it doesn't return to the menu by itself. To go back to the title, use `[mainmenu]` first.

```vns
@label good_ending
narrator: And they lived happily ever after.
[mainmenu]
[end]
```

### `[goto <labelOrArc:label>]`

Goes to a label, which may be in another script.

```vns
[goto chapter2_start]
[goto Chapter2:beginning]
[goto story/chapter2.vns:beginning]
```

With `Arc:label`, the game loads the script that the story map gives for the arc, or `Arc.vns` if it has none. A name with a dot before the colon is the script itself. Variables, music and player settings are kept; characters, background and the call stack start empty.

Unlike `[jump]`, a missing label is only found when the command runs: the error screen names it and the story goes on with the next line. Use `[jump]` within a script.

### `[call <label>]` (subroutine alias)

With one argument, `[call]` is a legacy alias for `[gosub]`: it pushes the current position onto the call stack and jumps to a label. Use with `[return]`.

```vns
[call shared_cutscene]
narrator: Back from the cutscene.

@label shared_cutscene
narrator: This is a reusable cutscene.
[return]
```

For new scripts, prefer `[gosub <label>]` for subroutines so it stays visually distinct from `[call <provider> <payload>]` interop calls such as `[call jes_timeline hero_entrance]`.

### `[return]`

Returns to the line after the last `[gosub]` or `[call]`. Without one, it does nothing.

```vns
@label helper_routine
narrator: Doing some shared work.
[return]
```

---

## Character Display

### `[show <charId> <position> [expression] [layer]]`

Shows a character at a position, with a short entrance animation. Without an expression, it is `neutral`.

```vns
[show hero center]
[show hero center happy]
[show hero left angry]
[show villain right evil 10]
[show hero center expr=happy z=10]
```

One position holds one character: showing another one there replaces the first. Showing a character that is already at the position only changes its expression.

Layered characters can combine presets and layers that were declared earlier. See [Layered Character Presets](../presentation/vns-layered-charpresets.md).

```text
[show hero center @happy]
[show hero center @happy+$glasses]
[show hero center $base+$eyes_happy+$mouth_smile]
```

| Option | Aliases | Value |
|---|---|---|
| `pos` | `position` | Position name |
| `at` | `coord`, `coords`, `xy` | `x,y[,z]` |
| `expr` | `expression`, `preset` | Expression |
| `z` | `layer`, `zorder` | Layer order, a whole number |
| `slot` | `as`, `instance`, `display`, `display_slot`, `display-slot` | Display slot |

**Display slots:** add `slot=<id>` when multiple sprites need to share the same visual position without replacing each other.

```vns
[show body center neutral slot=body z=0]
[show head center neutral slot=head z=10]
```

### `[showpreset <presetId> [position|at x,y]]`

Shows every slot declared by an earlier `@displaypreset`.

```vns
@displaypreset x_bust
body = x_body center neutral z=0
head = x_head center neutral z=10

[showpreset x_bust]
[showpreset x_bust at 0.5,1.0]
```

If a position is supplied to `[showpreset]`, every preset entry uses that position for this show. If no position is supplied, each entry uses the position stored in the preset.

**Predefined positions:**

| Name | Short form | Where |
|-----------|----------|--------------------------|
| `FAR_LEFT` | `FL` | Left edge of the picture at 5% of the screen width |
| `LEFT` | `L` | Left edge at 20% |
| `CENTER` | `C` | Centered |
| `RIGHT` | `R` | Right edge at 80% |
| `FAR_RIGHT` | `FR` | Right edge at 95% |

Case doesn't matter.

**Named custom positions:**

If you've declared a custom position with `@position`, use its name directly:

```vns
@position balcony 0.3 0.6

[show hero balcony neutral]
```

**Inline custom positions (`at x,y[,z]`):**

Place a character at arbitrary screen coordinates without pre-declaring a position:

```vns
# x=0.3, y=0.5
[show hero at 0.3,0.5]
# with layer order 10 and an expression
[show hero at 0.3,0.5,10 happy]
```

- `x`: horizontal center of the picture (`0.0` = left edge of the screen, `1.0` = right)
- `y`: where the bottom of the picture is (`0.0` = top, `1.0` = bottom). Leave it out (`at 0.3`) for the usual baseline.
- `z`: layer order, a whole number

Write the numbers without spaces between them.

**Layer order:** characters with a higher number are in front. Without one, it follows from the position, so characters further right are in front: -20 for `FAR_LEFT`, -10 for `LEFT`, 0 for `CENTER`, 10 for `RIGHT` and 20 for `FAR_RIGHT`. Custom positions get `(x - 0.5) × 40`, from -20 to 20.

```vns
# hero appears in front of villain
[show villain center neutral 0]
[show hero center determined 10]

# place a character at a precise spot with layer order
[show narrator at 0.5,0.3,20 thinking]
```

### `[move <charId> <position> [expression] [easing] [durationMs]]`

Moves a character to a new position. The animation style depends on whether **global position mode** is enabled for that character:

- **Global mode ON** — the character **slides** from its current position to the target (a true move tween).
- **Global mode OFF** (default) — the character disappears from its old position and **fades in** at the new one, like an entrance.

To get a smooth slide, enable global mode first with `[char <charId> global on]`. See [Global Position Mode](../presentation/vns-characters.md#global-position-mode) for details.

```vns
# Without global mode: fades in at the new position
[show hero left neutral]
[move hero right]

# With global mode — smooth slide
[char hero global on]
[show hero left neutral]
# hero slides from left to right
[move hero right]
# slides to center, switches to happy
[move hero center happy]
# with easing + duration
[move hero far_left neutral ease_out_bounce 500]
```

**Parameters:**

| Parameter | Required | Description |
|-----------|----------|-------------|
| `charId` | Yes | Character ID to move |
| `position` | Yes | Target position (predefined, named `@position`, or `at x,y`) |
| `expression` | No | New expression; the default keeps the current one. In a slide, it changes when the character arrives. |
| `easing` | No | Course of the movement (see table below) |
| `durationMs` | No | Duration in ms. Default: 320 for slides, 220 for entrances |

Named options are the same as for `[show]` except for the layer order, plus `ease`/`easing`, `dur`/`duration`/`ms`, and `exprdur`/`expression_duration` for a crossfade of the expression in milliseconds. By default, the expression changes at once. The story doesn't wait for the movement; add a `[wait]` if it should.

**With custom positions:**

```vns
@position balcony 0.3 0.6

[move hero balcony]
[move hero at 0.8,0.4 smile]
[move hero at 0.15,0.85 neutral ease_out_back 600]
```

**Display slots:**

```vns
[move head center neutral slot=head]
[move slot=head at 0.5,0.72 ease_out_quad 240]
[move @head at 0.5,0.72 ease_out_quad 240]
```

The slot-only form moves whichever character currently occupies that display slot. `@head` is shorthand for `slot=head`.

### `[movepreset <presetId> [position|at x,y] [easing] [durationMs]]`

Moves every slot declared by an earlier `@displaypreset`.

```vns
[movepreset x_bust at 0.5,0.72 ease_out_quad 240]
[movepreset x_bust center]
[movepreset x_bust]
```

If no position is supplied, each slot moves back to its stored preset position.

**Easing types** for `[move]` and `[movepreset]` (case-insensitive; `ease_in`, `ease_out` and `ease_in_out` mean the quadratic curves):

| Easing | Description |
|--------|-------------|
| `linear` | Constant speed |
| `ease_in_quad` | Accelerate (quadratic) |
| `ease_out_quad` | Decelerate (quadratic) |
| `ease_in_out_quad` | Accelerate then decelerate |
| `ease_in_cubic` | Accelerate (cubic) |
| `ease_out_cubic` | Decelerate (cubic) |
| `ease_in_out_cubic` | Accelerate then decelerate (cubic) |
| `ease_in_quart` | Accelerate (quartic) |
| `ease_out_quart` | Decelerate (quartic) |
| `ease_in_out_quart` | Accelerate then decelerate (quartic) |
| `ease_in_expo` | Accelerate (exponential) |
| `ease_out_expo` | Decelerate (exponential) |
| `ease_in_out_expo` | Accelerate then decelerate (exponential) |
| `ease_in_sine` | Accelerate (sine) |
| `ease_out_sine` | Decelerate (sine) |
| `ease_in_out_sine` | Accelerate then decelerate (sine) |
| `ease_in_elastic` | Elastic wind-up |
| `ease_out_elastic` | Elastic overshoot |
| `ease_in_out_elastic` | Elastic both ends |
| `ease_in_back` | Pull back before moving |
| `ease_out_back` | Overshoot then settle |
| `ease_in_out_back` | Pull back and overshoot |
| `ease_in_bounce` | Bounce at start |
| `ease_out_bounce` | Bounce at end |
| `ease_in_out_bounce` | Bounce both ends |

See also `[char <charId> move ...]` in [Characters & Sprites](../presentation/vns-characters.md) for the provider-command form.

### `[hide <charId>]`

Hides a character with an exit animation of about 220 ms.

```vns
[hide hero]
[hide villain]
[hide slot=head]
[hide @head]
```

Use `slot=<id>` or `@slotId` to hide a specific display slot without needing to know which character currently occupies it.

### `[hidepreset <presetId>]`

Hides every slot declared by an earlier `@displaypreset`.

```vns
[hidepreset x_bust]
```

### `[lookat <charId> ...]`

Applies a runtime eye-focus override for a layered character. The resolver casts a gaze vector from the character's configured eye source point to a target character or screen point, chooses the nearest keypad pupil layer, and applies a small nudge toward the exact target direction.

```vns
[lookat john target=lily]
[lookat john at=1180,420 dur=220 strength=0.8]
[lookat john clear]
```

**Target options:**

| Form | Description |
|------|-------------|
| `target=<charId>` / `to=<charId>` | Look at another visible character |
| `<charId>` as the second token | Shorthand for `target=<charId>` |
| `at=<x,y>` / `point=<x,y>` / `xy=<x,y>` | Look at a screen-space point |
| `at <x,y>` | Space-separated point form |
| `clear` / `off` | Remove the current eye-focus override |

**Optional arguments:**

| Option | Default | Description |
|--------|---------|-------------|
| `expression` / `expr` | current expression | Eye-focus profile expression to use |
| `dur` / `duration` | `180` | Transition duration stored with the request |
| `strength` | `1.0` | Factor for the small movement of the eyes, `0` through `2` |
| `deadzone` | `0.12` | Distance within which the eyes look straight ahead, as a fraction of the sprite's size, `0` through `1` |

Eye-focus profiles are loaded from `config/puppeteer/eye-focus.properties`. Puppeteer can create these profiles through **Edit > Eye Focus / Look At...**; runtime can also auto-detect layer IDs such as `eyes_01` through `eyes_09`, `eye_1` through `eye_9`, or `pupil_01` through `pupil_09`.

The keypad mapping is:

```text
7 8 9
4 5 6
1 2 3
```

---

## Timing

### `[wait <ms>]`

Pauses the story for a number of milliseconds. Players can't skip the pause with a click. For a pause within a line, use the [`{w}` tag](vns-dialogue.md).

```vns
[wait 500]
narrator: After a brief pause...
[wait 1500]
narrator: ...the story continues.
```

---

## Audio

### `[bgm <track> [options]]`

Plays background music, which loops by default. The story remembers the track, so that a save can bring it back.

```vns
[bgm assets/audio/bgm/main_theme.ogg]
[bgm assets/audio/bgm/fanfare.ogg loop=false]
[bgm assets/audio/bgm/calm.ogg vol=0.6]
[bgm assets/audio/bgm/battle.ogg loop=true vol=0.8]
```

**Options:**

| Option | Values | Default | Description |
|--------|--------|---------|-------------|
| `loop` | `true`/`false`, `on`/`off`, `yes`/`no`, `1`/`0` | `true` | Whether the track loops |
| `vol` / `volume` | `0.0` – `1.0` | unchanged | Changes the player's music volume setting, like `[volume bgm ...]`. It stays changed for later tracks. |

**Shorthand:** a bare boolean as the second argument sets loop (backward-compatible):

```vns
# equivalent to loop=false
[bgm assets/audio/bgm/victory.ogg false]
```

### `[bgm_stop]`

Stops BGM immediately.

### `[bgm_fadeout [ms]]`

Fades the music out over a number of milliseconds and then stops it. The story goes on meanwhile. Without a duration, the music stops at once, like with `[bgm_stop]`.

```vns
[bgm_fadeout 2000]
```

### `[bgm_pause]` / `[bgm_resume]`

Pauses and resumes BGM playback.

### `[bgm_seek <seconds>]`

Seeks BGM to the specified position.

```vns
[bgm_seek 30.5]
```

### `[bgm_crossfade <track> <ms> [loop]]`

Crossfades from current BGM to a new track.

```vns
[bgm_crossfade assets/audio/bgm/battle_theme.ogg 1500]
[bgm_crossfade assets/audio/bgm/calm.ogg 2000 true]
```

### `[sfx <track>]`

Plays a sound effect (one-shot).

```vns
[sfx assets/audio/sfx/door_open.ogg]
[sfx assets/audio/sfx/explosion.ogg]
```

### `[sfx_stop]`

Stops current SFX.

### `[voice <track>]`

Plays a voice clip. Directly before a dialogue line, the clip belongs to that line: it starts with the line and stops when the player goes on.

```vns
[voice assets/audio/voices/hero_line_42.ogg]
hero: I knew you would come.
```

### `[voice_stop]`

Stops current voice playback.

### `[audio_stop_all]`

Stops all audio channels (BGM, SFX, voice).

### `[audio_pause_all]` / `[audio_resume_all]`

Pauses or resumes all audio channels.

### `[audio <payload>]`

Passes a command to the audio system directly, such as `[audio stop music]` or `[audio volume voice 0.5]`.

See [Audio Commands](../presentation/vns-audio.md) for detailed audio documentation.

---

## Transitions

### `[transition <type> [durationMs] [bgId]]`

Plays a visual effect, optionally changing the background. The story waits until it is over. The default duration is 500 ms.

```vns
[transition FADE 800]
[transition DISSOLVE 1200 forest_night]
[transition CROSSFADE 1000 sunset_beach]
[transition SLIDE_LEFT 600 next_room]
[transition SLIDE_RIGHT 600 prev_room]
[transition WIPE 800 new_scene]
[transition type=IRIS_IN dur=900 bg=cave]
[transition MASK 1200 dream mask=assets/ui/masks/swirl.png]
```

**Transition types:** `NONE`, `FADE`, `DISSOLVE`, `CROSSFADE`, `SLIDE_LEFT`, `SLIDE_RIGHT`, `WIPE`, `PIXELATE`, `BLINDS`, `IRIS_IN`, `IRIS_OUT` and `MASK`. `MASK` needs a picture in `mask=`. See [Transitions & Screen Effects](../presentation/vns-transitions.md) for what each one looks like.

---

## Screen Effects

### `[particles <preset> [options]]` / `[weather]` / `[pfx]` / `[fx]`

Starts a continuous particle effect above or behind the VN scene. The four command names are
aliases with identical behavior.

```vns
[particles snow]
[weather preset=rain intensity=0.75 layer=120]
[pfx sakura opacity=0.8 speed=0.7 wind=12]
[fx fireflies duration=8000 prewarm=2500]
[particles dust texture=assets/vfx/mote.png size=1.5 tint=#88aaff]
[particles stop]
```

Available presets are `snow`, `rain`, `sakura`, `fireflies`, `dust`, and `leaves`. `petals` and
`cherry` mean `sakura`, `motes` means `dust`, and `firefly` and `leaf` work too.
Use `none`, `off`, `stop`, or `clear` to stop emission. Existing particles finish their normal
fade instead of disappearing immediately.

> [!WARNING]
> An unknown preset isn't reported. It stops the current effect, as `none` does.

| Option | Default | Behavior |
|---|---:|---|
| `intensity` | `0.5` | Emission/count multiplier from `0.0` through `1.0` |
| `layer` | `100` | Render layer; use a lower value to place weather behind foreground art |
| `opacity` | `1.0` | Alpha multiplier from `0.0` through `1.0` |
| `speed` | `1.0` | Non-negative velocity multiplier |
| `wind` | `0.0` | Horizontal acceleration; negative values drift left |
| `size` | `1.0` | Non-negative particle-size multiplier |
| `duration` | `0` | Automatic stop delay in milliseconds; `0` runs until another particle command |
| `prewarm` | `0` | Milliseconds simulated before the first frame, clamped to 60 seconds |
| `texture` | preset artwork | Project or classpath image used for each particle |
| `tint` | preset color | Hex color override such as `#88aaff` or `#cc88aaff` |

The positional form accepts preset, intensity, and layer in that order:

```vns
[particles rain 0.8 140]
```

Named options are recommended for longer commands. Starting a new particle command replaces the
active emitter configuration; JVN does not stack multiple VNS weather presets at once.

### `[screen shake [intensity] [durationMs]]`

Shakes the screen, weaker towards the end. `intensity` is the largest movement in pixels. The defaults are 8 pixels and 300 ms.

```vns
# defaults: intensity=8, duration=300ms
[screen shake]
# strong shake for 500ms
[screen shake 12 500]
# subtle shake
[screen shake 4 200]
```

### `[screen flash [strength] [durationMs] [r g b]]`

Covers the screen with a color that fades away. `strength` is the opacity at the start; the defaults are 0.7 and 180 ms. Red, green and blue range from 0 to 1, and the default is white. Give all three or none.

```vns
# white
[screen flash]
# stronger and a little longer
[screen flash 0.8 200]
# red
[screen flash 0.6 300 1 0 0]
# light blue
[screen flash 0.5 150 0.5 0.7 1]
```

### `[screen clear]`

Ends shaking and flashing at once and closes all overlay screens.

```vns
[screen clear]
```

### `[screen show <id>]` / `[screen call <id>]`

Shows an overlay screen. After `show`, the story goes on below it. After `call`, the story waits until the screen closes, and the screen's answer is in the variable `screen.return.<id>`. `[screen hide <id>]` closes a screen, or the top one without an ID.

JVN first checks `config/facets/<id>.facet` for a composable [JVN Facet](../../ui/facets.md), then checks the reactive `.screen` paths. Facets add nested groups, text, images, and bars while retaining the same overlay buttons and lifecycle. If no file exists, JVN falls back to the inline overlay syntax.

```vns
[screen show shop]
[screen call shop]
[if screen.return.shop == "buy" goto bought_potion]
```

Reactive screen file:

```properties
# config/screens/shop.screen
title=Shop
text=Coins: ${coins}
modal=true
buttons=buy,leave

button.buy.label=Buy potion
button.buy.action=return
button.buy.target=buy
button.buy.enabledIf=coins >= 10

button.leave.label=Leave
button.leave.action=return
button.leave.target=leave
```

Inline screen syntax still works:

```vns
[screen show confirm title="Confirm" text="Continue?" buttons="Yes|return|yes;No|return|no"]
```

See [JVN Facets](../../ui/facets.md) and [Reactive Overlay Screens](../../ui/menus/reactive-screens.md).

---

## Settings & Player Modes

### `[textspeed <msPerChar>]`

Sets how many milliseconds each character takes to appear, from `0` (all at once) to `200`. Lower is faster; the default is `30`. This changes the player's own setting. To change the speed of a few words, use the `{speed}` tag.

```vns
[textspeed 20]
```

### `[autodelay <ms>]`

Sets how long auto-play waits after a line in milliseconds. The default is `2000` and the minimum `500`.

```vns
[autodelay 2500]
```

### `[volume bgm|sfx|voice <0..1>]`

Sets the player's volume for a channel. Use exactly these channel names: other names, such as `music`, are ignored.

```vns
[volume bgm 0.5]
[volume sfx 0.8]
[volume voice 1.0]
```

### `[skip [on|off|toggle]]`

Controls skip mode, which fast-forwards through lines the player has read. Without an argument, it toggles. Switching it on ends auto-play.

```vns
[skip on]
[skip off]
[skip toggle]
```

### `[auto [on|off|toggle]]`

Controls auto-play. Without an argument, it toggles. Switching it on ends skipping. Auto-play ends at a choice.

```vns
[auto on]
[auto off]
```

### `[mode <name> <value>]`

Switches how dialogue is shown. `skip` and `auto` work here too.

```vns
[mode nvl on]
[mode bubble on]
[mode dialogue standard]
```

`nvl` and `bubble` accept `on`, `off` and `toggle`; `dialogue` accepts `standard`, `nvl` and `bubble`. See [Dialogue](vns-dialogue.md).

---

## UI Control

### `[ui [hide|show|toggle]]`

Controls dialogue UI visibility (textbox, name plate, etc.).

```vns
[ui hide]
[ui show]
[ui toggle]
```

### `[history [toggle|show|hide]]`

Controls the history/backlog overlay.

```vns
[history show]
[history hide]
[history toggle]
# scroll 5 lines towards older text
[history scroll 5]
# scroll back to the latest line; this doesn't delete anything
[history clear]
```

### `[visualizer ...]` / `[viz]`

Controls the in-scene audio visualizer layer (off by default). `[viz]` is a shorthand alias.

```vns
[visualizer on]
[visualizer on bars=48]
[visualizer set color=#7de2ff z=-15]
[visualizer off]
[visualizer toggle]
[visualizer status]
[visualizer reset]
[viz toggle]
```

Useful options:

- `bars=<8..96>` (default `48`)
- `color=<css-color|auto>`
- `accent=<css-color|auto>`
- `alpha=<0.1..1.0>` (default `0.86`)
- `glow=<on|off>` (default `on`)
- `style=<dynamic|minimal>` (default `dynamic`)
- `height=<0.2..1.0>` (default `0.84`)
- `z=<int>` / `z-index=<int>` (default `-100`, behind the characters) for layer order relative to character sprites

### `[hud <message>]`

Displays a temporary on-screen message. Messages support `${var}` variable interpolation and ICU formatting for dynamic content.

```vns
[hud Saved!]
[hud Chapter 2 — The Forest]
[hud Score: ${score}]
[hud {score, plural, one{# enemy} other{# enemies}} defeated!]
```

**Behavior:**
- Variables are filled in when the command runs. Missing ones give an empty text.
- The message disappears after 2 seconds, or when another one replaces it.

For more advanced formatting (plurals, selection, number formatting), see **[Text Formatting & ICU](vns-text-formatting.md)**.

---

## Save & Load

### `[save]`

Saves to the quick save slot and shows a short message. `[save]` takes no arguments. Use `[call save auto]` for an autosave.

```vns
[save]
[call save auto]
```

### `[quickload]`

Loads the last quick save. This only works while the game is in the script that the save was made in.

```vns
[quickload]
```

---

## Variables

### `[set key value]`

Sets a variable.

```vns
[set score 0]
[set player_name "Alice"]
[set has_key true]
```

### `[inc key [delta]]` / `[dec key [delta]]`

Adds to or subtracts from a number. Without an amount, it is 1. A variable that isn't set counts as 0.

```vns
[inc score]
[inc score 5]
[dec lives]
[dec gold 50]
```

### `[flag key]` / `[unflag key]`

Sets a boolean flag to true/false.

```vns
[flag seen_intro]
[unflag door_locked]
```

### `[clear key]`

Removes a variable entirely.

```vns
[clear temp_data]
```

### `[mul key factor]`

Multiplies a number by a factor.

```vns
[mul score 2]
[mul gold 1.5]
```

### `[div key divisor]`

Divides a number. With a divisor of 0, the variable keeps its value and a warning is logged.

```vns
[div gold 2]
```

### `[toggle key]`

Flips a boolean variable between `true` and `false`.

```vns
[toggle door_locked]
[toggle debug_mode]
```

### `[eval key = expression]`

Calculates a value from an expression, which may use other variables. The operators are the same as in [conditions](vns-variables.md).

```vns
[eval total = (base + bonus) * 2]
[eval full_name = first + " " + last]
```

Calculated numbers have decimals, so `${total}` shows `14.0`. Write `{total, number}` in dialogue to show `14`.

### Character framing overrides

Special runtime variables control character rendering:

```vns
[set ui.characterHeightFactor 1.28]
[set ui.characterBaselineY 1.42]
```

See [Variables & Conditions](vns-variables.md) for detailed documentation.

### Persistent Variables

`[persistent]` manages cross-save persistent variables that survive across playthroughs.

```vns
[persistent set endings_seen 1]
[persistent inc endings_seen]
[persistent dec endings_seen]
[persistent flag true_route_unlocked]
[persistent unflag true_route_unlocked]
[persistent toggle new_game_plus]
[persistent clear endings_seen]
# copy to the story variable with the same name, or to my_var
[persistent load endings_seen]
[persistent load endings_seen my_var]
# copy from the story variable with the same name, or from my_var
[persistent store endings_seen]
[persistent store endings_seen my_var]
# read the file again
[persistent reload]
# delete all persistent values
[persistent reset]
```

Persistent values are automatically mirrored into the session variable map as `persistent.<key>`, so you can read them in conditions:

```vns
[if persistent.endings_seen >= 3 goto true_route]
```

See [Variables & Conditions](vns-variables.md) for detailed documentation.

---

## Stage Lighting

### `[stage <presetId>]`

Activates a stage lighting preset loaded via `@stagepreset`. The preset controls scene lighting, background grading, occluders, and response zones at runtime.

```vns
[stage sunset_park]
[stage night_cave]
[stage preset=indoor_warm]
```

### `[stage clear|off|none]`

Deactivates the current stage preset.

```vns
[stage clear]
[stage off]
[stage none]
```

**Options:**

| Option | Aliases | Description |
|--------|---------|-------------|
| `preset` | `id`, `name`, `mode` | The stage preset ID to activate |

If only a bare token is provided (no `key=value`), it is used as the preset ID directly.

When authoring in the editor, Puppeteer Launcher tracks the active stage at the caret. Launching Puppeteer from that line carries the lighting context into the animation project, and named exports preserve it in Puppeteer metadata comments.

See [Directives](vns-directives.md#stagepreset-stage-lighting-preset) for `@stagepreset` declaration syntax.

---

## Conditionals

### Block form

```vns
[if score >= 100]
  narrator: Excellent score!
[elif score >= 50]
  narrator: Not bad.
[else]
  narrator: Try harder.
[endif]
```

`<`, `>`, `<=` and `>=` need a variable that is set. With a missing one, the condition counts as false and a warning is logged.

`[/if]` is accepted as an alias for `[endif]`.

### Shortcut jump

```vns
[if score >= 100 goto good_ending]
[if has_key goto unlock_door]
[jump default_path]
```

See [Variables & Conditions](vns-variables.md) for the complete condition reference.

---

## Menu & Script Navigation

### `[menu <payload>]`

Opens a menu over the story. Any name other than these four opens the menu with that ID.

```vns
[menu settings]
[menu save]
[menu load]
[menu main]
[menu extras]
```

`[menu]` without a name starts a [menu block](vns-choices.md#menu-blocks) of choices instead.

### `[settings]`

Shorthand to open the settings menu.

### `[mainmenu [script]]`

Opens the main menu. A new game started there uses the given script, or the current one without an argument.

```vns
[mainmenu]
[mainmenu scripts/story/prologue.vns]
```

### `[load <script> [label <name>]]`

Continues in another script, at its beginning or at a label. Variables, music and player settings are kept; characters, background and the call stack start empty.

```vns
[load scripts/story/chapter2.vns]
[load scripts/story/chapter2.vns label forest]
```

---

## Interop Commands

### `[gosub <label>]`

Subroutine call — pushes the current position onto the call stack and jumps to a label. Use with `[return]`. This is the recommended form for subroutine calls (distinct from `[call <provider> ...]` which is for interop).

```vns
[gosub shared_cutscene]
narrator: Back from the cutscene.

@label shared_cutscene
narrator: This is reusable.
[return]
```

### `[call <provider> <payload>]`

Calls an interop provider with a payload. The directive `@external <provider> [payload]` does the same and also works without a payload.

```vns
[call jes_timeline hero_entrance]
[call hud Achievement unlocked!]
@external jes_timeline hero_entrance wait
```

### `[jes_timeline <name> [wait] [then <name>]]`

Plays a registered timeline, such as one exported from Puppeteer. The story goes on meanwhile unless `wait` is given. See [Timelines in VNS](../integration/vns-interop.md).

```vns
[jes_timeline hero_entrance]
[jes_timeline hero_entrance wait]
[jes_timeline hero_entrance wait then hero_idle]
```

### `[phone <command>]`

Opens and changes the in-game phone. See [Interop & Integration](../integration/vns-interop.md).

### `[plugin <command-id> [arguments...]]`

Invokes a command registered through the versioned JVN Plugin API. Command IDs are supplied by the plugin and should be namespaced.

```vns
[plugin studio.inventory.grant key 1]
```

An unknown command is only logged, and the story goes on. See [Plugin authoring](../../../plugins/authoring.md) for registration, packaging, and compatibility rules.

### `[jes <payload>]`

JES scene interop (push/replace/pop/call).

```vns
[jes push game/minigames/puzzle.jes label after with difficulty=hard]
[jes pop]
```

### `[java <payload>]`

Calls a public static Java method whose class name starts with `com.jvn.`. Other classes are refused with "class not allowed"; call those from a Java block instead. Arguments that read as numbers or booleans are passed as such, and a short message shows the result.

```vns
[java com.jvn.mygame.GameHooks#beginEncounter goblin 3]
```

### `[java]` ... `[/java]` (Inline Java Block)

Embeds a multi-line Java code block directly in the script. The code is compiled in-memory
and executed with access to the current `VnScene` and `VnState`. Similar to how Ren'Py
supports Python blocks inside `.rpy` files.

The generated method signature is:
```java
public static void execute(VnScene scene) throws Exception {
    VnState state = scene.getState();
    // <your code here>
}
```

**Example:**
```vns
[java]
int hp = ((Number) state.getVariable("hp")).intValue();
hp = Math.max(0, hp - 10);
state.setVariable("hp", hp);
if (hp <= 0) {
    state.setVariable("game_over", true);
}
[/java]
```

- Blank lines and comments (`//`, `/* */`) are preserved inside the block.
- Lines starting with `#` are **not** treated as VNS comments inside `[java]` blocks.
- Lines starting with `$` and a space, `[java]` and `[init java]` must be written exactly like this, in lower case.
- Compiled code is kept in memory, so running the same block again doesn't compile it again.
- Requires the `jdk.compiler` module. Portable packages perform a launcher
  preflight and therefore need a full JDK 21+, not a JRE or minimal runtime.
  Bundled-runtime and native packages include or verify compiler support.
- Import `com.jvn.core.vn.*` and `com.jvn.core.vn.script.Vn` are provided automatically.
- Compiler errors are remapped to the original script line numbers.

### `$` (Single-Line Java Shorthand)

Execute a single line of Java without opening a full block. Equivalent to a one-line `[java]...[/java]`.

```vns
$ state.setVariable("hp", 100);
$ Vn.setVar("score", Vn.intVar("score") + 10);
$ Vn.playBgm("victory_theme");
```

### `@jimport` (Custom Java Imports)

Declare additional import statements for all subsequent `[java]` blocks and `$` lines in the same script. Placed before blocks that need the imports.

```vns
@jimport java.util.Random
@jimport com.mygame.combat.DamageCalculator

[java]
Random rng = new Random();
int damage = DamageCalculator.roll(rng, 5, 20);
Vn.setVar("damage", damage);
[/java]
```

### `@bind` (Variable Bridge)

Makes story variables available as Java variables in all Java blocks and `$` lines after it. They are read before the code runs and written back after it.

Format: `@bind type:name` with a Java type such as `int`, `double`, `boolean` or `String`. Without a type, it is `Object`.

```vns
@bind int:hp
@bind int:defense
@bind String:playerName

[java]
hp = Math.max(0, hp - (20 - defense));
Vn.hud(playerName + " takes damage! HP: " + hp);
[/java]
```

### `Vn.*` Facade API

A static facade class available in all Java blocks, providing concise access to engine operations:

| Method | Description |
|--------|-------------|
| `Vn.setVar(key, value)` | Set a game variable |
| `Vn.getVar(key)` / `Vn.getVar(key, default)` | Get a variable |
| `Vn.intVar(key)` / `Vn.doubleVar(key)` / `Vn.strVar(key)` / `Vn.boolVar(key)` | Typed getters |
| `Vn.hasVar(key)` | Check if variable exists |
| `Vn.show(charId, expression, position)` | Show character sprite |
| `Vn.hide(charId)` | Hide character |
| `Vn.playBgm(trackId)` / `Vn.stopBgm()` | Background music |
| `Vn.playSfx(trackId)` | Sound effect |
| `Vn.playVoice(trackId)` / `Vn.stopVoice()` | Voice playback |
| `Vn.setBackground(bgId)` | Change background |
| `Vn.getBackground()` | Get current background ID |
| `Vn.jump(label)` | Go to a label. The first step after the label is skipped; see below. |
| `Vn.hud(message)` / `Vn.hud(message, durationMs)` | Show HUD message |
| `Vn.setPersistent(key, value)` / `Vn.getPersistent(key)` | Persistent store |
| `Vn.currentScene()` / `Vn.currentState()` | Direct access |
| `Vn.log(message)` / `Vn.log(format, args...)` | Debug logging (varargs overload) |
| `Vn.screenShake(intensity, durationMs)` | Shake the screen |
| `Vn.flash(r, g, b, strength, durationMs)` / `Vn.flash(durationMs)` | Flash the screen; white at full strength if only a duration is given |
| `Vn.isVisible(characterId)` | Check if character is visible |
| `Vn.getExpression(characterId)` | Get character's current expression |
| `Vn.getPosition(characterId)` | Get character's current position |
| `Vn.clearCharacters()` | Hide all characters |
| `Vn.hideUi()` / `Vn.showUi()` / `Vn.toggleUi()` / `Vn.isUiHidden()` | UI visibility control |
| `Vn.isComplete()` | Check if scenario is complete |
| `Vn.nodeIndex()` | Get current node index |
| `Vn.wait(durationMs)` | Freezes the whole game for that time. Use `[wait]` in the story instead. |

> [!WARNING]
> After a Java block, the story always goes on with the *next* step, so a story that used `Vn.jump` continues with the second step after the label. To branch reliably, set a variable in Java and jump in VNS, as below.

```vns
$ Vn.setVar("lucky", Math.random() < 0.5);
[if lucky goto jackpot]
narrator: Nothing.
[end]

@label jackpot
narrator: You won!
```

### `[init java]` ... `[/init]` (Initialization)

Runs a method `public static void init(VnScene scene)` when the story reaches the block, so place it before the lines that need its result. The body is the content of a generated class and may hold helper methods for `init`. Other Java blocks can't use them, because the class has a generated name; use `[java class ...]` for shared code.

```vns
[init java]
public static int clampHp(int hp) {
    return Math.max(0, Math.min(999, hp));
}

public static void init(VnScene scene) {
    scene.getState().setVariable("max_hp", clampHp(1200));
}
[/init]
```

### `[java class ClassName]` ... `[/java]` (Reusable Class Definitions)

Defines a class that the Java blocks after it can use, for example for a combat system.

> [!IMPORTANT]
> The class is compiled when the story reaches the block. A player who starts the game and loads a save from a later point never passes it, and the blocks that use the class then fail. Put classes that are needed across saves into a [plugin](../../../plugins/authoring.md), or repeat the code in the `[java]` block.

```vns
[java class CombatUtils]
public static int calculateDamage(int atk, int def) {
    return Math.max(1, atk - def);
}

public static boolean isCritical(double rate) {
    return Math.random() < rate;
}
[/java]

# Later in the script...
[java]
int dmg = CombatUtils.calculateDamage(Vn.intVar("atk"), Vn.intVar("def"));
if (CombatUtils.isCritical(0.15)) dmg *= 2;
Vn.setVar("last_damage", dmg);
[/java]
```

### Error Line Remapping

When a compilation error occurs, line numbers in error messages are remapped back to the original VNS script lines, making debugging significantly easier:

```
Inline Java compilation failed:
  line 14: ';' expected
  line 15: cannot find symbol: variable foo
```

The line numbers correspond to your `.vns` script, not the generated Java source.

### `[jes_push]` / `[jes_replace]` / `[jes_pop]` / `[jes_call]`

Direct JES scene stack commands.

```vns
[jes_push game/minigames/arena.jes]
[jes_replace game/minigames/boss.jes]
[jes_pop]
[jes_call spawnWave count=5]
```

See [Interop & Integration](../integration/vns-interop.md) for detailed documentation.

---

## Character Motion (Advanced)

### `[char <charId> <subcommand>]` / `[character]`

Advanced character choreography commands. `[character]` is accepted as an alias for `[char]`.

**Subcommands:**

| Subcommand | Aliases | Description |
|------------|---------|-------------|
| `global` | `global_position` | Enable/disable persistent position mode |
| `at` | `position`, `pos` | Set the character's anchor position. In global position mode, this also moves the character. |
| `move` | — | Animated slide to a new position (with optional expression, easing, duration) |
| `show` | — | Show character at a position with an expression |
| `expression` | `expr` | Change expression without moving |
| `hide` | — | Animated exit |
| `bubble` | — | Side of the speech bubble: `left`, `center`, `right` or `auto` |
| `bubble_offset` | `bubbleoffset` | Move the speech bubble by `x y` |

Unlike `[show]` and `[move]`, `[char]` only knows the five predefined positions and `at x,y`. It ignores names from `@position`. An unknown subcommand does nothing.

```vns
[char hero global on]
[char hero at center]
[char hero show center happy]
[char hero move right smile]
[char hero move right smile ease_out_quad 500]
# change at once, or with a crossfade of 250 ms
[char hero expression angry]
[char hero expression surprised 250]
[char hero hide]
```

**Inline custom positions in `[char]` commands:**

The `move`, `show`, and `at` subcommands also accept `at x,y` inline coordinates:

```vns
[char hero move at 0.3,0.5]
[char hero move at 0.3,0.5 smile]
[char hero show at 0.8,0.4 neutral]
[char hero at at 0.5,0.5]
```

See [Characters & Sprites](../presentation/vns-characters.md) for detailed documentation.

---

## Inline Timelines

A `timeline` block animates characters directly in the script. The story waits for it unless `async` stands before the brace.

```vns
timeline {
  move "hero" { x: 140 y: 0 dur: 300 easing: ease_out }
  playAudio "assets/audio/sfx/whoosh.ogg" { volume: 0.8 }
  wait 300
  fade "hero" { alpha: 0.5 dur: 200 }
}
```

`x` and `y` are offsets in pixels from the character's position. See [Interop & Integration](../integration/vns-interop.md) and [Timeline Animation](../../timeline/animation/timeline-animation.md).

---

## Related Docs

- [VNS Overview](../overview/vns-scripting.md)
- [Audio Commands](../presentation/vns-audio.md)
- [Characters & Sprites](../presentation/vns-characters.md)
- [Variables & Conditions](vns-variables.md)
- [Transitions & Screen Effects](../presentation/vns-transitions.md)
- [Interop & Integration](../integration/vns-interop.md)
