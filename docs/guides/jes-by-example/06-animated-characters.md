# JES By Example — Animated Characters

Use `Character2D` for spritesheet-animated, grid-aware characters and bind the arrow keys to move one cell at a time.

**Difficulty:** Intermediate
**Time:** 15 minutes
**Concepts:** `Character2D`, spritesheet layout, animation definitions, `controllable`, `cameraFollow`, grid movement

---

## The Scene

```jes
scene "RPGField" {
  tileset "grid" { tileW: 32 tileH: 32 }
  map "field" { tileset: "grid" }

  entity "hero" {
    component Character2D {
      spriteSheet: "assets/characters/knight.png"
      frameW: 16
      frameH: 16
      cols: 4
      drawW: 48
      drawH: 48
      x: 160
      y: 160
      speed: 100
      controllable: true
      animations: "idle_down:0-0,down:0-3,up:4-7,left:8-11,right:12-15"
      startAnim: "idle_down"
    }
  }

  entity "hud" {
    component Label2D {
      text: "Use arrow keys to move"
      x: 10
      y: 10
      size: 14
      color: rgb(1, 1, 1, 1)
    }
  }

  on key "UP" do moveHero { dir: "up" }
  on key "DOWN" do moveHero { dir: "down" }
  on key "LEFT" do moveHero { dir: "left" }
  on key "RIGHT" do moveHero { dir: "right" }
  on key "D" do toggleDebug
}
```

---

Tap **Right** once. The knight moves from `x: 160` to `x: 192` and selects the `right` animation. Holding the key keeps the knight at 192 until the next press. The empty map supplies a 32-unit grid without drawing any tiles.

## `Character2D` Property Reference

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `spriteSheet` | string | required | Path to the spritesheet image |
| `frameW` | number | `16` | Width of each frame in the sheet (pixels) |
| `frameH` | number | `16` | Height of each frame in the sheet (pixels) |
| `cols` | number | `8` | Number of columns in the spritesheet |
| `drawW` | number | `frameW` | Display width on screen (pixels) |
| `drawH` | number | `frameH` | Display height on screen (pixels) |
| `x` | number | `0` | Pixel position X |
| `y` | number | `0` | Pixel position Y |
| `startTileX` | number | `0` | Initial tile column position |
| `startTileY` | number | `0` | Initial tile row position |
| `speed` | number | `80` | Speed for continuous movement in a Java host, in pixels per second |
| `controllable` | boolean | `false` | Selects the player for `moveHero` and `interact` |
| `animations` | string | `""` | Animation definition string (see below) |
| `startAnim` | string | `""` | Initial animation name |
| `dialogueId` | string | `""` | VNS scenario ID triggered by `interact` action |

---

## Spritesheet Layout

A spritesheet is a single image containing all animation frames arranged in a grid.

```text
┌────┬────┬────┬────┐
│ 0  │ 1  │ 2  │ 3  │  ← Row 0: down frames
├────┼────┼────┼────┤
│ 4  │ 5  │ 6  │ 7  │  ← Row 1: up frames
├────┼────┼────┼────┤
│ 8  │ 9  │ 10 │ 11 │  ← Row 2: left frames
├────┼────┼────┼────┤
│ 12 │ 13 │ 14 │ 15 │  ← Row 3: right frames
└────┴────┴────┴────┘
```

- Each cell has size `frameW` × `frameH`
- Frames are numbered left-to-right, top-to-bottom starting at 0
- `cols` tells the engine how many columns exist per row

### Size Relationship

- `frameW` / `frameH` — the size of each frame **in the image file** (the source rectangle)
- `drawW` / `drawH` — the size **on screen** (can be different for scaling)
- Example: 16×16 pixel art frames drawn at 48×48 = 3x upscale

---

## Animation Definitions

The `animations` property is a comma-separated list of `name:startFrame-endFrame` ranges:

```
animations: "idle_down:0-0,down:0-3,up:4-7,left:8-11,right:12-15"
```

| Definition | Meaning |
|-----------|---------|
| `idle_down:0-0` | Single frame selected at startup |
| `down:0-3` | Frames 0, 1, 2, 3 cycle when walking down |
| `up:4-7` | Frames 4, 5, 6, 7 cycle when walking up |
| `left:8-11` | Frames 8–11 cycle when walking left |
| `right:12-15` | Frames 12–15 cycle when walking right |

### Naming Convention

Movement selects `down`, `up`, `left` or `right`. Name your ranges accordingly. The initial `idle_down` here is selected by `startAnim`. Releasing a key does not automatically select an idle animation.

### Minimal Setup

For a fixed pose in each direction, use one frame per name.

```jes
component Character2D {
  spriteSheet: "assets/characters/knight.png"
  cols: 4
  animations: "down:0,up:4,left:8,right:12"
  startAnim: "down"
}
```

---

## Grid Positioning

Characters can be positioned by **tile coordinates** instead of pixel coordinates:

```jes
startTileX: 5
startTileY: 5
```

The pixel position is calculated as:
```
x = startTileX * gridWidth
y = startTileY * gridHeight
```

The first map with a valid tileset defines the grid. Supplying either tile coordinate then overrides both pixel coordinates, with zero for an omitted axis. Without a map, use `x` and `y`. Tile coordinates alone leave the character at the origin.

---

## Controllable Characters

`controllable: true` selects the player. Each `moveHero` binding moves that player one grid cell per press. Use `up`, `down`, `left` or `right` for `dir`. A successful step also selects the animation of the same name if it exists.

For WASD, change the four key names to `W`, `S`, `A` and `D` in that order. Move `toggleDebug` to another key first so pressing D only moves right. For held-key movement, see [continuous movement in a Java host](../../scripting/jes/systems/jes-input.md#continuous-character-movement).

### Multiple Characters

If multiple characters have `controllable: true`, the last one loaded gets the controls. Non-controllable characters can be moved by:

- AI components (`Ai2D`)
- Timeline actions (`move`, `walkToTile`)
- Java call handlers

---

## NPC Characters

Characters without `controllable: true` are NPCs. Add `dialogueId` to make them interactive:

```jes
entity "elder" {
  component Character2D {
    spriteSheet: "assets/characters/elder.png"
    frameW: 16
    frameH: 16
    cols: 4
    drawW: 32
    drawH: 32
    x: 256
    y: 96
    dialogueId: "elder_intro"
    animations: "down:0-3,up:4-7,left:8-11,right:12-15"
    startAnim: "down"
  }
}
```

Bind `on key "SPACE" do interact`. With the NPC in the tile ahead, this sends `interactNpc` with the NPC name and `dialogueId`. Register a handler to open a dialogue. See [NPC dialogue](../../scripting/jes/integration/jes-bridge.md#pattern-npc-dialogue-trigger).

---

## Camera Follow with Dead Zones

For top-down games, use `cameraFollow` with dead zones to avoid the camera jittering on small movements:

```jes
timeline {
  cameraFollow "hero" {
    lerp: 0.12
    offsetY: -20
    deadZoneW: 80
    deadZoneH: 60
  }
}
```

The camera stays still while the target and its offset are inside the dead zone. On each axis with a positive dead zone, it follows the nearest edge directly.

---

## Full Example: Village with NPCs

```jes
scene "Village" {
  tileset "grid" { tileW: 32 tileH: 32 }
  map "field" { tileset: "grid" }

  entity "hero" {
    component Character2D {
      spriteSheet: "assets/characters/knight.png"
      frameW: 16
      frameH: 16
      cols: 4
      drawW: 32
      drawH: 32
      x: 160
      y: 256
      speed: 90
      controllable: true
      animations: "idle_down:0-0,down:0-3,up:4-7,left:8-11,right:12-15"
      startAnim: "idle_down"
    }
  }

  entity "villager_a" {
    component Character2D {
      spriteSheet: "assets/characters/villager.png"
      frameW: 16
      frameH: 16
      cols: 4
      drawW: 32
      drawH: 32
      x: 256
      y: 160
      dialogueId: "villager_gossip"
      animations: "down:0-3,up:4-7,left:8-11,right:12-15"
      startAnim: "down"
    }
    component Ai2D {
      type: "patrol"
      patrolRadius: 48
      patrolIntervalMs: 3000
      moveSpeed: 25
    }
  }

  entity "shopkeeper" {
    component Character2D {
      spriteSheet: "assets/characters/merchant.png"
      frameW: 16
      frameH: 16
      cols: 4
      drawW: 32
      drawH: 32
      x: 384
      y: 192
      dialogueId: "shop_menu"
      animations: "down:0-3"
      startAnim: "down"
    }
  }

  on key "UP" do moveHero { dir: "up" }
  on key "DOWN" do moveHero { dir: "down" }
  on key "LEFT" do moveHero { dir: "left" }
  on key "RIGHT" do moveHero { dir: "right" }
  on key "SPACE" do interact
  on key "D" do toggleDebug

  timeline {
    cameraFollow "hero" { lerp: 0.12 offsetY: -10 }
  }
}
```

---

## Key Takeaways

1. `Character2D` combines spritesheet rendering with grid-aware movement
2. Spritesheets use `frameW`/`frameH`/`cols` to define the frame grid
3. Animations are defined as `"name:startFrame-endFrame"` comma-separated strings
4. `controllable: true` selects the player. Bind keys to `moveHero` to move that character.
5. `dialogueId` enables NPC interaction via the `interact` input action
6. `cameraFollow` with `lerp` and dead zones gives smooth tracking
7. Combine `Character2D` with `Ai2D` for autonomous NPC behavior

---

## Next

- [Tilemap World](07-tilemap-world.md) — tile-based levels with collision and triggers
- [Back to Index](../jes-by-example.md)
