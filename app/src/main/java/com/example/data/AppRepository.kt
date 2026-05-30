package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.delay

class AppRepository(private val attendanceDao: AttendanceDao) {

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
        return attendanceDao.insertUser(user)
    }

    suspend fun getRecordForUserAndDate(userId: Int, date: String): AttendanceRecord? {
        return attendanceDao.getRecordByUserIdAndDate(userId, date)
    }

    suspend fun saveAttendanceRecord(record: AttendanceRecord): Long {
        return attendanceDao.insertRecord(record)
    }

    // Offline & Sync operations
    suspend fun getPendingSyncRecords(): List<AttendanceRecord> {
        return attendanceDao.getPendingSyncRecords()
    }

    suspend fun syncOfflineRecords(): Int {
        val pending = getPendingSyncRecords()
        if (pending.isEmpty()) return 0
        
        // Simulate network API transmission delay
        delay(1500)
        
        val idsToUpdate = pending.map { it.id }
        attendanceDao.updateRecordsSyncStatus(idsToUpdate, "Synced")
        return pending.size
    }

    suspend fun registerUserFace(userId: Int, faceTemplate: String) {
        val user = attendanceDao.getUserById(userId) ?: return
        val updatedUser = user.copy(faceTemplate = faceTemplate)
        attendanceDao.insertUser(updatedUser)
    }

    suspend fun clearAllData() {
        attendanceDao.clearAllRecords()
    }
}
