package com.example.data.search

import com.example.data.local.SearchIndexChunkEntity
import com.example.data.model.AcademicSubject
import com.example.data.model.ContentType
import com.example.data.model.ExtractionStatus
import kotlin.math.min

enum class MatchTier(val label: String, val baseWeight: Int) {
    EXACT_CODE("Exact Subject Code", 140),
    EXACT_PHRASE("Exact Phrase Match", 125),
    EXACT_WORD("Exact Word Match", 110),
    PARTIAL_WORD("Partial Match", 65),
    SYNONYM_VARIATION("Spelling / Synonym Match", 55),
    FUZZY_TYPO("Near Match", 40),
}

data class SearchFilters(
    val branchCode: String? = null,
    val curriculumCode: String? = null,
    val semester: Int? = null,
    val subjectCode: String? = null,
    val contentType: ContentType? = null,
)

data class SearchHit(
    val id: String,
    val contentId: String?,
    val subjectId: String?,
    val subjectCode: String,
    val branchCode: String,
    val curriculumCode: String,
    val semester: Int,
    val contentType: ContentType?,
    val title: String,
    val previewSnippet: String,
    val highlightedTerms: List<String>,
    val matchTier: MatchTier,
    val matchReason: String,
    val pageNumber: Int = 0, // >0 for PDF deep-link
    val timestampMs: Long = -1L, // >=0 for Video deep-link
    val score: Double = 0.0,
    val extraMatchCount: Int = 0,
)

object GlobalSearchEngine {

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "from", "that", "this", "into", "of", "in", "on", "to", "a", "an", "is", "are",
    )

    private val VARIATION_GROUPS = listOf(
        setOf("dbms", "database", "databases", "sql"),
        setOf("cybersecurity", "cyber security", "security", "network security"),
        setOf("nlp", "natural language processing"),
        setOf("ml", "machine learning"),
        setOf("dl", "deep learning", "neural networks"),
        setOf("os", "operating system", "operating systems"),
        setOf("ds", "dsa", "data structures"),
        setOf("iot", "internet of things"),
        setOf("java", "oop", "object oriented"),
        setOf("python", "py"),
        setOf("ai", "artificial intelligence"),
        setOf("cv", "computer vision"),
    )

    fun search(
        rawQuery: String,
        subjects: List<AcademicSubject>,
        chunks: List<SearchIndexChunkEntity>,
        filters: SearchFilters = SearchFilters(),
    ): List<SearchHit> {
        val query = rawQuery.trim()
        if (query.isEmpty()) return emptyList()

        val queryLower = query.lowercase()
        val queryTokens = tokenize(query).filterNot { it in STOP_WORDS && query.length > 3 }
        val effectiveTokens = if (queryTokens.isEmpty()) tokenize(query) else queryTokens
        if (effectiveTokens.isEmpty()) return emptyList()

        val hits = mutableListOf<SearchHit>()

        // 1. Search verified subjects (name, subject code)
        subjects.filter { subject ->
            (filters.branchCode == null || subject.branchCode.equals(filters.branchCode, true)) &&
                (filters.curriculumCode == null || subject.curriculumCode.equals(filters.curriculumCode, true)) &&
                (filters.semester == null || subject.semester == filters.semester) &&
                (filters.subjectCode == null || subject.code.equals(filters.subjectCode, true)) &&
                (filters.contentType == null)
        }.forEach { subject ->
            val codeLower = subject.code.lowercase()
            val nameLower = subject.name.lowercase()
            val nameTokens = tokenize(subject.name)

            val match = evaluateMatch(
                queryLower = queryLower,
                queryTokens = effectiveTokens,
                targetText = "${subject.code} ${subject.name}",
                targetLower = "$codeLower $nameLower",
                targetTokens = listOf(codeLower) + nameTokens,
                exactCode = codeLower,
            )

            if (match != null) {
                hits += SearchHit(
                    id = "subj_${subject.id}",
                    contentId = null,
                    subjectId = subject.id,
                    subjectCode = subject.code,
                    branchCode = subject.branchCode,
                    curriculumCode = subject.curriculumCode,
                    semester = subject.semester,
                    contentType = null,
                    title = "${subject.code} — ${subject.name}",
                    previewSnippet = "${subject.branchCode} • ${subject.curriculumCode} • Semester ${subject.semester}" +
                        if (subject.isPractical) " • Lab / Practical" else "",
                    highlightedTerms = match.matchedTerms,
                    matchTier = match.tier,
                    matchReason = "${match.tier.label} in Subject",
                    score = match.score + 15.0,
                )
            }
        }

        // 2. Search indexed PDF text, notes, metadata, and video transcripts
        val filteredChunks = chunks.filter { chunk ->
            (filters.branchCode == null || chunk.branchCode.equals(filters.branchCode, true)) &&
                (filters.curriculumCode == null || chunk.curriculumCode.equals(filters.curriculumCode, true)) &&
                (filters.semester == null || chunk.semester == filters.semester) &&
                (filters.subjectCode == null || chunk.subjectCode.equals(filters.subjectCode, true)) &&
                (filters.contentType == null || chunk.contentType.equals(filters.contentType.name, true))
        }

        // Group chunks by contentId so we can report extra matches inside the same PDF/video
        val groupedByContent = filteredChunks.groupBy { it.contentId }
        groupedByContent.forEach { (contentId, contentChunks) ->
            val chunkMatches = mutableListOf<Pair<SearchIndexChunkEntity, MatchEvaluation>>()
            contentChunks.forEach { chunk ->
                val fullText = listOf(chunk.title, chunk.unitTitle, chunk.topicTitle, chunk.text)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                val fullLower = fullText.lowercase()
                val targetTokens = tokenize(fullText)
                val eval = evaluateMatch(
                    queryLower = queryLower,
                    queryTokens = effectiveTokens,
                    targetText = fullText,
                    targetLower = fullLower,
                    targetTokens = targetTokens,
                    exactCode = chunk.subjectCode.lowercase(),
                )
                if (eval != null) {
                    chunkMatches += chunk to eval
                }
            }

            if (chunkMatches.isNotEmpty()) {
                val sortedChunks = chunkMatches.sortedByDescending { it.second.score }
                val best = sortedChunks.first()
                val bestChunk = best.first
                val bestEval = best.second
                val cType = ContentType.fromRaw(bestChunk.contentType)
                val extraCount = (sortedChunks.size - 1).coerceAtLeast(0)

                val reason = buildString {
                    append(bestEval.tier.label)
                    when {
                        bestChunk.isTranscript && bestChunk.timestampMs >= 0 ->
                            append(" in Video Transcript • ${formatTimestamp(bestChunk.timestampMs)}")
                        bestChunk.pageNumber > 0 ->
                            append(" in PDF • Page ${bestChunk.pageNumber}")
                        else -> append(" in ${cType.label}")
                    }
                    if (extraCount > 0) append(" (+$extraCount more matches)")
                }

                val snippetSource = if (bestChunk.text.isNotBlank()) bestChunk.text else bestChunk.title
                val preview = extractSnippet(snippetSource, bestEval.matchedTerms)

                hits += SearchHit(
                    id = "chunk_${contentId}_${bestChunk.pageNumber}_${bestChunk.timestampMs}",
                    contentId = contentId,
                    subjectId = null,
                    subjectCode = bestChunk.subjectCode,
                    branchCode = bestChunk.branchCode,
                    curriculumCode = bestChunk.curriculumCode,
                    semester = bestChunk.semester,
                    contentType = cType,
                    title = bestChunk.title,
                    previewSnippet = preview,
                    highlightedTerms = bestEval.matchedTerms,
                    matchTier = bestEval.tier,
                    matchReason = reason,
                    pageNumber = bestChunk.pageNumber,
                    timestampMs = bestChunk.timestampMs,
                    score = bestEval.score,
                    extraMatchCount = extraCount,
                )
            }
        }

        return hits.sortedWith(compareByDescending<SearchHit> { it.score }.thenBy { it.title })
    }

    private data class MatchEvaluation(
        val tier: MatchTier,
        val score: Double,
        val matchedTerms: List<String>,
    )

    private fun evaluateMatch(
        queryLower: String,
        queryTokens: List<String>,
        targetText: String,
        targetLower: String,
        targetTokens: List<String>,
        exactCode: String,
    ): MatchEvaluation? {
        if (queryLower == exactCode) {
            return MatchEvaluation(MatchTier.EXACT_CODE, 200.0, listOf(queryLower))
        }

        val matchedTerms = linkedSetOf<String>()
        var bestTier: MatchTier? = null
        var score = 0.0

        // Exact phrase match (for multi-word queries)
        if (queryTokens.size >= 2 && targetLower.contains(queryLower)) {
            bestTier = MatchTier.EXACT_PHRASE
            score += MatchTier.EXACT_PHRASE.baseWeight + 30.0
            matchedTerms += queryLower
        }

        var tokenHits = 0
        for (qToken in queryTokens) {
            when {
                targetTokens.any { it == qToken } -> {
                    tokenHits++
                    matchedTerms += qToken
                    score += MatchTier.EXACT_WORD.baseWeight
                    if (bestTier == null || bestTier.baseWeight < MatchTier.EXACT_WORD.baseWeight) {
                        bestTier = MatchTier.EXACT_WORD
                    }
                }
                targetTokens.any { it.contains(qToken) && qToken.length >= 2 } -> {
                    tokenHits++
                    matchedTerms += qToken
                    score += MatchTier.PARTIAL_WORD.baseWeight
                    if (bestTier == null || bestTier.baseWeight < MatchTier.PARTIAL_WORD.baseWeight) {
                        bestTier = MatchTier.PARTIAL_WORD
                    }
                }
                else -> {
                    // Check spelling variations & domain synonyms
                    val variationMatched = VARIATION_GROUPS.firstOrNull { group ->
                        group.any { it == qToken || it == queryLower } &&
                            group.any { alt -> targetLower.contains(alt) }
                    }
                    if (variationMatched != null) {
                        tokenHits++
                        val matchedAlt = variationMatched.firstOrNull { targetLower.contains(it) } ?: qToken
                        matchedTerms += matchedAlt
                        score += MatchTier.SYNONYM_VARIATION.baseWeight
                        if (bestTier == null || bestTier.baseWeight < MatchTier.SYNONYM_VARIATION.baseWeight) {
                            bestTier = MatchTier.SYNONYM_VARIATION
                        }
                    } else if (qToken.length >= 4) {
                        // Typo-tolerant fuzzy match
                        val maxDist = if (qToken.length >= 7) 2 else 1
                        val nearToken = targetTokens.firstOrNull { tToken ->
                            tToken.length >= 3 &&
                                kotlin.math.abs(tToken.length - qToken.length) <= maxDist &&
                                levenshtein(qToken, tToken) <= maxDist
                        }
                        if (nearToken != null) {
                            tokenHits++
                            matchedTerms += nearToken
                            score += MatchTier.FUZZY_TYPO.baseWeight
                            if (bestTier == null || bestTier.baseWeight < MatchTier.FUZZY_TYPO.baseWeight) {
                                bestTier = MatchTier.FUZZY_TYPO
                            }
                        }
                    }
                }
            }
        }

        if (tokenHits == 0 || bestTier == null) return null
        // Require majority of meaningful tokens to match for multi-word queries to avoid noise
        if (queryTokens.size >= 3 && tokenHits < (queryTokens.size + 1) / 2 && bestTier != MatchTier.EXACT_PHRASE) {
            return null
        }

        // Coverage bonus
        score += (tokenHits.toDouble() / queryTokens.size.toDouble()) * 25.0
        return MatchEvaluation(bestTier, score, matchedTerms.toList())
    }

    /**
     * Unicode-safe tokenizer supporting English & Telugu script (\u0C00..\u0C7F) without splitting combining vowel marks.
     */
    internal fun tokenize(text: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        for (ch in text) {
            val isTelugu = ch in '\u0C00'..'\u0C7F'
            val isWordChar = ch.isLetterOrDigit() || ch == '-' || isTelugu
            if (isWordChar) {
                current.append(ch.lowercaseChar())
            } else if (current.isNotEmpty()) {
                tokens += current.toString()
                current.clear()
            }
        }
        if (current.isNotEmpty()) tokens += current.toString()
        return tokens
    }

    private fun extractSnippet(source: String, terms: List<String>, maxLen: Int = 150): String {
        val clean = source.replace(Regex("\\s+"), " ").trim()
        if (clean.length <= maxLen) return clean
        val lower = clean.lowercase()
        val firstIdx = terms.mapNotNull { t ->
            val i = lower.indexOf(t.lowercase())
            if (i >= 0) i else null
        }.minOrNull() ?: 0
        val start = (firstIdx - 45).coerceAtLeast(0)
        val end = (start + maxLen).coerceAtMost(clean.length)
        return buildString {
            if (start > 0) append("…")
            append(clean.substring(start, end).trim())
            if (end < clean.length) append("…")
        }
    }

    internal fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    fun formatTimestamp(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60
        val secs = totalSec % 60
        return "%02d:%02d".format(mins, secs)
    }
}
