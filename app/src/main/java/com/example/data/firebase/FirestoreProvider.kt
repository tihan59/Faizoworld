package com.example.data.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

private const val TAG = "FirestoreProvider"

/**
 * Central provider for the app's named Cloud Firestore instance.
 *
 * Explicitly configures a 100 MB persistent SQLite disk cache (`PersistentCacheSettings`)
 * before any queries or snapshot listeners execute so users can read past messages,
 * conversations, contacts, and notes offline and queue new writes for automatic sync.
 */
object FirestoreProvider {
    const val OFFLINE_CACHE_SIZE_BYTES: Long = 100L * 1024L * 1024L

    private val configLock = Any()

    @Volatile
    private var configuredDatabaseId: String? = null

    fun buildPersistentSettings(
        cacheSizeBytes: Long = OFFLINE_CACHE_SIZE_BYTES,
    ): FirebaseFirestoreSettings {
        val cacheSettings = PersistentCacheSettings.newBuilder()
            .setSizeBytes(cacheSizeBytes)
            .build()
        return FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(cacheSettings)
            .build()
    }

    fun configure(context: Context) {
        getInstance(context)
    }

    fun getInstance(context: Context): FirebaseFirestore {
        val appContext = context.applicationContext
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        val databaseId = appContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        if (configuredDatabaseId != databaseId) {
            synchronized(configLock) {
                if (configuredDatabaseId != databaseId) {
                    try {
                        db.firestoreSettings = buildPersistentSettings()
                    } catch (e: IllegalStateException) {
                        // Settings were already locked after an earlier Firestore operation.
                        Log.w(TAG, "Firestore persistent cache settings already active: ${e.message}")
                    }
                    configuredDatabaseId = databaseId
                }
            }
        }
        return db
    }
}
