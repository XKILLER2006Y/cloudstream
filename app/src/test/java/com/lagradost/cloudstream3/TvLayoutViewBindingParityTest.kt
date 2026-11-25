package com.lagradost.cloudstream3

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class TvLayoutViewBindingParityTest {

    private fun extractIdsAndTags(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("*")
        val result = mutableMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i)
            val idAttr = el.attributes?.getNamedItemNS("http://schemas.android.com/apk/res/android", "id")
            if (idAttr != null) {
                val idName = idAttr.nodeValue.substringAfter("/")
                result[idName] = el.nodeName
            }
        }
        return result
    }

    private fun layoutDir(): File {
        val direct = File("src/main/res/layout")
        if (direct.exists()) return direct
        return File("app/src/main/res/layout")
    }

    @Test
    fun `TV layouts using shared ViewBinding contain every required phone view ID with matching type`() {
        val dir = layoutDir()
        assertTrue("Layout directory missing: ${dir.absolutePath}", dir.exists())

        val pairs = listOf(
            "activity_main.xml" to "activity_main_tv.xml",
            "fragment_home.xml" to "fragment_home_tv.xml",
            "fragment_library.xml" to "fragment_library_tv.xml",
            "fragment_search.xml" to "fragment_search_tv.xml",
            "fragment_player.xml" to "fragment_player_tv.xml",
            "player_custom_layout.xml" to "player_custom_layout_tv.xml",
        )

        val failures = mutableListOf<String>()
        for ((phoneName, tvName) in pairs) {
            val phoneIds = extractIdsAndTags(File(dir, phoneName))
            val tvIds = extractIdsAndTags(File(dir, tvName))

            for ((id, phoneTag) in phoneIds) {
                val tvTag = tvIds[id]
                if (tvTag == null) {
                    failures.add("$tvName missing required ID '$id' ($phoneTag) from $phoneName")
                } else if (tvTag != phoneTag) {
                    failures.add("$tvName type mismatch for '$id': expected $phoneTag, got $tvTag")
                }
            }
        }

        assertTrue(
            "TV layout ViewBinding parity failures:\n${failures.joinToString("\n")}",
            failures.isEmpty()
        )
    }
}
