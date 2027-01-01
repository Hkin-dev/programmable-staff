# 更新玩家百科

在仓库根目录构建模组并准备 Minecraft 1.21.1 的本地 NeoForge 开发资源。使用 Python 3.11 或更高版本。工具读取 Gradle 本地缓存的简体中文资源与 build/moddev/artifacts 下的资源包、源码包。不会联网下载游戏素材。

```powershell
python tools/wiki/generate.py
python tools/wiki/offline.py
```

第一条命令按 gradle.properties 选取 build/libs 中对应的 JAR，缺少时才读取 CODEX_AREA/dist 的同版文件。它重建 docs/wiki/runes.md。脚本校验了本版注册数、获取分类、配方输出和消耗类型。新版本改变这些规则时应同时检查脚本与手写说明。

第二条命令另需 Python 的 Markdown 包。它把中文攻略、实拍和按模型读取的图标编入 USER_AREA/outputs 下的单文件 HTML。离线文件供本地查阅，包含从本机游戏资源读取的图标。Git 文档只引用仓库内的图片。更新攻略后需重新生成离线版。
