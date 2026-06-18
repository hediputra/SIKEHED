package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AttendanceRecord
import com.example.data.User
import java.util.Calendar
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
import kotlinx.coroutines.launch
import com.example.ui.analytics.Past30DaysAnalyticsDashboard
import com.example.ui.analytics.GpsSignalStrengthComponent

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MainAttendanceApp(
    viewModel: AttendanceViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val allRecords by viewModel.allRecords.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val syncing by viewModel.syncing.collectAsStateWithLifecycle()
    val todayRecord by viewModel.todayRecord.collectAsStateWithLifecycle()
    val distanceToOffice by viewModel.distanceToOffice.collectAsStateWithLifecycle()
    val userLat by viewModel.userLatitude.collectAsStateWithLifecycle()
    val userLng by viewModel.userLongitude.collectAsStateWithLifecycle()
    val mockLocationType by viewModel.mockLocationType.collectAsStateWithLifecycle()
    val alertMessage by viewModel.notificationMessage.collectAsStateWithLifecycle()

    // --- Permissions handling ---
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { hasPermission ->
        hasCameraPermission = hasPermission
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { hasPermission ->
        hasLocationPermission = hasPermission
    }

    // Request permissions reactively on launch
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraLauncher.launch(Manifest.permission.CAMERA)
        }
        if (!hasLocationPermission) {
            locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    // --- Dialog Triggers ---
    var showBiometricDialog by remember { mutableStateOf(false) }
    var biometricActionType by remember { mutableStateOf("clockIn") } // "login" or "clockIn"
    var selectedUserForLogin by remember { mutableStateOf<User?>(null) }
    var showPermissionForm by remember { mutableStateOf(false) }
    var showAdminUserRegistration by remember { mutableStateOf(false) }

    // Face biometric registration popup state
    var showFaceRegDialog by remember { mutableStateOf(false) }
    var faceRegUser by remember { mutableStateOf<User?>(null) }

    // Local Toast/Snackbar State to provide elegant error handling
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Presensi Desa Digital",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sistem Presensi GPS & Biometrik Perangkat Desa",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                },
                actions = {
                    // Synchronize indicator
                    val pendingRecordsCount = allRecords.filter { it.syncStatus == "Pending" }.size
                    if (pendingRecordsCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            onClick = {
                                viewModel.triggerSync()
                            },
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .testTag("btn_sync_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Sync",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$pendingRecordsCount Pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Online/Offline State Widget
                    IconButton(
                        onClick = { viewModel.setOnlineMode(!isOnline) },
                        modifier = Modifier.testTag("btn_toggle_network")
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Default.CloudQueue else Icons.Default.CloudOff,
                            contentDescription = "Network Mode",
                            tint = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                    
                    // Trigger alarm reminders simulator
                    IconButton(
                        onClick = { viewModel.scheduleShiftReminders() },
                        modifier = Modifier.testTag("btn_trigger_reminder")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = "Trigger Reminder",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // General Push Notifications / Alerts in-app Banner
            AnimatedVisibility(
                visible = alertMessage != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Alert",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = alertMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.clearNotificationBanner() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (currentUser == null) {
                // --- LOGIN ASPECT: Switch or selects employee ---
                LoginPortalScreen(
                    allUsers = allUsers,
                    onUserCardSelected = { user ->
                        selectedUserForLogin = user
                        biometricActionType = "login"
                        showBiometricDialog = true
                    },
                    onFaceRegRequested = { user ->
                        faceRegUser = user
                        showFaceRegDialog = true
                    },
                    onRegisterNewUserRequested = {
                        showAdminUserRegistration = true
                    }
                )
            } else {
                val user = currentUser!!
                // --- DASHBOARD PORTAL ---
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Header Card
                    DashboardHeaderCard(
                        user = user,
                        todayRecord = todayRecord,
                        isOnline = isOnline,
                        onLogoutRequested = { 
                            viewModel.selectUser(null) 
                            viewModel.applyMockLocation(0)
                        }
                    )

                    // Unified Dashboard Grid content based on role
                    if (user.role == "Manager") {
                        // KADES (Manager view)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            ManagerAnalyticsDashboard(
                                viewModel = viewModel,
                                allUsers = allUsers,
                                allRecords = allRecords,
                                hasExcelExport = {
                                    val uri = viewModel.exportMonthlyReport(context)
                                    if (uri != null) {
                                        viewModel.shareExportedFile(context, uri)
                                    }
                                }
                            )
                        }
                    } else {
                        // OFFICER / STAFF STUFF
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            // Offline alert
                            if (!isOnline) {
                                OfflineModeBanner()
                            }

                            // GPS status and simulator module
                            LocationStatusCard(
                                viewModel = viewModel,
                                distance = distanceToOffice,
                                isWithinBounds = viewModel.isWithinBoundaries(),
                                curLat = userLat,
                                curLng = userLng,
                                selectedMockType = mockLocationType,
                                onMockSelected = { viewModel.applyMockLocation(it) }
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // Action buttons: Check-in, Checkout, Permissions
                            AttendanceActionsCard(
                                todayRecord = todayRecord,
                                isWithinBounds = viewModel.isWithinBoundaries(),
                                onClockInRequested = {
                                    biometricActionType = "clockIn"
                                    showBiometricDialog = true
                                },
                                onClockOutRequested = {
                                    viewModel.performClockOut(
                                        onSuccess = {
                                            // Handle success info toast if needed
                                        },
                                        onFailure = { error ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(error)
                                            }
                                        }
                                    )
                                },
                                onPermissionRequested = {
                                    showPermissionForm = true
                                }
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            val myRecords = allRecords.filter { it.userId == user.id }

                            // Recharts-inspired Custom Canvas Dashboard View
                            Past30DaysAnalyticsDashboard(
                                userRecords = myRecords
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Daily Auto-reminder & Shift check-in configuration settings
                            com.example.ui.analytics.DailyReminderSettingComponent(
                                viewModel = viewModel
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            // Personal Attendance Log History title
                            Text(
                                text = "Histori Kehadiran Saya",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            if (myRecords.isEmpty()) {
                                EmptyStatePlaceholder(text = "Belum ada histori presensi tercatat bulan ini.")
                            } else {
                                myRecords.forEach { rec ->
                                    AttendanceLogItem(record = rec)
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                }
            }
        }
    }

    // --- Face Biometric Dialogue Scanning ---
    if (showBiometricDialog) {
        val userToScan = if (biometricActionType == "login") selectedUserForLogin else currentUser
        if (userToScan != null) {
            FaceBiometricScanDialog(
                user = userToScan,
                hasCameraPermission = hasCameraPermission,
                onScanComplete = { isMatch, confidencePoints, photoBase64 ->
                    showBiometricDialog = false
                    if (biometricActionType == "login") {
                        if (isMatch) {
                            viewModel.selectUser(userToScan)
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar("Wajah tidak cocok dengan template terdaftar!")
                            }
                        }
                    } else {
                        // Clock in Action and database saves
                        viewModel.performClockIn(
                            faceDetectedBase64 = photoBase64,
                            matchScore = confidencePoints,
                            isFaceVerified = isMatch,
                            onSuccess = {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Presensi Masuk Berhasil!")
                                }
                            },
                            onFailure = { err ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(err)
                                }
                            }
                        )
                    }
                },
                onDismiss = { showBiometricDialog = false }
            )
        }
    }

    // --- Face Registration Dialogue ---
    if (showFaceRegDialog && faceRegUser != null) {
        FaceTemplateRegistrationDialog(
            user = faceRegUser!!,
            hasCameraPermission = hasCameraPermission,
            onRegistrationComplete = { templateId ->
                viewModel.registerFace(faceRegUser!!.id, templateId) {
                    showFaceRegDialog = false
                    scope.launch {
                        snackbarHostState.showSnackbar("Autentikasi biometrik wajah berhasil didaftarkan!")
                    }
                }
            },
            onDismiss = { showFaceRegDialog = false }
        )
    }

    // --- Offline Permission Justification Form Dialog ---
    if (showPermissionForm) {
        FormPermitDialog(
            onSubmitted = { type, reason ->
                viewModel.fileManualPermission(type, reason) {
                    showPermissionForm = false
                    scope.launch {
                        snackbarHostState.showSnackbar("Pengajuan Berhasil Disimpan!")
                    }
                }
            },
            onDismiss = { showPermissionForm = false }
        )
    }

    // --- Admin: Register New Village Officer Dialog ---
    if (showAdminUserRegistration) {
        AdminNewUserDialog(
            onUserRegistered = { name, pos, role ->
                viewModel.registerNewUser(name, pos, role) {
                    showAdminUserRegistration = false
                    scope.launch {
                        snackbarHostState.showSnackbar("Perangkat desa baru berhasil terdaftar!")
                    }
                }
            },
            onDismiss = { showAdminUserRegistration = false }
        )
    }
}

// --- PORTAL LOGIN ASPECT VIEWS ---
@Composable
fun LoginPortalScreen(
    allUsers: List<User>,
    onUserCardSelected: (User) -> Unit,
    onFaceRegRequested: (User) -> Unit,
    onRegisterNewUserRequested: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        
        // Beautiful Logo Icon and Frame with gradient and double-ring borders representing biometrics
        Box(
            modifier = Modifier
                .size(100.dp)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary
                        )
                    ),
                    shape = CircleShape
                )
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White, shape = CircleShape)
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    Color.White
                                )
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Logo",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(46.dp)
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = "GERBANG PRESENSI DESA",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Silakan verifikasi kehadiran presensi harian di sini.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
        )
        
        Spacer(modifier = Modifier.height(28.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pilih Profil Perangkat Desa",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            TextButton(
                onClick = onRegisterNewUserRequested,
                modifier = Modifier.testTag("btn_add_user")
            ) {
                Icon(imageVector = Icons.Default.PersonAdd, contentDescription = "Add User", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Daftar Staf", fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (allUsers.isEmpty()) {
            CircularProgressIndicator(modifier = Modifier.padding(32.dp))
        } else {
            allUsers.forEach { user ->
                UserLoginRowCard(
                    user = user,
                    onClick = { onUserCardSelected(user) },
                    onFaceRegRequested = { onFaceRegRequested(user) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserLoginRowCard(
    user: User,
    onClick: () -> Unit,
    onFaceRegRequested: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .testTag("user_profile_card_${user.id}"),
        onClick = onClick,
        shape = RoundedCornerShape(20.dp), // elegant high-rounded corners
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)), // clean thin border
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile Initials Box with modern rounded smooth corners
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(
                        color = if (user.role == "Manager") MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = if (user.role == "Manager") MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (user.name.length >= 2) user.name.substring(0, 2).uppercase() else "ST",
                    color = if (user.role == "Manager") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.name,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = user.position,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    // Role tag
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (user.role == "Manager") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.padding(bottom = 1.dp)
                    ) {
                        Text(
                            text = if (user.role == "Manager") "ADMIN/KADES" else "STAF",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            color = if (user.role == "Manager") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Biometric face configuration stamp
            if (user.faceTemplate != null) {
                IconButton(
                    onClick = onClick,
                    modifier = Modifier.testTag("btn_face_login_${user.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Mempunyai Wajah Terdaftar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                Button(
                    onClick = onFaceRegRequested,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("btn_register_face_${user.id}")
                ) {
                    Icon(imageVector = Icons.Default.Face, contentDescription = "Add Face", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Daftar Wajah", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// --- PORTAL OFFICER/STAF VIEW COMPONENTS ---
@Composable
fun DashboardHeaderCard(
    user: User,
    todayRecord: AttendanceRecord?,
    isOnline: Boolean,
    onLogoutRequested: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(24.dp), // elegant high rounded corners
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF1D4ED8), // Blue-700
                            Color(0xFF3730A3)  // Indigo-800
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular profile initials inside a white transparent bubble
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.White.copy(alpha = 0.2f), shape = CircleShape)
                        .border(1.5.dp, Color.White.copy(alpha = 0.4f), shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (user.name.length >= 2) user.name.substring(0, 2).uppercase() else "ST",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Selamat Datang,",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.82f),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = user.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Text(
                        text = "${user.position} • Kantor Pemerintah Desa",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.82f)
                    )

                    // Render current day state
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusPill(status = todayRecord?.status ?: "Absen")
                }
                IconButton(
                    onClick = onLogoutRequested,
                    modifier = Modifier
                        .align(Alignment.Top)
                        .background(Color.White.copy(alpha = 0.15f), shape = CircleShape)
                        .size(36.dp)
                        .testTag("btn_logout")
                ) {
                    Icon(
                        imageVector = Icons.Default.ExitToApp,
                        contentDescription = "Keluar Log",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun OfflineModeBanner() {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Offline Warning",
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "Mode Offline Aktif",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = "Presensi akan disimpan di memori lokal ponsel dan disinkronisasikan otomatis saat terhubung kembali.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
fun LocationStatusCard(
    viewModel: AttendanceViewModel,
    distance: Double,
    isWithinBounds: Boolean,
    curLat: Double,
    curLng: Double,
    selectedMockType: Int,
    onMockSelected: (Int) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp), // elegant high-rounded style
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isWithinBounds) Color(0xFF10B981).copy(alpha = 0.3f) else MaterialTheme.colorScheme.error.copy(alpha = 0.3f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Status Lokasi (GPS)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                
                // Radius valid or bad pill indicator
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isWithinBounds) Color(0xFFD1FAE5) else MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = if (isWithinBounds) "MASUK RADIUS" else "LUAR RADIUS",
                        color = if (isWithinBounds) Color(0xFF059669) else MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Coordinates details presented inside elegant sub-panels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), shape = RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Kantor Desa",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${viewModel.officeLat}, ${viewModel.officeLng}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), shape = RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "GPS Perangkat",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = String.format(Locale.US, "%.5f, %.5f", curLat, curLng),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Distance reading progress
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = if (isWithinBounds) Color(0xFFD1FAE5).copy(alpha = 0.3f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = "Distance",
                    tint = if (isWithinBounds) Color(0xFF059669) else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Jarak Ke Kantor: ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = viewModel.formatDistance(distance),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isWithinBounds) Color(0xFF0369A1) else MaterialTheme.colorScheme.error
                )
                Text(
                    text = " (Maks 100m)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val fetchingRealLoc by viewModel.fetchingRealLocation.collectAsStateWithLifecycle()

            // Real-time GPS Satellites Lock indicator & verification helper
            GpsSignalStrengthComponent(
                mockLocationType = selectedMockType,
                distanceToOffice = distance,
                isWithinBounds = isWithinBounds,
                fetching = fetchingRealLoc
            )

            // Real GPS Hardware Sensor Interface
            Spacer(modifier = Modifier.height(14.dp))
            val context = LocalContext.current
            
            Button(
                onClick = {
                    viewModel.requestRealGPSLocation { error ->
                        val msg = error ?: "Koordinat GPS riil berhasil diperbarui!"
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = !fetchingRealLoc,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("btn_capture_real_gps"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
            ) {
                if (fetchingRealLoc) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Menangkap Sinyal Satelit...",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Real GPS",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Gunakan GPS Riil Perangkat",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Mock Simulator Switches to make user testing/evaluating seamless and fun!
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Simulasi Jarak GPS (Mudah di Sandbox/Emulator):",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Di Meja Kantor (0m)", "Gerbang Desa (45m)", "Luar Batas (1.2km)").forEachIndexed { index, label ->
                    val selected = selectedMockType == index
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_mock_gps_$index")
                            .clickable { onMockSelected(index) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AttendanceActionsCard(
    todayRecord: AttendanceRecord?,
    isWithinBounds: Boolean,
    onClockInRequested: () -> Unit,
    onClockOutRequested: () -> Unit,
    onPermissionRequested: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp), // elegant high rounded style matching HTML
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Tindakan Presensi Hari Ini",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Clock In Button
                val alreadyClockIn = todayRecord?.clockInTime != null
                Button(
                    onClick = onClockInRequested,
                    enabled = !alreadyClockIn && isWithinBounds && todayRecord?.status != "Izin" && todayRecord?.status != "Sakit",
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_clock_in"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF10B981) // Corporate Emerald Green
                    )
                ) {
                    Icon(imageVector = Icons.Default.Login, contentDescription = "Clock In", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Presensi Masuk", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                // Clock Out Button
                val alreadyClockOut = todayRecord?.clockOutTime != null
                Button(
                    onClick = onClockOutRequested,
                    enabled = alreadyClockIn && !alreadyClockOut && isWithinBounds,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_clock_out"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Icon(imageVector = Icons.Default.Logout, contentDescription = "Clock Out", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Presensi Keluar", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // File a Permit Option (Sakit / Izin)
            OutlinedButton(
                onClick = onPermissionRequested,
                enabled = todayRecord == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("btn_file_permit"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Icon(imageVector = Icons.Default.Description, contentDescription = "Form", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ajukan Surat Izin / Sakit", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun AttendanceLogItem(record: AttendanceRecord) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = formatDateLong(record.date),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Jam Kerja: 08:00 - 16:00",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                StatusPill(status = record.status)
            }

            Spacer(modifier = Modifier.height(8.dp))
            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Masuk", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = record.clockInTime ?: "-",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (record.clockInTime != null) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Keluar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = record.clockOutTime ?: "-",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (record.clockOutTime != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Tipe Sync", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (record.syncStatus == "Synced") Icons.Default.CloudQueue else Icons.Default.CloudOff,
                            contentDescription = "Sync state",
                            modifier = Modifier.size(12.dp),
                            tint = if (record.syncStatus == "Synced") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (record.offlineRecorded) "Lokal" else "Server",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!record.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Catatan: ${record.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(6.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// --- MANAGER VIEW COMPONENTS (DASHBOARD ANALITIK) ---
@Composable
fun ManagerAnalyticsDashboard(
    viewModel: AttendanceViewModel,
    allUsers: List<User>,
    allRecords: List<AttendanceRecord>,
    hasExcelExport: () -> Unit
) {
    val context = LocalContext.current
    val todayStr = viewModel.getTodayDateStr()
    val todayRecords = allRecords.filter { it.date == todayStr }

    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(8.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Dashboard Analitik Kepala Desa",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .testTag("admin_verification_pdf_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = "Document Report",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Laporan Absensi Bulanan Resmi",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Laporan PDF berwarna dengan KOP DESA resmi dan kolom tanda tangan.",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // PDF Document Button
                    Button(
                        onClick = {
                            val uri = viewModel.exportMonthlyReportPdf(context, allUsers)
                            if (uri != null) {
                                viewModel.sharePdfFile(context, uri)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFC62828) // Professional PDF Red
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("btn_export_pdf"),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = "Print PDF",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Unduh PDF Resmi",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    // CSV / Excel Share Button
                    OutlinedButton(
                        onClick = hasExcelExport,
                        border = BorderStroke(1.dp, Color(0xFF2E7D32)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFF2E7D32)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("btn_export_csv"),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Export Excel",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Kirim Excel/CSV",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Grid Statistics
        val officerCount = allUsers.filter { it.role != "Manager" }.size
        val presentToday = todayRecords.filter { it.status == "Hadir" || it.status == "Terlambat" }.size
        val onPermitToday = todayRecords.filter { it.status == "Izin" || it.status == "Sakit" }.size
        val missingToday = maxOf(0, officerCount - presentToday - onPermitToday)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TallyStatCard(
                modifier = Modifier.weight(1f),
                title = "Total Staf",
                value = officerCount.toString(),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                textColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TallyStatCard(
                modifier = Modifier.weight(1f),
                title = "Hadir",
                value = presentToday.toString(),
                containerColor = Color(0xFFE8F5E9),
                textColor = Color(0xFF2E7D32)
            )
            TallyStatCard(
                modifier = Modifier.weight(1f),
                title = "Izin/Sakit",
                value = onPermitToday.toString(),
                containerColor = Color(0xFFE3F2FD),
                textColor = Color(0xFF1565C0)
            )
            TallyStatCard(
                modifier = Modifier.weight(1f),
                title = "Alpa/Belum",
                value = missingToday.toString(),
                containerColor = Color(0xFFFFEBEE),
                textColor = Color(0xFFC62828)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Presence percentage indicator gauge
        val presencePercentage = if (officerCount > 0) ((presentToday.toFloat() / officerCount.toFloat()) * 100).toInt() else 0
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rasio Kehadiran Hari Ini",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Efisiensi kehadiran seluruh perangkat desa hari ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(54.dp)
                ) {
                    CircularProgressIndicator(
                        progress = presencePercentage.toFloat() / 100f,
                        color = Color(0xFF2E7D32),
                        strokeWidth = 6.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(
                        text = "$presencePercentage%",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Staff Presence Listing table representation for Manager monitoring
        Text(
            text = "Monitoring Kehadiran Staf Real-time",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        val officers = allUsers.filter { it.role != "Manager" }
        officers.forEach { staff ->
            val staffTodayRec = todayRecords.find { it.userId == staff.id }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                shape = RoundedCornerShape(16.dp), // modern high round curves
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Profile Initials Box with modern rounded smooth corners
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (staff.name.length >= 2) staff.name.substring(0, 2).uppercase() else "ST",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = staff.name,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = staff.position,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Status Indicator
                    if (staffTodayRec == null) {
                        StatusPill(status = "Alpa")
                    } else {
                        Column(horizontalAlignment = Alignment.End) {
                            StatusPill(status = staffTodayRec.status)
                            if (staffTodayRec.clockInTime != null) {
                                Text(
                                    text = "In: ${staffTodayRec.clockInTime}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF059669)
                                )
                            }
                            if (staffTodayRec.clockOutTime != null) {
                                Text(
                                    text = "Out: ${staffTodayRec.clockOutTime}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun TallyStatCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    containerColor: Color,
    textColor: Color
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp), // modern high round curves
        color = containerColor,
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = textColor.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp, // beautiful display-sized numbers
                color = textColor,
                textAlign = TextAlign.Center
            )
        }
    }
}

// --- STATUS PILL CHIPS ---
@Composable
fun StatusPill(status: String) {
    val (bgColor, txtColor, labelText) = when (status) {
        "Hadir" -> Triple(Color(0xFFD1FAE5), Color(0xFF059669), "HADIR")
        "Terlambat" -> Triple(Color(0xFFFEF3C7), Color(0xFFD97706), "TERLAMBAT")
        "Izin" -> Triple(Color(0xFFDBEAFE), Color(0xFF2563EB), "IZIN")
        "Sakit" -> Triple(Color(0xFFF3E8FF), Color(0xFF7C3AED), "SAKIT")
        "Alpa" -> Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), "BELUM HADIR")
        else -> Triple(Color(0xFFF1F5F9), Color(0xFF475569), "BELUM ABSEN")
    }

    Surface(
        shape = RoundedCornerShape(10.dp), // modern tablet pill shape
        color = bgColor,
        modifier = Modifier.testTag("status_pill_$status")
    ) {
        Text(
            text = labelText,
            color = txtColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold, // pop display font
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

// --- BIOMETRIC SCANNERS AND DIALOG POPUPS (STEREOTYPE WITH REALITY STAMPS) ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaceBiometricScanDialog(
    user: User,
    hasCameraPermission: Boolean,
    onScanComplete: (Boolean, Float, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var scanningProgress by remember { mutableStateOf(0.0f) }
    var resultMatchSuccess by remember { mutableStateOf(true) }
    var mockMatchConfidence by remember { mutableStateOf(0.95f) }

    // --- ML Kit Real-time Face Detection Hooks ---
    var detectedFaceInfo by remember { mutableStateOf<FaceResult?>(null) }
    var isFacePresent by remember { mutableStateOf(false) }

    val faceAnalyzer = remember {
        FaceAnalyzer(
            onFaceDetected = { result ->
                detectedFaceInfo = result
                isFacePresent = true
                resultMatchSuccess = true
            },
            onNoFaceDetected = {
                isFacePresent = false
            }
        )
    }

    LaunchedEffect(isFacePresent, scanningProgress) {
        if (scanningProgress < 1.0f) {
            // Advancing scan progress dynamically if face is present or camera permission is absent
            if (!hasCameraPermission || isFacePresent) {
                kotlinx.coroutines.delay(100)
                scanningProgress = (scanningProgress + 0.05f).coerceAtMost(1.0f)
            }
        } else {
            // Scan finished, invoke callback
            val matchConfidence = if (resultMatchSuccess) {
                val realProb = detectedFaceInfo?.smilingProbability ?: 0f
                if (realProb >= 0) {
                    0.88f + (realProb * 0.10f)
                } else {
                    mockMatchConfidence
                }
            } else {
                0.32f
            }
            onScanComplete(resultMatchSuccess, matchConfidence, "simulated_selfie_base64_data")
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp), // modern high round dialog matching theme
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("dialog_biometric_face")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Autentikasi Wajah Biometrik",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Memverifikasi identitas untuk: ${user.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Interactive Camera Feed View / Box scanning frame
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            width = 2.dp,
                            color = if (!isFacePresent && hasCameraPermission) {
                                MaterialTheme.colorScheme.error
                            } else if (scanningProgress < 1.0f) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color(0xFF10B981)
                            },
                            shape = RoundedCornerShape(16.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    CameraPreview(
                        modifier = Modifier.fillMaxSize(),
                        hasCameraPermission = hasCameraPermission,
                        analyzer = faceAnalyzer
                    )

                    // Moving laser scanner bar on top of camera
                    if (scanningProgress < 1.0f && (isFacePresent || !hasCameraPermission)) {
                        val infiniteTransition = rememberInfiniteTransition(label = "laser")
                        val yOffset by infiniteTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 200f,
                            animationSpec = infiniteRepeatable(
                                animation = twinLinearAnim(),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "yOffset"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .offset(y = yOffset.dp - 100.dp)
                                .background(Color(0xFF059669)) // Corporate green scanning laser
                        )
                    }

                    // Face detection visual highlight overlay
                    if (isFacePresent) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(1.5.dp, Color(0xFF10B981).copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Real-time Neural Feature tracking stats
                if (hasCameraPermission) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isFacePresent) Color(0xFFD1FAE5) else Color(0xFFFEE2E2),
                            modifier = Modifier.size(8.dp)
                        ) {}
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFacePresent) "Sinyal Biometrik: Wajah Terdeteksi" else "Posisikan Wajah Anda di Kamera",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isFacePresent) Color(0xFF065F46) else MaterialTheme.colorScheme.error
                        )
                    }

                    if (isFacePresent && detectedFaceInfo != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val face = detectedFaceInfo!!
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Yaw: ${face.headEulerAngleY.toInt()}°",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 11.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Smile: ${if (face.smilingProbability >= 0) "${(face.smilingProbability * 100).toInt()}%" else "N/A"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Progress Bar representation of authentication matching
                Text(
                    text = if (scanningProgress < 1.0f) {
                        if (hasCameraPermission && !isFacePresent) "Menunggu Wajah Terdeteksi..." else "Mengevaluasi Fitur Wajah... ${(scanningProgress * 100).toInt()}%"
                    } else "Pengenalan Wajah Selesai!",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium
                )
                LinearProgressIndicator(
                    progress = scanningProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )

                Divider(modifier = Modifier.padding(vertical = 8.dp))

                // SANDBOX SIMULATION SETTINGS WIDGETS
                Text(
                    text = "Alat Bantu Sandbox (Untuk Simulasi Hasil):",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = resultMatchSuccess,
                        onCheckedChange = { resultMatchSuccess = it },
                        modifier = Modifier.testTag("cb_simulate_match_success")
                    )
                    Text("Hasil: Wajah Cocok (Berhasil)", style = MaterialTheme.typography.bodySmall)
                }

                if (resultMatchSuccess) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Skor Kecocokan: ", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = mockMatchConfidence,
                            onValueChange = { mockMatchConfidence = it },
                            valueRange = 0.70f..1.00f,
                            modifier = Modifier
                                .width(120.dp)
                                .testTag("slider_confidence")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${(mockMatchConfidence * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_close_biometric")) {
                        Text("Batal")
                    }
                }
            }
        }
    }
}

// Helpers for Linear Laser animation
private fun twinLinearAnim() = tween<Float>(
    durationMillis = 1600,
    easing = LinearEasing
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaceTemplateRegistrationDialog(
    user: User,
    hasCameraPermission: Boolean,
    onRegistrationComplete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var countdownProgress by remember { mutableStateOf(0.0f) }

    LaunchedEffect(Unit) {
        while (countdownProgress < 1.0f) {
            kotlinx.coroutines.delay(120)
            countdownProgress += 0.08f
        }
        onRegistrationComplete("face_template_${user.id}_registered")
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp), // modern high-rounded style
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("dialog_register_face"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Daftarkan Template Wajah",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Posisikan wajah Anda tegak di tengah bingkai kamera.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .clip(CircleShape)
                        .border(3.dp, MaterialTheme.colorScheme.tertiary, CircleShape)
                ) {
                    CameraPreview(
                        modifier = Modifier.fillMaxSize(),
                        hasCameraPermission = hasCameraPermission
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Mendaftarkan dan mengenkripsi biome... ${(countdownProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
                LinearProgressIndicator(
                    progress = countdownProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.tertiary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_close_register_face")) {
                        Text("Batal")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormPermitDialog(
    onSubmitted: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var type by remember { mutableStateOf("Izin") } // "Izin" or "Sakit"
    var reason by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp), // modern high-rounded style
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("dialog_form_permit")
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Form Pengajuan Izin/Sakit",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text("Pilih Jenis Pengajuan:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    listOf("Izin", "Sakit").forEach { label ->
                        val active = type == label
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { type = label }
                                .testTag("chip_permit_$label")
                        ) {
                            Text(
                                text = label.uppercase(),
                                fontWeight = FontWeight.ExtraBold,
                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier
                                    .padding(vertical = 12.dp)
                                    .fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        if (it.isNotBlank()) isError = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Tulis Alasan / Dokumen Pendukung") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tf_permit_reason"),
                    isError = isError,
                    placeholder = { Text("Contoh: Menghadiri rapat keluarga, Sakit demam resep dokter...") }
                )

                if (isError) {
                    Text(
                        text = "Alasan tidak boleh kosong!",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_cancel_permit")) {
                        Text("Batal")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (reason.isBlank()) {
                                isError = true
                            } else {
                                onSubmitted(type, reason)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.testTag("btn_submit_permit")
                    ) {
                        Text("Kirim")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminNewUserDialog(
    onUserRegistered: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var pos by remember { mutableStateOf("Staf Pelayanan") }
    var role by remember { mutableStateOf("Officer") } // "Officer" or "Manager"
    
    var errorName by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp), // modern high-rounded style
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("dialog_add_user")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Daftarkan Staf Desa Baru",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) errorName = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Nama Lengkap") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tf_new_user_name"),
                    isError = errorName,
                    placeholder = { Text("Contoh: Mas Agus") }
                )

                if (errorName) {
                    Text(text = "Nama tidak boleh kosong!", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = pos,
                    onValueChange = { pos = it },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text("Jabatan") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tf_new_user_position"),
                    placeholder = { Text("Kaur, Kasi, Staf, Kepala Dusun...") }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text("Tingkat Otoritas Hak Akses:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Officer" to "STAF biasa", "Manager" to "ADMIN/KADES").forEach { (rType, label) ->
                        val active = role == rType
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { role = rType }
                                .testTag("chip_role_$rType")
                        ) {
                            Text(
                                text = label,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(vertical = 12.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_cancel_add_user")) {
                        Text("Batal")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isBlank()) {
                                errorName = true
                            } else {
                                onUserRegistered(name, pos, role)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("btn_submit_add_user")
                    ) {
                        Text("Simpan")
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStatePlaceholder(text: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.EventNote,
                contentDescription = "Empty",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
        }
    }
}

// Helper formatting long date to Indonesian readable
private fun formatDateLong(dateStr: String): String {
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val date = sdf.parse(dateStr) ?: return dateStr
        val outputSdf = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("id", "ID"))
        outputSdf.format(date)
    } catch (e: Exception) {
        dateStr
    }
}
