package com.example.cloud

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Single entry point for obtaining the app's named Cloud Firestore database instance.
 * Never call parameterless FirebaseFirestore.getInstance() or Firebase.firestore.
 */
object AdatyFirestore {
    const val COLLECTION_USERS = "users"
    const val COLLECTION_SYNC_ITEMS = "syncItems"
    const val COLLECTION_MEDIA_FILES = "mediaFiles"
    const val COLLECTION_CHUNKS = "chunks"
    const val COLLECTION_ACTIVE_ALERTS = "activeAlerts"

    fun getDb(context: Context): FirebaseFirestore {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        return FirebaseFirestore.getInstance(dbId)
    }
}
