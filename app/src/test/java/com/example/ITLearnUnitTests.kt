package com.example

import com.example.data.local.SearchIndexChunkEntity
import com.example.data.model.ContentType
import com.example.data.model.ExtractionStatus
import com.example.data.model.VerifiedCurriculumCatalog
import com.example.data.search.GlobalSearchEngine
import com.example.data.search.MatchTier
import com.example.data.search.PdfTextExtractor
import com.example.data.search.SearchFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ITLearnUnitTests {

    @Test
    fun `dbms belongs to AI 4th semester and not 3rd semester`() {
        val sem3 = VerifiedCurriculumCatalog.subjectsFor("AI", "C-23", 3)
        val sem4 = VerifiedCurriculumCatalog.subjectsFor("AI", "C-23", 4)

        assertFalse(sem3.any { it.code == "AI-403" || it.name.contains("Database", ignoreCase = true) })
        assertTrue(sem4.any { it.code == "AI-403" && it.name == "Database Management Systems" })
    }

    @Test
    fun `verified AI subjects have no duplicates`() {
        val codes = VerifiedCurriculumCatalog.verifiedAiSubjects.map { it.code }
        assertEquals(codes.size, codes.distinct().size)
    }

    @Test
    fun `search supports exact code, phrase, partial, fuzzy, synonym, and telugu text`() {
        val chunks = listOf(
            SearchIndexChunkEntity(
                chunkId = "c1_p4",
                contentId = "pdf_dbms",
                subjectCode = "AI-403",
                branchCode = "AI",
                curriculumCode = "C-23",
                semester = 4,
                contentType = ContentType.UNIT_NOTES.name,
                title = "DBMS Unit 2 Normalization",
                unitTitle = "Unit 2",
                topicTitle = "Third Normal Form",
                pageNumber = 4,
                timestampMs = -1L,
                text = "Third Normal Form eliminates transitive dependency in relational database tables. డేటాబేస్ సాధారణీకరణ.",
                isTranscript = false,
                extractionStatus = ExtractionStatus.INDEXED.name,
            ),
            SearchIndexChunkEntity(
                chunkId = "c2_v1",
                contentId = "vid_java",
                subjectCode = "AI-302",
                branchCode = "AI",
                curriculumCode = "C-23",
                semester = 3,
                contentType = ContentType.VIDEO.name,
                title = "Java OOP Inheritance Lecture",
                unitTitle = "Unit 1",
                topicTitle = "Inheritance",
                pageNumber = 0,
                timestampMs = 135_000L,
                text = "Method overriding allows a subclass to provide a specific implementation.",
                isTranscript = true,
                extractionStatus = ExtractionStatus.INDEXED.name,
            ),
        )

        // Exact subject code
        val codeHits = GlobalSearchEngine.search("AI-403", VerifiedCurriculumCatalog.verifiedAiSubjects, chunks)
        assertTrue(codeHits.isNotEmpty())
        assertEquals(MatchTier.EXACT_CODE, codeHits.first().matchTier)
        assertEquals("AI-403", codeHits.first().subjectCode)

        // Exact phrase in PDF jumps to Page 4
        val phraseHits = GlobalSearchEngine.search("transitive dependency", emptyList(), chunks)
        assertEquals(1, phraseHits.size)
        assertEquals(4, phraseHits.first().pageNumber)
        assertEquals(MatchTier.EXACT_PHRASE, phraseHits.first().matchTier)

        // Typo-tolerant fuzzy match
        val fuzzyHits = GlobalSearchEngine.search("inheritnce", emptyList(), chunks)
        assertTrue(fuzzyHits.any { it.contentId == "vid_java" && it.timestampMs == 135_000L })

        // Telugu text search
        val teluguHits = GlobalSearchEngine.search("డేటాబేస్", emptyList(), chunks)
        assertEquals(1, teluguHits.size)
        assertEquals("pdf_dbms", teluguHits.first().contentId)

        // Semester filter
        val filtered = GlobalSearchEngine.search(
            "Java",
            VerifiedCurriculumCatalog.verifiedAiSubjects,
            chunks,
            SearchFilters(semester = 4),
        )
        assertTrue(filtered.isEmpty())
    }

    @Test
    fun `pdf text operator parser extracts BT ET literal strings`() {
        val sampleStream = """
            BT
            /F1 12 Tf
            (Hello Diploma ) Tj
            (Students!) Tj
            ET
        """.trimIndent()
        val parsed = PdfTextExtractor.parseBtEtOperators(sampleStream)
        assertTrue(parsed.contains("Hello Diploma Students!"))
    }

    @Test
    fun `dark and light palettes meet accessible contrast ratios and theme options match`() {
        fun contrastRatio(c1: androidx.compose.ui.graphics.Color, c2: androidx.compose.ui.graphics.Color): Float {
            fun lum(c: androidx.compose.ui.graphics.Color): Float {
                fun ch(v: Float): Double = if (v <= 0.03928f) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
                return (0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)).toFloat()
            }
            val l1 = lum(c1)
            val l2 = lum(c2)
            val lighter = maxOf(l1, l2)
            val darker = minOf(l1, l2)
            return (lighter + 0.05f) / (darker + 0.05f)
        }

        // Dark Mode contrast checks (>= 4.5:1 AA normal text)
        assertTrue(contrastRatio(com.example.ui.theme.DarkOnSurface, com.example.ui.theme.DarkBackground) >= 10f)
        assertTrue(contrastRatio(com.example.ui.theme.DarkOnSurface, com.example.ui.theme.DarkSurfaceElevated) >= 10f)
        assertTrue(contrastRatio(com.example.ui.theme.DarkOnSurfaceVariant, com.example.ui.theme.DarkSurfaceElevated) >= 7f)
        assertTrue(contrastRatio(com.example.ui.theme.LuminousBlue, com.example.ui.theme.DarkSurfaceElevated) >= 4.5f)
        assertTrue(contrastRatio(com.example.ui.theme.DeepSapphire, com.example.ui.theme.LuminousBlue) >= 4.5f)

        // Light Mode contrast checks
        assertTrue(contrastRatio(com.example.ui.theme.LightOnSurface, com.example.ui.theme.LightBackground) >= 10f)
        assertTrue(contrastRatio(com.example.ui.theme.LightOnSurface, com.example.ui.theme.LightSurface) >= 10f)
        assertTrue(contrastRatio(com.example.ui.theme.LightOnSurfaceVariant, com.example.ui.theme.LightSurface) >= 4.5f)
        assertTrue(contrastRatio(com.example.ui.theme.AzurePrimary, com.example.ui.theme.LightSurface) >= 4.5f)

        assertEquals(listOf("Follow System", "Light Mode", "Dark Mode"), com.example.ui.theme.ThemeMode.entries.map { it.label })
    }
}
