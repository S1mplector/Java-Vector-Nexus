# Choice Buttons

How to place, size and style the buttons from which a player picks a choice. All keys go into
[`dialogue.layout`](dialogue-layout.md#file-location); its [units and formats](dialogue-layout.md#units-and-formats)
apply here as well. To write the choices themselves, see [VNS Choices](../../../vns/language/vns-choices.md).

## Position and Size

| Key | Default | Range | Description |
|-----|---------|-------|-------------|
| `choiceXCenter` | `0.5` | 0–1 | Horizontal center of the buttons (fraction) |
| `choiceYStart` | `-1` | -1 or 0–1 | Vertical position (fraction), or -1 to center the buttons on the screen |
| `choiceYAnchor` | `0` | 0–1 | Which part of the whole group is at `choiceYStart`: 0 its top, 0.5 its middle, 1 its bottom |
| `choiceWidthFactor` | `0.6` | 0.1–1 | Width of a button (fraction) |
| `choiceHeight` | `50` | ≥ 14 | Height of a button in pixels |
| `choiceGap` | `10` | ≥ 0 | Distance between two buttons in pixels |

The group is always kept on the screen: if it would reach past an edge, it is moved back. Only when there are more
buttons than fit, the last ones end up below the screen. Use a smaller `choiceHeight` and `choiceGap` then.

### Common Placements

**Beside a character on the left:**

```properties
choiceXCenter=0.72
choiceWidthFactor=0.42
```

**Starting in the upper third:**

```properties
choiceYStart=0.2
```

**Growing upward from just above the textbox,** however many choices there are:

```properties
choiceYStart=0.70
choiceYAnchor=1
```

**Small buttons for many choices:**

```properties
choiceWidthFactor=0.35
choiceHeight=36
choiceGap=6
choiceTextXPadding=12
```

## Text

| Key | Default | Range | Description |
|-----|---------|-------|-------------|
| `choiceFontFamily` | `SansSerif` | — | Font name or font file |
| `choiceFontSize` | `20` | > 0 | Font size |
| `choiceFontWeight` | `NORMAL` | — | Font weight |
| `choiceTextXPadding` | `20` | ≥ 0 | Margin on both sides of the text in pixels |
| `choiceTextXAlign` | `0` | 0–1 | Horizontal alignment: 0 left, 0.5 center, 1 right |
| `choiceTextYAlign` | `-1` | -1 or 0–1 | Vertical alignment: 0 top, 0.5 middle, 1 bottom, or -1 to use the baseline offset |
| `choiceTextTopPadding`, `choiceTextBottomPadding` | `0` | ≥ 0 | Margins in pixels, used with `choiceTextYAlign` |
| `choiceTextBaselineOffset` | `4` | -120–120 | Distance of the text's baseline below the middle of the button in pixels. Used while `choiceTextYAlign` is -1. |

To center the text in both directions:

```properties
choiceTextXAlign=0.5
choiceTextYAlign=0.5
```

A choice is always drawn on one line and isn't shortened. Keep the texts short, or make the buttons wider.

## Colors and States

Each button is in one of four states:

| State | When |
|-------|------|
| **Normal** | Nothing below applies |
| **Hover** | The mouse is over the button |
| **Selected** | The button was chosen with Up and Down. It takes the highlight from the mouse until the mouse moves. |
| **Disabled** | The choice's `[if …]` condition isn't met |

| State | Background | Text | Border |
|---|---|---|---|
| Normal | `choiceBackgroundColor`<br>`#1A2640D8` | `choiceTextColor`<br>`#D4DCF0` | `choiceBorderColor`<br>`#3A5080A0` |
| Hover | `choiceHoverColor`<br>`#243358E8` | `choiceHoverTextColor`<br>`#F0F4FF` | `choiceHoverBorderColor`<br>`#5888CCA0` |
| Selected | `choiceSelectedColor` | `choiceSelectedTextColor` | `choiceSelectedBorderColor` |
| Disabled | `choiceDisabledColor`<br>`#121826A0` | `choiceDisabledTextColor`<br>`#6878A0` | `choiceDisabledBorderColor`<br>`#28345060` |

A `choiceSelected*` color that you leave out is the same as its hover color, so most projects set only the other three.

| Key | Default | Range | Description |
|-----|---------|-------|-------------|
| `choiceCornerRadius` | `8` | 0–96 | Roundness of the corners in pixels |
| `choiceBorderWidth` | `1.5` | 0–12 | Width of the border in pixels. 0 doesn't remove the border; use transparent border colors for that. |

### Example: Dark Theme

```properties
choiceBackgroundColor=#1A1A3A
choiceHoverColor=#2A2A5A
choiceDisabledColor=#0A0A1A
choiceTextColor=#C8D0E8
choiceHoverTextColor=#FFE8A3
choiceDisabledTextColor=#4A4A6A
choiceBorderColor=#3A3A6A
choiceHoverBorderColor=#5A5A8A
choiceDisabledBorderColor=#2A2A3A
choiceCornerRadius=6
choiceBorderWidth=2
```

### Example: Text Only

```properties
choiceBackgroundColor=#00000000
choiceHoverColor=#FFFFFF11
choiceDisabledColor=#00000000
choiceTextColor=#AAAAAA
choiceHoverTextColor=#FFFFFF
choiceDisabledTextColor=#555555
choiceBorderColor=#00000000
choiceHoverBorderColor=#00000000
choiceDisabledBorderColor=#00000000
```

## Button Images

| Key | If it is missing |
|-----|-------------|
| `choiceButtonAsset` | The button is drawn with colors |
| `choiceButtonHoverAsset` | `choiceButtonSelectedAsset`, then the normal image |
| `choiceButtonSelectedAsset` | `choiceButtonHoverAsset`, then the normal image |
| `choiceButtonDisabledAsset` | The normal image |
| `choiceButtonBoundsPoints` | The button is a rectangle |

- Images are stretched to the button. Draw them in the proportions of the finished button.
- An image replaces the background color, also where it is transparent. An image that can't be loaded leaves the button
  with its color.
- The border is still drawn over an image. Set the border colors to `#00000000` if your artwork has its own.

```properties
choiceWidthFactor=0.55
choiceHeight=60
choiceTextXPadding=30

choiceBorderColor=#00000000
choiceHoverBorderColor=#00000000
choiceDisabledBorderColor=#00000000

choiceButtonAsset=assets/ui/choice/default.png
choiceButtonHoverAsset=assets/ui/choice/hover.png
choiceButtonDisabledAsset=assets/ui/choice/disabled.png
```

### Custom Shapes

`choiceButtonBoundsPoints` gives the buttons an outline that isn't rectangular. It limits what is drawn, including the
border, and where a button can be clicked.

```properties
choiceButtonBoundsPoints=0.05,0.5;0.15,0;0.85,0;0.95,0.5;0.85,1;0.15,1
```

## Disabled Choices

A choice with a condition that isn't met stays visible in the disabled style and can't be picked:

```vns
[set has_key false]
narrator: The door is locked.

> Unlock the door -> unlock [if has_key]
> Try to force it open -> force
> Walk away -> leave

@label unlock
narrator: The key turned.
[end]

@label force
narrator: The lock held.
[end]

@label leave
narrator: We walked away.
[end]
```

## What to Test

- the block with the most choices, and the longest choice text, at the smallest window size you support
- mouse, and Up, Down and Enter
- a disabled choice
- the largest text size in the settings, which scales the font but not the buttons

## Related Docs

- [Dialogue Layout & Style](dialogue-layout.md)
- [Colors & Theming](../styling/colors-theming.md)
- [VNS Choices](../../../vns/language/vns-choices.md)
