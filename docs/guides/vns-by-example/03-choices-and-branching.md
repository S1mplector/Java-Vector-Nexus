# VNS By Example (Choices and Branching)

Give the player meaningful decisions that shape the story. Branch the narrative using choices, jumps, and conditional routing.

**Difficulty:** Beginner
**Time:** 15 minutes
**Concepts:** Choices, `[menu]` blocks, `[jump]`, `[goto]`, `[if ... goto]`, branching patterns, route design

---

## The Script

```vns
@scenario choices_demo
@character narrator ""
@character hero "Yuki"
@character friend "Sakura"

@charimg hero neutral assets/characters/yuki/neutral.png
@charimg hero happy assets/characters/yuki/happy.png
@charimg friend neutral assets/characters/sakura/neutral.png
@charimg friend happy assets/characters/sakura/happy.png

@background school assets/backgrounds/school.png
@background park assets/backgrounds/park.png
@background library assets/backgrounds/library.png

@label start
[bg school]
[show friend center happy]
friend: Hey Yuki! What should we do after school?

> Go to the park -> park_route
> Study in the library -> library_route

@label park_route
[bg park]
[show hero center happy]
[show friend right happy]
hero: What a beautiful day!
friend: Let's come here more often!
[jump ending]

@label library_route
[bg library]
[show hero center neutral]
[show friend right neutral]
hero: Let's find some good books.
friend: I heard the new mystery novel is amazing.
[jump ending]

@label ending
narrator: And so the afternoon passed peacefully.
[end]
```

---

## Choice Blocks

Choices are lines starting with `>`. The label after `->` is where the story goes when the player picks it:

```text
> Choice text -> label
> Another choice -> other_label
```

### Rules

- Each `>` line becomes a button the player can select
- Choice lines directly below each other belong to the same question
- A choice without `-> label` continues with the line after the last choice
- The story waits until the player picks one

### Simple Pattern

```vns
hero: What should I do?

> Talk to Sakura -> talk_sakura
> Go home -> go_home
> Explore the school -> explore
```

### Lines That Belong to One Choice

To run some lines after a choice is picked, put the question between `[menu]` and `[/menu]` and write the lines under their choice:

```vns
friend: Want to come with me?

[menu]
> Sure, let's go! -> together
  hero: Sounds great!
> Sorry, I'm busy. -> alone
  hero: Maybe next time.
[/menu]
```

- A picked choice runs the lines below it, then goes to its label. Without a label it continues after `[/menu]`
- The indentation is optional and only makes the script easier to read

> [!WARNING]
> Without `[menu]`, a line between two choices ends the question. The player then sees only the first choice, and the others can't be reached. Use `[menu]` as soon as a choice has lines of its own.

---

## Flow Control Commands

### `[jump label]`

Unconditionally jumps to a label within the same script:

```vns
[jump chapter2]
```

### `[goto label]` / `[goto Arc:label]`

Jumps to a label, optionally in another script arc:

```vns
# A label in this script
[goto ending_a]
# A label in the script of the arc Chapter2
[goto Chapter2:beginning]
```

With `Arc:label`, the runtime loads the script of that arc and jumps to the label. Arcs are defined in the Story Map, see [chapter 8](08-script-structure.md#navigation-between-files). Within one script, prefer `[jump]`: the editor reports a `[jump]` to a missing label before you run the game.

### `[if condition goto label]`

A conditional jump runs only if the condition is true:

```vns
[if has_key goto unlock_door]
[if score >= 100 goto good_ending]
[if friendship > 5 goto close_friend]
```

If the condition is false, execution continues to the next line. [Chapter 4](04-variables-and-conditions.md) explains variables and conditions. Until then, read `[set name value]` as "remember this value" and `[inc name]` as "add one".

---

## Branching Patterns

### Two-Way Branch

The simplest branch has two choices and two paths:

```vns
@label decision
hero: Should I go left or right?

> Go left -> left_path
> Go right -> right_path

@label left_path
narrator: The left path led to a garden.
[jump rejoin]

@label right_path
narrator: The right path led to a fountain.
[jump rejoin]

@label rejoin
narrator: Eventually, Yuki found the way forward.
```

### Three-Way Branch

```vns
friend: What's your favorite subject?

[menu]
> Literature -> continue
  [set favorite "literature"]
  hero: I love stories.
> Science -> continue
  [set favorite "science"]
  hero: I love experiments.
> Art -> continue
  [set favorite "art"]
  hero: I love creating things.
[/menu]

@label continue
friend: That suits you!
```

### Nested Choices

Choices can lead to more choices:

```vns
@label first_choice
hero: How should I spend the weekend?

> Go out -> go_out
> Stay home -> stay_home

@label go_out
hero: Where should I go?

[menu]
> The mall -> monday
  narrator: Yuki spent the day shopping.
> The park -> monday
  narrator: Yuki enjoyed nature.
[/menu]

@label stay_home
hero: What should I do at home?

[menu]
> Read a book -> monday
  narrator: Yuki finished a novel.
> Play games -> monday
  narrator: Yuki had a gaming marathon.
[/menu]

@label monday
narrator: Monday came too quickly.
```

### Route Selection (Classic VN Pattern)

A common pattern where early choices determine which route the player follows:

```vns
@var affinity_sakura = 0
@var affinity_takeshi = 0

@label prologue
narrator: The first week of school.

# Day 1 choice
friend: Want to walk home together?

[menu]
> Sure! (Sakura +1) -> day2
  [inc affinity_sakura]
> I'll pass. (No change) -> day2
[/menu]

@label day2
# Day 2 choice
rival: Hey, want to train together?

[menu]
> Let's do it! (Takeshi +1) -> route_check
  [inc affinity_takeshi]
> Not today. (No change) -> route_check
[/menu]

@label route_check
[if affinity_sakura > affinity_takeshi goto sakura_route]
[if affinity_takeshi > affinity_sakura goto takeshi_route]
[jump common_route]

@label sakura_route
narrator: Yuki naturally gravitated toward Sakura.
[end]

@label takeshi_route
narrator: Yuki found a rival, and maybe a friend, in Takeshi.
[end]

@label common_route
narrator: Yuki took the path less traveled.
[end]
```

The two `@var` lines matter. A comparison with a variable that has no value yet counts as false, so without them the story would always take the common route after one choice.

---

## Conditional Choices

Put `[if condition]` at the end of a choice to lock it until the condition is true. The player sees a locked choice in the disabled style and can't pick it:

```vns
hero: What should I do?

> Use the key -> unlock_door [if has_key]
> Force the door -> force_door
> Walk away -> walk_away
```

To keep the choice available and explain why it fails, check the condition in the lines of the choice:

```vns
hero: What should I do?

[menu]
> Use the key
  [if has_key goto unlock_door]
  hero: I don't have a key...
> Force the door -> force_door
> Walk away -> walk_away
[/menu]
```

To hide a choice completely, ask the question in two versions:

```vns
[if found_map]
  > Secret path -> secret
  > Main road -> main_road
  > Go back -> go_back
[else]
  > Main road -> main_road
  > Go back -> go_back
[endif]
```

An `[if]` can't surround only some of the choices of a question, because it would split the question in two.

---

## Dead Ends and Safety

Always ensure every path leads somewhere. Common mistakes:

```vns
# Wrong: there is no [jump] after "You went left.", so the story runs on into path_b
@label path_a
narrator: You went left.

@label path_b
narrator: You went right.
```

```vns
# Right: every path jumps or ends
@label path_a
narrator: You went left.
[jump continue]

@label path_b
narrator: You went right.
[jump continue]
```

### Test Every Path

To check that each ending can be reached, open the **VNS debugger** in the script's preview and choose **Test routes**. It tries the available choices and lists missed endings, possible loops and broken jumps. **Record route** and **Replay** repeat one way through the story after you edit it. See [Test story routes](../../scripting/vns/guides/vns-debugging.md#test-story-routes).

---

## Full Example: Mystery Investigation

```vns
@scenario mystery
@character narrator ""
@character detective "Detective"
@character witness "Witness"
@character suspect "Suspect"

@charimg detective neutral assets/characters/detective/neutral.png
@charimg detective thinking assets/characters/detective/thinking.png
@charimg witness nervous assets/characters/witness/nervous.png
@charimg suspect calm assets/characters/suspect/calm.png
@charimg suspect angry assets/characters/suspect/angry.png

@background office assets/backgrounds/detective_office.png
@background crime_scene assets/backgrounds/alley.png
@background interrogation assets/backgrounds/interrogation.png

@var clues = 0

@label start
[bg office]
[show detective center neutral]
detective: Another case on my desk.
detective: Time to investigate.

[bg crime_scene]
[show detective center thinking]
detective: The scene of the crime. Where to look first?

[menu]
> Examine the ground -> examine_wall
  detective: Footprints... interesting.
  [inc clues]
> Check the walls -> examine_wall
[/menu]

@label examine_wall
detective: What about the walls?

[menu]
> Look for marks -> interview
  detective: Scratch marks on the brick.
  [inc clues]
> Nothing useful here -> interview
[/menu]

@label interview
[bg interrogation]
detective: Time to talk to people.

> Interview the witness -> witness_talk
> Confront the suspect -> suspect_talk

@label witness_talk
[show witness center nervous]
witness: I... I saw someone running.
witness: They dropped something shiny.
[inc clues]
[hide witness]
[jump conclusion]

@label suspect_talk
[show suspect center calm]
suspect: I was home all evening.
detective: Is that so?

[if clues >= 2]
  [show detective center thinking]
  detective: The evidence says otherwise.
  [show suspect center angry]
  suspect: Fine! I was there, but I didn't do it!
  [inc clues]
[else]
  detective: I don't have enough to press further.
[endif]

[hide suspect]
[jump conclusion]

@label conclusion
[show detective center neutral]
[if clues >= 3 goto solved]
[if clues >= 1 goto partial]
detective: I need more evidence. Case remains open.
[end]

@label partial
detective: I have some leads, but not enough for an arrest.
detective: I'll keep digging.
[end]

@label solved
detective: The pieces fit. Time to close this case.
[end]
```

---

## Key Takeaways

1. `>` lines create player choices as clickable buttons
2. `-> label` after the text sends the story to a label
3. Put a question between `[menu]` and `[/menu]` when its choices have lines of their own
4. `[if condition]` at the end of a choice locks it until the condition is true
5. `[jump label]` goes to a label in the same script, `[goto Arc:label]` also to another script
6. `[if condition goto label]` is a conditional one-line jump
7. End every branch with `[jump]` or `[end]`, or the story runs on into the next label

---

## Next

- [Variables and Conditions](04-variables-and-conditions.md) - tracking state and conditional logic
- [Back to Index](../vns-by-example.md)
