package org.a4real.pedometer.backup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.ContentValues;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.preference.PreferenceManager;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.a4real.pedometer.persistence.StepCountDbHelper;
import org.a4real.pedometer.persistence.StepCountPersistenceHelper;
import org.a4real.pedometer.persistence.TrainingDbHelper;
import org.a4real.pedometer.persistence.WalkingModeDbHelper;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.HashSet;
import java.util.Set;

@RunWith(AndroidJUnit4.class)
public class PendingBackupRestoreTest {

    private static final long TIMESTAMP = 1700000000000L;
    private static final String DAILY_GOAL_KEY =
            "org.secuso.privacyfriendlyactivitytracker.pref.daily_step_goal";
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private Context targetContext;
    private File fixtureRoot;
    private String preferenceSuffix;
    private Set<String> preferenceNames;
    private FixtureContext context;

    @Before
    public void setUp() throws IOException {
        targetContext = ApplicationProvider.getApplicationContext();
        fixtureRoot = new File(targetContext.getCacheDir(),
                "pending-backup-test-" + System.nanoTime());
        if (!fixtureRoot.mkdirs()) {
            throw new IOException("Could not create fixture directory");
        }
        preferenceSuffix = String.valueOf(System.nanoTime());
        preferenceNames = new HashSet<>();
        context = new FixtureContext(targetContext, fixtureRoot,
                preferenceSuffix, preferenceNames);
        closeAllCachedDatabases();
        seedCurrentData(context);
    }

    @After
    public void tearDown() {
        closeAllCachedDatabases();
        if (preferenceNames != null) {
            for (String name : preferenceNames) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    targetContext.deleteSharedPreferences(name);
                } else {
                    targetContext.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit();
                }
            }
        }
        deleteRecursively(fixtureRoot);
    }

    @Test
    public void queueValidEnvelopeThenRejectOverwriteAndDiscard() throws Exception {
        PendingBackupImport pending = new PendingBackupImport(context);
        assertFalse(pending.hasPending());

        pending.queue(new ByteArrayInputStream(envelopeForPayload(validPayload())));
        assertTrue(pending.hasPending());

        try {
            pending.queue(new ByteArrayInputStream(
                    envelopeForPayload(validPayload().replace("7777", "8888"))));
            fail("Second queue must be rejected while a request is pending");
        } catch (IOException expected) {
        }
        assertTrue(pending.hasPending());
        try (BackupStaging staging = pending.openPending()) {
            assertEquals("7777", staging.preferences().strings().get(DAILY_GOAL_KEY));
        }

        pending.clear();
        assertFalse(pending.hasPending());
        pending.clear();
        assertFalse(pending.hasPending());
    }

    @Test
    public void queueRejectsInvalidEnvelopes() throws Exception {
        PendingBackupImport pending = new PendingBackupImport(context);

        assertQueueFails(pending, encryptedEnvelope(validPayload()));
        assertFalse(pending.hasPending());

        assertQueueFails(pending, envelopeForPayload(stepCountOnlyPayload()));
        assertFalse(pending.hasPending());

        assertQueueFails(pending, "{}".getBytes(UTF_8));
        assertFalse(pending.hasPending());
    }

    @Test
    public void applyPendingReplacesFixtureData() throws Exception {
        PendingBackupImport pending = new PendingBackupImport(context);
        pending.queue(new ByteArrayInputStream(envelopeForPayload(validPayload())));

        try (RestoreMaintenanceLease lease = RestoreMaintenanceLease.acquire(context)) {
            assertNotNull(lease);
            new LocalRestoreCoordinator(context).applyPending();
        }

        assertEquals(RestoreJournal.State.ABSENT, new RestoreJournal(context).read());
        assertFalse(pending.hasPending());
        assertEquals(12345, queryStepCount(context));
        assertEquals("BackupTraining", queryTrainingName(context));
        assertEquals("BackupMode", queryWalkingModeName(context));
        assertEquals("7777", fixtureDailyGoal(context));
    }

    @Test
    public void preparedRollbackOnReopenThenExplicitRetryApplies() throws Exception {
        PendingBackupImport pending = new PendingBackupImport(context);
        pending.queue(new ByteArrayInputStream(envelopeForPayload(validPayload())));

        RestoreJournal journal = new RestoreJournal(context);
        RestoreDatabaseSnapshot snapshot = new RestoreDatabaseSnapshot(context);
        BackupStaging staging = pending.openPending();
        RestorePreferences preferences =
                new RestorePreferences(context, staging.preferences(), journal);
        snapshot.create();
        preferences.create();
        journal.markPrepared();
        mutateFixtureStepCounts(context);
        preferences.apply();
        staging.close();

        FixtureContext reopened = new FixtureContext(targetContext, fixtureRoot,
                preferenceSuffix, preferenceNames);
        try (RestoreMaintenanceLease lease = RestoreMaintenanceLease.acquire(reopened)) {
            assertNotNull(lease);
            new LocalRestoreCoordinator(reopened).recover();
        }

        assertEquals(RestoreJournal.State.ABSENT, new RestoreJournal(reopened).read());
        assertTrue(new PendingBackupImport(reopened).hasPending());
        assertEquals(111, queryStepCount(reopened));
        assertEquals("Current", queryTrainingName(reopened));
        assertEquals("10000", fixtureDailyGoal(reopened));

        try (RestoreMaintenanceLease lease = RestoreMaintenanceLease.acquire(reopened)) {
            assertNotNull(lease);
            new LocalRestoreCoordinator(reopened).applyPending();
        }

        assertEquals(RestoreJournal.State.ABSENT, new RestoreJournal(reopened).read());
        assertFalse(new PendingBackupImport(reopened).hasPending());
        assertEquals(12345, queryStepCount(reopened));
        assertEquals("BackupTraining", queryTrainingName(reopened));
        assertEquals("7777", fixtureDailyGoal(reopened));
    }

    private static void assertQueueFails(PendingBackupImport pending, byte[] envelope)
            throws Exception {
        try {
            pending.queue(new ByteArrayInputStream(envelope));
            fail("Invalid envelope must be rejected");
        } catch (IOException expected) {
        }
    }

    private void seedCurrentData(FixtureContext fixture) {
        SQLiteDatabase stepDb = new StepCountDbHelper(fixture).getWritableDatabase();
        try {
            ContentValues row = new ContentValues();
            row.put("_id", 1L);
            row.put("stepcount", 111L);
            row.put("walking_mode", 1L);
            row.put("timestamp", 1690000000000L);
            stepDb.insert("stepcount", null, row);
        } finally {
            stepDb.close();
        }

        SQLiteDatabase trainingDb = new TrainingDbHelper(fixture).getWritableDatabase();
        try {
            ContentValues row = new ContentValues();
            row.put("_id", 1L);
            row.put("name", "Current");
            row.put("description", "Seeded");
            row.put("steps", 1.0d);
            row.put("distance", 1.0d);
            row.put("calories", 1.0d);
            row.put("start", 1690000000000.0d);
            row.put("end", 1690003600000.0d);
            row.put("feeling", 1.0d);
            trainingDb.insert("walkingmodes", null, row);
        } finally {
            trainingDb.close();
        }

        SQLiteDatabase walkingDb = new WalkingModeDbHelper(fixture).getWritableDatabase();
        try {
            ContentValues row = new ContentValues();
            row.put("_id", 1L);
            row.put("name", "CurrentMode");
            row.put("stepsize", 70.5d);
            row.put("stepfrequency", 120.0d);
            row.put("is_active", 1L);
            row.put("deleted", 0L);
            walkingDb.insert("walkingmodes", null, row);
        } finally {
            walkingDb.close();
        }

        assertTrue("Could not seed fixture preferences", PreferenceManager.getDefaultSharedPreferences(fixture).edit()
                .putString(DAILY_GOAL_KEY, "10000")
                .commit());
    }

    private void mutateFixtureStepCounts(FixtureContext fixture) {
        SQLiteDatabase db = SQLiteDatabase.openDatabase(
                fixture.getDatabasePath("StepCount.db").getPath(), null,
                SQLiteDatabase.OPEN_READWRITE);
        try {
            db.beginTransaction();
            try {
                db.delete("stepcount", null, null);
                ContentValues row = new ContentValues();
                row.put("_id", 999L);
                row.put("stepcount", 999999L);
                row.put("walking_mode", 1L);
                row.put("timestamp", 1699999999999L);
                db.insertOrThrow("stepcount", null, row);
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } finally {
            db.close();
        }
    }

    private int queryStepCount(Context fixture) {
        SQLiteDatabase db = SQLiteDatabase.openDatabase(
                fixture.getDatabasePath("StepCount.db").getPath(), null,
                SQLiteDatabase.OPEN_READONLY);
        try {
            Cursor cursor = db.query("stepcount", new String[]{"stepcount"},
                    null, null, null, null, null);
            try {
                assertEquals(1, cursor.getCount());
                assertTrue(cursor.moveToFirst());
                return cursor.getInt(0);
            } finally {
                cursor.close();
            }
        } finally {
            db.close();
        }
    }

    private String queryTrainingName(Context fixture) {
        return queryFirstText(fixture.getDatabasePath("TrainingSessions.db"),
                "walkingmodes", "name");
    }

    private String queryWalkingModeName(Context fixture) {
        return queryFirstText(fixture.getDatabasePath("WalkingModes.db"),
                "walkingmodes", "name");
    }

    private String queryFirstText(File databaseFile, String table, String column) {
        SQLiteDatabase db = SQLiteDatabase.openDatabase(
                databaseFile.getPath(), null, SQLiteDatabase.OPEN_READONLY);
        try {
            Cursor cursor = db.query(table, new String[]{column},
                    null, null, null, null, null);
            try {
                assertEquals(1, cursor.getCount());
                assertTrue(cursor.moveToFirst());
                return cursor.getString(0);
            } finally {
                cursor.close();
            }
        } finally {
            db.close();
        }
    }

    private String fixtureDailyGoal(Context fixture) {
        return PreferenceManager.getDefaultSharedPreferences(fixture)
                .getString(DAILY_GOAL_KEY, null);
    }

    private static void closeAllCachedDatabases() {
        StepCountDbHelper.closeCachedDatabase();
        StepCountPersistenceHelper.closeCachedDatabase();
        TrainingDbHelper.closeCachedDatabase();
        WalkingModeDbHelper.closeCachedDatabase();
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        file.delete();
    }

    private static String validPayload() {
        return "{"
                + "\"database_stepCount\":{\"version\":2,\"content\":["
                + "{\"tableName\":\"stepcount\",\"createSql\":\"CREATE TABLE stepcount\","
                + "\"values\":[{\"_id\":1,\"stepcount\":12345,\"walking_mode\":1,"
                + "\"timestamp\":1700000000000}]}]},"
                + "\"database_trainings\":{\"version\":1,\"content\":["
                + "{\"tableName\":\"walkingmodes\",\"createSql\":\"CREATE TABLE walkingmodes\","
                + "\"values\":[{\"_id\":1,\"name\":\"BackupTraining\","
                + "\"description\":\"Synthetic\",\"steps\":1000.0,\"distance\":800.0,"
                + "\"calories\":50.5,\"start\":1690000000000.0,\"end\":1690003600000.0,"
                + "\"feeling\":3.0}]}]},"
                + "\"database_walkingMode\":{\"version\":1,\"content\":["
                + "{\"tableName\":\"walkingmodes\",\"createSql\":\"CREATE TABLE walkingmodes\","
                + "\"values\":[{\"_id\":1,\"name\":\"BackupMode\",\"stepsize\":75.5,"
                + "\"stepfrequency\":110.0,\"is_active\":1,\"deleted\":0}]}]},"
                + "\"preferences\":{\"" + DAILY_GOAL_KEY + "\":\"7777\"}"
                + "}";
    }

    private static String stepCountOnlyPayload() {
        return "{"
                + "\"database_stepCount\":{\"version\":2,\"content\":["
                + "{\"tableName\":\"stepcount\",\"createSql\":\"CREATE TABLE stepcount\","
                + "\"values\":[{\"_id\":1,\"stepcount\":1,\"walking_mode\":1,"
                + "\"timestamp\":1700000000000}]}]}"
                + "}";
    }

    private static byte[] envelopeForPayload(String payload) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BackupTransfer.wrapForUpstream(payload, TIMESTAMP, out);
        return out.toByteArray();
    }

    private static byte[] encryptedEnvelope(String payload) {
        String escaped = payload.replace("\\", "\\\\").replace("\"", "\\\"");
        String json = "{\"filename\":\"org.secuso.privacyfriendlyactivitytracker_backup.backup\","
                + "\"packageName\":\"org.secuso.privacyfriendlyactivitytracker\","
                + "\"timestamp\":" + TIMESTAMP + ","
                + "\"encrypted\":true,\"data\":\"" + escaped + "\"}";
        return json.getBytes(UTF_8);
    }

    private static final class FixtureContext extends ContextWrapper {
        private final File root;
        private final String preferenceSuffix;
        private final Set<String> preferenceNames;

        FixtureContext(Context base, File root,
                       String preferenceSuffix, Set<String> preferenceNames) {
            super(base);
            this.root = root;
            this.preferenceSuffix = preferenceSuffix;
            this.preferenceNames = preferenceNames;
        }

        @Override
        public Context getApplicationContext() {
            return this;
        }

        @Override
        public File getDatabasePath(String name) {
            File directory = new File(root, "databases");
            directory.mkdirs();
            return new File(directory, new File(name).getName());
        }

        @Override
        public SQLiteDatabase openOrCreateDatabase(String name, int mode,
                SQLiteDatabase.CursorFactory factory) {
            return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name).getPath(), factory);
        }

        @Override
        public SQLiteDatabase openOrCreateDatabase(String name, int mode,
                SQLiteDatabase.CursorFactory factory, DatabaseErrorHandler errorHandler) {
            return SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name).getPath(), factory);
        }

        @Override
        public File getCacheDir() {
            File directory = new File(root, "cache");
            directory.mkdirs();
            return directory;
        }

        @Override
        public File getFilesDir() {
            File directory = new File(root, "files");
            directory.mkdirs();
            return directory;
        }

        @Override
        public File getNoBackupFilesDir() {
            File directory = new File(root, "no-backup");
            directory.mkdirs();
            return directory;
        }

        @Override
        public File getDir(String name, int mode) {
            File directory = new File(root, new File(name).getName());
            directory.mkdirs();
            return directory;
        }

        @Override
        public SharedPreferences getSharedPreferences(String name, int mode) {
            String fixtureName = "fixture_" + preferenceSuffix + "_"
                    + name.replaceAll("[^A-Za-z0-9_.-]", "_");
            synchronized (preferenceNames) {
                preferenceNames.add(fixtureName);
            }
            return super.getSharedPreferences(fixtureName, Context.MODE_PRIVATE);
        }
    }
}
