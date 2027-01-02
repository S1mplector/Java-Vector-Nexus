# JES Scenes & Entities

Complete reference for JES scene structure, entity declarations, and the scene lifecycle.

Parser: `modules/scripting/src/main/java/com/jvn/scripting/jes/JesParser.java`
Loader: `modules/scripting/src/main/java/com/jvn/scripting/jes/JesLoader.java`
Runtime: `modules/scripting/src/main/java/com/jvn/scripting/jes/runtime/JesScene2D.java`

---

## Scene Block

Every JES file contains one or more scene declarations. The first scene is loaded by default.

```jes
scene "SceneName" {
  // scene contents
}
```

A scene can contain:
- **Tileset declarations** — sprite sheet definitions for tile maps
- **Item declarations** — item database entries
- **Map declarations** — tile map layers with collision and triggers
- **Entity declarations** — visual and logical objects
- **Input bindings** — keyboard/input mappings
- **Timeline blocks** — scripted animation sequences
- **Scene-level properties** — key-value metadata

### Minimal Scene

```jes
scene "Hello" {
  entity "title" {
    component Label2D {
      text: "Hello JES"
      x: 100
      y: 80
      size: 24
      color: rgb(1, 1, 1, 1)
    }
  }
}
```

### Scene with Everything

```jes
scene "FullDemo" {
  // Item database
  item "health_potion" {
    name: "Health Potion"
    type: "consumable"
    maxStack: 10
    healAmount: 50
  }

  // Tileset for maps
  tileset "dungeon" {
    image: "assets/tilesets/dungeon.png"
    tileW: 16
    tileH: 16
    cols: 8
  }

  // Tile map
  map "level1" {
    tileset: "dungeon"
    width: 20
    height: 15
    tileW: 32
    tileH: 32

    layer "ground" {
      data: "maps/level1_ground.csv"
    }
    layer "walls" {
      data: "maps/level1_walls.csv"
      collision: true
    }
    layer "triggers" {
      data: "maps/level1_triggers.csv"
      triggerCall: "warpMap"
      toTileX: 5
      toTileY: 3
    }
  }

  // Entities
  entity "hero" {
    component Character2D {
      spriteSheet: "assets/characters/hero.png"
      frameW: 16
      frameH: 16
      cols: 4
      drawW: 32
      drawH: 32
      startTileX: 3
      startTileY: 5
      speed: 100
      controllable: true
      animations: "idle_down:0-0,down:0-3,up:4-7,left:8-11,right:12-15"
      startAnim: "idle_down"
    }
    component Stats {
      maxHp: 100
      hp: 100
      atk: 15
      def: 8
      speed: 100
    }
    component Inventory {
      slots: 20
      items: "health_potion*3"
    }
  }

  entity "hud" {
    component Label2D {
      text: "HP: 100"
      x: 10
      y: 10
      size: 14
      bold: true
      color: rgb(1, 1, 1, 1)
    }
  }

  // Input bindings
  on key "UP" do moveHero { dir: "up" }
  on key "DOWN" do moveHero { dir: "down" }
  on key "LEFT" do moveHero { dir: "left" }
  on key "RIGHT" do moveHero { dir: "right" }
  on key "D" do toggleDebug
  on key "I" do openInventory
  on key "SPACE" do interact

  // Timeline
  timeline {
    move "hud" { x: 10 y: 6 dur: 300 easing: ease_out_back }
    wait 200
    move "hud" { x: 10 y: 10 dur: 250 easing: ease_in_out_sine }
  }
}
```

---

## Entity Declarations

Entities are named objects composed of one or more components.

```jes
entity "entityName" {
  component ComponentType {
    property: value
    // ...
  }
  component AnotherComponent {
    // ...
  }
}
```

### Entity Naming

- Entity names must be **unique** within a scene.
- Names are used by timeline actions, input handlers, call handlers, and the VN bridge.
- Keep names stable if external code references them.

### Multi-Component Entities

Combine one visual component with data components such as `Stats`. Each visual component creates a separate object. Only the first one registered under a name is available through `scene.find(name)` and timeline targeting.

```jes
entity "warrior" {
  component Character2D {
    spriteSheet: "assets/characters/warrior.png"
    frameW: 16
    frameH: 16
    cols: 4
    drawW: 32
    drawH: 32
    x: 100
    y: 200
    speed: 80
    controllable: true
  }
  component Stats {
    maxHp: 120
    hp: 120
    atk: 20
    def: 12
  }
  component Inventory {
    slots: 10
    items: "sword_iron*1,shield_wood*1"
  }
  component Equipment {
    weapon: "sword_iron"
    shield: "shield_wood"
  }
  component Ai2D {
    type: "patrol"
    patrolRadius: 100
    patrolIntervalMs: 2000
    moveSpeed: 60
  }
}
```

---

## Scene Lifecycle

### Loading

1. `JesTokenizer` tokenizes the source into a `JesToken` stream.
2. `JesParser` builds an AST (`JesAst.Program` with `SceneDecl` nodes).
3. `JesLoader.buildScene()` creates a `JesScene2D` from the AST:
   - Builds the item database
   - Creates tileset lookup and tile maps
   - Instantiates entities with components
   - Registers input bindings
   - Sets the timeline

### Update Loop

Each frame, `JesScene2D.update(deltaMs)` runs:

1. `super.update()` — base scene update (particle emitters, etc.)
2. `world.step()` — physics simulation
3. **Input processing** — checks bindings for key presses
4. **Continuous movement** — handles held WASD and arrow keys when a Java host enables `setContinuousMovementEnabled(true)`
5. **Button/slider interaction** — handles mouse clicks on UI widgets
6. **AI update** — runs AI behavior for all AI-enabled entities
7. **Timeline update** — advances the main sequence and parallel branches to shared action boundaries
8. **Camera follow** — tracks the follow target

### Render

`render(Blitter2D, width, height)` draws visible entities from low to high depth. At equal depth, tilemaps initially come first, followed by the entities in declaration order. Give a HUD a higher depth to keep it in front.

---

## Scene Merging

`loadMerged` takes the first scene from each input and combines them into a single scene. Use distinct entity names across files.

```java
JesScene2D scene = JesLoader.loadMerged(List.of(
    stream1,  // base scene
    stream2   // overlay: entities, bindings, timeline appended
));
```

Merge behavior:
- Items, tilesets, maps, entities, bindings, and timeline actions are **appended**.
- The base scene's name is kept.
- Useful for layering shared content (common HUD, shared items) with level-specific content.

---

## Entity Management at Runtime

### Finding Entities

```java
Entity2D hero = scene.find("hero");
Set<String> allNames = scene.names();
Map<String, Entity2D> snapshot = scene.exportNamed();
```

### Removing Entities

```java
scene.removeEntity("enemy_1");
```

Also removes associated physics bodies and cleans up references.

### Renaming Entities

```java
scene.rename("old_name", "new_name");
```

### Spawn Positions

Every entity's initial position is recorded as its spawn position. The `resetBalls` call restores all entities to their spawn positions.

---

## Scene State Save/Load

`JesScene2D` supports state snapshots for save/load:

```java
// Save
JesSceneState state = scene.saveState();

// Load
scene.loadState(state);
```

State captures:
- Entity positions
- Player name and facing direction
- Stats (HP, MP, ATK, DEF, bonuses)
- Inventories (item counts, slot limits)
- Equipment (slot assignments)

---

## Running a JES Scene

### From CLI

Save the scene as `scripts/demo.jes` inside your project. From the engine checkout, replace `/path/to/game` with the folder containing `jvn.project`. See [Runtime options](../../../runtime/core/runtime.md#cli-options) for Windows and multiple files.

```bash
./jvnw runtime --assets /path/to/game --jes scripts/demo.jes
```

### From VNS

```vns
[jes push scripts/demo.jes label after_game]
```

### From Java

```java
Path script = projectRoot.resolve("scripts/demo.jes");
JesScene2D scene = JesLoader.load(Files.newInputStream(script));
```

---

## Related Docs

- [JES Overview](../overview/jes-scripting.md)
- [Component Reference](components.md)
- [Timeline & Actions](../timeline/jes-timeline.md)
- [Input Bindings](../systems/jes-input.md)
- [Tilemaps & Maps](../systems/jes-tilemaps.md)
