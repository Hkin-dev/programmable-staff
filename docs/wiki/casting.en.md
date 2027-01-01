# Casting guide · 0.91.0-beta.5

[Home](../../README.en.md) · [Survival guide](../guide.en.md) · [简体中文](casting.md)

<a id="staff-logic"></a>
## Casting order

**Self-damage** Your spells can hurt you even when PvP is disabled. Watch out for returning projectiles, reflected lightsabers and nearby explosions. Self Protection blocks damage and harmful effects from the spell it modifies. Self Isolation also blocks its healing, buffs and teleportation.

**Consumable runes** Black Hole Bolt and TNT runes, including collision, timer and expiration variants, cost one rune per selected slot on a successful cast. Carried spells are paid for at launch. Splitting or triggering again costs no extra runes. Infinity preserves spell runes at full mana cost. All other runes remain reusable, including Supernova.

The diagram shows manual casting. With Auto Cast, hold Use to wait for cooldown and mana, chant and cast again automatically.

```mermaid
flowchart TD
    A["Hold right-click to use staff"] --> B{"Pre-cast check: not exhausted / has projectile / off cooldown / enough mana?"}
    B -->|"Failed"| C["Show reason and stop without starting chant"]
    B -->|"Passed"| D["Begin chanting"]
    D -->|"Released early"| E["Cancel cast: no mana, durability, or cooldown spent"]
    D -->|"Released after chant finishes"| F["Deduct total mana for the whole rune chain"]
    F --> G["Read and execute slots from slot 1 onward"]
    G --> H["Cast limit reached or end of chain"]
    H --> I["Durability -1, staff enters cooldown"]
```

### Rune Reading Rules

| Rune type | What happens when read | Uses cast limit? |
| --- | --- | --- |
| Empty slot / Tool runes | Skipped; tool runes provide left-click passive abilities (such as mining) and do not join the spell chain. | No |
| Modifiers | Place before the projectile. Hold Shift to see the active modifiers for each shot. | No |
| Multicast (Double / Triple / Quad / Octal / Exhaust Cast) | Adds 1, 2, 3 or 7 spell slots to this layer, or removes its limit. Bonuses stack. | No |
| Split (Split Two / Three / Ten) | Turns each shot into multiple spread projectiles; remains active until reading ends. | No |
| Projectile runes | Fires the projectile using the accumulated cast state. | Yes (1 cast) |
| Experimental large-scale spells | Cast directly or place after a trigger projectile. | Yes (1 cast) |
| Trigger projectiles (Collision / Timer / Expire) | Pack the next spell with its modifiers. Nested triggers finish their own packs before the parent resumes. Empty packs fire nothing extra. | Yes (1 cast) |
| Digit Rune N | Inserts a copy of slots N through the end, then continues. Each physical digit slot activates once per cast, shared with its copies. Copies add no mana or chant cost. | No |
| Reverse Digit Rune N | Counts N slots from the end, including empty slots. Reads backwards from there through slot 1 and resumes. Each physical digit activates once per cast. | No |
| Greek letter runes | α copies the first eligible spell or modifier, Γ the last, τ the next two and Ω all of them. μ copies active modifiers, Φ copies projectiles and ζ borrows a random spell or modifier from another staff. Σ is reserved. Each letter slot activates once per cast, even when forward or reverse digits revisit it. Copies preserve the original rune and use no cast slots. The casting staff pays its full loadout cost. Both sets of digits and the seven active letters can appear in regular Ancient City chests and ice boxes, each with about a 1.0345% chance per chest. Sigma is excluded. | No |
| Spell Copy | Replays the projectile spells already cast this round. | No |

Once the cast limit runs out, any remaining runes are skipped, though their mana cost was already included in the upfront deduction.

### Walkthrough Example

Consider a **Sorcerer Staff** (base cast limit `2`) with six slots filled in order: `Speed Boost Rune → Double Cast Rune → Spark Bolt Rune → Piercing Rune → Spark Bolt on Collision Rune → Magic Bolt Rune`.

| Slot | Installed rune | What happens during the read |
| --- | --- | --- |
| Slot 1 | Speed Boost Rune | Records Speed Boost so subsequent projectiles fly faster. |
| Slot 2 | Double Cast Rune | Raises the outer limit from 2 to 3. |
| Slot 3 | Spark Bolt Rune | Fires one Spark Bolt, leaving 2 outer casts. |
| Slot 4 | Piercing Rune | Adds Piercing to the cast state for all later projectiles. |
| Slot 5 | Spark Bolt on Collision Rune | Fires one carrier with Speed Boost and Piercing. One outer cast remains, but slot 6 belongs to the carrier. |
| Slot 6 | Magic Bolt Rune | Travels inside the Spark Bolt from slot 5 and fires from the impact point. |

This unenchanted Sorcerer Staff spends `20 + 20 + 15 + 100 + 20 + 20 = 195` mana, leaving 5 from a full charge. Chanting takes `10 + 5 + 2 + 5 + 20 + 5 + 5 = 52` ticks, or 2.6 seconds.

### Mana, Cooldown & Durability

- **Casting requirements** Equip a spell, wait for cooldown and keep durability above 1. Repair an exhausted staff at an anvil. Blood Pact can pay a mana shortfall with health.
- **Mana** The staff charges for the whole program at release. Collision, timer and expiration variants cost 5 more mana than their base projectile with the same chant time. Mana also regenerates in your inventory.
- **Chanting** Start with 10 ticks, add rune chant times and adjust for staff speed. Each level of Efficiency cuts chant time by 10%. Releasing early during a manual cast spends no mana or durability and starts no cooldown.
- **Cooldown** Each staff has its own timer. Quick Charge reduces base cooldown by 10% per level. Each active Cooldown Reduce rune then removes one second, down to zero.
- **Aiming & target perception**: Casts aim along your crosshair by default. **Farsight** runes enable long-range single-target selection, while **Wide Perception** runes enable close-range multi-target selection, cycling selected targets across fired projectiles.

> [!TIP]
> **Cooldown Reduce Rune** only shortens post-cast cooldown; **Charge Reduce Rune** only shortens pre-cast chant time.

<a id="large-spells"></a>
## Experimental large-scale spells

All eight large-scale runes are reusable and have no crafting recipes. A hidden quest awards Solar Descent and Supernova in Survival. Hover over a rune or equipped staff to see the gold Experimental label and red warnings.

> [!WARNING]
> Back up your world before casting. Infected creatures can carry the disease beyond the petals, and a black hole can permanently destroy terrain and the contents of chests.

| Spell | Mana | Effects and risks |
| --- | ---: | --- |
| Heaven’s Gate | 600 | Twelve shafts of light circle the seal. The central beam expands to a radius of about 61 blocks. The ring and the beam can each hit exposed players, including the caster, and hostile mobs. |
| Scarlet Wastes | 1000 | A crimson rose blooms overhead for three hours with a radius of 192 blocks. Even the caster can become infected. Milk cannot cure the disease. The dead turn into roses. |
| Supernova | 1000 | Pulls in creatures and items within 84 blocks before erupting. The caster can die, and the shock wave can tear up surface blocks up to 160 blocks away. |
| Time Stop | 1000 | Freezes time within 128 blocks for 30 seconds, including the caster. Arrows resume their flight and stored melee hits land together when time restarts. |
| Solar Descent | 1000 | A movable sun appears at Y=10,000. The heat wave below can ignite exposed creatures and evaporate shallow water. |
| Permafrost | 1000 | Freezes water, lays down snow and can trap creatures in breakable ice shells. |
| Skyfall | 1000 | A meteor launches nearby creatures into the air and leaves a lava crater. |
| Rain of Starblades | 1000 | 216 blades land in an expanding pattern. Rings mark the impact points in advance. |

[How to obtain all eight spells and check chant times](../guide.en.md#large-spells)
