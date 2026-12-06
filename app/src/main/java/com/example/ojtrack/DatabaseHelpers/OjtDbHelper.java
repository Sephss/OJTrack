package com.example.ojtrack.DatabaseHelpers;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.ojtrack.models.OjtGoalModel;
import com.example.ojtrack.models.OjtSessionModel;

import java.util.ArrayList;
import java.util.List;

public class OjtDbHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "ojtrack_hours.db";
    private static final int DATABASE_VERSION = 1;
    public static final double DEFAULT_TARGET_HOURS = 540;

    private static final String T_GOALS = "ojt_goals";
    private static final String G_ID = "goal_id", G_TARGET = "target_hours",
            G_CREATED = "created_at", G_COMPLETED = "completed_at";

    private static final String T_SESSIONS = "ojt_sessions";
    private static final String S_ID = "session_id", S_GOAL = "goal_id", S_IN = "time_in",
            S_OUT = "time_out", S_BREAK = "break_ms", S_BREAK_START = "break_start";

    public OjtDbHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T_GOALS + " (" +
                G_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                G_TARGET + " REAL NOT NULL, " +
                G_CREATED + " INTEGER NOT NULL, " +
                G_COMPLETED + " INTEGER)");

        db.execSQL("CREATE TABLE " + T_SESSIONS + " (" +
                S_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                S_GOAL + " INTEGER NOT NULL, " +
                S_IN + " INTEGER NOT NULL, " +
                S_OUT + " INTEGER, " +
                S_BREAK + " INTEGER NOT NULL DEFAULT 0, " +
                S_BREAK_START + " INTEGER)");

        db.execSQL("CREATE INDEX idx_ojt_sessions_in ON " + T_SESSIONS + "(" + S_IN + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Hours are user records: add ALTER TABLE migrations here, never DROP.
    }

    // ------------------------------------------------------------------ goals

    /** Current goal. Creates the default 540h goal on first launch. */
    public OjtGoalModel getActiveGoal() {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.query(T_GOALS, null, G_COMPLETED + " IS NULL", null,
                null, null, G_ID + " DESC", "1");
        OjtGoalModel goal = null;
        if (c.moveToFirst()) {
            goal = new OjtGoalModel(
                    c.getInt(c.getColumnIndexOrThrow(G_ID)),
                    c.getDouble(c.getColumnIndexOrThrow(G_TARGET)),
                    c.getLong(c.getColumnIndexOrThrow(G_CREATED)),
                    c.getLong(c.getColumnIndexOrThrow(G_COMPLETED)));
        }
        c.close();

        if (goal == null) {
            long id = insertGoal(db, DEFAULT_TARGET_HOURS);
            goal = new OjtGoalModel((int) id, DEFAULT_TARGET_HOURS, System.currentTimeMillis(), 0);
        }
        return goal;
    }

    private long insertGoal(SQLiteDatabase db, double hours) {
        ContentValues v = new ContentValues();
        v.put(G_TARGET, hours);
        v.put(G_CREATED, System.currentTimeMillis());
        v.putNull(G_COMPLETED);
        return db.insert(T_GOALS, null, v);
    }

    public void updateTarget(int goalId, double hours) {
        ContentValues v = new ContentValues();
        v.put(G_TARGET, hours);
        getWritableDatabase().update(T_GOALS, v, G_ID + " = ?",
                new String[]{String.valueOf(goalId)});
    }

    /** Marks the old goal complete and creates the next one. Sessions stay in history. */
    public int startNewGoal(int oldGoalId, double hours) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues done = new ContentValues();
            done.put(G_COMPLETED, System.currentTimeMillis());
            db.update(T_GOALS, done, G_ID + " = ?", new String[]{String.valueOf(oldGoalId)});
            long id = insertGoal(db, hours);
            db.setTransactionSuccessful();
            return (int) id;
        } finally {
            db.endTransaction();
        }
    }

    // --------------------------------------------------------------- sessions

    public OjtSessionModel getActiveSession() {
        Cursor c = getReadableDatabase().query(T_SESSIONS, null, S_OUT + " IS NULL", null,
                null, null, S_ID + " DESC", "1");
        OjtSessionModel s = c.moveToFirst() ? readSession(c) : null;
        c.close();
        return s;
    }

    public OjtSessionModel getSession(int sessionId) {
        Cursor c = getReadableDatabase().query(T_SESSIONS, null, S_ID + " = ?",
                new String[]{String.valueOf(sessionId)}, null, null, null);
        OjtSessionModel s = c.moveToFirst() ? readSession(c) : null;
        c.close();
        return s;
    }

    /** @return new session id, or -1 if one is already running */
    public long timeIn(int goalId, long now) {
        if (getActiveSession() != null) return -1;
        ContentValues v = new ContentValues();
        v.put(S_GOAL, goalId);
        v.put(S_IN, now);
        v.put(S_BREAK, 0);
        return getWritableDatabase().insert(T_SESSIONS, null, v);
    }

    public void startBreak(int sessionId, long now) {
        getWritableDatabase().execSQL(
                "UPDATE " + T_SESSIONS + " SET " + S_BREAK_START + " = ? WHERE " + S_ID
                        + " = ? AND " + S_BREAK_START + " IS NULL AND " + S_OUT + " IS NULL",
                new Object[]{now, sessionId});
    }

    public void endBreak(int sessionId, long now) {
        getWritableDatabase().execSQL(
                "UPDATE " + T_SESSIONS + " SET " + S_BREAK + " = " + S_BREAK + " + (? - "
                        + S_BREAK_START + "), " + S_BREAK_START + " = NULL WHERE " + S_ID
                        + " = ? AND " + S_BREAK_START + " IS NOT NULL",
                new Object[]{now, sessionId});
    }

    /** Ends a running break automatically, then closes the session. */
    public void timeOut(int sessionId, long now) {
        getWritableDatabase().execSQL(
                "UPDATE " + T_SESSIONS + " SET " + S_BREAK + " = " + S_BREAK
                        + " + CASE WHEN " + S_BREAK_START + " IS NOT NULL THEN (? - "
                        + S_BREAK_START + ") ELSE 0 END, " + S_BREAK_START + " = NULL, "
                        + S_OUT + " = ? WHERE " + S_ID + " = ? AND " + S_OUT + " IS NULL",
                new Object[]{now, now, sessionId});
    }

    /** Finished sessions, newest first. limit <= 0 returns all. */
    public List<OjtSessionModel> getFinishedSessions(int limit) {
        List<OjtSessionModel> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query(T_SESSIONS, null, S_OUT + " IS NOT NULL", null,
                null, null, S_IN + " DESC", limit > 0 ? String.valueOf(limit) : null);
        while (c.moveToNext()) list.add(readSession(c));
        c.close();
        return list;
    }

    public long countFinished() {
        return DatabaseUtils.queryNumEntries(getReadableDatabase(), T_SESSIONS,
                S_OUT + " IS NOT NULL");
    }

    /** Total worked millis (breaks deducted) of finished sessions for one goal. */
    public long getFinishedNetMs(int goalId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(MAX(0, (" + S_OUT + " - " + S_IN + ") - " + S_BREAK
                        + ")), 0) FROM " + T_SESSIONS + " WHERE " + S_GOAL + " = ? AND "
                        + S_OUT + " IS NOT NULL",
                new String[]{String.valueOf(goalId)});
        long total = c.moveToFirst() ? c.getLong(0) : 0;
        c.close();
        return total;
    }

    public int updateSession(int sessionId, long timeIn, long timeOut, long breakMs) {
        ContentValues v = new ContentValues();
        v.put(S_IN, timeIn);
        v.put(S_OUT, timeOut);
        v.put(S_BREAK, breakMs);
        return getWritableDatabase().update(T_SESSIONS, v,
                S_ID + " = ? AND " + S_OUT + " IS NOT NULL",
                new String[]{String.valueOf(sessionId)});
    }

    public int deleteSession(int sessionId) {
        return getWritableDatabase().delete(T_SESSIONS, S_ID + " = ?",
                new String[]{String.valueOf(sessionId)});
    }

    private OjtSessionModel readSession(Cursor c) {
        return new OjtSessionModel(
                c.getInt(c.getColumnIndexOrThrow(S_ID)),
                c.getInt(c.getColumnIndexOrThrow(S_GOAL)),
                c.getLong(c.getColumnIndexOrThrow(S_IN)),
                c.getLong(c.getColumnIndexOrThrow(S_OUT)),         // NULL reads as 0
                c.getLong(c.getColumnIndexOrThrow(S_BREAK)),
                c.getLong(c.getColumnIndexOrThrow(S_BREAK_START))); // NULL reads as 0
    }
    /** Every session (finished and running), oldest first. Used for the dashboard stats. */
    public List<OjtSessionModel> getAllSessions() {
        List<OjtSessionModel> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query(T_SESSIONS, null, null, null,
                null, null, S_IN + " ASC");
        while (c.moveToNext()) list.add(readSession(c));
        c.close();
        return list;
    }
}