package system.basa;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class TeacherDashboardActivity extends AppCompatActivity {

    private static final String TAG = "TeacherDashboard";

    // ─── Drawer ───────────────────────────────────────────────────────────────
    private DrawerLayout drawerLayout;
    private LinearLayout navHome, navArticles, navAiTutor,
            navProgress, navLeaderboard, navSettings, navLogout;
    private TextView drawerStudentName, drawerGradeStrand, drawerStreak;

    // ─── Header ───────────────────────────────────────────────────────────────
    private ImageButton btnMenu, btnNotification;
    private TextView    teacherAvatar, txtWelcome, txtTeacherName, txtDeptBadge;

    // ─── Stats ────────────────────────────────────────────────────────────────
    private TextView statStudents, statClassAvg, statActive, statArticlesTotal;

    // ─── Chart ────────────────────────────────────────────────────────────────
    private BarChart barChart;

    // ─── Student cards ────────────────────────────────────────────────────────
    private CardView cardStudent1, cardStudent2;
    private TextView txtSeeAll;

    // ─── Session ──────────────────────────────────────────────────────────────
    private String accessToken = "";
    private String userId      = "";

    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_teacher_dashboard);

        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        accessToken = prefs.getString("access_token", "");
        userId      = prefs.getString("user_id", "");

        initViews();
        setupBarChart();
        setClickListeners();
        loadDashboard();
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

        btnMenu         = findViewById(R.id.btnMenu);
        btnNotification = findViewById(R.id.btnNotification);
        teacherAvatar   = findViewById(R.id.teacherAvatar);
        txtWelcome      = findViewById(R.id.txtWelcome);
        txtTeacherName  = findViewById(R.id.txtTeacherName);
        txtDeptBadge    = findViewById(R.id.txtDeptBadge);

        statStudents      = findViewById(R.id.statStudents);
        statClassAvg      = findViewById(R.id.statClassAvg);
        statActive        = findViewById(R.id.statActive);
        statArticlesTotal = findViewById(R.id.statArticlesTotal);

        barChart = findViewById(R.id.barChart);

        cardStudent1 = findViewById(R.id.cardStudent1);
        cardStudent2 = findViewById(R.id.cardStudent2);
        txtSeeAll    = findViewById(R.id.txtSeeAll);
    }

    // =========================================================================
    // Load Dashboard from Supabase
    // =========================================================================

    /**
     * Loads all dashboard data from Supabase using the actual schema:
     *
     *   1. teachers        → teacher name + department
     *   2. students        → ALL students (no teacher_id in schema)
     *   3. quiz_results    → ALL results to calculate class avg + article count
     *
     * Note: Your schema has no teacher_id on students, so stats show
     * school-wide data. Add teacher_id to students table if you want
     * per-teacher filtering later.
     */
    private void loadDashboard() {
        // Show fallback while loading
        txtWelcome.setText("Good morning,");
        txtTeacherName.setText("Professor!");
        txtDeptBadge.setText("📚  Loading...");
        teacherAvatar.setText("TP");
        statStudents.setText("—");
        statClassAvg.setText("—");
        statActive.setText("—");
        statArticlesTotal.setText("—");
        drawerStudentName.setText("Teacher");
        drawerGradeStrand.setText("Loading...");
        drawerStreak.setText("👨‍🏫 Teacher");

        if (accessToken.isEmpty() || userId.isEmpty()) {
            Log.w(TAG, "No session found");
            return;
        }

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                // ── Query 1: Teacher profile ───────────────────────────────────
                Request teacherReq = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/teachers?id=eq." + userId
                                + "&select=first_name,last_name,department")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response teacherRes = http.newCall(teacherReq).execute();
                String teacherStr = teacherRes.body() != null
                        ? teacherRes.body().string() : "[]";
                JSONArray teacherArr = new JSONArray(teacherStr);

                if (teacherArr.length() == 0) {
                    Log.w(TAG, "Teacher not found in DB");
                    return;
                }

                JSONObject teacher  = teacherArr.getJSONObject(0);
                String firstName    = teacher.optString("first_name", "Professor");
                String lastName     = teacher.optString("last_name",  "");
                String department   = teacher.optString("department", "Department");

                // ── Query 2: All students ─────────────────────────────────────
                // Your schema has no teacher_id on students — shows school-wide
                Request studentsReq = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students"
                                + "?select=id,first_name,last_name,streak,level")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response studentsRes = http.newCall(studentsReq).execute();
                String studentsStr = studentsRes.body() != null
                        ? studentsRes.body().string() : "[]";
                JSONArray studentsArr = new JSONArray(studentsStr);

                int totalStudents = studentsArr.length();
                int activeCount   = 0;
                for (int i = 0; i < studentsArr.length(); i++) {
                    if (studentsArr.getJSONObject(i).optInt("streak", 0) > 0)
                        activeCount++;
                }

                // ── Query 3: All quiz results ─────────────────────────────────
                Request quizReq = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/quiz_results"
                                + "?select=score,student_id,taken_at"
                                + "&order=taken_at.desc")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response quizRes = http.newCall(quizReq).execute();
                String quizStr = quizRes.body() != null
                        ? quizRes.body().string() : "[]";
                JSONArray quizArr = new JSONArray(quizStr);

                int totalScore    = 0;
                int totalArticles = quizArr.length();
                for (int i = 0; i < quizArr.length(); i++) {
                    totalScore += quizArr.getJSONObject(i).optInt("score", 0);
                }
                int classAvg = totalArticles > 0 ? totalScore / totalArticles : 0;

                // ── Build weekly score trend for bar chart (last 7 days) ───────
                // Group scores by day index (0 = 7 days ago, 6 = today)
                float[] weeklyScores = new float[7];
                int[]   weeklyCounts = new int[7];
                long    nowMs        = System.currentTimeMillis();
                long    dayMs        = 24 * 60 * 60 * 1000L;

                for (int i = 0; i < quizArr.length(); i++) {
                    String takenAt = quizArr.getJSONObject(i)
                            .optString("taken_at", "");
                    if (takenAt.isEmpty()) continue;

                    try {
                        // Parse ISO date: "2026-03-19T10:30:00Z"
                        java.text.SimpleDateFormat sdf =
                                new java.text.SimpleDateFormat(
                                        "yyyy-MM-dd'T'HH:mm:ss",
                                        java.util.Locale.US);
                        sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                        long takenMs = sdf.parse(
                                takenAt.replace("Z", "")).getTime();
                        long daysAgo = (nowMs - takenMs) / dayMs;

                        if (daysAgo >= 0 && daysAgo < 7) {
                            int idx = (int)(6 - daysAgo); // 6 = today
                            weeklyScores[idx] += quizArr.getJSONObject(i)
                                    .optInt("score", 0);
                            weeklyCounts[idx]++;
                        }
                    } catch (Exception ignored) {}
                }

                // Average each day — default to 0 if no data
                float[] weeklyAvg = new float[7];
                for (int i = 0; i < 7; i++) {
                    weeklyAvg[i] = weeklyCounts[i] > 0
                            ? weeklyScores[i] / weeklyCounts[i] : 0f;
                }

                // ── Get top 2 students by avg score for the preview cards ──────
                // Build per-student score map from quiz results
                java.util.HashMap<String, int[]> scoreMap = new java.util.HashMap<>();
                for (int i = 0; i < quizArr.length(); i++) {
                    String sid   = quizArr.getJSONObject(i).optString("student_id");
                    int    score = quizArr.getJSONObject(i).optInt("score", 0);
                    if (!scoreMap.containsKey(sid))
                        scoreMap.put(sid, new int[]{0, 0});
                    scoreMap.get(sid)[0] += score;
                    scoreMap.get(sid)[1]++;
                }

                // Find top 2 students
                String top1Name = "—", top1Meta = "—", top1Score = "—", top1Level = "";
                String top2Name = "—", top2Meta = "—", top2Score = "—", top2Level = "";
                int    top1Avg  = -1, top2Avg = -1;

                for (int i = 0; i < studentsArr.length(); i++) {
                    JSONObject s  = studentsArr.getJSONObject(i);
                    String     id = s.optString("id");
                    if (!scoreMap.containsKey(id)) continue;

                    int[] stats  = scoreMap.get(id);
                    int   avg    = stats[1] > 0 ? stats[0] / stats[1] : 0;
                    int   arts   = stats[1];
                    String name  = s.optString("first_name", "") + " "
                            + s.optString("last_name", "");
                    String level = s.optString("level", "Easy");

                    if (avg > top1Avg) {
                        // Shift old top1 to top2
                        top2Avg   = top1Avg;
                        top2Name  = top1Name;
                        top2Meta  = top1Meta;
                        top2Score = top1Score;
                        top2Level = top1Level;

                        top1Avg   = avg;
                        top1Name  = name.trim();
                        top1Meta  = arts + " articles · Avg " + avg + "%";
                        top1Score = avg + "%";
                        top1Level = level;
                    } else if (avg > top2Avg) {
                        top2Avg   = avg;
                        top2Name  = name.trim();
                        top2Meta  = arts + " articles · Avg " + avg + "%";
                        top2Score = avg + "%";
                        top2Level = level;
                    }
                }

                // Final effectively-final vars for UI thread
                final String  fFirst     = firstName;
                final String  fLast      = lastName;
                final String  fDept      = department;
                final int     fStudents  = totalStudents;
                final int     fActive    = activeCount;
                final int     fAvg       = classAvg;
                final int     fArticles  = totalArticles;
                final float[] fWeekly    = weeklyAvg;
                final String  fTop1Name  = top1Name;
                final String  fTop1Meta  = top1Meta;
                final String  fTop1Score = top1Score;
                final String  fTop1Level = top1Level;
                final String  fTop2Name  = top2Name;
                final String  fTop2Meta  = top2Meta;
                final String  fTop2Score = top2Score;
                final String  fTop2Level = top2Level;

                runOnUiThread(() -> {
                    // Header
                    txtWelcome.setText("Good morning,");
                    txtTeacherName.setText("Prof. " + fLast + "!");
                    txtDeptBadge.setText("📚  " + fDept);

                    String initials = "";
                    if (!fFirst.isEmpty()) initials += fFirst.charAt(0);
                    if (!fLast.isEmpty())  initials += fLast.charAt(0);
                    teacherAvatar.setText(initials.toUpperCase());

                    // Stats
                    statStudents.setText(String.valueOf(fStudents));
                    statClassAvg.setText(fAvg + "%");
                    statActive.setText(String.valueOf(fActive));
                    statArticlesTotal.setText(String.valueOf(fArticles));

                    // Drawer
                    drawerStudentName.setText("Prof. " + fFirst + " " + fLast);
                    drawerGradeStrand.setText(fDept);
                    drawerStreak.setText("👨‍🏫 Teacher");

                    // Update bar chart with real weekly data
                    updateBarChart(fWeekly);

                    // Update top student cards
                    updateStudentCard(cardStudent1, fTop1Name, fTop1Meta,
                            fTop1Score, fTop1Level);
                    updateStudentCard(cardStudent2, fTop2Name, fTop2Meta,
                            fTop2Score, fTop2Level);
                });

            } catch (Exception e) {
                Log.e(TAG, "Dashboard load error: " + e.getMessage());
            }
        }).start();
    }

    // =========================================================================
    // Bar Chart
    // =========================================================================

    private void setupBarChart() {
        // Initial placeholder — replaced with real data after load
        float[] placeholder = {0f, 0f, 0f, 0f, 0f, 0f, 0f};
        updateBarChart(placeholder);
    }

    private void updateBarChart(float[] weeklyAvg) {
        ArrayList<BarEntry> entries = new ArrayList<>();
        for (int i = 0; i < weeklyAvg.length; i++) {
            entries.add(new BarEntry(i, weeklyAvg[i]));
        }

        BarDataSet dataSet = new BarDataSet(entries, "Class Avg");
        dataSet.setColor(0xFF7B2FBE);
        dataSet.setDrawValues(false);

        barChart.setData(new BarData(dataSet));
        barChart.getDescription().setEnabled(false);
        barChart.getLegend().setEnabled(false);
        barChart.getAxisRight().setEnabled(false);
        barChart.getAxisLeft().setTextColor(0xFF8A7AA0);
        barChart.getAxisLeft().setAxisMinimum(0f);
        barChart.getAxisLeft().setAxisMaximum(100f);
        barChart.getXAxis().setPosition(XAxis.XAxisPosition.BOTTOM);
        barChart.getXAxis().setDrawGridLines(false);
        barChart.getXAxis().setTextColor(0xFF8A7AA0);
        barChart.getXAxis().setValueFormatter(new com.github.mikephil.charting.formatter.IndexAxisValueFormatter(
                new String[]{"6d", "5d", "4d", "3d", "2d", "1d", "Today"}));
        barChart.setDrawGridBackground(false);
        barChart.animateY(600);
        barChart.invalidate();
    }

    // =========================================================================
    // Student Card Helper
    // =========================================================================

    /**
     * Updates a student preview card with real data.
     * Finds TextViews by position inside the card's LinearLayout.
     */
    private void updateStudentCard(CardView card, String name, String meta,
                                   String score, String level) {
        if (card == null) return;
        try {
            // Structure: CardView > LinearLayout (horizontal) >
            //   [0] avatar TextView
            //   [1] LinearLayout (vertical) > [0] name, [1] meta
            //   [2] LinearLayout (vertical) > [0] score, [1] level badge
            android.widget.LinearLayout row =
                    (android.widget.LinearLayout) card.getChildAt(0);

            // Avatar initials
            TextView avatar = (TextView) row.getChildAt(0);
            String initials = "";
            String[] parts  = name.split(" ");
            if (parts.length > 0 && !parts[0].isEmpty())
                initials += parts[0].charAt(0);
            if (parts.length > 1 && !parts[1].isEmpty())
                initials += parts[1].charAt(0);
            avatar.setText(initials.toUpperCase());

            // Name + meta
            android.widget.LinearLayout nameCol =
                    (android.widget.LinearLayout) row.getChildAt(1);
            ((TextView) nameCol.getChildAt(0)).setText(name);
            ((TextView) nameCol.getChildAt(1)).setText(meta);

            // Score + level badge
            android.widget.LinearLayout scoreCol =
                    (android.widget.LinearLayout) row.getChildAt(2);
            ((TextView) scoreCol.getChildAt(0)).setText(score);

            TextView levelBadge = (TextView) scoreCol.getChildAt(1);
            levelBadge.setText(level);
            switch (level.toLowerCase()) {
                case "hard":
                    levelBadge.setTextColor(0xFFDC2626);
                    levelBadge.setBackgroundResource(R.drawable.bg_badge_red);
                    break;
                case "medium":
                    levelBadge.setTextColor(0xFF7B2FBE);
                    levelBadge.setBackgroundResource(R.drawable.bg_badge_purple);
                    break;
                default:
                    levelBadge.setTextColor(0xFFD97706);
                    levelBadge.setBackgroundResource(R.drawable.bg_badge_yellow);
                    break;
            }

        } catch (Exception e) {
            Log.e(TAG, "updateStudentCard error: " + e.getMessage());
        }
    }

    // =========================================================================
    // Click Listeners
    // =========================================================================

    private void setClickListeners() {

        btnMenu.setOnClickListener(v ->
                drawerLayout.openDrawer(GravityCompat.START));

        btnNotification.setOnClickListener(v -> {
            startActivity(new Intent(this, NotificationsActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        teacherAvatar.setOnClickListener(v -> {
            startActivity(new Intent(this, EditProfileActivity.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        txtSeeAll.setOnClickListener(v -> {
            startActivity(new Intent(this, student_list.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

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
            StreakReminderScheduler.cancel(this); // ADD THIS
            getSharedPreferences("basa_session", MODE_PRIVATE)
                    .edit().clear().apply();
            getSharedPreferences("basa_session", MODE_PRIVATE)
                    .edit().clear().apply();
            Intent intent = new Intent(this, login_page.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            overridePendingTransition(
                    android.R.anim.fade_in, android.R.anim.fade_out);
        });

        cardStudent1.setOnClickListener(v -> {
            startActivity(new Intent(this, student_data.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        cardStudent2.setOnClickListener(v -> {
            startActivity(new Intent(this, student_data.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });

        txtSeeAll.setOnClickListener(v -> {
            startActivity(new Intent(this, student_list.class));
            overridePendingTransition(
                    android.R.anim.slide_in_left, android.R.anim.fade_out);
        });
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private void closeDrawer() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        }
    }

    /**
     * Called when returning from EditProfileActivity.
     * Reads the cached first/last name from SharedPreferences and updates
     * the greeting + avatar immediately without a network call.
     */
    @Override
    protected void onResume() {
        super.onResume();
        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        String firstName = prefs.getString("first_name", "");
        String lastName  = prefs.getString("last_name",  "");

        if (!firstName.isEmpty() || !lastName.isEmpty()) {
            txtTeacherName.setText("Prof. " + lastName + "!");
            drawerStudentName.setText("Prof. " + firstName + " " + lastName);

            String initials = "";
            if (!firstName.isEmpty()) initials += firstName.charAt(0);
            if (!lastName.isEmpty())  initials += lastName.charAt(0);
            teacherAvatar.setText(initials.toUpperCase());
        }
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