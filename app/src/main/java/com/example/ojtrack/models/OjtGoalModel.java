package com.example.ojtrack.models;

public class OjtGoalModel {
    public int goalId;
    public double targetHours;
    public long createdAt;
    public long completedAt; // 0 = still the active goal

    public OjtGoalModel(int goalId, double targetHours, long createdAt, long completedAt) {
        this.goalId = goalId;
        this.targetHours = targetHours;
        this.createdAt = createdAt;
        this.completedAt = completedAt;
    }
}