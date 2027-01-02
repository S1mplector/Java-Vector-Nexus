# Settings Screen Configuration

Choose which settings the player can change, how they are called, and what their sliders and switches look like. The menu
is `config/menu/menus/settings.menu`, an ordinary [menu file](../../menus/menu-screens.md) whose item IDs name the
settings:

```properties
# config/menu/menus/settings.menu
titleText=Settings
hintsText=Up/Down: Select    Left/Right: Adjust    Esc: Back
layout=settings
defaultItemStyle=settings

items=text_speed,auto_play_delay,bgm_volume,sfx_volume,voice_volume,skip_unread,ui_font_scale,back

item.text_speed.label=Text Speed {value}
item.auto_play_delay.label=Auto-Advance {value}
item.bgm_volume.label=Music {value}
item.sfx_volume.label=Sound Effects {value}
item.voice_volume.label=Voices {value}
item.skip_unread.label=Skip Unread Text {value}
item.ui_font_scale.label=Text Size {value}

item.back.label=Back
item.back.action=back
```

Without this file, the built-in settings menu is used.

## Built-in Settings

| Item ID | Setting | Control | Range | Shown as |
|---|---|---|---|---|
| `text_speed` | Time per character. Higher is slower. | Slider | 10–120 ms | `30 ms` |
| `auto_play_delay` | Wait before automatic advancing | Slider | 500–5000 ms | `800 ms`, `2 s` |
| `skip_unread` | Skipping also passes unread lines | Switch | | `On`, `Off` |
| `skip_after_choices` | Skipping continues after a choice | Switch | | `On`, `Off` |
| `click_reveal_before_advance` | The first click shows the whole line | Switch | | `On`, `Off` |
| `bgm_volume` | Music | Slider | 0–100% | `70%` |
| `sfx_volume` | Sound effects | Slider | 0–100% | `80%` |
| `voice_volume` | Voices | Slider | 0–100% | `100%` |
| `ui_font_scale` | Size of texts | Slider | 75–200% | `100%` |
| `text_to_speech` | Lines are read aloud | Switch | | `On`, `Off` |
| `accessibility_theme` | Colors and fonts for accessibility | Choice | | `None`, `High Contrast`, `OpenDyslexic` |
| `input_profile` | Key bindings: Right saves them to a file, Left or Enter loads them | Action | | `Save/Load` |
| `physics_fixed_step` | Physics step, 0 for variable | Slider | 0–50 ms | `0 ms` |
| `physics_max_substeps` | Most physics steps per frame | Slider | 1–8 | `4` |

> [!WARNING]
> `display_width`, `display_height`, `auto_fit_resolution` and `physics_default_friction` are accepted too, but the game
> only stores them. Changing them has no effect, so leave them out of your menu.

The ranges are those of the sliders. With Left and Right, some values can go further.

Some shorter names work too, such as `bgm` and `music` for `bgm_volume`, `sfx`, `voice`, `tts` and `text_size`. If you need
an item ID of your own, name the setting as the `target`:

```properties
item.music_row.label=Music {value}
item.music_row.target=bgm_volume
```

Changes apply at once. They are stored in the player's settings file when the menu closes. Each save also contains the
settings of its time, and loading it brings them back.

## The {value} Placeholder

`{value}` in a label is replaced with the current value.

| Label | Shown |
|---|---|
| `Music {value}` | Music 70% |
| `Music` | Music: 70% |
| no `label` at all | The engine's name in the player's language, with the value |

Set `showValue=false` on an item to leave the value out, for example if a slider shows it well enough.

## Controls

| Input | Slider | Switch |
|---|---|---|
| Left, Right | Changes the value by a step | Switches |
| Enter | - | Switches |
| Mouse | Sets the value where you click or drag | Switches |

### Sliders

Every slider setting gets a simple slider inside its item. Change it with these properties, each written as
`item.<id>.<property>`:

| Property | Description |
|---|---|
| `sliderX`, `sliderY`, `sliderWidth` | Position and width on the screen: fractions up to 1, pixels above |
| `sliderTrackAsset` (or `sliderBaseAsset`) | Image of the track |
| `sliderTrackHeight` | Height of the track in pixels; the image's height, or 8 |
| `sliderFillAsset` | Image of the filled part, cut off at the value |
| `sliderFillActiveAsset`, `sliderFillInactiveAsset` | The same while the item is selected, or not selected |
| `sliderShowFill` | `false` hides the filled part |
| `sliderKnobAsset` | Image of the knob |
| `sliderKnobActiveAsset`, `sliderKnobInactiveAsset` | The same while the item is selected, or not selected |
| `sliderKnobWidth`, `sliderKnobHeight` | Size of the knob in pixels; the image's size, or 12 |
| `sliderKnobOffsetX`, `sliderKnobOffsetY` | Moves the knob in pixels |

Set at least one of these to add a button that puts the setting back to its default:

| Property | Description |
|---|---|
| `sliderResetAsset`, `sliderResetActiveAsset`, `sliderResetInactiveAsset` | Image of the button |
| `sliderResetX`, `sliderResetY` | Position on the screen; left of the slider by default |
| `sliderResetWidth`, `sliderResetHeight` | Size; the image's size, or 24 pixels |

### Switches

A switch shows only its text, until you set at least one of these:

| Property | Description |
|---|---|
| `toggleCheckedAsset`, `toggleUncheckedAsset` | Images for on and off. Without them, a check box is drawn. |
| `toggleX`, `toggleY` | Position on the screen; at the right end of the item by default |
| `toggleWidth`, `toggleHeight` | Size; the image's size, or 26 pixels |

```properties
item.skip_unread.label=Skip Unread Text
item.skip_unread.showValue=false
item.skip_unread.toggleWidth=26
item.skip_unread.toggleHeight=26
```

## Groups and Pages

Headings divide a long list:

```properties
items=audio_header,bgm_volume,sfx_volume,text_header,text_speed,back

item.audio_header.label=Audio
item.audio_header.enabled=false
item.audio_header.renderAs=section

item.text_header.label=Text
item.text_header.enabled=false
item.text_header.renderAs=section
```

Settings don't scroll. If they don't fit, put them on several pages. `settings_menu` with a target switches between them,
and Back leaves the settings from every page:

```properties
# config/menu/menus/settings.menu
items=text_tab,audio_tab,text_speed,auto_play_delay,back
item.text_tab.label=Text
item.text_tab.action=settings_menu:settings
item.audio_tab.label=Audio
item.audio_tab.action=settings_menu:settings_audio
```

```properties
# config/menu/menus/settings_audio.menu
titleText=Settings
layout=settings
defaultItemStyle=settings
items=text_tab,audio_tab,bgm_volume,sfx_volume,back
item.text_tab.label=Text
item.text_tab.action=settings_menu:settings
item.audio_tab.label=Audio
item.audio_tab.action=settings_menu:settings_audio
item.back.label=Back
item.back.action=back
```

## Settings of Your Own

The settings menu can only change the settings in the table above. An item for anything else, such as a difficulty, needs
Java code:

- Give it a [custom action](../structure/menu-actions.md#custom-actions). Enter, Left and Right all call your handler,
  which can't tell them apart.
- `{value}` isn't replaced for an unknown setting.

Without Java code, ask for such a preference in the story with a choice and keep it in a variable.

## Troubleshooting

| Problem | Cause |
|---|---|
| The label shows `{value}` | The item ID isn't a setting. Compare it with the table. |
| `defaultItemStyle` changes only some items | The built-in items name the style `settings`. Change `settings.style`, or set `item.<id>.style`. |
| Only one item is left | The file changes an item but has no `items` line. See [Items](../structure/menu-inheritance.md#items). |

## Related Docs

- [Menu Screens](../../menus/menu-screens.md)
- [Menu Actions & Navigation](../structure/menu-actions.md)
- [VNS Settings & Modes](../../../vns/runtime/vns-settings-modes.md)
