package com.example.utils

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException

class CloudSyncManager(private val context: Context) {
    private val client = OkHttpClient()
    
    // Fallback or user-configured Firebase Realtime Database URL
    // Can be configured in AI Studio Secrets panel as FIREBASE_DATABASE_URL
    private val databaseUrl: String
        get() = try {
            BuildConfig::class.java.getField("FIREBASE_DATABASE_URL").get(null) as String
        } catch (e: Exception) {
            "https://todozen-default-rtdb.firebaseio.com"
        }

    suspend fun syncToCloud(email: String, backupJson: String): Boolean = withContext(Dispatchers.IO) {
        if (email.isBlank() || databaseUrl.isBlank()) return@withContext false
        
        val sanitizedEmail = email.replace(".", "_").replace("@", "_")
        val url = "$databaseUrl/users/$sanitizedEmail/backup.json"
        
        try {
            val body = backupJson.toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(url)
                .put(body)
                .build()
                
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e("CloudSyncManager", "Failed to sync to cloud: ${response.code}")
                    return@withContext false
                }
                Log.d("CloudSyncManager", "Successfully synced backup to cloud for $email")
                return@withContext true
            }
        } catch (e: IOException) {
            Log.e("CloudSyncManager", "Network error during cloud sync", e)
            false
        }
    }

    suspend fun fetchFromCloud(email: String): String? = withContext(Dispatchers.IO) {
        if (email.isBlank() || databaseUrl.isBlank()) return@withContext null
        
        val sanitizedEmail = email.replace(".", "_").replace("@", "_")
        val url = "$databaseUrl/users/$sanitizedEmail/backup.json"
        
        try {
            val request = Request.Builder()
                .url(url)
                .get()
                .build()
                
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e("CloudSyncManager", "Failed to fetch from cloud: ${response.code}")
                    return@withContext null
                }
                val bodyStr = response.body?.string()
                if (bodyStr == "null") return@withContext null // Firebase returns "null" for empty paths
                return@withContext bodyStr
            }
        } catch (e: IOException) {
            Log.e("CloudSyncManager", "Network error fetching from cloud", e)
            null
        }
    }
}
