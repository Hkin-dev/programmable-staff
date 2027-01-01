# 构建 NeoForge 通用包

安装 JDK 21、Python 3.11 以上版本和 curl，设置 JAVA_HOME。在仓库根目录执行以下命令。Linux 与 macOS 将 gradlew.bat 换成 sh ./gradlew，python 换成 python3。首次运行会下载游戏依赖、映射和 NeoForge 安装工具，保存在 build/neo-libraries。构建与服务端测试不会打开游戏窗口。

~~~
.\gradlew.bat writeStaffClasspath
python tools/check_release.py
python ports/prepare.py
python ports/universal.py
python ports/check.py
.\gradlew.bat runGameTestServer -PstaffUniversalTest
~~~

发布时将 **build/libs/programmable_staff-0.91.0-beta.5-universal.jar** 复制为 programmable_staff-0.91.0-beta.5.jar。普通 Gradle JAR 是 1.21.1 中间产物。各版本从 src/main/java 取同一份源码，再应用 ports 中的适配。启动时只注册当前版本的事件和注入，资源覆盖层负责切换配方与模型。最后一条命令将通用包解到测试目录，运行 1.21.1 服务端测试。[验证范围](compatibility.md)
