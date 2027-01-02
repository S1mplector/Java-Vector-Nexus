# VNS By Example (JES and Java Integration)

Open a playable JES scene from a story, use its result, animate characters with an inline timeline, and run Java code from a script.

**Difficulty:** Advanced
**Time:** 25 minutes
**Concepts:** `[jes push]`, `[jes replace]`, `return`, inline `timeline {}`, `[java]` blocks, `[plugin]`

---

## The Script

The story opens a small arena scene. The player picks an opponent there, and the story reacts to the result.

Save this as `scripts/story/arena_story.vns`:

```vns
@scenario arena_story
@character narrator ""
@character guide "Guide"

@var gold = 100
@var arena_result = ""
@var arena_score = 0

@label start
guide: Welcome, adventurer! Ready for the arena?

[menu]
> Enter the arena -> arena
> Not yet
  guide: Come back when you're ready.
  [end]
[/menu]

@label arena
[jes push scripts/scenes/arena.jes label arena_done]
[wait 1]

@label arena_done
[if arena_result == "victory"]
  [eval gold = gold + arena_score]
  guide: You won! Here are {arena_score, number} gold.
[elif arena_result == "defeat"]
  guide: You lost. Don't give up!
[else]
  guide: There's no shame in a retreat.
[endif]
narrator: Gold: {gold, number}

> Play again -> arena
> Leave -> leave

@label leave
guide: See you next time!
[end]
```

## The Scene

Save this as `scripts/scenes/arena.jes`:

```jes
scene "Arena" {
  entity "title" {
    component Label2D {
      text: "Choose your opponent"
      x: 60
      y: 120
      size: 28
      bold: true
      color: rgb(1, 1, 1, 1)
    }
  }

  entity "keys" {
    component Label2D {
      text: "1: Slime    2: Dragon    Esc: Retreat"
      x: 60
      y: 170
      size: 18
      color: rgb(0.7, 0.8, 1, 1)
    }
  }

  on key "1" do return { arena_result: "victory" arena_score: 40 }
  on key "2" do return { arena_result: "defeat" arena_score: 5 }
  on key "ESCAPE" do return { arena_result: "retreat" arena_score: 0 }
}
```

Run the story and choose **Enter the arena**. The JES scene fills the window. Press **1**. The story comes back, and the guide gives you 40 gold.

If an error names `arena.jes` instead, check the path in `[jes push]`. It starts at the project folder.

---

## How the Result Comes Back

1. `[jes push]` puts the JES scene on top of the story. The story stays loaded below it.
2. `return` in the JES scene closes that scene. Each property in its braces becomes a variable of the story.
3. The story continues at the label after `label`.

The scene can also choose the label itself: `return { label: "secret_ending" }` overrides the one in `[jes push]`.

> [!IMPORTANT]
> Write `[wait 1]` directly after `[jes push]`. Without it, the story runs on behind the JES scene until the next dialogue line or choice, and repeats those lines after the return. A reward such as `[inc gold 50]` would then be paid twice.

---

## `[jes]` Commands

### `[jes push]` (Open a Scene and Come Back)

```vns
[jes push scripts/scenes/arena.jes]
[jes push scripts/scenes/arena.jes label arena_done]
[jes push scripts/scenes/arena.jes label arena_done with difficulty=hard round=3]
```

| Part | Required | Description |
|------|----------|-------------|
| path | yes | Path to the `.jes` file |
| `label return_label` | no | Where the story continues. Without it, the story continues with the next line |
| `with key=value ...` | no | Values for the scene's `init` handler, which is written in Java |

The values after `with` are fixed. `${variable}` isn't replaced there: `gold=${gold}` passes the text `${gold}`. To start a scene with different settings, push it from different branches:

```vns
[if level >= 5 goto hard_arena]
[jes push scripts/scenes/arena_easy.jes label arena_done]
[wait 1]

@label hard_arena
[jes push scripts/scenes/arena_hard.jes label arena_done]
[wait 1]
```

### `[jes replace]` (Switch for Good)

```vns
[jes replace scripts/scenes/overworld.jes]
```

Closes the story and opens the scene instead. There is no way back to the story, so save everything important first.

### Short Forms

`[jes_push ...]`, `[jes_replace ...]` and `[jes_pop]` do the same as `[jes push ...]`, `[jes replace ...]` and `[jes pop]`.

---

## Inline Timelines

A `timeline` block animates characters inside the story, without a JES scene:

```vns
[show hero center neutral]
timeline {
  move "hero" { x: 120 dur: 400 easing: ease_out_cubic }
  rotate "hero" { deg: 5 dur: 400 }
  playAudio "assets/audio/sfx/whoosh.ogg" { volume: 0.8 }
  wait 400
  rotate "hero" { deg: 0 dur: 200 }
}
hero: Over here!
```

- `"hero"` is the character ID. The character must be on screen
- `x` and `y` count in pixels from the character's usual place. `x: 120` moves 120 pixels to the right, and `x: 0` moves back
- Actions start together. `wait` starts the following ones later
- The story waits until the timeline has finished. Begin the block with `timeline nowait {` to go on at once
- A story has no camera, so `cameraMove` and `cameraZoom` have no effect here. They work in JES scenes

You rarely write these blocks by hand. Put the cursor where the animation should go, press **Ctrl/Cmd+Shift+A**, animate the characters in Puppeteer and choose **Apply & Return**. See the [Puppeteer Editor Guide](../../editor/puppeteer/puppeteer-editor-guide.md#from-a-vns-file-recommended).

| Approach | Best For |
|----------|----------|
| `[jes push]` | Minigames and playable scenes |
| Inline `timeline {}` | An animation used once in the story |
| `[call jes_timeline name]` | An animation saved in Puppeteer and used in several places |

---

## Java in a Script

A `[java]` block runs Java code when the story reaches it. `Vn` gives access to variables and the stage:

```vns
@var hp = 30

@label hit
[java]
int damage = 5 + new java.util.Random().nextInt(6);
Vn.setVar("damage", damage);
Vn.setVar("hp", Math.max(0, Vn.intVar("hp") - damage));
[/java]
narrator: You lose ${damage} HP. ${hp} left.
```

Each run gives a damage between 5 and 10. This is also the way to get random numbers in a story. The [commands reference](../../scripting/vns/language/vns-commands.md) lists what `Vn` can do.

### Calling an Existing Method

`[java Class#method args]` calls a `public static` method:

```text
[java com.jvn.mygame.GameHooks#beginEncounter goblin 3]
```

Only classes whose package begins with `com.jvn.` are allowed. For other classes, the game shows `java: class not allowed`. The class must be part of the engine build, because JVN doesn't compile Java files in a game project.

### Commands from Plugins

To add commands of your own that several projects can use, write a plugin and call it with `[plugin]`:

```text
[plugin studio.inventory.grant key 1]
```

[Plugin authoring](../../plugins/authoring.md) shows how to write one.

---

## Patterns

### A Scene Without a Result

A JES scene can play a cutscene and return by itself at the end of its timeline:

```jes
scene "Opening" {
  entity "title" {
    component Label2D { text: "Chapter One" x: 300 y: 260 size: 40 color: rgb(1, 1, 1, 0) }
  }

  timeline {
    fade "title" { alpha: 1 dur: 1200 }
    wait 1500
    fade "title" { alpha: 0 dur: 800 }
    call "return" {}
  }
}
```

```vns
[jes push scripts/scenes/opening.jes]
[wait 1]
narrator: The adventure begins...
```

### Discoveries as Flags

Return `true` or `false` for things the player can find:

```vns
@label explore
[jes push scripts/scenes/dungeon.jes label dungeon_done]
[wait 1]

@label dungeon_done
[if found_treasure]
  narrator: You found hidden treasure!
  [inc gold 500]
[endif]
```

In the scene, `return { found_treasure: true }` sets the flag.

---

## Key Takeaways

1. `[jes push file.jes label name]` opens a JES scene, and `return { key: value }` brings values back as variables
2. Write `[wait 1]` after `[jes push]`
3. `[jes replace]` switches to JES without a way back
4. An inline `timeline {}` animates characters that are on screen; positions count from their usual place
5. A `[java]` block runs Java code and exchanges values through `Vn.setVar` and `Vn.intVar`
6. `[plugin]` calls commands that a plugin adds

---

## Next

Continue to [Reactive UI with Facets](11-reactive-ui-and-facets.md) to build a variable-driven story overlay.

---

## Related Docs

- [JES By Example](../jes-by-example.md) - build the scenes you open from a story
- [JES and VNS Integration Cookbook](../integration-cookbook.md) - more complete examples, also with Java handlers
- [VNS Interop](../../scripting/vns/integration/vns-interop.md) - all interop commands
- [Back to Index](../vns-by-example.md)
