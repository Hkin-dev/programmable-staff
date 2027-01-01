# Programmable Staff

Minecraft 1.21.1–1.21.11 · NeoForge · Java 21

**[Download the universal JAR · 0.91.0-beta.5](https://github.com/Hkin-dev/programmable-staff/releases/download/v0.91.0-beta.5/programmable_staff-0.91.0-beta.5.jar)** · [Survival guide](docs/guide.en.md) · [Casting rules](docs/wiki/casting.en.md) · [简体中文](README.md)

![A white-haired mage fires ten spiraling Magic Bolts from a Master Staff](docs/images/spiral-cast-50fps.webp)

## How do I get a staff?

Craft an **Apprentice Staff** at a crafting table. Put a copper ingot in the top middle, an iron ingot in the top right, and a stick in each of the center and bottom-left slots.

Some treasure chests and mobs can also yield [exploration staves](docs/wiki/exploration.md) with fixed runes.

## How do I get runes?

Combine one Nether Quartz and one Amethyst Shard in any order to make a **Blank Rune**. To craft a **Spark Bolt Rune**, place the Blank Rune in the center of the crafting grid, Redstone Dust in each corner and Lapis Lazuli in the four remaining slots.

Some runes come from mob drops, Ancient City chests or hidden quests. The [rune index in Chinese](docs/wiki/runes.md) lists recipes and sources.

## How do I start editing?

**Mana Tide** is a status effect that lets you insert, remove and rearrange runes. There are two easy ways to get it when starting out.

- **Drink a Mana Bottle.** Combine one Glass Bottle, one Lapis Lazuli and one Amethyst Shard in any order. Drink the bottle for 60 seconds of Mana Tide.
- **Stand near an enchanting table.** Stay within four blocks of a table that offers level 30 enchantments to keep refreshing Mana Tide.

With Mana Tide active, hold the staff and **sneak and right-click** to open the editor. Pick up a rune from your inventory and place it in an empty staff slot.

## How the staff reads your runes

Put a Spark Bolt followed by an Arrow into a new Apprentice Staff. Only the Spark Bolt fires. **Slots determine how many runes fit. The cast limit determines how many spells the staff can cast in one round.** An Apprentice Staff has four slots and one cast. The Spark Bolt uses that cast, so the staff stops reading. The next round starts at slot one again.

### Read left to right, with modifiers before spells

All four craftable staves read from left to right, skipping empty slots and tool runes. On exploration staves, fixed runes in gold frames take effect at their position in the sequence. A modifier such as Speed Boost adds an effect without using a cast. Each projectile picks up the effects the staff has read so far.

These four setups use the same unenchanted Apprentice Staff.

| Runes in slot order | What leaves the staff | Mana |
| --- | --- | ---: |
| Spark Bolt → Arrow | One bolt. The staff stops before the arrow. | 25 |
| Double Cast → Spark Bolt → Arrow | One bolt and one arrow | 45 |
| Double Cast → Spark Bolt → Speed Boost → Arrow | A normal bolt and a faster arrow | 65 |
| Double Cast → Speed Boost → Spark Bolt → Arrow | A faster bolt and a faster arrow | 65 |

Speed Boost applies to subsequent shots in the round. Moving it one slot earlier brings the bolt into its reach. Move Double Cast after the Spark Bolt, though, and the staff spends its only cast before it can read Double Cast.

### Splitting and casting multiple spells

- **Split Two** changes how many projectiles each spell fires. `Split Two → Spark Bolt` spends one cast to fire two Spark Bolts.
- **Double Cast** lets the staff read one more spell. If only one Spark Bolt Rune follows it, only one bolt fires.
- **Combine both.** `Double Cast → Split Two → Spark Bolt → Arrow` reads two spells and fires two projectiles per spell, giving you two bolts and two arrows.

### Triggers carry spells

Spark Bolt on Collision uses one cast. By default, it takes the next spell and any modifiers leading up to it. The staff skips over those runes and continues only if it has casts left.

Swap just the first two slots on the same Apprentice Staff. Watch where the arrow comes from.

![Setup A starts with Double Cast then Spark Bolt on Collision. Setup B swaps them. Both finish with Magic Bolt then Arrow.](docs/images/cast-order.en.png)

**A · Double Cast first, arrow from the staff**

1. Slot 1 raises the staff’s cast limit from one to two.
2. Slot 2 spends the first cast on a Spark Bolt that carries the Magic Bolt from slot 3.
3. The staff has one cast left, so it reads slot 4. The Arrow launches alongside the Spark Bolt. The Magic Bolt fires from the point of impact.

**B · Spark Bolt on Collision first, arrow from the impact point**

1. Slot 1 spends the staff’s only cast on a Spark Bolt.
2. The first rune the bolt picks up is Double Cast in slot 2. This time, it increases the number of spells the bolt can carry from one to two.
3. The bolt takes the Magic Bolt from slot 3 and the Arrow from slot 4. Only the Spark Bolt leaves the staff. Both carried spells fire together on impact.

Timer and expiration triggers collect spells the same way, releasing them when the timer runs out or the projectile disappears. One trigger can carry another to release spells in stages.

### Mana and chant time depend on the whole loadout

Swapping the first two slots changes where the arrow fires. Both setups cost the same amount and take the same time to chant.

- **Mana.** Double Cast, Spark Bolt on Collision and Magic Bolt cost 20 each. The Arrow costs 10, for a total of **70 mana**. A fully charged Apprentice Staff has 30 left at launch. Impact costs nothing extra.
- **Chant time.** The four runes add 2 + 5 + 5 + 5 = 17 ticks to the base 10. Divide 27 by the staff’s 0.8 cast speed and round up to **34 ticks, about 1.7 seconds**.

**Skipped runes still cost mana.** In the first row of the table, the bolt costs 15 and the unfired arrow still costs 10. Remove the Arrow to save 10 mana and fire the same bolt.

### Digits change the reading order

Take a **Sorcerer Staff** with two casts and a capacity of 200 mana. Place Digit Rune 3 in slot 1 and Spark Bolt in slot 3. Leave the other slots empty.

- **First pass.** Digit Rune 3 tells the staff to read from slot 3 to the end. It finds one Spark Bolt.
- **Resume the original sequence.** The staff returns to slot 2, skips the empty slot and reads the Spark Bolt in slot 3 again.
- **Expanded sequence.** `Spark Bolt → Spark Bolt` uses both casts. The staff charges only for the two installed runes, so the cost is 180 + 15 = **195 mana**.

Digits refer to physical slot numbers, including empty slots. Each digit slot expands just once per round, preventing endless loops.

[Casting rules](docs/wiki/casting.en.md) · [Builds in Chinese](docs/wiki/builds.md) · [Compatibility](docs/compatibility.md)

[Changelog](CHANGELOG.md) · [Build from source](docs/build.en.md) · [MIT license](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md)

<sub>This independent Minecraft mod is unofficial and is not affiliated with Mojang Studios or Microsoft.</sub>
