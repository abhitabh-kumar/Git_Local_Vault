import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  id("java")
  id("org.jetbrains.kotlin.jvm") version "2.3.0"
  id("org.jetbrains.intellij.platform") version "2.18.1"
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

repositories {
  mavenCentral()
  intellijPlatform {
    defaultRepositories()
  }
}

dependencies {
  intellijPlatform {
    val platformType = providers.gradleProperty("platformType")
    val platformVersion = providers.gradleProperty("platformVersion")
    create(platformType, platformVersion)
    bundledPlugin("Git4Idea")
  }
  testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
  compilerOptions {
    jvmTarget.set(JvmTarget.JVM_21)
  }
}

java {
  sourceCompatibility = JavaVersion.VERSION_21
  targetCompatibility = JavaVersion.VERSION_21
}

intellijPlatform {
  pluginConfiguration {
    id = providers.gradleProperty("pluginGroup").get()
    name = providers.gradleProperty("pluginName").get()
    version = providers.gradleProperty("pluginVersion").get()
    ideaVersion {
      sinceBuild = providers.gradleProperty("pluginSinceBuild")
      untilBuild = providers.gradleProperty("pluginUntilBuild")
    }
  }
}

tasks {
  test {
    useJUnitPlatform()
  }
  withType<JavaCompile> {
    options.release.set(21)
  }
}
