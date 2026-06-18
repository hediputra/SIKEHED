package com.example.data

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreService {

    private val TAG = "FirestoreService"

    // Error-safe firestore lazy initializer
    private val firestore: FirebaseFirestore? by lazy {
        try {
            FirebaseFirestore.getInstance()
        } catch (e: Exception) {
            Log.e(TAG, "Firebase is not initialized. Please ensure google-services.json is configured.", e)
            null
        }
    }

    /**
     * Store or update a user profile in the "users" Firestore collection.
     */
    suspend fun saveUserProfile(user: User): Boolean {
        val db = firestore ?: return false
        return try {
            val fUser = FirestoreUser.fromRoomUser(user)
            val docRef = db.collection("users").document(fUser.id)
            docRef.set(fUser, SetOptions.merge()).await()
            Log.d(TAG, "Successfully synced user ${user.name} to Firestore")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save user to Firestore: ${e.message}")
            false
        }
    }

    /**
     * Store or update an attendance record in the "attendance_records" Firestore collection.
     */
    suspend fun saveAttendanceRecord(record: AttendanceRecord): Boolean {
        val db = firestore ?: return false
        return try {
            val fRecord = FirestoreAttendanceRecord.fromRoomRecord(record)
            val docRef = db.collection("attendance_records").document(fRecord.id)
            docRef.set(fRecord, SetOptions.merge()).await()
            Log.d(TAG, "Successfully synced attendance record id ${record.id} (${record.status})")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save attendance record to Firestore: ${e.message}")
            false
        }
    }

    /**
     * Logs geolocation coordinates and signal metadata to the "geolocation_logs" collection
     * to fulfill the audit logging tracking requirement.
     */
    suspend fun logGeolocation(
        userId: String,
        userName: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        distanceToOfficeMeters: Double,
        isWithinOffice: Boolean,
        activityType: String = "PERIODIC"
    ): Boolean {
        val db = firestore ?: return false
        return try {
            val logId = UUID.randomUUID().toString()
            val geoLog = FirestoreGeolocationLog(
                id = logId,
                userId = userId,
                userName = userName,
                latitude = latitude,
                longitude = longitude,
                accuracyMeters = accuracyMeters,
                distanceToOfficeMeters = distanceToOfficeMeters,
                isWithinOfficeBoundaries = isWithinOffice,
                timestamp = Timestamp.now(),
                activityType = activityType
            )
            db.collection("geolocation_logs").document(logId).set(geoLog).await()
            Log.d(TAG, "Telemetry Log logged to Firestore (Log ID: $logId)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save geolocation telemetry log: ${e.message}")
            false
        }
    }

    /**
     * Fetch all user profiles from the "users" collection from Firestore.
     */
    suspend fun fetchAllUsers(): List<User> {
        val db = firestore ?: return emptyList()
        return try {
            val snapshot = db.collection("users").get().await()
            snapshot.toObjects(FirestoreUser::class.java).map { it.toRoomUser() }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch users from Firestore: ${e.message}")
            emptyList()
        }
    }

    /**
     * Batch uploads any local/offline records that were accrued on-device.
     */
    suspend fun syncPendingRecords(pendingRecords: List<AttendanceRecord>): Int {
        val db = firestore ?: return 0
        if (pendingRecords.isEmpty()) return 0
        
        var successCount = 0
        try {
            val batch = db.batch()
            for (rec in pendingRecords) {
                val fRecord = FirestoreAttendanceRecord.fromRoomRecord(rec)
                val docRef = db.collection("attendance_records").document(fRecord.id)
                batch.set(docRef, fRecord, SetOptions.merge())
                successCount++
            }
            batch.commit().await()
            Log.d(TAG, "Committed batch of $successCount records to Firestore")
            return successCount
        } catch (e: Exception) {
            Log.e(TAG, "Failed block-writing batch to Firestore: ${e.message}")
            // Fall back to item-by-item upload if batch fails
            var fallbackCount = 0
            for (rec in pendingRecords) {
                if (saveAttendanceRecord(rec)) {
                    fallbackCount++
                }
            }
            return fallbackCount
        }
    }
}
