# 可编程法杖发布手册

[文档目录](README.md)

同一版本在 GitHub Releases、Modrinth 和 CurseForge 分发同一份玩家 JAR。代码中的模组 ID 为 `programmable_staff`，中文名为「可编程法杖」，英文名为 **Programmable Staff**。平台上选用同一个项目持续更新，各语言共用一份 JAR。16 套平台简介、正文、安装说明和图注可从[多语言上架文案](listings/README.md)选择。

## 0.91.0-beta.3 通用包

[11 个目标和验证范围](compatibility.md) · [通用构建步骤](build.zh-CN.md)。发布附件只放一份玩家 JAR，另附同一提交的源码 ZIP 和 SHA256SUMS.txt。

## 0.25.0 历史支持矩阵

其余游戏版本、加载器的官方构件和移植次序见[兼容性与移植清单](compatibility.md)。

| 游戏与运行环境 | 可填写的支持范围 | 验证依据 |
| --- | --- | --- |
| Minecraft Java 版 | 1.21.1 | 模组声明 `[1.21.1]` |
| 加载器 | NeoForge 21.1.x | JAR 中的 NeoForge 依赖为 `[21.1,21.2)`。开发构建使用 21.1.228 |
| Java | 21 | 构建工具链和已测试的运行环境 |
| 安装侧 | 客户端和服务端均安装 | 0.25.0 在 NeoForge 21.1.228 的隔离服务端通过全部 25 项必测 GameTest。单人游戏只需在本机安装 |
| 0.25.0 游戏内语言 | 简体中文、繁體中文（台灣、香港）、English、日本語、한국어、Español、Português (Brasil)、Français、Deutsch、Italiano、Nederlands、Polski、Русский、Українська、Türkçe、Bahasa Indonesia | 17 个语言地区各 753 个翻译键，清单见 [release_locales](../gradle.properties)。上架文案单独维护 |
| 后续移植 | 其他 Minecraft 版本、Fabric、Forge、Quilt | 候选范围。完成相应构建与运行验证后，再给该文件勾选目标 |
| 后续本地化 | 其他语言 | 由维护者选定目标语种，完成翻译与审校后再公布 |

[0.25.0 Beta](https://github.com/Hkin-dev/programmable-staff/releases/tag/v0.25.0) 玩家包为 `programmable_staff-0.25.0.jar`，2,047,558 字节，SHA-256 为 `9f9672fc0cd2018e54140ac5421eb8c2b16d3a5b1c293e3265b839210c0fc323`。本版包含 27 把法杖的手持模型与施法动作，并加入四枚实验性大型魔法符文。发布说明应提醒玩家备份存档，明确花腐病会传出花雨范围，黑洞能永久损毁地形和物品。

0.25.0 在 NeoForge 21.1.235 独立客户端中逐一载入 17 个语言地区，每个地区核查 288 件物品、1,303 行悬浮提示，另验混装和重复符文的风险提示。中英文画面抽查通过，使用 Bliss 光影及另外 11 个模组复查了简体中文提示。本轮未做跨机联机验收。

### 历史记录

0.19.3 Beta 玩家包为 `programmable_staff-0.19.3.jar`，4,029,924 字节，SHA-256 为 `DB99866A878E7214965FA855997B06FD2BF42A0E122191E7C9033B0C9CCA5260`。相比 0.19.2，包内仅版本元数据和 10 份语言文件发生改动；每种语言新增两个实体名称，游戏类逐字节一致。

历史候选 0.19.2 的玩家包为 `programmable_staff-0.19.2.jar`，4,029,528 字节，SHA-256 为 `2037BD57007C62E17390858D10B0FF416E8E81D9AC8A24C6519C7151632480BB`。已从发布包逐个读取 10 份语言文件，每份 719 键；0.19.2 的 10 项必测服务端用例全部通过。NeoForge 21.1.235 真实客户端在这 10 个语言地区分别读取 284 件物品、1,279 行提示，全部通过检查。

0.19.3 在 Minecraft 1.21.1 / NeoForge 21.1.235 的独立客户端载入存档后，按语言菜单逐一重载资源。10 个语言地区各读取 284 件物品的名称与 1,279 行悬浮提示，并读取魔法弹、锯片两种实体的显示名。十轮均未发现裸翻译键、未替换的占位符或非汉字语言中遗留的中文。此项为运行时文本检查，多人跨机联机和逐语言画面排版待验收。

0.19.0 在 21.1.228 隔离服务端通过 9 项 GameTest，覆盖法杖升阶、生存召唤及旧数据重存。21.1.235 中文客户端重新打开旧展厅副本，实测 27 把法杖的物品与配装，以及使用统计的迁移。该轮记录覆盖单人客户端和服务端自动化，多人跨机联机仍待验证。

0.19.1 的 JAR 和 0.19.0 逐条比对，仅更改模组版本元数据并增添三个许可证与署名文件。全部游戏类和 1,123 个资源逐字节一致。0.19.1 在独立源码工程的 NeoForge 21.1.228 服务端再次通过全部 9 项 GameTest。新包的 SHA-256 为 `7893D4B5B128574F2FF5AA4E3AD276C92198DD62DE07BB6009D9176043B41620`，上游原文位于 `META-INF/licenses/StaffOfTheKingOrange-MIT.txt`。

## 版本、分支与发布包

- 本轮版本为 **0.91.0-beta.3**。对应 Git 标签为 `v0.91.0-beta.3`，GitHub 勾选 pre-release，Modrinth 和 CurseForge 选择 Beta。正式版 `1.0.0` 按项目计划另行确定。
- 从需要发布的提交生成版本。对齐 `gradle.properties` 的 `mod_version`、JAR 内元数据、发布标题、变更记录与文件名。文件已有用户下载后，修订内容请递增版本号。
- 一个游戏版本和加载器足够时，继续在仓库主分支维护。增加并行维护线时，可使用 `mc/<游戏版本>/<加载器>` 分支，例如 `mc/1.21.1/neoforge`；每条线各自持有正确的依赖、资源格式和测试。
- 同一发布只包含一个玩家包时，沿用 `programmable_staff-<版本>.jar`。未来一个版本号对应多个不同 JAR 时，可在发布副本文件名加后缀，例如 `programmable_staff-<版本>-mc<游戏版本>-<加载器>.jar`。若多个文件由同一提交构建，可以挂在同一个版本标签下；若来自不同维护分支，为每个目标打独立标签，例如 `v<版本>-mc1.21.1-neoforge`，以便追溯其源码。Modrinth 和 CurseForge 的游戏版本、加载器、更新日志及文件哈希均按实际上传的文件记录。

## 生成与验收

1. 使用 JDK 21 和仓库内 Gradle Wrapper。在 Windows 运行 `.\gradlew.bat build`，在 Linux 或 macOS 运行 `sh ./gradlew build`。按[通用包流程](build.zh-CN.md)继续执行，取带 -universal 后缀的 JAR，项目维护工作区将同一文件保存到 `CODEX_AREA/dist/`。
2. 打开 JAR 内 `META-INF/neoforge.mods.toml`，检查 ID、显示名、版本、目标范围和许可证。对照上游署名文件，确认许可证已进包。0.19.1 的变化集中在发布标识与许可随包分发，旧存档兼容从 0.19.0 延续。
3. 核对配方、模型引用、网格和数据资源。0.25.0 包内有 260 条配方、255 条进度、288 个物品模型、261 处本模组贴图引用、27 份手持网格。新版本若有增减，按该版玩法或资源变更逐项核对。
4. 使用目标游戏和加载器打开独立存档，检查创造栏、潜行右键配装、装入符文并施法。涉及迁移时，用旧存档副本检查关键物品、槽序、进度和存盘后重开。单独留存客户端运行结果、服务端 GameTest 和多人联机结果，以及各自对应的加载器版本。
5. 在每个新增语言的 `assets/programmable_staff/lang/<语言代码>.json` 核对英文基线的完整键集、空值、换行、`%s` 或带序号的占位符。使用该语言打开创造栏、符文提示、配装界面和施法反馈；核对文字宽度与机制用语。平台简介、玩法指南和变更日志分别维护，中英文改动对照后再更新支持表。
6. 对最终文件运行 `Get-FileHash -Algorithm SHA256 .\build\libs\programmable_staff-0.25.0.jar`（其他版本替换文件名）。同一文件交给三个平台，并在维护记录中保存仓库提交、标签、本地哈希、平台实际返回的版本或文件 ID、审核状态及下载地址。

## GitHub Releases

1. 将本次发布的源码、许可证和双语说明推送到目标仓库，核对目标提交。仓库首页可使用 `README.md` 与 `README.en.md` 互链。GitHub 根据标签生成的源码归档供开发者使用，玩家从 Release 附件下载 JAR。
2. 在 **Releases → Draft a new release** 选择对应提交的标签，填写版本标题与中英变更日志，附上玩家 JAR、对应提交的源码 ZIP 和 `SHA256SUMS.txt`，在正文给出玩家 JAR 的 SHA-256。测试版选 **This is a pre-release**。先保存草稿以检查附件，再发布。
3. 发布后打开实际 Release 页，核对标签、下载文件和校验值；取得真实仓库与 Issues 地址后再填入其他平台。[GitHub 创建与管理 Releases](https://docs.github.com/en/repositories/releasing-projects-on-github/managing-releases-in-a-repository) · [源码归档与发布附件](https://docs.github.com/en/repositories/releasing-projects-on-github/about-releases)

## Modrinth

1. 项目类型选 **Mod**。建议 slug 为 `programmable-staff`，以网站实际可用值为准。填写项目名、短简介、长描述、分类、许可证与图标。长描述放完整英文和简体中文，附两张实际游戏截图。[创建项目字段](https://docs.modrinth.com/api/operations/createproject/) · [Modrinth 内容规则](https://modrinth.com/legal/rules)
2. 安装环境选 **Client and server**。新版本填写 `version_number`、显示名、变更日志、Minecraft 版本、加载器和版本渠道，将本次 JAR 选为主文件。0.25.0 对应 `1.21.1`、`neoforge`、`beta`；当前 JAR 的运行依赖为 Minecraft 和 NeoForge。平台的项目 ID 取作者后台实际值。[创建版本字段](https://docs.modrinth.com/api/operations/createversion/)
3. 在 **Content disclosures** 专项字段填写项目使用生成式 AI 辅助编码、符文物品图标、项目页文字和更新日志的情况。0.19.0 包内的 254 条符文图标路径逐字节匹配到有生成记录的美术批次。在适用的署名字段写明上游 *Staff of the King Orange* 的贴图和改编模型，MIT 原文见仓库 [上游许可证](../licenses/StaffOfTheKingOrange-MIT.txt)。生成公开文案与游戏内提供 AI 功能是两个独立字段。[Modrinth 内容披露规则](https://support.modrinth.com/en/articles/16567675-content-disclosures)
4. 提交审核后记录平台状态，审核通过后从项目页确认版本筛选和主文件下载。

## CurseForge

1. 项目选 **Minecraft → Mods**，使用英文名 **Programmable Staff**，主分类建议 **Magic**。提供英文一句话简介、英文描述，并可在英文之后附中文。选定项目许可证并上传仓库中的 [400×400 PNG 项目头像](images/project-icon.png)。新建指南接受更大方图并缩小，审核规范列出的标准尺寸为 400×400。[项目提交指南](https://support.curseforge.com/support/solutions/articles/9000199552-project-submission-guide-and-tips) · [审核规范](https://support.curseforge.com/support/solutions/articles/9000197279-moderation-policies)
2. 在作者后台 **Files → Upload file** 上传 JAR，填写版本名、Beta、更新日志，精确选择 **Minecraft 1.21.1** 和 **NeoForge**。图库单独上传配装与创造栏截图。源码链接放 Source 字段，文件下载交给平台原生附件。[文件上传与加载器标记](https://support.curseforge.com/support/solutions/articles/9000197242-file-types-and-additional-fields)
3. 项目和文件可能处于不同审核状态。待获批后，用网站的 Minecraft 版本与加载器过滤器定位文件，再记录文件 ID 及正式下载地址。采用 API 时从作者后台取得项目 ID，按官方版本列表选择文件关联值。[CurseForge Upload API](https://support.curseforge.com/support/solutions/articles/9000197321-curseforge-upload-api)
