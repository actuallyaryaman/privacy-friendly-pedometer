package org.a4real.pedometer.backup;

import android.content.Context;
import android.os.Build;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;

public final class RestoreMaintenanceLease implements Closeable {

    private static final String DIRECTORY_NAME = "restore-maintenance";
    private static final String FILE_NAME = "restore-maintenance.lock";

    private final Context context;
    private final RandomAccessFile file;
    private final FileLock lock;
    private boolean closed;

    private RestoreMaintenanceLease(Context context, RandomAccessFile file, FileLock lock) {
        this.context = context;
        this.file = file;
        this.lock = lock;
    }

    public static RestoreMaintenanceLease acquire(Context context) throws IOException {
        Context applicationContext = context.getApplicationContext();
        Context storageContext = applicationContext != null ? applicationContext : context;

        File directory;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            directory = storageContext.getNoBackupFilesDir();
        } else {
            directory = storageContext.getDir(DIRECTORY_NAME, Context.MODE_PRIVATE);
        }
        if (directory == null) {
            throw new IOException("Restore maintenance directory is unavailable");
        }
        if (!directory.exists() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Could not create restore maintenance directory");
        }

        RandomAccessFile file = new RandomAccessFile(new File(directory, FILE_NAME), "rw");
        FileLock lock;
        try {
            FileChannel channel = file.getChannel();
            lock = channel.tryLock();
        } catch (OverlappingFileLockException e) {
            closeQuietly(file);
            return null;
        } catch (IOException e) {
            closeQuietly(file);
            throw e;
        }

        if (lock == null) {
            closeQuietly(file);
            return null;
        }

        return new RestoreMaintenanceLease(storageContext, file, lock);
    }

    public boolean isJournalAbsent() throws IOException {
        return new RestoreJournal(context).read() == RestoreJournal.State.ABSENT;
    }

    @Override
    public synchronized void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        try {
            if (lock.isValid()) {
                lock.release();
            }
        } finally {
            file.close();
        }
    }

    private static void closeQuietly(Closeable closeable) {
        try {
            closeable.close();
        } catch (IOException ignored) {
        }
    }
}
