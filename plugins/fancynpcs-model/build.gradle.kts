plugins {
    id("java-library")
    id("maven-publish")

    id("xyz.jpenilla.run-paper")
    id("com.gradleup.shadow")
}

runPaper.folia.registerTask()

allprojects {
    group = "com.fancyinnovations"
    version = getFNMVersion()
    description = "Addon for FancyNpcs that adds support for custom models"
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.4.1.build.+")

    compileOnly(project(":plugins:fancynpcs-v2:fn-v2-api"))
    compileOnly("io.github.toxicity188:bettermodel-bukkit-api:3.5.0")

    implementation(project(":libraries:common"))
    implementation(project(":libraries:jdb"))
    implementation(project(":libraries:config"))
    implementation("de.oliver.FancyAnalytics:java-sdk:0.0.6")
    implementation("de.oliver.FancyAnalytics:mc-api:0.1.15")
    implementation("de.oliver.FancyAnalytics:logger:0.0.10")

    compileOnly("org.incendo:cloud-core:2.1.0")
    compileOnly("org.incendo:cloud-paper:2.0.1")
    compileOnly("org.incendo:cloud-annotations:2.1.0")
    annotationProcessor("org.incendo:cloud-annotations:2.1.0")

    implementation("org.jetbrains:annotations:26.1.0")

    // testing
    testImplementation("org.junit.jupiter:junit-jupiter-api:6.1.3")
    testImplementation("org.junit.jupiter:junit-jupiter-engine:6.1.3")
    testImplementation("org.junit.platform:junit-platform-console-standalone:6.1.3")
    testImplementation("io.papermc.paper:paper-api:26.4.1.build.+")
    testImplementation(project(":plugins:fancynpcs-v2:fn-v2-api"))
    testImplementation("io.github.toxicity188:bettermodel-bukkit-api:3.5.0")
}

tasks {
    runServer {
        minecraftVersion("26.4.1")
        //serverJar(file("/Users/oliver/Workspace/paper/paper-server/build/libs/paper-bundler-26.4-pre-1.build.1-alpha.jar"))

        downloadPlugins {
            modrinth("FancyNpcs", "2.12.1")
            modrinth("BetterModel", "QTU9HP83") // 3.5.0
//            modrinth("FancyDialogs", "1.1.2.53")
//            modrinth("FancyHolograms", "2.9.1")
//            modrinth("FancyDialogs", "1.1.2")
//            modrinth("FancyEconomy", "1.0.3+6")

//            hangar("PlaceholderAPI", "2.11.6")
//            hangar("ViaVersion", "5.8.1")
//            hangar("ViaBackwards", "5.8.1")
        }
    }

    shadowJar {
        relocate("org.incendo.cloud", "com.fancyinnovations.fancynpcs.libs.cloud")
        archiveClassifier.set("")
        archiveBaseName.set("FancyNpcsModel")
    }

    compileJava {
        options.encoding = Charsets.UTF_8.name() // We want UTF-8 for everything
        options.release = 25
        // For cloud-annotations, see https://cloud.incendo.org/annotations/#command-components
        options.compilerArgs.add("-parameters")
    }

    javadoc {
        options.encoding = Charsets.UTF_8.name() // We want UTF-8 for everything
    }

    processResources {
        filteringCharset = Charsets.UTF_8.name() // We want UTF-8 for everything

        val props = mapOf(
            "description" to project.description,
            "version" to getFNMVersion(),
            "commit_hash" to gitCommitHash.get(),
            "channel" to (System.getenv("RELEASE_CHANNEL") ?: "").ifEmpty { "undefined" },
            "platform" to (System.getenv("RELEASE_PLATFORM") ?: "").ifEmpty { "undefined" }
        )

        inputs.properties(props)

        filesMatching("paper-plugin.yml") {
            expand(props)
        }

        filesMatching("version.yml") {
            expand(props)
        }
    }

    test {
        useJUnitPlatform()
    }
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

val gitCommitHash: Provider<String> = providers.exec {
    commandLine("git", "rev-parse", "HEAD")
}.standardOutput.asText.map { it.trim() }

val gitCommitMessage: Provider<String> = providers.exec {
    commandLine("git", "log", "-1", "--pretty=%B")
}.standardOutput.asText.map { it.trim() }

fun getFNMVersion(): String {
    return file("VERSION").readText()
}