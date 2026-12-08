package com.placerambo.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every text exists in French, English, Arabic and Somali, with the same placeholders. */
class StringResourcesTest {
    private val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.exists() }

    private fun strings(dir: String): Map<String, String> {
        val out = mutableMapOf<String, String>()
        File(res, dir).listFiles { f -> f.name.startsWith("strings") && f.extension == "xml" }!!.forEach { file ->
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("string")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as org.w3c.dom.Element
                if (el.getAttribute("translatable") == "false") continue
                out[el.getAttribute("name")] = el.textContent
            }
        }
        return out
    }

    private fun placeholders(s: String) = Regex("%\\d\\$[sd]").findAll(s).map { it.value }.sorted().toList()

    @Test
    fun allLanguagesHaveTheSameKeysAndPlaceholders() {
        val fr = strings("values")
        assertTrue("French strings missing", fr.size > 250)
        for (dir in listOf("values-en", "values-ar", "values-so")) {
            val other = strings(dir)
            assertEquals("keys differ in $dir", fr.keys, other.keys)
            fr.forEach { (k, v) -> assertEquals("placeholders of $k in $dir", placeholders(v), placeholders(other.getValue(k))) }
        }
    }

    @Test
    fun copiesWebsiteWording() {
        assertEquals("FDJ", strings("values")["currency"])
        assertEquals("DJF", strings("values-en")["currency"])
        assertEquals("Publier sans compte", strings("values")["postAsGuest"])
        assertEquals("Djibouti-Ville", strings("values")["city_djibouti"])
    }
}
