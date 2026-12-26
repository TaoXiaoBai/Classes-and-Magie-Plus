# Forge

[🇫🇷 Français](Forge.md) · 🇬🇧 English

File: `jobs/forge.yml`.

## Principle

Enable `modules.forge` in `config.yml`. In `jobs/forge.yml`, `crafter-source` selects who gets a quality roll:

| Source | Eligible crafts | Forge level |
|---|---|---|
| `cam` (English preset) | Built-in job and material match `crafters` | Built-in job level, plus applicable specialization bonuses |
| `jobs-plugin` (Chinese preset) | Jobs Reborn job and material match `jobs-plugin.crafters` | Highest matching Jobs level × `level-scale`, rounded down and capped at `max-forge-level` |
| `anyone` | Material matches `anyone.targets` (empty by default) | Fixed `anyone.level` |

With the supplied scale of 0.2 and cap of 50, Jobs level 75 gives forge level 15. Without the Jobs hook or a matching job, `jobs-plugin` skips the roll rather than falling back to `cam`. This setting does not change [gem job checks](EN-Gems-and-jewelcrafting.md).

Take the result with a normal click and an empty cursor. A qualifying craft gets:

- a **rarity**,
- **random stats**, positive or negative,
- **gem sockets**,
- the blacksmith's signature.

The higher the job level, the more likely the high rarities. Quality items are crafted one at a time (no Shift + click). Stats apply when the item is **equipped** (weapon in hand, armor worn, shield in off hand).

```yaml
crafters:
  forgeron:
    targets:
      - "(IRON|GOLDEN|DIAMOND|NETHERITE|CHAINMAIL)_(SWORD|AXE|HELMET|CHESTPLATE|LEGGINGS|BOOTS)"
      - "SHIELD"
      - "BOW"
      - "CROSSBOW"
      - "MACE"
```

## Rarities

Relative chance = `max(min-weight, weight + weight-per-level × level)`.

| Rarity | Min. level | Stats | Sockets | Power | Chance for a stat to be negative |
|---|---|---|---|---|---|
| Common | — | 0-1 | 0 | ×0.6 | 50% |
| Uncommon | — | 1-2 | 1 | ×0.8 | 35% |
| Rare | 5 | 2-3 | 1 | ×1.0 | 25% |
| Epic | 15 | 3-4 | 2 | ×1.25 | 15% |
| Legendary | 25 | 4-5 | 3 | ×1.5 | 5% |
| **Unique** | 30 | fixed | fixed | — | — |

The blacksmith's specialization adds levels to the roll (`rarity-levels`) and strengthens stats (`power`) in its field.

## Possible stats

`stat-pool` lists the stats per item type (`weapon`, `ranged`, `armor`) with a `[min, max]` range before the rarity multiplier. A negative stat is the rolled value × `negative-scale` (0.6), subtracted.

```yaml
stat-pool:
  weapon:
    melee-damage: [0.02, 0.08]
    crit-chance: [0.01, 0.05]
    health: [1, 3]
```

## Unique items

Each unique item can be forged **only once on the whole server**. When the roll gives "Unique", a unique item that is still free and compatible with the material is chosen. If none is left, the item becomes Legendary.

```yaml
uniques:
  excalibur:
    name: "<gold><bold>Excalibur"
    materials: ["*_SWORD"]
    lore: ["<gray>The sword of the legendary king."]
    sockets: 3
    stats: {melee-damage: 1.2, crit-chance: 0.1, health: 4}
```

The history is stored in `forge-uniques.yml` (who forged it, when). `/class admin releaseunique <id>` makes it available again (for example if the item was destroyed). The old copy, if it still exists, **loses its power**: it breaks as soon as it is in a player's inventory. So there are never two active copies.

A forged item upgraded to netherite at the smithing table keeps its rarity, stats and gems, and its name is updated.

Admin: `/class admin forge <player> <rarity>` applies a rarity to the item held in hand (for testing).

## Gear operations

Use `/class admin gear <player> <slot> <operation> [value]` with an online player. Choose `hand`, `offhand`, `head`, `chest`, `legs`, `feet` or a numeric inventory index (0–8 hotbar, 9–35 backpack). Check the slot carefully: an unrecognized text slot defaults to the main hand.

- `forge <rarity>` applies quality with a signature; `loot <rarity>` removes the signature. These operations can process named equipment, including scripted drops, independently of crafting targets. The first forge of a named item saves its original name and lore.
- `reroll` replaces random stats without a specialization bonus. It keeps rarity, sockets and gems, and rejects unique or unforged items.
- `socket` consumes one compatible cut gem from the off hand on success. Use a different slot for the target.
- `plus <n>` sets the displayed upgrade suffix, not a stat multiplier. `req <n>` gates the gear and gem bonuses behind the `requirement-permission` pattern. A value of `0` clears the corresponding setting.
- `refresh` rebuilds item lore. `stats` recalculates the player's stats after a permission change; supply a slot even though this operation ignores it.

## What cannot be done

- Automatic crafting matches material names, not custom item IDs. The admin operations above are separate from normal crafting.
- The plugin cannot prevent a unique item from being destroyed (lava, cactus…); it must then be released manually.
- A released copy stored in a chest only breaks when a player picks it up.
