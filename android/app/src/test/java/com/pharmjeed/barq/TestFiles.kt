package com.pharmjeed.barq

import com.pharmjeed.barq.content.Content
import com.pharmjeed.barq.content.ContentLoader
import java.io.File

/** Locates the shared `content/` (and `tools/`) folders from the unit-test working directory (android/app). */
object TestFiles {
    private fun find(names: List<String>, marker: String): File? =
        names.map { File(it) }.firstOrNull { File(it, marker).isFile }

    fun contentDir(): File =
        find(listOf("../../content", "../content", "content"), "index.json")
            ?: throw AssertionError("content/index.json not found from ${File(".").absolutePath}")

    fun toolsDir(): File? = find(listOf("../../tools", "../tools", "tools"), "step_examples.json")

    fun read(path: String): String? {
        val f = File(contentDir(), path)
        return if (f.isFile) f.readText(Charsets.UTF_8) else null
    }

    fun content(): Content = ContentLoader.load { path -> read(path) }

    /** Two-digit id part without any locale formatting (01 … 14). */
    fun two(n: Int): String = n.toString().padStart(2, '0')
}
