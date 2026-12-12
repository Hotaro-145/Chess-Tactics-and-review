package com.chesspuzzles.trainer.ui.board

import com.chesspuzzles.trainer.data.PieceSetId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class SvgAssetsTest {

    @Test
    fun allPieceSetsHaveWellFormedSelfContainedSvgs() {
        val pieceCodes = listOf("wK", "wQ", "wR", "wB", "wN", "wP", "bK", "bQ", "bR", "bB", "bN", "bP")
        val assetsRoot = listOf(
            File("src/main/assets/pieces"),
            File("app/src/main/assets/pieces")
        ).firstOrNull { it.exists() }

        assertNotNull("Could not locate assets/pieces directory", assetsRoot)

        val factory = DocumentBuilderFactory.newInstance()
        val builder = factory.newDocumentBuilder()

        for (setId in PieceSetId.entries) {
            for (code in pieceCodes) {
                val svgFile = File(assetsRoot, "${setId.assetDir}/$code.svg")
                assertTrue("Missing SVG file: ${svgFile.path}", svgFile.exists())

                val rawText = svgFile.readText()
                assertFalse("Unexpected <filter> in ${svgFile.path}", "<filter" in rawText)
                assertFalse("Unexpected <style> in ${svgFile.path}", "<style" in rawText)

                val doc = builder.parse(svgFile)
                val root = doc.documentElement
                assertEquals("svg", root.tagName)
                assertTrue(
                    "Missing viewBox in ${svgFile.path}",
                    root.getAttribute("viewBox").isNotBlank() || root.getAttribute("width").isNotBlank()
                )
                assertTrue(
                    "No drawable paths in ${svgFile.path}",
                    doc.getElementsByTagName("path").length > 0
                )
            }
        }
    }
}
