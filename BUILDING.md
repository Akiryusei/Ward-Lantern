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

## Frozen production builds

From this repository run `python3 tools/lantern-frame.py` and `python3 qa/shared-contract.py`. The first command checks the generated meshes. Use `--write` only when intentionally regenerating them. Inside one port run `gradle clean build` (Forge uses `gradle clean build renameJar`). The output uses `ward-lantern-1.0.0+<loader>.<minecraft>.jar` and the mod metadata declares exactly 1.0.0. Forge compilation regenerates the annotation processor mappings and checks the five SRG shadow fields before passing the build.

The review artifacts are recorded in `qa/reviewed-1.0.0.json`. The current MIT packaging generation uses that exact reviewed bytecode and resources; see `qa/licensed-1.0.0.json` and `python3 qa/verify-artifact.py --licensed <jar> <loader> <minecraft>`. `--reviewed` still checks the prior human-reviewed binary. To reproduce the sealed release packaging, first export the historical notice with `git show 5cf7956:LICENSE-NOTICE.md > release-notice.md`. Then run `python3 tools/license-distribution.py --input-dir <reviewed-jars> --output-dir <new-directory> --notice-file release-notice.md` from a directory containing the reviewed JARs by target. The website notice wording was shortened after that packaging; the MIT grant and copyright are unchanged. Native build scripts include both licence files in future rebuilt JARs. The original freeze is still checked with `--frozen` and is retained for historical reproduction. Prior development builds may share a name with a different build.
