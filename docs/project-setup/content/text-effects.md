# Text Effects

JVN supports inline text markup inside dialogue strings.

Parser: `modules/core/src/main/java/com/jvn/core/vn/text/TextParser.java`  
Renderer: `modules/fx/src/main/java/com/jvn/fx/vn/VnStyledText.java`

## Syntax

Markup format:

```text
{tag}text{/tag}
{tag=value}text{/tag}
```

Example:

```text
Narrator: {color=#4a9eff}{wave}Welcome{/wave}{/color}
```

## Supported Tags

### Complete Tag Reference

| Tag | Closing | Value | Description |
|-----|---------|-------|-------------|
| `{shake}` | `{/shake}` | — | Text shakes/vibrates with random offsets each frame |
| `{wave}` | `{/wave}` | — | Text moves in a sine wave pattern |
| `{bounce}` | `{/bounce}` | — | Text bounces up and down |
| `{rainbow}` | `{/rainbow}` | — | Text cycles through rainbow colors |
| `{b}` | `{/b}` | — | Bold text (rendered thicker) |
| `{bold}` | `{/bold}` | — | Alias for `{b}` |
| `{i}` | `{/i}` | — | Italic text (rendered slanted) |
| `{italic}` | `{/italic}` | — | Alias for `{i}` |
| `{color=V}` | `{/color}` | `#RRGGBB` | Colored text |
| `{speed=V}` | `{/speed}` | float | Speed multiplier (0.5 = half speed, 2.0 = double) |
| `{delay=V}` | none | int (ms) | Pause before the next text span |
| `{w}` / `{wait}` | none | optional seconds | Pause reveal until input, or for the given duration |
| `{nw}` / `{nowait}` | none | optional seconds | Advance automatically without final input, optionally after the given duration |

`{w=250ms}`, `{w=0.25s}` and `{w=0.25}` give the same pause. The `delay` tag
takes a whole number of milliseconds, for example `{delay=250}`. Unknown tags
with letter-only names disappear from the displayed text.

`{ruby=reading}word{/ruby}` stores an annotation in `TextSpan`. The current
JavaFX text renderer draws the base word only. Keep essential information
in the dialogue.

### Reserved Effects (Enum Only)

The `TextEffect` enum also defines `FADE_IN` and `TYPEWRITER`, but these currently have **no parser tag mappings**. They exist for programmatic use or future extension.

## Parser Model

### TextSpan

Each parsed segment becomes a `TextSpan` with:

| Field | Type | Default | Description |
|-------|------|---------|-------------|
| `text` | `String` | — | The text content |
| `effect` | `TextEffect` | `NONE` | Active animation/style effect |
| `colorHex` | `String` | `null` | Color override (e.g., `#FF0000`) |
| `speedMultiplier` | `float` | `1.0` | Text reveal speed multiplier |
| `delayMs` | `int` | `0` | Pause before this span (ms) |
| `rubyText` | `String` | `null` | Optional reading available to a custom renderer |

Helper methods: `hasRubyText()`, `hasEffect()`, `hasColor()`, `hasSpeedChange()`, `hasDelay()`, `length()`.

### Reveal System

`TextParser.revealTiming(text)` returns the timing for each visible character.
For example, with 40 ms per character, the first letter below takes 270 ms
and the second takes 20 ms.

```java
var timing = TextParser.revealTiming("{delay=250}{speed=2}Go{/speed}");
double first = timing.millisBefore(0, 40);
double second = timing.millisBefore(1, 40);
```

Use `TextParser.controlTags(text)` for the positions and durations of `w` and `nw`.

## Important Behavior Notes

TextParser is lightweight and **state-based** (not stack-based):

- **One active effect** at a time — opening `{shake}` replaces any current effect. Closing it resets to `NONE`.
- **Color is tracked separately** from effects — `{color}` + `{shake}` works correctly (color and animation are independent channels).
- **Speed is tracked separately** — `{speed}` doesn't interact with effect state.
- **Delay is consumed once** — `{delay=500}` attaches to the next text span, then resets to 0.
- **Wait/nowait positions are measured in visible characters** — markup does not count toward reveal progress.
- Tags are **case-insensitive** (`{Shake}` works the same as `{shake}`).

### Nesting Rules

```text
✅ {color=#FF0000}{shake}scary text{/shake}{/color}   — color + animation
✅ {speed=0.5}{wave}slow wave{/wave}{/speed}           — speed + animation
❌ {shake}{wave}text{/wave}{/shake}                     — second animation replaces first
```

## Color Format

Supported format: `#RRGGBB` (hex)

If color parsing fails, the renderer falls back to the default dialogue text color.

## Usage in VNS

```vns
@label start
Narrator: {delay=250}The room went silent.
Hero: {shake}Did you hear that?{/shake}
Guide: {color=#4a9eff}Stay calm.{/color}
Narrator: {wave}A strange wind passed by.{/wave}
Narrator: Wait here.{w} Now go.
Narrator: This line advances by itself.{nw=1.0}
[end]
```

## Performance Characteristics

- Effects are rendered per visible character.
- `shake` includes randomized offsets each frame.
- Long fully-animated lines are more expensive than plain text.

## Working with History/Plain Text

When you need unstyled text:

```java
String plain = TextParser.stripTags(styledText);
int len = TextParser.plainLength(styledText);
```

## Extending the System

To add a new text effect:

1. Extend `TextEffect` enum.
2. Parse tag in `TextParser.parse`.
3. Add visual behavior in `VnStyledText`, including the animated glyph check for moving effects.
4. Document the new tag here and in VNS scripting docs.
