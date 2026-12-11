package org.a4real.pedometer.activities

import android.app.TimePickerDialog
import android.content.DialogInterface
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.preference.PreferenceManager
import android.text.format.DateFormat
import androidx.appcompat.app.AppCompatActivity
import org.a4real.pedometer.R
import org.a4real.pedometer.backup.RestoreStartupRecovery
import org.a4real.pedometer.home.NotificationSettingsBinding
import org.a4real.pedometer.home.NotificationSettingsView
import java.util.Calendar
import java.util.Date

class NotificationSettingsActivity : AppCompatActivity() {

    private lateinit var notificationView: NotificationSettingsView
    private lateinit var showStepsKey: String
    private lateinit var showDistanceKey: String
    private lateinit var showCaloriesKey: String
    private lateinit var motivationEnabledKey: String
    private lateinit var motivationTimeKey: String
    private lateinit var criterionKey: String
    private var timePicker: TimePickerDialog? = null
    private val prefs by lazy { PreferenceManager.getDefaultSharedPreferences(this) }

    private val preferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == motivationEnabledKey || key == motivationTimeKey) {
            PreferencesActivity.handleNotificationScheduleChanged(applicationContext)
        }
        if (key == showStepsKey || key == showDistanceKey || key == showCaloriesKey ||
            key == motivationEnabledKey || key == motivationTimeKey || key == criterionKey
        ) {
            refreshBinding()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (RestoreStartupRecovery.routeToSplashIfActive(this)) {
            return
        }
        setContentView(R.layout.activity_notification_settings)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        notificationView = findViewById(R.id.notificationSettingsView)
        showStepsKey = getString(R.string.pref_notification_permanent_show_steps)
        showDistanceKey = getString(R.string.pref_notification_permanent_show_distance)
        showCaloriesKey = getString(R.string.pref_notification_permanent_show_calories)
        motivationEnabledKey = getString(R.string.pref_notification_motivation_alert_enabled)
        motivationTimeKey = getString(R.string.pref_notification_motivation_alert_time)
        criterionKey = getString(R.string.pref_notification_motivation_alert_criterion)
        refreshBinding()
    }

    override fun onStart() {
        super.onStart()
        if (::notificationView.isInitialized) {
            prefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
        }
    }

    override fun onResume() {
        super.onResume()
        if (RestoreStartupRecovery.routeToSplashIfActive(this)) {
            return
        }
        refreshBinding()
    }

    override fun onStop() {
        timePicker?.dismiss()
        if (::notificationView.isInitialized) {
            prefs.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
        }
        super.onStop()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun refreshBinding() {
        if (!::notificationView.isInitialized) {
            return
        }
        val criterionEntries = resources.getStringArray(
            R.array.pref_keys_notification_motivation_alert_criterion,
        ).toList()
        val criterionValues = resources.getStringArray(
            R.array.pref_values_notification_motivation_alert_criterion,
        ).toList()
        val criterionValue = prefs.getString(criterionKey, "70") ?: "70"
        val criterionIndex = criterionValues.indexOf(criterionValue)
        notificationView.bindNotificationSettings(
            NotificationSettingsBinding(
                showSteps = prefs.getBoolean(showStepsKey, true),
                showDistance = prefs.getBoolean(showDistanceKey, false),
                showCalories = prefs.getBoolean(showCaloriesKey, false),
                motivationEnabled = prefs.getBoolean(motivationEnabledKey, false),
                timeSummary = DateFormat.getTimeFormat(this).format(
                    Date(prefs.getLong(motivationTimeKey, DEFAULT_TIME_MILLIS)),
                ),
                criterionSummary = if (criterionIndex >= 0) {
                    criterionEntries.getOrElse(criterionIndex) { "" }
                } else {
                    ""
                },
                criterionValue = criterionValue,
                criterionEntries = criterionEntries,
                criterionValues = criterionValues,
                onShowStepsChanged = { value -> writeBoolean(showStepsKey, value) },
                onShowDistanceChanged = { value -> writeBoolean(showDistanceKey, value) },
                onShowCaloriesChanged = { value -> writeBoolean(showCaloriesKey, value) },
                onMotivationEnabledChanged = { value ->
                    writeBoolean(motivationEnabledKey, value)
                },
                onTimeClicked = { showTimePicker() },
                onCriterionSelected = { value ->
                    if (canEdit()) {
                        prefs.edit().putString(criterionKey, value).apply()
                    }
                },
                onMotivationTextsClicked = {
                    if (canEdit()) {
                        startActivity(Intent(this, MotivationAlertTextsActivity::class.java))
                    }
                },
            ),
        )
    }

    private fun writeBoolean(key: String, value: Boolean) {
        if (canEdit()) {
            prefs.edit().putBoolean(key, value).apply()
        }
    }

    private fun showTimePicker() {
        if (timePicker != null || !canEdit()) {
            return
        }
        val calendar = Calendar.getInstance(resources.configuration.locale)
        calendar.timeInMillis = prefs.getLong(motivationTimeKey, DEFAULT_TIME_MILLIS)
        val dialog = TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                if (canEdit()) {
                    calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                    calendar.set(Calendar.MINUTE, minute)
                    prefs.edit().putLong(motivationTimeKey, calendar.timeInMillis).apply()
                }
            },
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            DateFormat.is24HourFormat(this),
        )
        dialog.setTitle(R.string.pref_title_notification_motivation_alert_time)
        dialog.setButton(DialogInterface.BUTTON_POSITIVE, getText(R.string.set), dialog)
        dialog.setOnDismissListener { timePicker = null }
        timePicker = dialog
        dialog.show()
    }

    private fun canEdit(): Boolean = !isFinishing && !RestoreStartupRecovery.routeToSplashIfActive(this)

    private companion object {
        const val DEFAULT_TIME_MILLIS = 64800000L
    }
}
