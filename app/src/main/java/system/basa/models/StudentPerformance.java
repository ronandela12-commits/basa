// app/src/main/java/system/basa/models/StudentPerformance.java
package system.basa.models;

import java.io.Serializable;

public class StudentPerformance implements Serializable {
    public String studentId;
    public String studentName;
    public String email;
    public int totalQuizzes;
    public float avgScore;
    public int highestScore;
    public int lowestScore;
    public int totalArticles;
    public int completedArticles;
    public String level;
    public int daysSinceLastQuiz;
    public float completionRate;
    public String performanceStatus; // excellent, good, at_risk, struggling

    public StudentPerformance() {}

    public StudentPerformance(String studentId, String studentName, float avgScore,
                              int totalQuizzes, String level) {
        this.studentId = studentId;
        this.studentName = studentName;
        this.avgScore = avgScore;
        this.totalQuizzes = totalQuizzes;
        this.level = level;
        this.performanceStatus = getPerformanceStatus(avgScore);
    }

    public String getPerformanceStatus(float avgScore) {
        if (avgScore >= 80) return "excellent";
        if (avgScore >= 70) return "good";
        if (avgScore >= 60) return "at_risk";
        return "struggling";
    }

    public String getStatusColor() {
        switch (performanceStatus) {
            case "excellent":
                return "#10B981"; // Green
            case "good":
                return "#3B82F6"; // Blue
            case "at_risk":
                return "#F59E0B"; // Amber
            case "struggling":
                return "#DC2626"; // Red
            default:
                return "#6B7280"; // Gray
        }
    }

    public String getStatusIcon() {
        switch (performanceStatus) {
            case "excellent":
                return "⭐";
            case "good":
                return "✓";
            case "at_risk":
                return "⚠️";
            case "struggling":
                return "🔴";
            default:
                return "•";
        }
    }
}