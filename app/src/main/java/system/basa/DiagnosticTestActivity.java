package system.basa;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class DiagnosticTestActivity extends AppCompatActivity {

    // ─── Mode ─────────────────────────────────────────────────────────────────
    private boolean isPostTest = false; // set by Intent extra "is_posttest"

    // ─── Views ────────────────────────────────────────────────────────────────
    private android.widget.ScrollView layoutIntro;
    private androidx.constraintlayout.widget.ConstraintLayout layoutQuiz;
    private LinearLayout layoutLoading;
    private TextView       txtIntroTitle, txtIntroBody;
    private MaterialButton btnStartTest;
    private TextView       txtQuestionCounter, txtTimer, txtQuestion;
    private LinearLayout   choiceA, choiceB, choiceC, choiceD;
    private TextView       txtChoiceA, txtChoiceB, txtChoiceC, txtChoiceD;
    private MaterialButton btnNext;
    private ProgressBar    progressBar;

    // ─── Quiz data ────────────────────────────────────────────────────────────
    private final List<String>   questionTexts   = new ArrayList<>();
    private final List<String[]> questionChoices = new ArrayList<>();
    private final List<Integer>  correctIndexes  = new ArrayList<>();

    // ─── State ────────────────────────────────────────────────────────────────
    private int            currentQuestion = 0;
    private int            totalQuestions  = 0;
    private int            correctAnswers  = 0;
    private int            selectedAnswer  = -1;
    private CountDownTimer countDownTimer;

    // ─── Session ──────────────────────────────────────────────────────────────
    private String accessToken = "";
    private String userId      = "";

    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(0xFF3A0CA3);
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        setContentView(R.layout.activity_diagnostic_test);

        isPostTest = getIntent().getBooleanExtra("is_posttest", false);

        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        accessToken = prefs.getString("access_token", "");
        userId      = prefs.getString("user_id",      "");

        initViews();
        showIntroScreen();
        fetchDiagnosticQuestions();

    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
    }

    // =========================================================================
    // View Binding
    // =========================================================================

    private void initViews() {
        layoutIntro   = findViewById(R.id.layoutIntro);   // ScrollView
        layoutQuiz    = findViewById(R.id.layoutQuiz);    // ConstraintLayout
        layoutLoading = findViewById(R.id.layoutLoading);
        txtIntroTitle      = findViewById(R.id.txtIntroTitle);
        txtIntroBody       = findViewById(R.id.txtIntroBody);
        btnStartTest       = findViewById(R.id.btnStartTest);
        txtQuestionCounter = findViewById(R.id.txtQuestionCounter);
        txtTimer           = findViewById(R.id.txtTimer);
        txtQuestion        = findViewById(R.id.txtQuestion);
        choiceA            = findViewById(R.id.choiceA);
        choiceB            = findViewById(R.id.choiceB);
        choiceC            = findViewById(R.id.choiceC);
        choiceD            = findViewById(R.id.choiceD);
        txtChoiceA         = findViewById(R.id.txtChoiceA);
        txtChoiceB         = findViewById(R.id.txtChoiceB);
        txtChoiceC         = findViewById(R.id.txtChoiceC);
        txtChoiceD         = findViewById(R.id.txtChoiceD);
        btnNext            = findViewById(R.id.btnNext);
        progressBar        = findViewById(R.id.progressBar);
    }

    // =========================================================================
    // Intro Screen
    // =========================================================================

    private void showIntroScreen() {
        layoutIntro.setVisibility(View.VISIBLE);
        layoutQuiz.setVisibility(View.GONE);
        layoutLoading.setVisibility(View.GONE);

        if (isPostTest) {
            txtIntroTitle.setText("📋 Post-Test");
            txtIntroBody.setText(
                    "You've completed all your reading sessions! "
                            + "Take this post-test to measure how much your "
                            + "reading comprehension has improved.\n\n"
                            + "• 10 questions\n"
                            + "• 90 seconds per question\n"
                            + "• Answer as best you can!");
            btnStartTest.setText("Begin Post-Test →");
        } else {
            txtIntroTitle.setText("📊 Reading Level Assessment");
            txtIntroBody.setText(
                    "Welcome to BASA! Before you start reading, we need "
                            + "to find your current reading level so we can assign "
                            + "the right articles for you.\n\n"
                            + "• 10 questions\n"
                            + "• 90 seconds per question\n"
                            + "• Answer honestly — no pressure!");
            btnStartTest.setText("Begin Assessment →");
        }

        // Disable start until questions load
        btnStartTest.setEnabled(false);
        btnStartTest.setAlpha(0.5f);
        btnStartTest.setText("Loading questions...");

        btnStartTest.setOnClickListener(v -> startQuiz());
    }

    private void startQuiz() {
        if (totalQuestions == 0 || questionTexts.isEmpty()) {
            android.widget.Toast.makeText(this,
                    "Questions not loaded yet. Please wait...",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }

        layoutIntro.setVisibility(View.GONE);
        layoutQuiz.setVisibility(View.VISIBLE);
        currentQuestion = 0;
        correctAnswers = 0;
        selectedAnswer = -1;
        loadQuestion(0);
    }

    // =========================================================================
    // Fetch Questions
    // =========================================================================

    private void fetchDiagnosticQuestions() {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();
                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/questions"
                                + "?article_id=eq.diagnostic"
                                + "&select=question_text,choice_a,choice_b,"
                                + "choice_c,choice_d,correct_index"
                                + "&order=id.asc"
                                + "&limit=10")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response response = http.newCall(request).execute();
                String bodyStr = response.body() != null
                        ? response.body().string() : "[]";

                JSONArray arr = new JSONArray(bodyStr);

                // Clear existing data
                questionTexts.clear();
                questionChoices.clear();
                correctIndexes.clear();

                for (int i = 0; i < arr.length(); i++) {
                    JSONObject q = arr.getJSONObject(i);
                    questionTexts.add(q.optString("question_text"));
                    questionChoices.add(new String[]{
                            q.optString("choice_a"),
                            q.optString("choice_b"),
                            q.optString("choice_c"),
                            q.optString("choice_d")
                    });
                    correctIndexes.add(q.optInt("correct_index", 0));
                }

                totalQuestions = questionTexts.size();

                runOnUiThread(() -> {
                    if (totalQuestions > 0) {
                        btnStartTest.setEnabled(true);
                        btnStartTest.setAlpha(1f);
                        if (isPostTest) {
                            btnStartTest.setText("Begin Post-Test →");
                        } else {
                            btnStartTest.setText("Begin Assessment →");
                        }
                    } else {
                        btnStartTest.setText("No questions available");
                        btnStartTest.setEnabled(false);
                        android.widget.Toast.makeText(
                                DiagnosticTestActivity.this,
                                "Failed to load questions. Please check your connection.",
                                android.widget.Toast.LENGTH_LONG).show();
                    }
                });

            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    btnStartTest.setText("Error loading questions");
                    btnStartTest.setEnabled(false);
                    android.widget.Toast.makeText(
                            DiagnosticTestActivity.this,
                            "Error: " + e.getMessage(),
                            android.widget.Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    // =========================================================================
    // Quiz Logic
    // =========================================================================

    private void loadQuestion(int index) {
        selectedAnswer = -1;
        btnNext.setEnabled(false);

        txtQuestionCounter.setText(
                "Question " + (index + 1) + " of " + totalQuestions);

        if (progressBar != null)
            progressBar.setProgress((int) ((index / (float) totalQuestions) * 100));

        txtQuestion.setText(questionTexts.get(index));

        String[] choices = questionChoices.get(index);
        txtChoiceA.setText(choices[0]);
        txtChoiceB.setText(choices[1]);
        txtChoiceC.setText(choices[2]);
        txtChoiceD.setText(choices[3]);

        btnNext.setText(index == totalQuestions - 1 ? "Submit" : "Next →");

        resetChoiceColors();
        startTimer(90);

        LinearLayout[] layouts = {choiceA, choiceB, choiceC, choiceD};
        for (int i = 0; i < layouts.length; i++) {
            final int idx = i;
            layouts[i].setOnClickListener(v -> {
                selectedAnswer = idx;
                resetChoiceColors();
                layouts[idx].setBackgroundResource(R.drawable.bg_choice_selected);
                btnNext.setEnabled(true);
            });
        }

        btnNext.setOnClickListener(v -> {
            stopTimer();
            revealAnswer(layouts);
            btnNext.setEnabled(false);

            btnNext.postDelayed(() -> {
                if (selectedAnswer >= 0
                        && selectedAnswer == correctIndexes.get(currentQuestion)) {
                    correctAnswers++;
                }
                currentQuestion++;
                if (currentQuestion < totalQuestions) {
                    loadQuestion(currentQuestion);
                } else {
                    finishTest();
                }
            }, 800);
        });
    }

    private void revealAnswer(LinearLayout[] layouts) {
        int correct = correctIndexes.get(currentQuestion);
        for (int i = 0; i < layouts.length; i++) {
            if (i == correct)
                layouts[i].setBackgroundColor(Color.parseColor("#E8F5E9"));
            else if (i == selectedAnswer)
                layouts[i].setBackgroundColor(Color.parseColor("#FFEBEE"));
        }
    }

    private void resetChoiceColors() {
        choiceA.setBackgroundResource(R.drawable.bg_choice_default);
        choiceB.setBackgroundResource(R.drawable.bg_choice_default);
        choiceC.setBackgroundResource(R.drawable.bg_choice_default);
        choiceD.setBackgroundResource(R.drawable.bg_choice_default);
    }

    // =========================================================================
    // Finish Test
    // =========================================================================

    private void finishTest() {
        stopTimer();

        int score = totalQuestions > 0
                ? (int) ((correctAnswers / (float) totalQuestions) * 100) : 0;

        // Determine level from score
        String level;
        if (score >= 80)      level = "Hard";
        else if (score >= 60) level = "Medium";
        else                  level = "Easy";

        // Show loading while saving
        layoutQuiz.setVisibility(View.GONE);
        layoutLoading.setVisibility(View.VISIBLE);

        if (isPostTest) {
            savePosttestAndFinish(score);
            fetchPretestScoreForComparison(score);  // ← MOVED HERE
        } else {
            savePretestAndAssignFirstArticle(score, level);
        }
    }

    // =========================================================================
    // Save Pretest + Assign First Article
    // =========================================================================

    private void savePretestAndAssignFirstArticle(int score, String level) {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                // ── 1. Save pretest result ────────────────────────────────────
                JSONObject testBody = new JSONObject();
                testBody.put("student_id", userId);
                testBody.put("test_type",  "pretest");
                testBody.put("score",      score);

                http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/diagnostic_tests")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",
                                "resolution=merge-duplicates,return=minimal")
                        .post(RequestBody.create(testBody.toString(),
                                MediaType.parse("application/json")))
                        .build()).execute();

                // ── 2. Update student level + mark pretest done ───────────────
                JSONObject studentPatch = new JSONObject();
                studentPatch.put("level",            level);
                studentPatch.put("has_taken_pretest", true);

                http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?id=eq." + userId)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .patch(RequestBody.create(studentPatch.toString(),
                                MediaType.parse("application/json")))
                        .build()).execute();

                // ── 3. Fetch random first article at this level ───────────────
                String firstArticleId = fetchRandomUnreadArticle(http, level);

                if (firstArticleId != null) {
                    // ── 4. Save assigned article ──────────────────────────────
                    JSONObject assignPatch = new JSONObject();
                    assignPatch.put("assigned_article_id", firstArticleId);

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
                }

                // ADD THIS: Update the local session so the app reacts immediately
                getSharedPreferences("basa_session", MODE_PRIVATE).edit()
                        .putString("current_level", level)
                        .putBoolean("has_taken_pretest", true)
                        .putInt("pretest_score", score)
                        .apply();

                runOnUiThread(this::goToHome);

            } catch (Exception e) {
                runOnUiThread(this::goToHome);
            }
        }).start();
    }

    // =========================================================================
    // Save Posttest
    // =========================================================================

    private void savePosttestAndFinish(int score) {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                JSONObject testBody = new JSONObject();
                testBody.put("student_id", userId);
                testBody.put("test_type",  "posttest");
                testBody.put("score",      score);

                http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/diagnostic_tests")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",
                                "resolution=merge-duplicates,return=minimal")
                        .post(RequestBody.create(testBody.toString(),
                                MediaType.parse("application/json")))
                        .build()).execute();

                JSONObject patch = new JSONObject();
                patch.put("has_taken_posttest", true);

                http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?id=eq." + userId)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .patch(RequestBody.create(patch.toString(),
                                MediaType.parse("application/json")))
                        .build()).execute();

                runOnUiThread(() -> showPosttestResult(score));

            } catch (Exception e) {
                runOnUiThread(this::goToHome);
            }
        }).start();
    }

    private void fetchPretestScoreForComparison(int posttestScore) {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();
                Response res = http.newCall(new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/diagnostic_tests"
                                + "?student_id=eq." + userId
                                + "&test_type=eq.pretest"
                                + "&select=score"
                                + "&limit=1")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build()).execute();

                JSONArray arr = new JSONArray(
                        res.body() != null ? res.body().string() : "[]");

                int pretestScore = arr.length() > 0
                        ? arr.getJSONObject(0).optInt("score", -1) : -1;

                final int fPre = pretestScore;
                runOnUiThread(() -> {
                    if (fPre >= 0) {
                        PostTestComparisonDialog.show(this, fPre, posttestScore);
                    }
                });
            } catch (Exception ignored) {}
        }).start();
    }
    private void showPosttestResult(int score) {
        layoutLoading.setVisibility(View.GONE);
        layoutIntro.setVisibility(View.VISIBLE);

        txtIntroTitle.setText("🎓 Post-Test Complete!");
        txtIntroBody.setText(
                "Your post-test score: " + score + "%\n\n"
                        + "Thank you for completing the BASA reading program! "
                        + "Your teacher will review your pre-test and post-test "
                        + "results to evaluate your progress.");
        btnStartTest.setText("Go to Home");
        btnStartTest.setEnabled(true);
        btnStartTest.setAlpha(1f);

        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        int pretestScore = prefs.getInt("pretest_score", -1);
        if (pretestScore >= 0) {
            PostTestComparisonDialog.show(this, pretestScore, score);
        }

        btnStartTest.setOnClickListener(v -> goToHome());  // ← already calls goToHome()
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    /**
     * Fetches a random unread article at the given difficulty level.
     * Excludes already-completed articles.
     * Returns the article ID or null if none available.
     */
    private String fetchRandomUnreadArticle(OkHttpClient http, String level)
            throws Exception {

        // Get completed article IDs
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

        StringBuilder exclusions = new StringBuilder();
        for (int i = 0; i < completedArr.length(); i++) {
            if (i > 0) exclusions.append(",");
            exclusions.append(completedArr.getJSONObject(i)
                    .optString("article_id"));
        }

        // Always exclude the diagnostic article itself
        if (exclusions.length() > 0) exclusions.append(",");
        exclusions.append("diagnostic");

        String url = Config.SUPABASE_URL
                + "/rest/v1/articles"
                + "?difficulty=eq." + level
                + "&id=not.in.(" + exclusions + ")"
                + "&select=id"
                + "&order=sort_order.asc,created_at.asc";

        Response artResp = http.newCall(new Request.Builder()
                .url(url)
                .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer " + accessToken)
                .build()).execute();

        JSONArray articles = new JSONArray(
                artResp.body() != null ? artResp.body().string() : "[]");

        if (articles.length() == 0) return null;

        // Pick randomly from the unread articles
        int randomIndex = (int) (Math.random() * articles.length());
        return articles.getJSONObject(randomIndex).optString("id");
    }

    private void goToHome() {
        Intent intent = new Intent(this, home_page.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        // Optional: pass the posttest flag if needed downstream
        // intent.putExtra("is_posttest", isPostTest);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    // =========================================================================
    // Timer
    // =========================================================================

    private void startTimer(int seconds) {
        stopTimer();
        countDownTimer = new CountDownTimer(seconds * 1000L, 1000) {
            public void onTick(long ms) {
                long s = ms / 1000;
                txtTimer.setText(String.format("⏱ %02d:%02d", s / 60, s % 60));
                txtTimer.setTextColor(s <= 10
                        ? Color.parseColor("#FF5252")
                        : Color.parseColor("#3A0CA3"));
            }

            public void onFinish() {
                // Time's up — count as wrong, move on
                currentQuestion++;
                if (currentQuestion < totalQuestions)
                    loadQuestion(currentQuestion);
                else
                    finishTest();
            }
        }.start();
    }

    private void stopTimer() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }
    }
}