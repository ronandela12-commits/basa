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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import system.basa.adapters.LeaderboardAdapter;
import system.basa.models.LeaderboardEntry;

import java.util.ArrayList;
import java.util.List;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class LeaderboardActivity extends AppCompatActivity {

    private static final String TAG = "LeaderboardActivity";

    private ImageButton  btnBack;
    private TextView     tabSection, tabStrand;
    private RecyclerView rvLeaderboard;
    private ProgressBar  progressBar;
    private TextView     txtEmpty;

    private LeaderboardAdapter adapter;
    private boolean            showingSection = true;

    private String accessToken = "";
    private String userId      = "";
    private String userSection = "";
    private String userStrand  = "";

    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(0xFF7B2FBE);
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        setContentView(R.layout.activity_leaderboard);

        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        accessToken = prefs.getString("access_token", "");
        userId      = prefs.getString("user_id", "");

        initViews();
        setClickListeners();

        // Fetch the student's section + strand first,
        // then load the leaderboard using real filter values
        fetchStudentProfileThenLoad();
    }

    // =========================================================================
    // View Binding
    // =========================================================================

    private void initViews() {
        btnBack       = findViewById(R.id.btnBack);
        tabSection    = findViewById(R.id.tabSection);
        tabStrand     = findViewById(R.id.tabStrand);
        rvLeaderboard = findViewById(R.id.rvLeaderboard);
        progressBar   = findViewById(R.id.progressBar);
        txtEmpty      = findViewById(R.id.txtEmpty);

        rvLeaderboard.setLayoutManager(new LinearLayoutManager(this));
    }

    // =========================================================================
    // Click Listeners
    // =========================================================================

    private void setClickListeners() {

        btnBack.setOnClickListener(v -> {
            finish();
            overridePendingTransition(
                    android.R.anim.fade_in,
                    android.R.anim.slide_out_right);
        });

        tabSection.setOnClickListener(v -> {
            showingSection = true;
            setTabSelected(tabSection, tabStrand);
            loadLeaderboard("section");
        });

        tabStrand.setOnClickListener(v -> {
            showingSection = false;
            setTabSelected(tabStrand, tabSection);
            loadLeaderboard("strand");
        });
    }

    private void setTabSelected(TextView selected, TextView unselected) {
        selected.setBackgroundColor(0xFF7B2FBE);
        selected.setTextColor(0xFFFFFFFF);
        unselected.setBackgroundColor(0xFFFFFFFF);
        unselected.setTextColor(0xFF7B2FBE);
    }

    // =========================================================================
    // Step 1 — Fetch current student's section + strand
    // =========================================================================

    /**
     * Fetches the logged-in student's section and strand from Supabase first.
     * These are needed to filter the leaderboard correctly.
     * Once fetched, triggers loadLeaderboard("section") automatically.
     */
    private void fetchStudentProfileThenLoad() {
        if (accessToken.isEmpty() || userId.isEmpty()) {
            showEmpty("No session found.");
            return;
        }

        showLoading(true);

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?id=eq." + userId
                                + "&select=section,strand")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response response = http.newCall(request).execute();
                String bodyStr = response.body() != null
                        ? response.body().string() : "[]";

                JSONArray arr = new JSONArray(bodyStr);
                if (arr.length() > 0) {
                    JSONObject s = arr.getJSONObject(0);
                    userSection = s.optString("section", "");
                    userStrand  = s.optString("strand",  "");
                }

                // Now load leaderboard filtered by section (default tab)
                runOnUiThread(() -> loadLeaderboard("section"));

            } catch (Exception e) {
                Log.e(TAG, "Profile fetch error: " + e.getMessage());
                runOnUiThread(() -> showEmpty("Failed to load leaderboard."));
            }
        }).start();
    }

    // =========================================================================
    // Step 2 — Fetch leaderboard filtered by section or strand
    // =========================================================================

    /**
     * Fetches all students in the same section or strand, ordered by avg score.
     * Calculates avg score and articles read from quiz_results per student.
     *
     * scope = "section" → filter by current student's section
     * scope = "strand"  → filter by current student's strand
     */
    private void loadLeaderboard(String scope) {
        showLoading(true);

        String filterField = scope.equals("section") ? "section" : "strand";
        String filterValue = scope.equals("section") ? userSection : userStrand;

        if (filterValue.isEmpty()) {
            showEmpty("Section/strand info not found.");
            return;
        }

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                // ── Fetch all students in same section or strand ───────────────
                Request studentsReq = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students"
                                + "?" + filterField + "=eq." + filterValue
                                + "&select=id,first_name,last_name,streak,level")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response studentsRes = http.newCall(studentsReq).execute();
                String studentsStr = studentsRes.body() != null
                        ? studentsRes.body().string() : "[]";
                JSONArray studentsArr = new JSONArray(studentsStr);

                if (studentsArr.length() == 0) {
                    runOnUiThread(() -> showEmpty("No students found."));
                    return;
                }

                // ── Fetch all quiz results for these students in one query ─────
                // Build id list for the IN filter
                StringBuilder idList = new StringBuilder();
                for (int i = 0; i < studentsArr.length(); i++) {
                    idList.append("\"")
                            .append(studentsArr.getJSONObject(i).optString("id"))
                            .append("\"");
                    if (i < studentsArr.length() - 1) idList.append(",");
                }

                Request resultsReq = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/quiz_results"
                                + "?student_id=in.(" + idList + ")"
                                + "&select=student_id,score")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response resultsRes = http.newCall(resultsReq).execute();
                String resultsStr = resultsRes.body() != null
                        ? resultsRes.body().string() : "[]";
                JSONArray resultsArr = new JSONArray(resultsStr);

                // ── Calculate avg score + articles read per student ───────────
                // Map: studentId → {totalScore, count}
                java.util.HashMap<String, int[]> scoreMap = new java.util.HashMap<>();
                for (int i = 0; i < resultsArr.length(); i++) {
                    JSONObject r      = resultsArr.getJSONObject(i);
                    String     sid    = r.optString("student_id");
                    int        score  = r.optInt("score", 0);

                    if (!scoreMap.containsKey(sid)) {
                        scoreMap.put(sid, new int[]{0, 0});
                    }
                    scoreMap.get(sid)[0] += score; // total score
                    scoreMap.get(sid)[1] += 1;     // count
                }

                // ── Build LeaderboardEntry list ───────────────────────────────
                List<LeaderboardEntry> entries = new ArrayList<>();
                for (int i = 0; i < studentsArr.length(); i++) {
                    JSONObject s  = studentsArr.getJSONObject(i);
                    String     id = s.optString("id");

                    int[] stats       = scoreMap.containsKey(id)
                            ? scoreMap.get(id) : new int[]{0, 0};
                    int articlesRead  = stats[1];
                    int avgScore      = articlesRead > 0
                            ? stats[0] / articlesRead : 0;

                    entries.add(new LeaderboardEntry(
                            id,
                            s.optString("first_name", ""),
                            s.optString("last_name",  ""),
                            avgScore,
                            articlesRead,
                            s.optInt("streak", 0),
                            s.optString("level", "Easy"),
                            0 // rank assigned below after sorting
                    ));
                }

                // ── Sort by avg score descending, assign ranks ────────────────
                entries.sort((a, b) -> b.getAvgScore() - a.getAvgScore());
                for (int i = 0; i < entries.size(); i++) {
                    entries.get(i).setRank(i + 1);
                }

                // ── Update UI ─────────────────────────────────────────────────
                runOnUiThread(() -> {
                    showLoading(false);

                    if (entries.isEmpty()) {
                        showEmpty("No results yet.");
                        return;
                    }

                    if (txtEmpty != null) txtEmpty.setVisibility(View.GONE);
                    rvLeaderboard.setVisibility(View.VISIBLE);

                    if (adapter == null) {
                        adapter = new LeaderboardAdapter(
                                this, entries, userId);
                        rvLeaderboard.setAdapter(adapter);
                    } else {
                        adapter.updateData(entries);
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Leaderboard fetch error: " + e.getMessage());
                runOnUiThread(() -> showEmpty("Failed to load leaderboard."));
            }
        }).start();
    }

    // =========================================================================
    // UI Helpers
    // =========================================================================

    private void showLoading(boolean loading) {
        if (progressBar != null)
            progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            rvLeaderboard.setVisibility(View.GONE);
            if (txtEmpty != null) txtEmpty.setVisibility(View.GONE);
        }
    }

    private void showEmpty(String message) {
        showLoading(false);
        rvLeaderboard.setVisibility(View.GONE);
        if (txtEmpty != null) {
            txtEmpty.setText(message);
            txtEmpty.setVisibility(View.VISIBLE);
        }
    }
}