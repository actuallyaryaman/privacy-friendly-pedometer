package org.a4real.pedometer.backup;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteStatement;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class BackupStaging implements Closeable, BackupPayloadReader.PreferenceCallback {

    public static final int MAX_PREFERENCE_STRING_CHARS = 4096;
    public static final int MAX_STRING_SET_ITEMS = 256;
    public static final int MAX_STRING_SET_TOTAL_CHARS = 65536;

    private static final String CREATE_STEP_COUNT =
            "CREATE TABLE stepcount (" +
                    "_id INTEGER PRIMARY KEY, " +
                    "stepcount INTEGER, " +
                    "walking_mode INTEGER, " +
                    "timestamp INTEGER)";

    private static final String CREATE_TRAININGS =
            "CREATE TABLE trainings (" +
                    "_id INTEGER PRIMARY KEY, " +
                    "name TEXT, " +
                    "description TEXT, " +
                    "steps REAL, " +
                    "distance REAL, " +
                    "calories REAL, " +
                    "start REAL, " +
                    "end REAL, " +
                    "feeling REAL)";

    private static final String CREATE_WALKING_MODE =
            "CREATE TABLE walkingmode (" +
                    "_id INTEGER PRIMARY KEY, " +
                    "name TEXT, " +
                    "stepsize REAL, " +
                    "stepfrequency REAL, " +
                    "is_active BLOB, " +
                    "deleted BLOB)";

    private static final String INSERT_STEP_COUNT =
            "INSERT INTO stepcount (_id, stepcount, walking_mode, timestamp) VALUES (?, ?, ?, ?)";

    private static final String INSERT_TRAINING =
            "INSERT INTO trainings (_id, name, description, steps, distance, calories, start, end, feeling) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String INSERT_WALKING_MODE =
            "INSERT INTO walkingmode (_id, name, stepsize, stepfrequency, is_active, deleted) " +
                    "VALUES (?, ?, ?, ?, ?, ?)";

    private static final String[] STEP_COUNT_COLUMNS = {
            "_id", "stepcount", "walking_mode", "timestamp"
    };

    private static final String[] TRAINING_COLUMNS = {
            "_id", "name", "description", "steps", "distance", "calories", "start", "end", "feeling"
    };

    private static final String[] WALKING_MODE_COLUMNS = {
            "_id", "name", "stepsize", "stepfrequency", "is_active", "deleted"
    };

    private final File databaseFile;
    private final Preferences preferences = new Preferences();

    private SQLiteDatabase database;
    private SQLiteStatement insertStepCount;
    private SQLiteStatement insertTraining;
    private SQLiteStatement insertWalkingMode;
    private boolean closed;
    private boolean failed;

    public BackupStaging(Context context) throws IOException {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }

        File cacheDirectory = context.getCacheDir();
        if (cacheDirectory == null) {
            throw new IOException("Cache directory is unavailable");
        }

        try {
            databaseFile = File.createTempFile("pedometer-stage-", ".db", cacheDirectory);
        } catch (IOException e) {
            throw new IOException("Could not create staging database", e);
        }

        try {
            database = SQLiteDatabase.openOrCreateDatabase(databaseFile, null);
            database.execSQL(CREATE_STEP_COUNT);
            database.execSQL(CREATE_TRAININGS);
            database.execSQL(CREATE_WALKING_MODE);
            insertStepCount = database.compileStatement(INSERT_STEP_COUNT);
            insertTraining = database.compileStatement(INSERT_TRAINING);
            insertWalkingMode = database.compileStatement(INSERT_WALKING_MODE);
        } catch (RuntimeException e) {
            dispose();
            throw new IOException("Could not initialize staging database", e);
        }
    }

    public BackupDatabaseReader.RowCallback stepCountCallback() {
        return new BackupDatabaseReader.RowCallback() {
            @Override
            public void onRow(long id, Object[] values) throws IOException {
                insertStepCount(id, values);
            }
        };
    }

    public BackupDatabaseReader.RowCallback trainingCallback() {
        return new BackupDatabaseReader.RowCallback() {
            @Override
            public void onRow(long id, Object[] values) throws IOException {
                insertTraining(id, values);
            }
        };
    }

    public BackupDatabaseReader.RowCallback walkingModeCallback() {
        return new BackupDatabaseReader.RowCallback() {
            @Override
            public void onRow(long id, Object[] values) throws IOException {
                insertWalkingMode(id, values);
            }
        };
    }

    @Override
    public void onBooleanPreference(String key, boolean value) throws IOException {
        ensureOpen();
        preferences.booleans.put(key, value);
    }

    @Override
    public void onStringPreference(String key, String value) throws IOException {
        ensureOpen();
        if (value == null || value.length() > MAX_PREFERENCE_STRING_CHARS) {
            throw failure("Preference string is too large", null);
        }
        preferences.strings.put(key, value);
    }

    @Override
    public void onLongPreference(String key, long value) throws IOException {
        ensureOpen();
        preferences.longs.put(key, value);
    }

    @Override
    public void onStringSetPreference(String key, Set<String> value) throws IOException {
        ensureOpen();
        if (value == null || value.size() > MAX_STRING_SET_ITEMS) {
            throw failure("Preference string set is too large", null);
        }

        int total = 0;
        Set<String> copy = new LinkedHashSet<>();
        for (String item : value) {
            if (item == null || item.length() > MAX_PREFERENCE_STRING_CHARS) {
                throw failure("Preference string set item is too large", null);
            }
            total += item.length();
            if (total > MAX_STRING_SET_TOTAL_CHARS) {
                throw failure("Preference string set is too large", null);
            }
            copy.add(item);
        }

        preferences.stringSets.put(key, Collections.unmodifiableSet(copy));
    }

    @Override
    public void onTutorialBooleanPreference(String key, boolean value) throws IOException {
        ensureOpen();
        if ("IsFirstTimeLaunch".equals(key)) {
            preferences.firstTimeLaunch = value;
        }
    }

    public Cursor queryStepCount() throws IOException {
        ensureOpen();
        return query("stepcount", STEP_COUNT_COLUMNS, "step count");
    }

    public Cursor queryTrainings() throws IOException {
        ensureOpen();
        return query("trainings", TRAINING_COLUMNS, "trainings");
    }

    public Cursor queryWalkingMode() throws IOException {
        ensureOpen();
        return query("walkingmode", WALKING_MODE_COLUMNS, "walking mode");
    }

    public void read(String payload) throws IOException {
        ensureOpen();
        try {
            BackupPayloadReader.read(payload, stepCountCallback(), trainingCallback(), walkingModeCallback(), this);
        } catch (IOException e) {
            throw failure("Could not stage payload", e);
        } catch (RuntimeException e) {
            throw failure("Could not stage payload", e);
        }
    }

    public Preferences preferences() {
        return preferences;
    }

    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        dispose();
        if (databaseFile.exists()) {
            throw new IOException("Could not delete staging database");
        }
    }

    private Cursor query(String table, String[] columns, String label) throws IOException {
        try {
            return database.query(table, columns, null, null, null, null, "_id ASC");
        } catch (SQLiteException e) {
            throw failure("Could not query " + label, e);
        }
    }

    private void insertStepCount(long id, Object[] values) throws IOException {
        ensureOpen();
        try {
            requireWidth(values, 3);
            insertStepCount.clearBindings();
            insertStepCount.bindLong(1, id);
            bindLong(insertStepCount, 2, values[0]);
            bindLong(insertStepCount, 3, values[1]);
            bindLong(insertStepCount, 4, values[2]);
            insertStepCount.executeInsert();
        } catch (IOException e) {
            throw failure("Invalid step count row", e);
        } catch (SQLiteException e) {
            throw failure("Could not insert step count row", e);
        }
    }

    private void insertTraining(long id, Object[] values) throws IOException {
        ensureOpen();
        try {
            requireWidth(values, 8);
            insertTraining.clearBindings();
            insertTraining.bindLong(1, id);
            bindString(insertTraining, 2, values[0]);
            bindString(insertTraining, 3, values[1]);
            bindDouble(insertTraining, 4, values[2]);
            bindDouble(insertTraining, 5, values[3]);
            bindDouble(insertTraining, 6, values[4]);
            bindDouble(insertTraining, 7, values[5]);
            bindDouble(insertTraining, 8, values[6]);
            bindDouble(insertTraining, 9, values[7]);
            insertTraining.executeInsert();
        } catch (IOException e) {
            throw failure("Invalid training row", e);
        } catch (SQLiteException e) {
            throw failure("Could not insert training row", e);
        }
    }

    private void insertWalkingMode(long id, Object[] values) throws IOException {
        ensureOpen();
        try {
            requireWidth(values, 5);
            insertWalkingMode.clearBindings();
            insertWalkingMode.bindLong(1, id);
            bindString(insertWalkingMode, 2, values[0]);
            bindDouble(insertWalkingMode, 3, values[1]);
            bindDouble(insertWalkingMode, 4, values[2]);
            bindFlexible(insertWalkingMode, 5, values[3]);
            bindFlexible(insertWalkingMode, 6, values[4]);
            insertWalkingMode.executeInsert();
        } catch (IOException e) {
            throw failure("Invalid walking mode row", e);
        } catch (SQLiteException e) {
            throw failure("Could not insert walking mode row", e);
        }
    }

    private void ensureOpen() throws IOException {
        if (closed || failed) {
            throw new IOException("Staging is closed");
        }
    }

    private IOException failure(String message, Throwable cause) {
        if (!failed) {
            failed = true;
            closed = true;
            preferences.clear();
            dispose();
        }
        if (cause == null) {
            return new IOException(message);
        }
        return new IOException(message, cause);
    }

    private void dispose() {
        closeStatement(insertStepCount);
        insertStepCount = null;
        closeStatement(insertTraining);
        insertTraining = null;
        closeStatement(insertWalkingMode);
        insertWalkingMode = null;

        if (database != null) {
            try {
                database.close();
            } catch (RuntimeException ignored) {
            }
            database = null;
        }

        try {
            if (!SQLiteDatabase.deleteDatabase(databaseFile)) {
                deleteFile(databaseFile);
            }
        } catch (RuntimeException e) {
            deleteFile(databaseFile);
        }
    }

    private static void closeStatement(SQLiteStatement statement) {
        if (statement != null) {
            try {
                statement.close();
            } catch (RuntimeException ignored) {
            }
        }
    }

    private static void deleteFile(File file) {
        file.delete();
        new File(file.getPath() + "-journal").delete();
        new File(file.getPath() + "-wal").delete();
        new File(file.getPath() + "-shm").delete();
    }

    private static void requireWidth(Object[] values, int width) throws IOException {
        if (values == null || values.length != width) {
            throw new IOException("Invalid row width");
        }
    }

    private static void bindLong(SQLiteStatement statement, int index, Object value) throws IOException {
        if (value == null) {
            statement.bindNull(index);
        } else if (value instanceof Long) {
            statement.bindLong(index, (Long) value);
        } else {
            throw new IOException("Expected integer value");
        }
    }

    private static void bindDouble(SQLiteStatement statement, int index, Object value) throws IOException {
        if (value == null) {
            statement.bindNull(index);
        } else if (value instanceof Double) {
            statement.bindDouble(index, (Double) value);
        } else {
            throw new IOException("Expected numeric value");
        }
    }

    private static void bindString(SQLiteStatement statement, int index, Object value) throws IOException {
        if (value == null) {
            statement.bindNull(index);
        } else if (value instanceof String) {
            statement.bindString(index, (String) value);
        } else {
            throw new IOException("Expected string value");
        }
    }

    private static void bindFlexible(SQLiteStatement statement, int index, Object value) throws IOException {
        if (value == null) {
            statement.bindNull(index);
        } else if (value instanceof Long) {
            statement.bindLong(index, (Long) value);
        } else if (value instanceof String) {
            statement.bindString(index, (String) value);
        } else {
            throw new IOException("Expected integer or string value");
        }
    }

    public static final class Preferences {

        private final Map<String, Boolean> booleans = new HashMap<>();
        private final Map<String, String> strings = new HashMap<>();
        private final Map<String, Long> longs = new HashMap<>();
        private final Map<String, Set<String>> stringSets = new HashMap<>();
        private Boolean firstTimeLaunch;

        private Preferences() {
        }

        public Map<String, Boolean> booleans() {
            return Collections.unmodifiableMap(booleans);
        }

        public Map<String, String> strings() {
            return Collections.unmodifiableMap(strings);
        }

        public Map<String, Long> longs() {
            return Collections.unmodifiableMap(longs);
        }

        public Map<String, Set<String>> stringSets() {
            return Collections.unmodifiableMap(stringSets);
        }

        public Boolean firstTimeLaunch() {
            return firstTimeLaunch;
        }

        private void clear() {
            booleans.clear();
            strings.clear();
            longs.clear();
            stringSets.clear();
            firstTimeLaunch = null;
        }
    }
}
