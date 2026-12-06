package com.example.ojtrack.DatabaseHelpers;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.ojtrack.models.JournalModel;
import com.example.ojtrack.utils.ImageStorage;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class JournalDbHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "ojtrack_journal.db";
    private static final int DATABASE_VERSION = 1;

    public static final String TABLE_JOURNALS = "journals";
    public static final String COL_ID = "journal_id";
    public static final String COL_TITLE = "title";
    public static final String COL_DESCRIPTION = "description";
    public static final String COL_IMAGE_PATH = "image_path";
    public static final String COL_ENTRY_DATE = "entry_date";
    public static final String COL_ENTRY_TIME = "entry_time";
    public static final String COL_CREATED_AT = "created_at";
    public static final String COL_UPDATED_AT = "updated_at";

    private static final String CREATE_TABLE =
            "CREATE TABLE " + TABLE_JOURNALS + " (" +
                    COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    COL_TITLE + " TEXT NOT NULL, " +
                    COL_DESCRIPTION + " TEXT, " +
                    COL_IMAGE_PATH + " TEXT, " +
                    COL_ENTRY_DATE + " TEXT NOT NULL, " +
                    COL_ENTRY_TIME + " TEXT NOT NULL, " +
                    COL_CREATED_AT + " TEXT, " +
                    COL_UPDATED_AT + " TEXT" +
                    ")";

    public JournalDbHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_TABLE);
        db.execSQL("CREATE INDEX idx_journals_date ON " + TABLE_JOURNALS +
                "(" + COL_ENTRY_DATE + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Intentionally no DROP here, journal entries are user records.
        // Add ALTER TABLE migrations when the schema changes.
    }

    private static String nowTimestamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
    }

    // CREATE
    /**
     * Inserts a journal entry. entryDate must be set (yyyy-MM-dd).
     * entryTime is set to the current time automatically.
     * @return new row id, or -1 on failure
     */
    public long insertJournal(JournalModel journal) {
        SQLiteDatabase db = getWritableDatabase();
        String time = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());

        ContentValues values = new ContentValues();
        values.put(COL_TITLE, journal.getTitle());
        values.put(COL_DESCRIPTION, journal.getDescription());
        values.put(COL_IMAGE_PATH, journal.getImagePath());
        values.put(COL_ENTRY_DATE, journal.getEntryDate());
        values.put(COL_ENTRY_TIME, time);
        values.put(COL_CREATED_AT, nowTimestamp());
        values.put(COL_UPDATED_AT, nowTimestamp());

        return db.insert(TABLE_JOURNALS, null, values);
    }

    // READ
    /** All entries for one day, oldest first so the timeline reads top to bottom. */
    public List<JournalModel> getJournalsByDate(String entryDate) {
        List<JournalModel> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();

        Cursor cursor = db.query(TABLE_JOURNALS, null,
                COL_ENTRY_DATE + " = ?", new String[]{entryDate},
                null, null,
                COL_ENTRY_TIME + " DESC, " + COL_ID + " DESC");

        if (cursor != null) {
            while (cursor.moveToNext()) {
                list.add(new JournalModel(
                        cursor.getInt(cursor.getColumnIndexOrThrow(COL_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_TITLE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_IMAGE_PATH)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_ENTRY_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_ENTRY_TIME)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_CREATED_AT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_UPDATED_AT))
                ));
            }
            cursor.close();
        }
        return list;
    }

    // UPDATE (ready for when you add an edit page)
    public int updateJournal(JournalModel journal) {
        SQLiteDatabase db = getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(COL_TITLE, journal.getTitle());
        values.put(COL_DESCRIPTION, journal.getDescription());
        values.put(COL_IMAGE_PATH, journal.getImagePath());
        values.put(COL_UPDATED_AT, nowTimestamp());

        return db.update(TABLE_JOURNALS, values, COL_ID + " = ?",
                new String[]{String.valueOf(journal.getJournalId())});
    }

    // DELETE (also removes the copied image file)
    public int deleteJournal(int journalId) {
        SQLiteDatabase db = getWritableDatabase();
        String imagePath = null;

        Cursor c = db.query(TABLE_JOURNALS, new String[]{COL_IMAGE_PATH},
                COL_ID + " = ?", new String[]{String.valueOf(journalId)},
                null, null, null);
        if (c != null) {
            if (c.moveToFirst()) imagePath = c.getString(0);
            c.close();
        }

        int rows = db.delete(TABLE_JOURNALS, COL_ID + " = ?",
                new String[]{String.valueOf(journalId)});
        if (rows > 0) ImageStorage.delete(imagePath);
        return rows;
    }

    public JournalModel getJournalById(int journalId) {
        SQLiteDatabase db = getReadableDatabase();
        JournalModel journal = null;

        Cursor cursor = db.query(TABLE_JOURNALS, null, COL_ID + " = ?",
                new String[]{String.valueOf(journalId)}, null, null, null);

        if (cursor != null) {
            if (cursor.moveToFirst()) {
                journal = new JournalModel(
                        cursor.getInt(cursor.getColumnIndexOrThrow(COL_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_TITLE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_IMAGE_PATH)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_ENTRY_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_ENTRY_TIME)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_CREATED_AT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_UPDATED_AT)));
            }
            cursor.close();
        }
        return journal;
    }
    /** Most recently created entries, regardless of day. */
    public List<JournalModel> getLatestJournals(int limit) {
        List<JournalModel> list = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query(TABLE_JOURNALS, null, null, null,
                null, null, COL_ID + " DESC", String.valueOf(limit));

        while (cursor.moveToNext()) {
            list.add(new JournalModel(
                    cursor.getInt(cursor.getColumnIndexOrThrow(COL_ID)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_TITLE)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_IMAGE_PATH)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_ENTRY_DATE)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_ENTRY_TIME)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_CREATED_AT)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_UPDATED_AT))));
        }
        cursor.close();
        return list;
    }

    public long getTotalCount() {
        return DatabaseUtils.queryNumEntries(getReadableDatabase(), TABLE_JOURNALS);
    }
}