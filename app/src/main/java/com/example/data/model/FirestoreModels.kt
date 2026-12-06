package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class StudyRoom(
    @DocumentId val id: String = "",
    val title: String = "",
    val branchCode: String = "AI",
    val curriculumCode: String = "C-23",
    val semester: Int = 3,
    val subjectCode: String = "",
    val description: String = "",
    val createdBy: String = "",
    val memberCount: Int = 1,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class StudyMessageType(val label: String) {
    DISCUSSION("Discussion"),
    QUESTION("Study Question"),
    ANNOUNCEMENT("Announcement");

    companion object {
        fun fromRaw(raw: String?): StudyMessageType =
            entries.firstOrNull { it.name == raw } ?: DISCUSSION
    }
}

@Keep
@IgnoreExtraProperties
data class StudyMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val branchCode: String = "AI",
    val messageType: String = StudyMessageType.DISCUSSION.name,
    val body: String = "",
    val flagged: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ContentReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val roomId: String = "",
    val messageId: String = "",
    val targetUserId: String = "",
    val reason: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockedUserId: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val branchCode: String = "AI",
    val curriculumCode: String = "C-23",
    val authorId: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
