package com.example

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.example.receiver.ReminderReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Presensi Desa", appName)
  }

  @Test
  fun `verify shared preferences save reminder settings correctly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sharedPref: SharedPreferences = context.getSharedPreferences("PresensiDesaPrefs", Context.MODE_PRIVATE)

    sharedPref.edit()
      .putBoolean("daily_reminder_enabled", true)
      .putString("daily_reminder_time", "07:30")
      .putInt("active_user_id", 42)
      .putString("active_user_name", "Supardi")
      .apply()

    assertTrue(sharedPref.getBoolean("daily_reminder_enabled", false))
    assertEquals("07:30", sharedPref.getString("daily_reminder_time", ""))
    assertEquals(42, sharedPref.getInt("active_user_id", -1))
    assertEquals("Supardi", sharedPref.getString("active_user_name", ""))
  }

  @Test
  fun `verify receiver receives intent without throwing exception`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val receiver = ReminderReceiver()
    val intent = Intent(context, ReminderReceiver::class.java)

    // Trigger receiver with simple empty params - should complete gracefully without issues
    try {
      receiver.onReceive(context, intent)
    } catch (e: Exception) {
      org.junit.Assert.fail("Receiver threw exception on trigger: " + e.message)
    }
  }
}
