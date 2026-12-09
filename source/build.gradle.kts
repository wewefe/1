// Top-level build file where you can add configuration options common to all sub-projects/modules.
apply(from = rootProject.file("dependencies.gradle"))


plugins {
    id("com.android.application") version "8.13.0" apply false
    id("org.jetbrains.kotlin.android") version "2.0.0" apply false
    id("com.google.dagger.hilt.android") version "2.55" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.0" apply false
//    id("androidx.room.gradle.plugin") version "2.6.1" apply false
}

tasks.register("clean", Delete::class) {
    delete(layout.buildDirectory)
}
