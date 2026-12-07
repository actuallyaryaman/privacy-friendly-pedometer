package org.a4real.pedometer.backup;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public final class PendingBackupImport {

    private static final Object LOCK = new Object();
    private static final String DIRECTORY_NAME = "pending-backup-import";
    private static final String PENDING_NAME = "pending.backup";
    private static final String TEMP_PREFIX = "pending-backup-";
    private static final int BUFFER_SIZE = 8192;

    private final Context context;

    public PendingBackupImport(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        this.context = context.getApplicationContext() != null
                ? context.getApplicationContext()
                : context;
    }

    public void queue(InputStream envelope) throws IOException {
        if (envelope == null) {
            throw new IllegalArgumentException("envelope == null");
        }
        synchronized (LOCK) {
            File directory = directory();
            ensureDirectory(directory);
            File pending = new File(directory, PENDING_NAME);
            if (pending.exists()) {
                throw new IOException("Pending backup import already queued");
            }

            File temporary = File.createTempFile(TEMP_PREFIX, ".tmp", directory);
            try {
                copyBounded(envelope, temporary);
                validate(temporary);
                if (pending.exists()) {
                    throw new IOException("Pending backup import already queued");
                }
                if (!temporary.renameTo(pending)) {
                    throw new IOException("Could not publish pending backup import");
                }
            } catch (IOException e) {
                deleteForCleanup(temporary, e);
                throw e;
            } catch (RuntimeException e) {
                deleteForCleanup(temporary, e);
                throw e;
            }
        }
    }

    public boolean hasPending() throws IOException {
        synchronized (LOCK) {
            return new File(directory(), PENDING_NAME).isFile();
        }
    }

    public BackupStaging openPending() throws IOException {
        synchronized (LOCK) {
            File pending = new File(directory(), PENDING_NAME);
            if (!pending.isFile()) {
                throw new IOException("No pending backup import");
            }
            return stage(payloadOf(pending));
        }
    }

    public void clear() throws IOException {
        synchronized (LOCK) {
            File directory = directory();
            IOException failure = deleteQuietly(new File(directory, PENDING_NAME));
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isFile() && file.getName().startsWith(TEMP_PREFIX)) {
                        IOException cleanup = deleteQuietly(file);
                        if (cleanup != null) {
                            if (failure == null) {
                                failure = cleanup;
                            } else {
                                failure.addSuppressed(cleanup);
                            }
                        }
                    }
                }
            }
            if (failure != null) {
                throw failure;
            }
        }
    }

    private File directory() throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            File base = context.getNoBackupFilesDir();
            if (base == null) {
                throw new IOException("No-backup directory is unavailable");
            }
            return new File(base, DIRECTORY_NAME);
        }
        return context.getDir(DIRECTORY_NAME, Context.MODE_PRIVATE);
    }

    private void validate(File file) throws IOException {
        BackupStaging staging = stage(payloadOf(file));
        staging.close();
    }

    private BackupStaging stage(String payload) throws IOException {
        BackupStaging staging = new BackupStaging(context);
        try {
            staging.read(payload);
            return staging;
        } catch (IOException e) {
            closeAfterFailure(staging, e);
            throw e;
        } catch (RuntimeException e) {
            closeAfterFailure(staging, e);
            throw e;
        }
    }

    private static String payloadOf(File file) throws IOException {
        InputStream input = new FileInputStream(file);
        try {
            return BackupTransfer.readLocalImport(input);
        } finally {
            input.close();
        }
    }

    private static void copyBounded(InputStream input, File target) throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        long total = 0;
        FileOutputStream output = new FileOutputStream(target);
        try {
            int read;
            while ((read = input.read(buffer)) != -1) {
                if (read > BackupTransfer.MAX_ENVELOPE_BYTES - total) {
                    throw new IOException("Backup import exceeds "
                            + BackupTransfer.MAX_ENVELOPE_BYTES + " bytes");
                }
                output.write(buffer, 0, read);
                total += read;
            }
            output.getFD().sync();
        } finally {
            output.close();
        }
    }

    private static void ensureDirectory(File directory) throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Could not create pending backup import directory");
        }
    }

    private static void closeAfterFailure(BackupStaging staging, Throwable failure) {
        try {
            staging.close();
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
    }

    private static void deleteForCleanup(File file, Throwable failure) {
        IOException cleanup = deleteQuietly(file);
        if (cleanup != null) {
            failure.addSuppressed(cleanup);
        }
    }

    private static IOException deleteQuietly(File file) {
        if (!file.exists()) {
            return null;
        }
        return file.delete()
                ? null
                : new IOException("Could not delete file: " + file.getName());
    }
}
