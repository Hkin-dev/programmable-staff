# Programmable Staff

Slot runes into a staff from left to right. Their order determines how a spell flies, what triggers it and what happens on impact.

**0.19.3 Beta** · Minecraft Java Edition **1.21.1** · **NeoForge 21.1.x** · **Java 21**

[Download the mod JAR](https://github.com/Hkin-dev/programmable-staff/releases/download/v0.19.3/programmable_staff-0.19.3.jar) · [Release notes and checksums](https://github.com/Hkin-dev/programmable-staff/releases/tag/v0.19.3) · [简体中文](README.md) · [Player guide](docs/guide.en.md)

| Staff slots, left to right | Result |
| --- | --- |
| Homing Rune I → Spark Bolt Rune | The spark bolt steers toward nearby targets. |
| Spark Bolt on Collision Rune → Magic Bolt Rune | When the spark bolt hits a block or a creature, a magic bolt fires from the point of impact. |

![The Expert Staff editor with a Magic Bolt Rune in the first of eight slots](docs/images/staff-editor.png)

## Installation

Place `programmable_staff-0.19.3.jar` in your instance’s `mods` folder. Disable any older copy, then restart the game. For multiplayer, install the same version on the server and on every player's client. The NeoForge mod list shows the official Chinese title **可编程法杖**.

The JAR includes ten locales. Choose English, Simplified Chinese, Traditional Chinese (Taiwan or Hong Kong), Japanese, Korean, Spanish (Spain), Portuguese (Brazil), French or German in Minecraft’s language settings.

## Your first staff

Craft an Apprentice Staff with one copper ingot, one iron ingot and two sticks. Combine one lapis lazuli with one redstone dust to make three Spark Bolt Runes. Hold the staff, sneak and right-click to open its editor, then place one Spark Bolt Rune in the first slot. Close the editor, stop sneaking, aim and hold right-click. Release when **Ready** appears.

The Apprentice Staff has four slots. At a smithing table you can add slots or upgrade straight to a Sorcerer Staff. For the crafting grid, a working trigger combination and all four staff tiers, see the [player guide](docs/guide.en.md).

## Build from source

Install JDK 21 and run the included Gradle Wrapper from the repository root. The first build downloads Gradle and the development dependencies.

| System | Command |
| --- | --- |
| Windows PowerShell | `.\gradlew.bat build` |
| Linux / macOS | `sh ./gradlew build` |

The mod JAR is written to `build/libs/programmable_staff-0.19.3.jar`.

Run `.\gradlew.bat runGameTestServer` on Windows or `sh ./gradlew runGameTestServer` on Linux/macOS to run the ten survival, save-compatibility and localization tests. The test server uses its own world in `build/gameTestServer/`.

[Changelog](CHANGELOG.md) · [Compatibility and planned ports](docs/compatibility.md) · [Store listings](docs/listings/README.md)

This independent Minecraft mod is unofficial and is not affiliated with Mojang Studios or Microsoft.
