package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import org.junit.Assert.assertEquals
import org.junit.Test

class DspInfoBodyParserTest {

    @Test
    fun `given paragraph bullet list and footer when parsing then blocks preserve the intended structure`() {
        val blocks = DspInfoBodyParser.parse(
            "Intro copy explaining the DSP.\n\n• First bullet\n• Second bullet\n• Third bullet\n\nClosing paragraph.",
        )

        assertEquals(
            listOf(
                DspInfoBodyBlock.Paragraph("Intro copy explaining the DSP."),
                DspInfoBodyBlock.BulletList(
                    items = listOf("First bullet", "Second bullet", "Third bullet"),
                ),
                DspInfoBodyBlock.Paragraph("Closing paragraph."),
            ),
            blocks,
        )
    }

    @Test
    fun `given windows line endings when parsing then line normalization still yields a bullet list`() {
        val blocks = DspInfoBodyParser.parse(
            "Lead paragraph.\r\n\r\n• Item one\r\n• Item two",
        )

        assertEquals(
            listOf(
                DspInfoBodyBlock.Paragraph("Lead paragraph."),
                DspInfoBodyBlock.BulletList(items = listOf("Item one", "Item two")),
            ),
            blocks,
        )
    }

    @Test
    fun actualLocalizedCopyHasTwoIntroParagraphsThreeStepsAndFooter() {
        val res = java.io.File("src/main/res")
        for (locale in listOf("values", "values-it")) {
            val xml = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(java.io.File(res, "$locale/strings.xml"))
            val strings = xml.getElementsByTagName("string")
            for (name in listOf("dialog_lossy_restorer_body", "dialog_hires_remaster_body")) {
                val body = (0 until strings.length).map { strings.item(it) }
                    .first { it.attributes.getNamedItem("name").nodeValue == name }
                    .textContent.replace("\\n", "\n")
                val blocks = DspInfoBodyParser.parse(body)
                assertEquals(4, blocks.size)
                assertEquals(true, blocks[0] is DspInfoBodyBlock.Paragraph)
                assertEquals(true, blocks[1] is DspInfoBodyBlock.Paragraph)
                assertEquals(3, (blocks[2] as DspInfoBodyBlock.BulletList).items.size)
                assertEquals(true, blocks[3] is DspInfoBodyBlock.Paragraph)
            }
        }
    }
}
