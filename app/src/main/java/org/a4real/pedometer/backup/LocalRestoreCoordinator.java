package org.a4real.pedometer.backup;

import android.content.Context;

import org.a4real.pedometer.BuildConfig;

import java.io.IOException;

public final class LocalRestoreCoordinator {

    private static final String FORK_PACKAGE = "org.a4real.pedometer";
    private static final Object PROCESS_LOCK = new Object();

    private final Context context;
    private final RestoreJournal journal;
    private final RestoreDatabaseSnapshot databaseSnapshot;
    private BackupStaging.Preferences recoveryPreferences;

    public LocalRestoreCoordinator(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        Context applicationContext = context.getApplicationContext();
        if (applicationContext != context) {
            throw new IllegalArgumentException("application context required");
        }
        if (!FORK_PACKAGE.equals(BuildConfig.APPLICATION_ID)) {
            throw new IllegalStateException("Unsupported application id");
        }
        if (!FORK_PACKAGE.equals(applicationContext.getPackageName())) {
            throw new IllegalArgumentException("Unsupported package");
        }
        this.context = applicationContext;
        this.journal = new RestoreJournal(applicationContext);
        this.databaseSnapshot = new RestoreDatabaseSnapshot(applicationContext);
    }

    public void applyPending() throws IOException {
        synchronized (PROCESS_LOCK) {
            applyPendingLocked();
        }
    }

    public void recover() throws IOException {
        synchronized (PROCESS_LOCK) {
            RestoreJournal.State state = journal.read();
            RestorePreferences preferences = new RestorePreferences(
                    context, recoveryPreferences(), journal);
            recoverState(state, preferences);
        }
    }

    private void applyPendingLocked() throws IOException {
        RestoreJournal.State state = journal.read();
        RestorePreferences recovery = new RestorePreferences(
                context, recoveryPreferences(), journal);
        recoverState(state, recovery);
        if (state == RestoreJournal.State.COMMITTED) {
            return;
        }
        verifyClean(recovery);

        PendingBackupImport pendingImport = new PendingBackupImport(context);
        if (!pendingImport.hasPending()) {
            throw new IOException("No pending backup import");
        }
        BackupStaging staging = pendingImport.openPending();
        try {
            applyRecovered(staging);
        } catch (IOException e) {
            closeAfterFailure(staging, e);
            throw e;
        } catch (RuntimeException e) {
            closeAfterFailure(staging, e);
            throw e;
        }
        staging.close();
    }

    private void applyRecovered(BackupStaging staging) throws IOException {
        recoveryPreferences = staging.preferences();
        RestorePreferences preferences = new RestorePreferences(
                context, recoveryPreferences, journal);

        try {
            databaseSnapshot.create();
            preferences.create();
        } catch (IOException e) {
            clearSnapshots(e, preferences);
            throw e;
        } catch (RuntimeException e) {
            clearSnapshots(e, preferences);
            throw e;
        }

        markPreparedOrCleanup(preferences);

        try {
            new RestoreDatabaseApplier(context, staging, journal).apply();
            preferences.apply();
        } catch (IOException e) {
            rollbackAfterFailure(e, preferences);
            throw e;
        } catch (RuntimeException e) {
            rollbackAfterFailure(e, preferences);
            throw e;
        }

        commitOrRollback(preferences);
    }

    private void recoverState(RestoreJournal.State state, RestorePreferences preferences)
            throws IOException {
        switch (state) {
            case PREPARED:
                rollbackPrepared(preferences);
                return;
            case COMMITTED:
                cleanupCommitted(preferences);
                return;
            case ABSENT:
                cleanupAbsent(preferences);
                return;
            default:
                throw new IOException("Unknown restore journal state");
        }
    }

    private void markPreparedOrCleanup(RestorePreferences preferences) throws IOException {
        try {
            journal.markPrepared();
        } catch (IOException e) {
            RestoreJournal.State state = readJournalAfterFailure(e);
            if (state == RestoreJournal.State.PREPARED) {
                return;
            }
            if (state == RestoreJournal.State.ABSENT) {
                clearSnapshots(e, preferences);
                throw e;
            }
            throw new IOException("Restore journal state " + state + " after markPrepared", e);
        } catch (RuntimeException e) {
            RestoreJournal.State state = readJournalAfterFailure(e);
            if (state == RestoreJournal.State.PREPARED) {
                return;
            }
            if (state == RestoreJournal.State.ABSENT) {
                clearSnapshots(e, preferences);
                throw e;
            }
            throw new IOException("Restore journal state " + state + " after markPrepared", e);
        }
    }

    private void commitOrRollback(RestorePreferences preferences) throws IOException {
        try {
            journal.markCommitted();
        } catch (IOException e) {
            handleCommitFailure(e, preferences);
            return;
        } catch (RuntimeException e) {
            handleCommitFailure(e, preferences);
            return;
        }
        cleanupCommitted(preferences);
    }

    private void handleCommitFailure(Throwable failure, RestorePreferences preferences)
            throws IOException {
        RestoreJournal.State state = readJournalAfterFailure(failure);
        if (state == RestoreJournal.State.COMMITTED) {
            try {
                cleanupCommitted(preferences);
            } catch (IOException e) {
                e.addSuppressed(failure);
                throw e;
            }
            return;
        }
        if (state == RestoreJournal.State.PREPARED) {
            rollbackAfterFailure(failure, preferences);
            if (failure instanceof IOException) {
                throw (IOException) failure;
            }
            throw (RuntimeException) failure;
        }
        throw new IOException("Restore journal state " + state + " after markCommitted", failure);
    }

    private void rollbackAfterFailure(Throwable failure, RestorePreferences preferences) {
        RestoreJournal.State state;
        try {
            state = journal.read();
        } catch (IOException e) {
            failure.addSuppressed(e);
            return;
        }
        if (state == RestoreJournal.State.COMMITTED) {
            try {
                cleanupCommitted(preferences);
            } catch (IOException e) {
                failure.addSuppressed(e);
            }
            return;
        }
        if (state == RestoreJournal.State.PREPARED) {
            try {
                rollbackPrepared(preferences);
            } catch (IOException e) {
                failure.addSuppressed(e);
            }
            return;
        }
        failure.addSuppressed(new IOException(
                "Restore journal state " + state + " after apply failure"));
    }

    private void rollbackPrepared(RestorePreferences preferences) throws IOException {
        IOException failure = null;
        try {
            databaseSnapshot.rollback();
        } catch (IOException e) {
            failure = e;
        }
        try {
            preferences.rollback();
        } catch (IOException e) {
            if (failure == null) {
                failure = e;
            } else {
                failure.addSuppressed(e);
            }
        }
        if (failure != null) {
            throw failure;
        }
        clearAfterRollback();
        cleanupAfterRollback(preferences);
    }

    private void cleanupCommitted(RestorePreferences preferences) throws IOException {
        IOException failure = clearBoth(preferences);
        if (failure == null) {
            failure = clearPendingQuietly();
        }
        if (failure != null) {
            throw failure;
        }
        clearAfterCommit();
        verifyClean(preferences);
    }

    private void cleanupAbsent(RestorePreferences preferences) throws IOException {
        IOException failure = clearBoth(preferences);
        if (failure != null) {
            throw failure;
        }
        verifyClean(preferences);
    }

    private void cleanupAfterRollback(RestorePreferences preferences) throws IOException {
        IOException failure = clearBoth(preferences);
        if (failure != null) {
            throw failure;
        }
        verifyClean(preferences);
    }

    private IOException clearBoth(RestorePreferences preferences) {
        IOException failure = null;
        try {
            databaseSnapshot.clear();
        } catch (IOException e) {
            failure = e;
        }
        try {
            preferences.clear();
        } catch (IOException e) {
            if (failure == null) {
                failure = e;
            } else {
                failure.addSuppressed(e);
            }
        }
        return failure;
    }

    private IOException clearPendingQuietly() {
        try {
            new PendingBackupImport(context).clear();
            return null;
        } catch (IOException e) {
            return e;
        }
    }

    private static void closeAfterFailure(BackupStaging staging, Throwable failure) {
        try {
            staging.close();
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
    }

    private void clearSnapshots(Throwable failure, RestorePreferences preferences) {
        try {
            databaseSnapshot.clear();
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
        try {
            preferences.clear();
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
    }

    private void clearAfterRollback() throws IOException {
        try {
            journal.clearAfterRollback();
        } catch (IOException e) {
            handleClearFailure(e);
        } catch (RuntimeException e) {
            handleClearFailure(e);
        }
    }

    private void clearAfterCommit() throws IOException {
        try {
            journal.clearAfterCommit();
        } catch (IOException e) {
            handleClearFailure(e);
        } catch (RuntimeException e) {
            handleClearFailure(e);
        }
    }

    private void handleClearFailure(Throwable failure) throws IOException {
        RestoreJournal.State state = readJournalAfterFailure(failure);
        if (state == RestoreJournal.State.ABSENT) {
            return;
        }
        throw new IOException("Restore journal state " + state + " after clear", failure);
    }

    private RestoreJournal.State readJournalAfterFailure(Throwable failure) throws IOException {
        try {
            return journal.read();
        } catch (IOException e) {
            e.addSuppressed(failure);
            throw e;
        } catch (RuntimeException e) {
            e.addSuppressed(failure);
            throw e;
        }
    }

    private void verifyClean(RestorePreferences preferences) throws IOException {
        if (journal.read() != RestoreJournal.State.ABSENT) {
            throw new IOException("Restore journal is not ABSENT");
        }
        if (databaseSnapshot.hasSnapshot()) {
            throw new IOException("Database snapshot remains");
        }
        if (preferences.hasSnapshot()) {
            throw new IOException("Preference snapshot remains");
        }
    }

    private BackupStaging.Preferences recoveryPreferences() throws IOException {
        if (recoveryPreferences == null) {
            BackupStaging staging = new BackupStaging(context);
            BackupStaging.Preferences preferences;
            try {
                preferences = staging.preferences();
            } finally {
                staging.close();
            }
            recoveryPreferences = preferences;
        }
        return recoveryPreferences;
    }
}
