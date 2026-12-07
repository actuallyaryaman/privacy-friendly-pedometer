package org.a4real.pedometer.backup;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.a4real.pedometer.R;

import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PendingBackupImporter {

    public interface Callback {
        void onImportQueued();

        void onImportFailed(int messageResId);
    }

    private static final int STATE_IDLE = 0;
    private static final int STATE_IN_FLIGHT = 1;
    private static final int STATE_QUEUED = 2;

    private static final Object LOCK = new Object();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    private static int state = STATE_IDLE;
    private static WeakReference<Callback> callbackRef;

    private PendingBackupImporter() {
    }

    public static boolean isImportInFlight() {
        synchronized (LOCK) {
            return state == STATE_IN_FLIGHT;
        }
    }

    public static boolean isQueuedAwaitingClose() {
        synchronized (LOCK) {
            return state == STATE_QUEUED;
        }
    }

    public static void clearQueuedAwaitingClose() {
        synchronized (LOCK) {
            if (state == STATE_QUEUED) {
                state = STATE_IDLE;
            }
        }
    }

    public static boolean beginImport(Context context, Uri uri, Callback callback) {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        if (uri == null) {
            throw new IllegalArgumentException("uri == null");
        }
        final Context applicationContext = application(context);
        synchronized (LOCK) {
            if (state == STATE_IN_FLIGHT) {
                return false;
            }
            state = STATE_IN_FLIGHT;
            callbackRef = callback == null ? null : new WeakReference<>(callback);
        }
        WORKER.execute(new Runnable() {
            @Override
            public void run() {
                runImport(applicationContext, uri);
            }
        });
        return true;
    }

    private static void runImport(Context context, Uri uri) {
        int failureResId = 0;
        boolean queued = false;
        RestoreMaintenanceLease lease = null;
        InputStream stream = null;
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.KITKAT) {
                failureResId = R.string.import_backup_unsupported;
            } else {
                lease = RestoreMaintenanceLease.acquire(context);
                if (lease == null) {
                    failureResId = R.string.import_backup_busy;
                }
            }
            if (failureResId == 0) {
                try {
                    if (new RestoreJournal(context).read() != RestoreJournal.State.ABSENT) {
                        failureResId = R.string.import_backup_journal_active;
                    } else if (new PendingBackupImport(context).hasPending()) {
                        failureResId = R.string.import_backup_already_queued;
                    }
                } catch (IOException e) {
                    failureResId = R.string.import_backup_error;
                } catch (RuntimeException e) {
                    failureResId = R.string.import_backup_error;
                }
            }
            if (failureResId == 0) {
                try {
                    stream = context.getContentResolver().openInputStream(uri);
                } catch (IOException e) {
                    failureResId = R.string.import_backup_error;
                } catch (RuntimeException e) {
                    failureResId = R.string.import_backup_error;
                }
                if (stream == null && failureResId == 0) {
                    failureResId = R.string.import_backup_error;
                }
            }
            if (failureResId == 0) {
                try {
                    new PendingBackupImport(context).queue(stream);
                    queued = true;
                } catch (BackupTransfer.BackupTransferException e) {
                    failureResId = R.string.import_backup_invalid;
                } catch (IOException e) {
                    failureResId = R.string.import_backup_invalid;
                } catch (RuntimeException e) {
                    failureResId = R.string.import_backup_error;
                }
            }
        } catch (IOException e) {
            failureResId = R.string.import_backup_error;
        } catch (RuntimeException e) {
            failureResId = R.string.import_backup_error;
        } finally {
            if (stream != null) {
                try {
                    stream.close();
                } catch (IOException ignored) {
                }
            }
            if (lease != null) {
                try {
                    lease.close();
                } catch (IOException ignored) {
                }
            }
        }

        final boolean success = queued;
        final int resultResId = failureResId;
        final WeakReference<Callback> pendingCallback;
        synchronized (LOCK) {
            state = success || resultResId == R.string.import_backup_already_queued
                    ? STATE_QUEUED
                    : STATE_IDLE;
            pendingCallback = callbackRef;
            callbackRef = null;
        }
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                Callback callback = pendingCallback == null ? null : pendingCallback.get();
                if (callback == null) {
                    return;
                }
                if (success) {
                    callback.onImportQueued();
                } else {
                    callback.onImportFailed(resultResId);
                }
            }
        });
    }

    private static Context application(Context context) {
        Context applicationContext = context.getApplicationContext();
        return applicationContext != null ? applicationContext : context;
    }
}
