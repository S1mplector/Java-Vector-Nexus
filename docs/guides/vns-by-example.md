# VNS By Example

Learn to write JVN stories in twelve chapters, from a single line of dialogue to stories with several routes, phone messages and playable scenes.

Read chapters 1–4 in order if VNS is new to you. After that, pick the topics your project needs. Chapters 8–12 assume that you know labels, choices and variables.

To try an example, put it into the opening script of a Writing Project and press **Run**. [Chapter 1](vns-by-example/01-hello-world.md#run-it) shows each step. The images and sounds named in the examples are placeholders, so use files of your own.

Source reference:
- Parser: `modules/core/src/main/java/com/jvn/core/vn/script/VnScriptParser.java`
- Runtime: `modules/core/src/main/java/com/jvn/core/vn/VnScene.java`
- State: `modules/core/src/main/java/com/jvn/core/vn/VnState.java`
- Interop: `modules/core/src/main/java/com/jvn/core/vn/DefaultVnInterop.java`

---

## Prerequisites

- A project you can open and run in the editor ([Getting Started](getting-started.md))
- No programming knowledge. Only the Java part of chapter 10 needs it

---

## Chapters

### Beginner

| # | Chapter | What You Learn |
|---|---------|---------------|
| 1 | [Hello World](vns-by-example/01-hello-world.md) | `@scenario`, `@character`, dialogue lines, `@label`, `[end]` |
| 2 | [Characters and Backgrounds](vns-by-example/02-characters-and-backgrounds.md) | `@charimg`, `@background`, `[show]`/`[hide]`, `[bg]`, positions, expressions, display slots, display presets |
| 3 | [Choices and Branching](vns-by-example/03-choices-and-branching.md) | Choices, `[menu]` blocks, `[jump]`, `[if ... goto]`, story routes, testing every path |

### Intermediate

| # | Chapter | What You Learn |
|---|---------|---------------|
| 4 | [Variables and Conditions](vns-by-example/04-variables-and-conditions.md) | `[set]`/`[inc]`/`[dec]`/`[flag]`, `@var`, `[if]`/`[elif]`/`[else]`/`[endif]`, `${interpolation}` |
| 5 | [Audio and Transitions](vns-by-example/05-audio-and-transitions.md) | `[bgm]`, `[sfx]`, `[voice]`, `[transition]`, crossfade, volume control |
| 6 | [Screen Effects and Timing](vns-by-example/06-effects-and-timing.md) | `[particles]`, `[weather]`, `[screen shake]`, `[screen flash]`, `[wait]`, `[textspeed]`, `[ui]`, `[hud]` |
| 7 | [Character Motion](vns-by-example/07-character-motion.md) | `[move]`, `[char global]`, easing, custom positions, layering, choreography |

### Advanced

| # | Chapter | What You Learn |
|---|---------|---------------|
| 8 | [Script Structure](vns-by-example/08-script-structure.md) | `[gosub]`/`[return]`, `@include`, several script files, arcs in the Story Map |
| 9 | [Advanced Variables](vns-by-example/09-advanced-variables.md) | Calculating with `[eval]`, `[mul]`/`[div]`/`[toggle]`, values that survive a new game with `[persistent]` |
| 10 | [JES and Java Integration](vns-by-example/10-jes-and-java-integration.md) | `[jes push]` and `return`, inline timelines, `[java]` blocks, plugin commands |
| 11 | [Reactive UI with Facets](vns-by-example/11-reactive-ui-and-facets.md) | `.facet` layouts, live bindings, `[screen show]`/`[screen call]`, conditions, return values |
| 12 | [Phone Storytelling](vns-by-example/12-phone-storytelling.md) | Contacts, chats, media messages, unread state, calls, persistence |

---

## What's Next

- [VNS Commands Reference](../scripting/vns/language/vns-commands.md) - complete command catalog
- [VNS Variables & Conditions](../scripting/vns/language/vns-variables.md) - full expression syntax
- [Characters & Sprites](../scripting/vns/presentation/vns-characters.md) - character display details
- [Audio Commands](../scripting/vns/presentation/vns-audio.md) - audio system reference
- [JVN Facets](../scripting/ui/facets.md) - complete reactive interface reference
- [VNS Interop](../scripting/vns/integration/vns-interop.md) - phone commands and external integration
- [JES By Example](jes-by-example.md) - the same progressive tutorial series for JES scenes
- [Cookbook](cookbook.md) - practical recipes for common patterns
