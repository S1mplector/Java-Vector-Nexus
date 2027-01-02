# VNS By Example (Advanced Variables)

Calculate with variables, and remember values across all saves and playthroughs.

**Difficulty:** Advanced
**Time:** 20 minutes
**Concepts:** `[eval]`, `[mul]`, `[div]`, `[toggle]`, `[persistent]`, arithmetic expressions, operator precedence, save data, runtime variables

---

## The Script

```vns
@scenario shop_advanced
@character narrator ""
@character hero "Yuki"
@character merchant "Merchant"

@var gold = 1000
@var discount_active = false
@var items_bought = 0
@var total_spent = 0

@label start
[persistent load total_purchases]
[if total_purchases >= 10]
  [flag discount_active]
  merchant: Welcome back, valued customer! 10% discount applied.
[else]
  merchant: Welcome!
[endif]

hero: Let me browse.
[jump shop]

@label shop
merchant: You have {gold, number} gold. Discount: ${discount_active}

[menu]
> Buy Health Potion (100g) -> shop
  [if gold >= 100 goto buy_potion]
  merchant: Not enough gold!
> Buy Enchanted Armor (500g) -> shop
  [if gold >= 500 goto buy_armor]
  merchant: Not enough gold!
> Apply Loyalty Coupon (2x gold) -> shop
  [mul gold 2]
  [hud Gold doubled! Now: {gold, number}]
> Split Gold with Friend -> shop
  [div gold 2]
  [hud Shared gold. Now: {gold, number}]
> Toggle Discount -> shop
  [toggle discount_active]
> Leave -> leave
[/menu]

@label buy_potion
[set price 100]
[gosub pay]
merchant: Health potion! That'll be {price, number} gold.
[jump shop]

@label buy_armor
[set price 500]
[gosub pay]
merchant: Fine choice! {price, number} gold.
[jump shop]

@label pay
[if discount_active]
  [mul price 0.9]
[endif]
[eval gold = gold - price]
[eval total_spent = total_spent + price]
[inc items_bought]
[return]

@label leave
narrator: Items: ${items_bought} | Spent: {total_spent, number} | Remaining: {gold, number}
[eval total_purchases = total_purchases + items_bought]
[persistent store total_purchases]
[end]
```

The discount appears when the player has bought ten items in all playthroughs together.

---

## Arithmetic Variable Commands

### `[mul key factor]`

Multiplies a numeric variable:

```vns
[mul gold 2]
[mul price 0.9]
```

The second line is a discount of 10%.

If the variable doesn't exist, it starts at 0, and the result is 0.

### `[div key divisor]`

Divides a numeric variable:

```vns
[div gold 2]
[div price 3]
```

After a division by 0, the variable keeps its value.

### `[toggle key]`

Flips a boolean variable between `true` and `false`:

```vns
[toggle door_locked]
[toggle debug_mode]
[toggle discount_active]
```

---

## Calculating with Variables

`[inc]`, `[dec]`, `[mul]` and `[div]` need a number. They don't accept the name of another variable: `[dec gold price]` subtracts 1. Likewise, `[set hp max_hp]` stores the text `max_hp`.

Use `[eval name = expression]` when a variable is part of the calculation:

```vns
[eval gold = gold - price]
[eval hp = max_hp]
[eval damage = (base_atk + weapon_bonus) * 1.5 - enemy_def]
```

In an expression, a variable without a value counts as 0.

`[eval]` gives a number with decimals, so `${gold}` shows `70.0`. Write `{gold, number}` in the text to show `70`. Results that aren't whole get two decimals, such as `34.50`.

```vns
merchant: You have {gold, number} gold left.
```

---

## Arithmetic in Conditions

Conditions can contain the same calculations as `[eval]`:

### Operators

| Operator | Meaning | Precedence |
|----------|---------|------------|
| `!` / `-` (unary) | NOT / negate | Highest |
| `*` `/` `%` | Multiply, divide, modulo | High |
| `+` `-` | Add, subtract | Medium |
| `==` `!=` `>` `>=` `<` `<=` | Comparison | Low |
| `&&` `||` | Logical AND, OR | Lowest |

### Examples

```vns
[if gold * 2 > 500]
  narrator: You could afford two of those.
[endif]

[if (atk + weapon_bonus) * crit_multiplier > enemy_def]
  narrator: Critical hit!
[endif]

[if score % 10 == 0]
  narrator: Milestone reached!
[endif]

[if -debt + income > 0]
  narrator: In the black!
[endif]
```

### String Concatenation

`+` joins texts:

```vns
[set greeting "Hello, "]
[set name "Yuki"]
[if greeting + name == "Hello, Yuki"]
  narrator: The texts match.
[endif]
```

### Combined Arithmetic + Logic

```vns
[if (gold >= 100 && has_coupon) || vip_status]
  narrator: You qualify for a discount.
[endif]

[if hp + heal_amount > max_hp]
  [eval hp = max_hp]
[else]
  [eval hp = hp + heal_amount]
[endif]
```

---

## Persistent Variables

Persistent variables keep their value when the player starts a new game or loads an older save. They are stored in their own file, separate from the saves.
If that file is damaged, the engine keeps it as `persistent.json.corrupt` and continues with the values it can still read.

### Writing Persistent Data

```vns
[persistent set endings_seen 1]
[persistent inc endings_seen]
[persistent dec endings_seen]
[persistent flag true_route_unlocked]
[persistent unflag true_route_unlocked]
[persistent toggle new_game_plus]
[persistent clear endings_seen]
```

These work like the commands for ordinary variables. `[persistent inc]` and `[persistent dec]` also take a number, such as `[persistent inc endings_seen 2]`.

### Reading Persistent Data

Read a persistent value as `persistent.<key>`:

```vns
[if persistent.endings_seen >= 3 goto true_route]
[if persistent.true_route_unlocked goto unlock_content]
```

### Copying Between Session and Persistent

```vns
# Copy the persistent value to the variable endings_seen, or to my_count
[persistent load endings_seen]
[persistent load endings_seen my_count]

# Copy the variable endings_seen, or my_count, to the persistent value
[persistent store endings_seen]
[persistent store endings_seen my_count]
```

### Persistent Store Management

```vns
[persistent reload]
[persistent reset]
```

`reload` reads the file again. `reset` deletes all persistent data of the game.

---

## Patterns

### Dynamic Pricing

```vns
@var base_price = 100
@var multiplier = 1.0

# Higher price at the weekend
[if day >= 7]
  [set multiplier 1.5]
[endif]
# Discount with a coupon
[if has_coupon]
  [set multiplier 0.8]
[endif]

[eval final_price = base_price * multiplier]
merchant: That'll be {final_price, number} gold.
```

### Experience Scaling

```vns
@var exp = 0
@var level = 1
@var exp_to_next = 100

@label gain_exp
[inc exp 30]
[if exp >= exp_to_next goto level_up]
narrator: EXP: {exp, number} / {exp_to_next, number}
[return]

@label level_up
[eval exp = exp - exp_to_next]
[inc level]
# Each level requires 50% more
[mul exp_to_next 1.5]
[hud Level Up! Now level ${level}]
narrator: Next level at {exp_to_next, number} EXP.
[return]
```

Call it with `[gosub gain_exp]`. Both labels end with `[return]`, so the story continues after the `[gosub]` in either case.

### New Game Plus

```vns
# The top of the first script
@label start
[if persistent.endings_seen >= 1]
  [hud New Game+ Mode]
  # Take over half of the gold
  [persistent load gold]
  [mul gold 0.5]
[endif]
> Begin the story -> chapter_one
> True Route -> true_route [if persistent.saw_ending_a && persistent.saw_ending_b]

@label true_route
[goto TrueRoute:start]

@label chapter_one
narrator: It begins again.

@label ending_a
[persistent inc endings_seen]
[persistent flag saw_ending_a]
[persistent store gold]
[end]
```

### Score Leaderboard

```vns
@label game_over
narrator: Final score: ${score}

# The first time, there is no high score to compare with
[if !persistent.high_score]
  [persistent set high_score 0]
[endif]

[if score > persistent.high_score]
  [persistent store high_score score]
  [hud New High Score!]
[else]
  narrator: High score: ${persistent.high_score}
[endif]
```

### Stat Calculations

```vns
@var base_atk = 10
@var weapon_bonus = 5
@var buff_multiplier = 1.0

@var enemy_def = 12

[set buff_multiplier 1.5]
[eval damage = (base_atk + weapon_bonus) * buff_multiplier - enemy_def]

[if damage > 0]
  narrator: {damage, number} damage dealt!
[else]
  narrator: Your attack was blocked!
[endif]
```

---

## Runtime Variables

Some variables change how the game is drawn:

```vns
[set ui.characterHeightFactor 1.28]
[set ui.characterBaselineY 1.42]
```

The first scales all characters, and the second moves their feet: `1.0` is the bottom edge, and larger values lower the characters. They override the values in `config/ui/dialogue.layout` until you remove them with `[clear ui.characterHeightFactor]`.

---

## Full Example: Card Game

`%` is the remainder of a division. With the number of the round, it gives different cards each time without random numbers.

```vns
@scenario card_game
@character narrator ""
@character dealer "Dealer"

@var gold = 500
@var wins = 0
@var round = 0
@var bet = 0

@label start
[if !persistent.total_wins]
  [persistent set total_wins 0]
[endif]
narrator: Welcome to the card table!
narrator: Wins in all games: {persistent.total_wins, number}

@label new_round
[if gold < 50 goto broke]
[inc round]
[eval hand_value = 12 + (round * 5) % 7]
[eval dealer_value = 13 + (round * 3) % 7]

narrator: Gold: {gold, number}
[menu]
> Bet 50 -> deal
  [set bet 50]
> Bet 100 -> deal [if gold >= 100]
  [set bet 100]
> Cash out -> cash_out
[/menu]

@label deal
[eval gold = gold - bet]
narrator: Your hand: {hand_value, number}. The dealer's cards are hidden.

[menu]
> Hit (+5) -> reveal
  [inc hand_value 5]
> Stand -> reveal
> Double the bet (+3) -> reveal [if gold >= bet]
  [eval gold = gold - bet]
  [mul bet 2]
  [inc hand_value 3]
[/menu]

@label reveal
[if hand_value > 21 goto bust]
dealer: I have {dealer_value, number}, you have {hand_value, number}.
[if hand_value > dealer_value goto win]
[if hand_value == dealer_value goto push]
narrator: The dealer wins.
[jump new_round]

@label win
[eval gold = gold + bet * 2]
[inc wins]
[hud You win {bet, number} gold!]
[jump new_round]

@label push
[eval gold = gold + bet]
narrator: A draw. You get your bet back.
[jump new_round]

@label bust
narrator: Bust! {hand_value, number} is more than 21.
[jump new_round]

@label broke
narrator: You can't pay the next bet.

@label cash_out
narrator: Final gold: {gold, number}. Wins: {wins, number}.
[eval total_wins = persistent.total_wins + wins]
[persistent store total_wins]
[if gold > 500]
  narrator: You came out ahead!
[elif gold == 500]
  narrator: You broke even.
[else]
  narrator: Better luck next time.
[endif]
[end]
```

---

## Key Takeaways

1. `[eval name = expression]` calculates with other variables; `[inc]`, `[dec]`, `[mul]` and `[div]` only take numbers
2. `{name, number}` shows a number without needless decimals
3. `[toggle key]` switches between true and false
4. Conditions support `+`, `-`, `*`, `/`, `%` and parentheses; `+` also joins texts
5. `[persistent ...]` commands change values that all saves share
6. Read them as `persistent.<key>`, in conditions and in text
7. `[persistent load]` and `[persistent store]` copy between ordinary and persistent variables

---

## Next

- [JES and Java Integration](10-jes-and-java-integration.md) — launching JES scenes, inline timelines, Java interop
- [Back to Index](../vns-by-example.md)
