package org.a4real.pedometer.backup;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.a4real.pedometer.persistence.StepCountDbHelper;
import org.a4real.pedometer.persistence.TrainingDbHelper;
import org.a4real.pedometer.persistence.WalkingModeDbHelper;

import java.io.IOException;

public final class RestoreDatabaseApplier {

    private static final int INTEGER = 0;
    private static final int REAL = 1;
    private static final int TEXT = 2;
    private static final int INTEGER_OR_TEXT = 3;

    private static final Spec STEP_COUNT = new Spec(
            StepCountDbHelper.DATABASE_NAME,
            StepCountDbHelper.TABLE_NAME,
            new String[]{
                    StepCountDbHelper.KEY_ID,
                    StepCountDbHelper.KEY_STEP_COUNT,
                    StepCountDbHelper.KEY_WALKING_MODE,
                    StepCountDbHelper.KEY_TIMESTAMP
            },
            new int[]{INTEGER, INTEGER, INTEGER, INTEGER}
    );

    private static final Spec TRAININGS = new Spec(
            TrainingDbHelper.DATABASE_NAME,
            TrainingDbHelper.TABLE_NAME,
            new String[]{
                    TrainingDbHelper.KEY_ID,
                    TrainingDbHelper.KEY_NAME,
                    TrainingDbHelper.KEY_DESCRIPTION,
                    TrainingDbHelper.KEY_STEPS,
                    TrainingDbHelper.KEY_DISTANCE,
                    TrainingDbHelper.KEY_CALORIES,
                    TrainingDbHelper.KEY_START,
                    TrainingDbHelper.KEY_END,
                    TrainingDbHelper.KEY_FEELING
            },
            new int[]{INTEGER, TEXT, TEXT, REAL, REAL, REAL, REAL, REAL, REAL}
    );

    private static final Spec WALKING_MODES = new Spec(
            WalkingModeDbHelper.DATABASE_NAME,
            WalkingModeDbHelper.TABLE_NAME,
            new String[]{
                    WalkingModeDbHelper.KEY_ID,
                    WalkingModeDbHelper.KEY_NAME,
                    WalkingModeDbHelper.KEY_STEP_SIZE,
                    WalkingModeDbHelper.KEY_STEP_FREQUENCY,
                    WalkingModeDbHelper.KEY_IS_ACTIVE,
                    WalkingModeDbHelper.KEY_IS_DELETED
            },
            new int[]{INTEGER, TEXT, REAL, REAL, INTEGER_OR_TEXT, INTEGER_OR_TEXT}
    );

    private final Context context;
    private final BackupStaging staging;
    private final RestoreJournal journal;

    public RestoreDatabaseApplier(Context context, BackupStaging staging, RestoreJournal journal) {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        if (staging == null) {
            throw new IllegalArgumentException("staging == null");
        }
        if (journal == null) {
            throw new IllegalArgumentException("journal == null");
        }
        Context applicationContext = context.getApplicationContext();
        this.context = applicationContext != null ? applicationContext : context;
        this.staging = staging;
        this.journal = journal;
    }

    public synchronized void apply() throws IOException {
        if (journal.read() != RestoreJournal.State.PREPARED) {
            throw new IOException("Restore journal is not PREPARED");
        }
        replace(STEP_COUNT, staging::queryStepCount);
        replace(TRAININGS, staging::queryTrainings);
        replace(WALKING_MODES, staging::queryWalkingMode);
    }

    private void replace(Spec spec, StagingQuery query) throws IOException {
        try (SQLiteDatabase db = openDatabase(spec.databaseName)) {
            db.beginTransaction();
            try {
                db.delete(spec.tableName, null, null);
                try (Cursor cursor = query.query()) {
                    while (cursor.moveToNext()) {
                        db.insertOrThrow(spec.tableName, null, readRow(cursor, spec));
                    }
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } finally {
            invalidateReference(spec.databaseName);
        }
    }

    private SQLiteDatabase openDatabase(String databaseName) {
        if (StepCountDbHelper.DATABASE_NAME.equals(databaseName)) {
            StepCountDbHelper.invalidateReference();
            return new StepCountDbHelper(context).getWritableDatabase();
        }
        if (TrainingDbHelper.DATABASE_NAME.equals(databaseName)) {
            TrainingDbHelper.invalidateReference();
            return new TrainingDbHelper(context).getWritableDatabase();
        }
        if (WalkingModeDbHelper.DATABASE_NAME.equals(databaseName)) {
            WalkingModeDbHelper.invalidateReference();
            return new WalkingModeDbHelper(context).getWritableDatabase();
        }
        throw new IllegalArgumentException("Unknown database: " + databaseName);
    }

    private static void invalidateReference(String databaseName) {
        if (StepCountDbHelper.DATABASE_NAME.equals(databaseName)) {
            StepCountDbHelper.invalidateReference();
        } else if (TrainingDbHelper.DATABASE_NAME.equals(databaseName)) {
            TrainingDbHelper.invalidateReference();
        } else if (WalkingModeDbHelper.DATABASE_NAME.equals(databaseName)) {
            WalkingModeDbHelper.invalidateReference();
        }
    }

    private static ContentValues readRow(Cursor cursor, Spec spec) {
        ContentValues values = new ContentValues(spec.columns.length);
        for (int i = 0; i < spec.columns.length; i++) {
            String column = spec.columns[i];
            int index = cursor.getColumnIndexOrThrow(column);
            if (cursor.isNull(index)) {
                values.putNull(column);
                continue;
            }
            switch (spec.types[i]) {
                case INTEGER:
                    values.put(column, cursor.getLong(index));
                    break;
                case REAL:
                    values.put(column, cursor.getDouble(index));
                    break;
                case TEXT:
                    values.put(column, cursor.getString(index));
                    break;
                case INTEGER_OR_TEXT:
                    if (cursor.getType(index) == Cursor.FIELD_TYPE_STRING) {
                        values.put(column, cursor.getString(index));
                    } else {
                        values.put(column, cursor.getLong(index));
                    }
                    break;
                default:
                    throw new IllegalStateException("Unknown column type");
            }
        }
        return values;
    }

    private interface StagingQuery {
        Cursor query() throws IOException;
    }

    private static final class Spec {
        final String databaseName;
        final String tableName;
        final String[] columns;
        final int[] types;

        Spec(String databaseName, String tableName, String[] columns, int[] types) {
            this.databaseName = databaseName;
            this.tableName = tableName;
            this.columns = columns;
            this.types = types;
        }
    }
}
