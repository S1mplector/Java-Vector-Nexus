# Localization Workflow

## Overview

Use one story script and a translation catalog if only the words change. Keep
the same menu files in every language. Give a script its own translated copy
when you need different staging, images or sentence order.

From the engine checkout, scan a project for Japanese translations.

```bash
./gradlew extractJvnTranslations -PjvnGameProject=/path/to/project -PjvnLocale=ja -PjvnEmptyMissing=true
```

Open `config/locales/ja.properties`. Find a line of dialogue by its original text
in the comments. Fill in the value after `source.<hash>=` and leave the key
unchanged. Start the game in Japanese and check that line. After editing the
source script, run the command again. Existing translated values are preserved,
but a changed line can get a new key. See [catalog options](../../scripting/vns/runtime/vns-localization.md#2-extract-a-translation-catalog).

## Setting the Locale

### At Runtime

```bash
./gradlew :runtime:run --args='--locale ja --script scripts/story/prologue.vns --assets /path/to/project'
```

### In the Project Manifest

The editor and runtime use `runtime.locale` in `jvn.project`. The default is `en`, and an explicit `--locale` overrides the manifest.

```properties
runtime.locale=ja
```

---

## Locale-Aware Script Loading

When the engine loads a VNS script, it tries a locale-specific variant first:

### Resolution Order

For a script named `story/prologue.vns` in the scripts folder, `--locale ja` tries these paths in order.

1. `scripts/story/prologue.ja.vns`
2. `scripts/ja/story/prologue.vns`
3. `scripts/story/prologue.vns`

English (`en`) loads the original directly. A broken translated script produces
a parse error. The fallback is for a missing file.

### File Naming Convention

```text
scripts/story/
├── prologue.vns          # Default (English)
├── prologue.ja.vns       # Japanese
├── prologue.zh.vns       # Chinese
├── prologue.ko.vns       # Korean
├── prologue.de.vns       # German
├── prologue.fr.vns       # French
└── prologue.es.vns       # Spanish
```

The locale code is inserted before the `.vns` extension: `<name>.<locale>.vns`.

### How It Works

`VnScenarioLoader` checks the same candidates for included scripts. A translated
chapter can still use a shared file of character declarations. When calling
`VnScenarioLoader` from Java, pass `story/prologue.vns` relative to the scripts
folder. The runtime normalizes a leading `scripts/` in the entry path for you,
but passing it directly to the loader can skip the locale subdirectory.

### What Gets Localized in Scripts

The entire script file is replaced — this means **all** content is locale-specific:

- Dialogue text
- Choice labels
- Character display names (via `@character`)
- HUD messages
- Variable interpolation text

### Example: Bilingual Project

**Default (English):**
```vns
# scripts/story/prologue.vns
@scenario prologue
@character hero "Aria"

@label start
hero: Welcome to our story!

> Begin the adventure -> chapter1
> Learn more -> tutorial

@label chapter1
hero: Here we go!
[end]

@label tutorial
hero: Choose a route.
[end]
```

**Japanese:**
```vns
# scripts/story/prologue.ja.vns
@scenario prologue
@character hero "アリア"

@label start
hero: 物語へようこそ！

> 冒険を始める -> chapter1
> もっと知る -> tutorial

@label chapter1
hero: 行きましょう！
[end]

@label tutorial
hero: ルートを選んでください。
[end]
```

Labels, jumps, and flow control remain the same — only display text changes.

---

## Locale Properties Files

The wizard writes a UTF-8 properties file for the selected language. Add one file per language.

### File Location

```text
config/locales/en.properties
config/locales/ja.properties
```

### Format

Use one `key=value` per line. Keep placeholders and keys unchanged across languages.

### Example

```properties
# config/locales/en.properties
opening.title=The Garden
opening.start=Start
settings.music=Music {value}
```

```properties
# config/locales/ja.properties
opening.title=庭
opening.start=はじめる
settings.music=音楽 {value}
```

### How `{value}` Works

In settings menu screens, item labels can contain `{value}`. At runtime the engine replaces
`{value}` with the current setting value (e.g., `"75%"`, `"ON"`). This lets you define
labels like `BGM Volume: {value}` in one place and have the engine fill in the live value.

---

## UI String Localization

Menu titles, hints, and system messages use the `Localization` class to resolve display text.

### Built-in Keys

The engine provides default English strings for standard UI elements:

| Key | Default (en) |
|-----|-------------|
| `menu.new_game` | `"New Game"` |
| `load.title` | `"Load Game"` |
| `save.title` | `"Save Game"` |
| `settings.title` | `"Settings"` |
| `common.back` | `"Back"` |
| `common.confirm` | `"Confirm"` |

For named keys, the loader checks `config/locales/`, `game/strings/` and `strings/`
in order for the selected language, then English. The first value wins. A named
key with an empty value deliberately hides the text. For generated `source.<hash>`
keys, only the first readable catalog contributes translations. Blank or missing
entries leave the original text on screen.

### Overriding via Menu Files

Use the same keys in every language. In the existing `main.menu`, change the
title and the label of your start item. Substitute its actual ID for `start`.

```properties
titleText=i18n:opening.title
item.start.label=i18n:opening.start
```

In `settings.menu`, use `item.bgm_volume.label=i18n:settings.music`. Changing
languages keeps the same actions and layout. A file named `main.ja.menu` would
define a separate screen ID.

## Directory Structure for Translations

### Small Project (2-3 Languages)

Keep translations alongside originals with locale suffixes:

```text
scripts/story/
├── prologue.vns
├── prologue.ja.vns
├── chapter1.vns
├── chapter1.ja.vns
```

### Large Project (Many Languages)

To group translations by language, mirror the original directory under each
locale in the scripts folder.

```text
scripts/
├── story/prologue.vns
├── ja/story/prologue.vns
└── zh/story/prologue.vns
```

If both forms exist, the filename with the locale suffix wins.

### Shared Assets

Most assets (images, audio, UI) don't need localization. Only localize assets that contain text:

```text
assets/
├── backgrounds/        # Shared across all locales
├── characters/         # Shared
├── ui/
│   ├── textbox.png     # Shared (no text in image)
│   ├── title_en.png    # English title logo
│   └── title_ja.png    # Japanese title logo
```

Reference locale-specific assets in the locale-specific scripts:

```vns
# prologue.vns (English)
@background title assets/ui/title_en.png
```

```vns
# prologue.ja.vns (Japanese)
@background title assets/ui/title_ja.png
```

---

## Practical Patterns

### Pattern 1: Translate Only Dialogue, Share Logic

Keep game logic in one file and override only dialogue:

```vns
# scripts/common/characters.vns (shared)
@character hero "Aria"
@charimg hero neutral assets/characters/aria/neutral.png
```

```vns
# scripts/common/characters.ja.vns (Japanese override)
@character hero "アリア"
@charimg hero neutral assets/characters/aria/neutral.png
```

Both files define the same characters with different display names. The locale-aware loader picks the right one.

### Pattern 2: ICU Text Formatting for Numbers/Plurals

Use single braces for JVN’s plural and number patterns. Use `${name}` for a plain variable.

```vns
narrator: You collected {count, plural, one{# item} other{# items}}.
narrator: Your score is {score, number}.
```

Translate the words in each case and test several counts. JVN implements a [subset of ICU-style formatting](../../scripting/vns/language/vns-text-formatting.md).

### Pattern 3: Incremental Translation

Start with default language, add translations progressively:

1. Write all scripts in your primary language
2. The game is fully playable with `--locale en`
3. Add `.ja.vns` files one at a time
4. Missing translations automatically fall back to the default
5. Track translation progress with a checklist

### Pattern 4: Translation Testing

Run with each locale to verify:

```bash
# Test English
./gradlew :runtime:run --args='--locale en --assets /path/to/project --script scripts/story/prologue.vns'

# Test Japanese
./gradlew :runtime:run --args='--locale ja --assets /path/to/project --script scripts/story/prologue.vns'
```

---

## Font Considerations

Different languages may need different fonts:

| Language | Recommended Font | Notes |
|----------|-----------------|-------|
| English | Segoe UI, Arial | Standard Latin fonts |
| Japanese | Noto Sans JP, Yu Gothic | Must support kanji |
| Chinese | Noto Sans SC/TC, Microsoft YaHei | Simplified or Traditional |
| Korean | Noto Sans KR, Malgun Gothic | Must support Hangul |

If your project targets multiple languages, use a font that covers all required character sets (e.g., Noto Sans CJK) or switch fonts per locale in the dialogue layout.

---

## Runtime Validation Checklist

- [ ] Default locale loads all scripts without errors
- [ ] Target locale loads locale-specific script variants
- [ ] Missing locale files fall back to default gracefully
- [ ] Character display names appear in the correct language
- [ ] All dialogue text is in the expected language
- [ ] Choice labels are translated
- [ ] Menu titles and hints display correctly (if localized)
- [ ] ICU formatting works for numbers and plurals
- [ ] Fonts render all characters in the target language (no missing glyphs)
- [ ] Game flow (labels, jumps, choices) works identically in all locales

---

## Common Mistakes

**Labels don't match between locales:**
All locale variants must use the same `@label` names and `@scenario` IDs. Only display text should differ.

**Missing translation shows English:**
This is correct fallback behavior. If neither Japanese variant exists, the engine uses `prologue.vns`. Menu texts that are missing in `ja.properties` appear in English too. Track which files need translation.

**Wrong locale code:**
Use standard ISO 639-1 codes: `en`, `ja`, `zh`, `ko`, `de`, `fr`, `es`, `pt`, `ru`, etc.

**Font doesn't support target language:**
If Japanese text shows as boxes, the font doesn't have kanji glyphs. Switch to a CJK-capable font in `dialogue.layout`.

**Locale not passed to runtime:**
Check `runtime.locale` in `jvn.project`. Use `--locale ja` for a one-off test.

---

## Related Docs

- [VNS Localization](../../scripting/vns/runtime/vns-localization.md)
- [VNS Text Formatting & ICU](../../scripting/vns/language/vns-text-formatting.md)
- [Fonts & Typography](../../scripting/ui/layout/styling/fonts-typography.md)
- [Project Structure Conventions](../onboarding/project-structure.md)
- [Runtime Guide](../../runtime/core/runtime.md)
