# Dialogue Layout & Style

Reference for `dialogue.layout`, the file that places and styles the story's interface: textbox, name box, dialogue text,
choices, NVL page, speech bubbles, character framing and textbox buttons.

Every key is optional. What you leave out keeps the engine's default, so a file can be as short as the one thing you want
to change.

## File Location

The first file found is used:

1. the path in `dialogueLayout` in `jvn.project`
2. `config/ui/dialogue.layout`
3. `config/vn/dialogue.layout`
4. `dialogue.layout`

```properties
# jvn.project
dialogueLayout=config/ui/my_custom_dialogue.layout
```

Files are not merged, and `extends` isn't supported here.

## Units and Formats

| Kind of value | How to write it |
|---|---|
| Fraction | `0`–`1` of the scene's width or height |
| Pixels | Pixels of the game's render size, which is scaled to fit the window. See [Display Settings](../../../../runtime/systems/display-settings-guide.md). |
| Color | `#RGB`, `#RRGGBB`, `#RRGGBBAA` (opacity last), `rgba(…)` or a CSS color name |
| Font family | The name of an installed font, or the path of a `.ttf`, `.otf` or `.ttc` file in the project |
| Font weight | `THIN`, `EXTRA_LIGHT`, `LIGHT`, `NORMAL`, `MEDIUM`, `SEMI_BOLD`, `BOLD`, `EXTRA_BOLD` or `BLACK`. Ignored for font files, which have their own weight. |
| Outline (`*BoundsPoints`) | At least three `x,y` points separated by `;`, as fractions of the element |

> [!IMPORTANT]
> - Put comments on their own line. In `textBoxX=0.1 # left`, the comment becomes part of the value, which is then
>   rejected.
> - Menu styles write eight-digit colors the other way around, as `#AARRGGBB`. See
>   [Colors and Theming](../styling/colors-theming.md).
> - The file is read as Latin-1. Write other characters as `\uXXXX`.

Values outside their range are limited, and the loader reports it. See
[Validation and Diagnostics](../tooling/validation-diagnostics.md).

---

## Textbox Geometry

```properties
textBoxX=0.05
textBoxY=0.72
textBoxWidth=0.90
textBoxHeight=0.26
```

| Property | Default | Range | Description |
|----------|---------|-------|-------------|
| `textBoxX` | 0 | 0–1 | Left edge (fraction) |
| `textBoxY` | 0.75 | 0–1 | Top edge (fraction) |
| `textBoxWidth` | 1 | 0.05–1 | Width (fraction) |
| `textBoxHeight` | 0.25 | 0.05–1 | Height (fraction) |
| `textBoxPadding` | 20 | ≥ 0 | Accepted, but currently has no effect. Use the `dialogueText*Padding` keys. |

A textbox that would reach past the right or bottom edge of the scene is made smaller.

### Textbox Visual Style

```properties
textBoxAsset=assets/ui/textbox.png
textBoxOpacity=0
```

| Property | Default | Description |
|----------|---------|-------------|
| `textBoxAsset` | - | Image, stretched to the textbox |
| `textBoxNarrationAsset` | `textBoxAsset` | Image for lines without a speaker |
| `textBoxColor` | `#0C1220E0` | Color of the box. Its own opacity counts when there is no image. |
| `textBoxOpacity` | 0.88 | With an image: how strongly `textBoxColor` covers it, from 0 (not at all) to 1. Without an image, it has no effect. |
| `textBoxBoundsPoints` | - | Outline that clips the image or color |

> [!WARNING]
> With the default `textBoxOpacity`, a textbox image is almost hidden behind the color. Set `textBoxOpacity=0` to show
> your artwork as it is. To make a textbox without an image more transparent, lower the opacity in `textBoxColor`, for
> example `#0C122080`.

---

## Name Box

The name box is placed relative to the textbox's upper-left corner and is drawn only for lines with a speaker.

| Property | Default | Description |
|----------|---------|-------------|
| `nameBoxXOffset` | 20 | Distance from the textbox's left edge in pixels |
| `nameBoxYOffset` | -40 | Distance from the textbox's top edge in pixels; negative values are above it |
| `nameBoxWidth` | 200 | Width in pixels (≥ 20), or the least width with `nameBoxAutoWidth` |
| `nameBoxHeight` | 40 | Height in pixels (≥ 12) |
| `nameBoxAutoWidth` | `false` | `true` widens the box for long names |
| `nameTextXOffset` | 10 | Margin on both sides of the name in pixels |
| `nameTextBaselineOffset` | 25 | Distance from the top of the box to the text's baseline in pixels. Used while `nameTextYAlign` is -1. |
| `nameTextYAlign` | -1 | Vertical alignment: 0 top, 0.5 middle, 1 bottom, or -1 to use the baseline offset |
| `nameTextTopPadding`, `nameTextBottomPadding` | 0 | Margins above and below the name in pixels, used with `nameTextYAlign` |

With `nameBoxAutoWidth=true`, the width is the larger of `nameBoxWidth` and the name's width plus twice
`nameTextXOffset`.

### Name Box Visual Style

| Property | Default | Description |
|----------|---------|-------------|
| `nameBoxAsset` | - | Image, stretched to the box. It replaces the color. |
| `nameBoxColor` | `#14203890` | Color without an image |
| `nameBoxOpacity` | 1 | Opacity of the image or color (0–1) |
| `nameBoxBoundsPoints` | - | Outline that clips the image or color |
| `nameTextColor` | `#FFD78A` | Color of the name. A color in the character's VNS definition takes precedence. |
| `nameTextFontFamily` | `SansSerif` | Font |
| `nameTextFontSize` | 18 | Font size |
| `nameTextFontWeight` | `BOLD` | Font weight |
| `nameTextXAlign` | 0 | Horizontal alignment: 0 left, 0.5 center, 1 right |

---

## Dialogue Text

| Property | Default | Description |
|----------|---------|-------------|
| `dialogueTextHorizontalPadding` | 20 | Margin on the left in pixels |
| `dialogueTextRightPadding` | the horizontal padding | Margin on the right in pixels |
| `dialogueTextTopPadding` | 40 | Margin above the text in pixels |
| `dialogueTextBottomPadding` | 10 | Margin below the text in pixels |

Text that doesn't fit into this area is cut off at its edge.

### Dialogue Text Visual Style

| Property | Default | Description |
|----------|---------|-------------|
| `dialogueTextColor` | `#E8EDF6` | Text color |
| `dialogueTextFontFamily` | `SansSerif` | Font |
| `dialogueTextFontSize` | 22 | Font size |
| `dialogueTextFontWeight` | `NORMAL` | Font weight |
| `dialogueTextXAlign` | 0 | Horizontal alignment of each line: 0 left, 0.5 center, 1 right |
| `dialogueTextBoundsPoints` | - | Outline that clips the text |

---

## Choice Buttons

Choices have their own keys for position (`choiceXCenter`, `choiceYStart`, `choiceYAnchor`), size, colors for four states,
images and fonts. [Choice Buttons](choice-buttons.md) lists them all.

---

## NVL Presentation Mode

NVL mode shows the last lines of dialogue below each other on a page that covers much of the screen. A script switches it
on and off:

```vns
[mode dialogue nvl]
[mode dialogue standard]
```

| Property | Default | Description |
|----------|---------|-------------|
| `nvlX`, `nvlY` | 0.08, 0.10 | Upper-left corner of the page (fractions) |
| `nvlWidth`, `nvlHeight` | 0.84, 0.72 | Size of the page (fractions, ≥ 0.1) |
| `nvlPadding` | 24 | Inner margin in pixels |
| `nvlSpeakerWidth` | 160 | Width of the column with the names in pixels (≥ 40). Longer names are shortened. |
| `nvlEntryGap` | 18 | Distance between two lines of dialogue in pixels |
| `nvlMaxEntries` | 6 | Most lines of dialogue shown. If they don't all fit, the oldest are left out. |
| `nvlPanelAsset` | - | Image, stretched to the page. It replaces the color. |
| `nvlPanelColor` | `#08111ACC` | Color without an image |
| `nvlPanelOpacity` | 0.84 | Opacity of the image or color, multiplied with the color's own |
| `nvlSpeakerTextColor` | `#F7D89A` | Color of names whose character has none of its own |
| `nvlTextColor` | `#E8EDF6` | Color of the dialogue |

Names use the name box's font and dialogue uses the dialogue font.

---

## Bubble Presentation Mode

Bubble mode shows each line in a speech bubble next to the character who speaks:

```vns
[mode bubble on]
[char lavender bubble left]
[char lavender bubble_offset 12 -8]
[mode bubble off]
```

| Property | Default | Description |
|----------|---------|-------------|
| `bubbleWidthFactor` | 0.28 | Width (fraction, 0.1–0.8). The result is kept between 180 and 620 pixels. |
| `bubbleMinHeight` | 92 | Least height in pixels (≥ 32). Bubbles grow with their text. |
| `bubbleTextPadding` | 18 | Inner margin in pixels (≥ 4) |
| `bubbleYOffset` | 26 | Distance from the speaker in pixels |
| `bubbleTailSize` | 18 | Size of the tail in pixels (4–64) |
| `bubbleAsset` | - | Image, stretched to the bubble. It replaces the color; the border and tail are still drawn. |
| `bubbleColor` | `#152238EE` | Color without an image, and of the tail |
| `bubbleOpacity` | 0.96 | Opacity of the image or color, multiplied with the color's own |
| `bubbleBorderColor` | `#A9BCD9` | Color of the border |
| `bubbleBorderWidth` | 2 | Width of the border in pixels (0–12) |
| `bubbleCornerRadius` | 20 | Corner radius in pixels (0–96) |
| `bubbleSpeakerTextColor` | `#FFD78A` | Color of names whose character has none of its own |
| `bubbleTextColor` | `#F1F5FF` | Color of the dialogue |

The script decides where a character's bubbles go:

- `[char <id> bubble left|center|right|auto]`
- `[char <id> bubble_offset <x> <y>]`
- `[char <id> bubble clear]`

---

## Character Framing

`characterHeightFactor` (default 0.85) sets the size of characters, and `characterBaselineY` (default 1) where they
stand. [Character Framing & Sprites](character-framing.md) explains both.

---

## Textbox Action Buttons

Buttons such as Auto, Skip and Save are declared with `textBoxButton.ids` and `textBoxButton.<id>.*`.
[Textbox Action Buttons](textbox-action-buttons.md) lists their properties and actions.

---

## Complete Example

```properties
# === Textbox ===
textBoxX=0.05
textBoxY=0.72
textBoxWidth=0.90
textBoxHeight=0.26
textBoxAsset=assets/ui/textbox_ornate.png
textBoxOpacity=0

# === Name Box ===
nameBoxXOffset=24
nameBoxYOffset=-38
nameBoxWidth=220
nameBoxHeight=38
nameBoxAutoWidth=true
nameBoxAsset=assets/ui/namebox_ornate.png
nameTextXOffset=12
nameTextYAlign=0.5
nameTextColor=#FFE8A3
nameTextFontFamily=Georgia
nameTextFontSize=18

# === Dialogue Text ===
dialogueTextHorizontalPadding=24
dialogueTextTopPadding=36
dialogueTextBottomPadding=12
dialogueTextColor=#F0F0F0
dialogueTextFontFamily=assets/fonts/NotoSans-Regular.ttf
dialogueTextFontSize=20

# === Choices ===
choiceWidthFactor=0.55
choiceHeight=48
choiceGap=8
choiceBackgroundColor=#2A2A4ECC
choiceHoverColor=#3A3A6ECC
choiceTextColor=#FFFFFF
choiceHoverTextColor=#FFE8A3
choiceBorderColor=#4A4A8EAA
choiceFontSize=18

# === Character Framing ===
characterHeightFactor=0.82
characterBaselineY=0.95

# === Textbox Buttons ===
textBoxButton.ids=auto,skip
textBoxButton.auto.label=AUTO
textBoxButton.auto.action=toggle_auto
textBoxButton.auto.x=0.85
textBoxButton.auto.y=0.03
textBoxButton.auto.width=0.06
textBoxButton.auto.height=0.12
textBoxButton.skip.label=SKIP
textBoxButton.skip.action=toggle_skip
textBoxButton.skip.x=0.92
textBoxButton.skip.y=0.03
textBoxButton.skip.width=0.06
textBoxButton.skip.height=0.12
```

---

## What Else Changes the Look

These can override the layout file while the game runs:

- **The player's settings.** The text size setting scales all fonts, and an accessibility theme replaces colors, opacities
  and fonts.
- **The menu theme.** With `aeroGlass=true` in [`menu.theme`](../../../../project-setup/content/title-screen.md), boxes
  without an image are drawn as glass, and the interface uses the theme's font.
- **The script.** Variables such as `ui.dialogueUi` and `ui.textBoxAsset` return to the built-in look for a while. See
  [VNS Interop](../../../vns/integration/vns-interop.md).

---

## Related Docs

- [Text-First Workflow](../workflow/text-first-layout-workflow.md) for editing this file in Layout Studio
- [Fonts and Typography](../styling/fonts-typography.md)
- [Colors and Theming](../styling/colors-theming.md)
- [Menu Profiles Overview](../../menus/menu-profiles.md)
- [VNS Dialogue & Text](../../../vns/language/vns-dialogue.md)
- [VNS Characters & Sprites](../../../vns/presentation/vns-characters.md)
