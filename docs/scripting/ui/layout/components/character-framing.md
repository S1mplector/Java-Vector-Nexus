# Character Framing & Sprites

Set how large characters are in the story and where they stand. Two keys in
[`dialogue.layout`](dialogue-layout.md#file-location) apply to all characters:

```properties
characterHeightFactor=0.85
characterBaselineY=1.0
```

| Key | Default | Range | Description |
|-----|---------|-------|-------------|
| `characterHeightFactor` | 0.85 | 0.1–3 | Height of a character's image as a fraction of the scene's height. The width follows, so the image keeps its proportions. |
| `characterBaselineY` | 1 | -0.5–2 | Where the bottom edge of the image is, as a fraction of the scene's height. 0 is the top of the screen and 1 the bottom. |

The height counts the whole image, including transparent space around the figure. Export all expressions of a character
with the same canvas size, or the character changes size with its expression.

> [!IMPORTANT]
> An image with the same proportions as the scene, such as 1920 × 1080 in a 16:9 game, counts as already framed. It fills
> the screen, and both keys are ignored for it. The character's own `scale` still applies.

## Examples

### Standing at the Bottom Edge

```properties
characterHeightFactor=0.85
characterBaselineY=1.0
```

The whole figure is visible, with the textbox in front of its legs.

### Standing on the Textbox

```properties
textBoxY=0.75
characterHeightFactor=0.70
characterBaselineY=0.75
```

The textbox covers nothing, which suits an opaque one.

### Waist-Up

```properties
characterHeightFactor=1.5
characterBaselineY=1.6
```

The image is one and a half times as high as the screen and continues below it. The head is 10% below the top edge,
because the top of the image is at `characterBaselineY - characterHeightFactor`.

### Distant Figures

```properties
characterHeightFactor=0.40
characterBaselineY=0.85
```

## Choosing Values

The top of the image is at `characterBaselineY - characterHeightFactor`. If that is negative, the upper part is cut off.

| To | Change |
|---|---|
| Show more of the legs | Lower `characterHeightFactor` or `characterBaselineY` |
| Get a close-up | Raise both by the same amount, so that the head stays in place |
| Make the textbox cover less | Lower `characterBaselineY`, or make the textbox smaller |

Characters are drawn behind the textbox. How much shines through it depends on the opacity of
[`textBoxColor`](dialogue-layout.md#textbox-visual-style).

## Per-Character Scale

Give a character a size relative to the others with `scale` in VNS:

```vns
@character hero "Aria" scale=1.12
@character companion "Kai" scale=0.94
```

The range is 0.1–3, and the default is 1. The height is then:

```text
scene height × characterHeightFactor × scale
```

Use `scale` for how tall someone is. For a movement or a temporary zoom, use a timeline, whose `scaleX` and `scaleY`
multiply this size.

## Changing the Framing in a Scene

A script can override both values, for example for a close-up:

```vns
[set ui.characterHeightFactor 1.28]
[set ui.characterBaselineY 1.4]
```

See [VNS Variables](../../../vns/language/vns-variables.md).

## Position and Order

Where characters stand from left to right, and who is in front, is decided by the script and not by this file:

```vns
[show hero center happy 2]
[show villain right angry 1]
```

See [VNS Characters & Sprites](../../../vns/presentation/vns-characters.md).

## Related Docs

- [Dialogue Layout & Style](dialogue-layout.md)
- [VNS Characters & Sprites](../../../vns/presentation/vns-characters.md)
