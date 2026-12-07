package org.a4real.pedometer.backup;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import org.a4real.pedometer.activities.SplashActivity;

import org.a4real.pedometer.persistence.StepCountDbHelper;
import org.a4real.pedometer.persistence.StepCountPersistenceHelper;
import org.a4real.pedometer.persistence.TrainingDbHelper;
import org.a4real.pedometer.persistence.WalkingModeDbHelper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class RestoreStartupRecovery {

    public interface Listener {
        void onRecoveryStarted();

        void onRecoveryFinished(boolean success);

        void onPendingApplyStarted();

        void onPendingApplyFinished(boolean success);

        void onPendingDiscardStarted();

        void onPendingDiscardFinished(boolean success);
    }

    private interface MaintenanceTask {
        void run() throws IOException;
    }

    private enum Operation {
        RECOVERY,
        APPLY_PENDING,
        DISCARD_PENDING
    }

    private static final Object LOCK = new Object();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final Set<Listener> LISTENERS = new HashSet<>();

    private static Context appContext;
    private static boolean running;
    private static Operation runningOperation;
    private static Operation lastOperation;
    private static boolean lastSuccess;
    private static boolean attempted;
    private static boolean pauseHeld;

    private RestoreStartupRecovery() {
    }

    public static boolean isBlocking(Context context) {
        try {
            return readState(context) != RestoreJournal.State.ABSENT;
        } catch (IOException e) {
            return true;
        } catch (RuntimeException e) {
            return true;
        }
    }

    public static RestoreJournal.State readState(Context context) throws IOException {
        return new RestoreJournal(application(context)).read();
    }

    public static boolean requiresRestoreRoute(Context context) {
        return RestoreTrackingPause.isPaused() || isBlocking(context);
    }

    public static boolean routeToSplashIfActive(Activity activity) {
        if (activity == null || !requiresRestoreRoute(activity)) {
            return false;
        }
        activity.startActivity(new Intent(activity, SplashActivity.class));
        activity.finish();
        return true;
    }

    public static void attach(Context context, Listener listener) {
        if (listener == null) {
            throw new IllegalArgumentException("listener == null");
        }
        final Context target = application(context);
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                Operation started = null;
                Operation finished = null;
                boolean finishedSuccess = false;
                boolean launchRecovery = false;
                synchronized (LOCK) {
                    appContext = target;
                    LISTENERS.add(listener);
                    if (running) {
                        started = runningOperation;
                    } else if (lastOperation != null) {
                        finished = lastOperation;
                        finishedSuccess = lastSuccess;
                    } else if (!attempted && isUnresolved(target)) {
                        launchRecovery = true;
                    }
                }
                if (started != null) {
                    dispatchStarted(listener, started);
                } else if (finished != null) {
                    dispatchFinished(listener, finished, finishedSuccess);
                } else if (launchRecovery) {
                    launchRecovery();
                }
            }
        });
    }

    public static void detach(Listener listener) {
        if (listener == null) {
            return;
        }
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                synchronized (LOCK) {
                    LISTENERS.remove(listener);
                }
            }
        });
    }

    public static void retry(Context context) {
        final Context target = application(context);
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                synchronized (LOCK) {
                    if (running) {
                        return;
                    }
                    appContext = target;
                    attempted = false;
                    lastOperation = null;
                }
                launchRecovery();
            }
        });
    }

    public static void requestPendingApply(Context context) {
        final Context target = application(context);
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                synchronized (LOCK) {
                    appContext = target;
                }
                if (!beginOperation(Operation.APPLY_PENDING)) {
                    return;
                }
                dispatchStartedToAll(Operation.APPLY_PENDING);
                acquirePauseThen(Operation.APPLY_PENDING, new Runnable() {
                    @Override
                    public void run() {
                        beginMaintenance(Operation.APPLY_PENDING, true, new MaintenanceTask() {
                            @Override
                            public void run() throws IOException {
                                Context workerContext = appContext;
                                new LocalRestoreCoordinator(workerContext).applyPending();
                                if (new RestoreJournal(workerContext).read() != RestoreJournal.State.ABSENT
                                        || new PendingBackupImport(workerContext).hasPending()) {
                                    throw new IOException("Restore journal is not clean");
                                }
                            }
                        });
                    }
                });
            }
        });
    }

    public static void requestPendingDiscard(Context context) {
        final Context target = application(context);
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                synchronized (LOCK) {
                    appContext = target;
                }
                if (!beginOperation(Operation.DISCARD_PENDING)) {
                    return;
                }
                dispatchStartedToAll(Operation.DISCARD_PENDING);
                beginMaintenance(Operation.DISCARD_PENDING, false, new MaintenanceTask() {
                    @Override
                    public void run() throws IOException {
                        new PendingBackupImport(appContext).clear();
                    }
                });
            }
        });
    }

    private static boolean beginOperation(Operation operation) {
        synchronized (LOCK) {
            if (running) {
                return false;
            }
            running = true;
            runningOperation = operation;
            if (operation == Operation.RECOVERY) {
                attempted = true;
            }
            return true;
        }
    }

    private static void launchRecovery() {
        if (!beginOperation(Operation.RECOVERY)) {
            return;
        }
        acquirePauseThen(Operation.RECOVERY, new Runnable() {
            @Override
            public void run() {
                beginMaintenance(Operation.RECOVERY, true, new MaintenanceTask() {
                    @Override
                    public void run() throws IOException {
                        Context workerContext = appContext;
                        new LocalRestoreCoordinator(workerContext).recover();
                        if (new RestoreJournal(workerContext).read() != RestoreJournal.State.ABSENT) {
                            throw new IOException("Restore journal is not clean");
                        }
                    }
                });
            }
        });
    }

    private static void acquirePauseThen(final Operation operation, final Runnable begin) {
        boolean held;
        synchronized (LOCK) {
            held = pauseHeld;
        }
        if (held) {
            begin.run();
            return;
        }
        RestoreTrackingPause.requestPause(appContext, new RestoreTrackingPause.Callback() {
            @Override
            public void onResult(boolean ready, String limitation) {
                if (ready) {
                    synchronized (LOCK) {
                        pauseHeld = true;
                    }
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            synchronized (LOCK) {
                                if (!running || runningOperation != operation || !pauseHeld) {
                                    return;
                                }
                            }
                            begin.run();
                        }
                    });
                    return;
                }
                RestoreTrackingPause.release();
                finish(operation, false, isTerminalClean(appContext));
            }
        });
    }

    private static void beginMaintenance(final Operation operation, final boolean closeHandles,
                                         final MaintenanceTask task) {
        final Context context = appContext;
        WORKER.execute(new Runnable() {
            @Override
            public void run() {
                RestoreMaintenanceLease lease = null;
                boolean success = true;
                try {
                    lease = RestoreMaintenanceLease.acquire(context);
                    if (lease == null) {
                        throw new IOException("Another maintenance operation is active");
                    }
                    if (closeHandles) {
                        closeCachedHandles();
                    }
                    task.run();
                } catch (IOException e) {
                    success = false;
                } catch (RuntimeException e) {
                    success = false;
                } finally {
                    if (lease != null) {
                        try {
                            lease.close();
                        } catch (IOException e) {
                            success = false;
                        }
                    }
                }
                final boolean result = success;
                final boolean clean = isTerminalClean(context);
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        finish(operation, result, clean);
                    }
                });
            }
        });
    }

    private static void closeCachedHandles() {
        StepCountDbHelper.closeCachedDatabase();
        StepCountPersistenceHelper.closeCachedDatabase();
        TrainingDbHelper.closeCachedDatabase();
        WalkingModeDbHelper.closeCachedDatabase();
    }

    private static void finish(Operation operation, boolean successful, boolean cleanTerminal) {
        List<Listener> listeners;
        synchronized (LOCK) {
            running = false;
            runningOperation = null;
            lastOperation = operation;
            lastSuccess = successful;
            if (successful || cleanTerminal) {
                RestoreTrackingPause.release();
                pauseHeld = false;
            }
            listeners = new ArrayList<>(LISTENERS);
        }
        for (Listener listener : listeners) {
            dispatchFinished(listener, operation, successful);
        }
    }

    private static boolean isUnresolved(Context context) {
        try {
            return new RestoreJournal(context).read() != RestoreJournal.State.ABSENT;
        } catch (IOException e) {
            return true;
        } catch (RuntimeException e) {
            return true;
        }
    }

    private static boolean isTerminalClean(Context context) {
        try {
            return new RestoreJournal(context).read() == RestoreJournal.State.ABSENT
                    && !new PendingBackupImport(context).hasPending();
        } catch (IOException e) {
            return false;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void dispatchStartedToAll(Operation operation) {
        List<Listener> listeners;
        synchronized (LOCK) {
            listeners = new ArrayList<>(LISTENERS);
        }
        for (Listener listener : listeners) {
            dispatchStarted(listener, operation);
        }
    }

    private static void dispatchStarted(Listener listener, Operation operation) {
        switch (operation) {
            case RECOVERY:
                listener.onRecoveryStarted();
                break;
            case APPLY_PENDING:
                listener.onPendingApplyStarted();
                break;
            case DISCARD_PENDING:
                listener.onPendingDiscardStarted();
                break;
            default:
                throw new IllegalStateException("Unknown operation");
        }
    }

    private static void dispatchFinished(Listener listener, Operation operation, boolean success) {
        switch (operation) {
            case RECOVERY:
                listener.onRecoveryFinished(success);
                break;
            case APPLY_PENDING:
                listener.onPendingApplyFinished(success);
                break;
            case DISCARD_PENDING:
                listener.onPendingDiscardFinished(success);
                break;
            default:
                throw new IllegalStateException("Unknown operation");
        }
    }

    private static Context application(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        Context applicationContext = context.getApplicationContext();
        return applicationContext != null ? applicationContext : context;
    }
}
