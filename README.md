# 可编程法杖 · Programmable Staff

把符文从左到右装进法杖，顺序决定法术怎样飞、何时触发，以及命中后会发生什么。

**0.19.3 Beta** · Minecraft Java 版 **1.21.1** · **NeoForge 21.1.x** · **Java 21**

[下载模组 JAR](https://github.com/Hkin-dev/programmable-staff/releases/download/v0.19.3/programmable_staff-0.19.3.jar) · [发布说明与校验值](https://github.com/Hkin-dev/programmable-staff/releases/tag/v0.19.3) · [English](README.en.md) · [游戏指南](docs/guide.zh-CN.md)

| 从第一格起依次装入 | 施法效果 |
| --- | --- |
| 追踪符文 I → 火花弹符文 | 火花弹在近距离内转向目标。 |
| 火花弹-碰撞触发符文 → 魔法弹符文 | 火花弹撞上方块或生物时，从撞击处射出一枚魔法弹。 |

![专家法杖的符文编辑器，8 个槽位中的第一格装着魔法弹](docs/images/staff-editor.png)

## 安装

将下载的 `programmable_staff-0.19.3.jar` 放入游戏实例的 `mods` 目录。升级时停用旧包，再重启游戏。多人游戏请在服务器和每位玩家的客户端安装同一版本。

一个 JAR 包含 10 个语言地区。可在 Minecraft 的语言设置中选择简体中文、繁體中文（台灣、香港）、英语、日语、韩语、西班牙语（西班牙）、葡萄牙语（巴西）、法语或德语。

## 第一把法杖

用 1 个铜锭、1 个铁锭和 2 根木棍合成学徒法杖。另用 1 个青金石和 1 份红石粉合成 3 枚火花弹符文。手持法杖，潜行并右键打开符文编辑器，将一枚火花弹放入第一格。关闭界面，松开潜行，瞄准后按住右键，等到「吟唱就绪」再松手。

学徒杖有 4 个槽位。进入锻造阶段后，可以先给它扩槽，也可以直接升为术士杖。合成摆法、触发法术示例和完整的四阶升级路线见[游戏指南](docs/guide.zh-CN.md)。

## 从源码构建

安装 JDK 21，在仓库根目录使用附带的 Gradle Wrapper。首次构建会下载 Gradle 和开发依赖。

| 系统 | 命令 |
| --- | --- |
| Windows PowerShell | `.\gradlew.bat build` |
| Linux / macOS | `sh ./gradlew build` |

生成的模组文件为 `build/libs/programmable_staff-0.19.3.jar`。

开发时可在同一目录运行 `.\gradlew.bat runGameTestServer`（Windows）或 `sh ./gradlew runGameTestServer`（Linux / macOS），执行 10 项生存玩法、旧存档兼容与翻译测试。测试世界位于 `build/gameTestServer/`。

[版本记录](CHANGELOG.md) · [兼容版本与移植计划](docs/compatibility.md) · [多语言发布资料](docs/listings/README.md)

本项目是独立开发的非官方 Minecraft 模组，与 Mojang Studios 或 Microsoft 无隶属关系。
