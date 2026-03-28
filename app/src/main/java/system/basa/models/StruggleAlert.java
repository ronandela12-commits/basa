package system.basa.models;

import java.io.Serializable;
import java.util.Date;

public class StruggleAlert implements Serializable {
    public String id;
    public String teacherId;
    public String studentId;
    public String studentName;
    public String studentEmail;
    public String alertType; // low_score, low_engagement, declining_trend
    public String severity; // low, medium, high
    public String message;
    public boolean isResolved;
    public Date createdAt;
    public Date resolvedAt;
    public int lastScore;
    public Date lastQuizDate;
    public int daysSinceLastQuiz;

    public StruggleAlert() {}

    public StruggleAlert(String id, String studentId, String studentName,
                         String alertType, String severity, String message,
                         int lastScore, Date lastQuizDate) {
        this.id = id;
        this.studentId = studentId;
        this.studentName = studentName;
        this.alertType = alertType;
        this.severity = severity;
        this.message = message;
        this.lastScore = lastScore;
        this.lastQuizDate = lastQuizDate;
        this.isResolved = false;
    }

    public String getSeverityColor() {
        switch (severity.toLowerCase()) {
            case "high":
                return "#DC2626"; // Red
            case "medium":
                return "#F59E0B"; // Amber
            case "low":
                return "#F59E0B"; // Yellow
            default:
                return "#6B7280"; // Gray
        }
    }

    public String getSeverityIcon() {
        switch (severity.toLowerCase()) {
            case "high":
                return "🔴";
            case "medium":
                return "🟠";
            case "low":
                return "🟡";
            default:
                return "⚪";
        }
    }
}