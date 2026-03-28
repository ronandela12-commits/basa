package system.basa;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class student_data extends AppCompatActivity {

    private ImageButton btnBack;
    private TextView    studentAvatar, txtStudentName, txtStudentMeta;
    private TextView    txtProgressPct, txtArticleCount;
    private ProgressBar progressOverall, progressBar;
    private TextView    statArticles, statAvgScore, statStreak, statLevel;
    private TextView    txtEmpty;
    private RecyclerView rvActivity;

    private String accessToken = "";
    private String studentId   = "";

    private ActivityAdapter adapter;
    private List<ActivityItem> activityList = new ArrayList<>();

    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.student_data);

        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        accessToken = prefs.getString("access_token", "");

        // Get student data passed from StudentListActivity
        studentId = getIntent().getStringExtra("student_id");
        String studentName  = getIntent().getStringExtra("student_name");
        String studentGrade = getIntent().getStringExtra("student_grade");
        String studentStrand = getIntent().getStringExtra("student_strand");
        String studentSection = getIntent().getStringExtra("student_section");

        initViews();
        setupRecyclerView();
        setClickListeners();

        // Pre-fill name and meta from intent
        if (studentName != null) {
            String[] parts = studentName.split(" ");
            String initials = "";
            if (parts.length > 0 && !parts[0].isEmpty())
                initials += parts[0].charAt(0);
            if (parts.length > 1 && !parts[parts.length - 1].isEmpty())
                initials += parts[parts.length - 1].charAt(0);
            studentAvatar.setText(initials.toUpperCase());
            txtStudentName.setText(studentName);
        }

        if (studentGrade != null) {
            txtStudentMeta.setText(
                    "Grade " + studentGrade
                            + " · " + (studentStrand != null ? studentStrand : "")
                            + " · " + (studentSection != null ? studentSection : ""));
        }

        if (studentId != null) loadStudentData();
    }

    // =========================================================================
    // View Binding
    // =========================================================================

    private void initViews() {
        btnBack         = findViewById(R.id.btnBack);
        studentAvatar   = findViewById(R.id.studentAvatar);
        txtStudentName  = findViewById(R.id.txtStudentName);
        txtStudentMeta  = findViewById(R.id.txtStudentMeta);
        txtProgressPct  = findViewById(R.id.txtProgressPct);
        txtArticleCount = findViewById(R.id.txtArticleCount);
        progressOverall = findViewById(R.id.progressOverall);
        progressBar     = findViewById(R.id.progressBar);
        statArticles    = findViewById(R.id.statArticles);
        statAvgScore    = findViewById(R.id.statAvgScore);
        statStreak      = findViewById(R.id.statStreak);
        statLevel       = findViewById(R.id.statLevel);
        txtEmpty        = findViewById(R.id.txtEmpty);
        rvActivity      = findViewById(R.id.rvActivity);
    }

    // =========================================================================
    // RecyclerView
    // =========================================================================

    private void setupRecyclerView() {
        adapter = new ActivityAdapter(activityList);
        rvActivity.setLayoutManager(new LinearLayoutManager(this));
        rvActivity.setAdapter(adapter);
        rvActivity.setNestedScrollingEnabled(false);
    }

    // =========================================================================
    // Load Student Data from Supabase
    // =========================================================================

    private void loadStudentData() {
        progressBar.setVisibility(View.VISIBLE);

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                // Student profile
                Request profileReq = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?id=eq." + studentId
                                + "&select=first_name,last_name,grade,strand,"
                                + "section,streak,level")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response profileRes = http.newCall(profileReq).execute();
                JSONArray profileArr = new JSONArray(
                        profileRes.body() != null ? profileRes.body().string() : "[]");

                // Quiz results for this student
                Request quizReq = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/quiz_results?student_id=eq." + studentId
                                + "&select=score,article_title,taken_at"
                                + "&order=taken_at.desc")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response quizRes = http.newCall(quizReq).execute();
                JSONArray quizArr = new JSONArray(
                        quizRes.body() != null ? quizRes.body().string() : "[]");

                // Calculate stats
                int totalScore    = 0;
                int articlesRead  = quizArr.length();
                for (int i = 0; i < quizArr.length(); i++) {
                    totalScore += quizArr.getJSONObject(i).optInt("score", 0);
                }
                int avgScore   = articlesRead > 0 ? totalScore / articlesRead : 0;
                int progressPct = Math.min((articlesRead * 100) / 20, 100);

                // Student profile fields
                int    streak = 0;
                String level  = "Easy";
                if (profileArr.length() > 0) {
                    JSONObject p = profileArr.getJSONObject(0);
                    streak = p.optInt("streak", 0);
                    level  = p.optString("level", "Easy");
                }

                // Build activity list
                List<ActivityItem> items = new ArrayList<>();
                for (int i = 0; i < quizArr.length(); i++) {
                    JSONObject q     = quizArr.getJSONObject(i);
                    String title     = q.optString("article_title", "Article");
                    int    score     = q.optInt("score", 0);
                    String takenAt   = q.optString("taken_at", "");

                    // Format date: "2026-03-19T10:30:00Z" → "Mar 19"
                    String dateStr = "";
                    try {
                        java.text.SimpleDateFormat in =
                                new java.text.SimpleDateFormat(
                                        "yyyy-MM-dd'T'HH:mm:ss",
                                        java.util.Locale.US);
                        java.text.SimpleDateFormat out =
                                new java.text.SimpleDateFormat(
                                        "MMM dd", java.util.Locale.US);
                        dateStr = out.format(in.parse(
                                takenAt.replace("Z", "")));
                    } catch (Exception ignored) {
                        dateStr = "";
                    }

                    items.add(new ActivityItem(title, score, dateStr));
                }

                final int    fAvg        = avgScore;
                final int    fArticles   = articlesRead;
                final int    fProgress   = progressPct;
                final int    fStreak     = streak;
                final String fLevel      = level;
                final List<ActivityItem> fItems = items;

                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);

                    // Stats
                    statArticles.setText(String.valueOf(fArticles));
                    statAvgScore.setText(fAvg + "%");
                    statStreak.setText(fStreak + "🔥");
                    statLevel.setText(fLevel);

                    // Progress bar
                    progressOverall.setProgress(fProgress);
                    txtProgressPct.setText(fProgress + "% completed");
                    txtArticleCount.setText(fArticles + " / 20 articles");

                    // Activity list
                    activityList.clear();
                    activityList.addAll(fItems);
                    adapter.notifyDataSetChanged();

                    if (fItems.isEmpty()) {
                        txtEmpty.setVisibility(View.VISIBLE);
                        rvActivity.setVisibility(View.GONE);
                    } else {
                        txtEmpty.setVisibility(View.GONE);
                        rvActivity.setVisibility(View.VISIBLE);
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() ->
                        progressBar.setVisibility(View.GONE));
            }
        }).start();
    }

    // =========================================================================
    // Click Listeners
    // =========================================================================

    private void setClickListeners() {
        btnBack.setOnClickListener(v -> {
            finish();
            overridePendingTransition(
                    android.R.anim.fade_in, android.R.anim.slide_out_right);
        });
    }

    // =========================================================================
    // Data Model
    // =========================================================================

    static class ActivityItem {
        String title, date;
        int    score;

        ActivityItem(String title, int score, String date) {
            this.title = title;
            this.score = score;
            this.date  = date;
        }
    }

    // =========================================================================
    // Adapter
    // =========================================================================

    class ActivityAdapter extends RecyclerView.Adapter<ActivityAdapter.VH> {

        private List<ActivityItem> items;

        ActivityAdapter(List<ActivityItem> items) {
            this.items = items;
        }

        @Override
        public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            // Build item card programmatically
            MaterialCardView card = new MaterialCardView(student_data.this);
            card.setLayoutParams(new RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT,
                    RecyclerView.LayoutParams.WRAP_CONTENT));
            ((RecyclerView.LayoutParams) card.getLayoutParams())
                    .setMargins(0, 0, 0, 24);
            card.setRadius(28f);
            card.setCardElevation(0f);
            card.setStrokeColor(0xFFEDE8F8);
            card.setStrokeWidth(3);

            android.widget.LinearLayout row = new android.widget.LinearLayout(
                    student_data.this);
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);

            // Color bar
            View bar = new View(student_data.this);
            android.widget.LinearLayout.LayoutParams barParams =
                    new android.widget.LinearLayout.LayoutParams(10, 0);
            barParams.height = android.widget.LinearLayout.LayoutParams.MATCH_PARENT;
            bar.setMinimumHeight(120);
            bar.setBackgroundColor(0xFF7B2FBE);
            bar.setTag("bar");
            row.addView(bar, barParams);

            // Text column
            android.widget.LinearLayout col = new android.widget.LinearLayout(
                    student_data.this);
            col.setOrientation(android.widget.LinearLayout.VERTICAL);
            android.widget.LinearLayout.LayoutParams colParams =
                    new android.widget.LinearLayout.LayoutParams(
                            0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            colParams.setMargins(28, 24, 24, 24);

            TextView tvTitle = new TextView(student_data.this);
            tvTitle.setTag("title");
            tvTitle.setTextSize(12f);
            tvTitle.setTextColor(0xFF1A1A2E);
            tvTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            tvTitle.setLineSpacing(0, 1.3f);

            TextView tvDate = new TextView(student_data.this);
            tvDate.setTag("date");
            tvDate.setTextSize(10f);
            tvDate.setTextColor(0xFF8A7AA0);
            android.widget.LinearLayout.LayoutParams dateParams =
                    new android.widget.LinearLayout.LayoutParams(
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
            dateParams.topMargin = 4;

            col.addView(tvTitle);
            col.addView(tvDate, dateParams);
            row.addView(col, colParams);

            // Score
            TextView tvScore = new TextView(student_data.this);
            tvScore.setTag("score");
            tvScore.setTextSize(15f);
            tvScore.setTextColor(0xFF7B2FBE);
            tvScore.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            android.widget.LinearLayout.LayoutParams scoreParams =
                    new android.widget.LinearLayout.LayoutParams(
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
            scoreParams.setMargins(0, 0, 28, 0);
            row.addView(tvScore, scoreParams);

            card.addView(row);
            return new VH(card);
        }

        @Override
        public void onBindViewHolder(VH holder, int position) {
            ActivityItem item = items.get(position);

            MaterialCardView card = (MaterialCardView) holder.itemView;
            android.widget.LinearLayout row =
                    (android.widget.LinearLayout) card.getChildAt(0);

            // Color bar by score
            View bar = row.findViewWithTag("bar");
            if (item.score >= 80)      bar.setBackgroundColor(0xFF7B2FBE);
            else if (item.score >= 60) bar.setBackgroundColor(0xFFF59E0B);
            else                       bar.setBackgroundColor(0xFFEF4444);

            android.widget.LinearLayout col = row.findViewWithTag("title") != null
                    ? (android.widget.LinearLayout) ((TextView) row.findViewWithTag("title")).getParent()
                    : (android.widget.LinearLayout) row.getChildAt(1);

            ((TextView) row.findViewWithTag("title")).setText(item.title);
            ((TextView) row.findViewWithTag("date")).setText(item.date);
            ((TextView) row.findViewWithTag("score")).setText(item.score + "%");
        }

        @Override
        public int getItemCount() { return items.size(); }

        class VH extends RecyclerView.ViewHolder {
            VH(View v) { super(v); }
        }
    }
}