<div align="center">

<img src="docs/images/project-icon.png" alt="Programmable Staff icon" width="96" />

# Programmable Staff

Write a spell with rune slots—slot order decides how your magic behaves.

![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-62B47A?style=flat-square)
![NeoForge](https://img.shields.io/badge/NeoForge-21.1.x-E07A2E?style=flat-square)
![Java](https://img.shields.io/badge/Java-21-5382A1?style=flat-square)
![Version](https://img.shields.io/badge/Version-0.25.0%20Beta-7C4DFF?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)

[⬇️ Download Mod JAR](https://github.com/Hkin-dev/programmable-staff/releases/download/v0.25.0/programmable_staff-0.25.0.jar) · [📝 Release Notes & Checksums](https://github.com/Hkin-dev/programmable-staff/releases/tag/v0.25.0) · [📖 Player Guide](docs/guide.en.md) · [🌐 简体中文](README.md)

</div>

---

## ✨ What Is It

**Programmable Staff** is a spell-building mod for Minecraft 1.21.1 (NeoForge). Instead of writing code, you place runes into a staff from left to right to build homing bolts, chained collision triggers, and other custom spells.

- **Order is logic**: Runes are read from the first slot rightward, so arrangement determines trajectory, triggers, and follow-up effects (see [How the Staff Runs](#staff-logic)).
- **Chainable triggers**: Modifiers placed before a projectile alter its behavior, while trigger projectiles carry subsequent runes and cast them on collision, timer, or expiration.
- **Four-tier progression**: Expand slots and upgrade from an Apprentice Staff to a Master Staff while keeping all installed runes, order, and added slots intact.
- **Ready-to-play localization**: A single JAR ships with 17 locales and follows Minecraft’s language setting automatically.

## 🧩 How Runes Work

Reading a staff’s slots works like executing a sequential instruction chain. Place another spell after a trigger projectile to fire it when the carrier hits:

```mermaid
flowchart LR
    S1["Slot 1: Spark Bolt on Collision Rune"] -->|"Read left to right"| S2["Slot 2: Magic Bolt Rune"]
    S2 -->|"Hits a block or entity"| S3["Fires a Magic Bolt from the impact point"]
```

Example combinations:

| Staff slots, left to right | Result |
| --- | --- |
| Homing Rune I → Spark Bolt Rune | The spark bolt steers toward nearby targets at close range. |
| Spark Bolt on Collision Rune → Magic Bolt Rune | When the spark bolt hits a block or a creature, a magic bolt fires from the point of impact. |

<div align="center">

<img src="docs/images/staff-editor.png" alt="Expert Staff rune editor interface" width="680" />

*The Expert Staff editor with a Magic Bolt Rune in the first of eight slots*

</div>

## Experimental large-scale spells

All four runes can be crafted, equipped and cast immediately. Hover over a rune or a staff that holds it to see the gold **Experimental** label and a red warning for each distinct spell.

> [!WARNING]
> Back up your world before casting. Infected creatures can carry the disease beyond the petals, and a black hole can permanently destroy terrain and the contents of chests.

| Spell | Mana | Effects and risks |
| --- | ---: | --- |
| Heaven’s Gate | 320 | Twelve shafts of light circle the seal. The central beam expands to a radius of about 61 blocks. An exposed hostile mob can be hit by both the ring and the beam. |
| Scarlet Wastes | 400 | A crimson rose blooms overhead for three hours with a radius of 192 blocks. Even the caster can become infected. Milk cannot cure the disease. The dead turn into roses. |
| Black Hole · Supernova | 480 | Pulls in creatures and items within 84 blocks before erupting. The caster can die, and the shock wave can tear up surface blocks up to 160 blocks away. |
| Time Stop | 440 | Freezes time within 128 blocks for 30 seconds, including the caster. Arrows resume their flight and stored melee hits land together when time restarts. |

[See crafting ingredients and chant times](docs/guide.en.md#large-spells)

<a id="staff-logic"></a>
## ⚙️ How the Staff Runs

Every cast follows the same lifecycle: **pre-cast check → chant → deduct total mana & read slots left to right → consume durability & start cooldown**.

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
| Modifiers (Speed Boost, Piercing, Damage Boost, Homing, status effects, etc.) | Recorded into the current cast state and applied to **all later** projectiles, so place them ahead of projectiles. | No |
| Multicast (Double / Triple / Quad / Octal / Exhaust Cast) | Affects only the **next** projectile, firing it N times while increasing this cast’s cast limit by `+(N-1)`. | No (adds casts) |
| Split (Split Two / Three / Ten) | Turns each shot into multiple spread projectiles; remains active until reading ends. | No |
| Projectile runes | Fires the projectile using the accumulated cast state. | Yes (1 cast) |
| Experimental large-scale spells | Cast directly or place after a trigger projectile. | Yes (1 cast) |
| Trigger projectiles (Collision / Timer / Expire) | **Stops** the current read immediately and stores all following runes inside the projectile; when triggered, the stored chain runs from the projectile along its flight direction without a cast-limit cap, inheriting flight modifiers and status effects such as homing, piercing, and no-gravity (Speed Boost and Damage Boost are **not** inherited). | Yes (1 cast) |
| Digit Rune N | Jumps to slot N and continues reading; each Digit Rune triggers at most once per cast, and a single read runs at most `slots × 3` steps to prevent infinite loops. | Yes (1 cast) |
| Self / Special runes | **Extra Mana** grants +50 mana; **Heal Self** restores 1 heart; **Spell Copy** re-casts each projectile type already cast this turn; **Alpha** re-casts the first projectile from this turn. | No |

Once the cast limit runs out, any remaining runes are skipped, though their mana cost was already included in the upfront deduction.

### Walkthrough Example

Consider a **Sorcerer Staff** (base cast limit `2`) with six slots filled in order: `Speed Boost Rune → Double Cast Rune → Spark Bolt Rune → Piercing Rune → Spark Bolt on Collision Rune → Magic Bolt Rune`.

| Slot | Installed rune | What happens during the read |
| --- | --- | --- |
| Slot 1 | Speed Boost Rune | Records Speed Boost so subsequent projectiles fly faster. |
| Slot 2 | Double Cast Rune | Makes the next projectile fire twice and raises this cast’s limit from `2` to `3`. |
| Slot 3 | Spark Bolt Rune | Uses 1 cast (2 left) and fires **2** Speed-Boosted Spark Bolts. |
| Slot 4 | Piercing Rune | Adds Piercing to the cast state for all later projectiles. |
| Slot 5 | Spark Bolt on Collision Rune | Uses 1 cast (1 left) and fires 1 collision-trigger Spark Bolt with Speed Boost and Piercing; the main read ends here. |
| Slot 6 | Magic Bolt Rune | Stored inside Slot 5’s Spark Bolt; on impact, it fires from the hit point along the bolt’s direction with Piercing carried over. |

**Settlement**: Total mana cost is `5 + 5 + 15 + 5 + 15 + 45 = 90` (within the Sorcerer Staff’s `200` maximum mana, so it can fire); total chant duration is `(10 + 1 + 4 + 4 + 3 + 4 + 10) / 1.0 = 36` ticks (`~1.8` seconds).

### Mana, Cooldown & Durability

- **Pre-cast checks**: At 1 durability remaining a staff becomes exhausted (it will not break, and can be repaired at an anvil) and cannot cast; it also needs at least one projectile or large-scale spell rune, must not be on cooldown, and must hold enough mana for the entire chain before chanting begins.
- **Upfront mana & regen**: Standard projectiles cost `15–50` mana, large-scale spells cost `320–480`, most other runes cost `5`, and Restore Mana Rune refunds `20`; total cost is checked before chanting and deducted once upon release. Mana regenerates automatically over game time at the staff’s regen/s rate without needing to hold it constantly.
- **Chant duration & canceling**: Chant time is `ceil((10 + sum of rune chant ticks) / staff cast speed)` with a minimum of `4` ticks (`20` ticks = `1` second). Standard projectiles add `+3–10` ticks, large-scale spells add `+40–70`, most modifiers add `+1`, strong modifiers (split, homing, multicast, etc.) add `+2–12`, and Charge Reduce Rune subtracts `10`. Releasing early cancels the cast with zero mana, durability, or cooldown cost.
- **Durability & per-staff cooldown**: Each successful cast consumes `1` durability; cooldown equals `base cooldown − 1s per Cooldown Reduce Rune` (minimum `0`). Cooldown is tracked independently per staff item.
- **Aiming & target perception**: Casts aim along your crosshair by default. **Farsight** runes enable long-range single-target selection, while **Wide Perception** runes enable close-range multi-target selection, cycling selected targets across fired projectiles.

> [!TIP]
> **Cooldown Reduce Rune** only shortens post-cast cooldown; **Charge Reduce Rune** only shortens pre-cast chant time.

## 🚀 Quick Start

1. **Craft the staff**: Craft an **Apprentice Staff** with `1 copper ingot + 1 iron ingot + 2 sticks`.
2. **Craft runes**: Combine `1 lapis lazuli + 1 redstone dust` (shapeless) to make **3 Spark Bolt Runes**.
3. **Install a rune**: Hold the staff, **sneak and right-click** to open the editor, place 1 Spark Bolt Rune into the first slot, then close the screen.
4. **Chant and release**: Stop sneaking, aim, and **hold right-click**. Release when **Ready** appears to cast (releasing early interrupts the chant).

> [!TIP]
> In Survival, both cooldown and mana govern casting. If the combined mana cost exceeds your staff’s maximum mana, it cannot fire even at full mana—remove a rune or upgrade to a higher-tier staff.

## 🪄 Staff Progression

Craft a **Rune Slot Upgrade Template** to add slots at a smithing table (for example, an amethyst shard adds a 5th slot to the Apprentice Staff, and a diamond adds a 6th) or upgrade directly to the next tier. Installed runes, slot order, and added slots all carry over.

| Staff | How to obtain | Base slots | Mana | Regen/s | Cooldown | Cast limit | Cast speed | Durability | Repair material |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| Apprentice Staff | Crafting table | 4 | 100 | 2 | 5s | 1 | ×0.8 | 250 | Copper ingot |
| Sorcerer Staff | Smithing: Apprentice Staff + gold ingot | 6 | 200 | 5 | 5s | 2 | ×1.0 | 350 | Amethyst shard |
| Expert Staff | Smithing: Sorcerer Staff + netherite ingot | 8 | 400 | 10 | 4s | 3 | ×1.2 | 500 | Nether quartz |
| Master Staff | Smithing: Expert Staff + nether star | 10 | 800 | 20 | 3s | 4 | ×1.4 | 800 | Blaze rod |

To experiment freely, open the **Programmable Staff** tab in Creative for all four staffs and the rune selection. For crafting layouts and more details, see the [player guide](docs/guide.en.md).

<div align="center">

<img src="docs/images/creative-tab.png" alt="Creative mode inventory tab showing staffs and runes" width="680" />

*The Creative tab showing the four Survival staffs, the upgrade template, and projectile runes*

</div>

## 📦 Installation

| Requirement | Version |
| --- | --- |
| Game version | Minecraft Java Edition `1.21.1` |
| Mod loader | NeoForge `21.1.x` |
| Java runtime | Java `21` |

1. Download `programmable_staff-0.25.0.jar` from the [Release page](https://github.com/Hkin-dev/programmable-staff/releases/tag/v0.25.0).
2. Place it into your instance’s `mods` folder. When updating, disable any older copy and restart the game. Note: the NeoForge mod list shows the official Chinese title **可编程法杖**.

> [!IMPORTANT]
> For multiplayer, install the exact same mod version on the server and on every player’s client.

<details>
<summary>View the 17 built-in locales</summary>

A single JAR includes translations for all of the following, selectable in Minecraft’s language settings:

- English (`en_us`)
- Simplified Chinese (`zh_cn`)
- Traditional Chinese, Taiwan (`zh_tw`)
- Traditional Chinese, Hong Kong (`zh_hk`)
- Japanese (`ja_jp`)
- Korean (`ko_kr`)
- Spanish, Spain (`es_es`)
- Portuguese, Brazil (`pt_br`)
- French (`fr_fr`)
- German (`de_de`)
- Italian (`it_it`)
- Dutch (`nl_nl`)
- Polish (`pl_pl`)
- Russian (`ru_ru`)
- Ukrainian (`uk_ua`)
- Turkish (`tr_tr`)
- Indonesian (`id_id`)

</details>

## 🛠️ Build from Source

Install **JDK 21** and run the included Gradle Wrapper from the repository root (the first run downloads Gradle and development dependencies):

| System | Build command |
| --- | --- |
| Windows PowerShell | `.\gradlew.bat build` |
| Linux / macOS | `sh ./gradlew build` |

The compiled mod JAR is written to `build/libs/programmable_staff-0.25.0.jar`.

<details>
<summary>Development tests (GameTest)</summary>

Run the following from the repository root to execute the 10 survival, save-compatibility, and localization tests (the test world is stored in `build/gameTestServer/`):

- Windows PowerShell: `.\gradlew.bat runGameTestServer`
- Linux / macOS: `sh ./gradlew runGameTestServer`

</details>

## 🔗 More

[Changelog](CHANGELOG.md) · [Compatibility and planned ports](docs/compatibility.md) · [Store listings](docs/listings/README.md) · [MIT License](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md)

---

<sub>This independent Minecraft mod is unofficial and is not affiliated with Mojang Studios or Microsoft.</sub>
