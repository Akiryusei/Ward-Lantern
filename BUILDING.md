# Build profiles
| Minecraft | Loader | Runtime Java | Gradle |
|---|---|---:|---|
| 26.4.1 | Fabric 0.20.1 + API 0.170.1 | 25 | 9.9.4 |
| 1.20.1 | Fabric 0.16.14 + API 0.92.2 | 17 | 9.9.4 |
| 1.20.1 | Forge 47.4.32 | 17 | 9.9.4 tested (MDK 9.8.2) |
| 1.21.1 | Fabric 0.16.14 + API 0.116.12 | 21 | 9.9.4 |
| 1.21.1 | NeoForge 21.1.268 | 21 | 9.9.4 |
| 26.4.1 | NeoForge 26.4.1.4-beta | 25 | 9.9.4 |
 
Build JDK and game runtime can differ: use a modern Gradle JDK plus the Java toolchains declared by the individual native build. No compiled wrapper JAR is stored in this source-only repo. Use verified official Gradle distributions from https://gradle.org/releases/. The Forge installable artifact is the reobfuscated JAR, not the named developer JAR. Test each real target in an isolated profile; see SUPPORT-MATRIX.md in the completed 1.0 tree.

For Forge 1.20.1, install a Java 8 toolchain for Forge Renamer in addition to the Java 17 game toolchain. Run `gradle build renameJar`. Local absolute JDK paths were deliberately not included. Supply your own toolchain paths if Gradle does not discover them.
