# Fonts & Typography

Complete guide to configuring fonts across JVN dialogue and menu DSLs, including font families, weights, sizes, where each font key applies, cross-platform considerations, and practical examples.

---

## Overview

JVN can use installed and bundled fonts. Font settings are spread across two DSL systems: the dialogue layout (`config/ui/dialogue.layout`) for VN text, and menu styles (`config/menu/styles/*.style`) for menu text. Each subsystem has independent font controls so you can use different typefaces for dialogue, choice buttons, menu items, titles, and hints.

---

## All Font Keys

### dialogue.layout

| Key | Applies to | Type |
|-----|-----------|------|
| `nameTextFontWeight`, `dialogueTextFontWeight`, `choiceFontWeight` | Speaker, dialogue and choice weights | Font weight |
| `nameTextFontFamily` | Speaker name in the name box | String |
| `nameTextFontSize` | Speaker name size | Integer (> 0) |
| `dialogueTextFontFamily` | Dialogue body text | String |
| `dialogueTextFontSize` | Dialogue body text size | Integer (> 0) |
| `choiceFontFamily` | Choice button text | String |
| `choiceFontSize` | Choice button text size | Integer (> 0) |

### Menu .style

| Key | Applies to | Type |
|-----|-----------|------|
| `itemFontFamily` | Menu item labels | String |
| `itemFontWeight` | Menu item weight | String |
| `itemFontSize` | Menu item size | Integer (> 0) |
| `titleFontFamily` | Screen title text | String |
| `titleFontWeight` | Screen title weight | String |
| `titleFontSize` | Screen title size | Integer (> 0) |
| `hintsFontFamily` | Hints bar text | String |
| `hintsFontSize` | Hints bar text size | Integer (> 0) |

---

## Font Family

Use an installed family name or a project path that ends in `.ttf`, `.otf` or `.ttc`.

```properties
# config/ui/dialogue.layout
dialogueTextFontFamily=assets/fonts/NotoSans-Regular.ttf
nameTextFontFamily=assets/fonts/NotoSerif-Bold.ttf
choiceFontFamily=SansSerif
```

```properties
# config/menu/styles/default.style
itemFontFamily=SansSerif
titleFontFamily=assets/fonts/NotoSerif-Bold.ttf
hintsFontFamily=SansSerif
```

### Cross-Platform Font Availability

A player may lack a font installed on your development machine. For consistent results, include the font files in the game if their licenses permit redistribution. Match the path and case of each file in the package.

### Fallback Behavior

`ProjectFontResolver` tries the font file first. If it cannot read the file, JavaFX tries the family name and substitutes its default font for unknown names. Check the packaged build on a clean machine.

### Safe Cross-Platform Choices

For projects targeting all platforms:

```properties
# Option 1: Widely available
dialogueTextFontFamily=Arial
nameTextFontFamily=Georgia

# Option 2: Java logical names (always available)
dialogueTextFontFamily=SansSerif
nameTextFontFamily=Serif

# Option 3: Noto family (bundle with your project)
dialogueTextFontFamily=assets/fonts/NotoSans-Regular.ttf
nameTextFontFamily=assets/fonts/NotoSerif-Regular.ttf
```

---

## Font Weight

For installed families, set `itemFontWeight` or `titleFontWeight` in menu styles. Dialogue layouts accept `nameTextFontWeight`, `dialogueTextFontWeight` and `choiceFontWeight`. A file uses its own weight, so supply the bold file when you need bold text.

| Value | Description |
|-------|-------------|
| `NORMAL` | Regular/Book weight |
| `BOLD` | Bold weight |
| `SEMI_BOLD` | Semi-bold (between normal and bold) |

```properties
itemFontWeight=SEMI_BOLD
titleFontWeight=BOLD
```

### Tips

- Not all fonts have a semi-bold variant. If unavailable, the renderer may fall back to normal or bold.
- For dialogue text emphasis, use VNS inline markup `{b}bold{/b}` instead of a font weight property.

---

## Font Size

Font size is specified in **points** (not pixels). A larger value means larger text.

```properties
# Dialogue
nameTextFontSize=18
dialogueTextFontSize=22
choiceFontSize=20
```

```properties
# Menu
itemFontSize=28
titleFontSize=56
hintsFontSize=18
```

### Size Guidelines

| Context | Recommended Range | Notes |
|---------|------------------|-------|
| Dialogue body | 16--24 | Must be readable during fast text reveal |
| Speaker name | 16--22 | Slightly smaller than or equal to dialogue |
| Choice buttons | 16--22 | Must fit within button height |
| Menu items | 20--32 | Larger for main menu, smaller for settings |
| Menu title | 36--64 | Prominent but not overwhelming |
| Hints text | 12--18 | Small, unobtrusive |

### Size and Layout Interaction

Font size must work with the available space:

- **Choice buttons:** `choiceFontSize` must fit within `choiceHeight`. A 24pt font in a 30px button will clip.
- **Menu items:** `itemFontSize` must fit within `lineHeight`. A 40pt font in a 50px row looks cramped.
- **Name box:** `nameTextFontSize` must fit within `nameBoxHeight` considering `nameTextBaselineOffset`.

Rule of thumb: `lineHeight` or `buttonHeight` should be at least 1.5x the font size.

---

## Examples

### Example 1: Clean Modern UI

```properties
# dialogue.layout
nameTextFontFamily=Segoe UI
nameTextFontSize=18
dialogueTextFontFamily=Segoe UI
dialogueTextFontSize=20
choiceFontFamily=Segoe UI
choiceFontSize=18
```

```properties
# default.style
itemFontFamily=Segoe UI
itemFontWeight=SEMI_BOLD
itemFontSize=26
titleFontFamily=Segoe UI
titleFontWeight=BOLD
titleFontSize=48
hintsFontFamily=Segoe UI
hintsFontSize=16
```

### Example 2: Literary/Classic

```properties
# dialogue.layout
nameTextFontFamily=Georgia
nameTextFontSize=20
dialogueTextFontFamily=Georgia
dialogueTextFontSize=22
choiceFontFamily=Georgia
choiceFontSize=18
```

```properties
# default.style
itemFontFamily=Georgia
itemFontWeight=NORMAL
itemFontSize=24
titleFontFamily=Georgia
titleFontWeight=BOLD
titleFontSize=52
hintsFontFamily=Georgia
hintsFontSize=14
```

### Example 3: Terminal/Hacker

```properties
# dialogue.layout
nameTextFontFamily=Courier New
nameTextFontSize=16
dialogueTextFontFamily=Courier New
dialogueTextFontSize=16
choiceFontFamily=Courier New
choiceFontSize=14
```

```properties
# default.style
itemFontFamily=Courier New
itemFontWeight=BOLD
itemFontSize=18
titleFontFamily=Courier New
titleFontWeight=BOLD
titleFontSize=36
hintsFontFamily=Courier New
hintsFontSize=12
```

### Example 4: Mixed Fonts (Different for Each Role)

```properties
# dialogue.layout
nameTextFontFamily=Georgia
nameTextFontSize=18
dialogueTextFontFamily=Segoe UI
dialogueTextFontSize=20
choiceFontFamily=Segoe UI
choiceFontSize=18
```

```properties
# default.style
itemFontFamily=Segoe UI
itemFontWeight=SEMI_BOLD
itemFontSize=28
titleFontFamily=Georgia
titleFontWeight=BOLD
titleFontSize=56
hintsFontFamily=Arial
hintsFontSize=14
```

Using a serif font for titles/names and sans-serif for body text is a common pattern.

### Example 5: Large Text (Accessibility)

```properties
# dialogue.layout
nameTextFontSize=24
dialogueTextFontSize=28
choiceFontSize=24

# Adjust layout to accommodate larger text
textBoxY=0.70
textBoxHeight=0.30
choiceHeight=60
choiceGap=12
nameBoxHeight=48
dialogueTextTopPadding=50
```

```properties
# default.style
itemFontSize=32
titleFontSize=64
hintsFontSize=20
```

---

## Typography Across the Full UI

Test speaker names, long dialogue lines, choices, the title, slot names, settings values and hints. Inspect each with the largest player text size and with the accessibility theme enabled.

---

## Font Size and Resolution

Font sizes are in **points**, which are resolution-independent on most JVM renderers. However:

- On HiDPI displays, fonts may appear physically smaller. Test at your target DPI.
- Menu layout values like `lineHeight` are in **pixels** and don't scale with DPI. You may need larger `lineHeight` values on higher-resolution displays.
- Dialogue layout fractional values (`textBoxY`, `textBoxWidth`) scale naturally with viewport size.

---

## Runtime Validation Checklist

- [ ] All text renders in the expected font family (not a fallback serif)
- [ ] Font sizes are readable at the target resolution
- [ ] Font weight (bold/semi-bold) is visually distinguishable from normal
- [ ] Speaker name fits within the name box
- [ ] Dialogue text doesn't clip at the textbox edges
- [ ] Choice text fits within choice button height
- [ ] Menu items fit within line height
- [ ] Title text is prominent but not oversized
- [ ] Hints text is legible but unobtrusive
- [ ] Text renders correctly on the target OS (test cross-platform if needed)
- [ ] VNS inline markup ({b}, {i}) works with the chosen font family

---

## Common Mistakes

**Font not found -- silent fallback:**
The engine doesn't warn about missing fonts. If text looks different than expected, the font may not be installed. Test on a clean system.

**Font size too large for container:**
A 30pt font in a 40px `choiceHeight` clips. Ensure container height is at least 1.5x font size.

**Using a decorative font for body text:**
Fancy fonts are hard to read at small sizes. Use decorative fonts only for titles.

**Inconsistent font families:**
Using 4+ different font families creates visual chaos. Stick to 2 max: one for headings, one for body.

**Confusing font weight with font family:**
`itemFontWeight=BOLD` is not the same as using a "Bold" font family. The weight property adjusts the existing family. Don't use `itemFontFamily=Segoe UI Bold` -- use `itemFontFamily=Segoe UI` with `itemFontWeight=BOLD`.

---

## Related Docs

- [Dialogue Layout & Style](../components/dialogue-layout.md)
- [Menu Styles](../../menus/menu-styles.md)
- [Colors & Theming](colors-theming.md)
- [Choice Buttons](../components/choice-buttons.md)
- [VNS Dialogue & Text](../../../vns/language/vns-dialogue.md)
