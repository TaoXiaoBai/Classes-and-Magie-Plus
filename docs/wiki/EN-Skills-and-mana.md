# Skills and mana

[🇫🇷 Français](Compétences-et-mana.md) · 🇬🇧 English

## Casting a skill

Open `/class skills` to browse the [skill library](EN-Skills.md), then `/class bar` to equip up to eight unlocked skills. Newly learned skills try to fill free slots; a full bar does not erase an existing choice. Clearing a known skill keeps it off the bar until you put it back.

1. **F** (swap hands): the hotbar shows the **skill icons** in slots 1 to 8. The weapon stays in hand in slot 9.
2. **1 to 8** (or the mouse wheel) casts the skill. The icon shows the cooldown (remaining seconds), turns blue when mana is missing, grey when the skill is locked.
3. **F** again, a click in the inventory or 15 s without casting: back to the normal hotbar. Minecraft does not tell the server when players open their own inventory: the first click leaves the mode.

Slots without a skill are filled with a grey square (`casting.empty-slot-icon`), so picked-up loot goes to the inventory and not to the hotbar.

Hotbar items are saved while in skill mode, even after a death or a crash.

Use `/cast 1` for the skill in slot 1 or `/cast charge` for an equipped skill by ID. Neither command bypasses the loadout. `/cast` without arguments opens the library.

## Editing the loadout

- `/class bar set 1 charge` assigns Charge to slot 1 for a Warrior. If it was already equipped elsewhere, the two slots swap. `/class bar clear 1` removes it.
- `/class bar apply charge - - - - - - -` replaces the **entire** bar with Charge alone. Submit exactly eight entries; use `-` for each empty slot. Duplicate, unavailable or locked skills and missing `requires-equipped` dependencies invalidate the whole change.
- Edits are blocked while dead, during an activity lock or for 10 seconds after combat activity, including a successful initial cast. This timer is separate from the mana regeneration penalty.

Settings in `config.yml → casting`: `swap-hands-toggle`, `require-sneak` (F while sneaking), `timeout-seconds` (0 disables the timeout), `locked-icon`, `pvp`. Set `ignore-while-sneaking: true` with `require-sneak: false` to leave Shift + F available to other plugins when entering skill mode.

## Defining a skill

```yaml
skills:
  charge:
    type: CHARGE            # implementation
    name: "<red>Charge"
    description: ["<gray>Rushes forward and knocks enemies back."]
    icon: IRON_BOOTS
    icon-model: "mypack:skills/charge"    # resource pack model (optional)
    custom-model-data: 1001               # alternative (optional)
    mana: 20
    health-cost: 0          # half-hearts
    cooldown: 8             # seconds
    unlock-level: 1
    params: {damage: 6, distance: 8}
```

The eight-slot limit applies to equipped skills, not the class library. `requires-equipped` lists skill IDs that must occupy other slots. Avoid dependency cycles or chains that need more than eight slots including the skill itself.

Set `cooldown-group` to share a timer and `group-cooldown` for its duration in seconds (default 3). Normally both the personal and group timers must expire. Skills with a live follow-up phase can be used again during that phase before the normal cooldown check, without paying the initial cost again.

## Skill types

Use the `type` from the corresponding entry in `classes/classes.yml` (for example `CHARGE`), not the translated display name. See [Skills and loadouts](EN-Skills.md) for class and subclass choices.

Heals and buffs (`HEAL`, `BLESSING`, `WAR_CRY`, `HOLY_SHIELD`…) **only affect the caster and their party**. Offensive skills hit allies only if the party has enabled friendly fire.

## MythicMobs skills

```yaml
  shadow_orb:
    type: MYTHIC
    name: "<dark_purple>Shadow orb"
    icon: ECHO_SHARD
    mana: 25
    cooldown: 8
    params: {skill: "MyMythicSkill", power: 1.0}
```

Mana and cooldown are handled by Classes and Magie, the effect by MythicMobs.

## Mana

- Maximum and regeneration come from the class, level, race, traits, attributes, skill tree and equipment.
- Each regeneration step restores `regen per second × regen-interval-ticks / 20`, capped at maximum mana. The default interval is 20 ticks. Dead players do not regenerate.
- For 5 seconds after the last recorded combat hit, `mana.regen-in-combat: false` suspends recovery. With the supplied `true` setting, `mana.combat-regen-multiplier: 0.5` halves it instead. For example, 6 mana per second becomes 3 per 20 ticks.
- An active `DARKNESS_MANA_BLOCK` stops recovery below light level 8. Active `MANA_REGEN` weaknesses multiply the result. `/class info` reports the underlying rate, not the amount restored on a particular tick.

## Arrows

Skill arrows, and arrows shot with a bow by players, hit even if the target has just taken damage. In Minecraft they would bounce off without damage, for example on a zombie burning in the sun. For bows, this is set in `config.yml → combat.bow-ignores-hit-delay` (`false` = Minecraft behaviour). Crossbows keep the Minecraft behaviour because of the Multishot enchantment.

## What cannot be done

- No more than 8 skills in the hotbar.
- Equipping a dependency does not cast it automatically.
- New mechanics require Java (`CykClassesAPI.registerSkillType`) or MythicMobs.
