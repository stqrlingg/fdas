DuelsPlus 1.8.9 - build instructions

This is a Forge 1.8.9 client mod project. It is not a standalone Minecraft jar.

Requirements:
- JDK 8 (not just a JRE)
- Gradle 2.14.x (the legacy ForgeGradle 2.1 toolchain)
- Internet access on first build so Gradle can download Forge/Minecraft dependencies

Build:
1. Open a terminal in this folder.
2. Run: gradle build
3. The mod jar will be in: build/libs/DuelsPlus-1.8.9-1.1.0.jar

Install the resulting jar in the mods folder of a Minecraft 1.8.9 Forge installation.

Cloud build with GitHub Actions (no local Java/Gradle installation):
1. Create a GitHub repository and upload the contents of this project folder.
2. Make sure the default branch is named main or master.
3. Open the repository's Actions tab.
4. Select "Build DuelsPlus 1.8.9" and click "Run workflow".
5. When the run finishes successfully, open the run and download the artifact
   named "DuelsPlus-1.8.9-1.1.0" from the Artifacts section.

The workflow uses Java 8 and Gradle 2.14.1, matching this legacy ForgeGradle
2.1 project. It also runs automatically when you push changes to main/master.
