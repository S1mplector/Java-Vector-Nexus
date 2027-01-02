# VNS By Example (Hello World)

VNS (Visual Novel Script) is the language JVN stories are written in. In this chapter you write a script in which a narrator speaks three lines, and you run it.

**Difficulty:** Beginner
**Time:** 5 minutes
**Concepts:** `@scenario`, `@character`, dialogue lines, `@label`, `[end]`, running a script

---

## The Script

```vns
@scenario hello
@character narrator "Narrator"

@label start
narrator: Hello from VNS!
narrator: This is the simplest possible visual novel script.
narrator: Press the screen or hit Enter to advance.
[end]
```

## Run It

You need a project. If you don't have one, create a **Writing Project** as described in [Getting Started](../getting-started.md#step-3-create-a-new-project).

1. Open `scripts/story/prologue.vns` in the editor.
2. Replace its contents with the script above and save.
3. Press **Run** next to the project name in the Project Explorer.
4. Choose **Start New Game** on the title screen.

You now see a dialogue box with the speaker name "Narrator". Press Enter or click to advance. After the third line, the word "End" appears in the middle of the screen. Press Esc for the pause menu, or close the window.

You can also start the game from a terminal in the JVN folder. `--assets` takes the full path of your project:

```bash
./jvnw runtime --args='--assets /path/to/MyProject --script scripts/story/prologue.vns'
```

If the game doesn't start, look at the **VNS Diagnostics** panel. It lists each line that the parser can't read.

Every example in this course can be tried in the same file. The images and sounds in the examples are placeholders: use files from your own `assets/` folder instead.

---

## Anatomy of a VNS Script

### `@scenario` (Script Declaration)

Start each script with a `@scenario` directive. It names the script.

```vns
@scenario hello
```

- Use a short name without spaces that no other script has
- A script can have only one `@scenario`, and it must come before the other content. Without one, the script is called `untitled`

### `@character` (Character Declaration)

Declare each character before the first line they speak:

```vns
@character narrator "Narrator"
```

| Part | Description |
|------|-------------|
| `narrator` | Internal ID used in dialogue lines |
| `"Narrator"` | Display name shown in the name box. The quotes are required |

You can declare multiple characters:

```vns
@character narrator "Narrator"
@character hero "Yuki"
@character friend "Sakura"
```

### `@label` (Story Bookmarks)

Labels mark positions in the script that can be jumped to:

```vns
@label start
```

- Labels are referenced by `[jump]`, `[goto]`, `[if ... goto]`, and other flow commands
- A new game begins at the top of the script, not at a particular label. `start` is only the usual name for the first one
- Each label name can be used once per script
- Names should be lowercase with underscores: `chapter1_start`, `good_ending`, etc.

### Dialogue Lines

Dialogue is written as `characterId: text`:

```vns
narrator: Hello from VNS!
hero: I have something to say.
friend: Me too!
```

- The ID before the colon should match a declared `@character`. If it doesn't, the ID itself is shown as the name
- The text after the colon is displayed in the dialogue box
- Each line waits for the player to advance (click, tap, or Enter)
- Every line needs a speaker. Text without a colon is an error: `Unrecognized syntax`

### `[end]` (End the Story)

```vns
[end]
```

Ends the story. The screen shows "End" until the player leaves. To return to the title screen instead, use `[mainmenu]`.

---

## Directives vs Commands

VNS has two syntax forms:

| Form | Syntax | When It Runs |
|------|--------|--------------|
| **Directives** | `@keyword args` | When the script is loaded. They declare characters, images and labels |
| **Commands** | `[command args]` | When the story reaches the line |

Examples:
- `@character hero "Yuki"` - **directive** (declares a character at parse time)
- `[show hero center]` - **command** (shows the character at runtime)
- `@label start` - **directive** (marks a position)
- `[jump end]` - **command** (navigates at runtime)

---

## Comments

Lines that start with `#` are comments, which the parser ignores:

```vns
# This is a comment
@scenario demo
@character narrator "Narrator"

# Introduction
@label start
narrator: Hello!
[end]
```

Give a comment its own line. After a dialogue line, `# ...` is shown to the player as part of the text. After a command, it is an error.

---

## Variations to Try

### Multi-Character Conversation

```vns
@scenario conversation
@character narrator ""
@character hero "Yuki"
@character friend "Sakura"
@character rival "Takeshi"

@label start
narrator: It was a quiet afternoon.
hero: Hey, has anyone seen my notebook?
friend: I think Takeshi had it earlier.
rival: What? I didn't take anything!
hero: Then where is it...?
friend: Let's check the classroom.
[end]
```

### Narrator with No Name

Use an empty display name for narrator text without a name plate:

```vns
@character narrator ""

@label start
narrator: The wind blew across the empty field.
narrator: Nothing stirred.
[end]
```

### Multiple Labels

```vns
@scenario demo
@character narrator "Narrator"

@label start
narrator: This is the beginning.
[jump middle]

@label middle
narrator: Now we're in the middle.
[jump ending]

@label ending
narrator: And this is the end.
[end]
```

---

## Key Takeaways

1. Start a script with `@scenario name`
2. Characters are declared with `@character id "Display Name"`
3. Dialogue uses `characterId: text` syntax
4. `@label name` marks jump targets
5. `[end]` terminates the scenario
6. Directives start with `@`, commands are in `[ ]`
7. Comments start with `#` and have a line of their own

---

## Next

- [Characters and Backgrounds](02-characters-and-backgrounds.md) - showing characters and setting scenes
- [Back to Index](../vns-by-example.md)
