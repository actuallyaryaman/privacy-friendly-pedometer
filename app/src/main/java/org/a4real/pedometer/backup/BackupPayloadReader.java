package org.a4real.pedometer.backup;

import android.util.JsonReader;
import android.util.JsonToken;

import java.io.IOException;
import java.io.StringReader;
import java.util.LinkedHashSet;
import java.util.Set;

public final class BackupPayloadReader {

    private static final int MAX_STRING_SET_ITEMS = 256;
    private static final int MAX_STRING_SET_ITEM_CHARS = 4096;
    private static final int MAX_STRING_SET_TOTAL_CHARS = 65536;

    public interface PreferenceCallback {
        void onBooleanPreference(String key, boolean value) throws IOException;

        void onStringPreference(String key, String value) throws IOException;

        void onLongPreference(String key, long value) throws IOException;

        void onStringSetPreference(String key, Set<String> value) throws IOException;

        void onTutorialBooleanPreference(String key, boolean value) throws IOException;
    }

    private BackupPayloadReader() {
    }

    public static void read(String payload,
                            BackupDatabaseReader.RowCallback stepCountRows,
                            BackupDatabaseReader.RowCallback trainingRows,
                            BackupDatabaseReader.RowCallback walkingModeRows,
                            PreferenceCallback preferenceCallback) throws IOException {
        if (payload == null) {
            throw new IllegalArgumentException("payload == null");
        }
        if (stepCountRows == null) {
            throw new IllegalArgumentException("stepCountRows == null");
        }
        if (trainingRows == null) {
            throw new IllegalArgumentException("trainingRows == null");
        }
        if (walkingModeRows == null) {
            throw new IllegalArgumentException("walkingModeRows == null");
        }
        if (preferenceCallback == null) {
            throw new IllegalArgumentException("preferenceCallback == null");
        }

        validate(payload);
        readPayload(payload, stepCountRows, trainingRows, walkingModeRows, preferenceCallback);
    }

    private static void validate(String payload) throws IOException {
        JsonReader reader = new JsonReader(new StringReader(payload));
        reader.setLenient(false);

        boolean stepCount = false;
        boolean trainings = false;
        boolean walkingMode = false;
        boolean preferences = false;
        boolean tutorialPreferences = false;

        try {
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                switch (name) {
                    case "database_stepCount":
                        if (stepCount) {
                            throw duplicateSection(name);
                        }
                        stepCount = true;
                        break;
                    case "database_trainings":
                        if (trainings) {
                            throw duplicateSection(name);
                        }
                        trainings = true;
                        break;
                    case "database_walkingMode":
                        if (walkingMode) {
                            throw duplicateSection(name);
                        }
                        walkingMode = true;
                        break;
                    case "preferences":
                        if (preferences) {
                            throw duplicateSection(name);
                        }
                        preferences = true;
                        break;
                    case "tutorial_preferences":
                        if (tutorialPreferences) {
                            throw duplicateSection(name);
                        }
                        tutorialPreferences = true;
                        break;
                    default:
                        throw new IOException("Unknown section: " + name);
                }
                reader.skipValue();
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IOException("Trailing content");
            }
        } catch (IllegalStateException e) {
            throw new IOException("Malformed payload", e);
        }

        if (!stepCount) {
            throw new IOException("Missing section: database_stepCount");
        }
        if (!trainings) {
            throw new IOException("Missing section: database_trainings");
        }
        if (!walkingMode) {
            throw new IOException("Missing section: database_walkingMode");
        }
    }

    private static void readPayload(String payload,
                                    BackupDatabaseReader.RowCallback stepCountRows,
                                    BackupDatabaseReader.RowCallback trainingRows,
                                    BackupDatabaseReader.RowCallback walkingModeRows,
                                    PreferenceCallback preferenceCallback) throws IOException {
        JsonReader reader = new JsonReader(new StringReader(payload));
        reader.setLenient(false);

        try {
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                switch (name) {
                    case "database_stepCount":
                        BackupDatabaseReader.readDatabaseStepCount(reader, stepCountRows);
                        break;
                    case "database_trainings":
                        BackupDatabaseReader.readDatabaseTrainings(reader, trainingRows);
                        break;
                    case "database_walkingMode":
                        BackupDatabaseReader.readDatabaseWalkingMode(reader, walkingModeRows);
                        break;
                    case "preferences":
                        readPreferences(reader, preferenceCallback);
                        break;
                    case "tutorial_preferences":
                        readTutorialPreferences(reader, preferenceCallback);
                        break;
                    default:
                        throw new IOException("Unknown section: " + name);
                }
            }
            reader.endObject();
        } catch (IllegalStateException e) {
            throw new IOException("Malformed payload", e);
        }
    }

    private static void readPreferences(JsonReader reader, PreferenceCallback callback) throws IOException {
        require(reader, JsonToken.BEGIN_OBJECT, "preferences object");
        reader.beginObject();

        while (reader.hasNext()) {
            String key = reader.nextName();
            if (isBooleanPreference(key)) {
                require(reader, JsonToken.BOOLEAN, "preference " + key);
                callback.onBooleanPreference(key, reader.nextBoolean());
            } else if (isStringPreference(key)) {
                require(reader, JsonToken.STRING, "preference " + key);
                callback.onStringPreference(key, reader.nextString());
            } else if (isLongPreference(key)) {
                require(reader, JsonToken.NUMBER, "preference " + key);
                try {
                    callback.onLongPreference(key, reader.nextLong());
                } catch (NumberFormatException e) {
                    throw new IOException("Preference " + key + " must be a long", e);
                }
            } else if ("org.secuso.privacyfriendlyactivitytracker.pref.motivation_alert_texts".equals(key)) {
                readStringSet(reader, key, callback);
            } else {
                reader.skipValue();
            }
        }

        reader.endObject();
    }

    private static void readTutorialPreferences(JsonReader reader, PreferenceCallback callback) throws IOException {
        require(reader, JsonToken.BEGIN_OBJECT, "tutorial_preferences object");
        reader.beginObject();

        while (reader.hasNext()) {
            String key = reader.nextName();
            if ("IsFirstTimeLaunch".equals(key)) {
                require(reader, JsonToken.BOOLEAN, "preference " + key);
                callback.onTutorialBooleanPreference(key, reader.nextBoolean());
            } else {
                reader.skipValue();
            }
        }

        reader.endObject();
    }

    private static void readStringSet(JsonReader reader, String key, PreferenceCallback callback)
            throws IOException {
        require(reader, JsonToken.BEGIN_ARRAY, "preference " + key);
        reader.beginArray();

        Set<String> values = new LinkedHashSet<>();
        int total = 0;
        while (reader.hasNext()) {
            require(reader, JsonToken.STRING, "preference " + key);
            String value = reader.nextString();
            if (value.length() > MAX_STRING_SET_ITEM_CHARS) {
                throw new IOException("Preference " + key + " item is too large");
            }
            total += value.length();
            if (total > MAX_STRING_SET_TOTAL_CHARS) {
                throw new IOException("Preference " + key + " is too large");
            }
            if (!values.contains(value) && values.size() >= MAX_STRING_SET_ITEMS) {
                throw new IOException("Preference " + key + " has too many values");
            }
            values.add(value);
        }

        reader.endArray();
        callback.onStringSetPreference(key, values);
    }

    private static boolean isBooleanPreference(String key) {
        switch (key) {
            case "org.secuso.privacyfriendlyactivitytracker.pref.step_counter_enabled":
            case "org.secuso.privacyfriendlyactivitytracker.pref.use_wake_lock":
            case "org.secuso.privacyfriendlyactivitytracker.pref.use_wake_lock_during_training":
            case "org.secuso.privacyfriendlyactivitytracker.pref.show_velocity":
            case "org.secuso.privacyfriendlyactivitytracker.pref.permanent_notification_show_steps":
            case "org.secuso.privacyfriendlyactivitytracker.pref.permanent_notification_show_distance":
            case "org.secuso.privacyfriendlyactivitytracker.pref.permanent_notification_show_calories":
            case "org.secuso.privacyfriendlyactivitytracker.pref.motivation_alert_enabled":
                return true;
            default:
                return false;
        }
    }

    private static boolean isStringPreference(String key) {
        switch (key) {
            case "org.secuso.privacyfriendlyactivitytracker.pref.unit_of_length":
            case "org.secuso.privacyfriendlyactivitytracker.pref.unit_of_energy":
            case "org.secuso.privacyfriendlyactivitytracker.pref.accelerometer_threshold":
            case "org.secuso.privacyfriendlyactivitytracker.pref.accelerometer_step_threshold":
            case "org.secuso.privacyfriendlyactivitytracker.pref.daily_step_goal":
            case "org.secuso.privacyfriendlyactivitytracker.pref.weight":
            case "org.secuso.privacyfriendlyactivitytracker.pref.gender":
            case "org.secuso.privacyfriendlyactivitytracker.pref.motivation_alert_criterion":
                return true;
            default:
                return false;
        }
    }

    private static boolean isLongPreference(String key) {
        switch (key) {
            case "org.secuso.privacyfriendlyactivitytracker.pref.motivation_alert_time":
            case "org.secuso.privacyfriendlyactivitytracker.pref.distance_measurement_start_timestamp":
                return true;
            default:
                return false;
        }
    }

    private static IOException duplicateSection(String name) {
        return new IOException("Duplicate section: " + name);
    }

    private static void require(JsonReader reader, JsonToken token, String what) throws IOException {
        if (reader.peek() != token) {
            throw new IOException("Expected " + what);
        }
    }
}
