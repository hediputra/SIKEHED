package com.example.data

import com.google.firebase.Timestamp

/**
 * Data model for User Profiles in Firestore (Collection: "users").
 */
data class FirestoreUser(
    val id: String = "",
    val name: String = "",
    val position: String = "",
    val role: String = "", // "Officer" or "Manager"
    val faceTemplate: String? = null,
    val profilePic: String? = null,
    val workScheduleStart: String = "08:00",
    val workScheduleEnd: String = "16:00",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    // Helper to map room user directly
    companion object {
        fun fromRoomUser(user: User): FirestoreUser {
            return FirestoreUser(
                id = user.id.toString(),
                name = user.name,
                position = user.position,
                role = user.role,
                faceTemplate = user.faceTemplate,
                profilePic = user.profilePic,
                workScheduleStart = user.workScheduleStart,
                workScheduleEnd = user.workScheduleEnd,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }
    }

    fun toRoomUser(): User {
        return User(
            id = id.toIntOrNull() ?: 0,
            name = name,
            position = position,
            role = role,
            faceTemplate = faceTemplate,
            profilePic = profilePic,
            workScheduleStart = workScheduleStart,
            workScheduleEnd = workScheduleEnd
        )
    }
}

/**
 * Data model for Attendance Records in Firestore (Collection: "attendance_records").
 */
data class FirestoreAttendanceRecord(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userPosition: String = "",
    val date: String = "", // YYYY-MM-DD
    val clockInTime: String? = null,
    val clockOutTime: String? = null,
    val clockInLat: Double? = null,
    val clockInLng: Double? = null,
    val clockOutLat: Double? = null,
    val clockOutLng: Double? = null,
    val status: String = "Alpa",
    val faceAuthScore: Float = 0f,
    val faceMatched: Boolean = false,
    val faceBase64: String? = null,
    val offlineRecorded: Boolean = false,
    val notes: String? = null,
    val timestamp: Timestamp? = null
) {
    companion object {
        fun fromRoomRecord(record: AttendanceRecord): FirestoreAttendanceRecord {
            return FirestoreAttendanceRecord(
                id = record.id.toString(),
                userId = record.userId.toString(),
                userName = record.userName,
                userPosition = record.userPosition,
                date = record.date,
                clockInTime = record.clockInTime,
                clockOutTime = record.clockOutTime,
                clockInLat = record.clockInLat,
                clockInLng = record.clockInLng,
                clockOutLat = record.clockOutLat,
                clockOutLng = record.clockOutLng,
                status = record.status,
                faceAuthScore = record.faceAuthScore,
                faceMatched = record.faceMatched,
                faceBase64 = record.faceBase64,
                offlineRecorded = record.offlineRecorded,
                notes = record.notes,
                timestamp = Timestamp.now()
            )
        }
    }

    fun toRoomRecord(): AttendanceRecord {
        return AttendanceRecord(
            id = id.toIntOrNull() ?: 0,
            userId = userId.toIntOrNull() ?: 0,
            userName = userName,
            userPosition = userPosition,
            date = date,
            clockInTime = clockInTime,
            clockOutTime = clockOutTime,
            clockInLat = clockInLat,
            clockInLng = clockInLng,
            clockOutLat = clockOutLat,
            clockOutLng = clockOutLng,
            status = status,
            faceAuthScore = faceAuthScore,
            faceMatched = faceMatched,
            faceBase64 = faceBase64,
            offlineRecorded = offlineRecorded,
            syncStatus = "Synced",
            notes = notes
        )
    }
}

/**
 * Data model for Tracking Geolocation Telemetry Logs in Firestore (Collection: "geolocation_logs").
 * Can be stored as top-level logs or sub-documents under users depending on queries.
 */
data class FirestoreGeolocationLog(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val distanceToOfficeMeters: Double = 0.0,
    val isWithinOfficeBoundaries: Boolean = false,
    val timestamp: Timestamp? = null,
    val activityType: String = "PERIODIC" // "PERIODIC", "CLOCK_IN", "CLOCK_OUT", "GEOFENCE_BREACH"
)
