# JES VN Bridge & Java Hooks

Complete reference for integrating JES scenes with VNS scripts and Java code, including call handlers, the VN bridge, scene return, and runtime extensibility.

Runtime: `modules/scripting/src/main/java/com/jvn/scripting/jes/runtime/JesScene2D.java`
Bridge: `modules/runtime/src/main/java/com/jvn/runtime/JesVnBridge.java`

---

## Call Handlers

Call handlers are the primary extensibility mechanism in JES. They are named functions invoked by timeline `call` actions, input bindings, triggers, physics events, AI callbacks, and UI widgets.

### Registering from Java

```java
scene.registerCall("handlerName", props -> {
    // props is Map<String, Object>
    String value = (String) props.get("key");
    double number = ((Number) props.get("amount")).doubleValue();
    // ... custom logic ...
});
```

### Invoking from Timeline

```jes
call "handlerName" { key: "wave" amount: 3 }
```

### Invoking from Java

```java
scene.invokeCall("handlerName", Map.of("key", "wave", "amount", 3));
```

### Built-in Call Handlers

| Handler | Description |
|---------|-------------|
| `warpMap` | Teleport player to tile/position |
| `useItem` | Use an inventory consumable |
| `giveItem` | Add item(s) to entity inventory |
| `takeItem` | Remove item(s) from entity inventory |
| `equipItem` | Equip an item to a slot |
| `unequipItem` | Remove equipment from a slot |
| `attack` | Apply damage between entities |
| `setLabelText` | Update a Label2D's text |
| `removeEntity` | Remove an entity from the scene |
| `resetBalls` | Reset all entities to spawn positions |
| `pocketBall` | Remove the entity named by `other` and update the score |

---

## Action Handler

For input binding actions that aren't handled by built-in actions, register a global action handler:

```java
scene.setActionHandler((action, props) -> {
    switch (action) {
        case "openInventory" -> showInventoryScreen();
        case "castSpell" -> handleSpellCast(props);
        case "openMap" -> toggleWorldMap();
    }
});
```

For custom key bindings this handler takes priority over `registerCall`. For timeline calls the named handler takes priority. See [input bindings](../systems/jes-input.md#custom-action-handlers).

```jes
on key "I" do openInventory
on key "M" do openMap
on key "Q" do castSpell { spellId: "fireball" }
```

---

## Timeline Audio

The game plays `playAudio` and `stopAudio` timeline actions through its audio backend. When you host a scene yourself, connect your own player:

```java
scene.setAudioHandler((action, props) -> {
    if ("playAudio".equals(action)) {
        audioEngine.play((String) props.get("id"));
    }
});
```

`props` holds the track as `id` and the properties written in the script. If the scene has an action handler, that handler receives these actions instead.

---

## VN Bridge

The VN bridge enables bidirectional communication between VNS scripts and JES scenes.

### Launching JES from VNS

```vns
[jes push game/minigames/puzzle.jes label after_puzzle]
[jes push game/minigames/arena.jes label after_arena with difficulty=hard round=3]
```

- `push` - launches JES scene, preserving VN state on a stack
- `label` - VNS label to jump to when JES returns
- `with k=v` - properties passed as launch parameters

### Returning from JES to VNS

Inside a JES scene, use `call "return"` to pop back to VNS:

```jes
call "return" { label: "after_game" score: 1500 rank: "S" }
```

**Return behavior:**
1. Copies all props except `label` and `goto` into story variables.
2. Pops the JES scene from the stack.
3. Jumps to `label`, then `goto` if `label` was absent, then the label supplied with `push`. Without a destination, the story keeps its current position.

In a scene opened from VNS, `call "vns"` aliases `call "return"`. A scene launched directly with `--jes` has no `return` handler and uses `vns` to start a story. Use `startVns` to launch a story unambiguously.

```jes
call "vns" { label: "after_boss" victory: true }
```

### End-to-End Example

[VNS Bridge Integration](../../../guides/jes-by-example/10-vns-bridge.md) includes both files for a challenge that returns different scores on two keys. Run the story first. For a return to work, the JES scene must be on top of the stack and the story must still be underneath.

To start a new dialogue in a JES game, put this call in the scene timeline.

```jes
timeline {
  call "startVns" { script: "scripts/story/elder.vns" label: "greeting" }
  waitForCall "vnsEnded"
}
```

The bridge pauses JES and normally closes the story at its end. The `vnsEnded` event supplies `script` and the optional starting `label`. To pass story variables back to a Java host, add a separate handler. See [Runtime interop](../../../runtime/core/interop.md) for `replace` and `popOnExit`.

### Launch Properties

Properties passed with `with k=v` in the VNS `[jes push]` command are available as an `init` call:

```java
scene.registerCall("init", props -> {
    String difficulty = (String) props.getOrDefault("difficulty", "normal");
    int round = ((Number) props.getOrDefault("round", 1)).intValue();
    setupDifficulty(difficulty, round);
});
```

Register this handler in your Java loader before dispatching `init`. The runtime dispatches it only for nonempty properties, before pushing the scene. Booleans and numbers keep their types. A plain scene does not store these values as variables.

## Script Variables

Keep game-specific counters in the host and pass the results explicitly when returning from a pushed scene.

```java
int[] score = {0};
scene.registerCall("hit", props -> score[0] += 10);
scene.registerCall("finish", props -> scene.invokeCall("return", Map.of("score", score[0])));
```

## Scene Stack Operations

Each command below is a separate example. `push` keeps the story underneath. `replace` removes it. `pop` closes the current top scene. `call` only reaches a JES scene on top.

```vns
[jes push game/scenes/minigame.jes label after]
[jes replace game/scenes/boss.jes]
[jes pop]
[jes call spawnWave count=5]
```

A Java host can push a scene directly. This gives it story launch and audio support. Add your own return handler when bypassing `RuntimeVnInterop`.

```java
JesScene2D scene = JesLoader.load(inputStream);
new JesVnBridge(engine).attach(scene);
scene.registerCall("finish", props -> {
    if (engine.scenes().peek() == scene) engine.scenes().pop();
});
engine.scenes().push(scene);
```

## Merged Scene Loading

Load multiple JES files into a single scene (useful for shared content):

```java
JesScene2D scene = JesLoader.loadMerged(List.of(
    getResource("shared/common_items.jes"),    // shared item database
    getResource("shared/common_hud.jes"),      // shared HUD entities
    getResource("levels/dungeon_floor1.jes")   // level-specific content
));
```

The loader takes the first scene from each input, skips null inputs and scripts without scenes, and appends items, tilesets, maps, entities, bindings and timeline actions in order. Duplicate item IDs keep the first definition.

---

## Practical Patterns

### Pattern: Minigame with Difficulty Scaling

```vns
# VNS side
[jes push game/minigames/target.jes label target_done with difficulty=hard timeLimit=30]
narrator: Waiting for the challenge.

@label target_done
narrator: Score: ${score}. Time bonus: ${timeBonus}.
```

```java
// JES side: init handler
scene.registerCall("init", props -> {
    String diff = (String) props.getOrDefault("difficulty", "normal");
    double timeLimit = ((Number) props.getOrDefault("timeLimit", 60)).doubleValue();
    
    int targetCount = switch (diff) {
        case "easy" -> 5;
        case "hard" -> 15;
        default -> 10;
    };
    spawnTargets(targetCount);
    startTimer(timeLimit);
});
```

### Pattern: NPC Dialogue Trigger

```jes
// In the JES scene
on key "SPACE" do interact
```

```java
// Java hook
scene.registerCall("interactNpc", props -> {
    String npc = (String) props.get("npc");
    String dialogueId = (String) props.get("dialogueId");
    
    if (dialogueId != null) {
        // Switch to VNS dialogue
        Map<String, Object> returnProps = Map.of(
            "label", dialogueId,
            "npc", npc
        );
        scene.invokeCall("vns", returnProps);
    }
});
```

### Pattern: Event-Driven Timeline

```jes
timeline {
  // Wait for player to reach a location
  waitForCall "reachedTreasure"
  
  // Play treasure opening animation
  playAudio "assets/audio/sfx/chest_open.ogg"
  fade "chest_lid" { alpha: 0 dur: 300 }
  emitParticles "sparkles" { count: 30 }
  
  // Wait for player to collect
  waitForCall "collectedTreasure"
  
  // Return to VNS
  call "return" { label: "after_treasure" foundItem: "legendary_sword" }
}
```

---

## Related Docs

- [JES Overview](../overview/jes-scripting.md)
- [Timeline & Actions](../timeline/jes-timeline.md) - `call`, `waitForCall`
- [Input Bindings](../systems/jes-input.md) - action handlers
- [Scenes & Entities](../scene/jes-scenes-entities.md) - scene lifecycle
- [VNS Interop & Integration](../../vns/integration/vns-interop.md) - VNS side of the bridge
