package org.a4real.pedometer.backup;

import android.content.Context;
import android.os.Build;
import android.util.AtomicFile;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;

public final class RestoreJournal {

    public enum State {
        ABSENT,
        PREPARED,
        COMMITTED
    }

    private static final Charset ASCII = Charset.forName("US-ASCII");
    private static final String FILE_NAME = "restore-journal";
    private static final String FALLBACK_DIRECTORY = "restore-journal";

    private final AtomicFile file;

    public RestoreJournal(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        File directory = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                ? context.getNoBackupFilesDir()
                : context.getDir(FALLBACK_DIRECTORY, Context.MODE_PRIVATE);
        file = new AtomicFile(new File(directory, FILE_NAME));
    }

    public synchronized State read() throws IOException {
        return load();
    }

    public synchronized void markPrepared() throws IOException {
        require(State.ABSENT, State.PREPARED);
    }

    public synchronized void markCommitted() throws IOException {
        require(State.PREPARED, State.COMMITTED);
    }

    public synchronized void clearAfterRollback() throws IOException {
        clear(State.PREPARED);
    }

    public synchronized void clearAfterCommit() throws IOException {
        clear(State.COMMITTED);
    }

    private void require(State expected, State next) throws IOException {
        State current = load();
        if (current != expected) {
            throw new IllegalStateException("Cannot move restore journal from " + current + " to " + next);
        }
        write(next);
    }

    private void clear(State expected) throws IOException {
        State current = load();
        if (current != expected) {
            throw new IllegalStateException("Cannot clear restore journal in state " + current);
        }
        file.delete();
        if (file.getBaseFile().exists()) {
            throw new IOException("Could not delete restore journal");
        }
    }

    private State load() throws IOException {
        byte[] bytes;
        try {
            bytes = file.readFully();
        } catch (FileNotFoundException e) {
            if (!file.getBaseFile().exists()) {
                return State.ABSENT;
            }
            throw new IOException("Could not read restore journal", e);
        }
        String value = new String(bytes, ASCII);
        if ("PREPARED".equals(value)) {
            return State.PREPARED;
        }
        if ("COMMITTED".equals(value)) {
            return State.COMMITTED;
        }
        throw new IOException("Invalid restore journal state");
    }

    private void write(State state) throws IOException {
        FileOutputStream stream = null;
        try {
            stream = file.startWrite();
            stream.write(state.name().getBytes(ASCII));
            file.finishWrite(stream);
        } catch (IOException e) {
            if (stream != null) {
                file.failWrite(stream);
            }
            throw e;
        }
    }
}
