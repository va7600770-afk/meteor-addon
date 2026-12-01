plugins {
    alias(libs.plugins.fabric.loom)
}

val archivesBaseName = providers.gradleProperty("archives_base_name").get()
val mavenGroup = providers.gradleProperty("maven_group").get()

base {
    archivesName = archivesBaseName
    version = libs.versions.mod.version.get()
    group = mavenGroup
}

repositories {
    val mcLibs = listOf("libraries", "minecraft", "net").joinToString(".")

    exclusiveContent {
        forRepository {
            maven {
                name = "MojangLWJGL"
                url = uri("https://$mcLibs/")
                metadataSources {
                    mavenPom()
                    artifact()
                }
            }
        }
        filter {
            includeModule("org.lwjgl", "lwjgl-freetype")
        }
    }

    maven {
        name = "minecraft"
        url = uri("https://$mcLibs/")
        metadataSources {
            mavenPom()
            artifact()
        }
    }
    mavenCentral()
    val meteorBase = listOf("maven", "meteordev", "org").joinToString(".")
    maven {
        name = "meteor-maven"
        url = uri("https://$meteorBase/releases")
        content {
            includeGroupByRegex("org\\.meteordev.*")
            includeGroupByRegex("meteordevelopment.*")
        }
    }
    maven {
        name = "meteor-maven-snapshots"
        url = uri("https://$meteorBase/snapshots")
        content {
            includeGroupByRegex("org\\.meteordev.*")
            includeGroupByRegex("meteordevelopment.*")
        }
    }
}

configurations.all {
    exclude(group = "org.lwjgl", module = "lwjgl-freetype")
}

dependencies {
    // Fabric
    minecraft(libs.minecraft)
    implementation(libs.fabric.loader)

    // Meteor (исключаем сетевой starscript, чтобы брался из папки lib)
    implementation(libs.meteor.client) {
        exclude(group = "org.meteordev", module = "starscript")
    }

    // Локальные библиотеки из папки lib
    implementation(fileTree("lib") { include("*.jar") })
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.versions.jdk.get().toInt()))
    }
}

fun toMinecraftCompat(version: String): String {
    val stable = Regex("""^(\d{2})\.([1-9]\d*)(?:\.(\d+))?$""")

    stable.matchEntire(version)?.let {
        val (year, drop, _) = it.destructured
        return "~$year.$drop"
    }

    val pre = Regex("""^(\d{2})\.([1-9]\d*)-pre[-.](\d+)$""")
    pre.matchEntire(version)?.let {
        return version.replace("-pre-", "-pre.")
    }

    val rc = Regex("""^(\d{2})\.([1-9]\d*)-rc[-.](\d+)$""")
    rc.matchEntire(version)?.let {
        return version.replace("-rc-", "-rc.")
    }

    return version
}

tasks {
    processResources {
        val propertyMap = mapOf(
            "version" to project.version,
            "minecraft_version" to toMinecraftCompat(libs.versions.minecraft.get()),
            "jdk_version" to libs.versions.jdk.get(),
        )

        inputs.properties(propertyMap)
        filesMatching("fabric.mod.json") {
            expand(propertyMap)
        }
    }

    jar {
        inputs.property("archivesName", archivesBaseName)
        val licenseName = "LICENSE_$archivesBaseName"

        from("LICENSE") {
            rename("LICENSE", licenseName)
        }
    }

    withType<JavaCompile>().configureEach {
        options.compilerArgs.addAll(
            listOf(
                "-Xlint:deprecation",
                "-Xlint:unchecked"
            )
        )
    }
}