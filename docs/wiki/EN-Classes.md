# Choosing a class and a subclass

[简体中文](ZH-Classes.md) · [All 85 skills and loadouts](EN-Skills.md) · [Français](Classes.md)

Choose one base class with `/class choose`. Learn a skill at class levels 1, 3, 5, 8, 10, 13 and 16. At **level 20 with your current class trial passed**, choose one of two routes with `/class subclass`. Keep all seven base skills and gain one at 20, 25, 30, 35 and 40. You eventually equip eight of twelve; advancing does not displace old skills automatically.

The menu directs you to the town trial arena: three solo waves in four minutes, free retry after 30 seconds on failure. Registration and the arena require companion server content; the plugin alone does not build the arena. Kill and cast counts do not substitute for the trial. Choosing consumes the pass. You cannot switch branches directly. `/class reset` requires permission and server approval through settings; read the level and race retention notice before confirming.

## Reading the numbers

These are bundled English defaults before equipment, race and talents. HP means bonus health points. For HP, mana and mana per second, each pair is **start / growth**: start + growth × (level − 1). The Chinese defaults have half the HP growth. A factor of 1.25 means +25% for that component, not final damage. Subclasses override specific stats, inheriting the rest. A replacement flaw list discards base flaws.

## Warrior · `guerrier`
| Class | HP | Mana | Regen | Melee | Ranged | Magic | Taken |
|---|---:|---:|---:|---:|---:|---:|---:|
| Warrior | 8 / 0.3 | 50 / 0.5 | 1.5 / 0 | 1.25 | 0.75 | 0.6 | 0.85 |
| Berserker | 6 / 0.3 | 50 / 0.5 | 1.5 / 0 | 1.5 | 0.75 | 0.6 | 1.0 |
| Paladin | 10 / 0.3 | 90 / 1.5 | 2 / 0 | 1.15 | 0.75 | 1.0 | 0.8 |

**Warrior** `guerrier` · Taunt pursuers away from allies, then Plant banner. Split ranks opens a lane; Hold ground stops knockback, not damage.

Base flaws: +30% magic and poison damage taken; Bows and crossbows: -40% damage; Gets hungry 30% faster.

**Berserker** `berserker` · Close with Vendetta and use Blood rage. For recovery, use War draught and land a hit. For a crowd, end rage early with Break siege; the sweep itself cannot steal life from rage.

Additional flaws: Cannot use a shield; Healing received -30%.

**Paladin** `paladin` · Cross the pursuit path with Escort link. Use Intercede for one ally or Keep oath to move existing absorption. Neither saves a lethal hit.

Replacement flaws: Heavy armor: gets hungry 25% faster; Ranged weapons: -50% damage; Heavy armor: +50% fall damage.

## Mage · `mage`
| Class | HP | Mana | Regen | Melee | Ranged | Magic | Taken |
|---|---:|---:|---:|---:|---:|---:|---:|
| Mage | -4 / 0.15 | 150 / 3 | 4 / 0.05 | 0.6 | 0.8 | 1.3 | 1.1 |
| Pyromancer | -4 / 0.15 | 150 / 3 | 3.5 / 0.05 | 0.6 | 0.8 | 1.45 | 1.1 |
| Cryomancer | -2 / 0.15 | 150 / 3 | 4 / 0.05 | 0.6 | 0.8 | 1.3 | 1.0 |

**Mage** `mage` · Star eye changes the missile origin; use Refraction around cover. Stand safely for Reflux or cash out an unneeded Mana shield with Dispel shell.

Base flaws: No heavy chestplate/leggings or shield; Swords, axes and maces: -30% damage; +15% melee damage taken.

**Pyromancer** `pyromancien` · Ignite with Fireball, then Draw Flame for space. Undying Ember preserves only the original window when rain douses your own Fireball ignition. Walk with Burning aura, then spend it on Ember trail.

Additional flaws: Slow and weakened in water; +50% freezing and drowning damage.

**Cryomancer** `cryomancien` · Use Thin ice against pursuit or convert it to Frost seal against arrows. Follow Frost nova with Ice lance for single targets. Shatter frost instead spreads damage; leftover freeze alone no longer grants your lance bonus on the original foe.

Additional flaws: +60% fire damage taken; No mana regeneration in the dark.

## Archer · `archer`
| Class | HP | Mana | Regen | Melee | Ranged | Magic | Taken |
|---|---:|---:|---:|---:|---:|---:|---:|
| Archer | 0 / 0.2 | 80 / 1 | 2.5 / 0 | 0.75 | 1.35 | 0.8 | 1.0 |
| Hunter | 0 / 0.2 | 80 / 1 | 2.5 / 0 | 0.75 | 1.4 | 0.8 | 1.0 |
| Ranger | -2 / 0.2 | 80 / 1 | 2.5 / 0 | 0.75 | 1.45 | 0.8 | 1.0 |

**Archer** `archer` · Tether a pursuer. Vault clears low obstacles, Backflip creates distance and Woodland step dodges sideways. They share a movement cooldown; plan one escape at a time.

Base flaws: No diamond or netherite chestplate/leggings; Axes and maces: -40% damage; +30% explosion damage.

**Hunter** `chasseur` · Mark prey and set Bear trap. Move trap if the route changes; it does not refresh the timer. Let marked prey step on the trap for Reel net. Choose Trail snare instead to catch a crossing mob.

Additional flaws: Gets hungry 40% faster.

**Ranger** `rodeur` · Wind shift tracks a moving pack. Hold volley saves the last two waves for regrouping, but missing the second press loses them. Prime Pinning line before Arrow rain in a corridor.

Additional flaws: +20% melee damage taken.

## Assassin · `assassin`
| Class | HP | Mana | Regen | Melee | Ranged | Magic | Taken |
|---|---:|---:|---:|---:|---:|---:|---:|
| Assassin | -2 / 0.2 | 70 / 1 | 2.5 / 0 | 1.15 | 0.9 | 0.8 | 1.1 |
| Shadow | -2 / 0.2 | 70 / 1 | 2.5 / 0 | 1.3 | 0.9 | 0.8 | 1.1 |
| Duelist | 2 / 0.2 | 70 / 1 | 2.5 / 0 | 1.15 | 0.9 | 0.8 | 1.0 |

**Assassin** `assassin` · Set Afterimage to lay Tripwire along your return path. Sheath blade stores unused charges; Sever vein scales with poison time on the foe, not charges on the blade.

Base flaws: Light armor only, no shield; Weakened in full sunlight.

**Shadow** `ombre` · Borrow shadow spends your return, so check the dark landing first. Avoid attacking after Shadow veil and Snuff light. Rear guard breaks Vanish to cover a retreat.

Additional flaws: Healing received -25%.

**Duelist** `duelliste` · Time Disarm turn as a pursuer enters reach. Parry a basic attack, then immediately Lunge and use Riposte path. To escape instead, spend Parry early on Slip past and forgo the counter.

Replacement flaws: Bows, tridents and axes: -50% damage; No shield or netherite armor.

## Cleric · `clerc`
| Class | HP | Mana | Regen | Melee | Ranged | Magic | Taken |
|---|---:|---:|---:|---:|---:|---:|---:|
| Cleric | 0 / 0.2 | 120 / 2 | 3.5 / 0 | 0.8 | 0.7 | 1.1 | 0.95 |
| Priest | -2 / 0.2 | 160 / 2 | 4.5 / 0 | 0.8 | 0.7 | 1.2 | 0.95 |
| Druid | 4 / 0.2 | 120 / 2 | 3.5 / 0 | 1.0 | 0.7 | 1.15 | 0.95 |

**Cleric** `clerc` · Guiding light stops at the first wounded ally, so check the firing line. Life line refunds HP after damage. Use Overflow before Heal to share excess healing.

Base flaws: Swords and bows: -40% damage; Cannot wear netherite.

**Priest** `pretre` · Seal a melee ally. Absolution trades the heal for fire or poison removal. For multiple casualties, prime Dawn prayer before Heal instead of Overflow.

Additional flaws: +15% physical damage taken.

**Druid** `druide` · Use Seed drop during Roots. After expiry let an injured ally collect it or spend it on Sprout step. Against fresh pursuit, Branch wall trades remaining damage for a barrier.

Replacement flaws: Leather, chainmail or gold armor only; +40% fire damage taken.

## Configuration checks

Normal advancement requires exactly two rules: `LEVEL` amount 20 and `COUNTER` target `town_trial_<base class ID>` amount 1. Both Warrior branches use `town_trial_guerrier`. The service also checks the current class and trial state. Missing rules, extra rules and old kill requirements block normal advancement. Flaw summaries are shorthand: for Mage and Assassin the base restrictions specifically cover iron, diamond and netherite chestplates and leggings, plus shields. Check the material and cause lists in `classes.yml`.

## Stats

| Key | Effect | Type |
|---|---|---|
| `health` / `health-per-level` | Bonus health (half-hearts) | additive |
| `mana` / `mana-per-level` | Maximum mana | additive |
| `mana-regen` / `mana-regen-per-level` | Mana per second | additive |
| `melee-damage`, `ranged-damage`, `magic-damage` | Damage (1.2 = +20%) | multiplier |
| `damage-taken` | Damage taken (0.8 = −20%) | multiplier |
| `speed`, `attack-speed` | Speed (+0.1 = +10%) | additive |
| `armor` | Armor points | additive |
| `crit-chance`, `crit-multiplier` | Melee critical hits | additive |

These keys are the same everywhere: races, traits, jobs, attributes, skill tree, forge, gems.

## Weaknesses (`flaws`)

Weaknesses specific to a class are written directly in its `flaws` key. To impose a reusable weakness from `weaknesses.yml`, add `weaknesses: [id]` (see [Weaknesses](EN-Weaknesses.md)).

| Type | Parameters | Example |
|---|---|---|
| `DAMAGE_TAKEN` | `causes`, `damagers`, `multiplier` | Mage: +15% melee damage taken |
| `DAMAGE_DEALT` | `kinds` (MELEE, RANGED, SKILL), `targets`, `multiplier` | −15% ranged damage |
| `FORBIDDEN_ARMOR` | `materials` | Mage: no shields or iron chestplates |
| `WEAPON_PENALTY` | `materials`, `multiplier` | Cleric: −40% with a sword |
| `WATER_WEAKNESS` | — | Slow and weak in water |
| `SUNLIGHT_WEAKNESS` | — | Assassin: weak in full sunlight |
| `HUNGER` | `multiplier` | Warrior: faster hunger |
| `HEALING_REDUCTION` | `multiplier` | Reduced healing received |
| `DARKNESS_MANA_BLOCK` | — | No regeneration in the dark |
| `MANA_REGEN` | `multiplier` (0 = blocked) | Mana twice as slow |
| `EFFECT` | `effects` (`"slowness:1"`) | Slowed in water |
| `PERIODIC_DAMAGE` | `damage`, `interval` (s), `fire-ticks` | Burns in the sun like a vampire |

**Every weakness accepts conditions**: it only applies when all of them are true.

```yaml
flaws:
  - type: PERIODIC_DAMAGE
    damage: 1
    interval: 3
    fire-ticks: 60
    conditions: {time: DAY, under-sky: true, weather: [CLEAR]}
    description: "Burns in the sun"
```

Available conditions: `time`, `weather`, `dimensions`, `worlds`, `biomes`, `light-below`, `light-above`, `under-sky`, `in-water`, `in-rain`, `in-lava`, `health-below`, `health-above`, `y-below`, `y-above`, `sneaking`, `sprinting`, `gliding`, `holding`, `wearing`, `permission`, `chance`. Details on the [Weaknesses](EN-Weaknesses.md#conditions) page.

`inherit-flaws: false` on a subclass so it does not take over the parent's weaknesses.

## What cannot be done

- No multiclassing: a player has **one** class and at most **one** subclass.
- No sub-subclass (a subclass cannot have its own subclasses).
- A new skill **type** requires Java (see [Commands → API](EN-Commands.md)) or MythicMobs (`MYTHIC` type).
