import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.fromTarget(libs.versions.java.bytecode.get())
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = libs.versions.java.bytecode.get().toInt()
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.dokka.gradle.plugin)
    implementation(libs.compose.compiler.gradle.plugin)
}
