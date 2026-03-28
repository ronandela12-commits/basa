package system.basa.models;

public class LeaderboardEntry {

    private String id;
    private String firstName;
    private String lastName;
    private int    avgScore;
    private int    articlesRead;
    private int    streakDays;
    private String level;     // "Easy", "Medium", "Hard"
    private int    rank;

    public LeaderboardEntry() {}

    public LeaderboardEntry(String id, String firstName, String lastName,
                            int avgScore, int articlesRead, int streakDays,
                            String level, int rank) {
        this.id           = id;
        this.firstName    = firstName;
        this.lastName     = lastName;
        this.avgScore     = avgScore;
        this.articlesRead = articlesRead;
        this.streakDays   = streakDays;
        this.level        = level;
        this.rank         = rank;
    }

    public String getId()           { return id; }
    public String getFirstName()    { return firstName; }
    public String getLastName()     { return lastName; }
    public String getFullName()     { return firstName + " " + lastName; }
    public int    getAvgScore()     { return avgScore; }
    public int    getArticlesRead() { return articlesRead; }
    public int    getStreakDays()   { return streakDays; }
    public String getLevel()        { return level; }
    public int    getRank()         { return rank; }

    public String getInitials() {
        String i = "";
        if (firstName != null && !firstName.isEmpty()) i += firstName.charAt(0);
        if (lastName  != null && !lastName.isEmpty())  i += lastName.charAt(0);
        return i.toUpperCase();
    }

    public void setId(String id)                  { this.id = id; }
    public void setFirstName(String firstName)     { this.firstName = firstName; }
    public void setLastName(String lastName)       { this.lastName = lastName; }
    public void setAvgScore(int avgScore)          { this.avgScore = avgScore; }
    public void setArticlesRead(int articlesRead)  { this.articlesRead = articlesRead; }
    public void setStreakDays(int streakDays)      { this.streakDays = streakDays; }
    public void setLevel(String level)             { this.level = level; }
    public void setRank(int rank)                  { this.rank = rank; }
}