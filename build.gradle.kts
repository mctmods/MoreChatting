import com.diffplug.spotless.LineEnding
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.loom)
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.spotless)
  alias(libs.plugins.detekt)
}

val modId = property("mod_id") as String
val minecraftVersion = libs.versions.minecraft.get()
val javaVersion = 25

base { archivesName = modId }

repositories {
  // Formatter artifacts
  mavenCentral()
  maven("https://repo.polyfrost.org/releases")
  // OneConfig's transitive dependencies
  google()
  maven("https://api.modrinth.com/maven") { content { includeGroup("maven.modrinth") } }
  maven("https://maven.terraformersmc.com/releases") {
    content { includeGroup("com.terraformersmc") }
  }
}

loom {
  splitEnvironmentSourceSets()

  mods {
    register(modId) {
      sourceSet(sourceSets.main.get())
      sourceSet(sourceSets.getByName("client"))
    }
  }
}

val gameTestModId = "$modId-gametest"

fabricApi {
  configureTests {
    createSourceSet = true
    modId = gameTestModId
    enableGameTests = false
    enableClientGameTests = true
    eula = true
  }
}

// A failed gametest exits with a test report instead of opening Fabric's error window, which has to
// be closed by hand. -Pbackend=vulkan forces a graphics backend, since Minecraft resets an
// options.txt choice of vulkan at startup.
val graphicsBackend = providers.gradleProperty("backend").orNull

loom.runs
  .matching { it.name == "clientGameTest" }
  .configureEach {
    systemProperties.put("fabric.noGui", "true")
    if (graphicsBackend != null) {
      programArguments.addAll("--graphicsBackend", graphicsBackend)
    }
  }

// Loom wires these into every run task; only clear the gametest folder for a gametest run, so
// runClient works while a gametest window is still open
val runningClientGameTest = gradle.startParameter.taskNames.any { it.contains("ClientGameTest") }

for (name in listOf("deleteGameTestRunDir", "acceptGameTestEula")) {
  tasks.named(name) {
    // A local copy keeps the build script out of the configuration cache
    val enabled = runningClientGameTest
    onlyIf { enabled }
  }
}

dependencies {
  "minecraft"("com.mojang:minecraft:$minecraftVersion")
  implementation("net.fabricmc:fabric-loader:${libs.versions.fabric.loader.get()}")
  implementation("net.fabricmc.fabric-api:fabric-api:${libs.versions.fabric.api.get()}")
  implementation(
    "net.fabricmc:fabric-language-kotlin:${libs.versions.fabric.language.kotlin.get()}"
  )
  implementation(
    "org.polyfrost.oneconfig:$minecraftVersion-fabric:${libs.versions.oneconfig.get()}"
  ) {
    exclude(group = "maven.modrinth", module = "hypixel-mod-api")
  }

  // Modrinth version ids: Chatting 3.2.8 and ChatTweaks 1.2.5 for 26.3. The mixins target
  // Chatting internals, so re-check them whenever this version moves.
  implementation("maven.modrinth:chatting:xCWOdQ4Y")
  localRuntime("maven.modrinth:chattweaks:vi3qz5HH")
}

tasks.processResources {
  val props =
    mapOf(
      "version" to version,
      "loader_version" to libs.versions.fabric.loader.get(),
      "minecraft_version" to minecraftVersion,
      "java_version" to javaVersion,
      "fabric_kotlin_version" to libs.versions.fabric.language.kotlin.get(),
      "oneconfig_version" to libs.versions.oneconfig.get(),
    )
  inputs.properties(props)

  filesMatching("fabric.mod.json") { expand(props) }
}

tasks.withType<JavaCompile>().configureEach { options.release = javaVersion }

kotlin { compilerOptions { jvmTarget = JvmTarget.fromTarget(javaVersion.toString()) } }

java {
  withSourcesJar()

  sourceCompatibility = JavaVersion.VERSION_25
  targetCompatibility = JavaVersion.VERSION_25
}

tasks.named<Jar>("sourcesJar") { destinationDirectory = layout.buildDirectory.dir("libs/sources") }

tasks.jar {
  val projectName = project.name
  inputs.property("projectName", projectName)

  from(files("LICENSE")) { rename { "${it}_$projectName" } }
}

// With the configuration cache on, a formatter running while clean deletes files intermittently
// loses its own classes (NoClassDefFoundError inside ktfmt).
tasks.matching { it.name.startsWith("spotless") }.configureEach { mustRunAfter("clean") }

spotless {
  lineEndings = LineEnding.UNIX
  kotlin {
    target("src/**/*.kt")
    ktfmt(libs.versions.ktfmt.get()).googleStyle()
  }
  kotlinGradle {
    target("*.gradle.kts")
    ktfmt(libs.versions.ktfmt.get()).googleStyle()
  }
  java {
    target("src/**/*.java")
    googleJavaFormat(libs.versions.google.java.format.get())
  }
}

detekt {
  buildUponDefaultConfig = true
  config.setFrom("config/detekt/detekt.yml")
  // Loom's split client and gametest source sets are outside detekt's default source paths
  source.setFrom("src")
}
