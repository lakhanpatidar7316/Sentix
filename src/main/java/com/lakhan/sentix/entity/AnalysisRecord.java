package com.lakhan.sentix.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "analysis_records")
public class AnalysisRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Har analysis ek logged-in User se linked hoga (Foreign Key: user_id)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 16)
    private String sourceType; // TEXT ya FILE

    @Column(length = 120)
    private String fileName;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String previewText;

    @Column(nullable = false, length = 16)
    private String sentimentLabel; // POSITIVE, NEGATIVE, NEUTRAL

    @Column(nullable = false)
    private double score; // -100 to +100

    @Column(nullable = false)
    private double positivePercent;

    @Column(nullable = false)
    private double negativePercent;

    @Column(nullable = false)
    private double neutralPercent;

    @Column(nullable = false)
    private int totalEntries;

    @Column(nullable = false)
    private int totalWords;

    @Column(nullable = false)
    private int positiveCount;

    @Column(nullable = false)
    private int negativeCount;

    @Column(nullable = false, length = 1000)
    private String topKeywords; // "good:3,fast:2,bad:1"

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public AnalysisRecord() {}

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getPreviewText() { return previewText; }
    public void setPreviewText(String previewText) { this.previewText = previewText; }
    public String getSentimentLabel() { return sentimentLabel; }
    public void setSentimentLabel(String sentimentLabel) { this.sentimentLabel = sentimentLabel; }
    public double getScore() { return score; }
    public void setScore(double score) { this.score = score; }
    public double getPositivePercent() { return positivePercent; }
    public void setPositivePercent(double positivePercent) { this.positivePercent = positivePercent; }
    public double getNegativePercent() { return negativePercent; }
    public void setNegativePercent(double negativePercent) { this.negativePercent = negativePercent; }
    public double getNeutralPercent() { return neutralPercent; }
    public void setNeutralPercent(double neutralPercent) { this.neutralPercent = neutralPercent; }
    public int getTotalEntries() { return totalEntries; }
    public void setTotalEntries(int totalEntries) { this.totalEntries = totalEntries; }
    public int getTotalWords() { return totalWords; }
    public void setTotalWords(int totalWords) { this.totalWords = totalWords; }
    public int getPositiveCount() { return positiveCount; }
    public void setPositiveCount(int positiveCount) { this.positiveCount = positiveCount; }
    public int getNegativeCount() { return negativeCount; }
    public void setNegativeCount(int negativeCount) { this.negativeCount = negativeCount; }
    public String getTopKeywords() { return topKeywords; }
    public void setTopKeywords(String topKeywords) { this.topKeywords = topKeywords; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}