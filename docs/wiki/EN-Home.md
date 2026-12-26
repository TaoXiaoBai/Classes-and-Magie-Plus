<p align="center"><img src="icon.png" width="128" alt="Classes and Magie"></p>

# Classes and Magie+ · Paper 26.3

[简体中文](ZH-Home.md) · English · [Français (upstream reference)](Home.md)

The Zhonggu Town v28 candidate `1.12.0-plus6-cam1` uses source `f6bd44c`. Edit `docs/wiki/` by pull request. Wiki publication is manual. New installations start in English; `fr` and `zh` presets are available. Some skill names are still Chinese. Match skills by ID.

## Start here

1. Choose a class with `/class`. Look up your next unlock in the [85-skill catalogue](EN-Skills.md).
2. Check `/class skills`, equip a compatible set with `/class bar` outside combat, then use F and slots 1–8 or `/cast 1`.
3. Invest through `/class tree` and `/class stats`. At level 20 you need a trial pass for your current class before choosing one of two routes via `/class subclass`. **Operators:** the external trial is not bundled. Read [installation](EN-Installation.md) and [commands](EN-Commands.md) before upgrading.

## Optional character creation steps

The full flow below applies only with the relevant modules enabled. The town preset skips races, traits, weaknesses, jobs, kits, titles and quests; it also disables gems and item restrictions.

1. **Class** (`/class`): Warrior, Mage, Archer, Assassin, Cleric → starter kit. Once the class is chosen, `/class` opens the character menu (class, race, traits, weaknesses, job, skill tree, attributes, titles, quests).
2. **Race** (`/race`): bonuses, weaknesses, and penalties when the race does not suit the class.
3. **Traits** (`/traits`): 3 randomly rolled traits, limited rerolls, unique traits.
4. **Weaknesses** (`/weaknesses`): imposed by the race or class, or rolled randomly depending on them.
5. **Job** (`/metier`): a single job, which unlocks actions and recipes by level.
6. Progression: class levels, **subclass**, **skill tree** (`/class tree`), **attributes** (`/class stats`), job **specialization** at level 20.
7. **Titles** (`/titles`) unlocked by the player's actions, shown above the head, with or without effects.
8. **Quests** (`/quests`), all optional: tutorial offered at the end of creation, main story, class quests, side and secret quests.

Creation steps cannot be skipped by closing the menu (it opens again), and rolled traits and weaknesses still have to be confirmed after a disconnect. Closing the job menu means "choose later". A player who dies during creation gets the current step back on respawn. Can be disabled with `force-class-selection: false`.

During creation, the player is **protected**: no damage taken, ignored by monsters, and unable to attack (`creation-protection: false` to disable).

## Pages

| Page | Content |
|---|---|
| [Installation](EN-Installation.md) | Requirements, compatible plugins, configuration files, modules |
| [Classes](EN-Classes.md) | Classes, subclasses, stats, weaknesses, conditions |
| [Skills and mana](EN-Skills-and-mana.md) | Skill hotbar, mana, skill types, MythicMobs |
| [Levels and XP](EN-Levels-and-XP.md) | XP curve, XP per monster |
| [Races and traits](EN-Races-and-traits.md) | Races, class penalties, traits and unique traits |
| [Weaknesses](EN-Weaknesses.md) | Every weakness: imposed, random, conditions |
| [Progression](EN-Progression.md) | Skill tree and attributes |
| [Titles](EN-Titles.md) | Rarities, unique and secret titles, conditions, effects, display |
| [Quests](EN-Quests.md) | Tutorial, story, class, side and secret quests, journal, quest tracker |
| [Jobs](EN-Jobs.md) | Jobs, restrictions, levels, recipes, specializations |
| [Forge](EN-Forge.md) | Rarities, random stats, unique items |
| [Gems and jewelcrafting](EN-Gems-and-jewelcrafting.md) | Raw gems, cutting, rarity, purity, socketing |
| [Items](EN-Items.md) | Starter kits, item restrictions, custom items |
| [Parties and chat](EN-Parties-and-chat.md) | Parties, rules, party chat |
| [HUD](EN-HUD.md) | Floating damage, target health, XP |
| [Commands](EN-Commands.md) | Commands, permissions, placeholders, API |
| [Limits](EN-Limits.md) | What the plugin does not do |

## Stat calculation order

A player's final stats are added or multiplied in this order:

`class (+ subclass) → race → race/class penalty → traits → weaknesses → job → specialization → equipped title → attributes → skill tree → forged equipment and gems`

"Additive" values (health, mana, armor…) are added; multipliers (damage, damage taken) are multiplied.
