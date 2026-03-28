package system.basa.models;

public class Article {

    private String  id;
    private String  title;
    private String  body;
    private String  type;        // "Informational", "Narrative", "Persuasive"
    private String  difficulty;  // "Easy", "Medium", "Hard"
    private int     questions;
    private int     readMinutes;
    private Integer userScore;   // null if not yet attempted
    private boolean isLocked = false;


    public Article() {}

    public Article(String id, String title, String body, String type,
                   String difficulty, int questions, int readMinutes) {
        this.id          = id;
        this.title       = title;
        this.body        = body;
        this.type        = type;
        this.difficulty  = difficulty;
        this.questions   = questions;
        this.readMinutes = readMinutes;
        this.userScore   = null;
    }

    // ── Getters ──────────────────────────────────────────────────────────────
    public String  getId()          { return id; }
    public String  getTitle()       { return title; }
    public String  getBody()        { return body; }
    public String  getType()        { return type; }
    public String  getDifficulty()  { return difficulty; }
    public int     getQuestions()   { return questions; }
    public int     getReadMinutes() { return readMinutes; }
    public Integer getUserScore()   { return userScore; }
    public boolean isAttempted()    { return userScore != null; }
    public boolean isLocked()                { return isLocked; }
    public void    setLocked(boolean locked) { this.isLocked = locked; }

    // ── Setters ──────────────────────────────────────────────────────────────
    public void setId(String id)            { this.id = id; }
    public void setTitle(String title)      { this.title = title; }
    public void setBody(String body)        { this.body = body; }
    public void setType(String type)        { this.type = type; }
    public void setDifficulty(String d)     { this.difficulty = d; }
    public void setQuestions(int q)         { this.questions = q; }
    public void setReadMinutes(int m)       { this.readMinutes = m; }
    public void setUserScore(Integer score) { this.userScore = score; }

    // ── UI Helpers ────────────────────────────────────────────────────────────

    /** Color for the left difficulty bar. */
    public int getDifficultyColor() {
        if (difficulty == null) return 0xFF7B2FBE;
        switch (difficulty.toLowerCase()) {
            case "easy": return 0xFFF59E0B;
            case "hard": return 0xFFEF4444;
            default:     return 0xFF7B2FBE;
        }
    }

    /** Badge label text. */
    public String getDifficultyBadge() {
        if (difficulty == null) return "MED";
        switch (difficulty.toLowerCase()) {
            case "easy": return "EASY";
            case "hard": return "HARD";
            default:     return "MED";
        }
    }

    /** Badge text color. */
    public int getBadgeTextColor() {
        if (difficulty == null) return 0xFF7B2FBE;
        switch (difficulty.toLowerCase()) {
            case "easy": return 0xFFD97706;
            case "hard": return 0xFFDC2626;
            default:     return 0xFF7B2FBE;
        }
    }

    /** Badge background drawable name. */
    public String getBadgeBackground() {
        if (difficulty == null) return "bg_badge_purple";
        switch (difficulty.toLowerCase()) {
            case "easy": return "bg_badge_yellow";
            case "hard": return "bg_badge_red";
            default:     return "bg_badge_purple";
        }
    }
}