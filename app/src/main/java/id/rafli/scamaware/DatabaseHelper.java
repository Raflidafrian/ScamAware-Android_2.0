package id.rafli.scamaware;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {

    // Database configuration
    private static final String DATABASE_NAME = "scamaware.db";
    private static final int DATABASE_VERSION = 1;

    // Table configuration
    public static final String TABLE_SCAN_HISTORY = "scan_history";

    public static final String COLUMN_ID = "id";
    public static final String COLUMN_SCAN_TYPE = "scan_type";
    public static final String COLUMN_CONTENT = "content";
    public static final String COLUMN_RISK_LEVEL = "risk_level";
    public static final String COLUMN_RISK_SCORE = "risk_score";
    public static final String COLUMN_INDICATORS = "indicators";
    public static final String COLUMN_RECOMMENDATION = "recommendation";
    public static final String COLUMN_CREATED_AT = "created_at";

    // Create table query
    private static final String CREATE_TABLE_SCAN_HISTORY =
            "CREATE TABLE " + TABLE_SCAN_HISTORY + " (" +
                    COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    COLUMN_SCAN_TYPE + " TEXT NOT NULL, " +
                    COLUMN_CONTENT + " TEXT NOT NULL, " +
                    COLUMN_RISK_LEVEL + " TEXT NOT NULL, " +
                    COLUMN_RISK_SCORE + " INTEGER NOT NULL, " +
                    COLUMN_INDICATORS + " TEXT, " +
                    COLUMN_RECOMMENDATION + " TEXT, " +
                    COLUMN_CREATED_AT + " DATETIME DEFAULT CURRENT_TIMESTAMP" +
                    ")";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_TABLE_SCAN_HISTORY);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db,
                          int oldVersion,
                          int newVersion) {

        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SCAN_HISTORY);
        onCreate(db);
    }

    // Save scan result
    public boolean insertScanHistory(
            String scanType,
            String content,
            String riskLevel,
            int riskScore,
            String indicators,
            String recommendation) {

        SQLiteDatabase db = this.getWritableDatabase();

        ContentValues values = new ContentValues();

        values.put(COLUMN_SCAN_TYPE, scanType);
        values.put(COLUMN_CONTENT, content);
        values.put(COLUMN_RISK_LEVEL, riskLevel);
        values.put(COLUMN_RISK_SCORE, riskScore);
        values.put(COLUMN_INDICATORS, indicators);
        values.put(COLUMN_RECOMMENDATION, recommendation);

        long result = db.insert(TABLE_SCAN_HISTORY, null, values);

        return result != -1;
    }

    // Retrieve all scan history
    public Cursor getAllScanHistory() {

        SQLiteDatabase db = this.getReadableDatabase();

        return db.query(
                TABLE_SCAN_HISTORY,
                null,
                null,
                null,
                null,
                null,
                COLUMN_ID + " DESC"
        );
    }

    // Retrieve history by scan type
    public Cursor getScanHistoryByType(String scanType) {

        SQLiteDatabase db = this.getReadableDatabase();

        return db.query(
                TABLE_SCAN_HISTORY,
                null,
                COLUMN_SCAN_TYPE + "=?",
                new String[]{scanType},
                null,
                null,
                COLUMN_ID + " DESC"
        );
    }

    // Delete a history record
    public boolean deleteScanHistory(int id) {

        SQLiteDatabase db = this.getWritableDatabase();

        int result = db.delete(
                TABLE_SCAN_HISTORY,
                COLUMN_ID + "=?",
                new String[]{String.valueOf(id)}
        );

        return result > 0;
    }

    // Delete all history
    public boolean deleteAllScanHistory() {

        SQLiteDatabase db = this.getWritableDatabase();

        int result = db.delete(TABLE_SCAN_HISTORY, null, null);

        return result >= 0;
    }
}
