package com.example.ojtrack.models;

public class JournalModel {
    int journalId;
    String title, description, imagePath, entryDate, entryTime, createdAt, updatedAt;

    public JournalModel() {
    }

    public JournalModel(int journalId, String title, String description, String imagePath,
                        String entryDate, String entryTime, String createdAt, String updatedAt) {
        this.journalId = journalId;
        this.title = title;
        this.description = description;
        this.imagePath = imagePath;
        this.entryDate = entryDate;
        this.entryTime = entryTime;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public int getJournalId() { return journalId; }
    public void setJournalId(int journalId) { this.journalId = journalId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    /** Absolute file path of the copied image inside OJTImages, or null. */
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    /** yyyy-MM-dd */
    public String getEntryDate() { return entryDate; }
    public void setEntryDate(String entryDate) { this.entryDate = entryDate; }

    /** HH:mm:ss (24h) */
    public String getEntryTime() { return entryTime; }
    public void setEntryTime(String entryTime) { this.entryTime = entryTime; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}