package com.homelab.household.architecture

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Google's androidx libraries and JetBrains' multiplatform copies of them never share a version key.
 *
 * The two families carry the same version numbers but release on their own schedules: Google can
 * publish a patch that JetBrains never does. With one shared key, Renovate sees Google's new version
 * and moves the key, and Gradle then can't find the JetBrains libraries at that version — which is
 * how [PR #53](https://github.com/Anwera64/household-hub-app/pull/53) broke the Android and iOS
 * builds with lifecycle 2.11.1. Separate keys let Renovate bump each family on its own.
 */
class VersionCatalogTest {
    private val clientRootDir =
        File(System.getProperty("user.dir")).let { dir ->
            if (dir.name == "shared") dir.parentFile else dir
        }

    private val versionCatalog = File(clientRootDir, "gradle/libs.versions.toml")

    private val libraryLine =
        Regex("""^\s*[\w.-]+\s*=\s*\{.*\bmodule\s*=\s*"([^":]+):([^"]+)".*\bversion\.ref\s*=\s*"([^"]+)".*}""")

    @Test
    fun `GIVEN the version catalog WHEN Renovate moves a Google androidx version THEN no JetBrains library shares that key`() {
        val libraries =
            versionCatalog
                .readLines()
                .dropWhile { it.trim() != "[libraries]" }
                .drop(1)
                .takeWhile { !it.trim().startsWith("[") }
                .mapNotNull { libraryLine.find(it)?.destructured }
                .map { (group, name, versionRef) -> CatalogLibrary("$group:$name", group, versionRef) }

        assertTrue(libraries.isNotEmpty(), "Expected to read libraries from ${versionCatalog.path}")

        val googleKeys = libraries.filter { it.group.startsWith("androidx.") }.map { it.versionRef }.toSet()
        val jetbrainsKeys =
            libraries.filter { it.group.startsWith("org.jetbrains.androidx.") }.map { it.versionRef }.toSet()
        val shared = googleKeys intersect jetbrainsKeys

        assertTrue(
            shared.isEmpty(),
            "Google's and JetBrains' androidx libraries release on their own schedules, so each family " +
                "needs its own version key. These keys are shared:\n" +
                shared.joinToString("\n") { key ->
                    "  $key: " + libraries.filter { it.versionRef == key }.joinToString(", ") { it.module }
                },
        )
    }

    private data class CatalogLibrary(
        val module: String,
        val group: String,
        val versionRef: String,
    )
}
