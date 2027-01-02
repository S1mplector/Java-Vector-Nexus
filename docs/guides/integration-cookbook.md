# JES ↔ VNS Integration Cookbook

Complete, copy-pasteable code examples for every integration direction between VNS scripts, JES scenes, and Java code. Each recipe includes **all three layers** so you can see how data flows end to end.

Source reference:
- `modules/runtime/src/main/java/com/jvn/runtime/RuntimeVnInterop.java`
- `modules/runtime/src/main/java/com/jvn/runtime/JesVnBridge.java`
- `modules/runtime/src/main/java/com/jvn/runtime/BridgedVnScene.java`
- `modules/scripting/src/main/java/com/jvn/scripting/jes/runtime/JesScene2D.java`
- `modules/core/src/main/java/com/jvn/core/vn/DefaultVnInterop.java`

---

## Quick Reference

| Direction | Trigger | Mechanism |
|-----------|---------|-----------|
| VNS → JES | `[jes push file.jes]` | Scene stack push, `init` call handler |
| JES → VNS | `call "return" { ... }` | Scene stack pop, variables injected |
| JES → VNS (dialogue) | `call "startVns" { ... }` | JesVnBridge, BridgedVnScene |
| VNS → Java | `[java Class#method args]` | Reflection |
| JES → Java | `call "handler"` | registerCall / setActionHandler |
| Java → JES | `JesLoader.load()` + `engine.scenes().push(scene)` | Direct API |
| Java → VNS | `VnScenarioLoader` + `engine.scenes().push(scene)` | Direct API |
| VNS ↔ JES (animation) | `timeline { ... }` | Inline timeline / TimelineRunner |

---

## Recipe 1: VNS Launches a JES Minigame

In the most common pattern, a VNS story launches a JES gameplay scene, gets results back, and continues the narrative.

### VNS Script (`scripts/story/chapter1.vns`)

```vns
@scenario Chapter1
@character narrator ""
@character hero "Yuki"

@charimg hero neutral assets/characters/yuki/neutral.png
@charimg hero happy assets/characters/yuki/happy.png

@background arcade assets/backgrounds/arcade.png

@var best_score = 0

@label start
[bg arcade]
[show hero center neutral]
hero: Time to set a new high score!

# Push a JES scene and stop on a dialogue node until it returns
# "label arcade_done" - where VNS resumes after JES returns
# "with difficulty=hard lives=3" - launch parameters sent to JES
[jes push game/minigames/shooter.jes label arcade_done with difficulty=hard lives=3]
narrator: The game is starting.

# ── VNS resumes here when JES calls "return" ──
@label arcade_done
# JES return props are now VNS variables: ${score}, ${rank}, ${time_ms}
[show hero center happy]
hero: I scored ${score} points! Rank: ${rank}!

[if score > best_score]
  [eval best_score = score]
  [hud New High Score!]
[endif]

narrator: Time spent: ${time_ms}ms
[end]
```

### JES Scene (`game/minigames/shooter.jes`)

```jes
scene "Shooter" {
  entity "bg" {
    component Panel2D { x: 0 y: 0 w: 800 h: 600 fill: rgb(0.02, 0.02, 0.08, 1) }
  }

  entity "player" {
    component Sprite2D {
      image: "assets/minigames/ship.png"
      x: 370 y: 500 w: 60 h: 60
    }
  }

  entity "score_label" {
    component Label2D {
      text: "Score: 0"
      x: 10 y: 10 size: 20 bold: true
      color: rgb(1, 1, 1, 1)
    }
  }

  entity "lives_label" {
    component Label2D {
      text: "Lives: 3"
      x: 680 y: 10 size: 20 bold: true
      color: rgb(1, 0.3, 0.3, 1)
    }
  }

  on key "LEFT" do moveLeft
  on key "RIGHT" do moveRight
  on key "SPACE" do fire
  on key "ESCAPE" do endGame

  timeline {
    playAudio "assets/audio/bgm/arcade.ogg" { volume: 0.6 loop: true bgm: true }
    wait 1000
    call "spawnWave" { count: 5 speed: 80 }
    waitForCall "waveCleared"
    wait 500
    call "spawnWave" { count: 8 speed: 120 }
    waitForCall "waveCleared"
    wait 500
    call "spawnWave" { count: 12 speed: 160 }
    waitForCall "allDone"
  }
}
```

### Java Glue

First test the round trip without a game controller. Replace the shooter timeline with this
block inside its scene. After one second Yuki should report 1200 points and rank A.

```jes
timeline {
  wait 1000
  call "return" { score: 1200 rank: "A" time_ms: 1000 }
}
```

The shooter above is a game design example. Wire movement, fire and exit to your own handlers. To run the waves, a Java host must provide
`spawnWave`, signal `waveCleared` after each of the first two waves, and end the game.
The stock `[jes push]` loader has no callback for installing your own handlers before
`init`. In a custom loader, keep scores in your game controller. For a scene with the
runtime return handler installed, a completion handler can forward its values like this.

```java
scene.registerCall("endGame", props -> {
    int score = ((Number) props.getOrDefault("score", 0)).intValue();
    scene.invokeCall("return", Map.of(
        "score", score,
        "rank", score >= 1000 ? "S" : score >= 500 ? "A" : "B",
        "time_ms", props.getOrDefault("time_ms", 0)
    ));
});
```

### What Happens at Runtime

1. The runtime loads the scene and installs the return handler. If `with` supplied
   properties, it invokes `init` before pushing the scene.
2. VNS can still process commands in the same update. The narrator line stops it
   before it reads a score that has yet to arrive.
3. The scene calls `return`. The runtime copies its values into story variables,
   pops the scene and jumps to `arcade_done`, skipping the waiting line.

---

## Recipe 2: JES Triggers VNS Dialogue

A JES gameplay scene launches a VNS dialogue segment when the player interacts with an NPC, then resumes gameplay after the dialogue ends.

### JES Scene (`game/scenes/town.jes`)

```jes
scene "Town" {
  entity "player" {
    component Character2D {
      controllable: true
      spriteSheet: "assets/characters/hero_walk.png"
      x: 400 y: 300 drawW: 32 drawH: 48
      frameW: 32 frameH: 48
      cols: 4
      animations: "idle:0-0,down:0-3,left:4-7,right:8-11,up:12-15"
      startAnim: "idle"
    }
  }

  entity "npc_elder" {
    component Sprite2D {
      image: "assets/npcs/elder.png"
      x: 500 y: 200 w: 32 h: 48
    }
  }

  on key "UP" do moveHero { dir: "up" }
  on key "DOWN" do moveHero { dir: "down" }
  on key "LEFT" do moveHero { dir: "left" }
  on key "RIGHT" do moveHero { dir: "right" }
  on key "SPACE" do talkToElder
}
```

### Java (NPC Interaction Handler)

For a scene you loaded in Java, attach the bridge once before pushing the scene.
The Space binding in the town sends `talkToElder`. Your game can check which NPC is
nearby before choosing a script.

```java
new JesVnBridge(engine).attach(scene);
scene.registerCall("talkToElder", props -> scene.invokeCall("startVns", Map.of(
    "script", "scripts/dialogue/elder.vns", "label", "greeting")));
scene.registerCall("vnsEnded", props ->
    System.out.println("Finished " + props.get("script")));
```

### VNS Script (`scripts/dialogue/elder.vns`)

```vns
@scenario elder_dialogue
@character narrator ""
@character elder "Elder"

@charimg elder neutral assets/characters/elder/neutral.png
@charimg elder wise assets/characters/elder/wise.png


@label greeting
[show elder center neutral]
elder: Ah, young adventurer. What brings you here?

[menu]
> Ask about the forest
  [show elder center wise]
  elder: The forest to the north is dangerous.
  elder: You'll need at least level 5 to survive.
  elder: Come back when you're ready.

  [jump farewell]

> Ask about the town
  elder: This town has stood for centuries.
  elder: We've weathered many storms.
  [jump farewell]

> Leave
  [jump farewell]
[/menu]

@label farewell
elder: Safe travels, young one.
[hide elder]
[end]
# [end] triggers BridgedVnScene.onExit → JES resumes + "vnsEnded" fires
```

### What Happens at Runtime

The bridge pushes a new story and pauses the town. When the story finishes,
the town resumes and receives `vnsEnded` with the script and optional starting label.
Extra properties on `startVns` do not initialize story variables. For a custom transfer
of inventory or quest state, construct a story as in recipe 5.

---

## Recipe 3: Bidirectional Hub World

A JES overworld where the player can enter VNS story segments and return, with state carried across both directions.

### VNS Hub Entry (`scripts/story/hub.vns`)

```vns
@scenario Hub
@character narrator ""
@character hero "Yuki"

@charimg hero neutral assets/characters/yuki/neutral.png

@background town assets/backgrounds/town.png

@var gold = 500
@var level = 1
@var quests_done = 0

@label start
[bg town]
[show hero center neutral]
narrator: Welcome to the hub town.

[menu]
> Explore the world
  # Launch JES overworld - hero moves around, talks to NPCs, fights
  [jes push game/overworld/town.jes label returned_from_world with gold=500 level=1]
  [wait 1]

> Visit the shop
  [gosub shop_scene]
  [jump start]

> Save
  [save]
  [hud Saved!]
  [jump start]

> Quit
  [end]
[/menu]

# ── JES returns here with updated state ──
@label returned_from_world
# JES set these vars on return:
narrator: Back in town. Gold: ${gold}, Level: ${level}
[if quest_completed]
  [inc quests_done]
  narrator: Quest complete! Total: ${quests_done}
[endif]
[jump start]

@label shop_scene
narrator: The shop is under construction.
[return]
```

### JES Overworld (`game/overworld/town.jes`)

```jes
scene "TownOverworld" {
  entity "player" {
    component Character2D {
      controllable: true
      spriteSheet: "assets/characters/hero_overworld.png"
      x: 400 y: 300 drawW: 32 drawH: 48
      frameW: 32 frameH: 48
      cols: 4
      animations: "idle:0-0,down:0-3,left:4-7,right:8-11,up:12-15"
      startAnim: "idle"
    }
  }

  entity "gold_label" {
    component Label2D {
      text: "Gold: 0"
      x: 10 y: 10 size: 16 bold: true
      color: rgb(1, 0.85, 0, 1)
    }
  }

  entity "quest_npc" {
    component Sprite2D {
      image: "assets/npcs/quest_giver.png"
      x: 600 y: 200 w: 32 h: 48
    }
  }

  on key "UP" do moveHero { dir: "up" }
  on key "DOWN" do moveHero { dir: "down" }
  on key "LEFT" do moveHero { dir: "left" }
  on key "RIGHT" do moveHero { dir: "right" }
  on key "SPACE" do talkToElder
  on key "ESCAPE" do returnToHub
}
```

### Java (Overworld Bridge)

Keep the overworld values in the game controller. Register the `talkToElder` handler from recipe 2 on the overworld too. That conversation
has its own story state. Its completion event identifies the script that ended.
Use an explicit return from the overworld to send results to the hub.

```java
// Inside the controller, with the runtime return handler installed
scene.registerCall("returnToHub", props -> scene.invokeCall("return", Map.of(
    "gold", gold, "level", level, "quest_completed", questCompleted)));
```

To try this without a controller, add a timeline with
`call "return" { gold: 550 level: 2 quest_completed: true }` after a short wait.
Use a short wait after the push, as in recipe 1, to keep story execution
from reaching the result before the scene returns.

---

## Recipe 4: Inline Timeline Animation in VNS

Embed JES-style animation directly in a VNS script for cinematic moments without leaving the VN scene.

### VNS Script

```vns
@scenario cutscene
@character narrator ""
@character hero "Yuki"

@charimg hero neutral assets/characters/yuki/neutral.png
@charimg hero determined assets/characters/yuki/determined.png

@background cliff assets/backgrounds/cliff_edge.png

@label start
[bg cliff]
[char hero global on]
[show hero center neutral]
narrator: The wind howled at the cliff's edge.

timeline {
  move "hero" { x: -540 dur: 0 }
  wait 50
  move "hero" { x: 0 dur: 600 easing: ease_out_cubic }
  playAudio "assets/audio/sfx/footsteps_run.ogg" { volume: 0.7 }
}

[show hero center determined]
hero: I made it!

# Move the hero closer as the wind picks up
timeline {
  scale "hero" { sx: 1.1 sy: 1.1 dur: 500 }
  playAudio "assets/audio/sfx/wind_strong.ogg" { volume: 0.8 }
}

[wait 600]
narrator: The view was breathtaking.

# Reset the scale
timeline {
  scale "hero" { sx: 1 sy: 1 dur: 400 }
}
[wait 500]

[end]
```

### When to Use Inline Timelines vs JES Push

| Approach | Best For |
|----------|----------|
| Inline `timeline {}` | Character scaling, slides, audio cues **within VNS** |
| `[jes push]` | Full gameplay, physics, input handling, complex scenes |
| Puppeteer export | Pre-authored complex animations (many entities, many keyframes) |

---

## Recipe 5: Java Creates Both JES and VNS Scenes

For maximum control, Java code can create, configure, and push both scene types.

### Creating and Pushing a JES Scene

These fragments run inside a Java host with an `Engine engine`. Handle loading
exceptions at the call site. Attach the bridge to enable `startVns` and timeline audio.

```java
JesScene2D scene = JesLoader.load(Files.newInputStream(Path.of("game/scenes/puzzle.jes")));
new JesVnBridge(engine).attach(scene);
scene.registerCall("puzzleSolved", props -> scene.invokeCall("startVns", Map.of(
    "script", "scripts/rewards/puzzle_complete.vns")));
engine.scenes().push(scene);
```

### Creating and Pushing a VNS Scene

When the reward script needs the puzzle score, set it directly before pushing.
This example assumes the host provides an audio facade and an integer score.

```java
String script = "scripts/rewards/puzzle_complete.vns";
VnScenario scenario = new VnScenarioLoader().load(script);
VnScene reward = new VnScene(scenario);
reward.getState().setSourceScriptName(script);
reward.getState().setVariable("score", score);
reward.setInterop(new RuntimeVnInterop(engine));
reward.setAudioFacade(audio);
engine.scenes().push(reward);
```

The host owns the lifetime of this plain `VnScene`. Use the bridge for automatic
return to a paused JES scene.

---

## Recipe 6: Merged JES Scenes for Modular Content

Load multiple JES files into one scene to combine shared HUD elements, shared items and level-specific content.

### File Structure

```text
game/
├── shared/
│   ├── common_hud.jes        # HP bar, gold counter, minimap
│   ├── common_items.jes      # Item definitions, equipment
│   └── common_input.jes      # Shared input bindings
├── levels/
│   ├── dungeon_floor1.jes    # Level geometry, enemies, triggers
│   └── dungeon_floor2.jes
```

### Java (Merged Loading)

```java
JesScene2D scene = JesLoader.loadMerged(List.of(
    getResource("game/shared/common_hud.jes"),
    getResource("game/shared/common_items.jes"),
    getResource("game/shared/common_input.jes"),
    getResource("game/levels/dungeon_floor1.jes")
));

// All entities, bindings, items, and timelines are merged
// Register handlers that work across all merged content
scene.registerCall("init", props -> {
    initHud(scene);
    initInventory(scene);
    initLevel(scene);
});

engine.scenes().push(scene);
scene.invokeCall("init", Map.of());
```

### `common_hud.jes`

```jes
scene "HUD" {
  entity "hp_bar_bg" {
    component Panel2D { x: 10 y: 10 w: 200 h: 20 fill: rgb(0.3, 0, 0, 0.8) }
  }
  entity "hp_bar" {
    component Panel2D { x: 10 y: 10 w: 200 h: 20 fill: rgb(0.8, 0.1, 0.1, 1) }
  }
  entity "gold_text" {
    component Label2D { text: "Gold: 0" x: 10 y: 40 size: 16 color: rgb(1, 0.85, 0, 1) }
  }
}
```

### `dungeon_floor1.jes`

```jes
scene "DungeonFloor1" {
  entity "player" {
    component Character2D {
      controllable: true
      spriteSheet: "assets/characters/hero.png"
      x: 100 y: 300 drawW: 32 drawH: 48
      frameW: 32 frameH: 48
    }
    component PhysicsBody2D { shape: "box" w: 28 h: 44 }
    component Stats { hp: 100 maxHp: 100 atk: 15 def: 8 }
    component Inventory {}
  }

  entity "enemy_goblin" {
    component Character2D {
      spriteSheet: "assets/enemies/goblin.png"
      x: 500 y: 300 drawW: 32 drawH: 32
      frameW: 32 frameH: 32
    }
    component PhysicsBody2D { shape: "box" w: 28 h: 28 }
    component Stats { hp: 30 maxHp: 30 atk: 8 def: 3 }
    component Ai2D { type: "chase" target: "player" moveSpeed: 60 aggroRange: 200 }
  }

  on key "UP" do moveHero { dir: "up" }
  on key "DOWN" do moveHero { dir: "down" }
  on key "LEFT" do moveHero { dir: "left" }
  on key "RIGHT" do moveHero { dir: "right" }
  on key "SPACE" do attack
  on key "I" do openInventory
  on key "ESCAPE" do returnToVns

  timeline {
    playAudio "assets/audio/bgm/dungeon.ogg" { volume: 0.5 loop: true bgm: true }
  }
}
```

---

## Recipe 7: Event-Driven JES with VNS Cutscenes

A JES scene where specific gameplay events trigger VNS cutscenes mid-gameplay.

### JES Scene

```jes
scene "BossArena" {
  entity "player" {
    component Character2D { spriteSheet: "assets/characters/hero.png" x: 150 y: 300 }
    component Stats { hp: 100 maxHp: 100 atk: 20 def: 10 }
  }

  entity "boss" {
    component Character2D { spriteSheet: "assets/characters/boss.png" x: 450 y: 300 }
    component Stats { hp: 500 maxHp: 500 atk: 30 def: 15 }
    component Ai2D { type: "guard" target: "player" moveSpeed: 40 aggroRange: 300 attackRange: 50 }
  }

  timeline {
    playAudio "assets/audio/bgm/boss.ogg" { volume: 0.8 loop: true bgm: true }
  }
}
```

### Java (Phase Transitions)

Install this handler once on the bridged scene. The boss controller should invoke
`phaseTwo` once as HP crosses half its maximum. Track the phase in the controller
so a later update below the threshold cannot open the same cutscene again.

```java
String cutscene = "scripts/boss/phase2_cutscene.vns";
scene.registerCall("phaseTwo", props -> scene.invokeCall("startVns",
    Map.of("script", cutscene, "label", "phase2")));
scene.registerCall("vnsEnded", props -> {
    if (cutscene.equals(props.get("script")) && scene.getStats("boss") != null) {
        scene.getStats("boss").setAtk(45);
    }
});
```

### VNS Cutscene (`scripts/boss/phase2_cutscene.vns`)

```vns
@scenario boss_phase2
@character narrator ""
@character boss "Dragon King"

@charimg boss angry assets/characters/boss/angry.png

@label phase2
[screen shake 16 800]
[sfx assets/audio/sfx/roar.ogg]

[show boss center angry]
boss: You think you can defeat me?!
[screen flash 0.7 300 255 100 0]
boss: I'll show you TRUE POWER!

[wait 500]
[hide boss]
narrator: The Dragon King's eyes burned with fury.
[end]
# JES resumes automatically → "vnsEnded" fires
```

---

## Recipe 8: JesVnBridge, Launching VNS from JES (Full API)

The `JesVnBridge` is the runtime bridge that JES scenes use to launch VNS segments. Here's the complete API with examples.

### startVns (Push)

Use the call registered by `JesVnBridge.attach(scene)`. The runtime already attaches
the bridge to scenes it opens. The Java method that handles this call is private.

```java
scene.invokeCall("startVns", Map.of(
    "script", "scripts/dialogue/intro.vns", "label", "greeting"));
```

### startVns (Replace)

```java
scene.invokeCall("startVns", Map.of(
    "script", "scripts/story/finale.vns", "replace", true));
```

### Lifecycle Hooks

With a push, `popOnExit` defaults to true. With a replacement the scene is gone and
the story stays by default. On exit, the bridge calls `vnsEnded` with `script` and,
if supplied, `label`. For an example of handling this event, see recipe 7.

---

## Recipe 9: Passing Complex State Across Boundaries

### VNS → JES (Multiple Parameters)

Supply literal values after `with`. The runtime does not expand `${player_name}`
here. To choose different parameters, branch before the push or set up a
Java-controlled scene.

```vns
[jes push game/battle.jes label after_battle with name=Yuki level=5 weapon=flame_sword party=3]
[wait 1]
```

### JES Init Handler

```java
scene.registerCall("init", props -> {
    String name = (String) props.getOrDefault("name", "Hero");
    int level = Integer.parseInt(String.valueOf(props.getOrDefault("level", "1")));
    String weapon = (String) props.getOrDefault("weapon", "basic_sword");
    int partySize = Integer.parseInt(String.valueOf(props.getOrDefault("party", "1")));
    
    setupPlayer(name, level, weapon);
    spawnPartyMembers(partySize);
});
```

### JES → VNS (Rich Return Data)

```java
scene.invokeCall("return", Map.of(
    "battle_result", victory ? "victory" : "defeat",
    "damage_dealt", totalDamage,
    "damage_taken", damageTaken,
    "items_found", itemsFound,
    "gold_earned", goldEarned,
    "exp_earned", expEarned,
    "turns_taken", turnCount,
    "party_survived", partySurvived
));
```

### VNS Processes Return Data

Initialize `gold` and `exp` before the battle. Use `[eval]` to add values from variables. The delta in `[inc]` must be a numeric literal.

```vns
@label after_battle
[if battle_result == "victory"]
  narrator: Victory! You dealt ${damage_dealt} damage in ${turns_taken} turns.
  [eval gold = gold + gold_earned]
  [eval exp = exp + exp_earned]
  
  [if items_found > 0]
    narrator: You found ${items_found} items!
  [endif]
  
  [if !party_survived]
    narrator: But some party members fell in battle...
  [endif]
[else]
  narrator: Defeat. You took ${damage_taken} damage.
  [dec gold 50]
  narrator: Lost 50 gold.
[endif]
```

---

## Recipe 10: Registered Timeline from Puppeteer in VNS

Use Puppeteer-authored animations inside VNS via the timeline registry.

### Register Timeline from Java

```java
// Load timeline data (exported from Puppeteer)
TimelineData data = TimelineDataParser.parse("hero_entrance",
    Files.readString(Path.of("scripts/timelines/hero_entrance.jes")));

// Register in the global registry
TimelineRegistry.register(data);
```

### Use in VNS

```vns
@label dramatic_entrance
[bg throne_room]
narrator: The doors burst open.

# Play a registered timeline animation
[show hero center determined]
[call jes_timeline hero_entrance wait]
hero: I've come to end this.
```

### Use in JES

The next example requires a host to register `playTimeline` and `beginDialogue` as custom calls.

```jes
timeline {
  call "playTimeline" { name: "hero_entrance" }
  wait 800
  call "beginDialogue" {}
}
```

---

## Data Type Quick Reference

For `with` parameters the runtime parses simple values before calling the handler.

| Source token | Java value | Reading the value |
|---|---|---|
| `difficulty=hard` | String | `String.valueOf(props.get("difficulty"))` |
| `level=5` | Number | `((Number) props.get("level")).intValue()` |
| `ratio=1.5` | Double | `((Number) props.get("ratio")).doubleValue()` |
| `flag=true` | Boolean | `Boolean.TRUE.equals(props.get("flag"))` |

On return the runtime copies the supplied objects into VNS, except for the
routing keys `label` and `goto`. Pass a number for a score and a Boolean for a flag.

---

## Error Handling Patterns

### Missing JES Script

```vns
[jes push game/nonexistent.jes label fallback]
# If the file doesn't exist: warning logged, execution continues at next line
```

### Missing Return Label

```java
// If the label doesn't exist in VNS: warning logged, VNS resumes at current position
scene.invokeCall("return", Map.of("label", "nonexistent_label", "score", "100"));
```

### Missing Call Handler

```jes
call "unregistered_handler" { key: "value" }
// If no handler registered and no actionHandler fallback: silently ignored
```

### Defensive Java Handler

```java
scene.registerCall("init", props -> {
    // Always use getOrDefault with sensible fallbacks
    String difficulty = String.valueOf(props.getOrDefault("difficulty", "normal"));
    
    int level;
    try {
        level = Integer.parseInt(String.valueOf(props.getOrDefault("level", "1")));
    } catch (NumberFormatException e) {
        level = 1;
    }
    
    double speed;
    try {
        speed = Double.parseDouble(String.valueOf(props.getOrDefault("speed", "100")));
    } catch (NumberFormatException e) {
        speed = 100.0;
    }
});
```

---

## Related Docs

- [VNS By Example (JES Integration)](vns-by-example/10-jes-and-java-integration.md) - tutorial walkthrough
- [JES By Example (VNS Bridge)](jes-by-example/10-vns-bridge.md) - tutorial walkthrough
- [VNS ↔ JES Architecture](../scripting/vns/integration/vns-jes-architecture.md) - internal architecture
- [Java + JES Cross Development](../scripting/vns/integration/java-jes-cross-development.md) - hybrid development
- [JES Bridge & Java Hooks](../scripting/jes/integration/jes-bridge.md) - JES-side API reference
- [VNS Interop](../scripting/vns/integration/vns-interop.md) - VNS-side interop reference
- [Puppeteer JES DSL](../editor/puppeteer/puppeteer-jes-dsl.md) - timeline animation reference
