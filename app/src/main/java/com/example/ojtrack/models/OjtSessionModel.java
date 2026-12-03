package com.example.ojtrack.models;

public class OjtSessionModel {
    public int sessionId;
    public int goalId;
    public long timeIn;      // epoch millis
    public long timeOut;     // 0 = still running
    public long breakMs;     // completed break time
    public long breakStart;  // 0 = not on break

    public OjtSessionModel(int sessionId, int goalId, long timeIn, long timeOut,
                           long breakMs, long breakStart) {
        this.sessionId = sessionId;
        this.goalId = goalId;
        this.timeIn = timeIn;
        this.timeOut = timeOut;
        this.breakMs = breakMs;
        this.breakStart = breakStart;
    }

    public boolean isActive() { return timeOut == 0; }

    public boolean isOnBreak() { return isActive() && breakStart != 0; }

    /** Completed breaks plus the one running right now (if any). */
    public long totalBreakMs(long now) {
        long total = breakMs;
        if (isOnBreak()) total += Math.max(0, now - breakStart);
        return total;
    }

    /** Worked time with breaks deducted. Computed from timestamps, never stored. */
    public long netMs(long now) {
        long end = isActive() ? now : timeOut;
        return Math.max(0, end - timeIn - totalBreakMs(now));
    }
}