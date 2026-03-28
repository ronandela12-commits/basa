package system.basa;

import static system.basa.ProactiveVocabularyPreview.fetchDefinition;
import static system.basa.ProactiveVocabularyPreview.saveWordToVocabularyOnline;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.ViewFlipper;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import system.basa.managers.ArticleContextManager;


public class ReadingQuizActivity extends AppCompatActivity {

    // ─── Reading view ─────────────────────────────────────────────────────────
    private TextView       txtArticleTitle, txtFullTitle, txtArticleBody;
    private TextView       txtDifficultyBadge, txtArticleType, txtReadTime;
    private MaterialButton btnStartQuiz;
    private ProgressBar    progressArticle;
    private ViewFlipper    viewFlipper;
    private ImageButton    btnBack;

    // ─── Quiz view ────────────────────────────────────────────────────────────
    private TextView       txtQuestionCounter, txtTimer, txtQuestion;
    private LinearLayout   choiceA, choiceB, choiceC, choiceD;
    private TextView       txtChoiceA, txtChoiceB, txtChoiceC, txtChoiceD;
    private MaterialButton btnNext;
    private LinearLayout   layoutQuizDots;

    // ─── Article data from Intent ─────────────────────────────────────────────
    private String articleId;
    private String articleTitle;
    private String articleBody;
    private String articleType;
    private String articleDifficulty;

    // ─── Quiz data from Supabase ──────────────────────────────────────────────
    private List<String>   questionTexts   = new ArrayList<>();
    private List<String[]> questionChoices = new ArrayList<>();
    private List<Integer>  correctIndexes  = new ArrayList<>();
    private List<Integer> studentAnswersList = new ArrayList<>();

    // ─── Quiz state ───────────────────────────────────────────────────────────
    private int            currentQuestion = 0;
    private int            totalQuestions  = 0;
    private int            correctAnswers  = 0;
    private int            selectedAnswer  = -1;
    private boolean isBookmarked = false;

    private CountDownTimer countDownTimer;

    // ─── Time tracking ────────────────────────────────────────────────────────
    private long quizStartTimeMs = 0;

    // ─── NEW: Session ─────────────────────────────────────────────────────────
    private String accessToken = "";
    private String userId      = "";

    // ─── NEW: Vocabulary dialog ───────────────────────────────────────────────
    private android.app.Dialog vocabDialog;

    // ─── NEW: Highlight + note ────────────────────────────────────────────────────
    private android.app.Dialog highlightDialog;

    private android.widget.ScrollView scrollReading;

    // ─── NEW: Text-to-speech ──────────────────────────────────────────────────────
    private android.speech.tts.TextToSpeech tts;
    private ImageButton btnTts;
    private boolean     isSpeaking = false;

    private ImageButton  btnReadSettings;
    private ImageButton  btnBookmark;
    private LinearLayout panelReadSettings;
    private ImageButton  btnFontDecrease, btnFontIncrease;
    private TextView     txtFontSize;
    private TextView     btnSpacingNormal, btnSpacingRelax;
    private View         bgWhite, bgCream, bgDark;
    private boolean      settingsVisible = false;
    private int          currentFontSize = 14;

    // ─── NEW: Summary ────────────────────────────────────────────────────────────
    private androidx.cardview.widget.CardView cardSummary;
    private TextView txtSummary;
    private com.google.android.material.floatingactionbutton.FloatingActionButton fabAiTutor;

    private ArticleContextManager articleContextManager = new ArticleContextManager();
    private String pendingHighlightText = null;
    private android.app.Dialog langDialog = null;


    // ─── NEW: Highlight colors + spans ───────────────────────────────────────────
    private android.text.SpannableString spannableBody;
    private java.util.List<HighlightSpan> savedHighlights = new java.util.ArrayList<>();

    static class HighlightSpan {
        int    start, end;
        int    color;
        String text, note;

        HighlightSpan(int start, int end, int color, String text, String note) {
            this.start = start;
            this.end   = end;
            this.color = color;
            this.text  = text;
            this.note  = note;
        }
    }
    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(0xFF7B2FBE);
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        setContentView(R.layout.activity_reading_quiz);

        // ── Get article data from Intent ──────────────────────────────────────
        articleId         = getIntent().getStringExtra("article_id");
        articleTitle      = getIntent().getStringExtra("article_title");
        articleBody       = getIntent().getStringExtra("article_body");
        articleType       = getIntent().getStringExtra("article_type");
        articleDifficulty = getIntent().getStringExtra("article_difficulty");

        // ── NEW: Load session ─────────────────────────────────────────────────
        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        accessToken = prefs.getString("access_token", "");
        userId      = prefs.getString("user_id", "");

        initViews();
        loadArticleUI();
        fetchQuestionsFromSupabase();
        setClickListeners();
        setupReadingProgressBar(); // NEW
        setupBookmark();
        setupReadingSettings();
        fetchArticleSummary(); // NEW
        setupAiTutorFab(); // NEW
        setupTextToSpeech(); // NEW
        setupTouchListener();
        restoreSavedScrollProgress();
// After article body is loaded
        double struggleProbability = system.basa.TextComplexityAnalyzer
                .predictStruggleProbability(
                        articleBody,
                        getSharedPreferences("basa_session", MODE_PRIVATE)
                                .getInt("pretest_score", 0),
                        articleDifficulty);

// If struggle is predicted, show vocabulary preview
        if (struggleProbability > 0.6 && articleBody != null && !articleBody.isEmpty()) {
            // Disable start quiz until they dismiss the vocabulary preview
            btnStartQuiz.setEnabled(false);
            btnStartQuiz.setText("Review Key Words First...");
            btnStartQuiz.setAlpha(0.6f);

            system.basa.ProactiveVocabularyPreview.showPreviewDialog(
                    this,
                    articleBody,
                    articleTitle,
                    accessToken,
                    () -> {
                        // Dismissed — re-enable only if questions already loaded
                        if (totalQuestions > 0) {
                            btnStartQuiz.setEnabled(true);
                            btnStartQuiz.setText("Start Quiz  →");
                            btnStartQuiz.setAlpha(1.0f);
                        }
                        // If questions haven't loaded yet, fetchQuestionsFromSupabase
                        // will enable it when it finishes — no action needed
                    });

            if (articleId != null && articleTitle != null && articleBody != null) {
                articleContextManager.setCurrentArticle(articleId, articleTitle, articleBody);
            }

        }

    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
        if (vocabDialog != null && vocabDialog.isShowing())
            vocabDialog.dismiss();
        if (highlightDialog != null && highlightDialog.isShowing())
            highlightDialog.dismiss();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveReadingProgress();
    }


    @Override
    public void onBackPressed() {
        if (viewFlipper.getDisplayedChild() == 1) {
            showQuitConfirmDialog();
        } else {
            saveReadingProgress(); // ← ADD
            super.onBackPressed();
        }
    }

    // =========================================================================
    // View Binding
    // =========================================================================

    private void initViews() {
        btnBack            = findViewById(R.id.btnBack);
        txtArticleTitle    = findViewById(R.id.txtArticleTitle);
        txtFullTitle       = findViewById(R.id.txtFullTitle);
        txtArticleBody     = findViewById(R.id.txtArticleBody);
        txtDifficultyBadge = findViewById(R.id.txtDifficultyBadge);
        txtArticleType     = findViewById(R.id.txtArticleType);
        txtReadTime        = findViewById(R.id.txtReadTime);
        btnStartQuiz       = findViewById(R.id.btnStartQuiz);
        progressArticle    = findViewById(R.id.progressArticle);
        viewFlipper        = findViewById(R.id.viewFlipper);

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
        layoutQuizDots     = findViewById(R.id.layoutQuizDots);
        scrollReading = findViewById(R.id.scrollReading);

        btnReadSettings   = findViewById(R.id.btnReadSettings);
        btnBookmark       = findViewById(R.id.btnBookmark);
        panelReadSettings = findViewById(R.id.panelReadSettings);
        btnFontDecrease   = findViewById(R.id.btnFontDecrease);
        btnFontIncrease   = findViewById(R.id.btnFontIncrease);
        txtFontSize       = findViewById(R.id.txtFontSize);
        btnSpacingNormal  = findViewById(R.id.btnSpacingNormal);
        btnSpacingRelax   = findViewById(R.id.btnSpacingRelax);
        bgWhite           = findViewById(R.id.bgWhite);
        bgCream           = findViewById(R.id.bgCream);
        bgDark            = findViewById(R.id.bgDark);
        fabAiTutor = findViewById(R.id.fabAiTutor);
        btnTts = findViewById(R.id.btnTts);

    }

    // =========================================================================
    // Article UI
    // =========================================================================

    private void loadArticleUI() {
        if (articleTitle != null)
            txtArticleTitle.setText(articleTitle);

        if (txtFullTitle != null && articleTitle != null)
            txtFullTitle.setText(articleTitle);

        if (articleBody != null && !articleBody.isEmpty()) {
            txtArticleBody.setText(articleBody);
        } else {
            txtArticleBody.setText("Loading article...");
        }

        if (articleDifficulty != null) {
            switch (articleDifficulty.toLowerCase()) {
                case "easy":
                    txtDifficultyBadge.setText("EASY");
                    txtDifficultyBadge.setTextColor(Color.parseColor("#D97706"));
                    txtDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_yellow);
                    break;
                case "hard":
                    txtDifficultyBadge.setText("HARD");
                    txtDifficultyBadge.setTextColor(Color.parseColor("#DC2626"));
                    txtDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_red);
                    break;
                default:
                    txtDifficultyBadge.setText("MED");
                    txtDifficultyBadge.setTextColor(Color.parseColor("#7B2FBE"));
                    txtDifficultyBadge.setBackgroundResource(R.drawable.bg_badge_purple);
                    break;
            }
        }

        if (articleType != null)
            txtArticleType.setText(articleType.toUpperCase());

        btnStartQuiz.setEnabled(false);
        btnStartQuiz.setText("Loading quiz...");
        btnStartQuiz.setAlpha(0.6f);
    }

    // =========================================================================
    // Supabase — Fetch Questions
    // =========================================================================

    private void fetchQuestionsFromSupabase() {
        if (articleId == null || articleId.isEmpty()) {
            runOnUiThread(() -> {
                btnStartQuiz.setText("Start Quiz");
                btnStartQuiz.setEnabled(true);
                btnStartQuiz.setAlpha(1.0f);
            });
            return;
        }

        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        String token = prefs.getString("access_token", "");

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/questions"
                                + "?article_id=eq." + articleId
                                + "&select=question_text,choice_a,choice_b,"
                                + "choice_c,choice_d,correct_index"
                                + "&order=id.asc")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + token)
                        .build();

                Response response = http.newCall(request).execute();
                String bodyStr = response.body() != null
                        ? response.body().string() : "[]";

                JSONArray arr = new JSONArray(bodyStr);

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
                        btnStartQuiz.setText("Start Quiz  →");
                        btnStartQuiz.setEnabled(true);
                        btnStartQuiz.setAlpha(1.0f);
                    } else {
                        btnStartQuiz.setText("No quiz available");
                        btnStartQuiz.setEnabled(false);
                        btnStartQuiz.setAlpha(0.5f);
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    btnStartQuiz.setText("Failed to load quiz");
                    btnStartQuiz.setEnabled(false);
                    btnStartQuiz.setAlpha(0.5f);
                });
            }
        }).start();
    }

    // =========================================================================
    // Click Listeners
    // =========================================================================

    private void setClickListeners() {

        btnBack.setOnClickListener(v -> {
            if (viewFlipper.getDisplayedChild() == 1) {
                showQuitConfirmDialog();
            } else {
                saveReadingProgress(); // ← ADD
                finish();
                overridePendingTransition(
                        android.R.anim.fade_in,
                        android.R.anim.slide_out_right);
            }
        });

        btnStartQuiz.setOnClickListener(v -> {
            saveReadingProgress(); // ← ADD (saves 100% or wherever they are)
            stopSpeaking();
            viewFlipper.setDisplayedChild(1);
            currentQuestion = 0;
            correctAnswers  = 0;
            quizStartTimeMs = System.currentTimeMillis();
            buildQuizDots();
            loadQuestion(0);
            if (fabAiTutor != null) fabAiTutor.hide();
        });

        LinearLayout[] choiceLayouts = {choiceA, choiceB, choiceC, choiceD};
        for (int i = 0; i < choiceLayouts.length; i++) {
            final int idx = i;
            choiceLayouts[i].setOnClickListener(v ->
                    selectAnswer(idx, choiceLayouts));
        }

        btnNext.setOnClickListener(v -> {
            // Record answer once before revealing
            if (currentQuestion >= studentAnswersList.size()) {
                studentAnswersList.add(selectedAnswer);
            } else {
                studentAnswersList.set(currentQuestion, selectedAnswer);
            }

            revealAnswer(choiceLayouts);
            setChoicesEnabled(false);
            btnNext.setEnabled(false);

            btnNext.postDelayed(() -> {
                if (selectedAnswer == correctIndexes.get(currentQuestion)) {
                    correctAnswers++;
                }
                currentQuestion++;
                if (currentQuestion < totalQuestions) {
                    loadQuestion(currentQuestion);
                    setChoicesEnabled(true);
                } else {
                    stopTimer();
                    openResult();
                }
            }, 800);
        });
    }

    // =========================================================================
    // Quiz Logic
    // =========================================================================

    private void loadQuestion(int index) {
        selectedAnswer = -1;
        btnNext.setEnabled(false);

        txtQuestionCounter.setText(
                "Question " + (index + 1) + " of " + totalQuestions);
        txtQuestion.setText(questionTexts.get(index));

        String[] choices = questionChoices.get(index);
        txtChoiceA.setText(choices[0]);
        txtChoiceB.setText(choices[1]);
        txtChoiceC.setText(choices[2]);
        txtChoiceD.setText(choices[3]);

        btnNext.setText(index == totalQuestions - 1 ? "Submit" : "Next");

        resetChoiceColors();
        updateQuizDots(index);
        startTimer(90);

        int pct = (int) ((index / (float) totalQuestions) * 100);
        progressArticle.setProgress(pct);
    }

    private void selectAnswer(int idx, LinearLayout[] choiceLayouts) {
     if (!btnNext.isEnabled() && selectedAnswer != -1) return;
     selectedAnswer = idx;
     resetChoiceColors();
     choiceLayouts[idx].setBackgroundResource(R.drawable.bg_choice_selected);
     btnNext.setEnabled(true);
    }

    private void revealAnswer(LinearLayout[] choiceLayouts) {
        int correct = correctIndexes.get(currentQuestion);
        for (int i = 0; i < choiceLayouts.length; i++) {
            if (i == correct) {
                choiceLayouts[i].setBackgroundColor(Color.parseColor("#E8F5E9"));
            } else if (i == selectedAnswer) {
                choiceLayouts[i].setBackgroundColor(Color.parseColor("#FFEBEE"));
            }
        }
        stopTimer();
    }

    private void resetChoiceColors() {
        choiceA.setBackgroundResource(R.drawable.bg_choice_default);
        choiceB.setBackgroundResource(R.drawable.bg_choice_default);
        choiceC.setBackgroundResource(R.drawable.bg_choice_default);
        choiceD.setBackgroundResource(R.drawable.bg_choice_default);
    }

    private void setChoicesEnabled(boolean enabled) {
        choiceA.setClickable(enabled);
        choiceB.setClickable(enabled);
        choiceC.setClickable(enabled);
        choiceD.setClickable(enabled);
    }

    // =========================================================================
    // Quiz Progress Dots
    // =========================================================================

    private void buildQuizDots() {
        layoutQuizDots.removeAllViews();
        int dp = (int) getResources().getDisplayMetrics().density;

        for (int i = 0; i < totalQuestions; i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(8 * dp, 8 * dp);
            params.setMargins(4 * dp, 0, 4 * dp, 0);
            dot.setLayoutParams(params);
            dot.setBackgroundResource(R.drawable.bg_dot_inactive);
            layoutQuizDots.addView(dot);
        }
        updateQuizDots(0);
    }

    private void updateQuizDots(int activeIndex) {
        for (int i = 0; i < layoutQuizDots.getChildCount(); i++) {
            View dot = layoutQuizDots.getChildAt(i);
            if (dot == null) continue;
            dot.setBackgroundResource(i == activeIndex
                    ? R.drawable.bg_dot_active
                    : R.drawable.bg_dot_inactive);
        }
    }

    // =========================================================================
    // Countdown Timer
    // =========================================================================

    private void startTimer(int seconds) {
        stopTimer();
        countDownTimer = new CountDownTimer(seconds * 1000L, 1000) {
            public void onTick(long ms) {
                long s = ms / 1000;
                txtTimer.setText(String.format("⏱ %02d:%02d", s / 60, s % 60));
                txtTimer.setTextColor(s <= 10
                        ? Color.parseColor("#FF5252")
                        : Color.parseColor("#7B2FBE"));
            }

            public void onFinish() {
                txtTimer.setText("⏱ 00:00");
                txtTimer.setTextColor(Color.parseColor("#FF5252"));
                currentQuestion++;
                if (currentQuestion < totalQuestions) {
                    loadQuestion(currentQuestion);
                    setChoicesEnabled(true);
                } else {
                    openResult();
                }
            }
        }.start();
    }

    private void stopTimer() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }
    }

    // =========================================================================
    // Dialogs
    // =========================================================================

    private void showQuitConfirmDialog() {
        stopTimer();

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setBackgroundResource(R.drawable.bg_bottom_sheet);
        layout.setPadding(60, 48, 60, 48);

        // Drag handle
        android.widget.LinearLayout handleRow = new android.widget.LinearLayout(this);
        handleRow.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams handleRowParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        handleRowParams.setMargins(0, 0, 0, 24);
        handleRow.setLayoutParams(handleRowParams);
        View handle = new View(this);
        android.widget.LinearLayout.LayoutParams handleParams =
                new android.widget.LinearLayout.LayoutParams(48, 5);
        android.graphics.drawable.GradientDrawable handleBg =
                new android.graphics.drawable.GradientDrawable();
        handleBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        handleBg.setCornerRadius(10f);
        handleBg.setColor(Color.parseColor("#E0D8F0"));
        handle.setBackground(handleBg);
        handle.setLayoutParams(handleParams);
        handleRow.addView(handle);
        layout.addView(handleRow);

        // Emoji
        android.widget.TextView tvEmoji = new android.widget.TextView(this);
        tvEmoji.setText("🚪");
        tvEmoji.setTextSize(36f);
        tvEmoji.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams emojiParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        emojiParams.setMargins(0, 0, 0, 12);
        tvEmoji.setLayoutParams(emojiParams);
        layout.addView(tvEmoji);

        // Header
        android.widget.TextView tvHeader = new android.widget.TextView(this);
        tvHeader.setText("Quit Quiz?");
        tvHeader.setTextSize(18f);
        tvHeader.setTextColor(Color.parseColor("#1A1A2E"));
        tvHeader.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvHeader.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams headerParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        headerParams.setMargins(0, 0, 0, 8);
        tvHeader.setLayoutParams(headerParams);
        layout.addView(tvHeader);

        // Subtitle
        android.widget.TextView tvDesc = new android.widget.TextView(this);
        tvDesc.setText("Your progress will be lost. Are you sure?");
        tvDesc.setTextSize(13f);
        tvDesc.setTextColor(Color.parseColor("#8A7AA0"));
        tvDesc.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams descParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        descParams.setMargins(0, 0, 0, 28);
        tvDesc.setLayoutParams(descParams);
        layout.addView(tvDesc);

        // Divider
        View divider = new View(this);
        android.widget.LinearLayout.LayoutParams divParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1);
        divParams.setMargins(0, 0, 0, 24);
        divider.setLayoutParams(divParams);
        divider.setBackgroundColor(Color.parseColor("#EDE8F8"));
        layout.addView(divider);

        android.app.Dialog quitDialog = new android.app.Dialog(this);

        // Quit button (destructive — red tones)
        com.google.android.material.button.MaterialButton btnQuit =
                new com.google.android.material.button.MaterialButton(this);
        btnQuit.setText("Quit");
        btnQuit.setTextSize(14f);
        btnQuit.setTextColor(Color.WHITE);
        android.widget.LinearLayout.LayoutParams quitParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 130);
        quitParams.setMargins(0, 0, 0, 12);
        btnQuit.setLayoutParams(quitParams);
        try {
            btnQuit.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            Color.parseColor("#C0392B")));
            btnQuit.setCornerRadius(28);
        } catch (Exception ignored) {}
        btnQuit.setOnClickListener(v -> {
            quitDialog.dismiss();
            finish();
            overridePendingTransition(
                    android.R.anim.fade_in,
                    android.R.anim.slide_out_right);
        });
        layout.addView(btnQuit);

        // Continue button
        com.google.android.material.button.MaterialButton btnContinue =
                new com.google.android.material.button.MaterialButton(this);
        btnContinue.setText("Continue Quiz");
        btnContinue.setTextSize(14f);
        btnContinue.setTextColor(Color.WHITE);
        android.widget.LinearLayout.LayoutParams continueParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 130);
        btnContinue.setLayoutParams(continueParams);
        try {
            btnContinue.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            Color.parseColor("#3A0CA3")));
            btnContinue.setCornerRadius(28);
        } catch (Exception ignored) {}
        btnContinue.setOnClickListener(v -> {
            quitDialog.dismiss();
            startTimer(90);
        });
        layout.addView(btnContinue);

        // Bottom note
        android.widget.TextView tvNote = new android.widget.TextView(this);
        tvNote.setText("You can always restart the quiz later");
        tvNote.setTextSize(11f);
        tvNote.setTextColor(Color.parseColor("#C4B5D9"));
        tvNote.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams noteParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        noteParams.setMargins(0, 16, 0, 0);
        tvNote.setLayoutParams(noteParams);
        layout.addView(tvNote);

        quitDialog.setContentView(layout);
        quitDialog.setCancelable(false);
        if (quitDialog.getWindow() != null) {
            quitDialog.getWindow().setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            quitDialog.getWindow().setGravity(android.view.Gravity.BOTTOM);
            quitDialog.getWindow().setBackgroundDrawableResource(
                    android.R.color.transparent);
        }
        quitDialog.show();
    }

    // =========================================================================
    // Navigate to Result
    // =========================================================================

    private void openResult() {
        int score = totalQuestions > 0
                ? (int) ((correctAnswers / (float) totalQuestions) * 100) : 0;

        int timeSecs = quizStartTimeMs > 0
                ? (int) ((System.currentTimeMillis() - quizStartTimeMs) / 1000)
                : 0;

        boolean readCompleted = progressArticle != null
                && progressArticle.getProgress() >= 80; // ← 80% threshold
        boolean quizPassed    = score >= 80;             // ← 80% threshold

        if (readCompleted && quizPassed) {
            markArticleCompleted(articleId);
        }

        // ── Build Q&A arrays to pass to QuizResultActivity ────────────────────
        ArrayList<String>  qTexts  = new ArrayList<>(questionTexts);
        ArrayList<String>  choiceA = new ArrayList<>();
        ArrayList<String>  choiceB = new ArrayList<>();
        ArrayList<String>  choiceC = new ArrayList<>();
        ArrayList<String>  choiceD = new ArrayList<>();

        for (String[] choices : questionChoices) {
            choiceA.add(choices.length > 0 ? choices[0] : "");
            choiceB.add(choices.length > 1 ? choices[1] : "");
            choiceC.add(choices.length > 2 ? choices[2] : "");
            choiceD.add(choices.length > 3 ? choices[3] : "");
        }

        // studentAnswers must be tracked during the quiz — see note below
        ArrayList<Integer> corrIndexes = new ArrayList<>(correctIndexes);

        Intent intent = new Intent(this, QuizResultActivity.class);
        intent.putExtra("score",              score);
        intent.putExtra("correct",            correctAnswers);
        intent.putExtra("total",              totalQuestions);
        intent.putExtra("time_seconds",       timeSecs);
        intent.putExtra("article_id",         articleId);
        intent.putExtra("article_title",      articleTitle);
        intent.putExtra("article_difficulty", articleDifficulty);
        intent.putExtra("quiz_passed",        quizPassed);
        intent.putExtra("read_completed",     readCompleted);

        // Q&A review data
        intent.putStringArrayListExtra("question_texts", qTexts);
        intent.putStringArrayListExtra("choices_a",      choiceA);
        intent.putStringArrayListExtra("choices_b",      choiceB);
        intent.putStringArrayListExtra("choices_c",      choiceC);
        intent.putStringArrayListExtra("choices_d",      choiceD);
        intent.putExtra("correct_indexes",   corrIndexes);
        intent.putExtra("student_answers",  new ArrayList<>(studentAnswersList));

        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
    // =========================================================================
    // NEW Feature 1: Vocabulary Tap with Taglish Definition
    // =========================================================================


    private void setupReadingProgressBar() {
        if (scrollReading == null) return;

        scrollReading.getViewTreeObserver()
                .addOnScrollChangedListener(() -> {

                    android.view.View child = scrollReading.getChildAt(0);
                    if (child == null) return;

                    int scrollY      = scrollReading.getScrollY();
                    int totalHeight  = child.getHeight() - scrollReading.getHeight();

                    if (totalHeight <= 0) {
                        progressArticle.setProgress(0);
                        return;
                    }

                    int percent = (int) ((scrollY / (float) totalHeight) * 100);
                    percent = Math.max(0, Math.min(100, percent));
                    if (percent >= 98) percent = 100; // ← treat near-bottom as fully read
                    progressArticle.setProgress(percent);

                    // Auto-enable Start Quiz when student reaches 80%
                    if (percent >= 80
                            && btnStartQuiz.isEnabled()
                            && btnStartQuiz.getText().toString()
                            .equals("Start Quiz  →")) {
                        btnStartQuiz.setAlpha(1.0f);
                        // Pulse animation to draw attention
                        btnStartQuiz.animate()
                                .scaleX(1.03f)
                                .scaleY(1.03f)
                                .setDuration(200)
                                .withEndAction(() ->
                                        btnStartQuiz.animate()
                                                .scaleX(1f)
                                                .scaleY(1f)
                                                .setDuration(200)
                                                .start())
                                .start();
                    }
                });
    }

    // =========================================================================
// Article Completion
// =========================================================================

    private void markArticleCompleted(String articleId) {
        if (articleId == null || articleId.isEmpty()) return;

        // ── 1. Save locally ───────────────────────────────────────────────────
        SharedPreferences.Editor editor =
                getSharedPreferences("basa_completed", MODE_PRIVATE).edit();
        editor.putBoolean("completed_" + articleId, true);
        editor.apply();

        // ── 2. Sync to Supabase ───────────────────────────────────────────────
        syncCompletionToSupabase(articleId);
    }

    private void syncCompletionToSupabase(String articleId) {
        if (userId == null || userId.isEmpty()) return;

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("student_id",    userId);
                body.put("article_id",    articleId);
                body.put("is_completed",  true);
                body.put("completed_at",  new java.text.SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss'Z'",
                        java.util.Locale.getDefault())
                        .format(new java.util.Date()));

                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/article_completions")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",
                                "resolution=merge-duplicates,return=minimal")
                        .post(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                http.newCall(request).execute(); // silent fail — local save guaranteed

            } catch (Exception ignored) {}
        }).start();
    }

    // =========================================================================
// Feature 3: Bookmark
// =========================================================================

    private void setupBookmark() {
        SharedPreferences bookmarks =
                getSharedPreferences("basa_bookmarks", MODE_PRIVATE);
        isBookmarked = bookmarks.getBoolean(
                "bookmark_" + articleId, false);
        updateBookmarkIcon();
        btnBookmark.setOnClickListener(v -> toggleBookmark());
    }

    private void updateBookmarkIcon() {
        if (btnBookmark == null) return;
        if (isBookmarked) {
            btnBookmark.setColorFilter(Color.parseColor("#FFD700"));
        } else {
            btnBookmark.setColorFilter(Color.WHITE);
        }
    }

    private void toggleBookmark() {
        isBookmarked = !isBookmarked;

        SharedPreferences.Editor editor =
                getSharedPreferences("basa_bookmarks", MODE_PRIVATE).edit();

        if (isBookmarked) {
            editor.putBoolean("bookmark_" + articleId, true);
            editor.putString("title_"      + articleId, articleTitle);
            editor.putString("type_"       + articleId, articleType);
            editor.putString("difficulty_" + articleId, articleDifficulty);
            editor.apply();
            showBookmarkToast(true);
        } else {
            editor.remove("bookmark_" + articleId);
            editor.remove("title_"    + articleId);
            editor.remove("type_"     + articleId);
            editor.remove("difficulty_" + articleId);
            editor.apply();
            showBookmarkToast(false);
        }

        updateBookmarkIcon();
    }


    private void showBookmarkToast(boolean saved) {
        android.widget.Toast.makeText(this,
                saved ? "📌 Article bookmarked!"
                        : "Bookmark removed",
                android.widget.Toast.LENGTH_SHORT).show();
    }

    // ── Build and show bottom sheet dialog ────────────────────────────────────

    private void showVocabLoadingDialog(String word) {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setBackgroundResource(R.drawable.bg_bottom_sheet);
        layout.setPadding(60, 48, 60, 48);

        // Drag handle
        android.widget.LinearLayout handleRow = new android.widget.LinearLayout(this);
        handleRow.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams handleRowParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        handleRowParams.setMargins(0, 0, 0, 24);
        handleRow.setLayoutParams(handleRowParams);
        View handle = new View(this);
        android.widget.LinearLayout.LayoutParams handleParams =
                new android.widget.LinearLayout.LayoutParams(48, 5);
        android.graphics.drawable.GradientDrawable handleBg =
                new android.graphics.drawable.GradientDrawable();
        handleBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        handleBg.setCornerRadius(10f);
        handleBg.setColor(Color.parseColor("#E0D8F0"));
        handle.setBackground(handleBg);
        handle.setLayoutParams(handleParams);
        handleRow.addView(handle);
        layout.addView(handleRow);

        // ======= REMOVED THE EMOJI BLOCK HERE =======

        // Word (header)
        android.widget.TextView tvWord = new android.widget.TextView(this);
        tvWord.setText(word);
        tvWord.setTextSize(22f);
        tvWord.setTextColor(Color.parseColor("#1A1A2E"));
        tvWord.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvWord.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams wordParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        wordParams.setMargins(0, 0, 0, 28);
        tvWord.setLayoutParams(wordParams);
        layout.addView(tvWord);

        // ...rest of your dialog setup (definition fields, save button, etc)...
        // Divider
        View divider = new View(this);
        android.widget.LinearLayout.LayoutParams divParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1);
        divParams.setMargins(0, 0, 0, 24);
        divider.setLayoutParams(divParams);
        divider.setBackgroundColor(Color.parseColor("#EDE8F8"));
        layout.addView(divider);

        // English label
        android.widget.TextView lblEn = new android.widget.TextView(this);
        lblEn.setText("ENGLISH DEFINITION");
        lblEn.setTextSize(10f);
        lblEn.setTextColor(Color.parseColor("#3A0CA3"));
        lblEn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        lblEn.setLetterSpacing(0.07f);
        layout.addView(lblEn);

        // English definition
        android.widget.TextView tvEn = new android.widget.TextView(this);
        tvEn.setText("Loading...");
        tvEn.setTextSize(14f);
        tvEn.setTextColor(Color.parseColor("#333333"));
        tvEn.setLineSpacing(0, 1.5f);                      // <--- Add this to match tvTl
        tvEn.setTag("tvEn");
        android.widget.LinearLayout.LayoutParams enParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        enParams.setMargins(0, 6, 0, 24);                   // <--- Changed from 24 to match tvTl
        tvEn.setLayoutParams(enParams);
        layout.addView(tvEn);

        // Taglish label
        android.widget.TextView lblTl = new android.widget.TextView(this);
        lblTl.setText("TAGLISH PALIWANAG");
        lblTl.setTextSize(10f);
        lblTl.setTextColor(Color.parseColor("#3A0CA3"));
        lblTl.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        lblTl.setLetterSpacing(0.07f);
        layout.addView(lblTl);

        // Taglish definition
        android.widget.TextView tvTl = new android.widget.TextView(this);
        tvTl.setText("Loading...");
        tvTl.setTextSize(14f);
        tvTl.setTextColor(Color.parseColor("#333333"));
        tvTl.setLineSpacing(0, 1.5f);
        tvTl.setTag("tvTl");
        android.widget.LinearLayout.LayoutParams tlParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        tlParams.setMargins(0, 6, 0, 24);
        tvTl.setLayoutParams(tlParams);
        layout.addView(tvTl);

        // Save button
        com.google.android.material.button.MaterialButton btnSave =
                new com.google.android.material.button.MaterialButton(this);
        btnSave.setText("Save to My Vocabulary");
        btnSave.setTextSize(13f);
        btnSave.setTextColor(Color.WHITE);
        btnSave.setTag("btnSave");
        btnSave.setEnabled(false);
        btnSave.setAlpha(0.5f);
        android.widget.LinearLayout.LayoutParams btnParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 130);
        btnParams.setMargins(0, 0, 0, 8);
        btnSave.setLayoutParams(btnParams);
        try {
            btnSave.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            Color.parseColor("#3A0CA3")));
            btnSave.setCornerRadius(28);
        } catch (Exception ignored) {}
        layout.addView(btnSave);

        // Bottom note
        android.widget.TextView tvNote = new android.widget.TextView(this);
        tvNote.setText("Tap a word anytime to look it up");
        tvNote.setTextSize(11f);
        tvNote.setTextColor(Color.parseColor("#C4B5D9"));
        tvNote.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams noteParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        noteParams.setMargins(0, 16, 0, 0);
        tvNote.setLayoutParams(noteParams);
        layout.addView(tvNote);

        vocabDialog = new android.app.Dialog(this);
        vocabDialog.setContentView(layout);
        if (vocabDialog.getWindow() != null) {
            vocabDialog.getWindow().setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            vocabDialog.getWindow().setGravity(android.view.Gravity.BOTTOM);
            vocabDialog.getWindow().setBackgroundDrawableResource(
                    android.R.color.transparent);
        }
        vocabDialog.show();
    }


    // =========================================================================
// Feature 4: Font Size + Line Spacing + Background Color
// =========================================================================

    private void setupReadingSettings() {

        // Toggle panel
        btnReadSettings.setOnClickListener(v -> {
            settingsVisible = !settingsVisible;
            panelReadSettings.setVisibility(
                    settingsVisible ? View.VISIBLE : View.GONE);
        });

        // Font decrease
        btnFontDecrease.setOnClickListener(v -> {
            if (currentFontSize > 11) {
                currentFontSize--;
                applyFontSize();
            }
        });

        // Font increase
        btnFontIncrease.setOnClickListener(v -> {
            if (currentFontSize < 24) {
                currentFontSize++;
                applyFontSize();
            }
        });

        // Line spacing — Normal
        btnSpacingNormal.setOnClickListener(v -> {
            txtArticleBody.setLineSpacing(0, 1.7f);
            btnSpacingNormal.setBackgroundResource(R.drawable.bg_chip_selected);
            btnSpacingNormal.setTextColor(Color.WHITE);
            btnSpacingRelax.setBackgroundResource(R.drawable.bg_chip_unselected);
            btnSpacingRelax.setTextColor(Color.parseColor("#7B2FBE"));
        });

        // Line spacing — Relax
        btnSpacingRelax.setOnClickListener(v -> {
            txtArticleBody.setLineSpacing(0, 2.4f);
            btnSpacingRelax.setBackgroundResource(R.drawable.bg_chip_selected);
            btnSpacingRelax.setTextColor(Color.WHITE);
            btnSpacingNormal.setBackgroundResource(R.drawable.bg_chip_unselected);
            btnSpacingNormal.setTextColor(Color.parseColor("#7B2FBE"));
        });

        // Background — White
        bgWhite.setOnClickListener(v ->
                applyBackground("#FFFFFF", "#333333", "#1A1A1A"));

        // Background — Cream
        bgCream.setOnClickListener(v ->
                applyBackground("#FDF6E3", "#5C4A1E", "#3B2F1A"));

        // Background — Dark
        bgDark.setOnClickListener(v ->
                applyBackground("#1A1A2E", "#CCCCCC", "#FFFFFF"));
    }

    private void applyFontSize() {
        txtFontSize.setText(String.valueOf(currentFontSize));
        txtArticleBody.setTextSize(currentFontSize);
    }

    private void applyBackground(String bgHex, String bodyHex, String titleHex) {
        scrollReading.setBackgroundColor(Color.parseColor(bgHex));
        txtArticleBody.setTextColor(Color.parseColor(bodyHex));
        txtFullTitle.setTextColor(Color.parseColor(titleHex));
    }

    // =========================================================================
// Feature 5: Article Summary (AI-generated via Groq)
// =========================================================================

    private void fetchArticleSummary() {
        if (articleBody == null || articleBody.isEmpty()) return;

        // Build summary card and insert it above the article body
        buildSummaryCard();

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient.Builder()
                        .connectTimeout(15, TimeUnit.SECONDS)
                        .readTimeout(30,    TimeUnit.SECONDS)
                        .build();

                String prompt =
                        "You are a reading assistant for Filipino high school students. "
                                + "Give a brief 2-3 sentence summary of this article in simple English. "
                                + "Be direct, no intro phrases like 'This article is about'. "
                                + "Just summarize the key points clearly.\n\n"
                                + "Article:\n" + articleBody;

                JSONObject body = new JSONObject();
                body.put("model",       Config.GROQ_MODEL);
                body.put("max_tokens",  150);
                body.put("temperature", 0.3);

                JSONArray messages = new JSONArray();
                JSONObject msg = new JSONObject();
                msg.put("role",    "user");
                msg.put("content", prompt);
                messages.put(msg);
                body.put("messages", messages);

                Request request = new Request.Builder()
                        .url(Config.GROQ_URL)
                        .addHeader("Authorization", "Bearer " + Config.GROQ_API_KEY)
                        .addHeader("Content-Type",  "application/json")
                        .post(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response response = http.newCall(request).execute();
                String responseStr = response.body() != null
                        ? response.body().string() : "";

                JSONObject groqJson = new JSONObject(responseStr);
                String summary = groqJson
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                        .trim();

                final String fSummary = summary;
                runOnUiThread(() -> updateSummaryCard(fSummary));

            } catch (Exception e) {
                runOnUiThread(() ->
                        updateSummaryCard("Summary unavailable. Read the full article below."));
            }
        }).start();
    }

    // =========================================================================
// Feature 8: AI Tutor Floating Button
// =========================================================================

    private void setupAiTutorFab() {
        if (fabAiTutor == null) return;
        fabAiTutor.setVisibility(View.VISIBLE);
        fabAiTutor.setOnClickListener(v -> showAiTutorDialog());

        btnStartQuiz.setOnClickListener(v -> {
            saveReadingProgress(); // ← ADD
            viewFlipper.setDisplayedChild(1);
            currentQuestion = 0;
            correctAnswers  = 0;
            quizStartTimeMs = System.currentTimeMillis();
            buildQuizDots();
            loadQuestion(0);
            fabAiTutor.hide();
        });
    }

    private void launchAiTutor() {
        Intent intent = new Intent(this, AiTutorActivity.class);
        intent.putExtra("article_id", articleId);
        intent.putExtra("article_title", articleTitle);
        intent.putExtra("article_body", articleBody);
        startActivity(intent);
    }

    // ── AI Tutor bottom sheet dialog ──────────────────────────────────────────────
    private void showAiTutorDialog() {
        android.app.Dialog dialog = new android.app.Dialog(this);

        android.widget.LinearLayout root = new android.widget.LinearLayout(this);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.bg_bottom_sheet);
        root.setPadding(48, 48, 48, 48);

        // Drag handle
        android.widget.LinearLayout handleRow = new android.widget.LinearLayout(this);
        handleRow.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams handleRowParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        handleRowParams.setMargins(0, 0, 0, 24);
        handleRow.setLayoutParams(handleRowParams);
        View handle = new View(this);
        android.widget.LinearLayout.LayoutParams handleParams =
                new android.widget.LinearLayout.LayoutParams(48, 5);
        android.graphics.drawable.GradientDrawable handleBg =
                new android.graphics.drawable.GradientDrawable();
        handleBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        handleBg.setCornerRadius(10f);
        handleBg.setColor(Color.parseColor("#E0D8F0"));
        handle.setBackground(handleBg);
        handle.setLayoutParams(handleParams);
        handleRow.addView(handle);
        root.addView(handleRow);

        // Header (No emoji/logo)
        android.widget.TextView tvTitle = new android.widget.TextView(this);
        tvTitle.setText("BASA AI Tutor");
        tvTitle.setTextSize(18f);
        tvTitle.setTextColor(Color.parseColor("#1A1A2E"));
        tvTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvTitle.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams titleParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        titleParams.setMargins(0, 0, 0, 8);
        tvTitle.setLayoutParams(titleParams);
        root.addView(tvTitle);

        // Subtitle
        android.widget.TextView tvSub = new android.widget.TextView(this);
        tvSub.setText("Discussing: " + (articleTitle != null ? articleTitle : "this article"));
        tvSub.setTextSize(13f);
        tvSub.setTextColor(Color.parseColor("#8A7AA0"));
        tvSub.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams subParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        subParams.setMargins(0, 0, 0, 28);
        tvSub.setLayoutParams(subParams);
        root.addView(tvSub);

        // Divider
        View divider = new View(this);
        android.widget.LinearLayout.LayoutParams divParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1);
        divParams.setMargins(0, 0, 0, 20);
        divider.setLayoutParams(divParams);
        divider.setBackgroundColor(Color.parseColor("#EDE8F8"));
        root.addView(divider);

        // AI response scroll area
        android.widget.ScrollView scrollView = new android.widget.ScrollView(this);
        android.widget.LinearLayout.LayoutParams scrollParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 320);
        scrollParams.setMargins(0, 0, 0, 16);
        scrollView.setLayoutParams(scrollParams);

        android.widget.TextView tvResponse = new android.widget.TextView(this);
        tvResponse.setText("Kumusta! 👋 Ako si BASA AI Tutor.\n\nAno ang gusto mong malaman tungkol sa artikulong ito? Magtanong ka lang!");
        tvResponse.setTextSize(13f);
        tvResponse.setTextColor(Color.parseColor("#333333"));
        tvResponse.setLineSpacing(0, 1.6f);
        tvResponse.setPadding(8, 8, 8, 8);
        scrollView.addView(tvResponse);
        root.addView(scrollView);

        // Open Full Tutor button
        com.google.android.material.button.MaterialButton btnFullTutor =
                new com.google.android.material.button.MaterialButton(this);
        btnFullTutor.setText("Open Full AI Tutor");
        btnFullTutor.setTextSize(13f);
        btnFullTutor.setTextColor(Color.WHITE);
        android.widget.LinearLayout.LayoutParams fullTutorParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 120);
        fullTutorParams.setMargins(0, 0, 0, 12);
        btnFullTutor.setLayoutParams(fullTutorParams);
        try {
            btnFullTutor.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            Color.parseColor("#7B2FBE")));
            btnFullTutor.setCornerRadius(28);
        } catch (Exception ignored) {}
        btnFullTutor.setOnClickListener(v -> {
            dialog.dismiss();
            launchAiTutor();
        });
        root.addView(btnFullTutor);

        // Input row
        android.widget.LinearLayout inputRow = new android.widget.LinearLayout(this);
        inputRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        inputRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        inputRow.setBackgroundResource(R.drawable.bg_input_modern);

        android.widget.EditText etQuestion = new android.widget.EditText(this);
        etQuestion.setHint("Ask about this article...");
        etQuestion.setHintTextColor(Color.parseColor("#C4B5D9"));
        etQuestion.setTextColor(Color.parseColor("#2D0F6F"));
        etQuestion.setTextSize(13f);
        etQuestion.setBackground(null);
        etQuestion.setSingleLine(false);
        etQuestion.setMaxLines(3);
        etQuestion.setPadding(24, 16, 8, 16);
        android.widget.LinearLayout.LayoutParams etParams =
                new android.widget.LinearLayout.LayoutParams(
                        0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        etQuestion.setLayoutParams(etParams);
        inputRow.addView(etQuestion);

        android.widget.ImageButton btnSend = new android.widget.ImageButton(this);
        btnSend.setImageResource(android.R.drawable.ic_menu_send);
        btnSend.setBackgroundColor(Color.TRANSPARENT);
        android.widget.LinearLayout.LayoutParams sendParams =
                new android.widget.LinearLayout.LayoutParams(80, 80);
        sendParams.setMargins(0, 0, 8, 0);
        btnSend.setLayoutParams(sendParams);
        btnSend.setColorFilter(Color.parseColor("#7B2FBE"));
        inputRow.addView(btnSend);

        android.widget.LinearLayout.LayoutParams inputRowParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        inputRow.setLayoutParams(inputRowParams);
        root.addView(inputRow);

        // Bottom note
        android.widget.TextView tvNote = new android.widget.TextView(this);
        tvNote.setText("You can open the full tutor for a richer experience");
        tvNote.setTextSize(11f);
        tvNote.setTextColor(Color.parseColor("#C4B5D9"));
        tvNote.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams noteParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        noteParams.setMargins(0, 16, 0, 0);
        tvNote.setLayoutParams(noteParams);
        root.addView(tvNote);

        btnSend.setOnClickListener(v -> {
            String question = etQuestion.getText().toString().trim();
            if (question.isEmpty()) return;
            tvResponse.setText("Thinking... 🤔");
            etQuestion.setText("");
            etQuestion.clearFocus();
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                            getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null)
                imm.hideSoftInputFromWindow(etQuestion.getWindowToken(), 0);
            askAiTutorQuestion(question, tvResponse, scrollView);
        });

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(android.view.Gravity.BOTTOM);
            dialog.getWindow().setBackgroundDrawableResource(
                    android.R.color.transparent);
            dialog.getWindow().setSoftInputMode(
                    android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
    }

    // ── FIXED: Single consolidated method ───────���────────────────────────────────
    private void askAiTutorQuestion(String question,
                                    android.widget.TextView tvResponse,
                                    android.widget.ScrollView scrollView) {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient.Builder()
                        .connectTimeout(15, TimeUnit.SECONDS)
                        .readTimeout(30, TimeUnit.SECONDS)
                        .build();

                // Cache article context
                if (articleContextManager == null) {
                    articleContextManager = new ArticleContextManager();
                }
                if (articleId != null && articleTitle != null && articleBody != null) {
                    articleContextManager.setCurrentArticle(articleId, articleTitle, articleBody);
                }

                // Build system prompt WITH article context
                String systemPrompt = buildSystemPromptForDialog(articleTitle, articleBody);

                // Truncate article body
                String context = articleBody != null
                        ? articleBody.substring(0, Math.min(articleBody.length(), 1500))
                        : "";

                String fullPrompt = systemPrompt + "\n\nArticle content:\n" + context;

                JSONObject body = new JSONObject();
                body.put("model", Config.GROQ_MODEL);
                body.put("max_tokens", 300);
                body.put("temperature", 0.5);

                JSONArray messages = new JSONArray();
                JSONObject systemMsg = new JSONObject();
                systemMsg.put("role", "system");
                systemMsg.put("content", systemPrompt);
                messages.put(systemMsg);

                JSONObject userMsg = new JSONObject();
                userMsg.put("role", "user");
                userMsg.put("content", question);
                messages.put(userMsg);

                body.put("messages", messages);

                Request request = new Request.Builder()
                        .url(Config.GROQ_URL)
                        .addHeader("Authorization", "Bearer " + Config.GROQ_API_KEY)
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response response = http.newCall(request).execute();
                String responseStr = response.body() != null
                        ? response.body().string() : "";

                JSONObject groqJson = new JSONObject(responseStr);
                String answer = groqJson
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                        .trim();

                final String fAnswer = answer;
                runOnUiThread(() -> {
                    tvResponse.setText(fAnswer);
                    scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
                });

            } catch (Exception e) {
                runOnUiThread(() ->
                        tvResponse.setText(
                                "Sorry, hindi ko masagot ngayon. "
                                        + "Check your connection and try again."));
            }
        }).start();
    }

    // ── Build system prompt ──────────────────────────────────────────────────────
    private String buildSystemPromptForDialog(String articleTitle, String articleBody) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("You are BASA, a reading comprehension AI tutor for Filipino high school students. ");
        prompt.append("Answer questions ABOUT the article below. ");
        prompt.append("Respond in Taglish (mix of Tagalog and English naturally). ");
        prompt.append("Keep responses SHORT — maximum 3 sentences. ");
        prompt.append("Be warm and encouraging.");

        if (articleTitle != null && !articleTitle.isEmpty()) {
            prompt.append("\n\nArticle: ").append(articleTitle);
        }

        return prompt.toString();
    }

    // =========================================================================
// Text-to-Speech
// =========================================================================

    private void setupTextToSpeech() {
        tts = new android.speech.tts.TextToSpeech(this, status -> {
            if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                // Set to English
                int result = tts.setLanguage(java.util.Locale.ENGLISH);
                if (result == android.speech.tts.TextToSpeech.LANG_MISSING_DATA
                        || result == android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED) {
                    btnTts.setAlpha(0.4f);
                    btnTts.setEnabled(false);
                    return;
                }

                // Slightly slower for ESL students
                tts.setSpeechRate(0.85f);
                tts.setPitch(1.0f);

                // Listen for when speech finishes
                tts.setOnUtteranceProgressListener(
                        new android.speech.tts.UtteranceProgressListener() {
                            @Override
                            public void onStart(String utteranceId) {
                                runOnUiThread(() -> updateTtsIcon(true));
                            }

                            @Override
                            public void onDone(String utteranceId) {
                                runOnUiThread(() -> {
                                    isSpeaking = false;
                                    updateTtsIcon(false);
                                });
                            }

                            @Override
                            public void onError(String utteranceId) {
                                runOnUiThread(() -> {
                                    isSpeaking = false;
                                    updateTtsIcon(false);
                                });
                            }
                        });

                btnTts.setEnabled(true);
            }
        });

        btnTts.setOnClickListener(v -> {
            if (isSpeaking) {
                stopSpeaking();
            } else {
                startSpeaking();
            }
        });
    }

    private void startSpeaking() {
        if (tts == null || articleBody == null) return;

        isSpeaking = true;
        updateTtsIcon(true);

        // Read title first then body
        String textToRead = (articleTitle != null ? articleTitle + ". " : "")
                + articleBody;

        android.os.Bundle params = new android.os.Bundle();
        params.putString(android.speech.tts.TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID,
                "article_read");

        tts.speak(textToRead,
                android.speech.tts.TextToSpeech.QUEUE_FLUSH,
                params,
                "article_read");

        android.widget.Toast.makeText(this,
                "🔊 Reading article aloud...",
                android.widget.Toast.LENGTH_SHORT).show();
    }

    private void stopSpeaking() {
        if (tts != null) tts.stop();
        isSpeaking = false;
        updateTtsIcon(false);
    }

    private void updateTtsIcon(boolean speaking) {
        if (btnTts == null) return;
        if (speaking) {
            // Pulsing gold = currently speaking
            btnTts.setColorFilter(Color.parseColor("#FFD700"));
            btnTts.animate().scaleX(1.1f).scaleY(1.1f)
                    .setDuration(300).start();
        } else {
            btnTts.setColorFilter(Color.WHITE);
            btnTts.animate().scaleX(1f).scaleY(1f)
                    .setDuration(300).start();
        }
    }

    private void setupTouchListener() {
        txtArticleBody.setTextIsSelectable(true);

        txtArticleBody.setOnTouchListener((v, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_UP) {

                final float touchX = event.getX();
                final float touchY = event.getY();

                txtArticleBody.postDelayed(() -> {
                    int start = txtArticleBody.getSelectionStart();
                    int end   = txtArticleBody.getSelectionEnd();

                    // Check if tapped on existing highlight
                    if (start < 0 || end <= start) {
                        int offset = getOffsetForPosition(touchX, touchY);
                        checkTappedHighlight(offset);
                        return;
                    }

                    String selected = txtArticleBody.getText()
                            .toString()
                            .substring(start, end)
                            .trim();

                    if (selected.isEmpty()) return;

                    String cleaned = selected.replaceAll("[^a-zA-Z ]", "").trim();

                    txtArticleBody.clearFocus();

                    if (!cleaned.contains(" ") && !cleaned.isEmpty()) {
                        // Single word → vocabulary lookup
                        showVocabLoadingDialog(cleaned);
                        fetchTaglishDefinition(cleaned);
                    } else if (cleaned.contains(" ")) {
                        // ── NEW: Show choice dialog ────────────────────────────
                        showHighlightChoiceDialog(selected, start, end);
                    }

                }, 300);
            }
            return false;
        });
    }


    private void showHighlightChoiceDialog(String selectedText, int start, int end) {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setBackgroundResource(R.drawable.bg_bottom_sheet);
        layout.setPadding(60, 48, 60, 48);

        // Drag handle
        android.widget.LinearLayout handleRow = new android.widget.LinearLayout(this);
        handleRow.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams handleRowParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        handleRowParams.setMargins(0, 0, 0, 24);
        handleRow.setLayoutParams(handleRowParams);
        View handle = new View(this);
        android.widget.LinearLayout.LayoutParams handleParams =
                new android.widget.LinearLayout.LayoutParams(48, 5);
        android.graphics.drawable.GradientDrawable handleBg =
                new android.graphics.drawable.GradientDrawable();
        handleBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        handleBg.setCornerRadius(10f);
        handleBg.setColor(Color.parseColor("#E0D8F0"));
        handle.setBackground(handleBg);
        handle.setLayoutParams(handleParams);
        handleRow.addView(handle);
        layout.addView(handleRow);

        // Header
        android.widget.TextView tvHeader = new android.widget.TextView(this);
        tvHeader.setText("What would you like to do?");
        tvHeader.setTextSize(18f);
        tvHeader.setTextColor(Color.parseColor("#1A1A2E"));
        tvHeader.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvHeader.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams headerParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        headerParams.setMargins(0, 0, 0, 8);
        tvHeader.setLayoutParams(headerParams);
        layout.addView(tvHeader);

        // Selected text (subtitle)
        android.widget.TextView tvSelected = new android.widget.TextView(this);
        tvSelected.setText("\"" + selectedText + "\"");
        tvSelected.setTextSize(13f);
        tvSelected.setTextColor(Color.parseColor("#8A7AA0"));
        tvSelected.setGravity(android.view.Gravity.CENTER);
        tvSelected.setLineSpacing(0, 1.4f);
        android.widget.LinearLayout.LayoutParams selParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        selParams.setMargins(0, 0, 0, 28);
        tvSelected.setLayoutParams(selParams);
        layout.addView(tvSelected);

        // Divider
        View divider = new View(this);
        android.widget.LinearLayout.LayoutParams divParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1);
        divParams.setMargins(0, 0, 0, 24);
        divider.setLayoutParams(divParams);
        divider.setBackgroundColor(Color.parseColor("#EDE8F8"));
        layout.addView(divider);

        // Button 1: Save Highlight
        com.google.android.material.button.MaterialButton btnSaveHighlight =
                new com.google.android.material.button.MaterialButton(this);
        btnSaveHighlight.setText("Save as Highlight");
        btnSaveHighlight.setTextSize(13f);
        btnSaveHighlight.setTextColor(Color.WHITE);
        android.widget.LinearLayout.LayoutParams btn1Params =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 120);
        btn1Params.setMargins(0, 0, 0, 12);
        btnSaveHighlight.setLayoutParams(btn1Params);
        try {
            btnSaveHighlight.setBackgroundTintList(android.content.res.ColorStateList
                    .valueOf(Color.parseColor("#3A0CA3")));
            btnSaveHighlight.setCornerRadius(28);
        } catch (Exception ignored) {}
        layout.addView(btnSaveHighlight);

        // Button 2: Ask AI
        com.google.android.material.button.MaterialButton btnAskAi =
                new com.google.android.material.button.MaterialButton(this);
        btnAskAi.setText("Ask AI About This");
        btnAskAi.setTextSize(13f);
        btnAskAi.setTextColor(Color.WHITE);
        android.widget.LinearLayout.LayoutParams btn2Params =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 120);
        btnAskAi.setLayoutParams(btn2Params);
        try {
            btnAskAi.setBackgroundTintList(android.content.res.ColorStateList
                    .valueOf(Color.parseColor("#7B2FBE")));
            btnAskAi.setCornerRadius(28);
        } catch (Exception ignored) {}
        layout.addView(btnAskAi);

        android.app.Dialog choiceDialog = new android.app.Dialog(this);
        choiceDialog.setContentView(layout);
        if (choiceDialog.getWindow() != null) {
            choiceDialog.getWindow().setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            choiceDialog.getWindow().setGravity(android.view.Gravity.BOTTOM);
            choiceDialog.getWindow().setBackgroundDrawableResource(
                    android.R.color.transparent);
        }
        choiceDialog.show();

        btnSaveHighlight.setOnClickListener(v -> {
            choiceDialog.dismiss();
            showColorPickerDialog(selectedText, start, end);
        });

        btnAskAi.setOnClickListener(v -> {
            choiceDialog.dismiss();
            askAiAboutHighlight(selectedText);
        });
    }
    private void restoreSavedScrollProgress() {
        if (articleId == null || articleId.isEmpty()) return;

        SharedPreferences prefs =
                getSharedPreferences("basa_reading_progress", MODE_PRIVATE);
        int savedProgress = prefs.getInt("progress_" + articleId, 0);

        if (savedProgress <= 0) return;

        // Restore scroll position after layout is ready
        scrollReading.post(() -> {
            android.view.View child = scrollReading.getChildAt(0);
            if (child == null) return;

            int totalHeight = child.getHeight() - scrollReading.getHeight();
            if (totalHeight <= 0) return;

            int scrollTo = (int) ((savedProgress / 100f) * totalHeight);
            scrollReading.scrollTo(0, scrollTo);

            // Also restore the progress bar immediately
            progressArticle.setProgress(savedProgress);
        });
    }
    // =========================================================================
// Highlight + Note
// =========================================================================

    /**
     * When student selects text and lifts finger:
     * - Single word → vocabulary lookup (existing feature)
     * - Multiple words → highlight + note dialog
     */


    // ── Get character offset from touch position ──────────────────────────────────
    private int getOffsetForPosition(float x, float y) {
        android.text.Layout layout = txtArticleBody.getLayout();
        if (layout == null) return -1;
        int line = layout.getLineForVertical(
                (int) y - txtArticleBody.getTotalPaddingTop());
        return layout.getOffsetForHorizontal(line, x - txtArticleBody.getTotalPaddingLeft());
    }

    // ── Check if user tapped an existing highlight ────────────────────────────────
    private void checkTappedHighlight(int offset) {
        if (offset < 0) return;
        for (HighlightSpan span : savedHighlights) {
            if (offset >= span.start && offset <= span.end) {
                showHighlightNoteViewer(span);
                return;
            }
        }
    }

    private void showHighlightNoteViewer(HighlightSpan span) {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setBackgroundResource(R.drawable.bg_bottom_sheet);
        layout.setPadding(60, 48, 60, 48);

        // Header row with color dot
        android.widget.LinearLayout headerRow = new android.widget.LinearLayout(this);
        headerRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        headerRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.LinearLayout.LayoutParams hrParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        hrParams.setMargins(0, 0, 0, 16);
        headerRow.setLayoutParams(hrParams);

        View dot = new View(this);
        android.widget.LinearLayout.LayoutParams dotParams =
                new android.widget.LinearLayout.LayoutParams(20, 20);
        dotParams.setMargins(0, 0, 12, 0);
        dot.setLayoutParams(dotParams);
        android.graphics.drawable.GradientDrawable dotBg =
                new android.graphics.drawable.GradientDrawable();
        dotBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        dotBg.setColor(span.color);
        dot.setBackground(dotBg);
        headerRow.addView(dot);

        android.widget.TextView tvTitle = new android.widget.TextView(this);
        tvTitle.setText("Your Highlight");
        tvTitle.setTextSize(16f);
        tvTitle.setTextColor(Color.parseColor("#1A1A2E"));
        tvTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        headerRow.addView(tvTitle);
        layout.addView(headerRow);

        // Highlighted text with color background
        android.widget.TextView tvText = new android.widget.TextView(this);
        android.text.SpannableString sp =
                new android.text.SpannableString("\"" + span.text + "\"");
        sp.setSpan(new android.text.style.BackgroundColorSpan(span.color),
                0, sp.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tvText.setText(sp);
        tvText.setTextSize(13f);
        tvText.setTextColor(Color.parseColor("#1A1A2E"));
        tvText.setLineSpacing(0, 1.4f);
        android.widget.LinearLayout.LayoutParams textParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        textParams.setMargins(0, 0, 0, 16);
        tvText.setLayoutParams(textParams);
        layout.addView(tvText);

        View divider = new View(this);
        android.widget.LinearLayout.LayoutParams divParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1);
        divParams.setMargins(0, 0, 0, 16);
        divider.setLayoutParams(divParams);
        divider.setBackgroundColor(Color.parseColor("#EDE8F8"));
        layout.addView(divider);

        android.widget.TextView tvNoteLabel = new android.widget.TextView(this);
        tvNoteLabel.setText("YOUR NOTE");
        tvNoteLabel.setTextSize(10f);
        tvNoteLabel.setTextColor(Color.parseColor("#3A0CA3"));
        tvNoteLabel.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvNoteLabel.setLetterSpacing(0.07f);
        android.widget.LinearLayout.LayoutParams nlParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        nlParams.setMargins(0, 0, 0, 8);
        tvNoteLabel.setLayoutParams(nlParams);
        layout.addView(tvNoteLabel);

        android.widget.TextView tvNote = new android.widget.TextView(this);
        tvNote.setText(span.note == null || span.note.isEmpty()
                ? "No note added." : span.note);
        tvNote.setTextSize(13f);
        tvNote.setTextColor(span.note == null || span.note.isEmpty()
                ? Color.parseColor("#C4B5D9")
                : Color.parseColor("#333333"));
        tvNote.setLineSpacing(0, 1.5f);
        android.widget.LinearLayout.LayoutParams noteParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        noteParams.setMargins(0, 0, 0, 24);
        tvNote.setLayoutParams(noteParams);
        layout.addView(tvNote);
        android.app.Dialog viewer = new android.app.Dialog(this);  // ← MOVED UP

        com.google.android.material.button.MaterialButton btnAskAi =
                new com.google.android.material.button.MaterialButton(this);
        btnAskAi.setText("🤖  Ask AI About This");
        btnAskAi.setTextSize(13f);
        btnAskAi.setTextColor(Color.WHITE);
        android.widget.LinearLayout.LayoutParams aiParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 120);
        aiParams.setMargins(0, 8, 0, 0);
        btnAskAi.setLayoutParams(aiParams);
        try {
            btnAskAi.setBackgroundTintList(android.content.res.ColorStateList
                    .valueOf(Color.parseColor("#7B2FBE")));
            btnAskAi.setCornerRadius(28);
        } catch (Exception ignored) {}
        layout.addView(btnAskAi);

// When clicked, ask AI about this highlight
        btnAskAi.setOnClickListener(v -> {
            viewer.dismiss();
            askAiAboutHighlight(span.text);
        });

        com.google.android.material.button.MaterialButton btnDelete =
                new com.google.android.material.button.MaterialButton(this);
        btnDelete.setText("🗑️  Remove Highlight");
        btnDelete.setTextSize(13f);
        btnDelete.setTextColor(Color.parseColor("#DC2626"));
        android.widget.LinearLayout.LayoutParams delParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 120);
        btnDelete.setLayoutParams(delParams);
        try {
            btnDelete.setBackgroundTintList(android.content.res.ColorStateList
                    .valueOf(Color.parseColor("#FEE2E2")));
            btnDelete.setCornerRadius(28);
            btnDelete.setStrokeColor(android.content.res.ColorStateList
                    .valueOf(Color.parseColor("#DC2626")));
            btnDelete.setStrokeWidth(2);
        } catch (Exception ignored) {}
        layout.addView(btnDelete);

        viewer.setContentView(layout);
        if (viewer.getWindow() != null) {
            viewer.getWindow().setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            viewer.getWindow().setGravity(android.view.Gravity.BOTTOM);
            viewer.getWindow().setBackgroundDrawableResource(
                    android.R.color.transparent);
        }
        viewer.show();

        btnDelete.setOnClickListener(v -> {
            removeHighlight(span);
            viewer.dismiss();
        });
    }

    private void showLanguagePreferenceDialog(boolean isFromHighlight) {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setBackgroundResource(R.drawable.bg_bottom_sheet);
        layout.setPadding(60, 48, 60, 48);

        // Drag handle
        android.widget.LinearLayout handleRow = new android.widget.LinearLayout(this);
        handleRow.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams handleRowParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        handleRowParams.setMargins(0, 0, 0, 24);
        handleRow.setLayoutParams(handleRowParams);

        View handle = new View(this);
        android.widget.LinearLayout.LayoutParams handleParams =
                new android.widget.LinearLayout.LayoutParams(48, 5);
        android.graphics.drawable.GradientDrawable handleBg =
                new android.graphics.drawable.GradientDrawable();
        handleBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        handleBg.setCornerRadius(10f);
        handleBg.setColor(Color.parseColor("#E0D8F0"));
        handle.setBackground(handleBg);
        handle.setLayoutParams(handleParams);
        handleRow.addView(handle);
        layout.addView(handleRow);

        // Header
        android.widget.TextView tvHeader = new android.widget.TextView(this);
        tvHeader.setText("Choose Language");
        tvHeader.setTextSize(18f);
        tvHeader.setTextColor(Color.parseColor("#1A1A2E"));
        tvHeader.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvHeader.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams headerParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        headerParams.setMargins(0, 0, 0, 8);
        tvHeader.setLayoutParams(headerParams);
        layout.addView(tvHeader);

        // Description
        android.widget.TextView tvDesc = new android.widget.TextView(this);
        tvDesc.setText("How would you like to chat with BASA AI Tutor?");
        tvDesc.setTextSize(13f);
        tvDesc.setTextColor(Color.parseColor("#8A7AA0"));
        tvDesc.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams descParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        descParams.setMargins(0, 0, 0, 28);
        tvDesc.setLayoutParams(descParams);
        layout.addView(tvDesc);

        // Divider
        View divider = new View(this);
        android.widget.LinearLayout.LayoutParams divParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1);
        divParams.setMargins(0, 0, 0, 24);
        divider.setLayoutParams(divParams);
        divider.setBackgroundColor(Color.parseColor("#EDE8F8"));
        layout.addView(divider);

        // Language options
        String[] languages = {"Tagalog", "English", "Taglish"};
        String[] languageCodes = {"tagalog", "english", "taglish"};
        int[] bgColors = {
                Color.parseColor("#F4F0FA"),
                Color.parseColor("#EEF2FF"),
                Color.parseColor("#F0FDF4")
        };
        int[] textColors = {
                Color.parseColor("#3A0CA3"),
                Color.parseColor("#6366F1"),
                Color.parseColor("#7B2FBE")
        };
        int[] strokeColors = {
                Color.parseColor("#C4B5D9"),
                Color.parseColor("#A5B4FC"),
                Color.parseColor("#D8B4FE")
        };
        String[] subtitles = {
                "Sumasagot sa purong Filipino",
                "Responds in English only",
                "Mix ng Filipino at English"
        };
        String currLang = LanguagePreference.get(); // Example: "tagalog", "english", "taglish"

        langDialog = new android.app.Dialog(this);

        for (int i = 0; i < languages.length; i++) {
            final int index = i;
            final String langCode = languageCodes[i];

            // Card-style row
            android.widget.LinearLayout row = new android.widget.LinearLayout(this);
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(32, 24, 32, 24);
            row.setClickable(true);
            row.setFocusable(true);
            android.graphics.drawable.GradientDrawable rowBg =
                    new android.graphics.drawable.GradientDrawable();
            rowBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
            rowBg.setCornerRadius(20f);
            rowBg.setColor(bgColors[i]);
            rowBg.setStroke(currLang.equals(langCode) ? 4 : 2, strokeColors[i]);
            row.setBackground(rowBg);
            android.widget.LinearLayout.LayoutParams rowParams =
                    new android.widget.LinearLayout.LayoutParams(
                            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
            rowParams.setMargins(0, 0, 0, 12);
            row.setLayoutParams(rowParams);

            // Emoji & language label column
            android.widget.LinearLayout textCol = new android.widget.LinearLayout(this);
            textCol.setOrientation(android.widget.LinearLayout.VERTICAL);
            textCol.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                    0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            android.widget.TextView tvLang = new android.widget.TextView(this);
            tvLang.setText(languages[i]);
            tvLang.setTextSize(14f);
            tvLang.setTextColor(textColors[i]);
            tvLang.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            textCol.addView(tvLang);

            android.widget.TextView tvSub = new android.widget.TextView(this);
            tvSub.setText(subtitles[i]);
            tvSub.setTextSize(11f);
            tvSub.setTextColor(Color.parseColor("#8A7AA0"));
            android.widget.LinearLayout.LayoutParams subParams =
                    new android.widget.LinearLayout.LayoutParams(
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
            subParams.topMargin = 2;
            tvSub.setLayoutParams(subParams);
            textCol.addView(tvSub);
            row.addView(textCol);

            // Right chevron or checkmark
            android.widget.TextView tvMark = new android.widget.TextView(this);
            tvMark.setText(currLang.equals(langCode) ? "✓" : "›");
            tvMark.setTextSize(22f);
            tvMark.setTextColor(textColors[i]);
            tvMark.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.addView(tvMark);

            final android.app.Dialog finalLangDialog = langDialog;
            row.setOnClickListener(v -> {
                LanguagePreference.set(langCode);
                finalLangDialog.dismiss();

                if (isFromHighlight && pendingHighlightText != null) {
                    Intent intent = new Intent(ReadingQuizActivity.this, AiTutorActivity.class);
                    intent.putExtra("article_id", articleId);
                    intent.putExtra("article_title", articleTitle);
                    intent.putExtra("article_body", articleBody);
                    intent.putExtra("highlighted_text", pendingHighlightText);
                    intent.putExtra("preferred_language", LanguagePreference.get());
                    startActivity(intent);
                    pendingHighlightText = null;
                } else {
                    android.widget.Toast.makeText(ReadingQuizActivity.this,
                            "Language set to " + languages[index],
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            });

            layout.addView(row);
        }

        // Bottom note
        android.widget.TextView tvNote = new android.widget.TextView(this);
        tvNote.setText("You can change this anytime using the language selector");
        tvNote.setTextSize(11f);
        tvNote.setTextColor(Color.parseColor("#C4B5D9"));
        tvNote.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams noteParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        noteParams.setMargins(0, 16, 0, 0);
        tvNote.setLayoutParams(noteParams);
        layout.addView(tvNote);

        langDialog.setContentView(layout);
        if (langDialog.getWindow() != null) {
            langDialog.getWindow().setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            langDialog.getWindow().setGravity(android.view.Gravity.BOTTOM);
            langDialog.getWindow().setBackgroundDrawableResource(
                    android.R.color.transparent);
        }
        langDialog.show();
    }

    private void askAiAboutHighlight(String highlightedText) {
        pendingHighlightText = highlightedText;
        showLanguagePreferenceDialog(true);
    }

    private void removeHighlight(HighlightSpan span) {
        if (txtArticleBody.getText() instanceof android.text.Spannable) {
            android.text.Spannable spannable =
                    (android.text.Spannable) txtArticleBody.getText();
            android.text.style.BackgroundColorSpan[] spans =
                    spannable.getSpans(span.start, span.end,
                            android.text.style.BackgroundColorSpan.class);
            for (android.text.style.BackgroundColorSpan s : spans) {
                spannable.removeSpan(s);
            }
        }
        savedHighlights.remove(span);
        android.widget.Toast.makeText(this,
                "Highlight removed.",
                android.widget.Toast.LENGTH_SHORT).show();
    }


    // ── Apply highlight color to article text ─────────────────────────────────────
    private void applyHighlightToText(String text, int start, int end,
                                      int color, String note) {
        android.text.Spannable spannable;
        if (txtArticleBody.getText() instanceof android.text.Spannable) {
            spannable = (android.text.Spannable) txtArticleBody.getText();
        } else {
            spannable = new android.text.SpannableString(txtArticleBody.getText());
            txtArticleBody.setText(spannable,
                    android.widget.TextView.BufferType.SPANNABLE);
        }
        spannable.setSpan(
                new android.text.style.BackgroundColorSpan(color),
                start, end,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        savedHighlights.add(new HighlightSpan(start, end, color, text, note));
        android.widget.Toast.makeText(this,
                "Highlighted! Tap to view note.",
                android.widget.Toast.LENGTH_SHORT).show();
    }
    private void showColorPickerDialog(String selectedText, int start, int end) {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setBackgroundResource(R.drawable.bg_bottom_sheet);
        layout.setPadding(60, 48, 60, 48);

        // Drag handle
        android.widget.LinearLayout handleRow = new android.widget.LinearLayout(this);
        handleRow.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams handleRowParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        handleRowParams.setMargins(0, 0, 0, 24);
        handleRow.setLayoutParams(handleRowParams);
        View handle = new View(this);
        android.widget.LinearLayout.LayoutParams handleParams =
                new android.widget.LinearLayout.LayoutParams(48, 5);
        android.graphics.drawable.GradientDrawable handleBg =
                new android.graphics.drawable.GradientDrawable();
        handleBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        handleBg.setCornerRadius(10f);
        handleBg.setColor(Color.parseColor("#E0D8F0"));
        handle.setBackground(handleBg);
        handle.setLayoutParams(handleParams);
        handleRow.addView(handle);
        layout.addView(handleRow);

        // Header
        android.widget.TextView tvHeader = new android.widget.TextView(this);
        tvHeader.setText("Highlight Text");
        tvHeader.setTextSize(18f);
        tvHeader.setTextColor(Color.parseColor("#1A1A2E"));
        tvHeader.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvHeader.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams headerParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        headerParams.setMargins(0, 0, 0, 8);
        tvHeader.setLayoutParams(headerParams);
        layout.addView(tvHeader);

        // Selected text preview (subtitle)
        android.widget.TextView tvSelected = new android.widget.TextView(this);
        tvSelected.setText("\"" + selectedText + "\"");
        tvSelected.setTextSize(13f);
        tvSelected.setTextColor(Color.parseColor("#8A7AA0"));
        tvSelected.setGravity(android.view.Gravity.CENTER);
        tvSelected.setLineSpacing(0, 1.4f);
        android.widget.LinearLayout.LayoutParams selParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        selParams.setMargins(0, 0, 0, 28);
        tvSelected.setLayoutParams(selParams);
        layout.addView(tvSelected);

        // Divider
        View divider = new View(this);
        android.widget.LinearLayout.LayoutParams divParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1);
        divParams.setMargins(0, 0, 0, 24);
        divider.setLayoutParams(divParams);
        divider.setBackgroundColor(Color.parseColor("#EDE8F8"));
        layout.addView(divider);

        // Color picker label
        android.widget.TextView tvColorLabel = new android.widget.TextView(this);
        tvColorLabel.setText("CHOOSE HIGHLIGHT COLOR");
        tvColorLabel.setTextSize(10f);
        tvColorLabel.setTextColor(Color.parseColor("#3A0CA3"));
        tvColorLabel.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvColorLabel.setLetterSpacing(0.07f);
        android.widget.LinearLayout.LayoutParams colorLabelParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        colorLabelParams.setMargins(0, 0, 0, 12);
        tvColorLabel.setLayoutParams(colorLabelParams);
        layout.addView(tvColorLabel);

        // Color swatches row
        android.widget.LinearLayout colorRow = new android.widget.LinearLayout(this);
        colorRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        colorRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.LinearLayout.LayoutParams colorRowParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        colorRowParams.setMargins(0, 0, 0, 20);
        colorRow.setLayoutParams(colorRowParams);

        int[] highlightColors = {
                Color.parseColor("#FFD700"),
                Color.parseColor("#90EE90"),
                Color.parseColor("#FFB6C1"),
                Color.parseColor("#ADD8E6"),
                Color.parseColor("#FFD9A0"),
        };
        String[] colorNames = {"Yellow", "Green", "Pink", "Blue", "Orange"};
        final int[] chosenColor = {highlightColors[0]};

        for (int i = 0; i < highlightColors.length; i++) {
            final int color = highlightColors[i];
            final String name = colorNames[i];

            android.widget.LinearLayout swatchWrapper = new android.widget.LinearLayout(this);
            swatchWrapper.setOrientation(android.widget.LinearLayout.VERTICAL);
            swatchWrapper.setGravity(android.view.Gravity.CENTER);
            android.widget.LinearLayout.LayoutParams swatchWrapperParams =
                    new android.widget.LinearLayout.LayoutParams(
                            0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            swatchWrapper.setLayoutParams(swatchWrapperParams);

            View swatch = new View(this);
            android.widget.LinearLayout.LayoutParams swatchParams =
                    new android.widget.LinearLayout.LayoutParams(40, 40);
            swatchParams.setMargins(0, 0, 0, 4);
            swatch.setLayoutParams(swatchParams);
            android.graphics.drawable.GradientDrawable circle =
                    new android.graphics.drawable.GradientDrawable();
            circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            circle.setColor(color);
            circle.setStroke(i == 0 ? 4 : 0, Color.parseColor("#3A0CA3"));
            swatch.setBackground(circle);

            android.widget.TextView tvName = new android.widget.TextView(this);
            tvName.setText(name);
            tvName.setTextSize(9f);
            tvName.setTextColor(Color.parseColor("#8A7AA0"));
            tvName.setGravity(android.view.Gravity.CENTER);

            swatchWrapper.addView(swatch);
            swatchWrapper.addView(tvName);

            swatchWrapper.setOnClickListener(v -> {
                chosenColor[0] = color;
                for (int j = 0; j < colorRow.getChildCount(); j++) {
                    android.widget.LinearLayout w =
                            (android.widget.LinearLayout) colorRow.getChildAt(j);
                    View s = w.getChildAt(0);
                    android.graphics.drawable.GradientDrawable d =
                            new android.graphics.drawable.GradientDrawable();
                    d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                    d.setColor(highlightColors[j]);
                    d.setStroke(highlightColors[j] == color ? 4 : 0,
                            Color.parseColor("#3A0CA3"));
                    s.setBackground(d);
                }
            });

            colorRow.addView(swatchWrapper);
        }
        layout.addView(colorRow);

        // Divider
        View divider2 = new View(this);
        android.widget.LinearLayout.LayoutParams divParams2 =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1);
        divParams2.setMargins(0, 0, 0, 16);
        divider2.setLayoutParams(divParams2);
        divider2.setBackgroundColor(Color.parseColor("#EDE8F8"));
        layout.addView(divider2);

        // Note label
        android.widget.TextView tvNoteLabel = new android.widget.TextView(this);
        tvNoteLabel.setText("ADD A NOTE (optional)");
        tvNoteLabel.setTextSize(10f);
        tvNoteLabel.setTextColor(Color.parseColor("#3A0CA3"));
        tvNoteLabel.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvNoteLabel.setLetterSpacing(0.07f);
        android.widget.LinearLayout.LayoutParams noteLabelParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        noteLabelParams.setMargins(0, 0, 0, 8);
        tvNoteLabel.setLayoutParams(noteLabelParams);
        layout.addView(tvNoteLabel);

        // Note input
        android.widget.EditText etNote = new android.widget.EditText(this);
        etNote.setHint("Write your note here...");
        etNote.setHintTextColor(Color.parseColor("#C4B5D9"));
        etNote.setTextColor(Color.parseColor("#2D0F6F"));
        etNote.setTextSize(13f);
        etNote.setMinLines(3);
        etNote.setMaxLines(5);
        etNote.setGravity(android.view.Gravity.TOP);
        etNote.setBackgroundResource(R.drawable.bg_input_modern);
        etNote.setPadding(28, 20, 28, 20);
        android.widget.LinearLayout.LayoutParams noteParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        noteParams.setMargins(0, 0, 0, 20);
        etNote.setLayoutParams(noteParams);
        layout.addView(etNote);

        // Save button
        com.google.android.material.button.MaterialButton btnSave =
                new com.google.android.material.button.MaterialButton(this);
        btnSave.setText("Save Highlight");
        btnSave.setTextSize(13f);
        btnSave.setTextColor(Color.WHITE);
        android.widget.LinearLayout.LayoutParams btnParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 130);
        btnSave.setLayoutParams(btnParams);
        try {
            btnSave.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            Color.parseColor("#3A0CA3")));
            btnSave.setCornerRadius(28);
        } catch (Exception ignored) {}
        layout.addView(btnSave);

        // Bottom note
        android.widget.TextView tvNote = new android.widget.TextView(this);
        tvNote.setText("Highlights are saved to your reading notes");
        tvNote.setTextSize(11f);
        tvNote.setTextColor(Color.parseColor("#C4B5D9"));
        tvNote.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams footerParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        footerParams.setMargins(0, 16, 0, 0);
        tvNote.setLayoutParams(footerParams);
        layout.addView(tvNote);

        highlightDialog = new android.app.Dialog(this);
        highlightDialog.setContentView(layout);
        if (highlightDialog.getWindow() != null) {
            highlightDialog.getWindow().setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            highlightDialog.getWindow().setGravity(android.view.Gravity.BOTTOM);
            highlightDialog.getWindow().setBackgroundDrawableResource(
                    android.R.color.transparent);
            highlightDialog.getWindow().setSoftInputMode(
                    android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        highlightDialog.show();

        btnSave.setOnClickListener(v -> {
            String note = etNote.getText().toString().trim();
            applyHighlightToText(selectedText, start, end, chosenColor[0], note);
            saveHighlight(selectedText, note, chosenColor[0]);
            if (highlightDialog != null) highlightDialog.dismiss();
        });
    }

    private void saveHighlight(String text, String note, int color) {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("student_id",       userId);
                body.put("article_id",       articleId != null ? articleId : "");
                body.put("highlighted_text", text);
                body.put("note",             note);
                body.put("color",            String.format("#%06X", (0xFFFFFF & color)));

                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/highlights")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .post(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response response = http.newCall(request).execute();

                runOnUiThread(() -> {
                    if (response.isSuccessful()) {
                        android.widget.Toast.makeText(this,
                                "Highlight saved! 📝",
                                android.widget.Toast.LENGTH_SHORT).show();
                        if (highlightDialog != null)
                            highlightDialog.dismiss();
                    } else {
                        android.widget.Toast.makeText(this,
                                "Failed to save. Try again.",
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() ->
                        android.widget.Toast.makeText(this,
                                "Error saving highlight.",
                                android.widget.Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

// ── Build summary card and insert above article body ──────────────────────────

    private void buildSummaryCard() {
        // Find the LinearLayout inside the ScrollView
        android.widget.LinearLayout contentLayout =
                (android.widget.LinearLayout) scrollReading.getChildAt(0);
        if (contentLayout == null) return;

        // Create card
        cardSummary = new androidx.cardview.widget.CardView(this);
        android.widget.LinearLayout.LayoutParams cardParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, 0, 0, 24);
        cardSummary.setLayoutParams(cardParams);
        cardSummary.setRadius(16f);
        cardSummary.setCardElevation(0f);
        cardSummary.setCardBackgroundColor(Color.parseColor("#F4F0FA"));

        // Inner layout
        android.widget.LinearLayout inner = new android.widget.LinearLayout(this);
        inner.setOrientation(android.widget.LinearLayout.VERTICAL);
        inner.setPadding(40, 32, 40, 32);

        // Header row
        android.widget.LinearLayout headerRow = new android.widget.LinearLayout(this);
        headerRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        headerRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.LinearLayout.LayoutParams headerParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        headerParams.setMargins(0, 0, 0, 10);
        headerRow.setLayoutParams(headerParams);

        // 📖 emoji
        android.widget.TextView tvEmoji = new android.widget.TextView(this);
        tvEmoji.setText("📖");
        tvEmoji.setTextSize(16f);
        android.widget.LinearLayout.LayoutParams emojiParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        emojiParams.setMargins(0, 0, 8, 0);
        tvEmoji.setLayoutParams(emojiParams);
        headerRow.addView(tvEmoji);

        // Label
        android.widget.TextView tvLabel = new android.widget.TextView(this);
        tvLabel.setText("QUICK SUMMARY");
        tvLabel.setTextSize(10f);
        tvLabel.setTextColor(Color.parseColor("#3A0CA3"));
        tvLabel.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvLabel.setLetterSpacing(0.07f);
        headerRow.addView(tvLabel);
        inner.addView(headerRow);

        // Summary text
        txtSummary = new TextView(this);
        txtSummary.setText("Generating summary...");
        txtSummary.setTextSize(13f);
        txtSummary.setTextColor(Color.parseColor("#3A0CA3"));
        txtSummary.setLineSpacing(0, 1.6f);
        inner.addView(txtSummary);

        cardSummary.addView(inner);

        // Insert at index 2 — after meta row and title/divider
        // (0 = meta row, 1 = title, 2 = divider view, 3 = body)
        // We insert before the body text
        contentLayout.addView(cardSummary, 3);
    }

    private void updateSummaryCard(String summary) {
        if (txtSummary != null) {
            txtSummary.setText(summary);
        }
    }

    // ── Fetch definition from Groq ────────────────────────────────────────────

    private void fetchTaglishDefinition(String word) {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient.Builder()
                        .connectTimeout(15, TimeUnit.SECONDS)
                        .readTimeout(30,    TimeUnit.SECONDS)
                        .build();

                String prompt =
                        "You are a Filipino-English bilingual reading assistant for high school students. "
                                + "Given the word: \"" + word + "\"\n\n"
                                + "Respond in this EXACT JSON format only, no extra text:\n"
                                + "{\n"
                                + "  \"english\": \"A clear, simple English definition in 1-2 sentences.\",\n"
                                + "  \"taglish\": \"Isang madaling paliwanag sa Taglish. Halimbawa, ang salitang ito ay...\"\n"
                                + "}";

                JSONObject body = new JSONObject();
                body.put("model",       Config.GROQ_MODEL);
                body.put("max_tokens",  200);
                body.put("temperature", 0.3);

                JSONArray messages = new JSONArray();
                JSONObject msg = new JSONObject();
                msg.put("role",    "user");
                msg.put("content", prompt);
                messages.put(msg);
                body.put("messages", messages);

                Request request = new Request.Builder()
                        .url(Config.GROQ_URL)
                        .addHeader("Authorization", "Bearer " + Config.GROQ_API_KEY)
                        .addHeader("Content-Type",  "application/json")
                        .post(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response response = http.newCall(request).execute();
                String responseStr = response.body() != null
                        ? response.body().string() : "";

                // Parse Groq response
                JSONObject groqJson = new JSONObject(responseStr);
                String content = groqJson
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                        .trim();

                // Strip markdown fences if present
                if (content.startsWith("```")) {
                    content = content
                            .replaceAll("```json", "")
                            .replaceAll("```", "")
                            .trim();
                }

                JSONObject defJson  = new JSONObject(content);
                String englishDef   = defJson.optString("english",
                        "Definition not found.");
                String taglishDef   = defJson.optString("taglish",
                        "Hindi makuha ang paliwanag.");

                final String fWord    = word;
                final String fEnglish = englishDef;
                final String fTaglish = taglishDef;

                runOnUiThread(() -> updateVocabDialog(fWord, fEnglish, fTaglish));

            } catch (Exception e) {
                runOnUiThread(() -> updateVocabDialog(
                        word,
                        "Could not load definition. Check your connection.",
                        "Hindi makuha ang paliwanag. Subukan ulit."));
            }
        }).start();
    }

    // ── Update dialog after Groq responds ────────────────────────────────────

    private void updateVocabDialog(String word, String english, String taglish) {
        if (vocabDialog == null || !vocabDialog.isShowing()) return;

        View root = vocabDialog.getWindow().getDecorView();

        android.widget.TextView tvEn =
                (android.widget.TextView) root.findViewWithTag("tvEn");
        android.widget.TextView tvTl =
                (android.widget.TextView) root.findViewWithTag("tvTl");
        com.google.android.material.button.MaterialButton btnSave =
                (com.google.android.material.button.MaterialButton)
                        root.findViewWithTag("btnSave");

        if (tvEn != null) tvEn.setText(english);
        if (tvTl != null) tvTl.setText(taglish);

        if (btnSave != null) {
            btnSave.setEnabled(true);
            btnSave.setAlpha(1.0f);
            btnSave.setOnClickListener(v ->
                    saveWordToVocabulary(word, english, taglish));
        }
    }

    // =========================================================================
// Reading Progress — Save locally + sync to Supabase
// =========================================================================

    // =========================================================================
// Reading Progress — Save locally + sync to Supabase
// =========================================================================

    private void saveReadingProgress() {
        if (viewFlipper == null || viewFlipper.getDisplayedChild() != 0) return;
        if (articleId == null || articleId.isEmpty()) return;

        int progress = progressArticle != null ? progressArticle.getProgress() : 0;

        // ── 1. Save locally to SharedPreferences ─────────────────────────────
        SharedPreferences.Editor editor =
                getSharedPreferences("basa_reading_progress", MODE_PRIVATE).edit();

        editor.putInt   ("progress_"           + articleId, progress);
        editor.putString("last_article_id",                  articleId);
        editor.putString("last_article_title",               articleTitle      != null ? articleTitle      : "");
        editor.putString("last_article_body",                articleBody       != null ? articleBody       : "");
        editor.putString("last_article_type",                articleType       != null ? articleType       : "");
        editor.putString("last_article_difficulty",          articleDifficulty != null ? articleDifficulty : "");
        editor.apply();

        // ── 2. Sync to Supabase in background ────────────────────────────────
        syncProgressToSupabase(progress);
    }

    private void syncProgressToSupabase(int progress) {
        if (userId == null || userId.isEmpty()) return;
        if (articleId == null || articleId.isEmpty()) return;

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("student_id",   userId);
                body.put("article_id",   articleId);
                body.put("progress_pct", progress);
                body.put("updated_at",   new java.text.SimpleDateFormat(
                        "yyyy-MM-dd'T'HH:mm:ss'Z'",
                        java.util.Locale.getDefault())
                        .format(new java.util.Date()));

                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/reading_progress")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        // upsert: update if row exists, insert if not
                        .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                        .post(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                http.newCall(request).execute();
                // Silent fail — local save already guaranteed

            } catch (Exception ignored) {}
        }).start();
    }

    // ── Save to Supabase vocabulary table ─────────────────────────────────────

    private void saveWordToVocabulary(String word, String definition, String taglish) {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("student_id",    userId);
                body.put("word",          word);
                body.put("definition",    definition);
                body.put("taglish",       taglish);
                body.put("article_title", articleTitle != null ? articleTitle : "");

                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/vocabulary")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .post(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response response = http.newCall(request).execute();

                runOnUiThread(() -> {
                    if (response.isSuccessful()) {
                        android.widget.Toast.makeText(this,
                                "\"" + word + "\" saved to vocabulary!",
                                android.widget.Toast.LENGTH_SHORT).show();
                        if (vocabDialog != null) vocabDialog.dismiss();
                    } else {
                        android.widget.Toast.makeText(this,
                                "Failed to save. Try again.",
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() ->
                        android.widget.Toast.makeText(this,
                                "Error saving word.",
                                android.widget.Toast.LENGTH_SHORT).show());
            }
        }).start();
    }
}