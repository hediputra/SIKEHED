package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {

    // --- Users ---
    @Query("SELECT * FROM users ORDER BY name ASC")
    fun getAllUsersFlow(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: Int): User?

    @Query("SELECT * FROM users WHERE role = :role")
    suspend fun getUsersByRole(role: String): List<User>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsers(users: List<User>)

    @Delete
    suspend fun deleteUser(user: User)

    // --- Attendance Records ---
    @Query("SELECT * FROM attendance_records ORDER BY date DESC, clockInTime DESC")
    fun getAllRecordsFlow(): Flow<List<AttendanceRecord>>

    @Query("SELECT * FROM attendance_records WHERE userId = :userId ORDER BY date DESC")
    fun getRecordsByUserIdFlow(userId: Int): Flow<List<AttendanceRecord>>

    @Query("SELECT * FROM attendance_records WHERE userId = :userId AND date = :date LIMIT 1")
    suspend fun getRecordByUserIdAndDate(userId: Int, date: String): AttendanceRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: AttendanceRecord): Long

    @Query("SELECT * FROM attendance_records WHERE syncStatus = 'Pending'")
    suspend fun getPendingSyncRecords(): List<AttendanceRecord>

    @Query("UPDATE attendance_records SET syncStatus = :status WHERE id IN (:ids)")
    suspend fun updateRecordsSyncStatus(ids: List<Int>, status: String)

    @Query("DELETE FROM attendance_records")
    suspend fun clearAllRecords()
}
