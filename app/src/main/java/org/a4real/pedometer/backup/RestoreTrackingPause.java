package org.a4real.pedometer.backup;

import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.Looper;

import org.a4real.pedometer.Factory;
import org.a4real.pedometer.services.AbstractStepDetectorService;
import org.a4real.pedometer.utils.StepDetectionServiceHelper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class RestoreTrackingPause {

    public interface Callback {
        void onResult(boolean ready, String limitation);
    }

    private static final int IDLE = 0;
    private static final int PAUSING = 1;
    private static final int PAUSED = 2;
    private static final int FAILED = 3;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Set<AbstractStepDetectorService> RUNNING = new HashSet<>();
    private static final Map<AbstractStepDetectorService, Integer> BOUND = new HashMap<>();
    private static final Set<ServiceConnection> BINDINGS = new HashSet<>();

    private static volatile int state = IDLE;
    private static Callback callback;
    private static int inFlightReceivers;

    private RestoreTrackingPause() {
    }

    public static void requestPause(Context context, Callback result) {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        if (result == null) {
            throw new IllegalArgumentException("result == null");
        }
        Context application = context.getApplicationContext();
        Context target = application != null ? application : context;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                requestPauseOnMain(target, result);
            }
        });
    }

    public static void release() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                int previous = state;
                state = IDLE;
                Callback pending = callback;
                callback = null;
                if (previous == PAUSING && pending != null) {
                    pending.onResult(false, "released");
                }
            }
        });
    }

    public static boolean isPaused() {
        return state != IDLE;
    }

    public static boolean bindDetector(Context context, ServiceConnection connection) {
        requireMain();
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        if (connection == null) {
            throw new IllegalArgumentException("connection == null");
        }
        if (state != IDLE) {
            return false;
        }
        if (BINDINGS.contains(connection)) {
            return false;
        }
        BINDINGS.add(connection);
        boolean bound;
        try {
            Intent intent = new Intent(context, Factory.getStepDetectorServiceClass(context));
            bound = context.bindService(intent, connection, Context.BIND_AUTO_CREATE);
        } catch (RuntimeException e) {
            BINDINGS.remove(connection);
            throw e;
        }
        if (!bound) {
            BINDINGS.remove(connection);
            return false;
        }
        return true;
    }

    public static boolean unbindDetector(Context context, ServiceConnection connection) {
        requireMain();
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        if (connection == null) {
            throw new IllegalArgumentException("connection == null");
        }
        if (!BINDINGS.contains(connection)) {
            return false;
        }
        try {
            context.unbindService(connection);
        } catch (IllegalArgumentException e) {
            return false;
        }
        BINDINGS.remove(connection);
        return true;
    }

    public static void onReceiverStarted() {
        inFlightReceivers++;
    }

    public static void onReceiverFinished() {
        if (inFlightReceivers > 0) {
            inFlightReceivers--;
        }
    }

    public static void onDetectorCreated(AbstractStepDetectorService service) {
        RUNNING.add(service);
    }

    public static void onDetectorBound(AbstractStepDetectorService service) {
        Integer count = BOUND.get(service);
        BOUND.put(service, count == null ? 1 : count + 1);
        if (state == PAUSING) {
            failPausing("detector bound during pause");
        }
    }

    public static void onDetectorUnbound(AbstractStepDetectorService service) {
        Integer count = BOUND.get(service);
        if (count == null) {
            return;
        }
        if (count <= 1) {
            BOUND.remove(service);
        } else {
            BOUND.put(service, count - 1);
        }
    }

    public static void onDetectorDestroyed(AbstractStepDetectorService service) {
        RUNNING.remove(service);
        BOUND.remove(service);
        if (state == PAUSING && RUNNING.isEmpty()) {
            ready();
        }
    }

    private static void requestPauseOnMain(Context context, Callback requested) {
        if (state == PAUSING) {
            requested.onResult(false, "pause request already pending");
            return;
        }
        if (state != IDLE) {
            requested.onResult(false, "already paused");
            return;
        }
        if (inFlightReceivers > 0) {
            requested.onResult(false, "persistence receiver in flight");
            return;
        }
        if (!BINDINGS.isEmpty()) {
            requested.onResult(false, "detector binding live");
            return;
        }
        if (!BOUND.isEmpty()) {
            requested.onResult(false, "detector bound");
            return;
        }
        callback = requested;
        state = PAUSING;
        try {
            StepDetectionServiceHelper.stopStepDetection(context);
        } catch (RuntimeException e) {
            failPausing("detector stop failed");
            return;
        }
        if (RUNNING.isEmpty()) {
            ready();
        }
    }

    private static void ready() {
        if (state != PAUSING) {
            return;
        }
        if (!BINDINGS.isEmpty()) {
            failPausing("detector binding live");
            return;
        }
        if (inFlightReceivers > 0) {
            failPausing("persistence receiver in flight");
            return;
        }
        state = PAUSED;
        Callback completed = callback;
        callback = null;
        if (completed != null) {
            completed.onResult(true, null);
        }
    }

    private static void failPausing(String limitation) {
        if (state != PAUSING) {
            return;
        }
        state = FAILED;
        Callback failed = callback;
        callback = null;
        if (failed != null) {
            failed.onResult(false, limitation);
        }
    }

    private static void requireMain() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            throw new IllegalStateException("detector binding must be on main thread");
        }
    }

    private static void runOnMain(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            MAIN.post(action);
        }
    }
}
