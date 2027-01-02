# Puppeteer — JES Timeline DSL Reference

This page describes the code that Puppeteer writes and reads: the `timeline { }` block, its actions, easing, cues and the comments
that keep Puppeteer's own data. To write timelines by hand, start with
[Hand-Coding Timelines](../../scripting/timeline/animation/timeline-hand-coding.md).

Installed plugins may add qualified easing IDs with validated named numeric parameters, such as `studio.elastic-pop(overshoot: 1.4)`. See [Animation Easing Extensions](../../plugins/animation-extensions.md) for registration, grammar, discovery, and lifecycle behavior.

Exporter: `modules/editor/src/main/java/com/jvn/editor/ui/actioneditor/CodeExporter.java`
Runtime: `modules/core/src/main/java/com/jvn/core/animation/TimelineRunner.java`

---

## Overview

A timeline block describes how properties change over time. It can be:

1. **written into a VNS script** as `timeline { ... }`, which is what **Apply to Script** does,
2. **saved** as `scripts/timelines/<name>.jes` and played with `[call jes_timeline <name>]`,
3. **pasted** as an unnamed `timeline { ... }` block inside a JES scene.

### JES Parser Compatibility

The JES scene parser accepts exported timelines. It plays them differently, though: in a JES scene, actions outside a `parallel` block run one after another. In a story, actions without a `wait` between them start together.

`duration` is normalized to `dur`; `angle`/`rotation` normalize to `deg`; `x`/`y` and `scale_x`/`scale_y` normalize to `sx`/`sy`; event shortcuts such as `expression`, `show`, `hide`, `replace`, and `scene` become timeline event cues; and `depth`, `property`, custom easing literals, and `interp` are all shared with runtime timeline parsing.

The editor diagnostics, JES parser, and timeline parser share the same action schema for generated timeline blocks, so hand-authored JES and Puppeteer output stay aligned.

---

## Top-Level Structure

Every Puppeteer export wraps actions in a `timeline` block:

```jes
timeline {
  <action or control statement>
  <action or control statement>
  ...
}
```

Actions are written in order of time. Those that start at the same time are in a `parallel` block. `//` and `#` start comments.

### Named Export

Registered timelines and exported files begin with a comment that says how to play them:

```jes
// Timeline: hero_entrance
// Usage in VNS: @external jes_timeline hero_entrance

timeline {
  ...
}
```

If the timeline was registered as blocking, the command ends with `wait`.

Further comments hold what the timeline itself can't express, such as groups, keyframes of members, anchors and constraints. The game
ignores them. **Apply to Script** and **Copy Editable Timeline Block** put them inside the block. The `precision=full` attribute
on the project comment means Puppeteer kept the original keyframe and rig values. When you reopen the
animation, Puppeteer compares the timeline body with the movement calculated from those values. This
preserves fine edits to the code while keeping untouched characters attached to their groups. Older
exports can have rounded rig values, so the editor allows extra rounding error for those tracks.

```jes
// Puppeteer stage metadata. Runtime parsers ignore these comments.
// @jvn-puppeteer-stage id=sunset_park source=config%2Fstage%2Fsunset_park.stagepreset bg=park_day subject=hero lights=3 occluders=1 zones=4
// @jvn-puppeteer-eye-focus character=john expression=neutral source=eyes sourceX=0.5 sourceY=0.26 deadZone=0.12 maxNudge=3 strength=1 layer1=eyes_01 layer2=eyes_02 layer3=eyes_03 layer4=eyes_04 layer5=eyes_05 layer6=eyes_06 layer7=eyes_07 layer8=eyes_08 layer9=eyes_09
```

### Dialogue Cue Markers

Dialogue cue markers placed on the timeline are authoring metadata only — they never become a fired `event {}` block and have zero runtime footprint. Each marker exports as a `@jvn-puppeteer-cue` comment (carrying `time`, `speaker`, `text`, and an optional `id`) plus a human-readable `// cue:` line for quick scanning of the exported file:

```jes
// Puppeteer dialogue cue metadata. Runtime parsers ignore these comments.
// @jvn-puppeteer-cue time=1200 speaker=Aria text=Wait%2C%20look%20out%21
// cue: Aria — "Wait, look out!"
```

`speaker` and `text` are URL-encoded on the `@jvn-puppeteer-cue` line so embedded punctuation and newlines round-trip exactly on import; the `// cue:` line is a display-only convenience and collapses any newlines to a single space.

### Reusable Source With Puppeteer Motifs

For repeated animation patterns, a source may declare named, parameterized `motif` fragments before its timeline and invoke them with `use`:

```jes
motif arrive(target, x=640, duration=320) {
  move "${target}" {
    x: ${x}
    dur: ${duration}
    easing: ease_out
  }
  fade "${target}" {
    alpha: 1
    dur: ${duration}
  }
}

timeline {
  use arrive(target="hero", x=720, duration=400)
}
```

Motifs expand into ordinary actions before this document's timeline grammar is parsed. They do not add new runtime action types. See [Puppeteer Motifs](puppeteer-motifs.md) for definition grammar, parameters, nesting, cursor behavior, editor round trips, limitations, and complete examples.

---

## Action Types

### `move` — Position Animation

Animates an entity's X and/or Y position.

```jes
move "hero" {
  x: 320
  y: 396
  dur: 500
  easing: ease_out_cubic
}
```

| Property | Type | Description |
|----------|------|-------------|
| `x` | number | Target X in pixels. In a story, this is the distance from where the story placed the character |
| `y` | number | Target Y in pixels, as for `x` |
| `dur` | number | Duration in milliseconds |
| `easing` | string | Easing curve name (see [Easing Reference](#easing-reference)) |
| `interp` | string | Interpolation mode (see [Interpolation Modes](#interpolation-modes)) |

Either `x` or `y` or both may be present. The entity interpolates from its current position to the target over the specified duration.

### `rotate` — Rotation Animation

Animates an entity's rotation in degrees.

```jes
rotate "logo" {
  deg: 360
  dur: 600
  easing: ease_in_out_cubic
}
```

| Property | Type | Description |
|----------|------|-------------|
| `deg` | number | Target rotation in degrees |
| `dur` | number | Duration in milliseconds |
| `easing` | string | Easing curve name |
| `interp` | string | Interpolation mode (see [Interpolation Modes](#interpolation-modes)) |

### `scale` — Scale Animation

Animates an entity's X and/or Y scale factors.

```jes
scale "button" {
  sx: 1.15
  sy: 1.15
  dur: 250
  easing: ease_in_out_quad
}
```

| Property | Type | Description |
|----------|------|-------------|
| `sx` | number | Target horizontal scale (1.0 = normal) |
| `sy` | number | Target vertical scale (1.0 = normal) |
| `dur` | number | Duration in milliseconds |
| `easing` | string | Easing curve name |
| `interp` | string | Interpolation mode (see [Interpolation Modes](#interpolation-modes)) |

### `mirror` — Horizontal Flip

Turns an entity around like a card.

```jes
mirror "hero" {
  mirrorX: 1
  dur: 420
  easing: ease_in_out_cubic
}
```

| Property | Type | Description |
|----------|------|-------------|
| `mirrorX` | number | `0` = normal, `1` = mirrored |
| `dur` | number | Duration in milliseconds |
| `easing` | string | Easing curve name |
| `interp` | string | Interpolation mode (see [Interpolation Modes](#interpolation-modes)) |

### `brightness` — Brightness Animation

Makes an entity darker or brighter. `exposure` is another name for it.

```jes
brightness "hero" {
  value: 0.6
  dur: 300
}
```

| Property | Type | Description |
|----------|------|-------------|
| `value` | number | `0` = black, `1` = normal, above `1` = brighter |
| `dur` | number | Duration in milliseconds |
| `easing` | string | Easing curve name |
| `interp` | string | Interpolation mode (see [Interpolation Modes](#interpolation-modes)) |

### `fade` — Opacity Animation

Animates an entity's alpha (transparency).

```jes
fade "ghost" {
  alpha: 0
  dur: 500
  easing: ease_in_quad
}
```

| Property | Type | Description |
|----------|------|-------------|
| `alpha` | number | Target opacity (0 = invisible, 1 = opaque) |
| `dur` | number | Duration in milliseconds |
| `easing` | string | Easing curve name |
| `interp` | string | Interpolation mode (see [Interpolation Modes](#interpolation-modes)) |

### `pivot` — Origin Point Animation

Animates an entity's pivot (origin) point. The pivot controls the center of rotation and scale.

```jes
pivot "spinner" {
  ox: 0.5
  oy: 0.5
  dur: 200
}
```

| Property | Type | Description |
|----------|------|-------------|
| `ox` | number | Horizontal origin (0 = left edge, 1 = right edge) |
| `oy` | number | Vertical origin (0 = top edge, 1 = bottom edge) |
| `dur` | number | Duration in milliseconds |
| `easing` | string | Easing curve name |
| `interp` | string | Interpolation mode (see [Interpolation Modes](#interpolation-modes)) |

### `depth` — Z-Order Animation

Animates an entity's rendering depth (layer order).

```jes
depth "overlay" {
  z: 20
  dur: 0
}
```

| Property | Type | Description |
|----------|------|-------------|
| `z` | number | Target Z depth (higher values render on top) |
| `dur` | number | Duration in milliseconds (usually `0` for instant layer changes) |
| `easing` | string | Easing curve name |
| `interp` | string | Interpolation mode (see [Interpolation Modes](#interpolation-modes)) |

### `visible` — Visibility Toggle

Sets an entity's visibility state as a binary flag. This is an **instant** action — it has no duration or easing.

```jes
visible "hint_arrow" {
  value: 0
}
```

| Property | Type | Description |
|----------|------|-------------|
| `value` | boolean/number | `true`/`1` = visible, `false`/`0` = hidden |

Use `fade` for a gradual change. The `visible` key is accepted instead of `value`.

### `cameraMove` — Camera Pan

The desktop runtime applies camera tracks to a JES scene. A VNS story has no active camera.
Puppeteer can preview and export the keys, but they have no effect during ordinary story playback.
To bring a character closer in VNS, animate its scale.

Animates the scene camera position. No target entity name is specified.

```jes
cameraMove {
  x: 200
  y: 100
  dur: 800
  easing: ease_in_out_quad
}
```

| Property | Type | Description |
|----------|------|-------------|
| `x` | number | Target camera X position |
| `y` | number | Target camera Y position |
| `dur` | number | Duration in milliseconds |
| `easing` | string | Easing curve name |
| `interp` | string | Interpolation mode (see [Interpolation Modes](#interpolation-modes)) |

### `cameraZoom` — Camera Zoom

Animates the scene camera zoom level. No target entity name is specified.

```jes
cameraZoom {
  zoom: 1.5
  dur: 600
  easing: ease_out_quad
}
```

| Property | Type | Description |
|----------|------|-------------|
| `zoom` | number | Target zoom level (1.0 = normal, >1 = closer) |
| `dur` | number | Duration in milliseconds |
| `easing` | string | Easing curve name |
| `interp` | string | Interpolation mode (see [Interpolation Modes](#interpolation-modes)) |

### `playAudio` — Audio Cue

Triggers an audio event at a specific point in the timeline.

```jes
playAudio "assets/audio/sfx/whoosh.wav" {
  volume: 0.8
  loop: false
  bgm: false
}
```

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `volume` | number | 1.0 | Playback volume (0–1) |
| `loop` | boolean | `bgm` value | Whether to loop playback |
| `bgm` | boolean | false | Whether this is background music |
| `channel` | string | auto | Audio channel: `"sound"`, `"music"`, or `"voice"` (auto-detected from `bgm` if omitted) |
| `fadein` | number | 0 | Fade-in duration in milliseconds (aliases: `fadein_ms`, `fade_in`) |

Audio actions have no `dur` or `easing` — they fire instantly at their timestamp. Puppeteer's exporter writes `volume`, `loop`, and `bgm`. It adds `channel` for voice and other channels that `bgm` cannot express, and `fadein` when the cue fades in.

### `event` — Event Cue

Fires an instant event cue at the current timeline position. Events carry a type string and an arbitrary key-value payload, delivered to `SceneAccessor.onEventCue(type, payload)`.

```jes
event "expression" {
  target: "hero"
  value: "angry"
}
```

| Property | Type | Description |
|----------|------|-------------|
| (any key) | string | Arbitrary payload entries — all values are strings |

Event actions have no `dur` or `easing` — they fire instantly at their timestamp, like `playAudio`. The Puppeteer editor emits these from `EditorEventCue` entries. At runtime they are delivered through `SceneAccessor.onEventCue(...)`, and the default runtime interop maps built-in cue types onto JES scene sprites or VN scene character/background state.

Cues that change the stage have short forms: `expression "hero" { value: "angry" }`, `show "hero" { ... }`, `hide "hero" { }`,
`replace "hero" { ... }` and `scene { ... }`. Puppeteer writes these if the cue has a target.

### Supported Built-In Event Cue Payloads

Puppeteer recognizes several event types specially when exporting and previewing:

| Event Type | Typical Payload Keys | Meaning |
|------------|----------------------|---------|
| `expression` | `target`, `value` or `expression`, optional `path`, optional `position` | Swap a sprite/character expression immediately |
| `show` | `target`, optional `expression`, optional `path`, optional `position` | Show an entity or VN character instantly |
| `hide` | `target` | Hide an entity or VN character instantly |
| `replace` | `target`, `expression` or `value`, optional `path` | Replace the current sprite/image mid-sequence |
| `scene` | optional `target`, `id` or `value`, optional `path` | Change the current background/cutaway state |
| any other type | arbitrary keys | Delivered through `SceneAccessor.onEventCue(type, payload)` unchanged |

On the runtime side:

- JES scene playback uses `path` to change the image of the sprite named as the target
- VN playback uses `target`, `expression`/`value`, `position`, and `id`, and ignores `path`
- unknown event types are still emitted and delivered, but only do something if the active `SceneAccessor` interprets them

---

## Control Statements

### `wait` — Time Gap

Moves the time on. In a story, this is the only statement that does. The export also writes a `wait` at the end if the timeline goes on after its last action starts.

```jes
timeline {
  move "hero" { x: 100 dur: 300 }
  wait 500
  fade "hero" { alpha: 0 dur: 200 }
}
```

The value is in milliseconds. Here the fade starts at 500 ms, 200 ms after the movement has ended.

### `parallel` — Simultaneous Actions

When multiple actions start at the same time, they are wrapped in a `parallel` block:

```jes
timeline {
  parallel {
    move "hero" { x: 500 y: 300 dur: 400 easing: ease_out_cubic }
    fade "hero" { alpha: 1 dur: 200 easing: ease_out_quad }
  }
}
```

All actions inside `parallel` begin at the same time. In a story they would do so without it, but a JES scene needs it.

### `[group]` and `[character]` — Structure of Groups

Applied and registered code can have lines such as `[group hero_head]`, `[character hero_eyes]` and their closing forms around actions.
They show which group an action belongs to and don't change the playback. Turn them off with **Export Nested Groups** in the **Scene** tab.

---

## Easing Reference

All runtime easing values plus custom and parameterized curve functions:

| Easing Name | DSL Value | Description |
|-------------|-----------|-------------|
| Linear | `linear` | Constant speed (default, omitted in output) |
| Quad In | `ease_in_quad` | Accelerating (t²) |
| Quad Out | `ease_out_quad` | Decelerating |
| Quad In-Out | `ease_in_out_quad` | Smooth start and end |
| Cubic In | `ease_in_cubic` | Stronger acceleration (t³) |
| Cubic Out | `ease_out_cubic` | Stronger deceleration |
| Cubic In-Out | `ease_in_out_cubic` | Smooth cubic |
| Quart In | `ease_in_quart` | Very strong acceleration (t⁴) |
| Quart Out | `ease_out_quart` | Very strong deceleration |
| Quart In-Out | `ease_in_out_quart` | Smooth quartic |
| Quint In | `ease_in_quint` | Extreme acceleration (t⁵) |
| Quint Out | `ease_out_quint` | Extreme deceleration |
| Quint In-Out | `ease_in_out_quint` | Smooth quintic |
| Circ In | `ease_in_circ` | Follows a quarter circle, slow start |
| Circ Out | `ease_out_circ` | Follows a quarter circle, slow end |
| Circ In-Out | `ease_in_out_circ` | Smooth circular |
| Expo In | `ease_in_expo` | Exponential acceleration |
| Expo Out | `ease_out_expo` | Exponential deceleration |
| Expo In-Out | `ease_in_out_expo` | Smooth exponential |
| Sine In | `ease_in_sine` | Gentle sinusoidal acceleration |
| Sine Out | `ease_out_sine` | Gentle sinusoidal deceleration |
| Sine In-Out | `ease_in_out_sine` | Smooth sinusoidal |
| Elastic In | `ease_in_elastic` | Spring-like overshoot on entry |
| Elastic Out | `ease_out_elastic` | Spring-like overshoot on exit |
| Elastic In-Out | `ease_in_out_elastic` | Symmetric elastic |
| Back In | `ease_in_back` | Slight pullback before acceleration |
| Back Out | `ease_out_back` | Slight overshoot after deceleration |
| Back In-Out | `ease_in_out_back` | Symmetric back |
| Bounce In | `ease_in_bounce` | Bouncing on entry |
| Bounce Out | `ease_out_bounce` | Bouncing on exit |
| Bounce In-Out | `ease_in_out_bounce` | Symmetric bounce |
| Spring | `spring(stiffness, damping, mass, velocity)` | Physical spring with overshoot/settle |
| Damped Spring | `damped_spring(frequency, damping_ratio, response, velocity)` | Motion-design spring tuning with response scaling |
| Hero Pop | `hero_pop` | Named energetic pop preset |
| UI Soft In | `ui_soft_in` | Named gentle UI preset |
| Camera Glide | `camera_glide` | Named camera settle preset |
| Custom | `cubic_bezier(cx1, cy1, cx2, cy2)` | CSS-style cubic Bézier |
| Curve | `curve(x1, y1, x2, y2, ...)` | Curve through any number of handles, in pairs of x and y |

### Custom Cubic Bézier

```jes
move "hero" {
  x: 500
  dur: 400
  easing: cubic_bezier(0.25, 0.10, 0.25, 1.00)
}
```

The four parameters define the control points of a cubic Bézier curve from (0,0) to (1,1), matching the CSS `cubic-bezier()` function.

### Spring Functions

```jes
move "hero" {
  x: 500
  dur: 420
  easing: spring(220, 24, 1.0, 0)
}

cameraMove {
  x: 140
  y: -20
  dur: 800
  easing: damped_spring(1.25, 1.10, 0.92, 0)
}
```

`spring(...)` uses physical parameters: `stiffness`, `damping`, `mass`, `velocity`.

`damped_spring(...)` uses motion-oriented parameters: `frequency`, `damping_ratio`, `response`, `velocity`.

Named reusable curves are exported as bare tokens:

```jes
scale "hero" {
  x: 1.08
  y: 1.08
  dur: 220
  easing: hero_pop
}
```

### Easing Omission Rule

`linear` easing is the default and is **not** written to the output. Only non-linear easing values appear in exported code.

---

## Interpolation Modes

All timed actions support an optional `interp` key that controls how the value transitions between keyframes:

| Mode | DSL Value | Description |
|------|-----------|-------------|
| Tween | `tween` | Smooth interpolation using the easing curve (default, omitted in output) |
| Hold | `hold` | Keeps the old value until the end of the duration, then changes |
| Step | `step` | Changes at the beginning of the duration |

`step_end`, `step_hold` and `constant` mean the same as `hold`. `step_start`, `instant` and `jump` mean the same as `step`.

### Interpolation Omission Rule

`tween` interpolation is the default and is **not** written to the output. Only non-default interpolation values appear in exported code:

```jes
move "hero" {
  x: 400
  dur: 300
  interp: hold
}
```

With `hold` and `step`, the easing has no effect.

---

## Export Modes

| Mode | Where Puppeteer uses it | Method of `CodeExporter` |
|---|---|---|
| Standard | Code panel, **Copy Exported Code** | `export(project)` |
| Editable | **Apply to Script**, **Copy Editable Timeline Block** | `exportEditableInline(project, nested)` |
| Named | **Save & Register**, **Export Reusable Timeline File…** | `exportNamed(project, name, nested, blocking)` |
| Compact | Code panel with **Compact Code Preview** | `exportCompact(project)` |

`exportIncremental(project)` and `exportAudioCues(project)` exist for Java code. The window doesn't use them.

### Standard Export

Only the timeline, without comments. Puppeteer can read it again, but groups and anchors are lost.

### Editable and Named Export

Both add comments with the scene, stage, groups, keyframes, constraints, anchors and eye-focus rigs. The editable form has them inside the block, so
that they stay with it in a script. The named form is a complete file. The comments contain URL-encoded `key=value` pairs.

### How movements are written

- **Groups, constraints and orbit anchors** are calculated into the entities they move. Where one easing can't describe the
  combined movement, it is divided into short linear actions.
- **X and Y**, and both axes of scale and pivot, share an action if their times and easings match. Otherwise each axis gets its own.
- **Position and pivot:** in Puppeteer a keyed position is that of the pivot. In a story, `move` shifts the picture and `pivot` only sets the
  point it turns around. If a track has keyframes for both, the export converts the positions, and Puppeteer converts them back.
- **Starting pivots** are written for layers that are scaled, mirrored or turned, so that a story uses the same point as the preview.
- **An entity that turns around an anchor** inside its picture gets `pivot` and `rotate`. If the anchor is outside, it gets its path as
  `move`.

### Incremental Export

Writes only actions whose values differ from the scene at the start.

### Audio-Only Export

A readable list of the audio cues. It isn't timeline code:

```text
at 0ms: play music "assets/audio/bgm/theme.ogg" volume 0.8
at 1500ms: play sound "assets/audio/sfx/impact.wav"
```

### Compact Export

One line for each action:

```jes
timeline {
  move "hero" { x:-150 y:350 dur:0 }
  fade "hero" { alpha:0 dur:0 }
  wait 100
  move "hero" { x:400 y:350 dur:600 easing:ease_out_cubic }
  fade "hero" { alpha:1 dur:400 easing:ease_out_quad }
}
```

It has no `parallel` blocks, so use it for stories and not in JES scenes.

---

## Generic `property` Actions

Properties without an action of their own use `property`:

```jes
property "hero" {
  key: "matrix.mxy"
  value: 0.25
  dur: 300
  easing: ease_in_out_quad
}
```

```jes
property {
  key: "dof.strength"
  value: 6
  dur: 400
}
```

| Property | Type | Description |
|----------|------|-------------|
| `key` | string | Registry key or freeform custom numeric channel name |
| `value` | number | Target numeric value |
| `dur` | number | Duration in milliseconds |
| `easing` | string | Easing curve name |
| `interp` | string | Interpolation mode (see [Interpolation Modes](#interpolation-modes)) |

Without a target, `property` changes the camera. Puppeteer uses this action for:

- matrix channels such as `matrix.mxx` / `matrix.tx`
- entity blur via `effect.blur`
- color matrix channels `color.m00` through `color.m34`
- camera DOF channels `dof.focus`, `dof.strength`, `dof.maxBlur`
- arbitrary registered or freeform numeric channels

Brightness has its own action, `brightness`.

---

## Property Code Mapping

The exporter maps Puppeteer's `PropertyType` enum to JES action types and property keys:

| PropertyType | Action | Key | Default |
|-------------|--------|-----|---------|
| `X` | `move` | `x` | 0 |
| `Y` | `move` | `y` | 0 |
| `PIVOT_X` | `pivot` | `ox` | 0.5 |
| `PIVOT_Y` | `pivot` | `oy` | 0.5 |
| `ROTATION` | `rotate` | `deg` | 0 |
| `SCALE_X` | `scale` | `sx` | 1.0 |
| `SCALE_Y` | `scale` | `sy` | 1.0 |
| `MIRROR_X` | `mirror` | `mirrorX` | 0 |
| `ALPHA` | `fade` | `alpha` | 1.0 |
| `Z` | `depth` | `z` | 0 |
| `VISIBILITY` | `visible` | `value` | 1.0 |
| `MATRIX_MXX` | `property` | `matrix.mxx` | 1.0 |
| `MATRIX_MXY` | `property` | `matrix.mxy` | 0 |
| `MATRIX_MYX` | `property` | `matrix.myx` | 0 |
| `MATRIX_MYY` | `property` | `matrix.myy` | 1.0 |
| `MATRIX_TX` | `property` | `matrix.tx` | 0 |
| `MATRIX_TY` | `property` | `matrix.ty` | 0 |
| `BLUR` | `property` | `effect.blur` | 0 |
| `BRIGHTNESS` | `brightness` | `value` | 1.0 |
| `CAMERA_X` | `cameraMove` | `x` | 0 |
| `CAMERA_Y` | `cameraMove` | `y` | 0 |
| `CAMERA_ZOOM` | `cameraZoom` | `zoom` | 1.0 |
| `CAMERA_DOF_FOCUS` | `property` | `dof.focus` | 0 |
| `CAMERA_DOF_STRENGTH` | `property` | `dof.strength` | 0 |
| `CAMERA_DOF_MAX_BLUR` | `property` | `dof.maxBlur` | 0 |

The full color matrix and any custom numeric channels are exported as `property` actions keyed by their string property names rather than by `PropertyType` enum constants.

---

## Using Exported Code

### In VNS Scripts — Registry

Play a file from `scripts/timelines/` by its name. The story goes on at once, unless you add `wait`:

```vns
[call jes_timeline hero_entrance]
hero: I'm already talking while I arrive.

[call jes_timeline hero_exit wait]
narrator: And gone.
```

### In VNS Scripts — Inline

Write the code directly into the script. The story waits for the end, unless you write `async` before the brace:

```vns
timeline {
  parallel {
    move "hero" {
      x: 500
      dur: 400
      easing: ease_out_cubic
    }
    fade "hero" {
      alpha: 1
      dur: 200
    }
  }
}
hero: I'm here!

timeline async {
  move "hero" { x: 0 dur: 400 }
}
hero: And now I'm walking back.
```

See [VNS Interop](../../scripting/vns/integration/vns-interop.md) for more options.

### In JES Scene Files

Place the timeline inside `scene` after declaring its targets. The scene parser expects the opening brace immediately after `timeline`. The name of a registered file is for playback from VNS. Use `//` for comments inside a JES scene and expand Puppeteer motifs before moving the actions across.

In this scene the move runs for 500 ms. After another 200 ms the scale and fade start together.

```jes
scene "CutsceneIntro" {
  entity "hero" {
    component Sprite2D {
      image: "sprites/hero.png"
      x: 200
      y: 400
      w: 128
      h: 256
      alpha: 0.5
    }
  }

  timeline {
    move "hero" {
      x: 640
      dur: 500
      easing: ease_out_cubic
    }
    wait 200
    parallel {
      scale "hero" {
        sx: 1.1
        sy: 1.1
        dur: 300
        easing: ease_in_out_quad
      }
      fade "hero" {
        alpha: 1
        dur: 300
      }
    }
  }
}
```

---

## Runtime Execution

Stories turn the code into `TimelineData` and play it with a `TimelineRunner`. See
[Puppeteer Overview](puppeteer.md#timelinerunner-execution-model) for what happens on each frame, and
[Timeline Animation (Core)](../../scripting/timeline/animation/timeline-animation.md) for the classes.

---

## Complete Examples

### Character Entrance with Sound

```jes
// Timeline: hero_dramatic_entrance
// Usage in VNS: @external jes_timeline hero_dramatic_entrance

timeline {
  parallel {
    move "hero" {
      x: 0
      dur: 600
      easing: ease_out_cubic
    }
    fade "hero" {
      alpha: 1
      dur: 400
      easing: ease_out_quad
    }
  }
  playAudio "assets/audio/sfx/whoosh.wav" {
    volume: 0.8
    loop: false
    bgm: false
  }
  wait 200
  scale "hero" {
    sx: 1.05
    sy: 1.05
    dur: 150
    easing: ease_out_quad
  }
  wait 150
  scale "hero" {
    sx: 1
    sy: 1
    dur: 150
    easing: ease_in_quad
  }
}
```

### Camera Zoom with BGM

```jes
timeline {
  playAudio "assets/audio/bgm/dramatic.ogg" {
    volume: 0.7
    loop: true
    bgm: true
  }
  parallel {
    cameraMove {
      x: 400
      y: 300
      dur: 1000
      easing: ease_in_out_quad
    }
    cameraZoom {
      zoom: 1.5
      dur: 1000
      easing: ease_in_out_quad
    }
  }
}
```

### Multi-Entity Choreography

```jes
timeline {
  parallel {
    move "hero" {
      x: 400
      dur: 500
      easing: ease_out_cubic
    }
    move "villain" {
      x: 880
      dur: 500
      easing: ease_out_cubic
    }
  }
  wait 300
  parallel {
    rotate "hero" {
      deg: -15
      dur: 200
      easing: ease_in_out_quad
    }
    rotate "villain" {
      deg: 15
      dur: 200
      easing: ease_in_out_quad
    }
  }
  wait 100
  parallel {
    rotate "hero" {
      deg: 0
      dur: 200
      easing: ease_out_back
    }
    rotate "villain" {
      deg: 0
      dur: 200
      easing: ease_out_back
    }
  }
}
```

---

## Number Formatting

The exporter formats numbers as:
- Integers when the value has no fractional part: `500`, `0`, `360`
- Up to six decimal places otherwise, without zeros at the end: `320.5`, `1.15`, `0.333333`

---

## Related Docs

- [Puppeteer Editor Guide](puppeteer-editor-guide.md)
- [Puppeteer Architecture](puppeteer.md)
- [Hand-Coding Timelines](../../scripting/timeline/animation/timeline-hand-coding.md) — write animations by hand with 18 examples, time cursor model, and reusable templates
- [Timeline Animation (Core)](../../scripting/timeline/animation/timeline-animation.md)
- [JES Timeline Actions](../../scripting/jes/timeline/jes-timeline.md)
- [VNS Interop](../../scripting/vns/integration/vns-interop.md)
