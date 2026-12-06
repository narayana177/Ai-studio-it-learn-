package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.DownloadStatus
import com.example.data.local.DownloadedMaterialDao
import com.example.data.local.DownloadedMaterialEntity
import com.example.data.local.ITLearnDatabase
import com.example.data.local.NotificationDao
import com.example.data.local.NotificationItemEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.SearchIndexChunkEntity
import com.example.data.local.SearchIndexDao
import com.example.data.model.AcademicSubject
import com.example.data.model.AcademicUnit
import com.example.data.model.ContentType
import com.example.data.model.DiplomaBranch
import com.example.data.model.ExtractionStatus
import com.example.data.model.LearningMaterial
import com.example.data.model.VerifiedCurriculumCatalog
import com.example.data.remote.SupabaseClientFactory
import com.example.data.search.PdfTextExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

sealed interface CloudSyncState {
    data object Idle : CloudSyncState
    data object Syncing : CloudSyncState
    data class Ready(val message: String, val cloudMaterialCount: Int) : CloudSyncState
    data class NotConfigured(val message: String) : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

class AcademicRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val db = ITLearnDatabase.getInstance(appContext)
    private val downloadDao: DownloadedMaterialDao = db.downloadedMaterialDao()
    private val searchIndexDao: SearchIndexDao = db.searchIndexDao()
    private val notificationDao: NotificationDao = db.notificationDao()
    private val prefsManager = PreferencesManager(appContext)

    private val _cloudBranches = MutableStateFlow<List<DiplomaBranch>>(VerifiedCurriculumCatalog.officialBranches)
    val branches: StateFlow<List<DiplomaBranch>> = _cloudBranches.asStateFlow()

    private val _cloudSubjects = MutableStateFlow<List<AcademicSubject>>(VerifiedCurriculumCatalog.verifiedAiSubjects)
    val allSubjects: StateFlow<List<AcademicSubject>> = _cloudSubjects.asStateFlow()

    private val _cloudUnits = MutableStateFlow<List<AcademicUnit>>(emptyList())
    val allUnits: StateFlow<List<AcademicUnit>> = _cloudUnits.asStateFlow()

    private val _cloudMaterials = MutableStateFlow<List<LearningMaterial>>(emptyList())
    val cloudMaterials: StateFlow<List<LearningMaterial>> = _cloudMaterials.asStateFlow()

    private val _syncState = MutableStateFlow<CloudSyncState>(CloudSyncState.Idle)
    val syncState: StateFlow<CloudSyncState> = _syncState.asStateFlow()

    val downloads: Flow<List<DownloadedMaterialEntity>> = downloadDao.observeAll()
    val searchChunks: Flow<List<SearchIndexChunkEntity>> = searchIndexDao.observeAllChunks()
    val notifications: Flow<List<NotificationItemEntity>> = notificationDao.observeAll()

    private fun downloadsDir(): File = File(appContext.filesDir, "downloads").apply { mkdirs() }

    suspend fun syncFromSupabase() = withContext(Dispatchers.IO) {
        val prefs = prefsManager.preferences.first()
        val anonKey = prefs.supabaseAnonKey.trim()
        if (anonKey.isBlank()) {
            _syncState.value = CloudSyncState.NotConfigured(
                "Supabase anon key not configured. Using verified offline curriculum catalog."
            )
            return@withContext
        }

        _syncState.value = CloudSyncState.Syncing
        try {
            val api = SupabaseClientFactory.create(prefs.supabaseUrl)
            val bearer = "Bearer $anonKey"
            val remoteBranches = api.getActiveBranches(anonKey, bearer)
                .mapNotNull { dto ->
                    val code = dto.code?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val name = dto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    DiplomaBranch(code, name, dto.description.orEmpty(), dto.isActive ?: true)
                }
            if (remoteBranches.isNotEmpty()) {
                _cloudBranches.value = remoteBranches
            }

            val remoteSubjects = api.getSubjects(anonKey, bearer).mapNotNull { dto ->
                val id = dto.id ?: return@mapNotNull null
                val code = dto.code ?: return@mapNotNull null
                val name = dto.name ?: return@mapNotNull null
                AcademicSubject(
                    id = id,
                    branchCode = dto.branchCode ?: "AI",
                    curriculumCode = dto.curriculumCode ?: "C-23",
                    semester = dto.semester ?: 3,
                    code = code,
                    name = name,
                    isPractical = dto.isPractical ?: false,
                    isVerifiedOfficial = true,
                )
            }
            val mergedSubjects = (VerifiedCurriculumCatalog.verifiedAiSubjects + remoteSubjects)
                .distinctBy { "${it.branchCode}_${it.curriculumCode}_${it.semester}_${it.code}" }
            _cloudSubjects.value = mergedSubjects

            val remoteUnits = api.getUnits(anonKey, bearer).mapNotNull { dto ->
                val id = dto.id ?: return@mapNotNull null
                val subjectId = dto.subjectId ?: return@mapNotNull null
                AcademicUnit(
                    id = id,
                    subjectId = subjectId,
                    unitNumber = dto.unitNumber ?: 1,
                    title = dto.title ?: "Unit ${dto.unitNumber ?: 1}",
                )
            }
            _cloudUnits.value = remoteUnits

            val remoteContent = api.getPublishedLearningContent(anonKey, bearer).mapNotNull { dto ->
                val id = dto.id ?: return@mapNotNull null
                val title = dto.title ?: return@mapNotNull null
                LearningMaterial(
                    id = id,
                    branchCode = dto.branchCode ?: "AI",
                    curriculumCode = dto.curriculumCode ?: "C-23",
                    semester = dto.semester ?: 3,
                    subjectId = dto.subjectId.orEmpty(),
                    subjectCode = dto.subjectCode.orEmpty(),
                    unitTitle = dto.unitTitle.orEmpty(),
                    topicTitle = dto.topicTitle.orEmpty(),
                    title = title,
                    description = dto.description.orEmpty(),
                    contentType = ContentType.fromRaw(dto.contentType),
                    examType = dto.examType,
                    academicYear = dto.academicYear,
                    remoteUrl = dto.signedUrl,
                    storagePath = dto.storagePath,
                    fileName = dto.fileName.orEmpty(),
                    mimeType = dto.mimeType ?: "application/pdf",
                    isPublished = dto.isPublished ?: false,
                )
            }
            _cloudMaterials.value = remoteContent

            // Index cloud metadata for global search
            val metaChunks = remoteContent.map { mat ->
                SearchIndexChunkEntity(
                    chunkId = "meta_${mat.id}",
                    contentId = mat.id,
                    subjectCode = mat.subjectCode,
                    branchCode = mat.branchCode,
                    curriculumCode = mat.curriculumCode,
                    semester = mat.semester,
                    contentType = mat.contentType.name,
                    title = mat.title,
                    unitTitle = mat.unitTitle,
                    topicTitle = mat.topicTitle,
                    pageNumber = 0,
                    timestampMs = -1L,
                    text = listOf(mat.description, mat.fileName, mat.examType.orEmpty(), mat.academicYear.orEmpty())
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    isTranscript = false,
                    extractionStatus = ExtractionStatus.NOT_APPLICABLE.name,
                )
            }
            searchIndexDao.insertChunks(metaChunks)

            _syncState.value = CloudSyncState.Ready(
                message = "Synced ${remoteContent.size} published materials from Supabase.",
                cloudMaterialCount = remoteContent.size,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _syncState.value = CloudSyncState.Error(e.localizedMessage ?: "Cloud sync failed.")
        }
    }

    suspend fun downloadMaterial(material: LearningMaterial): Result<DownloadedMaterialEntity> =
        withContext(Dispatchers.IO) {
            val url = material.remoteUrl
            if (url.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException("No downloadable URL available for this material."))
            }
            val safeName = (material.fileName.ifBlank { "${material.id}.pdf" })
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val destFile = File(downloadsDir(), "${material.id}_$safeName")

            downloadDao.upsert(
                DownloadedMaterialEntity(
                    contentId = material.id,
                    title = material.title,
                    subjectCode = material.subjectCode,
                    branchCode = material.branchCode,
                    curriculumCode = material.curriculumCode,
                    semester = material.semester,
                    contentType = material.contentType.name,
                    localFilePath = destFile.absolutePath,
                    sourceUrl = url,
                    fileSizeBytes = 0L,
                    downloadedBytes = 0L,
                    status = DownloadStatus.DOWNLOADING.name,
                    extractionStatus = ExtractionStatus.PENDING.name,
                    pageCount = 0,
                )
            )

            try {
                val existingBytes = if (destFile.exists()) destFile.length() else 0L
                val requestBuilder = Request.Builder().url(url)
                if (existingBytes > 0L) {
                    requestBuilder.addHeader("Range", "bytes=$existingBytes-")
                }
                val response = SupabaseClientFactory.okHttpClient.newCall(requestBuilder.build()).execute()
                if (!response.isSuccessful && response.code != 206) {
                    throw IllegalStateException("Download failed with HTTP ${response.code}")
                }
                val body = response.body ?: throw IllegalStateException("Empty download response.")
                val append = response.code == 206 && existingBytes > 0L
                val totalBytes = if (append) existingBytes + body.contentLength() else body.contentLength()
                var written = if (append) existingBytes else 0L

                body.byteStream().use { input ->
                    FileOutputStream(destFile, append).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            written += read
                        }
                    }
                }

                val extracted = if (material.contentType.isPdf) PdfTextExtractor.extract(destFile) else null
                val finalEntity = DownloadedMaterialEntity(
                    contentId = material.id,
                    title = material.title,
                    subjectCode = material.subjectCode,
                    branchCode = material.branchCode,
                    curriculumCode = material.curriculumCode,
                    semester = material.semester,
                    contentType = material.contentType.name,
                    localFilePath = destFile.absolutePath,
                    sourceUrl = url,
                    fileSizeBytes = totalBytes.coerceAtLeast(destFile.length()),
                    downloadedBytes = destFile.length(),
                    status = DownloadStatus.COMPLETED.name,
                    extractionStatus = extracted?.status?.name ?: ExtractionStatus.NOT_APPLICABLE.name,
                    pageCount = extracted?.pageCount ?: 0,
                    errorMessage = if (extracted?.status == ExtractionStatus.SCANNED_UNAVAILABLE) extracted.statusMessage else null,
                )
                downloadDao.upsert(finalEntity)
                if (extracted != null) {
                    indexExtractedPdf(finalEntity, extracted.pageTexts)
                }
                notificationDao.upsertAll(
                    listOf(
                        NotificationItemEntity(
                            id = "dl_${material.id}",
                            title = "Downloaded for Offline Study",
                            message = "${material.title} (${material.subjectCode}) is ready offline.",
                            branchCode = material.branchCode,
                            curriculumCode = material.curriculumCode,
                            category = "DOWNLOAD",
                            createdAtMillis = System.currentTimeMillis(),
                        )
                    )
                )
                Result.success(finalEntity)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val failed = DownloadedMaterialEntity(
                    contentId = material.id,
                    title = material.title,
                    subjectCode = material.subjectCode,
                    branchCode = material.branchCode,
                    curriculumCode = material.curriculumCode,
                    semester = material.semester,
                    contentType = material.contentType.name,
                    localFilePath = destFile.absolutePath,
                    sourceUrl = url,
                    fileSizeBytes = 0L,
                    downloadedBytes = if (destFile.exists()) destFile.length() else 0L,
                    status = DownloadStatus.FAILED.name,
                    extractionStatus = ExtractionStatus.PENDING.name,
                    pageCount = 0,
                    errorMessage = e.localizedMessage ?: "Download interrupted.",
                )
                downloadDao.upsert(failed)
                Result.failure(e)
            }
        }

    /**
     * Imports a user-selected local PDF via zero-permission Storage Access Framework (OpenDocument)
     * into app-private offline storage, extracts text for search & AI grounding, and saves it.
     */
    suspend fun importLocalPdf(
        uri: Uri,
        subjectCode: String,
        branchCode: String,
        curriculumCode: String,
        semester: Int,
        contentType: ContentType,
    ): Result<DownloadedMaterialEntity> = withContext(Dispatchers.IO) {
        try {
            val fileName = resolveFileName(uri) ?: "study_material.pdf"
            val id = "local_${UUID.randomUUID().toString().take(8)}"
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val destFile = File(downloadsDir(), "${id}_$safeName")

            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Could not open selected PDF.")

            val extracted = PdfTextExtractor.extract(destFile)
            val entity = DownloadedMaterialEntity(
                contentId = id,
                title = fileName.removeSuffix(".pdf"),
                subjectCode = subjectCode,
                branchCode = branchCode,
                curriculumCode = curriculumCode,
                semester = semester,
                contentType = contentType.name,
                localFilePath = destFile.absolutePath,
                sourceUrl = null,
                fileSizeBytes = destFile.length(),
                downloadedBytes = destFile.length(),
                status = DownloadStatus.COMPLETED.name,
                extractionStatus = extracted.status.name,
                pageCount = extracted.pageCount,
                errorMessage = if (extracted.status == ExtractionStatus.SCANNED_UNAVAILABLE) extracted.statusMessage else null,
            )
            downloadDao.upsert(entity)
            indexExtractedPdf(entity, extracted.pageTexts)
            Result.success(entity)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun indexExtractedPdf(entity: DownloadedMaterialEntity, pageTexts: Map<Int, String>) {
        searchIndexDao.deleteForContent(entity.contentId)
        val chunks = if (pageTexts.isNotEmpty()) {
            pageTexts.map { (pageNum, text) ->
                SearchIndexChunkEntity(
                    chunkId = "${entity.contentId}_p$pageNum",
                    contentId = entity.contentId,
                    subjectCode = entity.subjectCode,
                    branchCode = entity.branchCode,
                    curriculumCode = entity.curriculumCode,
                    semester = entity.semester,
                    contentType = entity.contentType,
                    title = entity.title,
                    unitTitle = "",
                    topicTitle = "",
                    pageNumber = pageNum,
                    timestampMs = -1L,
                    text = text.take(4000),
                    isTranscript = false,
                    extractionStatus = entity.extractionStatus,
                )
            }
        } else {
            listOf(
                SearchIndexChunkEntity(
                    chunkId = "${entity.contentId}_meta",
                    contentId = entity.contentId,
                    subjectCode = entity.subjectCode,
                    branchCode = entity.branchCode,
                    curriculumCode = entity.curriculumCode,
                    semester = entity.semester,
                    contentType = entity.contentType,
                    title = entity.title,
                    unitTitle = "",
                    topicTitle = "",
                    pageNumber = 1,
                    timestampMs = -1L,
                    text = entity.title,
                    isTranscript = false,
                    extractionStatus = entity.extractionStatus,
                )
            )
        }
        searchIndexDao.insertChunks(chunks)
    }

    suspend fun deleteDownload(contentId: String) = withContext(Dispatchers.IO) {
        val existing = downloadDao.getById(contentId)
        if (existing != null) {
            File(existing.localFilePath).delete()
        }
        downloadDao.deleteById(contentId)
        searchIndexDao.deleteForContent(contentId)
    }

    suspend fun getDownloadById(contentId: String): DownloadedMaterialEntity? =
        downloadDao.getById(contentId)

    suspend fun getChunksForContent(contentId: String): List<SearchIndexChunkEntity> =
        searchIndexDao.getChunksForContent(contentId)

    suspend fun markNotificationRead(id: String) = notificationDao.markRead(id)
    suspend fun markAllNotificationsRead() = notificationDao.markAllRead()

    private fun resolveFileName(uri: Uri): String? {
        appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(nameIdx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
