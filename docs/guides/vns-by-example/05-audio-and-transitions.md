# VNS By Example — Audio and Transitions

Set the mood with background music, sound effects, voice clips, and visual transitions between scenes.

**Difficulty:** Intermediate
**Time:** 15 minutes
**Concepts:** `[bgm]`, `[sfx]`, `[voice]`, `[bgm_stop]`, `[bgm_fadeout]`, `[bgm_crossfade]`, `[transition]`, volume control

---

## The Script

```vns
@scenario audio_demo
@character narrator ""
@character hero "Yuki"

@background school assets/backgrounds/school.png
@background sunset assets/backgrounds/sunset_hill.png
@background night assets/backgrounds/night_sky.png

@label start
[bgm assets/audio/bgm/morning.ogg]
[bg school]

narrator: A peaceful morning at school.
[sfx assets/audio/sfx/bell.ogg]
hero: The bell already? Time flies.

[wait 500]
[bgm_crossfade assets/audio/bgm/evening.ogg 2000]
[transition DISSOLVE 1200 sunset]

narrator: The afternoon passed in a blink.
hero: What a beautiful sunset.

[sfx assets/audio/sfx/wind.ogg]
[wait 1000]

[bgm_fadeout 3000]
[transition FADE 1500 night]

narrator: Night fell gently over the town.
[bgm assets/audio/bgm/night_calm.ogg vol=0.4]

hero: Time to head home.
[bgm_stop]
[end]
```

---

## Background Music (`[bgm]`)

```vns
[bgm path/to/track.ogg]
[bgm path/to/track.ogg loop=false]
[bgm path/to/track.ogg vol=0.6]
[bgm path/to/track.ogg loop=true vol=0.8]
```

| Option | Values | Default | Description |
|--------|--------|---------|-------------|
| `loop` | `true`/`false`/`on`/`off` | `true` | Loop the track |
| `vol` / `volume` | `0.0`–`1.0` | current | Sets the music volume, like `[volume bgm ...]`. Later tracks keep it |

Only **one BGM** plays at a time. Starting a new BGM stops the previous one.

### BGM Control Commands

| Command | Description |
|---------|-------------|
| `[bgm_stop]` | Stop BGM immediately |
| `[bgm_fadeout 2000]` | Fade out over 2 seconds. The story goes on meanwhile |
| `[bgm_pause]` | Pause playback |
| `[bgm_resume]` | Resume paused playback |
| `[bgm_seek 30.5]` | Seek to position (seconds) |
| `[bgm_crossfade track ms]` | Crossfade to new track over duration |

### Crossfade

Smoothly transition between two BGM tracks:

```vns
[bgm assets/audio/bgm/calm.ogg]
# ... scene plays ...
[bgm_crossfade assets/audio/bgm/tense.ogg 1500]
```

The old track fades out while the new one fades in over the specified duration.

---

## Sound Effects (`[sfx]`)

One-shot sounds that play alongside BGM:

```vns
[sfx assets/audio/sfx/door_open.ogg]
[sfx assets/audio/sfx/explosion.ogg]
[sfx assets/audio/sfx/footsteps.ogg]
```

| Command | Description |
|---------|-------------|
| `[sfx path]` | Play a sound effect |
| `[sfx_stop]` | Stop current SFX |

SFX are fire-and-forget — they play once and stop automatically.

---

## Voice (`[voice]`)

Play character voice clips:

```vns
[voice assets/audio/voices/hero_line_42.ogg]
hero: I won't give up!
```

| Command | Description |
|---------|-------------|
| `[voice path]` | Play a voice clip |
| `[voice_stop]` | Stop current voice |

Put `[voice]` directly before its dialogue line. The clip starts with the line and stops when the player advances.

---

## Volume Control

Adjust channel volumes at runtime:

```vns
[volume bgm 0.5]
[volume sfx 0.8]
[volume voice 1.0]
```

`0.5` is half the volume and `1.0` is full volume. These are the same values the player sets in the settings menu.

---

## Global Audio Control

| Command | Description |
|---------|-------------|
| `[audio_stop_all]` | Stop all audio channels |
| `[audio_pause_all]` | Pause all channels |
| `[audio_resume_all]` | Resume all channels |

---

## Transitions (`[transition]`)

Visual transitions when changing backgrounds:

```text
[transition TYPE duration]
[transition TYPE duration bgId]
```

The duration is in milliseconds; 500 is used if you leave it out. The story waits until the transition is over, or until the player clicks.

| Type | Description |
|------|-------------|
| `FADE` | The new scene appears out of black |
| `DISSOLVE` | Like `FADE`, but it starts less dark and changes more smoothly |
| `CROSSFADE` | The new background appears gradually over the old one |
| `SLIDE_LEFT` | The new background comes in from the right and pushes the old one out |
| `SLIDE_RIGHT` | The new background comes in from the left and pushes the old one out |
| `WIPE` | Uncover the new scene from left to right |
| `PIXELATE` | Dark blocks cover the view and disappear |
| `BLINDS` | Black horizontal stripes cover the view and become narrower |
| `IRIS_IN` | Black screen with a circle that opens on the new scene |
| `IRIS_OUT` | Circle closes to black on the old scene, then the new scene appears |
| `MASK` | Reveal the new scene in the pattern of a grayscale image |

### With Background Change

```vns
[transition FADE 800 classroom]
[transition DISSOLVE 1200 park]
[transition CROSSFADE 1000 sunset]
[transition SLIDE_LEFT 600 next_room]
```

### With a Mask Image

```vns
[transition MASK 1000 park mask=assets/masks/clouds.png]
```

The new background appears first where the mask is white and last where it is black. The mask is stretched to fit the background. If it can't be loaded, the transition becomes a crossfade.

### Without Background Change

```vns
[transition FADE 800]
[transition WIPE 600]
```

---

## Patterns

### Scene Change with Audio

```vns
@label enter_forest
[bgm_crossfade assets/audio/bgm/forest.ogg 1500]
[transition DISSOLVE 1000 forest]
[sfx assets/audio/sfx/birds.ogg]
narrator: The forest was alive with sound.
```

### Dramatic Moment

```vns
[bgm_stop]
[wait 500]
narrator: ...
[sfx assets/audio/sfx/thunder.ogg]
[wait 200]
[bgm assets/audio/bgm/storm.ogg vol=0.7]
narrator: The storm arrived without warning.
```

### Emotional Scene

```vns
[bgm assets/audio/bgm/sad_piano.ogg vol=0.4]
[transition DISSOLVE 2000 rain]
[show hero center sad]
hero: I never got to say goodbye.
[wait 1000]
hero: Maybe some things are better left unsaid.
[bgm_fadeout 3000]
```

### Location Montage

```vns
[bgm assets/audio/bgm/upbeat.ogg]
narrator: And so the adventure began.

[transition SLIDE_LEFT 400 forest]
[sfx assets/audio/sfx/footsteps.ogg]
[wait 800]

[transition SLIDE_LEFT 400 mountains]
[sfx assets/audio/sfx/wind.ogg]
[wait 800]

[transition SLIDE_LEFT 400 castle]
[sfx assets/audio/sfx/trumpets.ogg]
narrator: At last, the castle!
```

### Quiet to Loud

```vns
[bgm assets/audio/bgm/ambient.ogg vol=0.2]
narrator: The cave was eerily quiet.

# Gradually increase tension
[volume bgm 0.4]
[wait 500]
narrator: Something moved in the darkness.

[volume bgm 0.7]
[sfx assets/audio/sfx/growl.ogg]
hero: What was that?!

[bgm_crossfade assets/audio/bgm/battle.ogg 500]
narrator: A monster appeared!
```

---

## Full Example: Coffee Shop Scene

```vns
@scenario coffee
@character narrator ""
@character hero "Yuki"
@character barista "Barista"

@charimg hero neutral assets/characters/yuki/neutral.png
@charimg hero happy assets/characters/yuki/happy.png
@charimg barista neutral assets/characters/barista/neutral.png
@charimg barista smile assets/characters/barista/smile.png

@background street assets/backgrounds/rainy_street.png
@background cafe assets/backgrounds/cafe_interior.png

@label start
[bgm assets/audio/bgm/rain_ambience.ogg vol=0.5]
[bg street]

narrator: Rain pattered against the sidewalk.
[sfx assets/audio/sfx/rain_heavy.ogg]
[show hero center neutral]
hero: I should find shelter.

[sfx assets/audio/sfx/door_bell.ogg]
[bgm_crossfade assets/audio/bgm/cafe_jazz.ogg 1500]
[transition DISSOLVE 800 cafe]

[show barista center smile]
barista: Welcome! Rough weather out there.

[show hero center happy]
hero: You have no idea.

barista: What can I get you?

[menu]
> Hot chocolate -> enjoy
  [sfx assets/audio/sfx/pour.ogg]
  barista: One hot chocolate, coming right up!
> Black coffee -> enjoy
  [sfx assets/audio/sfx/pour.ogg]
  barista: Strong choice for a rainy day.
[/menu]

@label enjoy
[wait 500]
[volume bgm 0.3]
narrator: The warm drink and gentle jazz made the rain feel far away.
hero: This is nice.
[bgm_fadeout 3000]
[end]
```

---

## Key Takeaways

1. `[bgm path]` plays background music (loops by default, one track at a time)
2. `[sfx path]` plays one-shot sound effects
3. `[voice path]` before a dialogue line plays a voice clip with it
4. `[bgm_crossfade]` smoothly transitions between BGM tracks
5. `[bgm_fadeout ms]` fades out the current track
6. `[volume channel level]` adjusts channel volumes at runtime
7. `[transition TYPE duration bgId]` combines visual transitions with background changes
8. Start with `FADE` and `CROSSFADE`; the table above lists all types

---

## Next

- [Screen Effects and Timing](06-effects-and-timing.md) — shake, flash, wait, text speed, UI control
- [Back to Index](../vns-by-example.md)
