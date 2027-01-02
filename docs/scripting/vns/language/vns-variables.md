# VNS Variables & Conditions

How to set variables, show them in text, and use them in conditions.

Condition evaluator: `modules/core/src/main/java/com/jvn/core/vn/VnConditionEvaluator.java`

---

## Setting Variables

### `[set key value]`

Gives a variable a value. Names are case sensitive.

```vns
[set score 0]
[set player_name "Alice"]
[set has_key true]
[set difficulty "hard"]
[set chapter 1]
[set gold 500]
```

The value decides the type: `true` and `false` are booleans, `42` and `1.5` are numbers, and everything else is text. `"42"` in quotes is a number too. The value isn't calculated; use `[eval]` for that.

### `@var` directive

`@var` does the same as `[set]` when the story reaches it. Without a value, it sets the variable to `true`.

```vns
@var score = 0
@var player_name = Alice
@var seen_intro
```

Put spaces around the `=`. See [Directives](vns-directives.md#var).

### `[eval key = expression]`

Calculates a value. The expression may use the same operators as a [condition](#condition-expression-syntax).

```vns
[eval damage = attack * 2 - defense]
[eval full_name = first_name + " " + last_name]
```

Calculated numbers have decimals: if `damage` is 7, `${damage}` shows `7.0`. Show it with `{damage, number}`, or use `[inc]`, `[dec]`, `[mul]` and `[div]`, which keep whole numbers whole.

---

## Modifying Variables

### `[inc key [delta]]`

Adds to a number. Without an amount, it adds 1.

```vns
[inc score]
[inc gold 50]
```

A variable that isn't set or isn't a number counts as 0. The amount must be a number, not the name of a variable; use `[eval gold = gold + reward]` to add a variable.

### `[dec key [delta]]`

Subtracts from a number. Without an amount, it subtracts 1.

```vns
[dec lives]
[dec gold 30]
```

### `[flag key]`

Sets a variable to `true`.

```vns
[flag seen_intro]
[flag has_sword]
[flag chapter1_complete]
```

### `[unflag key]`

Sets a variable to `false`.

```vns
[unflag door_locked]
[unflag enemy_alive]
```

### `[clear key]`

Removes a variable, as if it had never been set.

```vns
[clear temp_data]
[clear old_quest_flag]
```

### `[mul key factor]`

Multiplies a number.

```vns
[mul score 2]
[mul gold 1.5]
```

### `[div key divisor]`

Divides a number. With a divisor of 0, the variable keeps its value and a warning is logged.

```vns
[div gold 2]
```

### `[toggle key]`

Changes `true` to `false` and anything else, such as a variable that isn't set, to `true`.

```vns
[toggle door_locked]
[toggle debug_mode]
```

---

## Variable Interpolation

Use `${variableName}` in dialogue, choice text, and HUD messages to display variable values at runtime.

```vns
narrator: Welcome, ${player_name}. Your score is ${score}.
narrator: You have ${gold} gold coins and ${lives} lives remaining.

> Buy potion (${potion_cost} gold) -> buy [if gold >= potion_cost]
> Leave shop -> exit

[hud Score: ${score} | Combo: ${combo}]
```

A variable that isn't set shows nothing. Names in `${...}` may contain letters, digits, `_`, `.` and `-`.

To choose between singular and plural, pick a text by value, or show a number without decimals, see [Text Formatting & ICU](vns-text-formatting.md).

---

## Conditional Logic

### Block conditionals

```text
[if <condition>]
  # lines executed when condition is true
[elif <condition>]
  # lines executed when this condition is true
[else]
  # lines executed when no condition was true
[endif]
```

`[elif]` and `[else]` are optional. Multiple `[elif]` blocks are allowed.

**Example:**

```vns
[if score >= 100]
  narrator: Outstanding performance!
  [flag achievement_master]
[elif score >= 50]
  narrator: Well done!
[elif score >= 25]
  narrator: Not bad, keep trying.
[else]
  narrator: Better luck next time.
[endif]
```

### Nested conditionals

```vns
[if has_sword]
  [if sword_level >= 3]
    narrator: Your legendary blade glows with power.
  [else]
    narrator: Your sword is reliable but ordinary.
  [endif]
[else]
  narrator: You're unarmed.
[endif]
```

### Shortcut conditional jump

For simple "if this, go there" logic:

```text
[if <condition> goto <label>]
```

```vns
[if score >= 100 goto perfect_ending]
[if has_key goto unlock_door]
[if not enemy_alive goto victory]
[jump default_path]
```

This is equivalent to:

```vns
[if score >= 100]
  [jump perfect_ending]
[endif]
```

---

## Condition Expression Syntax

### Operators

| Category | Operators |
|----------|-----------|
| Arithmetic | `+`, `-`, `*`, `/`, `%` |
| Comparison | `==`, `!=`, `>`, `<`, `>=`, `<=` |
| Logical | `&&`, `\|\|`, `!`, `and`, `or`, `not` |
| Grouping | `(`, `)` |

**Precedence** (highest to lowest): unary `-`, `!`, `not` → `*`, `/`, `%` → `+`, `-` → `<`, `>`, `<=`, `>=` → `==`, `!=` → `&&`, `and` → `||`, `or`

In arithmetic, everything that isn't a number counts as 0. `+` joins texts if one side is a text. Dividing by 0 makes the whole condition invalid, which counts as false; protect it as in `n != 0 && 10 / n > 2`, whose right side isn't calculated when `n` is 0.

### Literals

| Type | Examples |
|------|---------|
| Numbers | `0`, `42`, `-5`, `3.14` |
| Booleans | `true`, `false` |
| Strings | `"mage"`, `'hello world'` |

### Identifiers

A word without quotes is the name of a variable. Names may contain `.` and `-`, so write a subtraction with spaces: `gold - cost`, not `gold-cost`. Text needs quotes: `route == a` compares with a variable called `a`.

### Variables that aren't set

| Use | Result |
|---|---|
| `has_key`, `!has_key` | Counts as false |
| `gold + 5` | Counts as 0 |
| `gold >= 5` | The condition is false, and a warning is logged |
| `route == "a"`, `met_bob == false`, `score == 0` | Not equal to anything, so these are false |

Give variables a start value with `@var` or `[set]` before you compare them. Write `!met_bob` instead of `met_bob == false`.

`==` also treats the number `1` and the text `"1"` as equal. `<` and `>` compare as text if one side is a text, so `"10"` comes before `9`.

### Examples

```text
# Simple flag check
seen_intro

# Numeric comparison
score >= 10

# Compound conditions
score >= 10 && lives > 0

# Negation
not seen_intro
!locked_door

# String comparison
playerClass == "mage"

# Complex expression with parentheses
(playerClass == "mage" and mana >= 20) or debug

# Multiple conditions
has_sword && sword_level >= 3 && !cursed

# Nested logic
(route == "a" || route == "b") && chapter >= 2

# Arithmetic in conditions
coins >= price * 2
gold - cost >= 0
(score + bonus) * multiplier > threshold
lives + potions > 0
score % 10 == 0

# Unary negation
-val + 10 > 0

# String concatenation in conditions
prefix + suffix == "helloworld"
```

---

## Condition Validation

Conditions are validated at **parse time** — malformed expressions produce parse errors before the game runs. This applies to:

- `[if]` / `[elif]` block conditions
- Choice condition suffixes (`[if ...]`)
- `[if ... goto ...]` expressions

Only the syntax is checked. A misspelled variable name isn't an error: it counts as a variable that isn't set.

---

## Special Runtime Variables

### Character framing

```vns
[set ui.characterHeightFactor 1.28]
[set ui.characterBaselineY 1.42]
```

These replace `characterHeightFactor` (`0.1` through `3`) and `characterBaselineY` (`-0.5` through `2`) from `dialogue.layout` until you `[clear]` them.

### Best practices

- Use descriptive variable names: `chapter1_complete` not `c1`.
- Use `flag`/`unflag`/`toggle` for booleans, `set`/`inc`/`dec`/`mul`/`div` for numbers.
- Names can't contain spaces. Use letters, digits, `_` and `.`, and start with a letter, so that conditions can read them.
- Prefix related variables: `quest_1_started`, `quest_1_complete`.

---

## Practical Patterns

### Pattern: Tracking relationship points

```vns
@var trust = 0
@var friendship = 0

@label conversation
hero: What do you think of the plan?

> I agree completely -> agree
> I have concerns -> concerns
> This is a terrible idea -> disagree

@label agree
[inc trust 2]
[inc friendship 1]
mentor: Glad you're on board.
[jump continue]

@label concerns
[inc trust 1]
mentor: Fair points. Let's discuss.
[jump continue]

@label disagree
[dec trust 1]
[dec friendship 1]
mentor: I see we have different views.
[jump continue]

@label continue
[if trust >= 5 goto trusted_path]
[if trust <= -3 goto hostile_path]
narrator: The conversation moves on.
```

### Pattern: Inventory check

```vns
@var potions = 3
@var gold = 100

@label shop
narrator: The merchant greets you.

> Buy health potion (20g) -> buy_potion [if gold >= 20]
> Buy sword (80g) -> buy_sword [if gold >= 80 && !has_sword]
> Leave -> exit_shop

@label buy_potion
[dec gold 20]
[inc potions 1]
narrator: You bought a potion. (${potions} total, ${gold}g remaining)
[jump shop]

@label buy_sword
[dec gold 80]
[flag has_sword]
narrator: A fine blade! (${gold}g remaining)
[jump shop]

@label exit_shop
narrator: You leave the shop.
```

### Pattern: Day/time tracking

```vns
@var day = 1
@var time_of_day = "morning"

@label new_day
[inc day 1]
[set time_of_day "morning"]
narrator: Day ${day} begins.

# ... events ...

[set time_of_day "afternoon"]
narrator: The afternoon sun is warm.

# ... events ...

[set time_of_day "evening"]
narrator: Evening falls.

[if day >= 7 goto final_day]
[jump new_day]
```

---

## Persistent Variables

Persistent variables belong to the game, not to a save: they keep their values when the player starts over or loads an older save. Each change is written to disk at once. Scripts can read them as `persistent.<key>`.

### Operations

```vns
[persistent set endings_seen 1]
[persistent inc endings_seen]
[persistent inc endings_seen 5]
[persistent dec endings_seen]
[persistent flag true_route_unlocked]
[persistent unflag true_route_unlocked]
[persistent toggle new_game_plus]
[persistent clear endings_seen]
```

These work like the commands for story variables.

### Copying Between Story And Persistent Variables

```vns
# from the persistent value to the story variable of the same name, or to my_var
[persistent load endings_seen]
[persistent load endings_seen my_var]
# from the story variable of the same name, or from my_var, to the persistent value
[persistent store endings_seen]
[persistent store endings_seen my_var]
```

### Reloading And Deleting

```vns
# read the file again
[persistent reload]
# delete all persistent values of the game
[persistent reset]
```

### Reading Persistent Values in Conditions

```vns
[if persistent.endings_seen >= 3 goto true_route]
[if persistent.true_route_unlocked]
  narrator: Welcome back, traveler.
[endif]
```

To change a persistent value, use `[persistent ...]`. `[set persistent.endings_seen 5]` changes only the copy in the story.

### Use Cases

- **New Game+** — track completion flags across playthroughs
- **Route unlocks** — gate content behind completion of other routes
- **Achievement tracking** — count milestones independently of save slots
- **Global statistics** — total playtime, endings seen, choices made

---

## Variables in Save Data

Saves contain all story variables, and loading brings them back. Rollback also restores them. Persistent variables are kept in a file of their own and change with neither.

---

## Related Docs

- [VNS Overview](../overview/vns-scripting.md)
- [Text Formatting & ICU](vns-text-formatting.md) — detailed formatting reference
- [Choices & Branching](vns-choices.md) — conditional choices
- [Commands Reference](vns-commands.md) — all variable commands
- [Subroutines & Flow Control](../flow/vns-flow-control.md) — jumps and conditionals
