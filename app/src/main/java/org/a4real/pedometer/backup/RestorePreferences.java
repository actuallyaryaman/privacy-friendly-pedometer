package org.a4real.pedometer.backup;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.preference.PreferenceManager;
import android.util.AtomicFile;

import org.a4real.pedometer.tutorial.PrefManager;

import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RestorePreferences {

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final int MAGIC = 0x50524546;
    private static final int VERSION = 1;
    private static final int MAX_KEYS = 4096;
    private static final int MAX_TEXT_BYTES = 65536;
    private static final int MAX_SET_ITEMS = 4096;
    private static final int MAX_SNAPSHOT_BYTES = 16 * 1024 * 1024;
    private static final int FILE_DEFAULT = 0;
    private static final int FILE_TUTORIAL = 1;
    private static final int TYPE_ABSENT = 0;
    private static final int TYPE_BOOLEAN = 1;
    private static final int TYPE_INT = 2;
    private static final int TYPE_LONG = 3;
    private static final int TYPE_FLOAT = 4;
    private static final int TYPE_STRING = 5;
    private static final int TYPE_STRING_SET = 6;
    private static final String FILE_NAME = "restore-preferences.bin";
    private static final String DIRECTORY_NAME = "restore-preferences";
    private static final String FIRST_TIME_LAUNCH = "IsFirstTimeLaunch";

    private final Context context;
    private final BackupStaging.Preferences preferences;
    private final RestoreJournal journal;
    private final AtomicFile file;

    public RestorePreferences(Context context, BackupStaging.Preferences preferences, RestoreJournal journal) {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        if (preferences == null) {
            throw new IllegalArgumentException("preferences == null");
        }
        if (journal == null) {
            throw new IllegalArgumentException("journal == null");
        }
        this.context = context.getApplicationContext() != null
                ? context.getApplicationContext()
                : context;
        this.preferences = preferences;
        this.journal = journal;
        File directory = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                ? this.context.getNoBackupFilesDir()
                : this.context.getDir(DIRECTORY_NAME, Context.MODE_PRIVATE);
        if (directory == null) {
            throw new IllegalStateException("Preference snapshot directory is unavailable");
        }
        file = new AtomicFile(new File(directory, FILE_NAME));
    }

    public synchronized boolean hasSnapshot() {
        return file.getBaseFile().exists();
    }

    public synchronized void create() throws IOException {
        if (file.getBaseFile().exists()) {
            throw new IOException("Preference snapshot already exists");
        }

        List<Entry> entries = stagedEntries();
        Map<Key, Value> current = currentValues(entries);
        FileOutputStream stream = null;
        try {
            stream = file.startWrite();
            BoundedOutputStream bounded = new BoundedOutputStream(stream, MAX_SNAPSHOT_BYTES);
            DataOutputStream output = new DataOutputStream(new BufferedOutputStream(bounded));
            output.writeInt(MAGIC);
            output.writeInt(VERSION);
            output.writeInt(entries.size());
            for (Entry entry : entries) {
                output.writeByte(entry.key.file);
                writeString(output, entry.key.key);
                Value value = current.get(entry.key);
                if (value == null) {
                    throw new IOException("Missing preference value");
                }
                writeValue(output, value);
            }
            output.flush();
            stream.getFD().sync();
            file.finishWrite(stream);
        } catch (IOException e) {
            if (stream != null) {
                file.failWrite(stream);
            }
            throw e;
        } catch (RuntimeException e) {
            if (stream != null) {
                file.failWrite(stream);
            }
            throw new IOException("Could not write preference snapshot", e);
        }
    }

    public synchronized void apply() throws IOException {
        requirePrepared();
        List<Entry> staged = stagedEntries();
        List<Entry> saved = readSnapshot();
        requireSameKeys(staged, saved);

        SharedPreferences.Editor defaultEditor = defaultPreferences().edit();
        SharedPreferences.Editor tutorialEditor = tutorialPreferences().edit();
        boolean defaultChanged = false;
        boolean tutorialChanged = false;
        for (Entry entry : staged) {
            SharedPreferences.Editor editor = entry.key.file == FILE_DEFAULT ? defaultEditor : tutorialEditor;
            putValue(editor, entry.key.key, entry.value);
            if (entry.key.file == FILE_DEFAULT) {
                defaultChanged = true;
            } else {
                tutorialChanged = true;
            }
        }
        if (defaultChanged) {
            commit(defaultEditor, "default");
        }
        if (tutorialChanged) {
            commit(tutorialEditor, "tutorial");
        }
    }

    public synchronized void rollback() throws IOException {
        requirePrepared();
        List<Entry> saved = readSnapshot();

        SharedPreferences.Editor defaultEditor = defaultPreferences().edit();
        SharedPreferences.Editor tutorialEditor = tutorialPreferences().edit();
        boolean defaultChanged = false;
        boolean tutorialChanged = false;
        for (Entry entry : saved) {
            SharedPreferences.Editor editor = entry.key.file == FILE_DEFAULT ? defaultEditor : tutorialEditor;
            putValue(editor, entry.key.key, entry.value);
            if (entry.key.file == FILE_DEFAULT) {
                defaultChanged = true;
            } else {
                tutorialChanged = true;
            }
        }
        if (defaultChanged) {
            commit(defaultEditor, "default");
        }
        if (tutorialChanged) {
            commit(tutorialEditor, "tutorial");
        }
    }

    public synchronized void clear() throws IOException {
        file.delete();
        if (file.getBaseFile().exists()) {
            throw new IOException("Could not delete preference snapshot");
        }
    }

    private void requirePrepared() throws IOException {
        if (journal.read() != RestoreJournal.State.PREPARED) {
            throw new IOException("Restore journal is not prepared");
        }
    }

    private List<Entry> stagedEntries() throws IOException {
        List<Entry> entries = new ArrayList<>();
        Set<Key> keys = new HashSet<>();
        add(entries, keys, FILE_DEFAULT, preferences.booleans());
        add(entries, keys, FILE_DEFAULT, preferences.strings());
        add(entries, keys, FILE_DEFAULT, preferences.longs());
        add(entries, keys, FILE_DEFAULT, preferences.stringSets());
        Boolean firstTimeLaunch = preferences.firstTimeLaunch();
        if (firstTimeLaunch != null) {
            add(entries, keys, FILE_TUTORIAL, FIRST_TIME_LAUNCH, firstTimeLaunch);
        }
        if (entries.size() > MAX_KEYS) {
            throw new IOException("Too many preference keys");
        }
        return entries;
    }

    private static <T> void add(
            List<Entry> entries,
            Set<Key> keys,
            int file,
            Map<String, T> values) throws IOException {
        for (Map.Entry<String, T> entry : values.entrySet()) {
            add(entries, keys, file, entry.getKey(), entry.getValue());
        }
    }

    private static void add(
            List<Entry> entries,
            Set<Key> keys,
            int file,
            String key,
            Object value) throws IOException {
        if (key == null) {
            throw new IOException("Preference key is null");
        }
        Key entryKey = new Key(file, key);
        if (!keys.add(entryKey)) {
            throw new IOException("Duplicate preference key");
        }
        entries.add(new Entry(entryKey, Value.of(value)));
    }

    private Map<Key, Value> currentValues(List<Entry> entries) throws IOException {
        Map<String, ?> defaults = defaultPreferences().getAll();
        Map<String, ?> tutorials = tutorialPreferences().getAll();
        Map<Key, Value> values = new HashMap<>();
        for (Entry entry : entries) {
            Map<String, ?> source = entry.key.file == FILE_DEFAULT ? defaults : tutorials;
            values.put(entry.key, Value.of(source.get(entry.key.key)));
        }
        return values;
    }

    private List<Entry> readSnapshot() throws IOException {
        File base = file.getBaseFile();
        if (!base.isFile()) {
            throw new IOException("Preference snapshot is missing");
        }
        if (base.length() > MAX_SNAPSHOT_BYTES) {
            throw new IOException("Preference snapshot is too large");
        }

        try (FileInputStream stream = file.openRead();
             DataInputStream input = new DataInputStream(stream)) {
            if (input.readInt() != MAGIC) {
                throw new IOException("Invalid preference snapshot");
            }
            if (input.readInt() != VERSION) {
                throw new IOException("Unsupported preference snapshot version");
            }
            int count = input.readInt();
            if (count < 0 || count > MAX_KEYS) {
                throw new IOException("Too many preference keys");
            }
            List<Entry> entries = new ArrayList<>(count);
            Set<Key> keys = new HashSet<>();
            for (int i = 0; i < count; i++) {
                int fileId = input.readUnsignedByte();
                if (fileId != FILE_DEFAULT && fileId != FILE_TUTORIAL) {
                    throw new IOException("Unknown preference file");
                }
                String key = readString(input);
                Key entryKey = new Key(fileId, key);
                if (!keys.add(entryKey)) {
                    throw new IOException("Duplicate preference key");
                }
                entries.add(new Entry(entryKey, readValue(input)));
            }
            if (input.read() != -1) {
                throw new IOException("Preference snapshot has trailing data");
            }
            return entries;
        } catch (FileNotFoundException e) {
            throw new IOException("Preference snapshot is missing", e);
        } catch (RuntimeException e) {
            throw new IOException("Could not read preference snapshot", e);
        }
    }

    private static void requireSameKeys(List<Entry> staged, List<Entry> saved) throws IOException {
        if (staged.size() != saved.size()) {
            throw new IOException("Preference snapshot does not match staging");
        }
        Set<Key> stagedKeys = new HashSet<>();
        for (Entry entry : staged) {
            if (!stagedKeys.add(entry.key)) {
                throw new IOException("Duplicate staged preference");
            }
        }
        Set<Key> savedKeys = new HashSet<>();
        for (Entry entry : saved) {
            if (!savedKeys.add(entry.key)) {
                throw new IOException("Duplicate snapshot preference");
            }
        }
        if (!stagedKeys.equals(savedKeys)) {
            throw new IOException("Preference snapshot does not match staging");
        }
    }

    @SuppressWarnings("deprecation")
    private SharedPreferences defaultPreferences() {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    private SharedPreferences tutorialPreferences() {
        return context.getSharedPreferences(PrefManager.PREF_NAME, Context.MODE_PRIVATE);
    }

    private static void commit(SharedPreferences.Editor editor, String name) throws IOException {
        try {
            if (!editor.commit()) {
                throw new IOException("Could not commit " + name + " preferences");
            }
        } catch (RuntimeException e) {
            throw new IOException("Could not commit " + name + " preferences", e);
        }
    }

    private static void putValue(
            SharedPreferences.Editor editor,
            String key,
            Value value) throws IOException {
        switch (value.type) {
            case TYPE_ABSENT:
                editor.remove(key);
                break;
            case TYPE_BOOLEAN:
                editor.putBoolean(key, (Boolean) value.value);
                break;
            case TYPE_INT:
                editor.putInt(key, (Integer) value.value);
                break;
            case TYPE_LONG:
                editor.putLong(key, (Long) value.value);
                break;
            case TYPE_FLOAT:
                editor.putFloat(key, (Float) value.value);
                break;
            case TYPE_STRING:
                editor.putString(key, (String) value.value);
                break;
            case TYPE_STRING_SET:
                editor.putStringSet(key, stringSet(value));
                break;
            default:
                throw new IOException("Unknown preference type");
        }
    }

    private static void writeValue(DataOutputStream output, Value value) throws IOException {
        output.writeByte(value.type);
        switch (value.type) {
            case TYPE_ABSENT:
                break;
            case TYPE_BOOLEAN:
                output.writeBoolean((Boolean) value.value);
                break;
            case TYPE_INT:
                output.writeInt((Integer) value.value);
                break;
            case TYPE_LONG:
                output.writeLong((Long) value.value);
                break;
            case TYPE_FLOAT:
                output.writeFloat((Float) value.value);
                break;
            case TYPE_STRING:
                writeString(output, (String) value.value);
                break;
            case TYPE_STRING_SET:
                Set<String> values = stringSet(value);
                if (values.size() > MAX_SET_ITEMS) {
                    throw new IOException("String set is too large");
                }
                output.writeInt(values.size());
                for (String item : values) {
                    writeString(output, item);
                }
                break;
            default:
                throw new IOException("Unknown preference type");
        }
    }

    private static Value readValue(DataInputStream input) throws IOException {
        int type = input.readUnsignedByte();
        switch (type) {
            case TYPE_ABSENT:
                return Value.ABSENT;
            case TYPE_BOOLEAN:
                return new Value(TYPE_BOOLEAN, input.readBoolean());
            case TYPE_INT:
                return new Value(TYPE_INT, input.readInt());
            case TYPE_LONG:
                return new Value(TYPE_LONG, input.readLong());
            case TYPE_FLOAT:
                return new Value(TYPE_FLOAT, input.readFloat());
            case TYPE_STRING:
                return new Value(TYPE_STRING, readString(input));
            case TYPE_STRING_SET:
                int count = input.readInt();
                if (count < 0 || count > MAX_SET_ITEMS) {
                    throw new IOException("String set is too large");
                }
                Set<String> values = new LinkedHashSet<>();
                for (int i = 0; i < count; i++) {
                    String item = readString(input);
                    if (!values.add(item)) {
                        throw new IOException("Duplicate string set item");
                    }
                }
                return new Value(TYPE_STRING_SET, values);
            default:
                throw new IOException("Unknown preference type");
        }
    }

    private static void writeString(DataOutputStream output, String value) throws IOException {
        if (value == null) {
            throw new IOException("Preference string is null");
        }
        byte[] bytes = value.getBytes(UTF_8);
        if (bytes.length > MAX_TEXT_BYTES) {
            throw new IOException("Preference string is too large");
        }
        output.writeInt(bytes.length);
        output.write(bytes);
    }

    private static String readString(DataInputStream input) throws IOException {
        int length = input.readInt();
        if (length < 0 || length > MAX_TEXT_BYTES) {
            throw new IOException("Preference string is too large");
        }
        byte[] bytes = new byte[length];
        input.readFully(bytes);
        return new String(bytes, UTF_8);
    }

    private static Set<String> stringSet(Value value) throws IOException {
        Set<?> source = (Set<?>) value.value;
        Set<String> copy = new LinkedHashSet<>();
        for (Object item : source) {
            if (!(item instanceof String)) {
                throw new IOException("Invalid string set");
            }
            copy.add((String) item);
        }
        return copy;
    }

    private static final class Key {

        private final int file;
        private final String key;

        private Key(int file, String key) {
            this.file = file;
            this.key = key;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Key)) {
                return false;
            }
            Key that = (Key) other;
            return file == that.file && key.equals(that.key);
        }

        @Override
        public int hashCode() {
            return 31 * file + key.hashCode();
        }
    }

    private static final class Entry {

        private final Key key;
        private final Value value;

        private Entry(Key key, Value value) {
            this.key = key;
            this.value = value;
        }
    }

    private static final class Value {

        private static final Value ABSENT = new Value(TYPE_ABSENT, null);

        private final int type;
        private final Object value;

        private Value(int type, Object value) {
            this.type = type;
            this.value = value;
        }

        private static Value of(Object value) throws IOException {
            if (value == null) {
                return ABSENT;
            }
            if (value instanceof Boolean) {
                return new Value(TYPE_BOOLEAN, value);
            }
            if (value instanceof Integer) {
                return new Value(TYPE_INT, value);
            }
            if (value instanceof Long) {
                return new Value(TYPE_LONG, value);
            }
            if (value instanceof Float) {
                return new Value(TYPE_FLOAT, value);
            }
            if (value instanceof String) {
                return new Value(TYPE_STRING, value);
            }
            if (value instanceof Set) {
                Set<?> source = (Set<?>) value;
                Set<String> copy = new LinkedHashSet<>();
                for (Object item : source) {
                    if (!(item instanceof String)) {
                        throw new IOException("Invalid string set");
                    }
                    if (!copy.contains(item) && copy.size() >= MAX_SET_ITEMS) {
                        throw new IOException("String set is too large");
                    }
                    copy.add((String) item);
                }
                return new Value(TYPE_STRING_SET, copy);
            }
            throw new IOException("Unsupported preference type");
        }
    }

    private static final class BoundedOutputStream extends OutputStream {

        private final OutputStream delegate;
        private final int limit;
        private int count;

        private BoundedOutputStream(OutputStream delegate, int limit) {
            this.delegate = delegate;
            this.limit = limit;
        }

        @Override
        public void write(int value) throws IOException {
            ensure(1);
            delegate.write(value);
            count++;
        }

        @Override
        public void write(byte[] bytes, int offset, int length) throws IOException {
            ensure(length);
            delegate.write(bytes, offset, length);
            count += length;
        }

        @Override
        public void flush() throws IOException {
            delegate.flush();
        }

        private void ensure(int amount) throws IOException {
            if (amount < 0 || amount > limit - count) {
                throw new IOException("Preference snapshot is too large");
            }
        }
    }
}
