package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppDatabase
import com.example.data.AppRepository
import com.example.ui.AttendanceViewModel
import com.example.ui.AttendanceViewModelFactory
import com.example.ui.MainAttendanceApp
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // 1. Initialize DB and Repositories
        val database = AppDatabase.getDatabase(applicationContext)
        val repository = AppRepository(database.attendanceDao())
        
        // 2. Instantiate ViewModel using customized factory
        val factory = AttendanceViewModelFactory(application, repository)
        val viewModel = ViewModelProvider(this, factory)[AttendanceViewModel::class.java]
        
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAttendanceApp(viewModel = viewModel)
            }
        }
    }
}
