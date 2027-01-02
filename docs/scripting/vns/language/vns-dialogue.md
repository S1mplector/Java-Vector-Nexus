# VNS Dialogue & Text

How to write dialogue, style and time its text, and control how it appears.

---

## Dialogue Forms

VNS supports two dialogue syntaxes. Both resolve display names through `@character` declarations.

### Colon Form

The most common form. Speaker ID followed by a colon and text.

```text
Speaker: text goes here
```

**Examples:**

```vns
narrator: The room was dark and cold.
hero: I need to find the key.
guard: Halt! Who goes there?
```

If `hero` has a `@character hero "Aria"` declaration before this line, the player sees **"Aria"** as the speaker name.

Every dialogue line needs a speaker. A line without a colon, quotes or brackets is a syntax error. The speaker may contain spaces, and the text may contain more colons: only the first one ends the speaker.

### Quoted Form

Speaker ID followed by quoted text. Supports escape sequences.

```text
speaker "quoted text with escapes"
```

**Examples:**

```vns
narrator "The door creaked open slowly."
hero "I said, \"stop right there!\""
guard "This is a line with a\nnewline."
```

Escape sequences:
- `\"` — literal quote
- `\\` — literal backslash
- `\n` — line break
- `\t` — tab

### When to Use Which

- **Colon form** — everyday dialogue, simpler to read and write.
- **Quoted form** — when you need a line break. The speaker ID can't contain spaces here.

```vns
# Colon form works fine here
hero: Let's go!

# Two lines in one dialogue box
narrator "The sign read:\n\"No Entry\""
```

## Dialogue Window Fade Timing

The JavaFX renderer fades the dialogue presentation in when a dialogue node
becomes visible and out when script execution leaves dialogue or hides the UI.
The default duration is `500` milliseconds. A scene can tune the duration
through the runtime variable `ui.dialogueFadeMs`:

```vns
@label start
[set ui.dialogueFadeMs 200]
[mode dialogue nvl]
narrator: This NVL panel appears quickly.

[set ui.dialogueFadeMs 3000]
[mode dialogue standard]
[wait 3000]

[set ui.dialogueFadeMs 500]
hero: The normal dialogue timing is restored.
```

Values are clamped to `0`–`10000`; `0` makes visibility changes immediate.
When a menu pauses the VN, elapsed pause time is excluded from an active
dialogue fade.

---

## Text Effects (Inline Markup)

VNS supports inline markup tags inside dialogue text for animation and styling.

Parser: `modules/core/src/main/java/com/jvn/core/vn/text/TextParser.java`
Renderer: `modules/fx/src/main/java/com/jvn/fx/vn/VnStyledText.java`

### Tag Syntax

```text
{tag}affected text{/tag}
{tag=value}affected text{/tag}
```

Everything that looks like a tag is removed from the text, even if its name is misspelled. A tag with a value that can't be read is ignored.

### Animation Tags

These animate individual characters in the dialogue text.

**`{shake}`** — jittery random offset per character, per frame.

```vns
hero: {shake}What was that sound?!{/shake}
```

**`{wave}`** — sinusoidal vertical motion.

```vns
narrator: {wave}A strange melody filled the air.{/wave}
```

**`{bounce}`** — characters bounce up and down in sequence.

```vns
hero: {bounce}We did it!{/bounce}
```

**`{rainbow}`** — cycles hue across characters.

```vns
narrator: {rainbow}The crystal shimmered with every color imaginable.{/rainbow}
```

### Style Tags

**`{b}` / `{bold}`** — bold text.

```vns
narrator: The word {b}DANGER{/b} was carved into the wall.
```

**`{i}` / `{italic}`** — italic text.

```vns
narrator: She whispered, {i}follow me{/i}.
```

**`{ruby=<text>}`** — small text above the characters, such as furigana.

```vns
narrator: The sign says {ruby=とうきょう}東京{/ruby}.
```

**`{color=#RRGGBB}`** — colored text span.

```vns
hero: The gem glowed {color=#4a9eff}bright blue{/color}.
narrator: {color=#ff4444}WARNING:{/color} Do not proceed.
guide: Status: {color=#44ff44}ONLINE{/color}
```

### Timing Tags

**`{speed=<multiplier>}`** — changes text reveal speed for the enclosed span.

```vns
narrator: He spoke {speed=0.3}very... slowly...{/speed} then suddenly {speed=3}rushed through the rest!{/speed}
```

- `speed=0.5` — half speed (slower reveal)
- `speed=2.0` — double speed (faster reveal)
- A value that is not above zero is ignored

**`{delay=<ms>}`** — inserts a pause before the next character. It also applies when the player shows text instantly, but not after a click reveals the whole line.

```vns
narrator: {delay=500}The door opened.
narrator: Three... {delay=300}two... {delay=300}one...
```

**`{w}` / `{wait}`** — pauses reveal at that point until the player advances.

```vns
narrator: The lock clicked.{w} The door opened.
```

**`{w=<seconds>}` / `{wait=<seconds>}`** — pauses reveal for a timed duration, using Ren'Py-style seconds. `ms` and `s` suffixes are also accepted.

```vns
narrator: Three...{w=0.5} two...{w=500ms} one.
```

**`{nw}` / `{nowait}`** — advances automatically when the tag is reached, without waiting for final input.

```vns
narrator: This message closes as soon as it finishes.{nw}
```

**`{nw=<seconds>}` / `{nowait=<seconds>}`** — advances automatically after the timed duration.

```vns
narrator: This message remains briefly, then continues.{nw=1.0}
```

### Combining Tags

Color, speed and ruby text can be combined with one effect:

```vns
narrator: {color=#ff0000}{shake}DANGER! SYSTEM OVERLOAD!{/shake}{/color}
narrator: {color=#4a9eff}{wave}The ocean whispered its secrets.{/wave}{/color}
narrator: {b}{color=#ffd700}ACHIEVEMENT UNLOCKED{/color}{/b}
```

Only one of `shake`, `wave`, `bounce`, `rainbow`, `b` and `i` is active at a time. In `{b}{shake}text`, the text shakes but isn't bold, and the next closing tag of any of these ends the effect.

### Full Scene Example with Text Effects

```vns
@scenario effects_demo
@character narrator "Narrator"
@character hero "Aria"
@character villain "Shadow King"

@label start

narrator: {delay=500}The throne room fell silent.

[screen shake 4 300]
villain: {shake}You dare challenge ME?{/shake}

hero: {b}I'm not afraid of you.{/b}

narrator: {wave}A warm light surrounded Aria.{/wave}

hero: {color=#ffd700}{bounce}For everyone who believed in me!{/bounce}{/color}

[screen flash 0.8 200 1 1 0.8]
narrator: {rainbow}The darkness shattered into a thousand colors.{/rainbow}

narrator: {speed=0.4}And then...{/speed} {delay=800}peace.

[end]
```

---

## Variable Interpolation in Dialogue

`${variableName}` shows the value of a variable in dialogue, choice text, and HUD messages.

```vns
[set player_name "Alice"]
[set score 42]
[set coins 150]

narrator: Welcome back, ${player_name}! You have ${coins} gold coins.
[hud Score: ${score}]
```

A variable that isn't set shows nothing. For plurals, text that depends on a value, and number formats, see [Text Formatting & ICU](vns-text-formatting.md).

### Difference from `@define`

| Feature | `@define` | `${var}` |
|---------|-----------|----------|
| When | Parse time | Runtime |
| Source | Macro table | Variable map |
| Dynamic | No (baked) | Yes (live) |
| Use for | Build constants, asset paths | Player name, scores, flags |

---

## Text Reveal (Typewriter Effect)

Dialogue text appears character by character.

### Speed Control

The player's text speed is the time per character in milliseconds: `30` by default, `0` for instant text and `200` at most. A script can change this setting, which then stays changed:

```vns
[textspeed 20]
narrator: This text appears quickly.

[textspeed 60]
narrator: This text appears slowly.
```

### Player Interaction

- **Click while text appears** — shows the rest of the line, or up to the next `{w}` tag. The next click goes on. Players can turn this off in the settings; then the first click goes on.
- **Space or Enter** — goes on at once, even while text appears.
- At a `{w}` tag, both continue the line.

### Skip and Auto Modes

```vns
# fast-forward through lines that were read before
[skip on]
[skip off]
# go on without input, 2 seconds after each line
[auto on]
[autodelay 2000]
```

See [Settings & Player Modes](../runtime/vns-settings-modes.md).

### NVL And Speech Bubbles

```vns
[mode nvl on]
narrator: This line and the ones after it fill the screen like a page.
[mode nvl off]

[mode bubble on]
[char hero bubble right]
hero: This appears in a speech bubble.
[mode dialogue standard]
```

`[char <id> bubble left|center|right|auto]` chooses the side of the bubble, and `[char <id> bubble_offset <x> <y>]` moves it. The [dialogue layout](../../ui/layout/components/dialogue-layout.md) controls how each mode looks.

---

## History / Backlog

All dialogue lines are recorded in the history for player review.

```vns
[history show]
[history hide]
[history toggle]
# scroll 5 lines towards older text
[history scroll 5]
# scroll back to the latest line; no entries are deleted
[history clear]
```

The history shows lines with their variables filled in and without text tags.

---

## HUD Messages

Short temporary messages shown on-screen (save confirmations, tips, etc.).

```vns
[hud Saved successfully!]
[hud Chapter 2 — The Forest]
[hud Score: ${score}]
```

HUD messages support `${var}` and disappear after 2 seconds.

---

## Performance Notes

`shake`, `wave`, `bounce` and `rainbow` draw each character separately in every frame, so they cost more than plain text. Use them for words and short lines.

---

## Related Docs

- [VNS Overview](../overview/vns-scripting.md)
- [Text Formatting & ICU](vns-text-formatting.md) — advanced interpolation
- [Variables & Conditions](vns-variables.md) — variable system
- [Commands Reference](vns-commands.md) — `[textspeed]`, `[hud]`, `[history]`
