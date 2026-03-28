package system.basa;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowInsetsControllerCompat;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class ProgressActivity extends AppCompatActivity {

    private static final String TAG          = "ProgressActivity";
    private static final int    TOTAL_ARTICLES = 20; // target article count

    private ImageButton btnBack;
    private ProgressBar progressOverall, progressEasy, progressMedium, progressHard;
    private TextView    txtProgressPct, txtArticleCount;
    private TextView    statArticles, statAvgScore, statStreak, statLevel;
    private TextView    txtEasyCount, txtMediumCount, txtHardCount;
    private LineChart   lineChart;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(0xFF7B2FBE);
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        setContentView(R.layout.activity_progress);

        initViews();
        loadProgressFromSupabase();
    }

    // =========================================================================
    // View Binding
    // =========================================================================

    private void initViews() {
        btnBack         = findViewById(R.id.btnBack);
        progressOverall = findViewById(R.id.progressOverall);
        progressEasy    = findViewById(R.id.progressEasy);
        progressMedium  = findViewById(R.id.progressMedium);
        progressHard    = findViewById(R.id.progressHard);
        txtProgressPct  = findViewById(R.id.txtProgressPct);
        txtArticleCount = findViewById(R.id.txtArticleCount);
        statArticles    = findViewById(R.id.statArticles);
        statAvgScore    = findViewById(R.id.statAvgScore);
        statStreak      = findViewById(R.id.statStreak);
        statLevel       = findViewById(R.id.statLevel);
        txtEasyCount    = findViewById(R.id.txtEasyCount);
        txtMediumCount  = findViewById(R.id.txtMediumCount);
        txtHardCount    = findViewById(R.id.txtHardCount);
        lineChart       = findViewById(R.id.lineChart);

        btnBack.setOnClickListener(v -> {
            finish();
            overridePendingTransition(
                    android.R.anim.fade_in,
                    android.R.anim.slide_out_right);
        });
    }

    // =========================================================================
    // Supabase Data Loading
    // =========================================================================

    /**
     * Fetches all progress data from Supabase on a background thread.
     *
     * Queries:
     *   1. students      → streak, level
     *   2. quiz_results  → all results for this student (score, article_id, taken_at)
     *   3. articles      → difficulty of each article (to count easy/med/hard)
     */
    private void loadProgressFromSupabase() {
        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        String accessToken = prefs.getString("access_token", "");
        String userId      = prefs.getString("user_id", "");

        if (accessToken.isEmpty() || userId.isEmpty()) {
            Log.w(TAG, "No session — showing empty state");
            showEmptyState();
            return;
        }

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                // ── Query 1: Student profile (streak + level) ─────────────────
                Request studentReq = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?id=eq." + userId
                                + "&select=streak,level")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response studentRes = http.newCall(studentReq).execute();
                String studentStr = studentRes.body() != null
                        ? studentRes.body().string() : "[]";
                JSONArray studentArr = new JSONArray(studentStr);

                int    streak = 0;
                String level  = "Easy";

                if (studentArr.length() > 0) {
                    JSONObject s = studentArr.getJSONObject(0);
                    streak = s.optInt("streak", 0);
                    level  = s.optString("level", "Easy");
                }

                // ── Query 2: All quiz results for this student ─────────────────
                // Order by taken_at so chart shows chronological score history
                Request resultsReq = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/quiz_results?student_id=eq." + userId
                                + "&select=score,article_id,taken_at"
                                + "&order=taken_at.asc")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response resultsRes = http.newCall(resultsReq).execute();
                String resultsStr = resultsRes.body() != null
                        ? resultsRes.body().string() : "[]";
                JSONArray resultsArr = new JSONArray(resultsStr);

                int articlesRead = resultsArr.length();
                int totalScore   = 0;
                ArrayList<Float>  scoreHistory  = new ArrayList<>();
                ArrayList<String> articleIds    = new ArrayList<>();

                for (int i = 0; i < resultsArr.length(); i++) {
                    JSONObject r = resultsArr.getJSONObject(i);
                    int s = r.optInt("score", 0);
                    totalScore += s;
                    scoreHistory.add((float) s);
                    String aid = r.optString("article_id", "");
                    if (!aid.isEmpty()) articleIds.add(aid);
                }

                int avgScore = articlesRead > 0 ? totalScore / articlesRead : 0;

                // ── Query 3: Get difficulty of each attempted article ──────────
                // Build comma-separated list of article IDs for the IN filter
                int easyDone = 0, medDone = 0, hardDone = 0;

                if (!articleIds.isEmpty()) {
                    StringBuilder idList = new StringBuilder();
                    for (int i = 0; i < articleIds.size(); i++) {
                        idList.append("\"").append(articleIds.get(i)).append("\"");
                        if (i < articleIds.size() - 1) idList.append(",");
                    }

                    Request articlesReq = new Request.Builder()
                            .url(Config.SUPABASE_URL
                                    + "/rest/v1/articles"
                                    + "?id=in.(" + idList + ")"
                                    + "&select=id,difficulty")
                            .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                            .addHeader("Authorization", "Bearer " + accessToken)
                            .build();

                    Response articlesRes = http.newCall(articlesReq).execute();
                    String articlesStr = articlesRes.body() != null
                            ? articlesRes.body().string() : "[]";
                    JSONArray articlesArr = new JSONArray(articlesStr);

                    for (int i = 0; i < articlesArr.length(); i++) {
                        String diff = articlesArr.getJSONObject(i)
                                .optString("difficulty", "Easy");
                        switch (diff.toLowerCase()) {
                            case "easy":   easyDone++; break;
                            case "medium": medDone++;  break;
                            case "hard":   hardDone++; break;
                        }
                    }
                }

                // ── Get total article counts per difficulty ────────────────────
                Request allArticlesReq = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/articles?select=difficulty")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response allArticlesRes = http.newCall(allArticlesReq).execute();
                String allArticlesStr = allArticlesRes.body() != null
                        ? allArticlesRes.body().string() : "[]";
                JSONArray allArticlesArr = new JSONArray(allArticlesStr);

                int easyTotal = 0, medTotal = 0, hardTotal = 0;
                for (int i = 0; i < allArticlesArr.length(); i++) {
                    String diff = allArticlesArr.getJSONObject(i)
                            .optString("difficulty", "Easy");
                    switch (diff.toLowerCase()) {
                        case "easy":   easyTotal++; break;
                        case "medium": medTotal++;  break;
                        case "hard":   hardTotal++;  break;
                    }
                }

                // ── Final values (effectively final for lambda) ───────────────
                final int    fArticlesRead = articlesRead;
                final int    fAvgScore     = avgScore;
                final int    fStreak       = streak;
                final String fLevel        = level;
                final int    fEasyDone     = easyDone;
                final int    fMedDone      = medDone;
                final int    fHardDone     = hardDone;
                final int    fEasyTotal    = easyTotal;
                final int    fMedTotal     = medTotal;
                final int    fHardTotal    = hardTotal;
                final ArrayList<Float> fScoreHistory = scoreHistory;

                runOnUiThread(() -> {
                    updateUI(fArticlesRead, fAvgScore, fStreak, fLevel,
                            fEasyDone, fMedDone, fHardDone,
                            fEasyTotal, fMedTotal, fHardTotal);
                    setupLineChart(fScoreHistory);
                });

            } catch (Exception e) {
                Log.e(TAG, "Supabase error: " + e.getMessage());
                runOnUiThread(this::showEmptyState);
            }
        }).start();
    }

    // =========================================================================
    // Update UI
    // =========================================================================

    private void updateUI(int articlesRead, int avgScore, int streak, String level,
                          int easyDone, int medDone, int hardDone,
                          int easyTotal, int medTotal, int hardTotal) {

        // ── Overall progress ──────────────────────────────────────────────────
        int overallPct = TOTAL_ARTICLES > 0
                ? Math.min((articlesRead * 100) / TOTAL_ARTICLES, 100) : 0;
        progressOverall.setProgress(overallPct);
        txtProgressPct.setText(overallPct + "% completed");
        txtArticleCount.setText(articlesRead + " / " + TOTAL_ARTICLES + " articles");

        // ── Stat tiles ────────────────────────────────────────────────────────
        statArticles.setText(String.valueOf(articlesRead));
        statAvgScore.setText(avgScore + "%");
        statStreak.setText(streak + " 🔥");
        statLevel.setText(levelShort(level));

        // ── Difficulty progress bars ──────────────────────────────────────────
        int easyPct = easyTotal > 0
                ? (int)((easyDone / (float) easyTotal) * 100) : 0;
        int medPct  = medTotal  > 0
                ? (int)((medDone  / (float) medTotal)  * 100) : 0;
        int hardPct = hardTotal > 0
                ? (int)((hardDone / (float) hardTotal) * 100) : 0;

        progressEasy.setProgress(easyPct);
        progressMedium.setProgress(medPct);
        progressHard.setProgress(hardPct);

        txtEasyCount.setText(easyDone + "/" + easyTotal);
        txtMediumCount.setText(medDone + "/" + medTotal);
        txtHardCount.setText(hardDone + "/" + hardTotal);
    }

    // =========================================================================
    // Line Chart
    // =========================================================================

    private void setupLineChart(ArrayList<Float> scores) {
        if (scores == null || scores.isEmpty()) {
            lineChart.setVisibility(View.GONE);
            return;
        }

        lineChart.setVisibility(View.VISIBLE);

        ArrayList<Entry> entries = new ArrayList<>();
        for (int i = 0; i < scores.size(); i++) {
            entries.add(new Entry(i, scores.get(i)));
        }

        LineDataSet dataSet = new LineDataSet(entries, "Score %");
        dataSet.setColor(0xFF7B2FBE);
        dataSet.setCircleColor(0xFF7B2FBE);
        dataSet.setLineWidth(2f);
        dataSet.setCircleRadius(4f);
        dataSet.setDrawValues(false);
        dataSet.setMode(LineDataSet.Mode.CUBIC_BEZIER);
        dataSet.setDrawFilled(true);
        dataSet.setFillColor(0xFF7B2FBE);
        dataSet.setFillAlpha(20);

        lineChart.setData(new LineData(dataSet));
        lineChart.getDescription().setEnabled(false);
        lineChart.getLegend().setEnabled(false);
        lineChart.getAxisRight().setEnabled(false);
        lineChart.setTouchEnabled(true);
        lineChart.setDragEnabled(true);
        lineChart.setScaleEnabled(false);

        XAxis xAxis = lineChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setGranularity(1f);
        xAxis.setTextColor(0xFFAAAAAA);
        xAxis.setTextSize(10f);

        lineChart.getAxisLeft().setTextColor(0xFFAAAAAA);
        lineChart.getAxisLeft().setTextSize(10f);
        lineChart.getAxisLeft().setAxisMinimum(0f);
        lineChart.getAxisLeft().setAxisMaximum(100f);
        lineChart.getAxisLeft().setGranularity(20f);

        lineChart.animateX(800);
        lineChart.invalidate();
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    /** Shows zeros across all fields if data fails to load. */
    private void showEmptyState() {
        progressOverall.setProgress(0);
        txtProgressPct.setText("0% completed");
        txtArticleCount.setText("0 / " + TOTAL_ARTICLES + " articles");
        statArticles.setText("0");
        statAvgScore.setText("0%");
        statStreak.setText("0 🔥");
        statLevel.setText("Easy");
        progressEasy.setProgress(0);
        progressMedium.setProgress(0);
        progressHard.setProgress(0);
        txtEasyCount.setText("0/0");
        txtMediumCount.setText("0/0");
        txtHardCount.setText("0/0");
        lineChart.setVisibility(View.GONE);
    }

    /** Converts full level name to short display label. */
    private String levelShort(String level) {
        if (level == null) return "Easy";
        switch (level.toLowerCase()) {
            case "medium": return "Med";
            case "hard":   return "Hard";
            default:       return "Easy";
        }
    }
}