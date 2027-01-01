# Item Configuration Specification

**Status:** implemented. The loader reads this specification from `config/items.txt`.

## 1. Purpose

Every item is defined in one text file. Adding an item means adding a block to that file; the item classes do not need to change.

## 2. File

| Property | Value |
|---|---|
| Path | `../config/items.txt`, a folder beside `maps/` |
| Encoding | UTF-8 |
| Loaded | Once, at startup, through `resource.ResourceLoader` |

## 3. Syntax

```text
# A line starting with # is a comment.
[iron_sword]
name: Iron Sword
category: weapon
description: A plain sword. Heavy: swings hard.
dmg: 10
attk: 1.1
icon:
```

- `[id]` starts an item. An id uses lowercase letters, digits and underscores, and must be unique. Code refers to an item by its id.
- Each field is one `key: value` line. The line splits at the first colon, so a value may contain colons.
- Keys are lowercase. Spaces around keys and values are trimmed.
- Blank lines are ignored.
- Comments take a whole line. Comments after a value are not supported.
- A value cannot span several lines.
- Field order within an item does not matter.

## 4. Fields for every item

| Key | Required | Meaning |
|---|---|---|
| `name` | Yes | Display name |
| `category` | Yes | `weapon`, `armor`, `consumable` or `bag` |
| `description` | Yes | Text shown in tooltips and the details panel |
| `icon` | No | Path to a 64×64 PNG, written like other asset paths (`Textures/...`). Blank or absent shows a placeholder |
| `rarity` | No | Reserved. Accepted and ignored for now |

## 5. Fields by category

### `weapon`

Always goes in the **Main Hand** slot.

| Key | Required | Default | Meaning |
|---|---|---|---|
| `attack_mode` | No | `ranged` | `ranged` or `melee` while equipped |
| `weapon_type` | No | derived from `attack_mode` | `ranged`, `melee`, or `chargeable_melee` |
| `charge_time` | For `chargeable_melee` | — | Hold duration in seconds before the charged attack triggers |
| `charged_dmg` | For `chargeable_melee` | — | Base damage of the charged attack, before player stat bonuses |
| any stat field | No | none | See section 6 |

A `chargeable_melee` weapon still uses a normal melee strike when released before
the charge threshold. At or beyond the threshold, release launches its configured
charged attack. The Moonlight Greatsword uses a 0.8-second threshold and launches
a blue horizontal magical arc with a maximum range of 1.5 map tiles. The arc
passes through targets and disappears on wall contact or when its range is spent.
Its configured `dmg: 10` adds to the Ranger's 10-point melee base for 20
uncharged damage; `charged_dmg: 20` adds the same flat bonus for 30 charged
damage, before other stat modifiers and critical hits. The Ranger accepts this
chargeable melee weapon while continuing to reject ordinary melee weapons.

### `armor`

| Key | Required | Meaning |
|---|---|---|
| `slot` | Yes | `helmet`, `chest` or `boots` |
| any stat field | No | See section 6 |

### `consumable`

| Key | Required | Default | Meaning |
|---|---|---|---|
| `heal` | Yes | | Health restored; whole number above 0 |
| `max_stack` | No | 20 | Most units in one inventory slot |

### `bag`

| Key | Required | Default | Meaning |
|---|---|---|---|
| `slots` | Yes | | Inventory slots added on use; whole number above 0 |
| `max_stack` | No | 20 | Most units in one inventory slot |

Inventory capacity never exceeds 40.

## 6. Stat fields

For `weapon` and `armor` only.

| Key | Meaning | Format | Example | Game stat |
|---|---|---|---|---|
| `dmg` | Flat damage added to each attack | whole | `10` | `FLAT_DAMAGE` (new) |
| `attk` | Damage multiplier | multiplier | `1.15` | `DAMAGE` |
| `attk_spd` | Attack speed multiplier | multiplier | `1.1` | `ATTACK_SPEED` |
| `crit` | Added critical hit chance | percent | `5%` | `CRIT_CHANCE` |
| `move_speed` | Movement speed multiplier | multiplier | `1.1` | `MOVE_SPEED` |
| `max_hp` | Maximum health multiplier | multiplier | `1.2` | `MAX_HEALTH` |
| `proj_speed` | Projectile speed multiplier | multiplier | `1.25` | `PROJECTILE_SPEED` |
| `pierce` | Extra targets a projectile passes through | whole | `1` | `PIERCE` |
| `bounce` | Extra wall bounces | whole | `1` | `BOUNCE` |
| `dmg_reduction` | Incoming damage removed | percent | `10%` | `DAMAGE_REDUCTION` (new) |

**Formats**

- **whole:** an integer, 0 or higher.
- **multiplier:** a decimal above 0. `1.0` changes nothing; `0.9` is a 10% penalty.
- **percent:** a number from 0 to 100 followed by `%`.

## 7. How values combine

Multipliers from several items add their differences from 1.0. For example, `1.1` and `1.2` give `1.3`, not `1.32`. This matches how `PlayerStats` sums bonuses today. A total multiplier never drops below 0.1.

| Result | Formula |
|---|---|
| Damage | (base + total `dmg`) × total `dmg_mult`, doubled on a critical hit, minimum 1 |
| Attack cooldown | base cooldown ÷ total `attk` |
| Critical chance | sum of `crit`, capped at 100% |
| Maximum health | 100 × total `max_hp` |
| Damage taken | incoming × (1 − sum of `dmg_reduction`, capped at 75%), minimum 1 |
| Movement and projectile speed | base × total multiplier |
| Pierce and bounce | base + sum |

**Current base values (Sakuya)**

| Stat | Value |
|---|---|
| Ranged damage / cooldown | 10 / 0.55 s |
| Melee damage / cooldown | 15 / 0.40 s |
| Projectile speed | 8 tiles per second |
| Pierce / bounce | 2 / 3 |
| Movement speed | 3.125 tiles per second |
| Maximum health | 100 |

**Example:** `iron_sword` with `attack_mode: melee`, `dmg: 10` and `attk: 1.1` gives 25 damage per swing, with a cooldown of about 0.36 s.

## 8. Equipment rules

- Equipment never stacks.
- Equipping a max-health item raises current health by the same amount. Removing it subtracts that amount, but never below 1.
- Unequipping a weapon returns the player to ranged attacks.

## 9. Errors

The game stops at startup and reports the file, line number and problem for:

- a missing required field
- an unknown key, or a key not allowed for the category
- an invalid value or format
- a duplicate id, or a duplicate key within one item

A missing icon file is the exception: a warning is printed, a placeholder is shown and the game continues.

## 10. Starter file

This holds the four current test items plus two examples (`iron_sword`, `leather_vest`). Icon paths are blank until real files exist.

```text
# Weapons
[blade]
name: Blade
category: weapon
description: Switches attacks to melee.
attack_mode: melee
icon:

[iron_sword]
name: Iron Sword
category: weapon
description: A plain iron sword.
attack_mode: melee
dmg: 10
attk: 1.1
icon:

# Armor
[leather_vest]
name: Leather Vest
category: armor
slot: chest
description: Light protection.
dmg_reduction: 10%
max_hp: 1.2
icon:

[swift_boots]
name: Swift Boots
category: armor
slot: boots
description: Increases movement speed.
move_speed: 1.1
icon:

# Consumables
[medkit]
name: Medkit
category: consumable
description: Restores health.
heal: 25
icon:

# Bags
[satchel]
name: Satchel
category: bag
description: Adds inventory space.
slots: 4
icon:
```

## 11. Adding a new item

1. Add a block with a new id to `../config/items.txt`.
2. Put the icon file in the project and set `icon` to its path.
3. To place the item in the world, reference its id in the test spawns in `Engine`. Placement is not part of this file.

A `consumable` pickup uses the healing sprite set by `HEAL_SPRITE_PATH` in `Engine`. All other pickups use the default pickup shape.
