package com.sanelink.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A reference to a local function (`onClick = ::save`) handed to a composable is memoized by
 * the Compose compiler without the values that function reads, so it keeps acting on the
 * screen as it was first drawn: Save on a built-in rule dropped the site swap typed since.
 * Handlers are written as lambdas (`onClick = { save() }`) instead.
 */
class NoLocalFunctionHandlersTest {

    @Test
    fun uiPassesLambdasNotLocalFunctionReferences() {
        val ui = File("src/main/java/com/sanelink/app/ui")
        assertTrue("UI sources not found from ${File(".").absolutePath}", ui.isDirectory)
        val reference = Regex("""\b\w+\s*=\s*::[a-z]\w*\s*[,)]?\s*$""")
        val offenders = ui.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { i, line ->
                    if (reference.containsMatchIn(line)) "${file.name}:${i + 1}: ${line.trim()}" else null
                }
            }
            .toList()
        assertTrue("Pass a lambda instead of a function reference:\n" + offenders.joinToString("\n"), offenders.isEmpty())
    }
}
