import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.pitest)
    jacoco
}

kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_17 } }
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

pitest {
    pitestVersion = "1.31.1"
    targetClasses = setOf("fr.tholeb.standby.core.*")
    threads = 2
    timestampedReports = false
}

dependencies { testImplementation(libs.junit) }
