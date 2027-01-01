# 版本记录 · Changelog

## 0.91.0-beta.5 · GitHub 预发布 / Pre-release

本次下载包含下方 beta.4 的法杖合成与扩槽调整。白化时，每发弹体命中第一物质前的最后一次反弹必须发生在冰、浮冰或蓝冰上。紫水晶块和紫水晶簇不再充当镜面。翠玉残片 IX 的线索已更新。

This release includes the crafting and slot changes listed under beta.4 below. For Albedo, each projectile must make its final bounce off ice, packed ice or blue ice before hitting Prima Materia. Amethyst blocks and clusters no longer count. Updated the clue on Emerald Tablet IX.

## 0.91.0-beta.4 · 内部测试 / Internal testing

取消法杖升阶，四把常规杖改为工作台独立合成。每把法杖均可扩槽 10 次，每次用一张符文槽升级模板和一颗钻石。旧杖已扩次数保留，探索杖固定槽不变。

远古城市普通宝箱和冰箱各有 15% 概率额外生成一张模板。模板无法从零合成。工作台中心放原模板，四角放铜锭，四边放紫水晶碎片，产出两张。

Craft the four regular staffs independently. Each staff allows ten expansions at a smithing table, each costing a Rune Slot Upgrade Template and a diamond. Previous expansions count. Fixed slots stay in place.

Ancient City chests and ice boxes each have a 15% chance to contain a template. To make two copies, place one template in the center of the crafting table, copper ingots in all four corners and amethyst shards along the sides.

## 0.91.0-beta.3 · NeoForge · Minecraft 1.21.1–1.21.11

11 个游戏版本共用一份 Java 21 模组包。按游戏版本选择注册、存档、配方、物品渲染和施法特效的实现。玩法沿用 beta.2。安装前停用旧版并备份世界。[加载器与验证范围](docs/compatibility.md)

One Java 21 JAR covers eleven Minecraft versions. It selects matching registration, save, recipe, item rendering and spell effect code at launch. Gameplay follows beta.2. Disable older copies and back up your world. [Tested loaders and coverage](docs/compatibility.md)

## 0.91.0-beta.2 · 内部测试 / Internal testing · Minecraft 1.21.1 / NeoForge

远古城市的普通宝箱和冰箱首次生成战利品时，有 **30%** 概率额外出现 **1 枚**符文。破妄、魔法吞噬者、正向数字 I～X、反向数字 I～X 和 7 种希腊字母（α、Γ、τ、Ω、μ、Φ、ζ）共 29 种，等概率抽取。指定一种符文每箱的概率为 30% ÷ 29，约 **1.0345%**。Σ 尚无效果，暂不进入宝箱。 已取得的 Σ 保留。

Each regular Ancient City chest and ice box has a **30%** chance to contain **one extra rune** when its loot first generates. All 29 runes have equal odds, about **1.0345%** each per chest. The pool includes True Strike, Magic Eater, ten forward digits, ten reverse digits and seven Greek letters (α, Γ, τ, Ω, μ, Φ, ζ). Sigma (Σ) is inactive and excluded from chest loot. Existing copies of Σ are preserved.

## 0.91.0-beta.1 · 内部测试 / Internal testing · Minecraft 1.21.1 / NeoForge

远古城市的普通宝箱和冰箱首次生成战利品时，有 **30%** 概率额外出现 **1 枚**符文。破妄、魔法吞噬者、正向数字 I～X、反向数字 I～X 和 8 枚希腊字母共 30 种，每种每箱的概率均为 **1%**。符文可以直接取出，也可能与探索法杖同时出现。已生成战利品的箱子不会补发。Σ 仍为预留效果。

Each regular Ancient City chest and ice box has a **30%** chance to contain **one extra rune** when its loot first generates. True Strike, Magic Eater, ten forward digits, ten reverse digits and eight Greek letters each have a **1%** chance per chest. The loose rune and an exploration staff can appear together. Previously generated loot stays unchanged. Sigma (Σ) is still reserved.

## 0.90.0 Beta · 尚未发布 / Unreleased · Minecraft 1.21.1 / NeoForge

本版沿用 0.30.82 的玩法和资源，以下汇总自 0.25.0 Beta 以来的改动。首次使用 0.90.0 Beta 时，请按[新版生存指南](docs/guide.zh-CN.md)准备第一把法杖。

### 老玩家先看

- **升级前请备份存档。** 旧「恢复生命」迁移为「瞬间治疗」，改为命中时治疗目标。旧版「效果增幅」和旧版「环绕 V」已移除，没有自动转换。现有「强效」和「环绕 I～V」保留。
- **换符文需要魔力潮汐。** 站在能提供 30 级附魔的附魔台 4 格内，或喝一瓶魔力瓶获得 60 秒编辑时间，再手持法杖潜行右键。正常施法无需这个状态。
- **火花弹换了配方。** 下界石英和紫水晶碎片各 1 个合成空符文。工作台中心放空符文，四角放红石粉，四边放青金石，得到 1 枚火花弹。
- **黑洞弹和 TNT 会消耗。** 成功施法时，用到的每个槽位扣 1 枚，包含碰撞、定时和消失触发版。复制、分裂和后续触发不重复扣除。「无限」保留符文，法力照付。「超新星」可重复使用。
- **当心回头的法术。** 关闭 PvP 也能伤到自己。给法术加「自我保护」可挡住它及其子法术对你的伤害、牵引和负面效果。「自我隔离」还会挡住治疗、增益和传送。两者都无法阻止地形破坏。

### 法杖与法术

- 在 21 张战利品表中加入 32 种探索法杖。每把有 10 个可编辑槽，额外的 1～3 个固定槽随机分布在全部位置。22 款外观独立抽取，保存后不再重抽。
- 法杖每级附魔增加 50 点法力上限。血契能用生命补法力，灵魂绑定让法杖随你重生，战斗专注在吟唱时减伤，魔力屏障消耗法力抵挡伤害。铁砧修杖不再累积惩罚，法杖也能同时保留原本互斥的附魔。
- 装上「自动施法」可按住使用键连续施法。多重施法增加当前层的施法次数，触发弹默认携带下一道法术，内层读完后继续读外层。周期触发每半秒释放一次，直到载体消失。
- 正反数字从指定槽位顺读或倒读，七种希腊字母可复制不同内容。数字和字母暂由创造栏或指令获取，Σ 预留。「前后施法 → 魔法弹 → 箭矢」能让一发向前，一发向后。
- 新增微型魔法弹、冰锥和黑洞弹。光剑沿实际路径瞬发，射程共 5 格。追踪可升至 V 级。「世界心脏」配合「虚化」能让弹体跳过途中区块，在远端恢复实体。
- 黑洞弹默认牵引 4 格内的掉落物，接触核心或坍缩时物品仍会留下。要搬运物品又保留地形，可用「无爆破 → 黑洞弹」。「无害化」会关闭牵引。
- 生存召唤弹命中后生成真实生物，敌对生物可能攻击施法者。新增「镇静」和「太阳之视」符文及药水，前者消除受伤时的镜头晃动，后者免疫火焰伤害，并消除火焰和熔岩对视野的遮挡。

### 探索与挑战

- 原版进度页新增 100 项进度。除了施法、升阶和万米挑战，还有两条隐藏支线。炼成贤者之石后，可为同名符文的不同槽位分别改写参数。
- 新增太阳降临、永恒冻土、天坠、星辰剑雨。八种大型魔法均无工作台配方，太阳降临和超新星可通过隐藏支线取得。
- 背包与快捷栏直接显示三维法杖。按住 Shift 可查看每发弹体实际生效的修饰。更新法杖模型、施法动作和符文图标。密集施法时优先显示命中特效。超新星音效随坍缩阶段变化，爆发前短暂静默。

> **先备份存档。** 培育出的双日初次相撞时，半径 80 格内的基岩、黑曜石和容器都可能被击碎。地形变化会写入存档。单独施放超新星不会触发这次破基岩判定，仍可能摧毁地形和物品。

### Changes since 0.25.0 Beta

0.90.0 Beta carries forward the gameplay and assets from 0.30.82. See the [Survival guide](docs/guide.en.md) for the new starting recipes.

- **Back up your world before upgrading.** Heal Self becomes Instant Health and heals the target on impact. Legacy Effect Amplification and legacy Orbit V have no automatic replacements. Potent and the current Orbit I–V remain available.
- **Editing requires Mana Tide.** Stay within four blocks of a level-30 enchanting table or drink a Mana Bottle for 60 seconds of editing time. Sneak and use the staff to open it. Casting works without Mana Tide.
- **Spark Bolt now yields one rune.** Combine Nether quartz with an amethyst shard for a Blank Rune. Place it in the center, redstone dust in the corners and lapis lazuli along the sides.
- **Black Hole Bolt and TNT** consume one rune per used slot on a successful cast, including collision, timer and expiration variants. Copies, splits and later triggers incur no extra rune cost. Infinity preserves runes at full mana cost. Supernova remains reusable.
- **Your spells can hurt you even with PvP off.** Self Protection blocks damage, pulls and harmful effects from the modified spell and its payload. Self Isolation also blocks healing, buffs and teleportation. Neither protects terrain.
- Find 32 exploration staffs across 21 loot tables. Each has ten editable slots plus one to three fixed slots anywhere in the sequence. Each staff keeps its randomly chosen appearance from a set of 22.
- Each enchantment level adds 50 mana capacity. Blood Pact covers a shortfall with health, Soulbound keeps the staff through death, Battle Focus reduces damage while chanting and Mana Barrier spends mana to absorb damage. Staffs can hold conflicting enchantments and no longer accumulate anvil penalties.
- Hold Use with Auto Cast to repeat a spell. Multicast extends the current layer. A trigger carries one spell by default, then reading resumes on the outer layer. Periodic triggers fire every half second until the carrier disappears.
- Forward and reverse numbers reread slots in either direction. Seven Greek letters copy different parts of a program. Numbers and letters are available through Creative or commands. Σ is reserved. Front and Back Cast can fire a Magic Bolt ahead and an Arrow behind you.
- Added Mini Magic Bolt, Icicle and Black Hole Bolt. The instant lightsaber follows a five-block path. Homing now reaches tier V. World Heart and Phasing together skip intervening chunks and restore the projectile near its destination.
- Black Hole Bolt pulls dropped items within four blocks by default and preserves them through contact and collapse. Pair it with No Blast to protect terrain. Harmless disables the pull.
- Survival summons now spawn real creatures that may attack you. Calm stops hurt camera shake. Sun Sight prevents fire damage and clears fire and lava from view. Both are available as runes and potions.
- The advancement tab includes 100 goals across staff progression and two hidden quests. The Philosopher’s Stone lets you tune individual slots, even when they contain the same rune.
- Added Solar Descent, Permafrost, Skyfall and Rain of Starblades. None of the eight large-scale spells have crafting recipes. A hidden quest awards Solar Descent and Supernova.
- The inventory and hotbar show 3D staffs. Hold Shift to inspect modifiers per projectile. Updated models, casting animations and icons. Dense particle effects give priority to hits. Supernova now has staged audio with a brief silence before the blast.

> **Back up your world.** When two cultivated suns first collide, they can break bedrock, obsidian and containers within 80 blocks. The damage persists. Casting Supernova alone can still destroy terrain and items, but it lacks this bedrock-breaking effect.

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
