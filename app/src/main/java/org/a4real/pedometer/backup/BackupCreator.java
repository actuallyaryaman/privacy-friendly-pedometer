package org.a4real.pedometer.backup;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.util.JsonWriter;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.sqlite.db.SupportSQLiteDatabase;

import org.a4real.pedometer.PFAPedometerApplication;
import org.a4real.pedometer.persistence.StepCountDbHelper;
import org.a4real.pedometer.persistence.TrainingDbHelper;
import org.a4real.pedometer.persistence.WalkingModeDbHelper;
import org.a4real.pedometer.tutorial.PrefManager;
import org.secuso.privacyfriendlybackup.api.backup.DatabaseUtil;
import org.secuso.privacyfriendlybackup.api.backup.PreferenceUtil;
import org.secuso.privacyfriendlybackup.api.pfa.IBackupCreator;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;


public class BackupCreator implements IBackupCreator {

    private static final List<String> UPSTREAM_BOOLEAN_PREFERENCES = Arrays.asList(
            "org.secuso.privacyfriendlyactivitytracker.pref.step_counter_enabled",
            "org.secuso.privacyfriendlyactivitytracker.pref.use_wake_lock",
            "org.secuso.privacyfriendlyactivitytracker.pref.use_wake_lock_during_training",
            "org.secuso.privacyfriendlyactivitytracker.pref.show_velocity",
            "org.secuso.privacyfriendlyactivitytracker.pref.permanent_notification_show_steps",
            "org.secuso.privacyfriendlyactivitytracker.pref.permanent_notification_show_distance",
            "org.secuso.privacyfriendlyactivitytracker.pref.permanent_notification_show_calories",
            "org.secuso.privacyfriendlyactivitytracker.pref.motivation_alert_enabled"
    );

    private static final List<String> UPSTREAM_STRING_PREFERENCES = Arrays.asList(
            "org.secuso.privacyfriendlyactivitytracker.pref.unit_of_length",
            "org.secuso.privacyfriendlyactivitytracker.pref.unit_of_energy",
            "org.secuso.privacyfriendlyactivitytracker.pref.accelerometer_threshold",
            "org.secuso.privacyfriendlyactivitytracker.pref.accelerometer_step_threshold",
            "org.secuso.privacyfriendlyactivitytracker.pref.daily_step_goal",
            "org.secuso.privacyfriendlyactivitytracker.pref.weight",
            "org.secuso.privacyfriendlyactivitytracker.pref.gender",
            "org.secuso.privacyfriendlyactivitytracker.pref.motivation_alert_criterion"
    );

    private static final List<String> UPSTREAM_LONG_PREFERENCES = Arrays.asList(
            "org.secuso.privacyfriendlyactivitytracker.pref.motivation_alert_time",
            "org.secuso.privacyfriendlyactivitytracker.pref.distance_measurement_start_timestamp"
    );

    private static final String UPSTREAM_STRING_SET_PREFERENCE =
            "org.secuso.privacyfriendlyactivitytracker.pref.motivation_alert_texts";

    @Override
    public boolean writeBackup(@NonNull Context context, @NonNull OutputStream outputStream) {
        return writeBackup(context, outputStream, false);
    }

    public boolean writeUpstreamBackup(@NonNull Context context, @NonNull OutputStream outputStream) {
        return writeBackup(context, outputStream, true);
    }

    private boolean writeBackup(@NonNull Context context, @NonNull OutputStream outputStream, boolean upstreamTarget) {
        PFAPedometerApplication application = (PFAPedometerApplication) context.getApplicationContext();

        try (RestoreMaintenanceLease lease = RestoreMaintenanceLease.acquire(context)) {
            if (lease == null) {
                return false;
            }
            if (!lease.isJournalAbsent()) {
                return false;
            }

            // lock application, so no changes can be made as long as this backup is created
            // depending on the size of the application - this could take a bit
            application.lock();

            try {
                Log.d("PFA BackupCreator", "createBackup() started");

                OutputStreamWriter outputStreamWriter = new OutputStreamWriter(outputStream, Charset.forName("UTF-8"));
                JsonWriter writer = new JsonWriter(outputStreamWriter);
                writer.setIndent("");

                writer.beginObject();

                SupportSQLiteDatabase dataBase1 = DatabaseUtil.getSupportSQLiteOpenHelper(context, StepCountDbHelper.DATABASE_NAME).getReadableDatabase();

                Log.d("PFA BackupCreator", "Writing StepCount database");
                writer.name("database_stepCount");
                DatabaseUtil.writeDatabase(writer, dataBase1);
                dataBase1.close();


                SupportSQLiteDatabase dataBase2 = DatabaseUtil.getSupportSQLiteOpenHelper(context, TrainingDbHelper.DATABASE_NAME).getReadableDatabase();

                Log.d("PFA BackupCreator", "Writing Training database");
                writer.name("database_trainings");
                DatabaseUtil.writeDatabase(writer, dataBase2);
                dataBase2.close();

                SupportSQLiteDatabase dataBase3 = DatabaseUtil.getSupportSQLiteOpenHelper(context, WalkingModeDbHelper.DATABASE_NAME).getReadableDatabase();

                Log.d("PFA BackupCreator", "Writing WalkingMode database");
                writer.name("database_walkingMode");
                DatabaseUtil.writeDatabase(writer, dataBase3);
                dataBase3.close();


                Log.d("PFA BackupCreator", "Writing preferences");
                writer.name("preferences");
                SharedPreferences pref = PreferenceManager.getDefaultSharedPreferences(context);
                if (upstreamTarget) {
                    writeUpstreamPreferences(writer, pref);
                } else {
                    PreferenceUtil.writePreferences(writer, pref);
                }

                writer.name("tutorial_preferences");
                pref = context.getSharedPreferences(PrefManager.PREF_NAME, 0);
                if (upstreamTarget) {
                    writeUpstreamTutorialPreferences(writer, pref);
                } else {
                    PreferenceUtil.writePreferences(writer, pref);
                }

                writer.endObject();
                writer.close();

                Log.d("PFA BackupCreator", "Backup created successfully");
                return true;
            } finally {
                application.release();
            }
        } catch (Exception e) {
            Log.e("PFA BackupCreator", "Error occurred", e);
            e.printStackTrace();
            return false;
        }
    }

    private static void writeUpstreamPreferences(JsonWriter writer, SharedPreferences pref) throws IOException {
        writer.beginObject();

        for (Map.Entry<String, ?> entry : pref.getAll().entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (UPSTREAM_BOOLEAN_PREFERENCES.contains(key)) {
                if (value instanceof Boolean) {
                    writer.name(key).value(((Boolean) value).booleanValue());
                }
            } else if (UPSTREAM_STRING_PREFERENCES.contains(key)) {
                if (value instanceof String) {
                    writer.name(key).value((String) value);
                }
            } else if (UPSTREAM_LONG_PREFERENCES.contains(key)) {
                if (value instanceof Long) {
                    writer.name(key).value(((Long) value).longValue());
                }
            } else if (UPSTREAM_STRING_SET_PREFERENCE.equals(key)) {
                writeUpstreamStringSet(writer, key, value);
            }
        }

        writer.endObject();
    }

    private static void writeUpstreamStringSet(JsonWriter writer, String key, Object value) throws IOException {
        if (!(value instanceof Set)) {
            return;
        }

        Set<?> values = (Set<?>) value;
        for (Object item : values) {
            if (!(item instanceof String)) {
                return;
            }
        }

        writer.name(key);
        writer.beginArray();
        for (Object item : values) {
            writer.value((String) item);
        }
        writer.endArray();
    }

    private static void writeUpstreamTutorialPreferences(JsonWriter writer, SharedPreferences pref) throws IOException {
        writer.beginObject();

        Object firstTimeLaunch = pref.getAll().get("IsFirstTimeLaunch");
        if (firstTimeLaunch instanceof Boolean) {
            writer.name("IsFirstTimeLaunch").value(((Boolean) firstTimeLaunch).booleanValue());
        }

        writer.endObject();
    }
}
