# Survival guide · 0.91.0-beta.5

[Project home](../README.en.md) · [Casting rules](wiki/casting.en.md) · [简体中文指南](guide.zh-CN.md)

## Craft the Apprentice Staff

Place one copper ingot, one iron ingot and two sticks in a crafting table.

| Left | Middle | Right |
| --- | --- | --- |
| Empty | Copper ingot | Iron ingot |
| Empty | Stick | Empty |
| Stick | Empty | Empty |

Combine one Nether quartz and one amethyst shard in any order to make **one Blank Rune**. Use it to craft **one Spark Bolt Rune**.

| Left | Middle | Right |
| --- | --- | --- |
| Redstone dust | Lapis lazuli | Redstone dust |
| Lapis lazuli | Blank Rune | Lapis lazuli |
| Redstone dust | Lapis lazuli | Redstone dust |

Editing a staff requires **Mana Tide**, even in Creative. Combine a glass bottle, lapis lazuli and an amethyst shard in any order and drink the Mana Bottle for 60 seconds of editing time. You can also stand within four blocks of a level-30 enchanting table. The editor closes when the effect ends. Installed runes stay in place and you can still cast.

## Fire your first bolt

1. Hold the Apprentice Staff, sneak and press Use Item (right-click by default) to open the editor.
2. Pick up one Spark Bolt Rune from your inventory and put it in the first staff slot. Close the editor.
3. Stop sneaking, aim and hold right-click. Release when **Ready** appears to fire the bolt. Releasing early interrupts the chant.

**Consumable runes** Black Hole Bolt and TNT runes, including collision, timer and expiration variants, cost one rune per selected slot on a successful cast. Carried spells are paid for at launch. Splitting or triggering again costs no extra runes. Infinity preserves spell runes at full mana cost. All other runes remain reusable, including Supernova.

Reopen the editor with Mana Tide to recover or rearrange runes. If the spell costs more than the staff can hold, remove runes, enchant the staff or use another staff. Blood Pact can cover a mana shortfall with health, leaving at least half a heart.

## Try a two-rune spell

All four Survival staffs read their runes in slot order. Put a modifier before the projectile you want it to affect. A collision trigger carries the spell that follows it and casts that spell at the point of impact.

| Effect | Crafting instructions | Staff slots, left to right |
| --- | --- | --- |
| Steer a Mini Magic Bolt toward a target | Use a Blank Rune in the center for both recipes. Homing I takes Nether quartz in the corners and ender pearls on the sides. Mini Magic Bolt takes paper in the corners and lapis lazuli on the sides. | Homing I → Mini Magic Bolt |
| Release a Magic Bolt on impact | Combine Spark Bolt and flint in any order for its collision variant. For Magic Bolt, place a Blank Rune in the center, amethyst shards in the corners and lapis lazuli on the sides. | Spark Bolt on Collision → Magic Bolt |

### Cast forward and backward together

Equip **Front and Back Cast → Magic Bolt → Arrow** in that order. Release once to fire the bolt forward and the arrow behind you. For a bolt in each direction, equip two Magic Bolt Runes after the cast rune. A single bolt only fires forward.

Place a Blank Rune in the center of the crafting table, lapis lazuli in each corner and a compass on each side. This makes one reusable Front and Back Cast Rune. It adds 20 mana and 2 ticks of chant time. The bolt and arrow setup costs 50 mana in total.

## Craft staffs and expand rune slots

Craft any of the four staffs directly at a crafting table. Put a copper ingot in the top middle, the core material from the table below in the top right, and sticks in the center and bottom left.

**Find your first Rune Slot Upgrade Template** in an Ancient City chest or ice box. Each has a separate 15% chance to generate one template alongside its other loot.

**Copy a template** at a crafting table. The grid below consumes one template, four copper ingots and four amethyst shards and yields two templates. Keep one for the next copy.

| Left | Middle | Right |
| --- | --- | --- |
| Copper ingot | Amethyst shard | Copper ingot |
| Amethyst shard | **Template** | Amethyst shard |
| Copper ingot | Amethyst shard | Copper ingot |

**Add a slot** at a smithing table. Put the **template on the left, the staff in the middle and a diamond on the right**. Each expansion consumes one template and one diamond and adds one editable slot at the end. Every staff allows 10 expansions, including any already applied. Names, enchantments, durability, mana, cooldowns and rune positions stay intact.

All 32 exploration staffs can go from 10 to 20 editable slots. Their 1–3 fixed slots stay in place and are counted separately.

| Staff | Core material | Slots (base → full) | Maximum mana | Anvil repair material |
| --- | --- | ---: | ---: | --- |
| Apprentice Staff | Iron ingot | 4 → 14 | 100 | Copper ingot |
| Sorcerer Staff | Gold ingot | 6 → 16 | 200 | Amethyst shard |
| Expert Staff | Netherite ingot | 8 → 18 | 400 | Nether quartz |
| Master Staff | Nether star | 10 → 20 | 800 | Blaze rod |

To experiment in Creative, open the **Programmable Staff** tab for all four staffs and the rune selection.

![The creative tab in Simplified Chinese, showing the four Survival staffs, the upgrade template and projectile runes](images/creative-tab.png)

## Ancient City chests

Each regular Ancient City chest and ice box has a **30%** chance to contain **one extra rune** when its loot first generates. All 29 runes have equal odds, about **1.0345%** each per chest. The pool includes True Strike, Magic Eater, ten forward digits, ten reverse digits and seven Greek letters (α, Γ, τ, Ω, μ, Φ, ζ). Sigma (Σ) is inactive and excluded from chest loot. Loose runes and exploration staffs can appear together. Existing loot stays unchanged.

## Summoning creatures

From 0.30.58 onward, Survival summon shots spawn the corresponding entity when they hit a block or creature within 96 blocks of the caster. Hostile mobs can attack you. Vanilla damage, loot and despawn rules apply. The old six-projection limit and timer are gone. Summoning the Ender Dragon requires defeating it first. Summoning the Wither requires the vanilla beacon advancement.

A ten-way split followed by a zombie summon fires ten shots. Each can summon once on impact. Misses summon nothing. Adding a second ten-way split still gives ten shots.

## Virtual flight

Place **World Heart and Phasing** on the same layer before a moving projectile, in either order. Hold Shift over the staff to see the estimated range in metres. The straight transit segment skips intervening chunks, creatures and homing checks. The projectile becomes physical near its destination. Use World Heart alone for interaction along the route.

- **Long jump** — Master Staff, 460 mana. World Heart → Phasing → Speed Boost → Charge Reduce → Teleport → Fireball. Aim horizontally and release after chanting. The fireball expires about 11,500 blocks away and teleports you once without a marker. Leave out Eternal so the fireball can expire. New terrain takes time to load. The jump is cancelled if there is no suitable ground nearby.
- **Remote homing** — World Heart → Phasing → Magic Arrow with Timer → Homing V → Damage Boost → Magic Bolt. The arrow releases a local homing bolt about 24,200 blocks away. Repeat the pair in the payload to send the bolt on a second virtual flight.

<a id="large-spells"></a>
## Experimental large-scale spells

Since 0.30.59 you can earn **Solar Descent** and **Supernova** through a hidden quest. At midday on a clear day, try a full beacon atop a desert pyramid. Bring an extra Nether Star. Both rewards are reusable. Large-scale spells have no crafting recipes.

| Rune | How to obtain | Mana | Extra chant ticks |
| --- | --- | ---: | ---: |
| Solar Descent | Grow a new sun | 1000 | 100 |
| Supernova | Trigger a twin-sun supernova | 1000 | 100 |
| Heaven’s Gate | Creative mode or commands | 600 | 60 |
| Scarlet Wastes, Time Stop, Permafrost, Skyfall, Rain of Starblades | Creative mode or commands | 1000 | 100 |

A Master Staff holds 800 mana plus 50 per enchantment level. Power IV brings it to 1000. For a reward rune paired with No Blast, use Power V and let the staff refill to 1050.

Sneak with a staff in your main hand and look at the star you are growing to see its progress. Once you earn the crown, use `/sun_crown` to toggle it.

> [!WARNING]
> Back up your world. When two cultivated suns first collide, they can break bedrock, obsidian and containers within 80 blocks. Casting Supernova on its own can also destroy terrain and items. Black Hole Bolt pulls dropped items without destroying them. Pair it with No Blast to preserve terrain. Infected creatures remain contagious beyond the petal rain, and Time Stop freezes the caster too.
