# VNS By Example — Character Motion

Go beyond static `[show]`/`[hide]` with smooth character slides, global position mode, easing curves, custom positions, and advanced choreography.

**Difficulty:** Intermediate
**Time:** 20 minutes
**Concepts:** `[move]`, `[char global]`, easing curves, `@position`, inline `at x,y`, layer order, `[char]` subcommands

---

## The Script

```vns
@scenario choreography
@character narrator ""
@character hero "Yuki"
@character rival "Takeshi"

@charimg hero neutral assets/characters/yuki/neutral.png
@charimg hero determined assets/characters/yuki/determined.png
@charimg hero happy assets/characters/yuki/happy.png
@charimg rival neutral assets/characters/takeshi/neutral.png
@charimg rival smug assets/characters/takeshi/smug.png

@background arena assets/backgrounds/training_arena.png

@position ring_left 0.25
@position ring_right 0.75
@position clash_left 0.42
@position clash_right 0.58

@label start
[bg arena]

# Let both characters slide between positions
[char hero global on]
[char rival global on]

# They appear at the edges
[show hero far_left neutral]
[show rival far_right smug]
[wait 300]

# They walk to their places
[move hero ring_left determined ease_out_cubic 600]
[move rival clash_right smug ease_out_cubic 600]
[wait 700]

rival: Think you can beat me?

# The hero charges
[move hero clash_left determined ease_in_quad 300]
[screen shake 8 300]
[sfx assets/audio/sfx/impact.ogg]

# The rival dodges
[move rival ring_right neutral ease_out_back 400]
rival: Too slow!

# The hero steps back and tries again
[move hero ring_left neutral ease_out_quad 400]
hero: One more time!

[move hero clash_right determined ease_in_expo 200]
[move rival far_right smug ease_out_elastic 500]

[show hero center happy]
hero: Got you!
[end]
```

---

## Global Position Mode

By default, a character doesn't slide. `[move]` removes the character from the old position and fades it in at the new one:

```vns
[show hero left neutral]
[move hero right]
```

### Enabling Global Mode

```vns
[char hero global on]
```

With global mode ON, characters **slide smoothly** between positions:

```vns
[char hero global on]
[show hero left neutral]
[move hero right]
[wait 400]
[move hero center happy]
```

Now the hero slides from left to right, and then to the center.

`[move]` doesn't make the story wait. The next line runs while the character is still moving, so several characters can move together. Add a `[wait]` as long as the move when something should happen afterwards.

### When to Use

| Mode | Best For |
|------|----------|
| **Slot (default)** | Traditional VN conversation scenes, dialogue focus |
| **Global** | Action scenes, choreography, custom position work |

---

## The `[move]` Command

```text
[move charId position]
[move charId position expression]
[move charId position expression easing]
[move charId position expression easing durationMs]
```

### Parameters

| Parameter | Required | Description |
|-----------|----------|-------------|
| `charId` | yes | Character to move |
| `position` | yes | Target position |
| `expression` | no | Expression to switch to after move (default: keeps the current one) |
| `easing` | no | Animation curve |
| `durationMs` | no | Duration in ms (default ~320ms) |

### Examples

```vns
[move hero right]
[move hero center happy]
[move hero left neutral ease_out_cubic]
[move hero far_right determined ease_out_back 500]
[move hero at 0.3 smile ease_in_out_quad 600]
```

---

## Easing Curves

Easing controls the speed profile of the slide animation.

### Quick Reference

| Easing | Effect | Best For |
|--------|--------|----------|
| `linear` | Constant speed | Mechanical movement |
| `ease_out_cubic` | Fast start, smooth stop | Standard character moves |
| `ease_in_quad` | Slow start, fast end | Charges, approaches |
| `ease_out_back` | Overshoot then settle | Dodges, bouncy arrivals |
| `ease_out_elastic` | Spring oscillation | Impact reactions |
| `ease_in_out_quad` | Smooth start and stop | Calm, deliberate movement |
| `ease_out_bounce` | Bouncy landing | Playful characters |
| `ease_in_expo` | Very slow start, sudden burst | Surprise attacks |

### Full Easing List

| Family | In | Out | In-Out |
|--------|------|------|--------|
| Quad | `ease_in_quad` | `ease_out_quad` | `ease_in_out_quad` |
| Cubic | `ease_in_cubic` | `ease_out_cubic` | `ease_in_out_cubic` |
| Quart | `ease_in_quart` | `ease_out_quart` | `ease_in_out_quart` |
| Expo | `ease_in_expo` | `ease_out_expo` | `ease_in_out_expo` |
| Sine | `ease_in_sine` | `ease_out_sine` | `ease_in_out_sine` |
| Elastic | `ease_in_elastic` | `ease_out_elastic` | `ease_in_out_elastic` |
| Back | `ease_in_back` | `ease_out_back` | `ease_in_out_back` |
| Bounce | `ease_in_bounce` | `ease_out_bounce` | `ease_in_out_bounce` |
| — | `linear` | — | — |

---

## Custom Positions

### Named Positions (`@position`)

Declare reusable positions:

```vns
@position doorway 0.8
@position balcony 0.3 0.7
```

| Part | Description |
|------|-------------|
| Name | Name to use in `[show]` and `[move]` |
| X | Center of the character, from 0.0 (left edge) to 1.0 (right edge) |
| Y | Where the feet are, from 0.0 (top edge) to 1.0 (bottom edge). Leave it out for the usual height |

Change Y only for someone who really stands higher or lower, such as on a balcony. A value like `0.5` lifts the whole character by half a screen.

Use in `[show]` and `[move]`:

```vns
@position doorway 0.8
@position balcony 0.3 0.7
[show hero balcony neutral]
[move hero doorway happy ease_out_cubic 500]
```

### Inline Positions (`at x,y`)

Use coordinates without declaring a name. X comes first, then optionally Y and the layer order:

```vns
[show hero at 0.3]
[show hero at 0.3,0.95 happy]
[show hero at 0.3,0.95,10 happy]
[move hero at 0.8 smile ease_out_back 500]
```

### When to Use Each

| Approach | Best For |
|----------|----------|
| Predefined (`center`, `left`, etc.) | Standard dialogue scenes |
| Named `@position` | Recurring custom positions (battlefields, stages) |
| Inline `at x,y` | One-off precise placement |

---

## Layer Order

Where two characters overlap, the one with the higher layer number is in front:

```vns
[show villain center neutral 0]
[show hero at 0.4 determined 10]
```

Give them different positions. A character that is shown at or moved to a taken position replaces the one standing there.

Default layer order by position:

| Position | Layer |
|----------|-------|
| `far_left` | -20 |
| `left` | -10 |
| `center` | 0 |
| `right` | 10 |
| `far_right` | 20 |

Higher values = rendered in front.

---

## `[char]` Subcommands

The `[char]` command provides advanced character control:

### `[char charId global on/off]`

Enable/disable global position mode:

```vns
[char hero global on]
[char hero global off]
```

### `[char charId at position]`

Sets the character's position. With global mode on, the character slides there. With global mode off, the position is only remembered and the character stays where it is:

```vns
[char hero at center]
[char hero at at 0.3]
```

### `[char charId move position ...]`

Does the same as `[move]`:

```vns
[char hero move right smile]
[char hero move right smile ease_out_quad 500]
[char hero move at 0.3 smile]
```

Custom names from `@position` don't work in `[char]` commands. Use `[move]` for those.

### `[char charId show position expression]`

Show at position with expression:

```vns
[char hero show center happy]
[char hero show at 0.8 neutral]
```

### `[char charId expression name]`

Change expression without moving:

```vns
[char hero expression angry]
[char hero expr surprised]
[char hero expression worried dur=180]
```

`expr` is short for `expression`. The character keeps its position and layer. Expressions change at once by default; `dur` crossfades from the old image to the new one in that many milliseconds.

### `[char charId hide]`

Fades the character out, like `[hide hero]`:

```vns
[char hero hide]
```

---

## Patterns

### Conversation with Subtle Motion

```vns
[char hero global on]
[char friend global on]
[show hero left neutral]
[show friend right neutral]

hero: Did you hear what happened?
[move hero at 0.3 neutral ease_out_quad 300]

friend: No, what?
[move friend at 0.65 surprised ease_out_quad 300]

hero: The school festival is cancelled!
[char friend expression shocked]
```

### Dramatic Entrance

```vns
[char villain global on]
[screen shake 6 400]
[show villain at -0.1 angry]
[move villain center angry ease_out_expo 400]
villain: You thought you could hide?
```

### Fight Choreography

```vns
@position start_left 0.2
@position start_right 0.8
@position clash_left 0.43
@position clash_right 0.57

[char hero global on]
[char rival global on]

# Setup
[show hero start_left determined]
[show rival start_right smug]
[wait 500]

# Charge
[move hero clash_left determined ease_in_quad 250]
[move rival clash_right smug ease_in_quad 250]
[wait 260]

# Impact
[screen shake 12 400]
[screen flash 0.6 100]
[sfx assets/audio/sfx/clash.ogg]

# Recoil
[move hero start_left neutral ease_out_back 400]
[move rival start_right neutral ease_out_back 400]
```

### Stage Blocking (3+ Characters)

```vns
@position stage_l 0.15
@position stage_cl 0.35
@position stage_cr 0.65
@position stage_r 0.85

[char hero global on]
[char friend global on]
[char rival global on]
[char teacher global on]

[show hero stage_l neutral]
[show friend stage_cl happy]
[show rival stage_cr neutral]
[show teacher stage_r neutral]

teacher: Everyone, take your positions.
# The friend leaves stage_cl before the hero takes it
[move friend at 0.15 happy ease_out_quad 400]
[move hero stage_cl determined ease_out_quad 400]
```

The hero and the friend change places. `stage_l` is still taken when the friend starts, so the friend moves to the same spot by coordinates.

---

## Full Example: Dance Scene

```vns
@scenario dance
@character narrator ""
@character hero "Yuki"
@character partner "Sakura"

@charimg hero neutral assets/characters/yuki/neutral.png
@charimg hero happy assets/characters/yuki/happy.png
@charimg hero nervous assets/characters/yuki/nervous.png
@charimg partner neutral assets/characters/sakura/neutral.png
@charimg partner happy assets/characters/sakura/happy.png
@charimg partner wink assets/characters/sakura/wink.png

@background ballroom assets/backgrounds/ballroom.png

@position dance_left 0.35
@position dance_right 0.65
@position dance_close_l 0.44
@position dance_close_r 0.56
@position dance_apart_l 0.2
@position dance_apart_r 0.8

@label start
[bg ballroom]
[bgm assets/audio/bgm/waltz.ogg vol=0.6]

[char hero global on]
[char partner global on]

# Enter from opposite sides
[show hero dance_apart_l nervous]
[show partner dance_apart_r neutral]
[wait 500]

partner: Shall we dance?
hero: I... sure.

# Approach each other
[move hero dance_left neutral ease_in_out_quad 800]
[move partner dance_right happy ease_in_out_quad 800]
[wait 900]

narrator: The music swelled.

# First step — close together
[move hero dance_close_l neutral ease_in_out_sine 600]
[move partner dance_close_r happy ease_in_out_sine 600]
[wait 700]

# Spin apart
[move hero dance_apart_l happy ease_out_back 500]
[move partner dance_apart_r wink ease_out_back 500]
[wait 600]

partner: Not bad!
[show hero center happy]
hero: You think so?

# Come back together
[move hero dance_left happy ease_in_out_quad 600]
[move partner dance_right happy ease_in_out_quad 600]
[wait 700]

# Final close
[move hero dance_close_l happy ease_in_out_sine 800]
[move partner dance_close_r wink ease_in_out_sine 800]

narrator: In that moment, everything else faded away.
[bgm_fadeout 3000]
[end]
```

---

## When `[move]` Isn't Enough

For movement along several points, rotation, scaling or exact timing, animate the scene in Puppeteer instead of writing many `[move]` lines. Put the cursor on the line where the movement begins and press **Ctrl/Cmd+Shift+A**. Press **Apply & Return** to write the animation into the script at that line.

The **Timing** menu in Puppeteer spaces selected keyframes evenly, reverses a movement or lets several characters start one after another. See [Author a first pose](../../editor/puppeteer/puppeteer-editor-guide.md#author-a-first-pose) and [Multi-Selection](../../editor/puppeteer/puppeteer-editor-guide.md#multi-selection).

---

## Key Takeaways

1. `[char hero global on]` makes a character slide instead of fading from place to place
2. `[move charId position expression easing durationMs]` slides characters
3. An easing curve such as `ease_out_cubic` decides how the movement speeds up and slows down
4. `@position name x` declares a position of your own; Y is the height of the feet and optional
5. `at x` or `at x,y` places a character without declaring a name
6. Two characters can't hold the same position; the second one replaces the first
7. `[char]` subcommands: `global`, `at`, `move`, `show`, `expression`, `hide`
8. Combine moves with `[wait]`, `[screen shake]`, and `[sfx]` for cinematic choreography

---

## Next

- [Script Structure](08-script-structure.md) — subroutines, includes, multi-file projects
- [Back to Index](../vns-by-example.md)
