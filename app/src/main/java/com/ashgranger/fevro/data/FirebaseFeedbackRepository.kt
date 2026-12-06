package com.ashgranger.fevro.data

import android.content.Context
import com.ashgranger.fevro.R
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class FirebaseFeedbackRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    suspend fun submitFeedback(
        rating: Int,
        category: String,
        message: String,
        appVersion: String
    ): Result<String> {
        val safeRating = rating.coerceIn(1, 5)
        val safeCategory = if (category in ALLOWED_CATEGORIES) category else "General"
        val safeMessage = message.trim().take(MAX_MESSAGE_LENGTH)
        val safeVersion = appVersion.trim().ifBlank { "1.0" }.take(MAX_VERSION_LENGTH)

        val docRef = db.collection(COLLECTION_FEEDBACK).document()
        val payload = mapOf(
            "rating" to safeRating,
            "category" to safeCategory,
            "message" to safeMessage,
            "appVersion" to safeVersion,
            "createdAt" to FieldValue.serverTimestamp()
        )

        return try {
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$COLLECTION_FEEDBACK/${docRef.id}")
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_FEEDBACK = "feedback"
        const val MAX_MESSAGE_LENGTH = 2000
        private const val MAX_VERSION_LENGTH = 32

        val ALLOWED_CATEGORIES = setOf(
            "Speed",
            "Ad Blocker",
            "Passwords",
            "Downloads",
            "UI & Layout",
            "Bug",
            "General"
        )
    }
}
