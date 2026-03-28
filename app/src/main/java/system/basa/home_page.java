package system.basa;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class home_page extends AppCompatActivity {

    // ─── Drawer ───────────────────────────────────────────────────────────────
    private DrawerLayout drawerLayout;
    private LinearLayout navHome, navArticles, navAiTutor,
            navProgress, navLeaderboard, navSettings, navLogout;
    private TextView drawerStudentName, drawerGradeStrand, drawerStreak;

    // ─── Header ───────────────────────────────────────────────────────────────
    private ImageButton btnMenu, btnNotification;
    private View        notifBadge;
    private TextView    viewAvatar, txtWelcome, txtStudentName, txtStreak;

    // ─── Progress card ────────────────────────────────────────────────────────
    private CardView    cardProgress;
    private ProgressBar progressReading;
    private TextView    txtArticlesRead, txtAvgScore, txtDifficulty,
            txtStreakStat, txtProgressPct, txtProgressFraction;

    // ─── Continue reading ─────────────────────────────────────────────────────
    private CardView cardContinueReading;
    private TextView txtArticleTitle, txtArticleDifficulty, txtNumOfQuestions;

    // ─── Quick actions ────────────────────────────────────────────────────────
    private LinearLayout btnStartReading, btnAiTutor, btnMyProgress, btnVocabulary;

    // ─── AI Banner ────────────────────────────────────────────────────────────
    private CardView cardAiBanner;

    // ─── Recommended articles ─────────────────────────────────────────────────
    private CardView cardArticle1, cardArticle2, cardArticle3;
    private TextView txtSeeAll;

    // ─── Recommended article views (title, meta, badge) ──────────────────────
    private TextView txtTitle1, txtMeta1, txtBadge1;
    private View     viewBar1;
    private TextView txtTitle2, txtMeta2, txtBadge2;
    private View     viewBar2;
    private TextView txtTitle3, txtMeta3, txtBadge3;
    private View     viewBar3;

    // ─── Article IDs from Supabase (for click listeners) ─────────────────────
// ─── Article IDs and full data from Supabase (for recommended cards) ─────────
    private String articleId1 = "", articleId2 = "", articleId3 = "";
    private String articleTitle1 = "", articleTitle2 = "", articleTitle3 = "";
    private String articleBody1 = "", articleBody2 = "", articleBody3 = "";
    private String articleType1 = "", articleType2 = "", articleType3 = "";
    private String articleDifficulty1 = "", articleDifficulty2 = "", articleDifficulty3 = "";

    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.home_page);

        initViews();
        setClickListeners();
        loadStudentDataFromSupabase();
        loadContinueReading(); // ← ADD THIS
        StreakReminderScheduler.schedule(this);
    }

    // =========================================================================
    // View Binding
    // =========================================================================

    private void initViews() {
        drawerLayout      = findViewById(R.id.drawerLayout);
        navHome           = findViewById(R.id.navHome);
        navArticles       = findViewById(R.id.navArticles);
        navAiTutor        = findViewById(R.id.navAiTutor);
        navProgress       = findViewById(R.id.navProgress);
        navLeaderboard    = findViewById(R.id.navLeaderboard);
        navSettings       = findViewById(R.id.navSettings);
        navLogout         = findViewById(R.id.navLogout);
        drawerStudentName = findViewById(R.id.drawerStudentName);
        drawerGradeStrand = findViewById(R.id.drawerGradeStrand);
        drawerStreak      = findViewById(R.id.drawerStreak);
        txtProgressPct      = findViewById(R.id.txtProgressPct);
        txtProgressFraction = findViewById(R.id.txtProgressFraction);
        txtArticleDifficulty = findViewById(R.id.difficulty);
        txtArticleTitle      = findViewById(R.id.txtArticleTitle);
        txtNumOfQuestions    = findViewById(R.id.numOfQuestions);

        btnMenu         = findViewById(R.id.btnMenu);
        btnNotification = findViewById(R.id.btnNotification);
        notifBadge      = findViewById(R.id.notifBadge);
        viewAvatar      = findViewById(R.id.viewAvatar);
        txtWelcome      = findViewById(R.id.txtWelcome);
        txtStudentName  = findViewById(R.id.txtStudentName);
        txtStreak       = findViewById(R.id.txtStreak);

        cardProgress    = findViewById(R.id.cardProgress);
        progressReading = findViewById(R.id.progressReading);
        txtArticlesRead = findViewById(R.id.txtArticlesRead);
        txtAvgScore     = findViewById(R.id.txtAvgScore);
        txtDifficulty   = findViewById(R.id.txtDifficulty);
        txtStreakStat   = findViewById(R.id.txtStreakStat);

        cardContinueReading = findViewById(R.id.cardContinueReading);
        txtArticleTitle     = findViewById(R.id.txtArticleTitle);

        btnStartReading = findViewById(R.id.btnStartReading);
        btnAiTutor      = findViewById(R.id.btnAiTutor);
        btnMyProgress   = findViewById(R.id.btnMyProgress);
        btnVocabulary   = findViewById(R.id.btnVocabulary);

        cardAiBanner = findViewById(R.id.cardAiBanner);

        // ─── Recommended article cards ────────────────────────────────────────
        cardArticle1 = findViewById(R.id.cardArticle1);
        cardArticle2 = findViewById(R.id.cardArticle2);
        cardArticle3 = findViewById(R.id.cardArticle3);
        txtSeeAll    = findViewById(R.id.txtSeeAll);

        // Article 1 inner views
        // REPLACE WITH:
// Article 1 inner views
        txtTitle1 = cardArticle1.findViewById(R.id.txtRecommendedTitle);
        txtMeta1  = cardArticle1.findViewById(R.id.txtRecommendedMeta);
        txtBadge1 = cardArticle1.findViewById(R.id.txtRecommendedBadge);
        viewBar1  = cardArticle1.findViewById(R.id.viewRecommendedBar);

        txtTitle2 = cardArticle2.findViewById(R.id.txtRecommendedTitle2);
        txtMeta2  = cardArticle2.findViewById(R.id.txtRecommendedMeta2);
        txtBadge2 = cardArticle2.findViewById(R.id.txtRecommendedBadge2);
        viewBar2  = cardArticle2.findViewById(R.id.viewRecommendedBar2);

        txtTitle3 = cardArticle3.findViewById(R.id.txtRecommendedTitle3);
        txtMeta3  = cardArticle3.findViewById(R.id.txtRecommendedMeta3);
        txtBadge3 = cardArticle3.findViewById(R.id.txtRecommendedBadge3);
        viewBar3  = cardArticle3.findViewById(R.id.viewRecommendedBar3);
    }

    // =========================================================================
    // Supabase Data Loading
    // =========================================================================
    // =========================================================================
// Continue Reading — Load from SharedPreferences + verify with Supabase
// =========================================================================

    private void loadContinueReading() {
        SharedPreferences prefs =
                getSharedPreferences("basa_reading_progress", MODE_PRIVATE);

        String lastId         = prefs.getString("last_article_id",        "");
        String lastTitle      = prefs.getString("last_article_title",     "");
        String lastBody       = prefs.getString("last_article_body",      "");
        String lastType       = prefs.getString("last_article_type",      "");
        String lastDifficulty = prefs.getString("last_article_difficulty","");
        int    lastProgress   = lastId.isEmpty() ? 0
                : prefs.getInt("progress_" + lastId, 0);

        if (lastId.isEmpty()) {
            // Nothing read yet — fetch latest from Supabase as fallback
            fetchLatestProgressFromSupabase();
            return;
        }

        // ── Show card immediately from local cache ────────────────────────────
        bindContinueReadingCard(
                lastId, lastTitle, lastBody,
                lastType, lastDifficulty, lastProgress);

        // ── Then verify/update from Supabase in background ───────────────────
        fetchLatestProgressFromSupabase();
    }

    private void fetchLatestProgressFromSupabase() {
        SharedPreferences sessionPrefs =
                getSharedPreferences("basa_session", MODE_PRIVATE);
        String accessToken = sessionPrefs.getString("access_token", "");
        String userId      = sessionPrefs.getString("user_id",      "");

        if (accessToken.isEmpty() || userId.isEmpty()) return;

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                // Get the most recently updated progress row for this student
                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/reading_progress"
                                + "?student_id=eq." + userId
                                + "&select=article_id,progress_pct,updated_at"
                                + "&order=updated_at.desc"
                                + "&limit=1")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response response = http.newCall(request).execute();
                if (response.body() == null) return;

                JSONArray arr = new JSONArray(response.body().string());
                if (arr.length() == 0) return;

                JSONObject row        = arr.getJSONObject(0);
                String     articleId  = row.optString("article_id",   "");
                int        progressPct= row.optInt   ("progress_pct", 0);

                if (articleId.isEmpty()) return;

                // ── Fetch article details so we have title/body/type/difficulty ──
                Request articleRequest = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/articles"
                                + "?id=eq." + articleId
                                + "&select=id,title,body,type,difficulty"
                                + "&limit=1")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response articleResponse = http.newCall(articleRequest).execute();
                if (articleResponse.body() == null) return;

                JSONArray articleArr = new JSONArray(articleResponse.body().string());
                if (articleArr.length() == 0) return;

                JSONObject article    = articleArr.getJSONObject(0);
                String     title      = article.optString("title",      "");
                String     body       = article.optString("body",       "");
                String     type       = article.optString("type",       "");
                String     difficulty = article.optString("difficulty", "");

                // ── Update local cache with freshest Supabase data ────────────
                SharedPreferences.Editor editor =
                        getSharedPreferences("basa_reading_progress", MODE_PRIVATE)
                                .edit();
                editor.putString("last_article_id",         articleId);
                editor.putString("last_article_title",      title);
                editor.putString("last_article_body",       body);
                editor.putString("last_article_type",       type);
                editor.putString("last_article_difficulty", difficulty);
                SharedPreferences readPrefs =
                        getSharedPreferences("basa_reading_progress", MODE_PRIVATE);
                int localProgress = readPrefs.getInt("progress_" + articleId, 0);
                int finalProgress = Math.max(localProgress, progressPct);

                editor.putInt("progress_" + articleId, finalProgress);
                editor.apply();

                // ── Refresh the card on UI thread ─────────────────────────────
                final String fId         = articleId;
                final String fTitle      = title;
                final String fBody       = body;
                final String fType       = type;
                final String fDifficulty = difficulty;
                final int    fProgress   = finalProgress;


                runOnUiThread(() ->
                        bindContinueReadingCard(
                                fId, fTitle, fBody,
                                fType, fDifficulty, fProgress));

            } catch (Exception ignored) {}
        }).start();
    }

    private void bindContinueReadingCard(String id, String title, String body,
                                         String type, String difficulty,
                                         int progress) {
        if (cardContinueReading == null) return;

        // Show card and label
        cardContinueReading.setVisibility(View.VISIBLE);
        View lblContinue = findViewById(R.id.lblContinueReading);
        if (lblContinue != null) lblContinue.setVisibility(View.VISIBLE);

        // Difficulty + type label
        if (txtArticleDifficulty != null)
            txtArticleDifficulty.setText(
                    difficulty.toUpperCase() + " · " + type.toUpperCase());

        // Article title
        if (txtArticleTitle != null)
            txtArticleTitle.setText(title);

        // Progress label e.g. "73% read"
        if (txtNumOfQuestions != null)
            txtNumOfQuestions.setText(progress + "% read");

        // Inner progress bar
        ProgressBar cardBar =
                cardContinueReading.findViewById(R.id.progressContinueReading);
        if (cardBar != null) cardBar.setProgress(progress);

        // Click → open article
        cardContinueReading.setOnClickListener(v -> {
            Intent intent = new Intent(this, ReadingQuizActivity.class);
            intent.putExtra("article_id",         id);
            intent.putExtra("article_title",      title);
            intent.putExtra("article_body",       body);
            intent.putExtra("article_type",       type);
            intent.putExtra("article_difficulty", difficulty);
            startActivity(intent);
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });
    }
    private void loadStudentDataFromSupabase() {
        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        String accessToken = prefs.getString("access_token", "");
        String userId      = prefs.getString("user_id", "");

        if (accessToken.isEmpty() || userId.isEmpty()) {
            setFallbackData();
            return;
        }

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                // ── 1. Fetch student profile ───────────────────────────────
                Request studentRequest = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?id=eq." + userId
                                + "&select=first_name,last_name,grade,strand,"
                                + "section,streak,level,assigned_article_id")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response studentResponse = http.newCall(studentRequest).execute();
                String studentStr = studentResponse.body().string();
                JSONArray studentArr = new JSONArray(studentStr);

                if (studentArr.length() == 0) {
                    runOnUiThread(this::setFallbackData);
                    return;
                }

                JSONObject student = studentArr.getJSONObject(0);
                String firstName = student.optString("first_name", "Student");
                String lastName  = student.optString("last_name", "");
                String grade     = student.optString("grade", "");
                String strand    = student.optString("strand", "");
                int    streak    = student.optInt("streak", 0);
                String level     = student.optString("level", "Easy");
                String assignedArticleId = student.optString("assigned_article_id", "");


                // ── 2. Fetch quiz results ──────────────────────────────────
                Request quizRequest = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/quiz_results?student_id=eq." + userId
                                + "&select=score,correct,total")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response quizResponse = http.newCall(quizRequest).execute();
                JSONArray quizArr = new JSONArray(quizResponse.body().string());

                int articlesRead = quizArr.length();
                int totalScore   = 0;
                for (int i = 0; i < quizArr.length(); i++) {
                    totalScore += quizArr.getJSONObject(i).optInt("score", 0);
                }
                int avgScore    = articlesRead > 0 ? totalScore / articlesRead : 0;
                int progressPct = Math.min((articlesRead * 100) / 20, 100);

                // ── 3. Fetch unread notifications ──────────────────────────
                Request notifRequest = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/notifications?student_id=eq." + userId
                                + "&is_read=eq.false&select=id")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response notifResponse = http.newCall(notifRequest).execute();
                JSONArray notifArr = new JSONArray(notifResponse.body().string());
                boolean hasUnread = notifArr.length() > 0;

                // ── 4. Fetch recommended articles matching student's level ──
                //    We fetch 3 articles where difficulty matches the student level.
                //    We also exclude articles the student already completed.
                Request articlesRequest = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/articles"
                                + "?select=id,title,body,type,difficulty,total_questions,read_time_mins"
                                + "&order=created_at.desc"
                                + "&limit=3")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response articlesResponse = http.newCall(articlesRequest).execute();
                JSONArray articlesArr = new JSONArray(articlesResponse.body().string());

                final String  fFirstName    = firstName;
                final String  fLastName     = lastName;
                final String  fGrade        = grade;
                final String  fStrand       = strand;
                final int     fStreak       = streak;
                final String  fLevel        = level;
                final int     fArticlesRead = articlesRead;
                final int     fAvgScore     = avgScore;
                final int     fProgressPct  = progressPct;
                final boolean fHasUnread    = hasUnread;
                final JSONArray fArticles   = articlesArr;

                // ── 5. Fetch assigned article ──────────────────────────────
                String aId = "", aTitle = "", aBody = "", aType = "", aDifficulty = "";

                if (!assignedArticleId.isEmpty()) {
                    Request assignedRequest = new Request.Builder()
                            .url(Config.SUPABASE_URL
                                    + "/rest/v1/articles"
                                    + "?id=eq." + assignedArticleId
                                    + "&select=id,title,body,type,difficulty"
                                    + "&limit=1")
                            .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                            .addHeader("Authorization", "Bearer " + accessToken)
                            .build();

                    Response assignedResponse = http.newCall(assignedRequest).execute();
                    JSONArray assignedArr = new JSONArray(
                            assignedResponse.body() != null
                                    ? assignedResponse.body().string() : "[]");

                    if (assignedArr.length() > 0) {
                        JSONObject assigned = assignedArr.getJSONObject(0);
                        aId         = assigned.optString("id");
                        aTitle      = assigned.optString("title");
                        aBody       = assigned.optString("body");
                        aType       = assigned.optString("type");
                        aDifficulty = assigned.optString("difficulty");
                    }
                }

                final String fAssignedId         = aId;
                final String fAssignedTitle      = aTitle;
                final String fAssignedBody       = aBody;
                final String fAssignedType       = aType;
                final String fAssignedDifficulty = aDifficulty;

                runOnUiThread(() -> {
                    updateUI(fFirstName, fLastName, fGrade, fStrand,
                            fStreak, fLevel, fArticlesRead, fAvgScore,
                            fProgressPct, fHasUnread);
                    updateRecommendedArticles(fArticles);

                    // Show assigned article in Continue Reading
                    if (!fAssignedId.isEmpty()) {
                        bindContinueReadingCard(fAssignedId, fAssignedTitle,
                                fAssignedBody, fAssignedType,
                                fAssignedDifficulty, 0);
                    }
                });

            } catch (Exception e) {
                runOnUiThread(this::setFallbackData);
            }
        }).start();
    }
    // =========================================================================
    // Update Recommended Articles UI
    // =========================================================================

    /**
     * Binds the fetched articles to the 3 recommended article cards.
     * Cards with no data are hidden.
     */
    private void updateRecommendedArticles(JSONArray articles) {
        CardView[]   cards   = { cardArticle1, cardArticle2, cardArticle3 };
        TextView[]   titles  = { txtTitle1,    txtTitle2,    txtTitle3 };
        TextView[]   metas   = { txtMeta1,     txtMeta2,     txtMeta3 };
        TextView[]   badges  = { txtBadge1,    txtBadge2,    txtBadge3 };
        View[]       bars    = { viewBar1,     viewBar2,     viewBar3 };

        // Hide all cards first
        for (CardView card : cards) {
            if (card != null) card.setVisibility(View.GONE);
        }

        int count = Math.min(articles.length(), 3);
        for (int i = 0; i < count; i++) {
            try {
                JSONObject article = articles.getJSONObject(i);

                String id         = article.optString("id", "");
                String title      = article.optString("title", "Untitled");
                String type       = article.optString("type", "");
                String difficulty = article.optString("difficulty", "Medium");
                int    questions  = article.optInt("total_questions", 5);
                int    readMins   = article.optInt("read_time_mins", 5);

                // Save IDs and titles for click listeners
                if (i == 0) {
                    articleId1         = id;
                    articleTitle1      = title;
                    articleBody1       = article.optString("body", "");
                    articleType1       = type;
                    articleDifficulty1 = difficulty;
                }
                if (i == 1) {
                    articleId2         = id;
                    articleTitle2      = title;
                    articleBody2       = article.optString("body", "");
                    articleType2       = type;
                    articleDifficulty2 = difficulty;
                }
                if (i == 2) {
                    articleId3         = id;
                    articleTitle3      = title;
                    articleBody3       = article.optString("body", "");
                    articleType3       = type;
                    articleDifficulty3 = difficulty;
                }

                // Difficulty badge text and colors
                String badgeText;
                int    barColor;
                int    badgeTextColor;

                switch (difficulty.toLowerCase()) {
                    case "easy":
                        badgeText     = "EASY";
                        barColor      = 0xFFF59E0B;
                        badgeTextColor = 0xFFD97706;
                        break;
                    case "hard":
                        badgeText     = "HARD";
                        barColor      = 0xFFEF4444;
                        badgeTextColor = 0xFFDC2626;
                        break;
                    default:
                        badgeText     = "MED";
                        barColor      = 0xFF7B2FBE;
                        badgeTextColor = 0xFF7B2FBE;
                        break;
                }

                // Bind views
                if (cards[i] != null) cards[i].setVisibility(View.VISIBLE);
                if (titles[i] != null) titles[i].setText(title);
                if (metas[i]  != null) metas[i].setText(
                        type + " · " + questions + " questions · ~" + readMins + " min read");
                if (badges[i] != null) {
                    badges[i].setText(badgeText);
                    badges[i].setTextColor(badgeTextColor);
                }
                if (bars[i] != null) bars[i].setBackgroundColor(barColor);

            } catch (Exception e) {
                // Skip this card if parsing fails
            }
        }

        // Re-attach click listeners now that we have real IDs
        setRecommendedClickListeners();
    }

    // =========================================================================
    // Update UI
    // =========================================================================

    private void updateUI(String firstName, String lastName,
                          String grade, String strand,
                          int streak, String level,
                          int articlesRead, int avgScore,
                          int progressPct, boolean hasUnread) {

        txtWelcome.setText("Good morning,");
        txtStudentName.setText(firstName + " " + lastName + "!");
        txtStreak.setText("\uD83D\uDD25  " + streak + "-day streak");

        String initials = "";
        if (!firstName.isEmpty()) initials += firstName.charAt(0);
        if (!lastName.isEmpty())  initials += lastName.charAt(0);
        viewAvatar.setText(initials.toUpperCase());

        notifBadge.setVisibility(hasUnread ? View.VISIBLE : View.GONE);

        progressReading.setProgress(progressPct);
        txtArticlesRead.setText(String.valueOf(articlesRead));
        txtAvgScore.setText(avgScore + "%");
        txtDifficulty.setText(level);
        txtStreakStat.setText(streak + "\uD83D\uDD25");
        txtProgressPct.setText(progressPct + "% completed");
        txtProgressFraction.setText(articlesRead + " / 20 articles");

        drawerStudentName.setText(firstName + " " + lastName);
        drawerGradeStrand.setText("Grade " + grade + " · " + strand);
        drawerStreak.setText("\uD83D\uDD25 " + streak + "-day streak");
    }

    private void setFallbackData() {
        txtWelcome.setText("Good morning,");
        txtStudentName.setText("Student!");
        txtStreak.setText("\uD83D\uDD25  0-day streak");
        viewAvatar.setText("?");
        notifBadge.setVisibility(View.GONE);
        progressReading.setProgress(0);
        txtArticlesRead.setText("0");
        txtAvgScore.setText("0%");
        txtDifficulty.setText("Easy");
        txtStreakStat.setText("0\uD83D\uDD25");
        drawerStudentName.setText("Student");
        drawerGradeStrand.setText("Grade — · —");
        drawerStreak.setText("\uD83D\uDD25 0-day streak");
        txtProgressPct.setText("0% completed");
        txtProgressFraction.setText("0 / 20 articles");
    }

    // =========================================================================
    // Click Listeners
    // =========================================================================

    private void setClickListeners() {

        btnMenu.setOnClickListener(v ->
                drawerLayout.openDrawer(GravityCompat.START));

        btnNotification.setOnClickListener(v -> {
            notifBadge.setVisibility(View.GONE);
            startActivity(new Intent(this, NotificationsActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        viewAvatar.setOnClickListener(v -> openEditProfile());

        navHome.setOnClickListener(v -> closeDrawer());

        navArticles.setOnClickListener(v -> {
            closeDrawer();
            startActivity(new Intent(this, ArticleListActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        navAiTutor.setOnClickListener(v -> {
            closeDrawer();
            startActivity(new Intent(this, AiTutorActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        navProgress.setOnClickListener(v -> {
            closeDrawer();
            startActivity(new Intent(this, ProgressActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        navLeaderboard.setOnClickListener(v -> {
            closeDrawer();
            startActivity(new Intent(this, LeaderboardActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        navSettings.setOnClickListener(v -> {
            closeDrawer();
            startActivity(new Intent(this, SettingsActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        navLogout.setOnClickListener(v -> {
            closeDrawer();
            StreakReminderScheduler.cancel(this);
            getSharedPreferences("basa_session", MODE_PRIVATE)
                    .edit().clear().apply();
            Intent intent = new Intent(this, login_page.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            overridePendingTransition(
                    android.R.anim.fade_in, android.R.anim.fade_out);
        });

        btnStartReading.setOnClickListener(v -> {
            startActivity(new Intent(this, ArticleListActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        btnAiTutor.setOnClickListener(v -> {
            startActivity(new Intent(this, AiTutorActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        btnMyProgress.setOnClickListener(v -> {
            startActivity(new Intent(this, ProgressActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        btnVocabulary.setOnClickListener(v -> {
            startActivity(new Intent(this, VocabularyActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        cardAiBanner.setOnClickListener(v -> {
            startActivity(new Intent(this, AiTutorActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        txtSeeAll.setOnClickListener(v -> {
            startActivity(new Intent(this, ArticleListActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        // Initial static click listeners (will be replaced after data loads)
        setRecommendedClickListeners();
    }

    /**
     * Sets click listeners on the 3 recommended cards using the
     * real article IDs fetched from Supabase.
     */
    private void setRecommendedClickListeners() {
        SharedPreferences completed =
                getSharedPreferences("basa_completed", MODE_PRIVATE);

        // Article 1 — always unlocked, no check needed
        cardArticle1.setOnClickListener(v -> {
            if (!articleId1.isEmpty()) {
                openArticle(articleId1, articleTitle1, articleBody1,
                        articleType1, articleDifficulty1);
            }
        });

        // Article 2 — locked until article 1 is completed
        cardArticle2.setOnClickListener(v -> {
            if (!articleId2.isEmpty()) {
                if (!completed.getBoolean("completed_" + articleId1, false)) {
                    showHomeLockedMessage();
                    return;
                }
                openArticle(articleId2, articleTitle2, articleBody2,
                        articleType2, articleDifficulty2);
            }
        });

        // Article 3 — locked until article 2 is completed
        cardArticle3.setOnClickListener(v -> {
            if (!articleId3.isEmpty()) {
                if (!completed.getBoolean("completed_" + articleId2, false)) {
                    showHomeLockedMessage();
                    return;
                }
                openArticle(articleId3, articleTitle3, articleBody3,
                        articleType3, articleDifficulty3);
            }
        });
    }

// ── Helpers — add these two methods anywhere in home_page.java ────────────

    private void openArticle(String id, String title, String body,
                             String type, String difficulty) {
        Intent intent = new Intent(this, ReadingQuizActivity.class);
        intent.putExtra("article_id",         id);
        intent.putExtra("article_title",      title);
        intent.putExtra("article_body",       body);
        intent.putExtra("article_type",       type);
        intent.putExtra("article_difficulty", difficulty);
        startActivity(intent);
        overridePendingTransition(
                android.R.anim.slide_in_left, android.R.anim.fade_out);
    }

    private void showHomeLockedMessage() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("🔒 Article Locked")
                .setMessage(
                        "Complete the previous article and pass its quiz "
                                + "with at least 70% to unlock this one.")
                .setPositiveButton("Got it!", null)
                .show();
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private void closeDrawer() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        }
    }

    private void openEditProfile() {
        startActivity(new Intent(this, EditProfileActivity.class));
        overridePendingTransition(
                android.R.anim.slide_in_left, android.R.anim.fade_out);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadContinueReading();
    }

    @Override
    public void onBackPressed() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }
}