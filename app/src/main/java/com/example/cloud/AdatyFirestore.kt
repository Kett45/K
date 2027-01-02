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
    const val COLLECTION_DEVICES = "devices"

    fun isConfigured(context: Context): Boolean =
        context.applicationContext.getString(R.string.firestore_database_id).isNotBlank()

    fun getDb(context: Context): FirebaseFirestore {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        check(dbId.isNotBlank()) {
            "Firestore database ID is missing (add app/src/main/res/values/firebase_applet_config.xml)."
        }
        return FirebaseFirestore.getInstance(dbId)
    }
}
