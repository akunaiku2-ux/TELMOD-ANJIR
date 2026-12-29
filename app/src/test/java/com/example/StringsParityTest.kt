/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example

/**
 * Penjaga ketat biar key string di values/strings.xml dan values-in/strings.xml selalu kembar identik, nggak ada yang ketinggalan satu pun.
 */

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringsParityTest {
    @Test
    fun `english and indonesian string resources have exact key parity`() {
        val enKeys = readStringKeys(File("src/main/res/values/strings.xml"))
        val idKeys = readStringKeys(File("src/main/res/values-in/strings.xml"))
        assertEquals("Missing keys in values-in/strings.xml", emptySet<String>(), enKeys - idKeys)
        assertEquals("Extra keys in values-in/strings.xml", emptySet<String>(), idKeys - enKeys)
    }

    private fun readStringKeys(file: File): Set<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val set = LinkedHashSet<String>()
        for (i in 0 until nodes.length) {
            val name = nodes.item(i).attributes.getNamedItem("name")?.nodeValue
            if (name != null) set.add(name)
        }
        return set
    }
}
