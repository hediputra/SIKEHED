package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "users")
data class User(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val position: String,
    val role: String, // "Officer" or "Manager"
    val faceTemplate: String? = null, // Simulated face biometric data
    val profilePic: String? = null, // Asset identifier or base64 description
    val workScheduleStart: String = "08:00",
    val workScheduleEnd: String = "16:00"
)

@Entity(
    tableName = "attendance_records",
    indices = [Index(value = ["userId", "date"], unique = true)]
)
data class AttendanceRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int,
    val userName: String,
    val userPosition: String,
    val date: String, // YYYY-MM-DD
    val clockInTime: String? = null, // HH:mm:ss
    val clockOutTime: String? = null, // HH:mm:ss
    val clockInLat: Double? = null,
    val clockInLng: Double? = null,
    val clockOutLat: Double? = null,
    val clockOutLng: Double? = null,
    val status: String, // "Hadir", "Terlambat", "Izin", "Sakit", "Alpa"
    val faceAuthScore: Float = 0f, // Match confidence (e.g. 0.9x)
    val faceMatched: Boolean = false,
    val faceBase64: String? = null, // Simulated dynamic check-in selfie data
    val offlineRecorded: Boolean = false,
    val syncStatus: String = "Synced", // "Pending" or "Synced"
    val notes: String? = null
)
