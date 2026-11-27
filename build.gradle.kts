plugins {
    java
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "org.flowdigger"
version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    intellijPlatform {
        intellijIdea("2024.3.6")
        testFramework(org.jetbrains.intellij.platform.gradle.TestFrameworkType.Platform)
    }
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

tasks.named<Zip>("buildPlugin") {
    archiveFileName = "xir-flowdigger.zip"
}

tasks.test {
    dependsOn(tasks.named("buildPlugin"))
    systemProperty("xir.plugin.archive", layout.buildDirectory.file("distributions/xir-flowdigger.zip").get().asFile)
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "243"
            untilBuild = provider { null }
        }
    }
    pluginVerification {
        ides {
            current()
            latest()
        }
    }
}
