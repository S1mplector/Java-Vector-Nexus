# VNS By Example — Script Structure

Organize large visual novels with subroutines, includes, multi-file projects, and arc-based navigation.

**Difficulty:** Advanced
**Time:** 20 minutes
**Concepts:** `[gosub]`/`[return]`, `@include`, story arcs, `[goto Arc:label]`, `[load]`, multi-file project layout

---

## The Script

```vns
@scenario chapter1
@include common/characters.vns

@label start
[bg school]
[show hero center neutral]
narrator: A new day begins.

hero: I should check in with everyone.

[menu]
> Talk to Sakura -> continue
  [gosub sakura_chat]
  hero: That was nice.
> Visit the library -> continue
  [gosub library_visit]
  hero: Time well spent.
[/menu]

@label continue
narrator: The day moved on.
[goto Chapter2:start]

# --- Subroutines ---

@label sakura_chat
[show friend left happy]
friend: Hey Yuki!
hero: Hey Sakura!
friend: Want to grab lunch later?
hero: Sure!
[hide friend]
[return]

@label library_visit
[bg library]
narrator: The library was quiet as always.
hero: Let me find that book.
[bg school]
[return]
```

---

## Subroutines (`[gosub]` / `[return]`)

Subroutines let you write reusable script sections that can be "called" and "returned from" — like functions.

```vns
[gosub shared_cutscene]
narrator: Back from the cutscene.
[end]

@label shared_cutscene
narrator: This is a reusable cutscene.
[return]
```

### How It Works

1. `[gosub label]` pushes the current position onto the **call stack** and jumps to the label
2. The subroutine runs normally
3. `[return]` pops the call stack and resumes at the line after the `[gosub]`

Put subroutines after the end of the story, behind an `[end]`, `[jump]` or `[goto]`. Otherwise the story runs into them. A `[return]` without a `[gosub]` does nothing, and the story continues with the next line.

### `[gosub]` vs `[jump]`

| Command | Saves Position | Returns | Use Case |
|---------|---------------|---------|----------|
| `[jump]` | No | No — one way | Permanent navigation |
| `[gosub]` | Yes | Yes — via `[return]` | Reusable subroutines |

### Nesting

Subroutines can call other subroutines:

```vns
[gosub routine_a]
[end]

@label routine_a
narrator: In routine A.
[gosub routine_b]
narrator: Back in routine A.
[return]

@label routine_b
narrator: In routine B.
[return]
```

The call stack handles nesting automatically.

### `[call label]` (Legacy Form)

`[call label]` is the legacy alias for `[gosub label]`. Both push onto the call stack and return via `[return]`. Prefer `[gosub]` for clarity — `[call provider payload]` is a separate command for interop.

---

## Includes (`@include`)

`@include` inserts another file at this place, as if you had pasted its text:

```vns
@include common/characters.vns
@include common/backgrounds.vns
```

JVN looks for the file next to the including script first, and then in the project's scripts. A path that begins with `/` starts at the `scripts/` folder. So in a Writing Project, every script can use `@include /definitions/characters.vns`.

### What Gets Included

Everything: declarations, variables, labels, dialogue and commands.

- Include files with declarations at the top of the script
- Include files with labels and dialogue at the end, behind an `[end]`, `[jump]` or `[goto]`. At the top, their dialogue would play first
- An included file must not have a `@scenario` line, because a script can have only one
- Labels share one namespace. A label that exists in both files is an error

### Include File Example

```vns
# common/characters.vns
@character narrator ""
@character hero "Yuki"
@character friend "Sakura"
@character rival "Takeshi"

@charimg hero neutral assets/characters/yuki/neutral.png
@charimg hero happy assets/characters/yuki/happy.png
@charimg hero sad assets/characters/yuki/sad.png
@charimg friend neutral assets/characters/sakura/neutral.png
@charimg friend happy assets/characters/sakura/happy.png
@charimg rival neutral assets/characters/takeshi/neutral.png
@charimg rival smug assets/characters/takeshi/smug.png

@background school assets/backgrounds/school_hallway.png
@background park assets/backgrounds/park_bench.png
@background library assets/backgrounds/library.png
```

---

## Multi-File Project Structure

### Recommended Layout

```text
scripts/
├── story/
│   ├── prologue.vns
│   ├── chapter1.vns
│   ├── chapter2.vns
│   ├── route_a/
│   │   ├── route_a_part1.vns
│   │   └── route_a_ending.vns
│   ├── route_b/
│   │   ├── route_b_part1.vns
│   │   └── route_b_ending.vns
│   └── common/
│       ├── characters.vns
│       ├── backgrounds.vns
│       └── shared_scenes.vns
└── extras/
    └── bonus_content.vns
```

### Navigation Between Files

#### `[goto Arc:label]`

Jump to a label in a different script:

```vns
[goto Chapter2:start]
[goto RouteA:branch_point]
[goto Epilogue:conclusion]
```

The name before the colon is an **arc**. Arcs are listed in `config/story/story.storymap`, where each one has a script and a label to begin with:

```text
arc "Chapter1" script "scripts/story/chapter1.vns" entry "start" cluster "Main" at 40,80
arc "Chapter2" script "scripts/story/chapter2.vns" entry "start" cluster "Main" at 320,80

link Chapter1:ending -> Chapter2:start
```

You don't have to type these lines. Open the **Story Map** in the editor and drag the `.vns` files onto it. [Story Map](../../editor/sidebars/left/sidebar-story-timeline.md) describes the panel.

If the game shows `vns goto Chapter2:start failed`, the arc is missing from the Story Map or its name is spelled differently.

#### `[load path]`

Load a script by its path and play it from the top. This needs no arc:

```vns
[load scripts/story/chapter2.vns]
```

### Arc Names and `@scenario` Names

`[goto]` uses the arc name from the Story Map, not the `@scenario` name inside the file. Give both the same name, so that you don't have to remember which is which.

---

## Patterns

### Shared Event Library

Keep reusable events in one file and call them via subroutines:

`common/shared_scenes.vns`:

```vns
@label common_save_prompt
narrator: Would you like to save?
[menu]
> Yes
  [save]
> No
[/menu]
[return]
```

`chapter1.vns` includes it at the end, behind the `[goto]`:

```vns
@scenario Chapter1
@include common/characters.vns

@label midpoint
narrator: A good stopping point.
[gosub common_save_prompt]
narrator: Continuing...
[goto Chapter2:start]

@include common/shared_scenes.vns
```

`[save]` makes a quick save and shows "Saved", or an error if it failed.

### Chapter Transitions

```vns
# chapter1.vns
@scenario Chapter1

@label ending
[bgm_fadeout 2000]
[ui hide]
[transition FADE 1500]
[wait 1000]
[hud End of Chapter 1]
[wait 2000]
[goto Chapter2:start]
```

### Route Branching Across Files

```vns
# prologue.vns
@scenario Prologue
@var route = ""
@var affinity_sakura = 0
@var affinity_takeshi = 0

@label route_decision
[if affinity_sakura > affinity_takeshi]
  [set route "sakura"]
[elif affinity_takeshi > affinity_sakura]
  [set route "takeshi"]
[else]
  [set route "common"]
[endif]

[if route == "sakura" goto load_sakura]
[if route == "takeshi" goto load_takeshi]
[goto CommonRoute:start]

@label load_sakura
[goto SakuraRoute:start]

@label load_takeshi
[goto TakeshiRoute:start]
```

### Hub World

A central script that the player returns to:

```vns
@scenario Hub
@include common/characters.vns

@label start
[bg hub_town]
[show hero center neutral]
narrator: Where to next?

[menu]
> North Gate → Forest
  [goto ForestChapter:start]
> East Road → Mountains
  [goto MountainChapter:start]
> Tavern -> start
  [gosub tavern_scene]
> Save Game -> start
  [save]
[/menu]

@label tavern_scene
[bg tavern]
[show barkeep center neutral]
barkeep: Welcome back!
hero: Any news?
barkeep: Same old, same old.
[bg hub_town]
[hide barkeep]
[return]
```

---

## Variables Across Files

Variables set with `[set]`, `[inc]`, `[flag]`, etc. **persist** when navigating between scripts via `[goto Arc:label]` or `[load]`.

At the end of `chapter1.vns`:

```vns
[set chapter1_complete true]
[inc total_score 100]
[goto Chapter2:start]
```

In `chapter2.vns`:

```vns
@label start
[if chapter1_complete]
  narrator: You completed chapter 1!
  narrator: Your total score is ${total_score}.
[endif]
```

> [!IMPORTANT]
> `[goto Chapter2:start]` begins at the label. Lines above it in `chapter2.vns`, such as `@var` and `[bgm ...]`, don't run. Give variables their first value in the first script of the game, or below the label. Declarations such as `@character` and `@background` always work.

---

## Full Example: Multi-Route Game

This example has a prologue and three routes. `route_takeshi.vns` and `common_route.vns` look like `route_sakura.vns` with their own text.

### `config/story/story.storymap`

```text
arc "Prologue" script "scripts/story/prologue.vns" entry "start" cluster "Main" at 40,80
arc "SakuraRoute" script "scripts/story/route_sakura.vns" entry "start" cluster "Routes" at 320,40
arc "TakeshiRoute" script "scripts/story/route_takeshi.vns" entry "start" cluster "Routes" at 320,160
arc "Common" script "scripts/story/common_route.vns" entry "start" cluster "Routes" at 320,280
```

### `common/characters.vns`

```vns
@character narrator ""
@character hero "Yuki"
@character friend "Sakura"
@character rival "Takeshi"

@charimg hero neutral assets/characters/yuki/neutral.png
@charimg hero happy assets/characters/yuki/happy.png
@charimg friend neutral assets/characters/sakura/neutral.png
@charimg friend happy assets/characters/sakura/happy.png
@charimg rival neutral assets/characters/takeshi/neutral.png

@background school assets/backgrounds/school.png
@background rooftop assets/backgrounds/rooftop.png
```

### `prologue.vns`

```vns
@scenario Prologue
@include common/characters.vns

@var affinity_s = 0
@var affinity_t = 0

@label start
[bg school]
[bgm assets/audio/bgm/school.ogg]
[show hero center neutral]
narrator: The first day of the semester.

@label lunch
hero: Who should I eat lunch with?

[menu]
> Sakura -> afternoon
  [inc affinity_s]
  [gosub lunch_sakura]
> Takeshi -> afternoon
  [inc affinity_t]
  [gosub lunch_takeshi]
[/menu]

@label afternoon
hero: After school, who should I walk with?

[menu]
> Sakura -> route_split
  [inc affinity_s]
> Takeshi -> route_split
  [inc affinity_t]
[/menu]

@label route_split
[if affinity_s > affinity_t goto goto_sakura]
[if affinity_t > affinity_s goto goto_takeshi]
[goto Common:start]

@label goto_sakura
[goto SakuraRoute:start]

@label goto_takeshi
[goto TakeshiRoute:start]

# Subroutines
@label lunch_sakura
[show friend left happy]
friend: Yuki! Sit here!
hero: Thanks, Sakura.
[hide friend]
[return]

@label lunch_takeshi
[show rival left neutral]
rival: Hey. You can sit here if you want.
hero: Sure, thanks.
[hide rival]
[return]
```

### `route_sakura.vns`

```vns
@scenario SakuraRoute
@include common/characters.vns

@label start
[bg rooftop]
[bgm assets/audio/bgm/sakura_theme.ogg]
[show hero center neutral]
[show friend right happy]
friend: I'm glad we ended up here together.
hero: Me too.
narrator: Sakura's route begins.
[end]
```

---

## Key Takeaways

1. `[gosub label]` + `[return]` creates reusable subroutines with a call stack
2. `@include path` inserts another file, with its declarations, labels and dialogue
3. `[goto Arc:label]` goes to another script; the arc must be in the Story Map
4. `[load path]` loads a script by file path
5. Variables persist across file navigation
6. Organize large projects with `common/` for shared declarations and per-route files
7. Use subroutines for repeating scenes (save prompts, shared cutscenes)
8. Lines above a label don't run when the story enters the script at that label

---

## Next

- [Advanced Variables](09-advanced-variables.md) — arithmetic, persistent data, mul/div/toggle
- [Back to Index](../vns-by-example.md)
