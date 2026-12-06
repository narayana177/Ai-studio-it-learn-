package com.example.data.model

enum class CurriculumCode(val code: String, val displayName: String, val subtitle: String) {
    C23("C-23", "C-23 Curriculum", "SBTET AP C-23 Scheme • Semester 1–6"),
    C26("C-26", "C-26 Curriculum", "Updated C-26 Scheme • Semester 1–6");

    companion object {
        fun fromCode(raw: String?): CurriculumCode? = entries.firstOrNull { it.code.equals(raw, ignoreCase = true) }
    }
}

data class DiplomaBranch(
    val code: String,
    val name: String,
    val shortDescription: String,
    val isActive: Boolean = true,
)

enum class ContentType(val label: String, val category: String) {
    OFFICIAL_SYLLABUS("Official Syllabus PDF", "Syllabus"),
    SUBJECT_NOTES("Subject Notes", "Notes"),
    UNIT_NOTES("Unit-wise Notes", "Notes"),
    TOPIC_NOTES("Topic-wise Notes", "Notes"),
    IMPORTANT_QUESTIONS("Important Questions", "Exams"),
    MID_1_PAPER("Mid-1 Paper", "Exams"),
    MID_2_PAPER("Mid-2 Paper", "Exams"),
    REGULAR_EXAM_PAPER("Regular Exam Paper", "Exams"),
    SUPPLY_EXAM_PAPER("Supply Exam Paper", "Exams"),
    PREVIOUS_EXAM_PAPER("Previous Exam Paper", "Exams"),
    PRACTICAL_MATERIAL("Practical Material", "Labs"),
    LAB_MANUAL("Lab Manual", "Labs"),
    IMAGE("Study Image", "Media"),
    VIDEO("Educational Video", "Media");

    val isPdf: Boolean
        get() = this != VIDEO && this != IMAGE

    companion object {
        fun fromRaw(raw: String?): ContentType =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
            } ?: SUBJECT_NOTES
    }
}

data class AcademicSubject(
    val id: String,
    val branchCode: String,
    val curriculumCode: String,
    val semester: Int,
    val code: String,
    val name: String,
    val isPractical: Boolean = false,
    val isVerifiedOfficial: Boolean = true,
)

data class AcademicUnit(
    val id: String,
    val subjectId: String,
    val unitNumber: Int,
    val title: String,
    val topics: List<String> = emptyList(),
)

data class LearningMaterial(
    val id: String,
    val branchCode: String,
    val curriculumCode: String,
    val semester: Int,
    val subjectId: String,
    val subjectCode: String,
    val unitTitle: String = "",
    val topicTitle: String = "",
    val title: String,
    val description: String = "",
    val contentType: ContentType,
    val examType: String? = null,
    val academicYear: String? = null,
    val remoteUrl: String? = null,
    val storagePath: String? = null,
    val fileName: String = "",
    val mimeType: String = "application/pdf",
    val isPublished: Boolean = true,
    val transcriptSegments: List<TranscriptSegment> = emptyList(),
    val transcriptStatus: TranscriptStatus = TranscriptStatus.UNAVAILABLE,
)

data class TranscriptSegment(
    val timestampMs: Long,
    val timestampLabel: String,
    val text: String,
)

enum class TranscriptStatus(val label: String) {
    AVAILABLE("Transcript Indexed"),
    UNAVAILABLE("Transcript Unavailable"),
    PROCESSING("Indexing Pending"),
}

enum class ExtractionStatus(val label: String) {
    INDEXED("Text Indexed"),
    SCANNED_UNAVAILABLE("Scanned PDF — OCR Unavailable"),
    NOT_APPLICABLE("Metadata Only"),
    PENDING("Pending Indexing"),
}

object VerifiedCurriculumCatalog {
    val officialBranches: List<DiplomaBranch> = listOf(
        DiplomaBranch("AI", "Artificial Intelligence & ML", "Diploma in AI & Machine Learning"),
        DiplomaBranch("CME", "Computer Engineering", "Diploma in Computer Engineering"),
        DiplomaBranch("ECE", "Electronics & Communication", "Diploma in ECE"),
        DiplomaBranch("EEE", "Electrical & Electronics", "Diploma in EEE"),
        DiplomaBranch("MECH", "Mechanical Engineering", "Diploma in Mechanical Engineering"),
        DiplomaBranch("CIVIL", "Civil Engineering", "Diploma in Civil Engineering"),
    )

    // Verified official AI branch subjects from SBTET Diploma curriculum specification.
    // Note: DBMS (AI-403) strictly belongs to 4th Semester, NOT 3rd Semester.
    val verifiedAiSubjects: List<AcademicSubject> = listOf(
        // 3rd Semester
        AcademicSubject("ai_c23_s3_301", "AI", "C-23", 3, "AI-301", "Mathematics-II"),
        AcademicSubject("ai_c23_s3_302", "AI", "C-23", 3, "AI-302", "Java Programming"),
        AcademicSubject("ai_c23_s3_303", "AI", "C-23", 3, "AI-303", "Operating Systems"),
        AcademicSubject("ai_c23_s3_304", "AI", "C-23", 3, "AI-304", "Data Structures through C"),
        AcademicSubject("ai_c23_s3_305", "AI", "C-23", 3, "AI-305", "Artificial Intelligence"),
        AcademicSubject("ai_c23_s3_306", "AI", "C-23", 3, "AI-306", "Java Programming Lab", isPractical = true),
        AcademicSubject("ai_c23_s3_307", "AI", "C-23", 3, "AI-307", "Data Structures through C Lab", isPractical = true),
        AcademicSubject("ai_c23_s3_308", "AI", "C-23", 3, "AI-308", "Computer Networking and Cyber Security"),
        AcademicSubject("ai_c23_s3_309", "AI", "C-23", 3, "AI-309", "AI Lab using PROLOG", isPractical = true),

        // 4th Semester
        AcademicSubject("ai_c23_s4_401", "AI", "C-23", 4, "AI-401", "Software Engineering"),
        AcademicSubject("ai_c23_s4_402", "AI", "C-23", 4, "AI-402", "Web Technologies"),
        AcademicSubject("ai_c23_s4_403", "AI", "C-23", 4, "AI-403", "Database Management Systems"),
        AcademicSubject("ai_c23_s4_404", "AI", "C-23", 4, "AI-404", "Python Programming"),
        AcademicSubject("ai_c23_s4_405", "AI", "C-23", 4, "AI-405", "Internet of Things"),
        AcademicSubject("ai_c23_s4_406", "AI", "C-23", 4, "AI-406", "Web Technologies Lab", isPractical = true),
        AcademicSubject("ai_c23_s4_407", "AI", "C-23", 4, "AI-407", "DBMS Lab", isPractical = true),
        AcademicSubject("ai_c23_s4_408", "AI", "C-23", 4, "AI-408", "Communication Skills"),
        AcademicSubject("ai_c23_s4_409", "AI", "C-23", 4, "AI-409", "Python Programming Lab", isPractical = true),

        // 5th Semester
        AcademicSubject("ai_c23_s5_501", "AI", "C-23", 5, "AI-501", "Industrial Management and Entrepreneurship"),
        AcademicSubject("ai_c23_s5_502", "AI", "C-23", 5, "AI-502", "Computer Vision"),
        AcademicSubject("ai_c23_s5_503", "AI", "C-23", 5, "AI-503", "Natural Language Processing"),
        AcademicSubject("ai_c23_s5_504", "AI", "C-23", 5, "AI-504", "Artificial Neural Networks and Deep Learning"),
        AcademicSubject("ai_c23_s5_505", "AI", "C-23", 5, "AI-505", "Introduction to Machine Learning"),
        AcademicSubject("ai_c23_s5_506", "AI", "C-23", 5, "AI-506", "NLP using Python Lab", isPractical = true),
        AcademicSubject("ai_c23_s5_507", "AI", "C-23", 5, "AI-507", "Machine Learning Lab", isPractical = true),
        AcademicSubject("ai_c23_s5_508", "AI", "C-23", 5, "AI-508", "Life Skills"),
        AcademicSubject("ai_c23_s5_509", "AI", "C-23", 5, "AI-509", "Project Work", isPractical = true),

        // 6th Semester
        AcademicSubject("ai_c23_s6_601", "AI", "C-23", 6, "AI-601", "Industrial Training", isPractical = true),
    )

    fun subjectsFor(branchCode: String, curriculumCode: String, semester: Int): List<AcademicSubject> {
        if (branchCode.equals("AI", ignoreCase = true) && curriculumCode.equals("C-23", ignoreCase = true)) {
            return verifiedAiSubjects.filter { it.semester == semester }
        }
        return emptyList()
    }
}
