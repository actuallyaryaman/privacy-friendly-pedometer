package org.a4real.pedometer.backup;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.a4real.pedometer.R;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

public final class UpstreamBackupExporter {
    private static final AtomicBoolean EXPORT_IN_FLIGHT = new AtomicBoolean();
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private final Context context;
    private final Handler mainHandler;
    private final ExecutorService executor;

    public UpstreamBackupExporter(Context context) {
        this.context = context.getApplicationContext();
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.executor = Executors.newSingleThreadExecutor();
    }

    public static boolean isExportInFlight() {
        return EXPORT_IN_FLIGHT.get();
    }

    public boolean export(Uri uri, long timestamp) {
        if (uri == null) {
            throw new IllegalArgumentException("uri == null");
        }
        if (!EXPORT_IN_FLIGHT.compareAndSet(false, true)) {
            return false;
        }
        try {
            executor.execute(new Runnable() {
                @Override
                public void run() {
                    runExport(uri, timestamp);
                }
            });
            return true;
        } catch (RejectedExecutionException e) {
            EXPORT_IN_FLIGHT.set(false);
            return false;
        }
    }

    private void runExport(Uri uri, long timestamp) {
        try {
            BoundedByteArrayOutputStream payloadBuffer =
                    new BoundedByteArrayOutputStream(BackupTransfer.MAX_ENVELOPE_BYTES);
            boolean created = new BackupCreator().writeUpstreamBackup(context, payloadBuffer);
            if (!created) {
                toast(payloadBuffer.overflowed
                        ? R.string.export_upstream_backup_too_large
                        : R.string.export_upstream_backup_error);
                return;
            }
            if (payloadBuffer.size() == 0) {
                toast(R.string.export_upstream_backup_error);
                return;
            }

            String payload = new String(payloadBuffer.toByteArray(), UTF_8);
            CountingOutputStream counter =
                    new CountingOutputStream(BackupTransfer.MAX_ENVELOPE_BYTES);
            try {
                BackupTransfer.wrapForUpstream(payload, timestamp, counter);
            } catch (EnvelopeTooLargeException e) {
                toast(R.string.export_upstream_backup_too_large);
                return;
            } catch (IOException e) {
                toast(R.string.export_upstream_backup_error);
                return;
            }

            try (OutputStream output = context.getContentResolver().openOutputStream(uri, "wt")) {
                if (output == null) {
                    toast(R.string.export_upstream_backup_error);
                    return;
                }
                BackupTransfer.wrapForUpstream(payload, timestamp, output);
            } catch (IOException | SecurityException e) {
                toast(R.string.export_upstream_backup_error);
                return;
            }
            toast(R.string.export_upstream_backup_success);
        } finally {
            EXPORT_IN_FLIGHT.set(false);
        }
    }

    private void toast(final int message) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(context, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    public void close() {
        executor.shutdown();
    }

    private static final class BoundedByteArrayOutputStream extends ByteArrayOutputStream {
        private final int limit;
        private boolean overflowed;

        BoundedByteArrayOutputStream(int limit) {
            this.limit = limit;
        }

        @Override
        public synchronized void write(int b) {
            ensureCapacity(1);
            super.write(b);
        }

        @Override
        public synchronized void write(byte[] bytes, int offset, int length) {
            ensureCapacity(length);
            super.write(bytes, offset, length);
        }

        private void ensureCapacity(int length) {
            if (length > limit - count) {
                overflowed = true;
                throw new IllegalStateException("Backup payload exceeds limit");
            }
        }
    }

    private static final class CountingOutputStream extends OutputStream {
        private final int limit;
        private int count;

        CountingOutputStream(int limit) {
            this.limit = limit;
        }

        @Override
        public void write(int b) throws IOException {
            add(1);
        }

        @Override
        public void write(byte[] bytes, int offset, int length) throws IOException {
            add(length);
        }

        private void add(int length) throws IOException {
            if (length > limit - count) {
                throw new EnvelopeTooLargeException();
            }
            count += length;
        }
    }

    private static final class EnvelopeTooLargeException extends IOException {
        private static final long serialVersionUID = 1L;
    }
}
