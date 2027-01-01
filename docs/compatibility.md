# 可编程法杖 · NeoForge 兼容性

[首页](../README.md) · [Build](build.en.md) · [从源码构建](build.zh-CN.md)

**0.91.0-beta.5 · Java 21**。下表中的单人实测记录来自 beta.3，beta.5 的验证范围见表下方。下表各版本共用一个 JAR。启动器里先选好对应的 Minecraft 和 NeoForge，实例的 mods 目录仅保留一份可编程法杖。跨游戏版本转移世界前请保留备份。

**One JAR for all eleven versions.** Install the matching NeoForge build and Java 21. Keep one copy of the mod per instance. Back up worlds before changing game versions.

| Minecraft | NeoForge 构建基线 / Build | 单人测试 / Client | 运行检查 / Checks |
| --- | --- | --- | --- |
| 1.21.1 | 21.1.228 | 21.1.235 | 施法、保存、重启读档 / Cast, save, reopen |
| 1.21.2 | 21.2.1-beta | 21.2.1-beta | 施法、保存、重启读档 / Cast, save, reopen |
| 1.21.3 | 21.3.100 | 21.3.100 | 施法、保存、重启读档 / Cast, save, reopen |
| 1.21.4 | 21.4.161 | 21.4.161 | 施法、保存、重启读档 / Cast, save, reopen |
| 1.21.5 | 21.5.101 | 21.5.101 | 施法、保存、重启读档 / Cast, save, reopen |
| 1.21.6 | 21.6.20-beta | 21.6.20-beta | 施法、保存、重启读档 / Cast, save, reopen |
| 1.21.7 | 21.7.25-beta | 21.7.25-beta | 施法、保存、重启读档 / Cast, save, reopen |
| 1.21.8 | 21.8.52 | 21.8.52 | 施法、保存、NBT 核验 / Cast, save, inspect NBT |
| 1.21.9 | 21.9.16-beta | 21.9.16-beta | 施法、保存、NBT 核验 / Cast, save, inspect NBT |
| 1.21.10 | 21.10.64 | 21.10.64 | 施法、保存、NBT 核验 / Cast, save, inspect NBT |
| 1.21.11 | 21.11.45 | 21.11.45 | 施法、保存、NBT 核验 / Cast, save, inspect NBT |

## 0.91.0-beta.5 验证范围 / Test coverage

11 个目标已编译并检查资源覆盖层，每个版本加载的配方集包含 205 条配方。1.21.1 服务端通过 309 项 GameTest，覆盖工作台、锻造台和远古城市战利品。另在 1.21.1 / NeoForge 21.1.235 单人生存世界验证了白化的镜面判定。未对 beta.5 重跑其余十版的客户端，也未验证跨机联机和跨版本存档迁移。

All eleven targets compiled and passed the resource checks, including 205 recipes per version. All 309 server GameTests passed on 1.21.1, including crafting, smithing and Ancient City loot. Albedo was tested in Survival on 1.21.1 / NeoForge 21.1.235. The other ten clients, multiplayer and world migration were not tested on beta.5. The earlier eleven-client results below refer to beta.3.

## 0.91.0-beta.3 验证记录 / Previous results

- 11 个独立单人客户端使用同一候选包。每版进入新世界，核对 206 条配方，测试组件将远视、短距追踪、碰撞触发小型魔法弹和小型魔法弹装入学徒杖。打开编辑菜单，吟唱并施放，观察到两枚弹体，法力从 100 变为 45。11 份存档都核对了法杖、四槽顺序和剩余法力。1.21.1～1.21.7 另用新进程重开存档，确认配装和费用。
- 打包检查发现候选包漏注册了 1.21.1 的公共 Mixin 配置。发布包仅修正加载器描述，已对照全部文件。修正后验证了 22 项配置和各版注入目标，使用发布包解出的代码及资源在 1.21.1 / NeoForge 21.1.228 上通过 308 项服务端 GameTest。修正后未重跑图形客户端。
- 未验收跨机联机、跨版本存档迁移、各版完整生存流程或第三方模组组合。建议优先使用表中的加载器。元数据允许同一游戏版本对应的更高加载器修订，未逐一测试。此包不含 Forge、Fabric、Quilt 或 26.x 实现。
- All eleven clients tested the same candidate in separate worlds. Each loaded 206 recipes and opened the staff editor. A four-rune cast produced two projectiles and used 55 mana. Saved item data was checked on all versions. The first seven also reopened their worlds in new processes.
- The release corrects one missing 1.21.1 common Mixin registration in the loader metadata. All other files match the client candidate. All 22 configurations were checked and the extracted release passed 308 server GameTests on 1.21.1. Graphical clients were not rerun after that correction. Multiplayer, world migration, full survival progression and third-party mod combinations remain unverified.

## 历史调查 · 2026-12-02

以下内容保留当时的候选版本、上游构件和评估顺序。当前版本请以上表为准。

### 核查范围与结果

2026-12-02 直接查询 Mojang 正式版清单、NeoForge 与 Forge 的 Maven 元数据，并逐个请求 Fabric、Quilt 的指定游戏版启动配置。本轮覆盖 1.20.1、1.20.4、1.20.6、1.21 至 1.21.11 的全部正式版，以及 26.x 已发行的五版。Mojang 当时标记的最新正式版是 26.3，26.4-pre-3 仍处于预发布阶段。[Mojang 启动器清单](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json)

下表 20 个游戏版 × 4 个加载器，共 80 个组合。**79 个有上游发行坐标或启动配置，含 1 个本模组已有构建和 78 个待移植、待验证的候选。** Forge 的 Maven 清单没有匹配 `1.21.2-` 的坐标。NeoForge 优先列出不带测试后缀的最高数字版本，该行仅有 Beta 时保留 Beta 后缀。Forge 列最高匹配数字版。Fabric 与 Quilt 列经启动配置 `inheritsFrom` 核对的正式 Loader；Fabric API 单独列出有精确游戏后缀的构件版本，示例 `0.116.18+1.21.1`。表中的上游新版本均须另测。

| Minecraft | Java | NeoForge | Forge | Fabric Loader | Quilt Loader | Fabric API（省略 +游戏版） |
| --- | ---: | --- | --- | --- | --- | --- |
| **1.21.1** | 21 | **21.1.228／235 已验证**，上游 21.1.268 | 52.1.21 | 0.20.1 | 0.30.2 | 0.116.18 |
| 1.20.1 | 17 | 47.1.106¹ | 47.4.29 | 0.20.1 | 0.30.2 | 0.92.12 |
| 1.20.4 | 17 | 20.4.253 | 49.2.13 | 0.20.1 | 0.30.2 | 0.97.3 |
| 1.20.6 | 21 | 20.6.144 | 50.2.15 | 0.20.1 | 0.30.2 | 0.100.8 |
| 1.21 | 21 | 21.0.167 | 51.0.33 | 0.20.1 | 0.30.2 | 0.102.0 |
| 1.21.2 | 21 | 21.2.1-beta | — | 0.20.1 | 0.30.2 | 0.106.1 |
| 1.21.3 | 21 | 21.3.100 | 53.1.16 | 0.20.1 | 0.30.2 | 0.114.1 |
| 1.21.4 | 21 | 21.4.161 | 54.1.22 | 0.20.1 | 0.30.2 | 0.119.4 |
| 1.21.5 | 21 | 21.5.101 | 55.1.18 | 0.20.1 | 0.30.2 | 0.128.2 |
| 1.21.6 | 21 | 21.6.20-beta | 56.0.9 | 0.20.1 | 0.30.2 | 0.128.2 |
| 1.21.7 | 21 | 21.7.25-beta | 57.0.3 | 0.20.1 | 0.30.2 | 0.129.0 |
| 1.21.8 | 21 | 21.8.57 | 58.1.26 | 0.20.1 | 0.30.2 | 0.136.1 |
| 1.21.9 | 21 | 21.9.16-beta | 59.0.5 | 0.20.1 | 0.30.2 | 0.134.1 |
| 1.21.10 | 21 | 21.10.64 | 60.1.18 | 0.20.1 | 0.30.2 | 0.138.4 |
| 1.21.11 | 21 | 21.11.48 | 61.2.5 | 0.20.1 | 0.30.2 | 0.141.6 |
| 26.1 | 25 | 26.1.0.19-beta | 62.0.9 | 0.20.1 | 0.30.2 | 0.145.1 |
| 26.1.1 | 25 | 26.1.1.15-beta | 63.0.2 | 0.20.1 | 0.30.2 | 0.145.4 |
| 26.1.2 | 25 | 26.1.2.130 | 64.1.6 | 0.20.1 | 0.30.2 | 0.155.3 |
| 26.2 | 25 | 26.2.0.95 | 65.1.6 | 0.20.1 | 0.30.2 | 0.161.0 |
| 26.3 | 25 | 26.3.0.118 | 66.1.9 | 0.20.1 | 0.30.2 | 0.168.0 |

¹ 1.20.1 的 NeoForge 属于历史坐标 `net.neoforged:forge:1.20.1-47.1.106`。官方建议 1.20.1 优先使用得到更长期更新的 Minecraft Forge。[NeoForge 用户指南](https://docs.neoforged.net/user/docs/) · [历史 Maven 坐标](https://maven.neoforged.net/releases/net/neoforged/forge/maven-metadata.xml)

### 当时建议的移植次序

| 顺序 | 先实现的目标 | 本项目具体要改的地方 |
| --- | --- | --- |
| 1 | 1.21.1 Forge、Fabric；随后用相同玩法在 Quilt 验证 | 先固定游戏 API。Forge 对接注册、实体事件、配方序列化和网络；Fabric 对接生命周期、注册、数据同步、客户端物品渲染。Quilt 先验证 Fabric 产物、依赖及双端握手，再决定是否需要独立适配 |
| 2 | 1.20.1 Forge、Fabric；再评估 Quilt | JDK 17。把 `StaffData` 的物品数据组件改为兼容该版的物品 NBT，单独实现物品包同步、锻造升级复制和投射物重存。1.20.4 可复用部分工作；1.20.6 已使用组件且需要 Java 21 |
| 3 | 1.21.4、1.21.8、1.21.11 的 NeoForge；随后是同版 Forge / Fabric | 1.21.4 引入 `assets/<namespace>/items/` 的物品定义。逐版适配 27 份法杖网格的特殊渲染、蓄力发光、持杖姿势和库存图标。1.21.11 检查物品渲染状态与提交阶段，再补相邻补丁版本 |
| 4 | 26.3 NeoForge、Fabric；然后验证 Forge、Quilt，回补 26.1.2、26.2 | JDK 25，使用目标线的构建插件和未混淆游戏名；重新核对 Mixin 方法描述符、资源包版本和存档结构。Quilt 自 26.1 起停止为新版本发布 QSL/QFAPI，按实际可用 API 设计与验证 |
| 5 | 剩余表格中的补丁版本 | 从最近已过验收的分支回补。优先能复用渲染、网络与存储实现的组合；仅有 Beta 构件的目标在发布标题和测试记录中注明加载器版本 |

上述顺序按本项目的 API 耦合与可复用代码估计。组件变更、物品模型和 26.x 工具链分界来自官方更新说明。[Minecraft 1.20.5](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-20-5) · [Minecraft 1.21.4](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-4) · [1.21.11 物品渲染](https://docs.neoforged.net/docs/1.21.11/resources/client/models/items/) · [Minecraft 26.1](https://www.minecraft.net/en-us/article/minecraft-java-edition-26-1) · [Quilt 对 26.1 后工具链的说明](https://quiltmc.org/en/blog/2026-02-03-non-obfuscated-updates/)

## 每个候选的交付条件

1. 为目标锁定 Java、Gradle 插件、游戏、加载器和所需 API 依赖。替换 `ProgrammableStaff`、`ModItems` 的注册与事件入口，移植网络 `StaffCastAnimationPayload`、编辑菜单、`PreviousRelease` 的注册别名与 Mixin；共享施法规则和资源尽量维持同一份。
2. 对最终 JAR 校验加载器描述、精确游戏范围和实际依赖，检查配方、语言和贴图。分别启动干净客户端与独立服务端，测试玩家连接、符文编辑与同步、释放法术、锻造扩槽和旧数据重存。跨大版本不承诺向下打开新世界；用副本验证实际支持的升级路径。
3. 保存提交、Java/加载器精确版、JAR 哈希、客户端及服务端证据，再将该组合加入已支持清单。例：未来可用 `programmable_staff-<版本>-mc1.21.1-fabric.jar` 与 `programmable_staff-<版本>-mc1.20.1-forge.jar` 并列分发；分别勾选各自通过验证的游戏/加载器、声明依赖。三个分发平台共用匹配的同哈希文件。

## 重新查询

以下 PowerShell 示例查询一个目标，改 `$game` 可逐行复核。Maven 列表返回所有构件，按数字版本选择而非按字母序判断最高版。Fabric 和 Quilt 应进一步点查指定组合的 profile 是否返回匹配的游戏版本；API 依赖另查各自 Maven。任一来源不可访问时记为待查。

```powershell
$game = '1.21.1'
$manifest = Invoke-RestMethod 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'
$entry = $manifest.versions | Where-Object { $_.id -eq $game -and $_.type -eq 'release' }
(Invoke-RestMethod $entry.url).javaVersion
$neoRoot = 'https://maven.neoforged.net/releases/net/neoforged'
$parts = @($game.Split('.')) + @('0')
if ($game -eq '1.20.1') {
    $neoUrl = "$neoRoot/forge/maven-metadata.xml"
    $prefix = '1.20.1-'
} else {
    $neoUrl = "$neoRoot/neoforge/maven-metadata.xml"
    $prefix = if ($parts[0] -eq '1') { "$($parts[1]).$($parts[2])." } else { "$($parts[0]).$($parts[1]).$($parts[2])." }
}
(Invoke-RestMethod $neoUrl).metadata.versioning.versions.version | Where-Object { $_.StartsWith($prefix) }
(Invoke-RestMethod 'https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml').metadata.versioning.versions.version | Where-Object { $_.StartsWith("$game-") }
$fabric = 'https://meta.fabricmc.net/v2/versions/loader'
$quilt = 'https://meta.quiltmc.org/v3/versions/loader'
(Invoke-RestMethod "$fabric/$game/0.20.1/profile/json").inheritsFrom
(Invoke-RestMethod "$quilt/$game/0.30.2/profile/json").inheritsFrom
(Invoke-RestMethod 'https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml').metadata.versioning.versions.version | Where-Object { $_.EndsWith("+$game") }
```

查询更新的 Loader 时，先用 Fabric 或 Quilt 的 `/versions/loader` 接口重新选定版本，再替换上例中的精确号。[NeoForge Maven](https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml) · [NeoForge 版本映射规则](https://docs.neoforged.net/docs/gettingstarted/versioning/) · [Forge Maven](https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml) · [Fabric Meta](https://meta.fabricmc.net/) · [Fabric API Maven](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml) · [Quilt Meta](https://meta.quiltmc.org/)
