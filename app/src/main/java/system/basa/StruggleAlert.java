package system.basa;

public class StruggleAlert {
    private String studentId;
    private String name;
    private String email;
    private double averageScore;
    private int totalQuizzes;
    private String level;
    private int daysSinceLastQuiz;
    private String alertType;
    private String severity;
    private String message;

    public StruggleAlert(String studentId, String name, String email, double averageScore, int totalQuizzes, String level, int daysSinceLastQuiz, String alertType, String severity, String message) {
        this.studentId = studentId;
        this.name = name;
        this.email = email;
        this.averageScore = averageScore;
        this.totalQuizzes = totalQuizzes;
        this.level = level;
        this.daysSinceLastQuiz = daysSinceLastQuiz;
        this.alertType = alertType;
        this.severity = severity;
        this.message = message;
    }

    // Getters and setters for each field
    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public double getAverageScore() { return averageScore; }
    public void setAverageScore(double averageScore) { this.averageScore = averageScore; }
    public int getTotalQuizzes() { return totalQuizzes; }
    public void setTotalQuizzes(int totalQuizzes) { this.totalQuizzes = totalQuizzes; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public int getDaysSinceLastQuiz() { return daysSinceLastQuiz; }
    public void setDaysSinceLastQuiz(int daysSinceLastQuiz) { this.daysSinceLastQuiz = daysSinceLastQuiz; }
    public String getAlertType() { return alertType; }
    public void setAlertType(String alertType) { this.alertType = alertType; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}