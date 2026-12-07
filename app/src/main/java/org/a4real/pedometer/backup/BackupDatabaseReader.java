package org.a4real.pedometer.backup;

import android.util.JsonReader;
import android.util.JsonToken;

import java.io.IOException;

public final class BackupDatabaseReader {

    public static final int STEP_COUNT_DATABASE_VERSION = 2;
    public static final int TRAININGS_DATABASE_VERSION = 1;
    public static final int WALKING_MODE_DATABASE_VERSION = 1;

    private static final String TABLE_SQLITE_SEQUENCE = "sqlite_sequence";

    public interface RowCallback {
        void onRow(long id, Object[] values) throws IOException;
    }

    private enum Type {
        INTEGER,
        REAL,
        TEXT,
        INTEGER_OR_TEXT
    }

    private static final class Column {
        final String name;
        final Type type;
        final boolean nullable;
        final boolean primaryKey;
        int valueIndex;

        Column(String name, Type type, boolean nullable, boolean primaryKey) {
            this.name = name;
            this.type = type;
            this.nullable = nullable;
            this.primaryKey = primaryKey;
        }
    }

    private static final class Schema {
        final String section;
        final int version;
        final String table;
        final Column[] columns;
        final int valueCount;

        Schema(String section, int version, String table, Column[] columns) {
            this.section = section;
            this.version = version;
            this.table = table;
            this.columns = columns;
            int valueCount = 0;
            for (Column column : columns) {
                if (column.primaryKey) {
                    column.valueIndex = -1;
                } else {
                    column.valueIndex = valueCount++;
                }
            }
            this.valueCount = valueCount;
        }
    }

    private static final Column ID = new Column("_id", Type.INTEGER, false, true);

    private static final Schema STEP_COUNT = new Schema(
            "database_stepCount",
            STEP_COUNT_DATABASE_VERSION,
            "stepcount",
            new Column[]{
                    ID,
                    new Column("stepcount", Type.INTEGER, true, false),
                    new Column("walking_mode", Type.INTEGER, true, false),
                    new Column("timestamp", Type.INTEGER, true, false)
            });

    private static final Schema TRAININGS = new Schema(
            "database_trainings",
            TRAININGS_DATABASE_VERSION,
            "walkingmodes",
            new Column[]{
                    ID,
                    new Column("name", Type.TEXT, true, false),
                    new Column("description", Type.TEXT, true, false),
                    new Column("steps", Type.REAL, true, false),
                    new Column("distance", Type.REAL, true, false),
                    new Column("calories", Type.REAL, true, false),
                    new Column("start", Type.REAL, true, false),
                    new Column("end", Type.REAL, true, false),
                    new Column("feeling", Type.REAL, true, false)
            });

    private static final Schema WALKING_MODE = new Schema(
            "database_walkingMode",
            WALKING_MODE_DATABASE_VERSION,
            "walkingmodes",
            new Column[]{
                    ID,
                    new Column("name", Type.TEXT, true, false),
                    new Column("stepsize", Type.REAL, true, false),
                    new Column("stepfrequency", Type.REAL, true, false),
                    new Column("is_active", Type.INTEGER_OR_TEXT, true, false),
                    new Column("deleted", Type.INTEGER_OR_TEXT, true, false)
            });

    private BackupDatabaseReader() {
    }

    public static void readDatabaseStepCount(JsonReader reader, RowCallback callback) throws IOException {
        readDatabase(reader, STEP_COUNT, callback);
    }

    public static void readDatabaseTrainings(JsonReader reader, RowCallback callback) throws IOException {
        readDatabase(reader, TRAININGS, callback);
    }

    public static void readDatabaseWalkingMode(JsonReader reader, RowCallback callback) throws IOException {
        readDatabase(reader, WALKING_MODE, callback);
    }

    private static void readDatabase(JsonReader reader, Schema schema, RowCallback callback) throws IOException {
        if (reader == null) {
            throw new IllegalArgumentException("reader == null");
        }
        if (callback == null) {
            throw new IllegalArgumentException("callback == null");
        }

        require(reader, JsonToken.BEGIN_OBJECT, schema.section + " object");
        reader.beginObject();

        expectName(reader, "version");
        require(reader, JsonToken.NUMBER, "version");
        int version;
        try {
            version = reader.nextInt();
        } catch (NumberFormatException e) {
            throw new IOException("version must be an integer", e);
        }
        if (version != schema.version) {
            throw new IOException("Unsupported " + schema.section + " database version: " + version);
        }

        expectName(reader, "content");
        require(reader, JsonToken.BEGIN_ARRAY, "content array");
        reader.beginArray();

        boolean dataTableSeen = false;
        boolean sqliteSequenceSeen = false;
        while (reader.hasNext()) {
            boolean dataTable = readTableHeader(reader, schema, dataTableSeen, sqliteSequenceSeen);
            if (dataTable) {
                dataTableSeen = true;
            } else {
                sqliteSequenceSeen = true;
            }
            readTableBody(reader, schema, dataTable, callback);
        }

        require(reader, JsonToken.END_ARRAY, "end of content");
        reader.endArray();
        require(reader, JsonToken.END_OBJECT, "end of " + schema.section);
        reader.endObject();

        if (!dataTableSeen) {
            throw new IOException("Missing table: " + schema.table);
        }
    }

    private static boolean readTableHeader(JsonReader reader, Schema schema,
                                           boolean dataTableSeen, boolean sqliteSequenceSeen)
            throws IOException {
        require(reader, JsonToken.BEGIN_OBJECT, "table object");
        reader.beginObject();

        expectName(reader, "tableName");
        require(reader, JsonToken.STRING, "tableName");
        String tableName = reader.nextString();

        boolean dataTable;
        if (schema.table.equals(tableName)) {
            if (dataTableSeen) {
                throw new IOException("Duplicate table: " + tableName);
            }
            dataTable = true;
        } else if (TABLE_SQLITE_SEQUENCE.equals(tableName)) {
            if (sqliteSequenceSeen) {
                throw new IOException("Duplicate table: " + tableName);
            }
            dataTable = false;
        } else {
            throw new IOException("Unsupported table: " + tableName + " in " + schema.section);
        }

        return dataTable;
    }

    private static void readTableBody(JsonReader reader, Schema schema, boolean dataTable,
                                      RowCallback callback) throws IOException {
        expectName(reader, "createSql");
        readCreateSql(reader);

        expectName(reader, "values");
        require(reader, JsonToken.BEGIN_ARRAY, "values array");
        if (dataTable) {
            reader.beginArray();
            while (reader.hasNext()) {
                readRow(reader, schema, callback);
            }
            require(reader, JsonToken.END_ARRAY, "end of values");
            reader.endArray();
        } else {
            reader.skipValue();
        }

        require(reader, JsonToken.END_OBJECT, "end of table");
        reader.endObject();
    }

    private static void readRow(JsonReader reader, Schema schema, RowCallback callback) throws IOException {
        require(reader, JsonToken.BEGIN_OBJECT, "row object");
        reader.beginObject();

        boolean[] seen = new boolean[schema.columns.length];
        Object[] values = new Object[schema.valueCount];
        long id = 0;
        boolean idSeen = false;

        while (reader.hasNext()) {
            require(reader, JsonToken.NAME, "column name");
            String name = reader.nextName();
            int index = findColumn(schema, name);
            if (index < 0) {
                throw new IOException("Unknown column: " + name);
            }
            if (seen[index]) {
                throw new IOException("Duplicate column: " + name);
            }
            seen[index] = true;

            Column column = schema.columns[index];
            if (column.primaryKey) {
                id = readId(reader);
                idSeen = true;
            } else {
                values[column.valueIndex] = readValue(reader, column);
            }
        }

        require(reader, JsonToken.END_OBJECT, "end of row");
        reader.endObject();

        if (!idSeen) {
            throw new IOException("Missing column: _id");
        }
        for (int i = 0; i < schema.columns.length; i++) {
            if (!seen[i]) {
                throw new IOException("Missing column: " + schema.columns[i].name);
            }
        }

        callback.onRow(id, values);
    }

    private static int findColumn(Schema schema, String name) {
        for (int i = 0; i < schema.columns.length; i++) {
            if (schema.columns[i].name.equals(name)) {
                return i;
            }
        }
        return -1;
    }

    private static long readId(JsonReader reader) throws IOException {
        if (reader.peek() == JsonToken.NULL) {
            throw new IOException("Column _id must not be null");
        }
        require(reader, JsonToken.NUMBER, "column _id");
        try {
            return reader.nextLong();
        } catch (NumberFormatException e) {
            throw new IOException("Column _id must be an integer", e);
        }
    }

    private static Object readValue(JsonReader reader, Column column) throws IOException {
        if (reader.peek() == JsonToken.NULL) {
            if (!column.nullable) {
                throw new IOException("Column " + column.name + " must not be null");
            }
            reader.nextNull();
            return null;
        }

        switch (column.type) {
            case INTEGER:
                require(reader, JsonToken.NUMBER, "column " + column.name);
                try {
                    return reader.nextLong();
                } catch (NumberFormatException e) {
                    throw new IOException("Column " + column.name + " must be an integer", e);
                }
            case REAL:
                require(reader, JsonToken.NUMBER, "column " + column.name);
                try {
                    return reader.nextDouble();
                } catch (NumberFormatException e) {
                    throw new IOException("Column " + column.name + " must be a number", e);
                }
            case TEXT:
                require(reader, JsonToken.STRING, "column " + column.name);
                return reader.nextString();
            case INTEGER_OR_TEXT:
                if (reader.peek() == JsonToken.STRING) {
                    return reader.nextString();
                }
                require(reader, JsonToken.NUMBER, "column " + column.name);
                try {
                    return reader.nextLong();
                } catch (NumberFormatException e) {
                    throw new IOException("Column " + column.name + " must be an integer or string", e);
                }
            default:
                throw new IOException("Unsupported column type");
        }
    }

    private static void readCreateSql(JsonReader reader) throws IOException {
        if (reader.peek() == JsonToken.STRING) {
            reader.nextString();
        } else if (reader.peek() == JsonToken.NULL) {
            reader.nextNull();
        } else {
            throw new IOException("createSql must be a string or null");
        }
    }

    private static void expectName(JsonReader reader, String expected) throws IOException {
        require(reader, JsonToken.NAME, expected);
        String actual = reader.nextName();
        if (!expected.equals(actual)) {
            throw new IOException("Expected " + expected + " but found " + actual);
        }
    }

    private static void require(JsonReader reader, JsonToken token, String what) throws IOException {
        if (reader.peek() != token) {
            throw new IOException("Expected " + what);
        }
    }
}
