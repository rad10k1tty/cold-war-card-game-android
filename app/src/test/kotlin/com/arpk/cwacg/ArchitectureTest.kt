package com.arpk.cwacg

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Replaces the former Gradle module boundary: the pure layers (core.model, core.domain, engine) must not
 * depend on Android, Compose, Room, DataStore, Hilt or on the UI/data packages of the app.
 */
class ArchitectureTest {
    private val root = File(System.getProperty("cwacg.catalogDir")).resolve("../../kotlin/com/arpk/cwacg").canonicalFile
    private val pureDirs = listOf("core/model", "core/domain", "engine")
    private val forbidden = listOf(
        "import android.", "import androidx.", "import dagger.", "import com.google.",
        "import com.arpk.cwacg.core.data", "import com.arpk.cwacg.core.designsystem", "import com.arpk.cwacg.feature",
        "import com.arpk.cwacg.navigation",
    )

    @Test
    fun pureLayersHaveNoAndroidOrUiDependencies() {
        val files = pureDirs.flatMap { root.resolve(it).walkTopDown().filter { f -> f.extension == "kt" }.toList() }
        assertTrue("source files not found under $root", files.size >= 10)
        val violations = files.flatMap { f ->
            f.readLines().filter { line -> forbidden.any { line.trim().startsWith(it) } }.map { "${f.name}: ${it.trim()}" }
        }
        assertTrue("Forbidden imports in pure layers:\n" + violations.joinToString("\n"), violations.isEmpty())
    }
}
