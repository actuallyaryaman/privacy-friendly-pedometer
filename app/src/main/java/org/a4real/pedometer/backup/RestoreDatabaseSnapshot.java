package org.a4real.pedometer.backup;

import android.content.Context;
import android.os.Build;
import android.util.AtomicFile;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.HashMap;
import java.util.Map;

public final class RestoreDatabaseSnapshot {

    private static final Charset ASCII = Charset.forName("US-ASCII");
    private static final String DIRECTORY_NAME = "restore-database-snapshot";
    private static final String MANIFEST_NAME = "snapshot.manifest";
    private static final String VERSION = "1";
    private static final int BUFFER_SIZE = 8192;

    private static final String[] DATABASES = {
            "StepCount.db",
            "TrainingSessions.db",
            "WalkingModes.db"
    };

    private static final String[] SUFFIXES = {
            "",
            "-journal",
            "-wal",
            "-shm"
    };

    private static final String[] ENTRIES = new String[DATABASES.length * SUFFIXES.length];

    static {
        int index = 0;
        for (String database : DATABASES) {
            for (String suffix : SUFFIXES) {
                ENTRIES[index++] = database + suffix;
            }
        }
    }

    private final Context context;
    private final File snapshotDirectory;

    public RestoreDatabaseSnapshot(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        this.context = context.getApplicationContext() != null
                ? context.getApplicationContext()
                : context;
        this.snapshotDirectory = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                ? new File(this.context.getNoBackupFilesDir(), DIRECTORY_NAME)
                : this.context.getDir(DIRECTORY_NAME, Context.MODE_PRIVATE);
    }

    public synchronized boolean hasSnapshot() {
        return snapshotDirectory.exists();
    }

    public synchronized void create() throws IOException {
        if (snapshotDirectory.exists()) {
            throw new IOException("Snapshot already exists");
        }
        if (!snapshotDirectory.mkdirs()) {
            throw new IOException("Could not create snapshot directory");
        }

        try {
            Map<String, Entry> entries = new HashMap<>();
            for (String name : ENTRIES) {
                File source = context.getDatabasePath(name);
                if (!source.exists()) {
                    entries.put(name, new Entry(false, 0));
                } else if (!source.isFile()) {
                    throw new IOException("Database path is not a file: " + name);
                } else {
                    long size = source.length();
                    copy(source, new File(snapshotDirectory, name), size);
                    entries.put(name, new Entry(true, size));
                }
            }
            writeManifest(entries);
        } catch (IOException e) {
            addCleanup(e, deleteRecursively(snapshotDirectory));
            throw e;
        } catch (RuntimeException e) {
            addCleanup(e, deleteRecursively(snapshotDirectory));
            throw e;
        }
    }

    public synchronized void rollback() throws IOException {
        Map<String, Entry> entries = readManifest();

        for (String name : ENTRIES) {
            Entry entry = entries.get(name);
            if (entry.present) {
                File source = new File(snapshotDirectory, name);
                if (!source.isFile() || source.length() != entry.size) {
                    throw new IOException("Snapshot file is missing or changed: " + name);
                }
            }
        }

        for (String database : DATABASES) {
            for (String suffix : SUFFIXES) {
                deleteIfExists(context.getDatabasePath(database + suffix));
            }
        }

        for (String name : ENTRIES) {
            Entry entry = entries.get(name);
            if (entry.present) {
                install(new File(snapshotDirectory, name), context.getDatabasePath(name), entry.size);
            }
        }
    }

    public synchronized void clear() throws IOException {
        IOException failure = deleteRecursively(snapshotDirectory);
        if (failure != null) {
            throw failure;
        }
    }

    private Map<String, Entry> readManifest() throws IOException {
        File manifest = new File(snapshotDirectory, MANIFEST_NAME);
        if (!manifest.isFile()) {
            throw new IOException("Snapshot manifest is missing");
        }

        String[] lines = new String[ENTRIES.length + 1];
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(manifest), ASCII));
        try {
            for (int i = 0; i < lines.length; i++) {
                lines[i] = reader.readLine();
                if (lines[i] == null) {
                    throw new IOException("Snapshot manifest is truncated");
                }
            }
            if (reader.readLine() != null) {
                throw new IOException("Snapshot manifest has trailing data");
            }
        } finally {
            reader.close();
        }

        if (!VERSION.equals(lines[0])) {
            throw new IOException("Unsupported snapshot manifest version");
        }

        Map<String, Entry> entries = new HashMap<>();
        for (int i = 0; i < ENTRIES.length; i++) {
            String line = lines[i + 1];
            String[] parts = line.split(" ", -1);
            if (parts.length != 3 || !ENTRIES[i].equals(parts[0])) {
                throw new IOException("Invalid snapshot manifest entry");
            }

            boolean present;
            if ("1".equals(parts[1])) {
                present = true;
            } else if ("0".equals(parts[1])) {
                present = false;
            } else {
                throw new IOException("Invalid snapshot presence flag");
            }

            long size;
            try {
                size = Long.parseLong(parts[2]);
            } catch (NumberFormatException e) {
                throw new IOException("Invalid snapshot size", e);
            }
            if (size < 0 || (!present && size != 0)) {
                throw new IOException("Invalid snapshot size");
            }
            entries.put(parts[0], new Entry(present, size));
        }
        return entries;
    }

    private void writeManifest(Map<String, Entry> entries) throws IOException {
        StringBuilder builder = new StringBuilder();
        builder.append(VERSION).append('\n');
        for (String name : ENTRIES) {
            Entry entry = entries.get(name);
            if (entry == null) {
                throw new IOException("Missing snapshot manifest entry: " + name);
            }
            builder.append(name)
                    .append(' ')
                    .append(entry.present ? '1' : '0')
                    .append(' ')
                    .append(entry.size)
                    .append('\n');
        }

        AtomicFile manifest = new AtomicFile(new File(snapshotDirectory, MANIFEST_NAME));
        FileOutputStream output = null;
        try {
            output = manifest.startWrite();
            output.write(builder.toString().getBytes(ASCII));
            manifest.finishWrite(output);
        } catch (IOException e) {
            if (output != null) {
                manifest.failWrite(output);
            }
            throw e;
        }
    }

    private static void install(File source, File target, long size) throws IOException {
        File parent = target.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
            throw new IOException("Could not prepare database directory");
        }

        File temporary = new File(parent, target.getName() + ".restore-tmp");
        deleteIfExists(temporary);

        try {
            copy(source, temporary, size);
            if (!temporary.renameTo(target)) {
                throw new IOException("Could not install database file: " + target.getName());
            }
            if (target.length() != size) {
                throw new IOException("Installed database file has wrong size: " + target.getName());
            }
        } catch (IOException e) {
            IOException cleanup = deleteIfExistsForCleanup(temporary);
            if (cleanup != null) {
                e.addSuppressed(cleanup);
            }
            throw e;
        }
    }

    private static void copy(File source, File target, long expectedSize) throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        long total = 0;
        FileInputStream input = new FileInputStream(source);
        try {
            FileOutputStream output = new FileOutputStream(target);
            try {
                int read;
                while ((read = input.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                    total += read;
                }
                output.getFD().sync();
            } finally {
                output.close();
            }
        } finally {
            input.close();
        }
        if (total != expectedSize) {
            throw new IOException("Source file changed while copying: " + source.getName());
        }
    }

    private static void deleteIfExists(File file) throws IOException {
        if (!file.exists()) {
            return;
        }
        if (!file.isFile() || !file.delete()) {
            throw new IOException("Could not delete database file: " + file.getName());
        }
    }

    private static IOException deleteIfExistsForCleanup(File file) {
        if (!file.exists()) {
            return null;
        }
        if (!file.isFile()) {
            return new IOException("Could not delete temporary file: " + file.getName());
        }
        return file.delete() ? null : new IOException("Could not delete temporary file: " + file.getName());
    }

    private static IOException deleteRecursively(File file) {
        if (!file.exists()) {
            return null;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    IOException failure = deleteRecursively(child);
                    if (failure != null) {
                        return failure;
                    }
                }
            }
        }
        return file.delete() ? null : new IOException("Could not delete: " + file.getName());
    }

    private static void addCleanup(IOException failure, IOException cleanup) {
        if (cleanup != null) {
            failure.addSuppressed(cleanup);
        }
    }

    private static void addCleanup(RuntimeException failure, IOException cleanup) {
        if (cleanup != null) {
            failure.addSuppressed(cleanup);
        }
    }

    private static final class Entry {
        private final boolean present;
        private final long size;

        private Entry(boolean present, long size) {
            this.present = present;
            this.size = size;
        }
    }
}
