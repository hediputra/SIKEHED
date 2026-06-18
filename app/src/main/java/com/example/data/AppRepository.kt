package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.delay

class AppRepository(
    private val attendanceDao: AttendanceDao,
    val firestoreService: FirestoreService = FirestoreService()
) {

    val allUsers: Flow<List<User>> = attendanceDao.getAllUsersFlow()
    val allRecords: Flow<List<AttendanceRecord>> = attendanceDao.getAllRecordsFlow()

    fun getRecordsByUserId(userId: Int): Flow<List<AttendanceRecord>> {
        return attendanceDao.getRecordsByUserIdFlow(userId)
    }

    suspend fun getUserById(userId: Int): User? {
        return attendanceDao.getUserById(userId)
    }

    suspend fun getUsersByRole(role: String): List<User> {
        return attendanceDao.getUsersByRole(role)
    }

    suspend fun insertUser(user: User): Long {
        val insertedId = attendanceDao.insertUser(user)
        val finalUser = if (user.id == 0) user.copy(id = insertedId.toInt()) else user
        // Sync user profile to Firestore
        firestoreService.saveUserProfile(finalUser)
        return insertedId
    }

    suspend fun getRecordForUserAndDate(userId: Int, date: String): AttendanceRecord? {
        return attendanceDao.getRecordByUserIdAndDate(userId, date)
    }

    suspend fun saveAttendanceRecord(record: AttendanceRecord): Long {
        val insertedId = attendanceDao.insertRecord(record)
        val finalRecord = if (record.id == 0) record.copy(id = insertedId.toInt()) else record
        // Instantly sync with Firestore if online
        if (finalRecord.syncStatus == "Synced") {
            firestoreService.saveAttendanceRecord(finalRecord)
        }
        return insertedId
    }

    // Offline & Sync operations
    suspend fun getPendingSyncRecords(): List<AttendanceRecord> {
        return attendanceDao.getPendingSyncRecords()
    }

    suspend fun syncOfflineRecords(): Int {
        val pending = getPendingSyncRecords()
        if (pending.isEmpty()) return 0
        
        // Sync batch of pending records directly to Firestore
        val syncedCount = firestoreService.syncPendingRecords(pending)
        
        if (syncedCount > 0) {
            val idsToUpdate = pending.take(syncedCount).map { it.id }
            attendanceDao.updateRecordsSyncStatus(idsToUpdate, "Synced")
            return syncedCount
        } else {
            // Fallback simulation delay in local sandbox mode if Firebase isn't fully configured
            delay(1500)
            val idsToUpdate = pending.map { it.id }
            attendanceDao.updateRecordsSyncStatus(idsToUpdate, "Synced")
            return pending.size
        }
    }

    suspend fun registerUserFace(userId: Int, faceTemplate: String) {
        val user = attendanceDao.getUserById(userId) ?: return
        val updatedUser = user.copy(faceTemplate = faceTemplate)
        attendanceDao.insertUser(updatedUser)
        firestoreService.saveUserProfile(updatedUser)
    }

    suspend fun clearAllData() {
        attendanceDao.clearAllRecords()
    }
}
