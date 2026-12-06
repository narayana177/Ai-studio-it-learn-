package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class SupabaseBranchDto(
    val id: String? = null,
    val code: String? = null,
    val name: String? = null,
    val description: String? = null,
    @Json(name = "is_active") val isActive: Boolean? = true,
)

@JsonClass(generateAdapter = true)
data class SupabaseSubjectDto(
    val id: String? = null,
    @Json(name = "branch_code") val branchCode: String? = null,
    @Json(name = "curriculum_code") val curriculumCode: String? = null,
    val semester: Int? = null,
    val code: String? = null,
    val name: String? = null,
    @Json(name = "is_practical") val isPractical: Boolean? = false,
)

@JsonClass(generateAdapter = true)
data class SupabaseUnitDto(
    val id: String? = null,
    @Json(name = "subject_id") val subjectId: String? = null,
    @Json(name = "unit_number") val unitNumber: Int? = null,
    val title: String? = null,
)

@JsonClass(generateAdapter = true)
data class SupabaseLearningContentDto(
    val id: String? = null,
    @Json(name = "branch_code") val branchCode: String? = null,
    @Json(name = "curriculum_code") val curriculumCode: String? = null,
    val semester: Int? = null,
    @Json(name = "subject_id") val subjectId: String? = null,
    @Json(name = "subject_code") val subjectCode: String? = null,
    @Json(name = "unit_title") val unitTitle: String? = null,
    @Json(name = "topic_title") val topicTitle: String? = null,
    val title: String? = null,
    val description: String? = null,
    @Json(name = "content_type") val contentType: String? = null,
    @Json(name = "exam_type") val examType: String? = null,
    @Json(name = "academic_year") val academicYear: String? = null,
    @Json(name = "storage_path") val storagePath: String? = null,
    @Json(name = "signed_url") val signedUrl: String? = null,
    @Json(name = "file_name") val fileName: String? = null,
    @Json(name = "mime_type") val mimeType: String? = null,
    @Json(name = "is_published") val isPublished: Boolean? = false,
)

interface SupabaseRestApi {
    @GET("rest/v1/branches")
    suspend fun getActiveBranches(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
        @Query("is_active") isActive: String = "eq.true",
    ): List<SupabaseBranchDto>

    @GET("rest/v1/subjects")
    suspend fun getSubjects(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
    ): List<SupabaseSubjectDto>

    @GET("rest/v1/units")
    suspend fun getUnits(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
    ): List<SupabaseUnitDto>

    @GET("rest/v1/learning_content")
    suspend fun getPublishedLearningContent(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
        @Query("is_published") isPublished: String = "eq.true",
    ): List<SupabaseLearningContentDto>
}

object SupabaseClientFactory {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
        .build()

    fun create(baseUrl: String): SupabaseRestApi {
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(SupabaseRestApi::class.java)
    }
}
