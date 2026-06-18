package com.example.ui

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.MainActivity
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

class AttendanceViewModel(
    application: Application,
    private val repository: AppRepository
) : AndroidViewModel(application) {

    // --- State: Auth / User ---
    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    val allUsers: StateFlow<List<User>> = repository.allUsers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRecords: StateFlow<List<AttendanceRecord>> = repository.allRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- State: Location ---
    // Target coordinate (Kantor Kepala Desa): Jakarta-aligned template coordinates
    val officeLat = -6.2088
    val officeLng = 106.8456
    val maxRadiusMeters = 100.0

    private val _userLatitude = MutableStateFlow(-6.2088)
    val userLatitude: StateFlow<Double> = _userLatitude.asStateFlow()

    private val _userLongitude = MutableStateFlow(106.8456)
    val userLongitude: StateFlow<Double> = _userLongitude.asStateFlow()

    private val _distanceToOffice = MutableStateFlow(0.0)
    val distanceToOffice: StateFlow<Double> = _distanceToOffice.asStateFlow()

    private val _mockLocationType = MutableStateFlow(0) // 0: Inside Office, 1: Gate (45m), 2: Remote Village (1.2km)
    val mockLocationType: StateFlow<Int> = _mockLocationType.asStateFlow()

    // --- State: Network Connection (Online/Offline Toggle) ---
    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    // --- State: Geolocation Service ---
    private val geolocationService = GeolocationService(application)

    private val _fetchingRealLocation = MutableStateFlow(false)
    val fetchingRealLocation: StateFlow<Boolean> = _fetchingRealLocation.asStateFlow()

    // --- State: UI Interactions ---
    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _todayRecord = MutableStateFlow<AttendanceRecord?>(null)
    val todayRecord: StateFlow<AttendanceRecord?> = _todayRecord.asStateFlow()

    // Notifications state banner
    private val _notificationMessage = MutableStateFlow<String?>(null)
    val notificationMessage: StateFlow<String?> = _notificationMessage.asStateFlow()

    init {
        updateDistance()
        createNotificationChannel()
        loadReminderSettings()
    }

    fun selectUser(user: User?) {
        _currentUser.value = user
        
        val context = getApplication<Application>()
        val sharedPref = context.getSharedPreferences("PresensiDesaPrefs", Context.MODE_PRIVATE)
        val editor = sharedPref.edit()
        
        if (user != null) {
            editor.putInt("active_user_id", user.id)
            editor.putString("active_user_name", user.name)
            editor.apply()
            loadTodayRecord(user.id)
            loadReminderSettings()
        } else {
            editor.remove("active_user_id")
            editor.remove("active_user_name")
            editor.apply()
            _todayRecord.value = null
        }
    }

    fun setOnlineMode(online: Boolean) {
        _isOnline.value = online
        if (online) {
            triggerSync() // Auto-sync when going back online!
        }
    }

    private fun loadTodayRecord(userId: Int) {
        viewModelScope.launch {
            val todayStr = getTodayDateStr()
            val rec = repository.getRecordForUserAndDate(userId, todayStr)
            _todayRecord.value = rec
        }
    }

    // GPS Distance math (Haversine formula)
    private fun updateDistance() {
        val lat1 = _userLatitude.value
        val lon1 = _userLongitude.value
        val lat2 = officeLat
        val lon2 = officeLng

        val r = 6371e3 // Earth's radius in meters
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaPhi = Math.toRadians(lat2 - lat1)
        val deltaLambda = Math.toRadians(lon2 - lon1)

        val a = sin(deltaPhi / 2).pow(2) + cos(phi1) * cos(phi2) * sin(deltaLambda / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        val distance = r * c

        _distanceToOffice.value = distance
    }

    fun requestRealGPSLocation(onCompleted: (String?) -> Unit = {}) {
        _fetchingRealLocation.value = true
        viewModelScope.launch {
            val result = geolocationService.getCurrentCoordinate()
            result.fold(
                onSuccess = { (lat, lng) ->
                    _userLatitude.value = lat
                    _userLongitude.value = lng
                    updateDistance()
                    _mockLocationType.value = -1 // -1 signifies a Custom Real GPS location
                    _fetchingRealLocation.value = false
                    logCurrentLocationToFirestore("GPS_REFRESH")
                    onCompleted(null)
                },
                onFailure = { error ->
                    _fetchingRealLocation.value = false
                    onCompleted(error.message ?: "Gagal mendeteksi koordinat lokasi saat ini.")
                }
            )
        }
    }

    fun applyMockLocation(type: Int) {
        _mockLocationType.value = type
        when (type) {
            0 -> { // Inside Office (0 meters)
                _userLatitude.value = officeLat
                _userLongitude.value = officeLng
            }
            1 -> { // Nearby Gate (approx 45 meters)
                _userLatitude.value = officeLat + 0.0003
                _userLongitude.value = officeLng + 0.0002
            }
            2 -> { // Remote Village (approx 1.25 km)
                _userLatitude.value = officeLat + 0.009
                _userLongitude.value = officeLng + 0.007
            }
        }
        updateDistance()
        logCurrentLocationToFirestore("MOCK_LOCATION_CHANGE")
    }

    fun logCurrentLocationToFirestore(activityType: String = "PERIODIC") {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            repository.firestoreService.logGeolocation(
                userId = user.id.toString(),
                userName = user.name,
                latitude = _userLatitude.value,
                longitude = _userLongitude.value,
                accuracyMeters = 5.0,
                distanceToOfficeMeters = _distanceToOffice.value,
                isWithinOffice = isWithinBoundaries(),
                activityType = activityType
            )
        }
    }

    fun isWithinBoundaries(): Boolean {
        return _distanceToOffice.value <= maxRadiusMeters
    }

    // --- Attendance Clock-In / Clock-Out ---
    fun performClockIn(
        faceDetectedBase64: String?, 
        matchScore: Float, 
        isFaceVerified: Boolean,
        notes: String? = null,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val user = _currentUser.value
        if (user == null) {
            onFailure("Silakan masuk log terlebih dahulu!")
            return
        }

        if (!isWithinBoundaries()) {
            onFailure("Anda berada di luar radius Kantor Desa! Jarak: ${formatDistance(_distanceToOffice.value)}")
            return
        }

        if (!isFaceVerified) {
            onFailure("Autentikasi wajah gagal! Kemiripan: ${(matchScore * 100).toInt()}%")
            return
        }

        viewModelScope.launch {
            val todayStr = getTodayDateStr()
            val timeStr = getCurrentTimeStr()
            
            // Check if clock-in is late (Schedule is usually 08:00)
            val scheduleHour = 8
            val scheduleMin = 0
            val calendar = Calendar.getInstance()
            val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
            val currentMin = calendar.get(Calendar.MINUTE)
            
            val status = if (currentHour > scheduleHour || (currentHour == scheduleHour && currentMin > scheduleMin)) {
                "Terlambat"
            } else {
                "Hadir"
            }

            val newRecord = AttendanceRecord(
                userId = user.id,
                userName = user.name,
                userPosition = user.position,
                date = todayStr,
                clockInTime = timeStr,
                clockInLat = _userLatitude.value,
                clockInLng = _userLongitude.value,
                status = status,
                faceAuthScore = matchScore,
                faceMatched = true,
                faceBase64 = faceDetectedBase64,
                offlineRecorded = !_isOnline.value,
                syncStatus = if (_isOnline.value) "Synced" else "Pending",
                notes = notes ?: if (status == "Terlambat") "Presensi mandiri" else null
            )

            repository.saveAttendanceRecord(newRecord)
            _todayRecord.value = newRecord
            
            triggerPushNotification(
                "Presensi Berhasil", 
                "Selamat pagi ${user.name}, Anda berhasil Masuk Kerja pukul $timeStr (${status})."
            )
            logCurrentLocationToFirestore("CLOCK_IN")
            onSuccess()
        }
    }

    fun performClockOut(
        notes: String? = null,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val user = _currentUser.value
        val todayRec = _todayRecord.value
        if (user == null || todayRec == null) {
            onFailure("Data presensi masuk hari ini belum tercatat!")
            return
        }

        if (!isWithinBoundaries()) {
            onFailure("Anda berada di luar radius Kantor Desa! Jarak: ${formatDistance(_distanceToOffice.value)}")
            return
        }

        viewModelScope.launch {
            val timeStr = getCurrentTimeStr()
            val updatedRecord = todayRec.copy(
                clockOutTime = timeStr,
                clockOutLat = _userLatitude.value,
                clockOutLng = _userLongitude.value,
                offlineRecorded = todayRec.offlineRecorded || !_isOnline.value,
                syncStatus = if (_isOnline.value && todayRec.syncStatus == "Synced") "Synced" else "Pending",
                notes = if (notes != null) "${todayRec.notes ?: ""}; $notes" else todayRec.notes
            )

            repository.saveAttendanceRecord(updatedRecord)
            _todayRecord.value = updatedRecord

            triggerPushNotification(
                "Presensi Berhasil", 
                "Terima kasih ${user.name}, Anda berhasil Keluar Kerja pukul $timeStr."
            )
            logCurrentLocationToFirestore("CLOCK_OUT")
            onSuccess()
        }
    }

    fun fileManualPermission(type: String, notes: String, onSuccess: () -> Unit) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val todayStr = getTodayDateStr()
            val newRecord = AttendanceRecord(
                userId = user.id,
                userName = user.name,
                userPosition = user.position,
                date = todayStr,
                status = type, // "Izin" or "Sakit"
                offlineRecorded = !_isOnline.value,
                syncStatus = if (_isOnline.value) "Synced" else "Pending",
                notes = notes
            )
            repository.saveAttendanceRecord(newRecord)
            _todayRecord.value = newRecord
            
            triggerPushNotification(
                "Status Pengajuan Diajukan", 
                "Status ${type} berhasil diajukan untuk hari ini: $notes"
            )
            onSuccess()
        }
    }

    fun triggerSync() {
        if (_syncing.value) return
        _syncing.value = true
        viewModelScope.launch {
            val syncCount = repository.syncOfflineRecords()
            _syncing.value = false
            if (syncCount > 0) {
                _notificationMessage.value = "Berhasil mensinkronisasikan $syncCount data presensi offline ke database pusat!"
                triggerPushNotification("Sinkronisasi Sukses", "$syncCount data presensi offline disinkronkan ke server secara aman.")
            }
        }
    }

    fun clearNotificationBanner() {
        _notificationMessage.value = null
    }

    // --- Monthly Formatted Excel/CSV Reporter ---
    fun exportMonthlyReport(context: Context): Uri? {
        val records = allRecords.value
        val sdfMonth = SimpleDateFormat("MMMM_yyyy", Locale("id", "ID"))
        val currentMonth = sdfMonth.format(Date())
        val fileName = "Laporan_Kehadiran_Desa_$currentMonth.csv"
        
        try {
            val file = File(context.cacheDir, fileName)
            val writer = FileWriter(file)
            
            // CSV HEADER (Excel Friendly with Semicolon delimiter)
            writer.append("ID;Nama Perangkat;Jabatan;Tanggal;Masuk;Keluar;Status;Keterangan;Koordinat Masuk;Sinkronisasi\n")
            
            for (rec in records) {
                val clockIn = rec.clockInTime ?: "-"
                val clockOut = rec.clockOutTime ?: "-"
                val notes = rec.notes ?: "-"
                val coords = if (rec.clockInLat != null) "${rec.clockInLat},${rec.clockInLng}" else "-"
                val offlineStatus = if (rec.offlineRecorded) "Lokal (Offline)" else "Online"
                
                writer.append("${rec.userId};${rec.userName};${rec.userPosition};${rec.date};$clockIn;$clockOut;${rec.status};$notes;$coords;$offlineStatus\n")
            }
            
            writer.flush()
            writer.close()
            
            return FileProvider.getUriForFile(
                context, 
                "${context.packageName}.fileprovider", 
                file
            )
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    fun shareExportedFile(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "Laporan Absensi Bulanan Perangkat Desa")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Laporan Kehadiran CSV/Excel"))
    }

    // --- Monthly PDF Report Generator Hook ---
    fun exportMonthlyReportPdf(context: Context, allUsers: List<com.example.data.User>): Uri? {
        return com.example.ui.analytics.PdfReportGenerator.generateAttendancePdfReport(
            context = context,
            allRecords = allRecords.value,
            allUsers = allUsers
        )
    }

    fun sharePdfFile(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, "Laporan Absensi Bulanan Perangkat Desa - PDF")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Unduh/Bagikan Laporan Absensi Bulanan PDF"))
    }

    // --- Helper Formatting & Dates ---
    fun formatDistance(meters: Double): String {
        return if (meters >= 1000) {
            String.format(Locale.US, "%.2f km", meters / 1000)
        } else {
            String.format(Locale.US, "%.0f m", meters)
        }
    }

    fun getTodayDateStr(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(Date())
    }

    private fun getCurrentTimeStr(): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return sdf.format(Date())
    }

    // --- System Push Notification Reminders Simulator ---
    private val CHANNEL_ID = "presensi_desa_reminders"

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val context = getApplication<Application>()
            val name = "Pengingat Jadwal Kerja & Presensi"
            val descriptionText = "Notifikasi pengingat jadwal masuk dan keluar kerja perangkat desa."
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun triggerPushNotification(title: String, message: String) {
        val context = getApplication<Application>()
        _notificationMessage.value = message // Set in-app alert banner as well

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent: PendingIntent = PendingIntent.getActivity(
            context, 0, intent, 
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(System.currentTimeMillis().toInt(), builder.build())
    }

    fun scheduleShiftReminders() {
        // Simulates triggering push notification reminders
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        
        val reminderTitle: String
        val reminderMessage: String
        if (hour < 12) {
            reminderTitle = "Waktunya Presensi Masuk!"
            reminderMessage = "Pukul 08:00 WIB. Silakan segera mampir di wilayah radius Kantor Desa dan verifikasi presensi Anda."
        } else {
            reminderTitle = "Ingat Presensi Keluar!"
            reminderMessage = "Pukul 16:00 WIB. Jam kerja perangkat desa telah selesai. Pastikan Anda melakukan verifikasi Checkout sebelum pulang."
        }
        
        triggerPushNotification(reminderTitle, reminderMessage)
    }

    // --- Daily Reminder State Management & Alarm Scheduling ---
    private val _dailyReminderEnabled = MutableStateFlow(true)
    val dailyReminderEnabled: StateFlow<Boolean> = _dailyReminderEnabled.asStateFlow()

    private val _dailyReminderTime = MutableStateFlow("08:00")
    val dailyReminderTime: StateFlow<String> = _dailyReminderTime.asStateFlow()

    fun loadReminderSettings() {
        val context = getApplication<Application>()
        val sharedPref = context.getSharedPreferences("PresensiDesaPrefs", Context.MODE_PRIVATE)
        _dailyReminderEnabled.value = sharedPref.getBoolean("daily_reminder_enabled", true)
        _dailyReminderTime.value = sharedPref.getString("daily_reminder_time", "08:00") ?: "08:00"
    }

    fun updateReminderEnabled(enabled: Boolean) {
        _dailyReminderEnabled.value = enabled
        val context = getApplication<Application>()
        val sharedPref = context.getSharedPreferences("PresensiDesaPrefs", Context.MODE_PRIVATE)
        sharedPref.edit().putBoolean("daily_reminder_enabled", enabled).apply()
        
        if (enabled) {
            val parts = _dailyReminderTime.value.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
            val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
            scheduleDailyReminderAlarm(h, m)
        } else {
            cancelDailyReminderAlarm()
        }
    }

    fun updateReminderTime(timeLabel: String) {
        _dailyReminderTime.value = timeLabel
        val context = getApplication<Application>()
        val sharedPref = context.getSharedPreferences("PresensiDesaPrefs", Context.MODE_PRIVATE)
        sharedPref.edit().putString("daily_reminder_time", timeLabel).apply()

        if (_dailyReminderEnabled.value) {
            val parts = timeLabel.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
            val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
            scheduleDailyReminderAlarm(h, m)
        }
    }

    fun scheduleDailyReminderAlarm(hour: Int, minute: Int) {
        val context = getApplication<Application>()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        
        val intent = Intent(context, com.example.receiver.ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            999,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        
        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }
        
        alarmManager.cancel(pendingIntent)
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    fun cancelDailyReminderAlarm() {
        val context = getApplication<Application>()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        
        val intent = Intent(context, com.example.receiver.ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            999,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarmManager.cancel(pendingIntent)
    }

    fun triggerInstantReminderSimulation() {
        val context = getApplication<Application>()
        val intent = Intent(context, com.example.receiver.ReminderReceiver::class.java)
        context.sendBroadcast(intent)
    }

    fun registerFace(userId: Int, faceTemplate: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.registerUserFace(userId, faceTemplate)
            onComplete()
        }
    }

    fun registerNewUser(name: String, position: String, role: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            val newUser = User(name = name, position = position, role = role)
            repository.insertUser(newUser)
            onComplete()
        }
    }
}

class AttendanceViewModelFactory(
    private val application: Application,
    private val repository: AppRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AttendanceViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AttendanceViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
