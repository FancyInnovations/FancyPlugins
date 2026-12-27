import xyz.jpenilla.runpaper.task.RunServer
import java.time.Duration
import java.util.Properties

plugins {
    java
    id("xyz.jpenilla.run-paper")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.4.1.build.+")
    compileOnly(project(":libraries:plugin-tests"))
}

// The target plugin supplies both the suite and the plugin-tests library at runtime.
val target = project(providers.gradleProperty("testProject").getOrElse(":plugins:fancyholograms"))
val tests = Properties()
target.file("src/test/plugin-tests.properties").inputStream().use { tests.load(it) }

tasks.processResources {
    val plugin = tests.getProperty("plugin")
    inputs.property("targetPlugin", plugin)
    filesMatching("paper-plugin.yml") {
        expand("targetPlugin" to plugin)
    }
}

val serverDirectory = layout.buildDirectory.dir("server")
val prepareTestServer by tasks.registering(Sync::class) {
    // Each run starts with a fresh world and no result from an earlier run.
    outputs.upToDateWhen { false }
    into(serverDirectory)
    from("server")
    from(target.file("src/test/server"))
    providers.gradleProperty("testProfile").orNull?.let { profile ->
        val config = target.file("src/test/$profile")
        require(config.isDirectory) { "Unknown test profile: $profile" }
        from(config)
    }
}

runPaper.folia.registerTask()

tasks.withType<RunServer>().configureEach {
    dependsOn(prepareTestServer)
    runDirectory.set(serverDirectory)
    minecraftVersion(providers.gradleProperty("testVersion").getOrElse("26.4.1"))
    providers.gradleProperty("testBuild").orNull?.let { build(it.toInt()) }
    pluginJars(target.tasks.named<Jar>("shadowJar").flatMap { it.archiveFile })
    providers.gradleProperty("testDependency").orNull?.let { dependency ->
        val (plugin, version) = dependency.split(":")
        downloadPlugins { modrinth(plugin, version) }
        systemProperty("pluginTests.requiredPlugin", plugin)
    }

    timeout.set(Duration.ofMinutes(5))
    maxHeapSize = "2G"
    systemProperty("pluginTests.suite", tests.getProperty("suite"))
    systemProperty("bundlerRepoDir", layout.buildDirectory.dir("paperclip").get().asFile)
    systemProperty("com.mojang.eula.agree", true)
    systemProperty("terminal.jline", false)
    systemProperty("terminal.ansi", false)

    doLast {
        val result = serverDirectory.get().file("tests-passed.txt").asFile
        check(result.isFile) { "Plugin tests did not pass. See the server log for details." }
        logger.lifecycle(result.readText())
    }
}
