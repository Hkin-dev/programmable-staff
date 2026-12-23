# 版本记录 · Changelog

## 0.25.0 Beta · Minecraft 1.21.1 / NeoForge

### 实验性大型魔法

- **天国之门**的十二道圣光沿外环依次落下，中央光柱扩至整个法阵。露天敌对生物可能受到外环和主光柱的两次伤害。
- **万里赤土**在天幕绽放 3 小时。花腐病会传给施法者，也会随感染者离开花雨，无法用牛奶治愈。感染者死后化为玫瑰。
- **黑洞·超新星**把生物、掉落物和方块卷向中心，再爆发冲击波。施法者可能死亡，容器中的物品可能永远消失，地表破坏最远可达 160 格。
- **时停空间**让半径 128 格内的时间停滞 30 秒。施法者也会被定住，时间恢复时箭矢续飞，近战伤害一并结算。

建议施放前备份存档。四枚符文直接可用，符文和装有它们的法杖均会显示实验性标注与风险说明。单个 JAR 内含 17 个语言地区的翻译。

### 法杖与工具

更新 27 把法杖的手持模型、主副手蓄力与释放动作，调整杖头发光、法阵和命中特效。物品栏图标保持原样。源码附带[手持模型生成工具](tools/staff_geometry.py)和[可选的 YSM 动作工具](tools/ysm_staff_poses.py)。使用后者时需自备有权编辑的模型。

### Experimental large-scale spells

- **Heaven’s Gate** fills the seal with a final beam. Exposed hostile mobs can be hit by both the outer ring and the beam.
- **Scarlet Wastes** blooms overhead for three hours. The caster can become infected. The disease spreads beyond the petals, resists milk and turns the dead into roses.
- **Black Hole · Supernova** pulls in creatures, items and blocks before erupting. The caster can die, container contents can be lost forever and surface damage can reach 160 blocks away.
- **Time Stop** freezes a 128-block radius for 30 seconds, including the caster. Arrows resume flight and stored melee hits land together when time restarts.

Back up your world before casting. All four runes are available by default. Runes and equipped staffs show an experimental label and spell-specific warnings in all 17 locales.

### Staffs and tools

Updated the 27 held staff models, casting motions for both hands, crystal glow, magic circles and impact effects. Inventory icons are unchanged. The source includes a [mesh generator](tools/staff_geometry.py) and an [optional YSM pose tool](tools/ysm_staff_poses.py) for models you have permission to edit.

## 0.19.4 Beta · Minecraft 1.21.1 / NeoForge

新增俄语、乌克兰语、波兰语、土耳其语、意大利语、荷兰语和印度尼西亚语。17 个游戏语言地区随同一个 JAR 分发，均包含 721 个词条，涵盖法杖编辑器、符文名称、施法参数和召唤物。可在 Minecraft 的语言设置中切换。

Added Russian, Ukrainian, Polish, Turkish, Italian, Dutch and Indonesian. All 17 locales ship in one JAR with 721 entries each, covering the staff editor, rune and summon names, and spell stats. Choose a locale in Minecraft’s language settings.

## 0.19.3 Beta · Minecraft 1.21.1 / NeoForge

使用命令召唤魔法弹或锯片时，游戏会用当前语言显示实体名称。此版本包含 0.19.2 的全部符文与属性翻译。

Magic bolt and saw blade projectiles now have localized entity names, including in command feedback. This version includes all rune and attribute translations from 0.19.2.

## 0.19.2 Beta · Minecraft 1.21.1 / NeoForge

85 枚召唤符文的名称、法术属性和修饰符数值现在跟随游戏语言显示。一个 JAR 提供 10 个语言地区，每个地区有 719 条译文。可以在 Minecraft 语言菜单中切换英语、简体中文、繁體中文（台灣或香港）、日语、韩语、西班牙语（西班牙）、葡萄牙语（巴西）、法语和德语。

Names for all 85 summon runes, spell attributes and modifier values now follow the selected game language. The JAR includes 719 entries for each of ten locales. Choose English, Simplified Chinese, Traditional Chinese (Taiwan or Hong Kong), Japanese, Korean, Spanish (Spain), Portuguese (Brazil), French or German in the Minecraft language menu.

## 0.19.1 Beta · Minecraft 1.21.1 / NeoForge

为首次公开分发补入项目许可和上游署名。JAR 现在附带 Glyceryl 的完整 MIT 声明，对应国王法杖的模型几何与贴图。玩家可以沿用 0.19.0 的存档和配装。简体中文与英语随同一份 JAR 提供。

The JAR now includes the project license and Glyceryl’s full MIT notice for the King Orange staff model geometry and texture. Existing 0.19.0 worlds and rune loadouts carry over. Simplified Chinese and English ship together.

## 0.19.0 · Minecraft 1.21.1 / NeoForge

模组正式定名为「可编程法杖」，标识为 `programmable_staff`。读取旧存档时迁移法杖和符文、空槽、投射物与配方进度。修复了旧魔法弹和锯片实体再次保存时的异常。

The mod adopted the name **Programmable Staff** and the ID `programmable_staff`. Worlds from the previous namespace can load staffs, socketed runes, empty slots, projectiles and recipe progress. Saving old magic bolts and saw blades a second time now works.

## 0.18 系列 · 0.18 series

学徒、术士、专家和大师四把法杖组成生存升级路线。锻造台可给学徒杖扩槽，升阶后保留符文位置。配装界面使用原版容器布局，并精简了操作提示。

The Apprentice, Sorcerer, Expert and Master staffs form a survival progression. Smithing can add slots to the Apprentice Staff and preserves rune positions during upgrades. The loadout editor uses a vanilla-style container layout with shorter tooltips.
