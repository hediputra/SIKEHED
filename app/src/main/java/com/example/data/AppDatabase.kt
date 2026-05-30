package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(entities = [User::class, AttendanceRecord::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun attendanceDao(): AttendanceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "presensi_desa_database"
                )
                .addCallback(DatabaseCallback())
                .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        populateDefaultData(database.attendanceDao())
                    }
                }
            }

            private suspend fun populateDefaultData(attendanceDao: AttendanceDao) {
                val defaultUsers = listOf(
                    User(id = 1, name = "Pak Suwandi", position = "Kepala Desa", role = "Manager", faceTemplate = "registered_suwandi", profilePic = "kades"),
                    User(id = 2, name = "Bu Retno Lestari", position = "Sekretaris Desa", role = "Officer", faceTemplate = "registered_retno", profilePic = "sekdes"),
                    User(id = 3, name = "Budi Utama", position = "Kaur Keuangan", role = "Officer", faceTemplate = "registered_budi", profilePic = "budi"),
                    User(id = 4, name = "Siti Rahayu", position = "Kaur Umum", role = "Officer", faceTemplate = "registered_siti", profilePic = "siti"),
                    User(id = 5, name = "Joko Prasetyo", position = "Kasi Pelayanan", role = "Officer", faceTemplate = "registered_joko", profilePic = "joko"),
                    User(id = 6, name = "Rini Handayani", position = "Kasi Pemerintahan", role = "Officer", faceTemplate = "registered_rini", profilePic = "rini")
                )
                attendanceDao.insertUsers(defaultUsers)
                
                // Add some pre-existing historical logs for past days to display rich performance analysis & graphs out-of-the-box!
                val historicalRecords = listOf(
                    AttendanceRecord(
                        userId = 2, userName = "Bu Retno Lestari", userPosition = "Sekretaris Desa",
                        date = "2026-05-28", clockInTime = "07:44:12", clockOutTime = "16:12:00",
                        clockInLat = -6.2088, clockInLng = 106.8456, clockOutLat = -6.2088, clockOutLng = 106.8456,
                        status = "Hadir", faceAuthScore = 0.94f, faceMatched = true, syncStatus = "Synced"
                    ),
                    AttendanceRecord(
                        userId = 3, userName = "Budi Utama", userPosition = "Kaur Keuangan",
                        date = "2026-05-28", clockInTime = "07:55:04", clockOutTime = "16:05:12",
                        clockInLat = -6.2088, clockInLng = 106.8456, clockOutLat = -6.2088, clockOutLng = 106.8456,
                        status = "Hadir", faceAuthScore = 0.96f, faceMatched = true, syncStatus = "Synced"
                    ),
                    AttendanceRecord(
                        userId = 4, userName = "Siti Rahayu", userPosition = "Kaur Umum",
                        date = "2026-05-28", clockInTime = "08:12:30", clockOutTime = "16:01:00",
                        clockInLat = -6.2085, clockInLng = 106.8459, clockOutLat = -6.2088, clockOutLng = 106.8456,
                        status = "Terlambat", faceAuthScore = 0.92f, faceMatched = true, syncStatus = "Synced",
                        notes = "Macet di jembatan desa"
                    ),
                    AttendanceRecord(
                        userId = 5, userName = "Joko Prasetyo", userPosition = "Kasi Pelayanan",
                        date = "2026-05-28", clockInTime = "07:50:00", clockOutTime = null,
                        clockInLat = -6.2088, clockInLng = 106.8456,
                        status = "Hadir", faceAuthScore = 0.95f, faceMatched = true, syncStatus = "Synced"
                    ),
                    // Day 2 (May 29)
                    AttendanceRecord(
                        userId = 2, userName = "Bu Retno Lestari", userPosition = "Sekretaris Desa",
                        date = "2026-05-29", clockInTime = "07:51:30", clockOutTime = "16:02:11",
                        clockInLat = -6.2088, clockInLng = 106.8456, clockOutLat = -6.2088, clockOutLng = 106.8456,
                        status = "Hadir", faceAuthScore = 0.95f, faceMatched = true, syncStatus = "Synced"
                    ),
                    AttendanceRecord(
                        userId = 3, userName = "Budi Utama", userPosition = "Kaur Keuangan",
                        date = "2026-05-29", clockInTime = "08:05:10", clockOutTime = "16:00:22",
                        clockInLat = -6.2088, clockInLng = 106.8456, clockOutLat = -6.2088, clockOutLng = 106.8456,
                        status = "Terlambat", faceAuthScore = 0.91f, faceMatched = true, syncStatus = "Synced",
                        notes = "Keperluan ban bocor"
                    ),
                    AttendanceRecord(
                        userId = 5, userName = "Joko Prasetyo", userPosition = "Kasi Pelayanan",
                        date = "2026-05-29", clockInTime = null, clockOutTime = null,
                        status = "Izin", faceAuthScore = 0f, faceMatched = false, syncStatus = "Synced",
                        notes = "Izin mengantar anak imunisasi"
                    ),
                    AttendanceRecord(
                        userId = 6, userName = "Rini Handayani", userPosition = "Kasi Pemerintahan",
                        date = "2026-05-29", clockInTime = "07:58:00", clockOutTime = "16:15:30",
                        clockInLat = -6.2088, clockInLng = 106.8456, clockOutLat = -6.2088, clockOutLng = 106.8456,
                        status = "Hadir", faceAuthScore = 0.97f, faceMatched = true, syncStatus = "Synced"
                    )
                )
                for (rec in historicalRecords) {
                    attendanceDao.insertRecord(rec)
                }
            }
        }
    }
}
