package com.example.data.backup

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class DriveFileMetadata(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val modifiedTime: String
)

data class GoogleUserProfile(
    val email: String,
    val name: String
)

sealed class DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome()
    data class NeedsConsent(val pendingIntent: PendingIntent) : DriveAuthOutcome()
    data class Error(val message: String) : DriveAuthOutcome()
}

class GoogleDriveBackupClient(
    private val context: Context
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val driveScopes = listOf(
        Scope("https://www.googleapis.com/auth/drive.appdata"),
        Scope("https://www.googleapis.com/auth/userinfo.email"),
        Scope("https://www.googleapis.com/auth/userinfo.profile")
    )

    suspend fun requestAuthorization(activity: Activity? = null): DriveAuthOutcome =
        suspendCancellableCoroutine { cont ->
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(driveScopes)
                .build()

            val authClient = if (activity != null) {
                Identity.getAuthorizationClient(activity)
            } else {
                Identity.getAuthorizationClient(context)
            }

            authClient.authorize(request)
                .addOnSuccessListener { result ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val token = result.accessToken
                    if (result.hasResolution() && result.pendingIntent != null) {
                        cont.resume(DriveAuthOutcome.NeedsConsent(result.pendingIntent!!))
                    } else if (!token.isNullOrBlank()) {
                        cont.resume(DriveAuthOutcome.Authorized(token))
                    } else {
                        cont.resume(DriveAuthOutcome.Error("Google authorization did not return an access token"))
                    }
                }
                .addOnFailureListener { e ->
                    if (!cont.isActive) return@addOnFailureListener
                    cont.resume(
                        DriveAuthOutcome.Error(
                            e.localizedMessage ?: "Google Sign-In / Drive authorization failed"
                        )
                    )
                }
        }

    fun extractTokenFromResultIntent(data: Intent?): Result<String> = runCatching {
        val authResult = Identity.getAuthorizationClient(context)
            .getAuthorizationResultFromIntent(data)
        val token = authResult.accessToken
        require(!token.isNullOrBlank()) { "Authorization completed without access token" }
        token
    }

    suspend fun fetchUserProfile(accessToken: String): Result<GoogleUserProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("https://www.googleapis.com/oauth2/v3/userinfo")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        error("UserInfo HTTP ${response.code}: $body")
                    }
                    val json = JSONObject(body)
                    GoogleUserProfile(
                        email = json.optString("email", ""),
                        name = json.optString("name", "")
                    )
                }
            }
        }

    suspend fun uploadEncryptedBackup(
        accessToken: String,
        fileName: String,
        encryptedBytes: ByteArray
    ): Result<DriveFileMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("parents", org.json.JSONArray().put("appDataFolder"))
                put("mimeType", "application/json")
            }.toString()

            val multipart = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .addPart(encryptedBytes.toRequestBody("application/json".toMediaType()))
                .build()

            val request = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,size,modifiedTime")
                .header("Authorization", "Bearer $accessToken")
                .post(multipart)
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Drive upload failed (${response.code}): $body")
                }
                val json = JSONObject(body)
                val id = json.optString("id", "")
                require(id.isNotBlank()) { "Drive API response missing file id" }
                DriveFileMetadata(
                    id = id,
                    name = json.optString("name", fileName),
                    sizeBytes = json.optString("size", encryptedBytes.size.toString()).toLongOrNull()
                        ?: encryptedBytes.size.toLong(),
                    modifiedTime = json.optString("modifiedTime", "")
                )
            }
        }
    }

    suspend fun listAppDataBackups(accessToken: String): Result<List<DriveFileMetadata>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id,name,size,modifiedTime)&orderBy=modifiedTime%20desc&pageSize=25")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        error("Drive list failed (${response.code}): $body")
                    }
                    val root = JSONObject(body)
                    val array = root.optJSONArray("files") ?: return@use emptyList()
                    buildList {
                        for (i in 0 until array.length()) {
                            val obj = array.getJSONObject(i)
                            add(
                                DriveFileMetadata(
                                    id = obj.optString("id"),
                                    name = obj.optString("name"),
                                    sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L,
                                    modifiedTime = obj.optString("modifiedTime", "")
                                )
                            )
                        }
                    }
                }
            }
        }

    suspend fun downloadBackup(accessToken: String, fileId: String): Result<ByteArray> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val err = response.body?.string().orEmpty()
                        error("Drive download failed (${response.code}): $err")
                    }
                    response.body?.bytes() ?: error("Empty backup payload from Drive")
                }
            }
        }
}
