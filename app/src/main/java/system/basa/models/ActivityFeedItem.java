// app/src/main/java/system/basa/models/ActivityFeedItem.java
package system.basa.models;

import java.io.Serializable;
import java.util.Date;

public class ActivityFeedItem implements Serializable {
    public String id;
    public String studentId;
    public String studentName;
    public String actionType; // quiz_completed, article_started, streak_achieved
    public String articleTitle;
    public int score;
    public int timeTaken; // in seconds
    public Date createdAt;
    public String avatarInitials;

    public ActivityFeedItem() {}

    public ActivityFeedItem(String studentId, String studentName, String actionType,
                            String articleTitle, int score, int timeTaken, Date createdAt) {
        this.studentId = studentId;
        this.studentName = studentName;
        this.actionType = actionType;
        this.articleTitle = articleTitle;
        this.score = score;
        this.timeTaken = timeTaken;
        this.createdAt = createdAt;
        this.avatarInitials = generateInitials(studentName);
    }

    private String generateInitials(String name) {
        String[] parts = name.split(" ");
        String initials = "";
        if (parts.length > 0 && !parts[0].isEmpty())
            initials += parts[0].charAt(0);
        if (parts.length > 1 && !parts[1].isEmpty())
            initials += parts[1].charAt(0);
        return initials.toUpperCase();
    }

    public String getActionLabel() {
        switch (actionType.toLowerCase()) {
            case "quiz_completed":
                return "Completed Quiz";
            case "article_started":
                return "Started Article";
            case "streak_achieved":
                return "Streak Achieved";
            default:
                return "Activity";
        }
    }

    public String getActionEmoji() {
        switch (actionType.toLowerCase()) {
            case "quiz_completed":
                return "✓";
            case "article_started":
                return "📖";
            case "streak_achieved":
                return "🔥";
            default:
                return "•";
        }
    }

    public String getFormattedTime() {
        if (timeTaken < 60) {
            return timeTaken + "s";
        } else {
            int minutes = timeTaken / 60;
            return minutes + "m";
        }
    }
}