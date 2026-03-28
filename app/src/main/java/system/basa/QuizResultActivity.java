package system.basa;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class QuizResultActivity extends AppCompatActivity {

    private static final String TAG = "QuizResultActivity";

    // ── Thesis requirement: 80% pass threshold ────────────────────────────────
    private static final int PASS_THRESHOLD = 80;

    private TextView       txtScorePercent, txtCorrect, txtNewLevel,
            txtTimeTaken, txtFeedback, txtEmoji;
    private ProgressBar    progressScore;
    private MaterialButton btnNextArticle, btnBackHome;
    private LinearLayout   layoutRelated;

    // ── Data from intent ──────────────────────────────────────────────────────
    private int    score;
    private int    correct;
    private int    total;
    private int    timeSecs;
    private String articleId;
    private String articleTitle;
    private String articleDifficulty;
    private String newLevel;

    // ── Q&A data for review screen ────────────────────────────────────────────
    private ArrayList<String>  questionTexts  = new ArrayList<>();
    private ArrayList<String>  choiceAList    = new ArrayList<>();
    private ArrayList<String>  choiceBList    = new ArrayList<>();
    private ArrayList<String>  choiceCList    = new ArrayList<>();
    private ArrayList<String>  choiceDList    = new ArrayList<>();
    private ArrayList<Integer> correctIndexes = new ArrayList<>();
    private ArrayList<Integer> studentAnswers = new ArrayList<>();

    // ── Session ───────────────────────────────────────────────────────────────
    private String accessToken = "";
    private String userId      = "";

    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(0xFF7B2FBE);
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        setContentView(R.layout.activity_quiz_result);

        score             = getIntent().getIntExtra("score",        0);
        correct           = getIntent().getIntExtra("correct",      0);
        total             = getIntent().getIntExtra("total",        5);
        timeSecs          = getIntent().getIntExtra("time_seconds", 0);
        articleId         = getIntent().getStringExtra("article_id");
        articleTitle      = getIntent().getStringExtra("article_title");
        articleDifficulty = getIntent().getStringExtra("article_difficulty");

        // Q&A arrays passed from ReadingQuizActivity for the review section
        ArrayList<String> qTexts   = getIntent().getStringArrayListExtra("question_texts");
        ArrayList<String> choiceA  = getIntent().getStringArrayListExtra("choices_a");
        ArrayList<String> choiceB  = getIntent().getStringArrayListExtra("choices_b");
        ArrayList<String> choiceC  = getIntent().getStringArrayListExtra("choices_c");
        ArrayList<String> choiceD  = getIntent().getStringArrayListExtra("choices_d");
        @SuppressWarnings("unchecked")
        ArrayList<Integer> corrIdx = (ArrayList<Integer>)
                getIntent().getSerializableExtra("correct_indexes");
        @SuppressWarnings("unchecked")
        ArrayList<Integer> stuAns  = (ArrayList<Integer>)
                getIntent().getSerializableExtra("student_answers");

        if (qTexts  != null) questionTexts  = qTexts;
        if (choiceA != null) choiceAList    = choiceA;
        if (choiceB != null) choiceBList    = choiceB;
        if (choiceC != null) choiceCList    = choiceC;
        if (choiceD != null) choiceDList    = choiceD;
        if (corrIdx != null) correctIndexes = corrIdx;
        if (stuAns  != null) studentAnswers = stuAns;

        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        accessToken = prefs.getString("access_token", "");
        userId      = prefs.getString("user_id",      "");

        new android.os.Handler(android.os.Looper.getMainLooper())
                .postDelayed(this::applyAdaptiveDifficultyAndAssignNext, 2500);

        initViews();
        displayResult();
        animateScore(score);
        setClickListeners();
        saveResultToSupabase();            // saves score + updates streak/level
        loadPreviousScoreForComparison();  // feature: performance comparison
        buildQuestionReviewSection();      // feature: Q&A review with explanations
        loadRelatedArticles();             // feature: recommended next article
    }

    // =========================================================================
    // View Binding
    // =========================================================================

    private void initViews() {
        txtEmoji        = findViewById(R.id.txtEmoji);
        txtScorePercent = findViewById(R.id.txtScorePercent);
        txtCorrect      = findViewById(R.id.txtCorrect);
        txtNewLevel     = findViewById(R.id.txtNewLevel);
        txtTimeTaken    = findViewById(R.id.txtTimeTaken);
        txtFeedback     = findViewById(R.id.txtFeedback);
        progressScore   = findViewById(R.id.progressScore);
        btnNextArticle  = findViewById(R.id.btnNextArticle);
        btnBackHome     = findViewById(R.id.btnBackHome);
        layoutRelated   = findViewById(R.id.layoutRelated);
    }

    // =========================================================================
    // Display Result — 80% pass threshold (thesis requirement)
    // =========================================================================

    private void displayResult() {
        int safeScore = total > 0 ? score : 0;
        txtScorePercent.setText(safeScore + "%");
        txtCorrect.setText(correct + "/" + total);

        int mins = timeSecs / 60;
        int secs = timeSecs % 60;
        txtTimeTaken.setText(String.format(java.util.Locale.US, "%d:%02d", mins, secs));

        if (safeScore >= PASS_THRESHOLD) {
            newLevel = "Hard";
            txtEmoji.setText("🏆");
            txtNewLevel.setText("Hard");
            txtFeedback.setText("Excellent! " + safeScore
                    + "% — you're ready for harder articles!");
            txtScorePercent.setTextColor(0xFF4CAF50);
        } else if (safeScore >= 60) {
            newLevel = "Medium";
            txtEmoji.setText("🎉");
            txtNewLevel.setText("Med");
            txtFeedback.setText("Good job! " + safeScore
                    + "% — keep practicing to reach the next level.");
            txtScorePercent.setTextColor(0xFF7B2FBE);
        } else {
            newLevel = "Easy";
            txtEmoji.setText("💪");
            txtNewLevel.setText("Easy");
            txtFeedback.setText("Score: " + safeScore
                    + "% — keep going! Try easier articles to build confidence.");
            txtScorePercent.setTextColor(0xFFF59E0B);
        }
    }

    // =========================================================================
    // Animate Score Ring
    // =========================================================================

    private void animateScore(int targetScore) {
        ValueAnimator animator = ValueAnimator.ofInt(0, targetScore);
        animator.setDuration(900);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(anim ->
                progressScore.setProgress((int) anim.getAnimatedValue()));
        animator.start();
    }

    // =========================================================================
    // Feature 1 — Performance Comparison
    // =========================================================================

    /**
     * Fetches the student's previous score on this article and shows a banner:
     * "Your best score yet!" / "You improved by X%!" / "Score dropped by X%"
     */
    private void loadPreviousScoreForComparison() {
        if (accessToken.isEmpty() || userId.isEmpty() || articleId == null) return;

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                Request req = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/quiz_results"
                                + "?student_id=eq." + userId
                                + "&article_id=eq." + articleId
                                + "&select=score,taken_at"
                                + "&order=taken_at.asc")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response res = http.newCall(req).execute();
                JSONArray arr = new JSONArray(
                        res.body() != null ? res.body().string() : "[]");

                // Second-to-last entry is the previous attempt
                int prevScore = arr.length() >= 2
                        ? arr.getJSONObject(arr.length() - 2).optInt("score", -1)
                        : -1;

                final int fPrev = prevScore;
                runOnUiThread(() -> showComparisonBanner(fPrev));

            } catch (Exception e) {
                Log.e(TAG, "Comparison fetch: " + e.getMessage());
            }
        }).start();
    }

    private void showComparisonBanner(int previousScore) {
        if (layoutRelated == null) return;

        String text;
        int    bgColor, textColor;

        if (previousScore < 0) {
            text      = "🌟 This is your first attempt — great start!";
            bgColor   = 0xFFEDE8F8; textColor = 0xFF3A0CA3;
        } else if (score > previousScore) {
            text      = "📈 You improved by " + (score - previousScore)
                    + "% from your last attempt (" + previousScore + "%)!";
            bgColor   = 0xFFE8F5E9; textColor = 0xFF2E7D32;
        } else if (score == previousScore) {
            text      = "➡️ Same score as last time (" + previousScore
                    + "%). Keep pushing!";
            bgColor   = 0xFFFFF8E1; textColor = 0xFFF57F17;
        } else {
            text      = "📉 Score dropped by " + (previousScore - score)
                    + "% from last time (" + previousScore + "%). You got this!";
            bgColor   = 0xFFFFEBEE; textColor = 0xFFB71C1C;
        }

        MaterialCardView banner = new MaterialCardView(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, 12);
        banner.setLayoutParams(p);
        banner.setRadius(20f);
        banner.setCardElevation(0f);
        banner.setCardBackgroundColor(bgColor);

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13f);
        tv.setTextColor(textColor);
        tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tv.setPadding(40, 28, 40, 28);
        tv.setLineSpacing(0, 1.4f);
        banner.addView(tv);

        layoutRelated.setVisibility(View.VISIBLE);
        layoutRelated.addView(banner, 0);
    }

    // =========================================================================
    // Feature 2 — Streak Update Display
    // =========================================================================

    private void showStreakUpdate(int newStreak) {
        if (layoutRelated == null) return;

        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, 12);
        card.setLayoutParams(p);
        card.setRadius(20f);
        card.setCardElevation(0f);
        card.setCardBackgroundColor(0xFFFFF3E0);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(40, 28, 40, 28);

        TextView emoji = new TextView(this);
        emoji.setText("🔥");
        emoji.setTextSize(24f);
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        ep.setMargins(0, 0, 16, 0);
        emoji.setLayoutParams(ep);
        row.addView(emoji);

        TextView tv = new TextView(this);
        tv.setText("Your streak is now " + newStreak
                + " day" + (newStreak == 1 ? "" : "s") + "! Keep it up!");
        tv.setTextSize(13f);
        tv.setTextColor(0xFFE65100);
        tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        row.addView(tv);

        card.addView(row);
        layoutRelated.setVisibility(View.VISIBLE);
        // Insert streak card at position 1 (after comparison banner)
        layoutRelated.addView(card, Math.min(1, layoutRelated.getChildCount()));
    }

    // =========================================================================
    // Feature 3 — Question Review with AI Explanations (most critical)
    // =========================================================================

    /**
     * Builds a review card for EACH question showing:
     * - The question text
     * - Each choice color-coded (green = correct, red = wrong student answer)
     * - A brief AI explanation of why the correct answer is correct
     */
    private void buildQuestionReviewSection() {
        if (layoutRelated == null || questionTexts.isEmpty()) return;

        layoutRelated.setVisibility(View.VISIBLE);

        // Section header
        TextView header = new TextView(this);
        header.setText("📝  Question Review");
        header.setTextSize(15f);
        header.setTextColor(Color.WHITE);
        header.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        hp.setMargins(0, 24, 0, 12);
        header.setLayoutParams(hp);
        layoutRelated.addView(header);

        String[] labels = {"A", "B", "C", "D"};

        for (int i = 0; i < questionTexts.size(); i++) {
            String   question  = questionTexts.get(i);
            int      corrIdx   = i < correctIndexes.size() ? correctIndexes.get(i) : 0;
            int      stuIdx    = i < studentAnswers.size() ? studentAnswers.get(i) : -1;
            boolean  isCorrect = stuIdx == corrIdx;

            String[] choices = {"", "", "", ""};
            if (i < choiceAList.size()) choices[0] = choiceAList.get(i);
            if (i < choiceBList.size()) choices[1] = choiceBList.get(i);
            if (i < choiceCList.size()) choices[2] = choiceCList.get(i);
            if (i < choiceDList.size()) choices[3] = choiceDList.get(i);

            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            cp.setMargins(0, 0, 0, 12);
            card.setLayoutParams(cp);
            card.setRadius(20f);
            card.setCardElevation(0f);
            card.setCardBackgroundColor(Color.WHITE);
            card.setStrokeColor(isCorrect ? 0xFF4CAF50 : 0xFFEF5350);
            card.setStrokeWidth(4);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(40, 32, 40, 32);

            // Question number badge + text
            LinearLayout qRow = new LinearLayout(this);
            qRow.setOrientation(LinearLayout.HORIZONTAL);
            qRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams qrp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            qrp.setMargins(0, 0, 0, 14);
            qRow.setLayoutParams(qrp);

            // Q number circle
            TextView qNum = new TextView(this);
            qNum.setText(String.valueOf(i + 1));
            qNum.setTextSize(11f);
            qNum.setTextColor(Color.WHITE);
            qNum.setGravity(Gravity.CENTER);
            qNum.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            android.graphics.drawable.GradientDrawable circle =
                    new android.graphics.drawable.GradientDrawable();
            circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            circle.setColor(isCorrect ? 0xFF4CAF50 : 0xFFEF5350);
            qNum.setBackground(circle);
            LinearLayout.LayoutParams numP = new LinearLayout.LayoutParams(52, 52);
            numP.setMargins(0, 0, 14, 0);
            qNum.setLayoutParams(numP);
            qRow.addView(qNum);

            TextView tvQ = new TextView(this);
            tvQ.setText(question);
            tvQ.setTextSize(13f);
            tvQ.setTextColor(Color.parseColor("#1A1A2E"));
            tvQ.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            tvQ.setLineSpacing(0, 1.4f);
            tvQ.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            qRow.addView(tvQ);
            col.addView(qRow);

            // Choices
            for (int j = 0; j < 4; j++) {
                boolean isStuChoice  = j == stuIdx;
                boolean isCorrChoice = j == corrIdx;

                int bgColor, txtColor;
                String prefix;

                if (isCorrChoice && isStuChoice) {
                    bgColor = 0xFFE8F5E9; txtColor = 0xFF2E7D32; prefix = "✅ ";
                } else if (isCorrChoice) {
                    bgColor = 0xFFE8F5E9; txtColor = 0xFF2E7D32; prefix = "✅ ";
                } else if (isStuChoice) {
                    bgColor = 0xFFFFEBEE; txtColor = 0xFFB71C1C; prefix = "❌ ";
                } else {
                    bgColor = 0xFFF5F5F5; txtColor = 0xFF555555;
                    prefix  = labels[j] + ". ";
                }

                android.graphics.drawable.GradientDrawable rowBg =
                        new android.graphics.drawable.GradientDrawable();
                rowBg.setColor(bgColor);
                rowBg.setCornerRadius(12f);

                LinearLayout choiceRow = new LinearLayout(this);
                choiceRow.setOrientation(LinearLayout.HORIZONTAL);
                choiceRow.setGravity(Gravity.CENTER_VERTICAL);
                choiceRow.setBackground(rowBg);
                choiceRow.setPadding(20, 12, 20, 12);

                LinearLayout.LayoutParams crp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                crp.setMargins(0, 4, 0, 4);
                choiceRow.setLayoutParams(crp);

                TextView tvChoice = new TextView(this);
                tvChoice.setText(prefix + choices[j]);
                tvChoice.setTextSize(12f);
                tvChoice.setTextColor(txtColor);
                tvChoice.setLineSpacing(0, 1.3f);
                choiceRow.addView(tvChoice);
                col.addView(choiceRow);
            }

            TextView feedbackIcon = new TextView(this);
            feedbackIcon.setTextSize(18f);
            LinearLayout.LayoutParams feedbackParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            feedbackParams.setMargins(0, 8, 0, 8);
            feedbackIcon.setLayoutParams(feedbackParams);

            if (stuIdx == corrIdx) {
                feedbackIcon.setText("✅ CORRECT!");
                feedbackIcon.setTextColor(Color.parseColor("#4CAF50"));
            } else {
                feedbackIcon.setText("❌ INCORRECT");
                feedbackIcon.setTextColor(Color.parseColor("#EF4444"));
            }

            feedbackIcon.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            col.addView(feedbackIcon, 0);

            // Explanation section
            View div = new View(this);
            LinearLayout.LayoutParams divP = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1);
            divP.setMargins(0, 16, 0, 12);
            div.setLayoutParams(divP);
            div.setBackgroundColor(Color.parseColor("#EDE8F8"));
            col.addView(div);

            TextView lblExpl = new TextView(this);
            lblExpl.setText("💡 EXPLANATION");
            lblExpl.setTextSize(9f);
            lblExpl.setTextColor(Color.parseColor("#3A0CA3"));
            lblExpl.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            lblExpl.setLetterSpacing(0.07f);
            LinearLayout.LayoutParams lblP = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lblP.setMargins(0, 0, 0, 6);
            lblExpl.setLayoutParams(lblP);
            col.addView(lblExpl);

            TextView tvExpl = new TextView(this);
            tvExpl.setText("Loading explanation...");
            tvExpl.setTextSize(12f);
            tvExpl.setTextColor(Color.parseColor("#555555"));
            tvExpl.setLineSpacing(0, 1.5f);
            col.addView(tvExpl);

            card.addView(col);
            layoutRelated.addView(card);

            // Fetch explanation from Groq
            final String fQuestion = question;
            final String fCorrect  = corrIdx < choices.length ? choices[corrIdx] : "";
            fetchExplanation(fQuestion, fCorrect, tvExpl);
        }
    }

    /**
     * Calls Groq to get a 1-2 sentence explanation of why the correct answer is correct.
     * Updates the TextView in place when response arrives.
     */
    private void fetchExplanation(String question, String correctAnswer,
                                  TextView tvExpl) {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient.Builder()
                        .connectTimeout(15, TimeUnit.SECONDS)
                        .readTimeout(30,    TimeUnit.SECONDS)
                        .build();

                String prompt =
                        "You are a reading comprehension tutor for Filipino SHS students. "
                                + "In 1-2 simple sentences explain why this answer is correct. "
                                + "Be direct. No intro like 'The correct answer is'.\n\n"
                                + "Question: " + question + "\n"
                                + "Correct answer: " + correctAnswer;

                JSONObject body = new JSONObject();
                body.put("model",       Config.GROQ_MODEL);
                body.put("max_tokens",  100);
                body.put("temperature", 0.3);

                JSONArray messages = new JSONArray();
                JSONObject msg = new JSONObject();
                msg.put("role", "user"); msg.put("content", prompt);
                messages.put(msg);
                body.put("messages", messages);

                Request req = new Request.Builder()
                        .url(Config.GROQ_URL)
                        .addHeader("Authorization", "Bearer " + Config.GROQ_API_KEY)
                        .addHeader("Content-Type",  "application/json")
                        .post(RequestBody.create(body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response res = http.newCall(req).execute();
                String responseStr = res.body() != null ? res.body().string() : "";

                String explanation = new JSONObject(responseStr)
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                        .trim();

                runOnUiThread(() -> tvExpl.setText(explanation));

            } catch (Exception e) {
                runOnUiThread(() ->
                        tvExpl.setText("Correct answer: " + correctAnswer));
            }
        }).start();
    }

    // =========================================================================
    // Feature 4 — Recommended Next Article
    // =========================================================================

    private void loadRelatedArticles() {
        if (layoutRelated == null) return;

        String difficulty = newLevel != null ? newLevel : articleDifficulty;
        if (difficulty == null) difficulty = "Easy";
        final String fDiff = difficulty;

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                Request req = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/articles"
                                + "?difficulty=eq." + fDiff
                                + "&id=neq." + (articleId != null ? articleId : "")
                                + "&select=id,title,type,difficulty,read_time_mins,body"
                                + "&limit=1"
                                + "&order=created_at.desc")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response res = http.newCall(req).execute();
                JSONArray arr = new JSONArray(
                        res.body() != null ? res.body().string() : "[]");
                if (arr.length() == 0) return;

                JSONObject article = arr.getJSONObject(0);
                String id       = article.optString("id");
                String title    = article.optString("title");
                String type     = article.optString("type");
                String diff     = article.optString("difficulty");
                int    readTime = article.optInt("read_time_mins", 5);
                String body     = article.optString("body", "");

                runOnUiThread(() -> {
                    layoutRelated.setVisibility(View.VISIBLE);

                    TextView nextHdr = new TextView(this);
                    nextHdr.setText("📚  Recommended Next Article");
                    nextHdr.setTextSize(15f);
                    nextHdr.setTextColor(Color.WHITE);
                    nextHdr.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                    LinearLayout.LayoutParams nhp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT);
                    nhp.setMargins(0, 24, 0, 12);
                    nextHdr.setLayoutParams(nhp);
                    layoutRelated.addView(nextHdr);
                    layoutRelated.addView(buildRelatedCard(id, title, type, diff, readTime, body));
                });

            } catch (Exception e) {
                Log.e(TAG, "Related articles: " + e.getMessage());
            }
        }).start();
    }

    private View buildRelatedCard(String id, String title, String type,
                                  String difficulty, int readTime, String body) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, 10);
        card.setLayoutParams(cp);
        card.setRadius(28f);
        card.setCardElevation(0f);
        card.setStrokeColor(Color.parseColor("#EDE8F8"));
        card.setStrokeWidth(3);
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        View bar = new View(this);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(10,
                LinearLayout.LayoutParams.MATCH_PARENT);
        bar.setMinimumHeight(140);
        int barColor;
        switch (difficulty.toLowerCase()) {
            case "hard":   barColor = Color.parseColor("#EF4444"); break;
            case "medium": barColor = Color.parseColor("#7B2FBE"); break;
            default:       barColor = Color.parseColor("#F59E0B"); break;
        }
        bar.setBackgroundColor(barColor);
        row.addView(bar, bp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        colp.setMargins(28, 20, 20, 20);
        col.setLayoutParams(colp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(12f);
        tvTitle.setTextColor(Color.parseColor("#1A1A2E"));
        tvTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvTitle.setLineSpacing(0, 1.3f);
        col.addView(tvTitle);

        TextView tvMeta = new TextView(this);
        tvMeta.setText(type + "  ·  ~" + readTime + " min");
        tvMeta.setTextSize(10f);
        tvMeta.setTextColor(Color.parseColor("#8A7AA0"));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        mp.topMargin = 4;
        tvMeta.setLayoutParams(mp);
        col.addView(tvMeta);
        row.addView(col);

        String badgeText; int badgeColor; int badgeBg;
        switch (difficulty.toLowerCase()) {
            case "hard":
                badgeText = "HARD"; badgeColor = Color.parseColor("#DC2626");
                badgeBg = R.drawable.bg_badge_red; break;
            case "medium":
                badgeText = "MED"; badgeColor = Color.parseColor("#7B2FBE");
                badgeBg = R.drawable.bg_badge_purple; break;
            default:
                badgeText = "EASY"; badgeColor = Color.parseColor("#D97706");
                badgeBg = R.drawable.bg_badge_yellow; break;
        }

        TextView tvBadge = new TextView(this);
        tvBadge.setText(badgeText);
        tvBadge.setTextSize(9f);
        tvBadge.setTextColor(badgeColor);
        tvBadge.setBackgroundResource(badgeBg);
        tvBadge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvBadge.setPadding(20, 8, 20, 8);
        LinearLayout.LayoutParams bdgp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        bdgp.setMargins(0, 0, 24, 0);
        tvBadge.setLayoutParams(bdgp);
        row.addView(tvBadge);
        card.addView(row);

        card.setOnClickListener(v -> {
            Intent intent = new Intent(this, ReadingQuizActivity.class);
            intent.putExtra("article_id",         id);
            intent.putExtra("article_title",      title);
            intent.putExtra("article_body",       body);
            intent.putExtra("article_type",       type);
            intent.putExtra("article_difficulty", difficulty);
            startActivity(intent);
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
            finish();
        });

        return card;
    }

    // =========================================================================
    // Feature 5 — Share Score
    // =========================================================================

    private void shareScore() {
        String shareText = "I scored " + score + "% on the BASA reading quiz!\n"
                + "Article: " + (articleTitle != null ? articleTitle : "") + "\n"
                + "Correct: " + correct + "/" + total + "\n"
                + "New Level: " + (newLevel != null ? newLevel : "") + "\n\n"
                + "#BASA #ReadingComprehension";

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareText);
        startActivity(Intent.createChooser(shareIntent, "Share your score"));
    }

    // =========================================================================
    // Supabase — Save Result + Update Student
    // =========================================================================

    private void saveResultToSupabase() {
        if (accessToken.isEmpty() || userId.isEmpty()) return;

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                // INSERT quiz result
                JSONObject resultBody = new JSONObject();
                resultBody.put("student_id",   userId);
                resultBody.put("article_id",   articleId != null ? articleId : "");
                resultBody.put("score",        score);
                resultBody.put("correct",      correct);
                resultBody.put("total",        total);
                resultBody.put("time_seconds", timeSecs);

                http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/quiz_results")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .post(RequestBody.create(resultBody.toString(),
                                MediaType.parse("application/json")))
                        .build()).execute();

                boolean isPostTest = getIntent().getBooleanExtra("is_posttest", false);

                if (isPostTest) {
                    // Fetch pre-test score
                    Request pretestReq = new Request.Builder()
                            .url(Config.SUPABASE_URL
                                    + "/rest/v1/diagnostic_tests"
                                    + "?student_id=eq." + userId
                                    + "&test_type=eq.pretest"
                                    + "&select=score"
                                    + "&order=created_at.desc"
                                    + "&limit=1")
                            .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                            .addHeader("Authorization", "Bearer " + accessToken)
                            .build();

                    Response pretestRes = http.newCall(pretestReq).execute();
                    JSONArray arr = new JSONArray(
                            pretestRes.body() != null
                                    ? pretestRes.body().string() : "[]");

                    int pretestScore = arr.length() > 0
                            ? arr.getJSONObject(0).optInt("score", 0)
                            : 0;

                    final int fPretest = pretestScore;
                    runOnUiThread(() -> showPostTestComparison(fPretest, score));
                }

                // Fetch current streak
                Response streakRes = http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?id=eq." + userId
                                + "&select=streak")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build()).execute();

                int currentStreak = 0;
                if (streakRes.isSuccessful() && streakRes.body() != null) {
                    JSONArray arr = new JSONArray(streakRes.body().string());
                    if (arr.length() > 0)
                        currentStreak = arr.getJSONObject(0).optInt("streak", 0);
                }

                int newStreak = currentStreak + 1;

                // UPDATE student level + streak
                JSONObject updateBody = new JSONObject();
                updateBody.put("level",  newLevel);

                http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?id=eq." + userId)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .patch(RequestBody.create(updateBody.toString(),
                                MediaType.parse("application/json")))
                        .build()).execute();

                // Mark today for streak reminder
                getSharedPreferences("basa_streak", MODE_PRIVATE)
                        .edit()
                        .putString("last_read_date",
                                new java.text.SimpleDateFormat(
                                        "yyyy-MM-dd", java.util.Locale.US)
                                        .format(new java.util.Date()))
                        .apply();

                final int fStreak = newStreak;
                runOnUiThread(() -> showStreakUpdate(fStreak));

            } catch (Exception e) {
                Log.e(TAG, "Supabase error: " + e.getMessage());
            }
        }).start();
    }

    private void showPostTestComparison(int pretestScore, int posttestScore) {
        if (layoutRelated == null) return;

        int improvement = posttestScore - pretestScore;
        String message;
        int bgColor, textColor;

        if (improvement > 0) {
            message = "📈 Improvement: +" + improvement + "% (Pre: " + pretestScore
                    + "% → Post: " + posttestScore + "%)";
            bgColor = 0xFFE8F5E9;  // Light green
            textColor = 0xFF2E7D32;  // Dark green
        } else if (improvement == 0) {
            message = "➡️ Same as pretest (" + pretestScore + "%)";
            bgColor = 0xFFFFF8E1;  // Light yellow
            textColor = 0xFFF57F17;  // Dark yellow
        } else {
            message = "📉 Change: " + improvement + "% (Pre: " + pretestScore
                    + "% → Post: " + posttestScore + "%)";
            bgColor = 0xFFFFEBEE;  // Light red
            textColor = 0xFFB71C1C;  // Dark red
        }

        MaterialCardView banner = new MaterialCardView(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, 12);
        banner.setLayoutParams(p);
        banner.setRadius(20f);
        banner.setCardElevation(0f);
        banner.setCardBackgroundColor(bgColor);

        TextView tv = new TextView(this);
        tv.setText(message);
        tv.setTextSize(13f);
        tv.setTextColor(textColor);
        tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tv.setPadding(40, 28, 40, 28);
        tv.setLineSpacing(0, 1.4f);
        banner.addView(tv);

        layoutRelated.setVisibility(View.VISIBLE);
        layoutRelated.addView(banner, 1);  // Add after the first comparison banner
    }

    // =========================================================================
    // Click Listeners
    // =========================================================================

    // =========================================================================
// Adaptive Difficulty Engine
// =========================================================================

    private void applyAdaptiveDifficultyAndAssignNext() {
        int    score        = getIntent().getIntExtra("score", 0);
        String articleId    = getIntent().getStringExtra("article_id");
        String currentLevel = getIntent().getStringExtra("article_difficulty");
        boolean quizPassed  = getIntent().getBooleanExtra("quiz_passed", false);
        boolean readDone    = getIntent().getBooleanExtra("read_completed", false);

        // Only adapt if the student actually completed and passed
        if (!quizPassed || !readDone) return;

        // Determine new level
        String newLevel;
        String levelMessage;
        if (score >= 80) {
            newLevel      = promoteLevel(currentLevel);
            levelMessage  = newLevel.equals(currentLevel)
                    ? "🏆 You're already at the highest level — keep it up!"
                    : "🎉 Promoted to " + newLevel + " level!";
        } else if (score >= 60) {
            newLevel     = currentLevel;
            levelMessage = "👍 Maintaining " + newLevel + " level.";
        } else {
            newLevel     = demoteLevel(currentLevel);
            levelMessage = "📚 Let's practice more at " + newLevel + " level.";
        }

        SharedPreferences prefs =
                getSharedPreferences("basa_session", MODE_PRIVATE);
        String accessToken = prefs.getString("access_token", "");
        String userId      = prefs.getString("user_id",      "");

        final String fNewLevel     = newLevel;
        final String fLevelMessage = levelMessage;

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                // ── 1. Update student level ───────────────────────────────────────
                JSONObject levelPatch = new JSONObject();
                levelPatch.put("level", fNewLevel);

                http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?id=eq." + userId)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .patch(RequestBody.create(levelPatch.toString(),
                                MediaType.parse("application/json")))
                        .build()).execute();

                // ── 2. Get all completed article IDs ──────────────────────────────
                Response completedResp = http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/article_completions"
                                + "?student_id=eq." + userId
                                + "&select=article_id")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build()).execute();

                JSONArray completedArr = new JSONArray(
                        completedResp.body() != null
                                ? completedResp.body().string() : "[]");

                StringBuilder exclusions = new StringBuilder("diagnostic");
                for (int i = 0; i < completedArr.length(); i++) {
                    exclusions.append(",");
                    exclusions.append(completedArr.getJSONObject(i)
                            .optString("article_id"));
                }

                // ── 3. Check if posttest should be triggered ──────────────────────
                // Count total articles at this level
                Response totalResp = http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/articles"
                                + "?difficulty=eq." + fNewLevel
                                + "&select=id"
                                + "&id=not.in.(diagnostic)")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build()).execute();

                JSONArray allAtLevel = new JSONArray(
                        totalResp.body() != null
                                ? totalResp.body().string() : "[]");

                // Count how many at this level are completed
                int completedAtLevel = 0;
                for (int i = 0; i < completedArr.length(); i++) {
                    for (int j = 0; j < allAtLevel.length(); j++) {
                        if (completedArr.getJSONObject(i)
                                .optString("article_id")
                                .equals(allAtLevel.getJSONObject(j)
                                        .optString("id"))) {
                            completedAtLevel++;
                        }
                    }
                }

                // Check total articles across ALL levels
                Response allResp = http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/articles"
                                + "?select=id"
                                + "&id=not.in.(diagnostic)")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build()).execute();

                int totalArticles   = new JSONArray(
                        allResp.body() != null
                                ? allResp.body().string() : "[]").length();
                int totalCompleted  = completedArr.length();

                // All articles done → trigger posttest
                if (totalCompleted >= totalArticles && totalArticles > 0) {
                    runOnUiThread(() -> triggerPosttest(fLevelMessage));
                    return;
                }

                // ── 4. Fetch random unread article at new level ───────────────────
                String nextUrl = Config.SUPABASE_URL
                        + "/rest/v1/articles"
                        + "?difficulty=eq." + fNewLevel
                        + "&id=not.in.(" + exclusions + ")"
                        + "&select=id,title,body,type,difficulty"
                        + "&order=sort_order.asc,created_at.asc";

                Response nextResp = http.newCall(new Request.Builder()
                        .url(nextUrl)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build()).execute();

                JSONArray available = new JSONArray(
                        nextResp.body() != null
                                ? nextResp.body().string() : "[]");

                if (available.length() == 0) {
                    // No more unread at this level — go home
                    runOnUiThread(() -> showNoMoreArticlesDialog(fNewLevel,
                            fLevelMessage));
                    return;
                }

                // Pick randomly
                int pick = (int) (Math.random() * available.length());
                JSONObject next = available.getJSONObject(pick);

                final String nextId         = next.optString("id");
                final String nextTitle      = next.optString("title");
                final String nextBody       = next.optString("body");
                final String nextType       = next.optString("type");
                final String nextDifficulty = next.optString("difficulty");

                // ── 5. Assign next article to student ─────────────────────────────
                JSONObject assignPatch = new JSONObject();
                assignPatch.put("assigned_article_id", nextId);

                http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?id=eq." + userId)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .patch(RequestBody.create(assignPatch.toString(),
                                MediaType.parse("application/json")))
                        .build()).execute();

                runOnUiThread(() ->
                        showNextArticleDialog(fLevelMessage, nextId, nextTitle,
                                nextBody, nextType, nextDifficulty));

            } catch (Exception e) {
                runOnUiThread(this::goToHome);
            }
        }).start();
    }

// ── Level helpers ─────────────────────────────────────────────────────────────

    private String promoteLevel(String current) {
        if (current == null) return "Medium";
        switch (current.toLowerCase()) {
            case "easy":   return "Medium";
            case "medium": return "Hard";
            default:       return "Hard";
        }
    }

    private String demoteLevel(String current) {
        if (current == null) return "Easy";
        switch (current.toLowerCase()) {
            case "hard":   return "Medium";
            case "medium": return "Easy";
            default:       return "Easy";
        }
    }

// ── Dialogs ───────────────────────────────────────────────────────────────────

    private void showNextArticleDialog(String levelMsg,
                                       String nextId, String nextTitle,
                                       String nextBody, String nextType,
                                       String nextDifficulty) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Next Article Assigned!")
                .setMessage(levelMsg + "\n\nYour next article:\n\"" + nextTitle + "\"")
                .setPositiveButton("Read Now →", (d, w) -> {
                    Intent intent = new Intent(this, ReadingQuizActivity.class);
                    intent.putExtra("article_id",         nextId);
                    intent.putExtra("article_title",      nextTitle);
                    intent.putExtra("article_body",        nextBody);
                    intent.putExtra("article_type",        nextType);
                    intent.putExtra("article_difficulty",  nextDifficulty);
                    intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(intent);
                    overridePendingTransition(
                            android.R.anim.slide_in_left, android.R.anim.fade_out);
                    finish();
                })
                .setNegativeButton("Go to Home", (d, w) -> goToHome())
                .setCancelable(false)
                .show();
    }

    private void showNoMoreArticlesDialog(String level, String levelMsg) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Level Complete! 🎉")
                .setMessage(levelMsg + "\n\nYou've read all available "
                        + level + " articles. Check back soon for more!")
                .setPositiveButton("Go to Home", (d, w) -> goToHome())
                .setCancelable(false)
                .show();
    }

    private void triggerPosttest(String levelMsg) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("🎓 All Articles Complete!")
                .setMessage(levelMsg + "\n\nAmazing! You've completed all "
                        + "reading articles. Time for the post-test to "
                        + "measure your improvement!")
                .setPositiveButton("Take Post-Test →", (d, w) -> {
                    Intent intent = new Intent(this, DiagnosticTestActivity.class);
                    intent.putExtra("is_posttest", true);
                    intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(intent);
                    overridePendingTransition(
                            android.R.anim.fade_in, android.R.anim.fade_out);
                    finish();
                })
                .setNegativeButton("Later", (d, w) -> goToHome())
                .setCancelable(false)
                .show();
    }

    private void goToHome() {
        Intent intent = new Intent(this, home_page.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
    private void setClickListeners() {

        btnNextArticle.setOnClickListener(v -> {
            Intent intent = new Intent(this, ArticleListActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
            finish();
        });

        btnBackHome.setOnClickListener(v -> {
            Intent intent = new Intent(this, home_page.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            overridePendingTransition(
                    android.R.anim.fade_in, android.R.anim.slide_out_right);
            finish();
        });

        // Share button — wire up if present in layout
        View btnShare = findViewById(R.id.btnShare);
        if (btnShare != null)
            btnShare.setOnClickListener(v -> shareScore());
    }
}