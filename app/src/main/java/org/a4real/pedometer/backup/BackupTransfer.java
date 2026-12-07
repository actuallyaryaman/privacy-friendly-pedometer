package org.a4real.pedometer.backup;

import android.text.format.DateFormat;
import android.util.JsonReader;
import android.util.JsonToken;
import android.util.JsonWriter;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.util.HashSet;
import java.util.Set;

public final class BackupTransfer {

    public static final String PACKAGE_UPSTREAM = "org.secuso.privacyfriendlyactivitytracker";
    public static final String PACKAGE_FORK = "org.a4real.pedometer";

    public static final int MAX_ENVELOPE_BYTES = 16 * 1024 * 1024;
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private BackupTransfer() {
    }

    public static String readLocalImport(InputStream envelope) throws IOException {
        if (envelope == null) {
            throw new IllegalArgumentException("envelope == null");
        }

        CountingInputStream bounded = new CountingInputStream(envelope, MAX_ENVELOPE_BYTES);
        JsonReader reader = new JsonReader(new InputStreamReader(
                bounded,
                UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)));
        reader.setLenient(false);

        try {
            reader.beginObject();

            String filename = null;
            String packageName = null;
            Long timestamp = null;
            Boolean encrypted = null;
            String data = null;
            Set<String> seen = new HashSet<>();

            while (reader.hasNext()) {
                String name = reader.nextName();
                if (!seen.add(name)) {
                    throw new BackupTransferException(Reason.DUPLICATE_FIELD, "Duplicate field: " + name);
                }

                switch (name) {
                    case "filename":
                        filename = nextString(reader, name);
                        if (filename.isEmpty()) {
                            throw invalid(name);
                        }
                        break;
                    case "packageName":
                        packageName = nextString(reader, name);
                        if (!PACKAGE_UPSTREAM.equals(packageName) && !PACKAGE_FORK.equals(packageName)) {
                            throw new BackupTransferException(
                                    Reason.UNSUPPORTED_PACKAGE, "Unsupported package: " + packageName);
                        }
                        break;
                    case "timestamp":
                        if (reader.peek() != JsonToken.NUMBER) {
                            throw invalid(name);
                        }
                        try {
                            timestamp = reader.nextLong();
                        } catch (NumberFormatException e) {
                            throw new BackupTransferException(
                                    Reason.INVALID_FIELD, "timestamp must be a long", e);
                        }
                        break;
                    case "encrypted":
                        if (reader.peek() != JsonToken.BOOLEAN) {
                            throw invalid(name);
                        }
                        encrypted = reader.nextBoolean();
                        break;
                    case "data":
                        data = nextString(reader, name);
                        if (data.isEmpty()) {
                            throw invalid(name);
                        }
                        break;
                    default:
                        throw new BackupTransferException(Reason.UNKNOWN_FIELD, "Unknown field: " + name);
                }
            }

            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new BackupTransferException(Reason.MALFORMED_ENVELOPE, "Trailing content");
            }
            if (filename == null) {
                throw missing("filename");
            }
            if (packageName == null) {
                throw missing("packageName");
            }
            if (timestamp == null) {
                throw missing("timestamp");
            }
            if (encrypted == null) {
                throw missing("encrypted");
            }
            if (data == null) {
                throw missing("data");
            }
            if (encrypted) {
                throw new BackupTransferException(
                        Reason.ENCRYPTED_NOT_SUPPORTED, "Encrypted backups are not supported");
            }
            return data;
        } catch (BackupTransferException e) {
            throw e;
        } catch (CharacterCodingException e) {
            throw new BackupTransferException(
                    Reason.INVALID_UTF8, "Envelope is not valid UTF-8", e);
        } catch (IOException | IllegalStateException e) {
            throw new BackupTransferException(
                    Reason.MALFORMED_ENVELOPE, "Malformed envelope", e);
        }
    }

    public static String upstreamFilename(long timestamp) {
        return PACKAGE_UPSTREAM + "_"
                + DateFormat.format("yyyy_MM_dd_HHmmss", timestamp) + ".backup";
    }

    public static String wrapForUpstream(String payload, long timestamp, OutputStream destination)
            throws IOException {
        if (payload == null) {
            throw new IllegalArgumentException("payload == null");
        }
        if (payload.isEmpty()) {
            throw new BackupTransferException(Reason.INVALID_PAYLOAD, "payload is empty");
        }
        if (destination == null) {
            throw new IllegalArgumentException("destination == null");
        }

        String filename = upstreamFilename(timestamp);

        JsonWriter writer = new JsonWriter(
                new OutputStreamWriter(destination, UTF_8));
        writer.setIndent("  ");
        writer.beginObject();
        writer.name("filename").value(filename);
        writer.name("packageName").value(PACKAGE_UPSTREAM);
        writer.name("timestamp").value(timestamp);
        writer.name("encrypted").value(false);
        writer.name("data").value(payload);
        writer.endObject();
        writer.flush();

        return filename;
    }

    private static String nextString(JsonReader reader, String field) throws IOException {
        if (reader.peek() != JsonToken.STRING) {
            throw invalid(field);
        }
        return reader.nextString();
    }

    private static BackupTransferException invalid(String field) {
        return new BackupTransferException(Reason.INVALID_FIELD, "Invalid field: " + field);
    }

    private static BackupTransferException missing(String field) {
        return new BackupTransferException(Reason.MISSING_FIELD, "Missing field: " + field);
    }

    private static final class CountingInputStream extends FilterInputStream {

        private final int limit;
        private int count;

        CountingInputStream(InputStream in, int limit) {
            super(in);
            this.limit = limit;
        }

        @Override
        public int read() throws IOException {
            int value = super.read();
            if (value != -1) {
                add(1);
            }
            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int read = super.read(buffer, offset, length);
            if (read > 0) {
                add(read);
            }
            return read;
        }

        @Override
        public long skip(long byteCount) throws IOException {
            long skipped = super.skip(byteCount);
            if (skipped > 0) {
                add(skipped);
            }
            return skipped;
        }

        private void add(long amount) throws IOException {
            if (amount > limit - count) {
                throw new BackupTransferException(
                        Reason.INPUT_TOO_LARGE, "Envelope exceeds " + limit + " bytes");
            }
            count += (int) amount;
        }
    }

    public enum Reason {
        INPUT_TOO_LARGE,
        INVALID_UTF8,
        MALFORMED_ENVELOPE,
        DUPLICATE_FIELD,
        UNKNOWN_FIELD,
        MISSING_FIELD,
        INVALID_FIELD,
        UNSUPPORTED_PACKAGE,
        ENCRYPTED_NOT_SUPPORTED,
        INVALID_PAYLOAD
    }

    public static final class BackupTransferException extends IOException {

        private static final long serialVersionUID = 1L;

        private final Reason reason;

        private BackupTransferException(Reason reason, String message) {
            super(message);
            this.reason = reason;
        }

        private BackupTransferException(Reason reason, String message, Throwable cause) {
            super(message, cause);
            this.reason = reason;
        }

        public Reason getReason() {
            return reason;
        }
    }
}
