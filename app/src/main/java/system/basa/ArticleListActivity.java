    package system.basa;

    import android.content.Intent;
    import android.content.SharedPreferences;
    import android.os.Bundle;
    import android.text.Editable;
    import android.text.TextUtils;
    import android.text.TextWatcher;
    import android.view.View;
    import android.widget.EditText;
    import android.widget.ImageButton;
    import android.widget.ProgressBar;
    import android.widget.TextView;

    import androidx.appcompat.app.AppCompatActivity;
    import androidx.core.view.WindowInsetsControllerCompat;
    import androidx.recyclerview.widget.LinearLayoutManager;
    import androidx.recyclerview.widget.RecyclerView;

    import org.json.JSONArray;
    import org.json.JSONObject;

    import system.basa.adapters.ArticleAdapter;
    import system.basa.models.Article;

    import java.util.ArrayList;
    import java.util.List;

    import okhttp3.OkHttpClient;
    import okhttp3.Request;
    import okhttp3.Response;

    /**
     * Article list screen.
     * Fetches all articles from Supabase and displays them in a RecyclerView.
     * Supports filtering by difficulty/type and searching by title.
     */
    public class ArticleListActivity extends AppCompatActivity {

        // ─── Views ────────────────────────────────────────────────────────────────
        private ImageButton  btnBack;
        private EditText     etSearch;
        private TextView     chipAll, chipEasy, chipMedium, chipHard;
        private TextView     chipInformational, chipNarrative, chipPersuasive;
        private RecyclerView rvArticles;
        private TextView     txtEmpty;
        private ProgressBar  progressBar;

        // ─── Data ─────────────────────────────────────────────────────────────────
        private ArticleAdapter     adapter;
        private List<Article>      allArticles  = new ArrayList<>(); // full list from Supabase
        private List<Article>      articleList  = new ArrayList<>(); // ← ADD THIS
        private String             userId       = "";
        private String             activeFilter = "All";

        // =========================================================================
        // Lifecycle
        // =========================================================================

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);

            getWindow().setStatusBarColor(0xFF7B2FBE);
            new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                    .setAppearanceLightStatusBars(false);

            setContentView(R.layout.activity_article_list);

            initViews();
            setupRecyclerView();
            setClickListeners();
            fetchArticlesFromSupabase(); // ← replaces getSampleArticles()
        }

        @Override
        protected void onResume() {
            super.onResume();
            if (!allArticles.isEmpty()) {       // ← was articleList
                applyLockStatus(allArticles);
                adapter.updateList(allArticles);
            }
        }
        // =========================================================================
        // View Binding
        // =========================================================================

        private void initViews() {
            btnBack           = findViewById(R.id.btnBack);
            etSearch          = findViewById(R.id.etSearch);
            chipAll           = findViewById(R.id.chipAll);
            chipEasy          = findViewById(R.id.chipEasy);
            chipMedium        = findViewById(R.id.chipMedium);
            chipHard          = findViewById(R.id.chipHard);
            chipInformational = findViewById(R.id.chipInformational);
            chipNarrative     = findViewById(R.id.chipNarrative);
            chipPersuasive    = findViewById(R.id.chipPersuasive);
            rvArticles        = findViewById(R.id.rvArticles);
            txtEmpty          = findViewById(R.id.txtEmpty);
            progressBar       = findViewById(R.id.progressBar);
        }

        // =========================================================================
        // RecyclerView
        // =========================================================================

        private void setupRecyclerView() {
            rvArticles.setLayoutManager(new LinearLayoutManager(this));

            // Start with empty list — Supabase fetch will populate it
            adapter = new ArticleAdapter(this, new ArrayList<>(), article -> {
                if (article == null) return;
                if (article.isLocked()) return;
                Intent intent = new Intent(this, ReadingQuizActivity.class);
                intent.putExtra("article_id",    article.getId());
                intent.putExtra("article_title", article.getTitle());
                intent.putExtra("article_body",  article.getBody()); // ← pass body for AI context
                intent.putExtra("article_type",  article.getType());
                intent.putExtra("article_difficulty", article.getDifficulty());
                startActivity(intent);
                overridePendingTransition(
                        android.R.anim.slide_in_left,
                        android.R.anim.fade_out);
            });

            rvArticles.setAdapter(adapter);
        }

        // =========================================================================
        // Supabase Fetch
        // =========================================================================

        /**
         * Fetches all articles from Supabase on a background thread.
         * Shows a loading spinner while fetching.
         * Falls back to empty state if fetch fails.
         */

        // =========================================================================
    // Fetch completions from Supabase + sync to local cache
    // =========================================================================

        private void syncCompletedFromSupabase(String accessToken, String userId) {
            new Thread(() -> {
                try {
                    OkHttpClient http = new OkHttpClient();

                    Request request = new Request.Builder()
                            .url(Config.SUPABASE_URL
                                    + "/rest/v1/article_completions"
                                    + "?student_id=eq." + userId
                                    + "&is_completed=eq.true"
                                    + "&select=article_id")
                            .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                            .addHeader("Authorization", "Bearer " + accessToken)
                            .build();

                    Response response = http.newCall(request).execute();
                    if (response.body() == null) return;

                    JSONArray arr = new JSONArray(response.body().string());

                    SharedPreferences.Editor editor =
                            getSharedPreferences("basa_completed", MODE_PRIVATE).edit();

                    for (int i = 0; i < arr.length(); i++) {
                        String articleId = arr.getJSONObject(i)
                                .optString("article_id", "");
                        if (!articleId.isEmpty()) {
                            editor.putBoolean("completed_" + articleId, true);
                        }
                    }
                    editor.apply();

                    // Re-apply lock status on UI thread after sync
                    runOnUiThread(this::reapplyLockStatus);

                } catch (Exception ignored) {}
            }).start();
        }

        // Called after Supabase completions sync — refreshes lock state on current list
        private void reapplyLockStatus() {
            if (allArticles.isEmpty()) return;
            applyLockStatus(allArticles);
            adapter.updateList(allArticles);
        }

        // =========================================================================
    // Lock Logic — sequential article unlocking
    // =========================================================================

        private void applyLockStatus(List<Article> articles) {
            SharedPreferences completed =
                    getSharedPreferences("basa_completed", MODE_PRIVATE);

            // Group articles by difficulty while preserving order
            String[] levels = {"Easy", "Medium", "Hard"};

            for (String level : levels) {
                // Get all articles at this level in order
                List<Article> group = new ArrayList<>();
                for (Article a : articles) {
                    if (level.equalsIgnoreCase(a.getDifficulty())) {
                        group.add(a);
                    }
                }

                // Apply sequential lock within this group
                for (int i = 0; i < group.size(); i++) {
                    Article article = group.get(i);
                    if (i == 0) {
                        // First in group — only unlocked if student has reached this level
                        // Check if any article at a lower level is completed OR
                        // this is the Easy level (always accessible as first level)
                        boolean levelAccessible = level.equalsIgnoreCase("Easy")
                                || hasCompletedAnyAtLevel(completed, articles,
                                getPreviousLevel(level));
                        article.setLocked(!levelAccessible);
                    } else {
                        // Subsequent articles — locked until previous is completed
                        String prevId = group.get(i - 1).getId();
                        boolean prevDone = completed.getBoolean(
                                "completed_" + prevId, false);
                        article.setLocked(!prevDone);
                    }
                }
            }
        }

        private boolean hasCompletedAnyAtLevel(SharedPreferences completed,
                                               List<Article> articles,
                                               String level) {
            for (Article a : articles) {
                if (level.equalsIgnoreCase(a.getDifficulty())) {
                    if (completed.getBoolean("completed_" + a.getId(), false)) {
                        return true;
                    }
                }
            }
            return false;
        }

        private String getPreviousLevel(String level) {
            switch (level.toLowerCase()) {
                case "medium": return "Easy";
                case "hard":   return "Medium";
                default:       return "Easy";
            }
        }
        private void fetchArticlesFromSupabase() {
            // Show loading state
            if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
            rvArticles.setVisibility(View.GONE);
            txtEmpty.setVisibility(View.GONE);

            // Get session token
            SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
            userId = prefs.getString("user_id", ""); // ← ADD THIS

            String accessToken = prefs.getString("access_token", "");

            new Thread(() -> {
                try {
                    OkHttpClient http = new OkHttpClient();

                    // Fetch all articles — ordered by difficulty then title
                    Request request = new Request.Builder()
                            .url(Config.SUPABASE_URL
                                    + "/rest/v1/articles"
                                    + "?select=id,title,body,type,difficulty,"
                                    + "total_questions,read_time_mins"
                                    + "&order=created_at.asc")
                            .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                            .addHeader("Authorization", "Bearer " + accessToken)
                            .build();

                    Response response = http.newCall(request).execute();
                    String bodyStr = response.body() != null
                            ? response.body().string() : "[]";

                    JSONArray jsonArray = new JSONArray(bodyStr);
                    List<Article> fetched = new ArrayList<>();

                    for (int i = 0; i < jsonArray.length(); i++) {
                        JSONObject obj = jsonArray.getJSONObject(i);

                        // Skip the diagnostic placeholder — students should never see it
                        if ("diagnostic".equals(obj.optString("id"))) continue;

                        fetched.add(new Article(
                                obj.optString("id"),
                                obj.optString("title"),
                                obj.optString("body"),
                                obj.optString("type"),
                                obj.optString("difficulty"),
                                obj.optInt("total_questions", 5),
                                obj.optInt("read_time_mins",  5)
                        ));
                    }

                    // Update UI on main thread
                    runOnUiThread(() -> {
                        if (progressBar != null)
                            progressBar.setVisibility(View.GONE);

                        if (fetched.isEmpty()) {
                            // No articles in database
                            showEmptyState("No articles available yet.");
                        } else {
                            allArticles = fetched;
                            articleList = fetched;
                            applyLockStatus(articleList);
                            adapter.updateList(articleList);
                            rvArticles.setVisibility(View.VISIBLE);
                            txtEmpty.setVisibility(View.GONE);
                            syncCompletedFromSupabase(accessToken, userId);

                        }
                    });

                } catch (Exception e) {
                    // Network or parse error — show error state
                    runOnUiThread(() -> {
                        if (progressBar != null)
                            progressBar.setVisibility(View.GONE);
                        showEmptyState("Failed to load articles. Check your connection.");
                    });
                }
            }).start();
        }

        // =========================================================================
        // Click Listeners
        // =========================================================================

        private void setClickListeners() {

            // Back
            btnBack.setOnClickListener(v -> {
                finish();
                overridePendingTransition(
                        android.R.anim.fade_in,
                        android.R.anim.slide_out_right);
            });

            // Filter chips
            TextView[] chips  = {chipAll, chipEasy, chipMedium, chipHard,
                    chipInformational, chipNarrative, chipPersuasive};
            String[]   labels = {"All", "Easy", "Medium", "Hard",
                    "Informational", "Narrative", "Persuasive"};

            for (int i = 0; i < chips.length; i++) {
                final String label = labels[i];
                chips[i].setOnClickListener(v -> {
                    activeFilter = label;
                    updateChipUI(chips, (TextView) v);
                    applyFilterAndSearch();
                });
            }

            // Search
            etSearch.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b, int c) {
                    applyFilterAndSearch();
                }
                public void afterTextChanged(Editable s) {}
            });
        }

        // =========================================================================
        // Filter & Search
        // =========================================================================

        /**
         * Applies the active chip filter and search query together.
         * Filters the full allArticles list — no new network call needed.
         */
        private void applyFilterAndSearch() {
            String query = etSearch.getText() != null
                    ? etSearch.getText().toString().trim().toLowerCase() : "";

            List<Article> filtered = new ArrayList<>();

            for (Article article : allArticles) {
                // ── Check filter match ────────────────────────────────────────────
                boolean matchesFilter = activeFilter.equals("All")
                        || article.getDifficulty().equalsIgnoreCase(activeFilter)
                        || article.getType().equalsIgnoreCase(activeFilter);

                // ── Check search match ────────────────────────────────────────────
                boolean matchesSearch = TextUtils.isEmpty(query)
                        || article.getTitle().toLowerCase().contains(query)
                        || article.getType().toLowerCase().contains(query)
                        || article.getDifficulty().toLowerCase().contains(query);

                if (matchesFilter && matchesSearch) {
                    filtered.add(article);
                }
            }

            adapter.updateList(filtered);
            updateEmptyState(filtered.isEmpty());
        }

        // =========================================================================
        // Empty State
        // =========================================================================

        private void updateEmptyState(boolean isEmpty) {
            if (isEmpty) {
                String query = etSearch.getText() != null
                        ? etSearch.getText().toString().trim() : "";
                showEmptyState(TextUtils.isEmpty(query)
                        ? "No articles found for \"" + activeFilter + "\"."
                        : "No results for \"" + query + "\".");
            } else {
                txtEmpty.setVisibility(View.GONE);
                rvArticles.setVisibility(View.VISIBLE);
            }
        }

        private void showEmptyState(String message) {
            txtEmpty.setText(message);
            txtEmpty.setVisibility(View.VISIBLE);
            rvArticles.setVisibility(View.GONE);
        }

        // =========================================================================
        // Chip UI
        // =========================================================================

        private void updateChipUI(TextView[] chips, TextView selected) {
            for (TextView chip : chips) {
                if (chip == null) continue;
                chip.setBackgroundResource(R.drawable.bg_chip_unselected);
                chip.setTextColor(getColor(R.color.purple_primary));
            }
            selected.setBackgroundResource(R.drawable.bg_chip_selected);
            selected.setTextColor(getColor(android.R.color.white));
        }
    }