# JES By Example (VNS Bridge Integration)

Open a challenge from a story, return a score with a key press, and branch on it. This first example needs only two files. Run it from the story in the desktop runtime. Launching the JES file by itself with `--jes` leaves no story to return to.

**Difficulty:** Advanced

## Overview

Put the first block into your entry VNS script and the second into `scripts/arena.jes`. On the challenge screen, **Space** returns 150 points and **L** returns 25. Try both routes. You should see the result and a different response for each score.

## VNS Script

```vns
@scenario story
@character narrator "Narrator"

@label before_game
narrator: Time for a challenge!
[jes push scripts/arena.jes label after_game]
narrator: Waiting for the arena.

@label after_game
narrator: You scored ${arena_score} points in ${arena_rounds} rounds!
[if arena_score >= 100 goto great_ending]
[if arena_score >= 50 goto good_ending]
narrator: Better luck next time.
[jump end]

@label great_ending
narrator: Incredible performance!
[jump end]

@label good_ending
narrator: Well done!
[jump end]

@label end
narrator: Thanks for playing.
```

---

## JES Scene

```jes
scene "Arena" {
  entity "instructions" {
    component Label2D {
      text: "Space to win, L to lose"
      x: 100 y: 150 size: 24
      color: rgb(1, 1, 1, 1)
    }
  }
  on key "SPACE" do return { arena_score: 150 arena_rounds: 1 }
  on key "L" do return { arena_score: 25 arena_rounds: 1 }
}
```

`[jes push]` opens the scene and advances the story command pointer. The story can still process commands up to its next wait, so the line before `@label after_game` gives it somewhere to stop. The return call skips that line by jumping to the label after setting the variables.

## Java Wiring

The runtime installs the `return` handler for a scene launched from VNS. To calculate a score in your own Java host, wire the following handlers to that same scene and replace the two key bindings with `on key "SPACE" do scorePoint` and `on key "L" do endGame`. A standalone Java example does not run automatically when a project loads.

```java
int[] score = {0};
scene.registerCall("scorePoint", props -> {
    score[0] += 10;
    scene.invokeCall("setLabelText", Map.of(
        "target", "instructions",
        "text", "Score: " + score[0] + " (L to finish)"
    ));
});
scene.registerCall("endGame", props -> scene.invokeCall("return", Map.of(
    "arena_score", score[0], "arena_rounds", 1
)));
```

## The `[jes]` Command

### `[jes push]` (Push JES Scene onto Stack)

```vns
[jes push path/to/scene.jes label return_label with key1=value1 key2=value2]
```

| Part | Required | Description |
|------|----------|-------------|
| `push` | yes | Pushes JES scene onto the engine's scene stack (VNS pauses) |
| `path/to/scene.jes` | yes | Path to the JES file (relative to project root) |
| `label return_label` | no | VNS label to jump to when JES scene returns |
| `with key=value ...` | no | Parameters passed to the JES scene's `init` handler |

The VNS scene **pauses** while the JES scene is active. When the JES scene calls `return`, it pops off the stack and VNS resumes.

### `[jes replace]` (Replace VNS with JES)

```vns
[jes replace path/to/scene.jes with key1=value1]
```

Replaces the VNS scene entirely. The VNS scene is **removed** from the stack. There is no automatic return. Use this for permanent transitions (e.g., switching from story mode to gameplay mode).

---

## Launch Parameters

For a custom Java integration, `with` sends key-value pairs to `init` during loading, before the scene goes on the stack. The runtime only sends the call when it has at least one property. Your loader needs to register the handler before the call. A plain JES scene has no `init` function declaration or automatic parameter storage.

```vns
[jes push scripts/arena.jes with difficulty=hard rounds=3 practice=false]
```

```java
scene.registerCall("init", props -> {
    String difficulty = (String) props.get("difficulty");
    int rounds = ((Number) props.get("rounds")).intValue();
    boolean practice = Boolean.TRUE.equals(props.get("practice"));
    System.out.println(difficulty + " / " + rounds + " / practice=" + practice);
});
```

The runtime parses literal numbers and booleans. Other values are text. Do not rely on dialogue interpolation such as `${hp}` in the launch payload.

## Returning Data to VNS

The `return` call handler pops the JES scene and passes data back as VN variables:

```java
scene.invokeCall("return", Map.of(
    "arena_score", "150",
    "arena_rounds", "3",
    "arena_result", "victory"
));
```

After return, VNS has these variables available:

```vns
@label after_game
narrator: Score was ${arena_score}.
[if arena_result == "victory" goto won]
[if arena_result == "defeat" goto lost]
[end]
@label won
narrator: We won!
[end]
@label lost
narrator: Try again.
[end]
```

### Return Keys Become VN Variables

`label` and `goto` select the destination. Every other property becomes a story variable. A returned `label` takes priority over `goto`, then the label from `push`. Without any label, the story continues from its current position.

### Return Without Data

If you just want to pop the JES scene with no data:

```java
scene.invokeCall("return", Map.of());
```

VNS resumes at the `label` specified in the `[jes push]` command (or stays at its current position without a label).

---

## Scene Stack Lifecycle

```text
Stack: [VNS]
  ↓  [jes push arena.jes]
Stack: [VNS (paused), JES:Arena]
  ↓  Player plays the minigame
Stack: [VNS (paused), JES:Arena]
  ↓  JES calls "return"
Stack: [VNS (resumed)]
  ↓  VNS continues at return label
```

### Lifecycle Hooks

| Event | What Happens |
|-------|--------------|
| `push` | VNS pauses (`onPause`), JES loads and enters (`onEnter`) |
| JES active | JES receives `update`/`render` each frame |
| `return` | JES exits (`onExit`), VNS resumes (`onResume`) |
| `replace` | VNS exits (`onExit`), JES enters (`onEnter`) - no return |

---

## Patterns

### Minigame with Score

In the most common pattern, VNS launches a minigame, gets a score back and branches on it:

```vns
[jes push game/fishing.jes label fishing_done with baitType=worm]

@label fishing_done
[if fish_caught > 0 goto caught_fish]
narrator: No luck today.
[jump continue]

@label caught_fish
narrator: You caught ${fish_caught} fish!
[eval gold = gold + fish_caught]
@label continue
narrator: Back to the village.
```

### Exploration with Discovery

VNS launches an exploration scene, gets discovered items/flags back:

```vns
[jes push game/dungeon.jes label dungeon_done]

@label dungeon_done
[if found_treasure == "true" goto treasure]
[if found_secret == "true" goto secret]
narrator: You explored the dungeon but found nothing special.
[jump continue]
@label treasure
narrator: A chest!
[jump continue]
@label secret
narrator: A hidden passage!
@label continue
narrator: Back outside.
```

### Battle with Outcome

```vns
[jes push game/battle.jes label battle_done with enemy=goblin_king hero_hp=100]

@label battle_done
[if battle_result == "victory" goto victory]
[if battle_result == "defeat" goto defeat]
[if battle_result == "flee" goto fled]
[end]
@label victory
narrator: The way is clear.
[end]
@label defeat
narrator: We need a new plan.
[end]
@label fled
narrator: We escaped!
[end]
```

### Cutscene (No Return Data)

Push a purely cinematic JES scene with no data exchange:

```vns
[jes push game/cutscenes/opening.jes label after_cutscene]

@label after_cutscene
narrator: The adventure begins...
```

The JES scene plays its timeline, then calls `return` with an empty map when done.

### Permanent Mode Switch

Use `replace` when there's no going back:

```vns
narrator: The world opens before you.
[jes replace game/overworld.jes with startZone=forest]
```

---

## Passing VN State to JES

For a small set of difficulty levels, branch in VNS and send literal values to a custom host. Keep a waiting line before the return label on each route.

```vns
[if player_level >= 5 goto veteran]
[jes push scripts/shop.jes label shop_done with tier=basic]
narrator: Visiting the shop.
[jump shop_done]
@label veteran
[jes push scripts/shop.jes label shop_done with tier=advanced]
narrator: Visiting the shop.
@label shop_done
narrator: You have ${player_gold} gold remaining.
```

The shop's host code can pass the new balance directly.

```java
scene.invokeCall("return", Map.of(
    "player_gold", remainingGold,
    "items_bought", String.join(",", purchasedItems)
));
```

## Key Takeaways

- Use `push` to keep the story beneath the scene and `replace` to leave it.
- Use `return` to send typed values back to a story. Reserve `label` and `goto` for navigation.
- Use `startVns` to open a new story from JES. [The runtime bridge](../../runtime/core/interop.md) explains which calls exist in each direction.

## Next

Continue to [Particle Effects](11-particle-effects.md) to add ambient emitters and timeline-triggered bursts.

---

## Related Docs

- [VNS-JES Architecture](../../scripting/vns/integration/vns-jes-architecture.md) - full architecture reference
- [Java-JES Cross-Development](../../scripting/vns/integration/java-jes-cross-development.md) - hybrid development guide
- [JES Bridge & Java Hooks](../../scripting/jes/integration/jes-bridge.md) - complete Java API reference
- [Back to Index](../jes-by-example.md)
