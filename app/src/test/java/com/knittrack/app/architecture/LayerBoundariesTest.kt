package com.knittrack.app.architecture

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Границы слоёв: зависимости направлены внутрь, к Domain и Core.
 *
 * Упал — значит, коду нужен порт в `domain/repository` или место во внешнем слое.
 */
class LayerBoundariesTest {

    private val sources = File("src/main/java/com/knittrack/app")

    /** Чего слой знать не должен: начала импортов. */
    private val forbidden = mapOf(
        "core" to layers("domain", "data", "presentation", "platform"),
        "domain" to layers("data", "presentation", "platform") + listOf("android.", "androidx.", "com.google."),
        "data" to layers("presentation", "platform"),
        "platform" to layers("data", "presentation"),
        "presentation" to layers("data") + "androidx.room."
    )

    private fun layers(vararg names: String) = names.map { "com.knittrack.app.$it." }

    /** Ни один файл не импортирует запретное для своего слоя. */
    @Test
    fun dependenciesPointInwards() {
        val violations = forbidden.flatMap { (layer, prefixes) ->
            val files = File(sources, layer).walk().filter { it.extension == "kt" }.toList()
            check(files.isNotEmpty()) { "Слой $layer не найден в ${sources.absolutePath}" }
            files.flatMap { file ->
                file.readLines()
                    .filter { line -> prefixes.any { line.startsWith("import $it") } }
                    .map { "${file.name}: $it" }
            }
        }

        assertEquals(emptyList<String>(), violations)
    }
}
