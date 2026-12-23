import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.jetbrains.compose)
}

group = "com.algoforge.dsa"
version = "0.5.10"

kotlin {
    jvmToolchain(17)
}

val syncSharedSources by tasks.registering(Sync::class) {
    inputs.property("dialogPatchVersion", 1)
    from("../app/src/main/java") {
        // Exclude files replaced with desktop-native implementations.
        exclude(
            "com/algoforge/dsa/Store.kt",
            "com/algoforge/dsa/CodeViewerPreferences.kt",
            "com/algoforge/dsa/Reminders.kt",
            "com/algoforge/dsa/LeetCodeSyncJob.kt",
            "com/algoforge/dsa/LeetCodeAccount.kt",
            "com/algoforge/dsa/FullSyncScreen.kt",
            "com/algoforge/dsa/ProgressShare.kt",
            "com/algoforge/dsa/ForgeTheme.kt",
            "com/algoforge/dsa/ReadingTypography.kt",
            "com/algoforge/dsa/AskChatGPT.kt",
            "com/algoforge/dsa/Course.kt",
            "com/algoforge/dsa/LearningLibrary.kt",
            "com/algoforge/dsa/MainActivity.kt",
            "com/algoforge/dsa/Practice.kt",
            "com/algoforge/dsa/ProblemDetailScreen.kt",
            "com/algoforge/dsa/Profile.kt",
            "com/algoforge/dsa/Roadmap.kt",
            "com/algoforge/dsa/Today.kt",
            "com/algoforge/dsa/UpdateChecker.kt",
        )
        // Disambiguate Compose Dialog(onDismissRequest) and route shared dialogs to native DialogWindow so Chromium never overlaps them.
        inputs.property("dialogPatchVersion", 3)
        val dialogCallRegex = Regex("(?<![A-Za-z0-9_])Dialog\\(")
        filter { line ->
            line.replace(dialogCallRegex, "DesktopModalDialog(")
        }
    }
    into(layout.buildDirectory.dir("generated/sharedSources"))
}

sourceSets {
    main {
        kotlin {
            srcDir("src/main/kotlin")
            srcDir(syncSharedSources.map { it.destinationDir })
        }
        resources {
            srcDir("../app/src/main/assets")
        }
    }
}

tasks.named("compileKotlin") {
    dependsOn(syncSharedSources)
}

val copyDesktopResources by tasks.registering(Copy::class) {
    from("../app/src/main/res/font") {
        into("font")
    }
    from("../docs/brand/algoforge.png") {
        into("brand")
    }
    into(layout.buildDirectory.dir("generated/desktopResources"))
}

sourceSets.main.get().resources.srcDir(copyDesktopResources.map { it.destinationDir })

tasks.named("processResources") {
    dependsOn(copyDesktopResources)
}

tasks.withType<Test>().configureEach {
    val hostOs = System.getProperty("os.name").lowercase()
    jvmArgs(
        "--add-opens=java.desktop/sun.awt=ALL-UNNAMED",
        "--add-opens=java.desktop/java.awt.peer=ALL-UNNAMED",
    )
    if (hostOs.contains("mac")) {
        jvmArgs(
            "--add-opens=java.desktop/sun.lwawt=ALL-UNNAMED",
            "--add-opens=java.desktop/sun.lwawt.macosx=ALL-UNNAMED",
        )
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.androidx.navigation:navigation-compose:2.8.0-alpha10")
    implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("org.json:json:20240303")
    implementation("org.xerial:sqlite-jdbc:3.47.1.0")
    implementation("org.slf4j:slf4j-nop:2.0.16")
    implementation("me.friwi:jcefmaven:135.0.20")
    val hostOs = System.getProperty("os.name").lowercase()
    val hostArch = System.getProperty("os.arch").lowercase()
    val jcefVersion = "jcef-ca49ada+cef-135.0.20+ge7de5c3+chromium-135.0.7049.85"
    val jcefPlatform = when {
        hostOs.contains("win") && (hostArch.contains("amd64") || hostArch.contains("x86_64")) -> "windows-amd64"
        hostOs.contains("win") && hostArch.contains("aarch64") -> "windows-arm64"
        hostOs.contains("mac") && (hostArch.contains("aarch64") || hostArch.contains("arm64")) -> "macosx-arm64"
        hostOs.contains("mac") -> "macosx-amd64"
        hostOs.contains("linux") && (hostArch.contains("aarch64") || hostArch.contains("arm64")) -> "linux-arm64"
        else -> "linux-amd64"
    }
    implementation("me.friwi:jcef-natives-$jcefPlatform:$jcefVersion")
    testImplementation("junit:junit:4.13.2")
}

compose.desktop {
    application {
        mainClass = "com.algoforge.dsa.MainKt"
        val hostOs = System.getProperty("os.name").lowercase()
        jvmArgs += buildList {
            add("-Xmx1024m")
            add("-Dfile.encoding=UTF-8")
            add("--add-opens=java.desktop/sun.awt=ALL-UNNAMED")
            add("--add-opens=java.desktop/java.awt.peer=ALL-UNNAMED")
            if (hostOs.contains("mac")) {
                add("--add-opens=java.desktop/sun.lwawt=ALL-UNNAMED")
                add("--add-opens=java.desktop/sun.lwawt.macosx=ALL-UNNAMED")
            }
        }
        nativeDistributions {
            targetFormats(
                TargetFormat.Deb,
                TargetFormat.AppImage,
                TargetFormat.Msi,
                TargetFormat.Exe,
                TargetFormat.Dmg,
            )
            packageName = "AlgoForge"
            packageVersion = "0.5.10"
            description = "Learn algorithms offline. Watch each step, solve it in C++, and review it later."
            vendor = "AlgoForge"
            copyright = "Copyright (c) AlgoForge"
            licenseFile.set(project.file("../LICENSE"))
            // Keep HTTPS (jdk.crypto.ec), JDBC (java.sql), Swing/AWT (java.desktop), HTTP, and JCEF/sqlite-jdbc deps.
            modules(
                "java.sql",
                "java.desktop",
                "java.naming",
                "java.logging",
                "java.management",
                "java.net.http",
                "jdk.crypto.ec",
                "jdk.unsupported",
            )
            linux {
                iconFile.set(project.file("../docs/brand/algoforge.png"))
                packageName = "algoforge"
                debMaintainer = "algoforge@localhost"
                menuGroup = "Education;Development"
                appCategory = "Education"
                shortcut = true
            }
            windows {
                iconFile.set(project.file("packaging/algoforge.ico"))
                menuGroup = "AlgoForge"
                upgradeUuid = "8f4d9e3a-2b1c-4d5e-9f7a-6c8b0e2d4a1f"
                dirChooser = true
                perUserInstall = true
                shortcut = true
            }
            macOS {
                bundleID = "com.algoforge.dsa"
                // macOS CFBundleVersion requires MAJOR >= 1.
                packageVersion = "1.0.0"
                dmgPackageVersion = "1.0.0"
                pkgPackageVersion = "1.0.0"
            }
        }
    }
}

val packagePortableTar by tasks.registering(Tar::class) {
    dependsOn("createDistributable")
    archiveBaseName.set("AlgoForge")
    archiveVersion.set(project.version.toString())
    archiveClassifier.set("linux-amd64")
    archiveExtension.set("tar.gz")
    compression = Compression.GZIP
    destinationDirectory.set(layout.buildDirectory.dir("compose/binaries/main"))
    from(layout.buildDirectory.dir("compose/binaries/main/app")) {
        include("AlgoForge/**")
    }
}

tasks.matching { it.name == "packageDeb" }.configureEach {
    doLast {
        val debDir = layout.buildDirectory.dir("compose/binaries/main/deb").get().asFile
        val debFile = debDir.listFiles()?.firstOrNull { it.name.endsWith(".deb") }
            ?: error("Expected a .deb package in ${debDir.absolutePath}")
        val stageDir = layout.buildDirectory.dir("tmp/deb-harden").get().asFile
        stageDir.deleteRecursively()
        stageDir.mkdirs()
        try {
            val unpack = ProcessBuilder("dpkg-deb", "-R", debFile.absolutePath, stageDir.absolutePath)
                .inheritIO().start().waitFor()
            require(unpack == 0) { "dpkg-deb -R failed with exit code $unpack" }

            val controlFile = File(stageDir, "DEBIAN/control")
            val dualDeps = listOf(
                "libasound2t64" to "libasound2",
                "libglib2.0-0t64" to "libglib2.0-0",
                "libpng16-16t64" to "libpng16-16",
            )
            var controlText = controlFile.readText()
                .replace(Regex("""Maintainer:.*"""), "Maintainer: AlgoForge <https://github.com/vekariyahetlearner/AlgoForge>")
                .let { text ->
                    if (text.contains("Replaces:")) text
                    else text.replace("Provides: algoforge", "Provides: algoforge\nReplaces: algoforge")
                }
            dualDeps.forEach { (t64, legacy) ->
                val tokenRegex = Regex("""(?<![|\w.-])(?:${Regex.escape(t64)}|${Regex.escape(legacy)})(?![\w.-])""")
                controlText = controlText.replace(tokenRegex, "$t64 | $legacy")
            }
            controlFile.writeText(controlText)

            val postinstFile = File(stageDir, "DEBIAN/postinst")
            postinstFile.writeText(
                """
                #!/bin/sh
                set -e
                case "${'$'}1" in
                    configure)
                        if command -v xdg-desktop-menu >/dev/null 2>&1 && [ -f /opt/algoforge/lib/algoforge-AlgoForge.desktop ]; then
                            xdg-desktop-menu install --novendor /opt/algoforge/lib/algoforge-AlgoForge.desktop >/dev/null 2>&1 || true
                        fi
                        mkdir -p /usr/share/applications /usr/local/bin
                        if [ -f /opt/algoforge/lib/algoforge-AlgoForge.desktop ]; then
                            cp -f /opt/algoforge/lib/algoforge-AlgoForge.desktop /usr/share/applications/algoforge-AlgoForge.desktop
                            chmod 644 /usr/share/applications/algoforge-AlgoForge.desktop
                        fi
                        ln -sf /opt/algoforge/bin/AlgoForge /usr/local/bin/algoforge
                        if command -v update-desktop-database >/dev/null 2>&1; then
                            update-desktop-database /usr/share/applications >/dev/null 2>&1 || true
                        fi
                    ;;
                    abort-upgrade|abort-remove|abort-deconfigure)
                    ;;
                    *)
                        echo "postinst called with unknown argument \`${'$'}1'" >&2
                        exit 1
                    ;;
                esac
                exit 0
                """.trimIndent() + "\n",
            )
            postinstFile.setExecutable(true, false)

            val prermFile = File(stageDir, "DEBIAN/prerm")
            prermFile.writeText(
                """
                #!/bin/sh
                set -e
                case "${'$'}1" in
                    remove|upgrade|deconfigure)
                        if command -v xdg-desktop-menu >/dev/null 2>&1 && [ -f /opt/algoforge/lib/algoforge-AlgoForge.desktop ]; then
                            xdg-desktop-menu uninstall /opt/algoforge/lib/algoforge-AlgoForge.desktop >/dev/null 2>&1 || true
                        fi
                        if [ "${'$'}1" = "remove" ] || [ "${'$'}1" = "deconfigure" ]; then
                            rm -f /usr/share/applications/algoforge-AlgoForge.desktop /usr/local/bin/algoforge
                        fi
                    ;;
                    failed-upgrade)
                    ;;
                    *)
                        echo "prerm called with unknown argument \`${'$'}1'" >&2
                        exit 1
                    ;;
                esac
                exit 0
                """.trimIndent() + "\n",
            )
            prermFile.setExecutable(true, false)

            val repack = ProcessBuilder("dpkg-deb", "--root-owner-group", "-b", stageDir.absolutePath, debFile.absolutePath)
                .inheritIO().start().waitFor()
            require(repack == 0) { "dpkg-deb -b failed with exit code $repack" }
        } finally {
            stageDir.deleteRecursively()
        }
    }
}
