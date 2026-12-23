# Minecraft Java 版与加载器移植清单

[文档目录](README.md)

**现有模组构建适用 1 个组合，即 Minecraft 1.21.1 × NeoForge。** 现有本地发布包、三个平台对外下载的状态和未来移植计划各自记录。能从官方获取加载器，并不代表对应模组已编译或能启动。平台勾选兼容版本时，以[发布手册](publishing.md)中的本模组验证记录为准。

## 核查范围与结果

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

## 建议的移植次序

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
2. 对最终 JAR 校验加载器描述、精确游戏范围和实际依赖，检查配方、语言和贴图。分别启动干净客户端与独立服务端，测试玩家连接、符文编辑与同步、释放法术、锻造升阶和旧数据重存。跨大版本不承诺向下打开新世界；用副本验证实际支持的升级路径。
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
