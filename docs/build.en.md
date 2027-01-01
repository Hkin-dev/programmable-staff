# Build the universal NeoForge JAR

Use JDK 21 (set JAVA_HOME), Python 3.11+ and curl. Run from the repository root. On Linux and macOS substitute sh ./gradlew and python3. The first run downloads Minecraft client libraries, mappings and NeoForge tools into build/neo-libraries. No game window or existing world is needed.

~~~
.\gradlew.bat writeStaffClasspath
python tools/check_release.py
python ports/prepare.py
python ports/universal.py
python ports/check.py
.\gradlew.bat runGameTestServer -PstaffUniversalTest
~~~

Distribute **build/libs/programmable_staff-0.91.0-beta.3-universal.jar** as programmable_staff-0.91.0-beta.3.jar. The plain Gradle jar is the 1.21.1 input. Each target compiles from src/main/java with adjustments in ports. Startup selects one implementation, and pack overlays select the resources. The last command runs the 1.21.1 suite against the unpacked universal build. [Coverage](compatibility.md)
