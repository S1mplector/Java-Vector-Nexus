# VN Settings Reference

The settings of a player: text speed, volumes, skip mode, accessibility and key bindings. This page lists every field with its
default and range, and explains where settings are stored and how menus, saves and stories change them.

Model: `modules/core/src/main/java/com/jvn/core/vn/VnSettings.java`
Store: `modules/core/src/main/java/com/jvn/core/vn/VnSettingsStore.java`

---

## Overview

`VnSettings` holds the values. `VnSettingsStore` keeps them in a file for each game and player. Each save also contains a
copy of them.

> [!IMPORTANT]
> A project can't set defaults for its players. `config/settings/vn.settings`, which the New Project Wizard writes, looks like such
> a file, but the game only reads the mouse cursor from it. New players always start with the defaults below.

---

## All Settings Fields

### Text & Dialogue

| Field | Property Key | Type | Default | Range | Description |
|-------|-------------|------|---------|-------|-------------|
| `textSpeed` | `text_speed` | int | `30` | 0–200 | Milliseconds per character during text reveal, independent of frame rate; 0 is instant |
| `autoPlayDelay` | `auto_play_delay` | long | `2000` | ≥ 500 | Milliseconds to wait before auto-advancing |
| `skipUnreadText` | `skip_unread_text` | boolean | `false` | — | Allow skip mode to skip text the player hasn't read |
| `skipAfterChoices` | `skip_after_choices` | boolean | `false` | — | Continue skip mode after a choice is made |
| `clickRevealBeforeAdvance` | `click_reveal_before_advance` | boolean | `true` | — | First click reveals full text; second click advances |

### Audio

| Field | Property Key | Type | Default | Range | Description |
|-------|-------------|------|---------|-------|-------------|
| `bgmVolume` | `bgm_volume` | float | `0.7` | 0.0–1.0 | Background music volume |
| `sfxVolume` | `sfx_volume` | float | `0.8` | 0.0–1.0 | Sound effects volume |
| `voiceVolume` | `voice_volume` | float | `1.0` | 0.0–1.0 | Voice audio volume |

### Physics

| Field | Property Key | Type | Default | Range | Description |
|-------|-------------|------|---------|-------|-------------|
| `physicsFixedStepMs` | `physics_fixed_step_ms` | long | `0` | ≥ 0 | Step of the engine's [fixed updates](../../architecture/core/engine-lifecycle.md) in ms; 0 turns them off |
| `physicsMaxSubSteps` | `physics_max_substeps` | int | `4` | ≥ 1 | Most fixed updates in one frame |
| `physicsDefaultFriction` | `physics_default_friction` | double | `0.2` | 0.0–1.0 | Stored, but not used by the engine |

### Display & Resolution

| Field | Property Key | Type | Default | Range | Description |
|-------|-------------|------|---------|-------|-------------|
| `displayWidth` | `display_width` | int | `1920` | 320–7680 | Stored, but [not applied](display-settings-guide.md#the-display-settings-of-players) |
| `displayHeight` | `display_height` | int | `1080` | 180–4320 | Stored, but not applied |
| `autoFitResolution` | `auto_fit_resolution` | boolean | `false` | — | Stored, but not applied |

### Accessibility

| Field | Property Key | Type | Default | Range | Description |
|-------|-------------|------|---------|-------|-------------|
| `accessibilityTheme` | `accessibility_theme` | String | `none` | `none`, `highcontrast`, `opendyslexic` | Colors and font of dialogue and choices |
| `textToSpeechEnabled` | `text_to_speech_enabled` | boolean | `false` | — | Reads each new line aloud with PowerShell on Windows, `say` on macOS or `espeak-ng` on Linux |
| `uiFontScale` | `ui_font_scale` | double | `1.0` | 0.75–2.0 | Size of dialogue and menu text |

### Input

| Field | Property Key | Type | Default | Description |
|-------|-------------|------|---------|-------------|
| `inputProfilePath` | `input_profile_path` | String | `~/.jvn/input-bindings.properties` | Path to input binding profile |
| `inputProfileSerialized` | `input_profile_serialized` | String | `""` | Serialized `ActionBindingProfile` |

---

## Persistence

### Settings Store Location

Settings are stored as a Java `.properties` file at:

```text
~/.jvn/games/<game-id>/settings.properties
```

The runtime resolves `<game-id>` from the manifest `id`, or derives it from
`author` and `name` for an older manifest. The folder is created
when it is needed. Code running without an active game uses the
legacy `~/.jvn/settings.properties` path.

### Properties File Format

```properties
# JVN Settings
text_speed=30
bgm_volume=0.7
sfx_volume=0.8
voice_volume=1.0
auto_play_delay=2000
skip_unread_text=false
skip_after_choices=false
click_reveal_before_advance=true
physics_fixed_step_ms=0
physics_max_substeps=4
physics_default_friction=0.2
display_width=1920
display_height=1080
auto_fit_resolution=false
accessibility_theme=none
text_to_speech_enabled=false
ui_font_scale=1.0
input_profile_path=/Users/me/.jvn/input-bindings.properties
input_profile_serialized=
```

If one value can't be read, only that value falls back to its default. If the whole file can't be read, JVN keeps a copy of it
and starts with defaults. A failed write is logged and doesn't stop the game.

### Load/Save Cycle

The settings menu saves when it is closed. In your own code:

```java
// Load settings at startup
VnSettingsStore store = new VnSettingsStore();
VnSettings settings = store.load();

// Modify settings (e.g., from settings menu)
settings.setBgmVolume(0.5f);
settings.setTextSpeed(20);

// Save settings to disk
store.save(settings);
```

### Custom Store Path

```java
VnSettingsStore store = new VnSettingsStore("/custom/path/settings.properties");
```

---

## Settings in Save Data

A save contains all fields on this page, and loading it restores them. A player who loads an old save therefore gets the text
speed and volumes from that time back.

---

## Settings Menu Integration

An item of a settings menu changes the setting that its ID names. Left and right change it by one step:

| Menu Item ID | Setting Field | Adjust Behavior |
|-------------|--------------|----------------|
| `text_speed` | `textSpeed` | ±1 ms per step |
| `bgm_volume` | `bgmVolume` | ±0.05 per step |
| `sfx_volume` | `sfxVolume` | ±0.05 per step |
| `voice_volume` | `voiceVolume` | ±0.05 per step |
| `auto_play_delay` | `autoPlayDelay` | ±100ms per step |
| `skip_unread` | `skipUnreadText` | Toggle ON/OFF |
| `skip_after_choices` | `skipAfterChoices` | Toggle ON/OFF |
| `click_reveal_before_advance` | `clickRevealBeforeAdvance` | Toggle ON/OFF |
| `text_to_speech` | `textToSpeechEnabled` | Toggle ON/OFF |
| `ui_font_scale` | `uiFontScale` | ±0.05 per step |
| `accessibility_theme` | `accessibilityTheme` | Cycle built-in themes |
| `physics_fixed_step` | `physicsFixedStepMs` | ±5ms per step |
| `physics_max_substeps` | `physicsMaxSubSteps` | ±1 per step |
| `physics_default_friction` | `physicsDefaultFriction` | ±0.05 per step |
| `display_width` | `displayWidth` | ±64px per step |
| `display_height` | `displayHeight` | ±36px per step |
| `auto_fit_resolution` | `autoFitResolution` | Toggle ON/OFF |
| `input_profile` | Input bindings | Right saves the key bindings to the profile file, left loads them |
| `back` | — | Close settings screen |

The built-in menu shows `text_speed`, `auto_play_delay`, the three volumes, `skip_unread`, `skip_after_choices`,
`click_reveal_before_advance`, `text_to_speech`, `ui_font_scale`, `accessibility_theme` and `back`.

### Slider Ranges

Dragging a slider sets a value in this range:

| Item | Min | Max | Slider Behavior |
|------|-----|-----|----------------|
| `text_speed` | 10 | 120 | Lower = faster reveal |
| `bgm_volume` | 0.0 | 1.0 | Linear |
| `sfx_volume` | 0.0 | 1.0 | Linear |
| `voice_volume` | 0.0 | 1.0 | Linear |
| `auto_play_delay` | 500ms | 5000ms | Lower = faster auto-advance |
| `physics_fixed_step` | 0ms | 50ms | 0 = variable timestep |
| `physics_max_substeps` | 1 | 8 | Higher = fewer skipped steps after slow frames |
| `physics_default_friction` | 0.0 | 1.0 | No effect |
| `ui_font_scale` | 0.75 | 2.0 | Higher = larger text |
| `display_width` | 320px | 7680px | No effect |
| `display_height` | 180px | 4320px | No effect |

### {value} Display Format

| Item | Display Example |
|------|----------------|
| `text_speed` | `30 ms` |
| `bgm_volume` | `70%` |
| `auto_play_delay` | `2 s`, `2.5 s`, or `500 ms` below one second |
| `skip_unread` and other toggles | `On` or `Off` |
| `physics_fixed_step` | `0 ms` |
| `physics_max_substeps` | `4` |
| `physics_default_friction` | `20%` |
| `ui_font_scale` | `100%` |
| `accessibility_theme` | `None`, `High Contrast` or `OpenDyslexic` |
| `display_width` | `1920px` |
| `input_profile` | `Save/Load` |

---

## VNS Interop Access

A story can change the text speed, the auto-play delay and the volumes:

```vns
[textspeed 20]
[autodelay 1500]
[volume bgm 0.5]
[volume sfx 0.6]
[volume voice 0.8]
```

Change these only for a moment that needs it, and restore them afterwards. They are the player's own settings, and the settings
menu saves them when it is opened and closed.

---

## Validation and Clamping

The setters keep values in range:

```java
settings.setTextSpeed(-5);      // clamped to 0
settings.setTextSpeed(999);     // clamped to 200
settings.setBgmVolume(1.5f);    // clamped to 1.0
settings.setBgmVolume(-0.1f);   // clamped to 0.0
settings.setAutoPlayDelay(100); // clamped to 500
settings.setBgmVolume(Float.NaN); // ignored, keeps the current value
```

---

## Copy Method

`copy()` returns an independent copy, and `copyFrom(other)` takes over all values of another object:

```java
VnSettings before = settings.copy();
settings.setTextSpeed(0);
settings.copyFrom(before);
```

---

## Runtime Validation Checklist

- [ ] The game starts when `settings.properties` doesn't exist yet
- [ ] Changed settings are still there after quitting and starting again
- [ ] Text speed changes with the next line
- [ ] Volumes change at once
- [ ] Skip mode respects `skipUnreadText` and `skipAfterChoices`
- [ ] The accessibility theme and the text size change without a restart
- [ ] Self-voicing reads each new line once, if the system can speak

---

## Common Mistakes

**Settings don't persist:**
Look for `Could not save settings` in the log, and check that `~/.jvn/games/<game-id>/` is writable.

**I changed `vn.settings`, but the game still uses other values:**
The game doesn't read text speed and volumes from this file. See the note at the top of this page.

**Volume change not audible:**
Check in the log whether the audio backend started, and try `--audio fx`.

**The window doesn't change with `display_width`:**
This is expected. Use `width` and `height` in `jvn.project`, see [Display & Resolution Settings](display-settings-guide.md).

---

## Related Docs

- [Settings Screen Configuration](../../scripting/ui/layout/screens/settings-screen.md)
- [VNS Settings & Modes](../../scripting/vns/runtime/vns-settings-modes.md)
- [Audio System](audio-system.md)
- [Save System](save-system.md)
- [Interop Guide](../core/interop.md)
