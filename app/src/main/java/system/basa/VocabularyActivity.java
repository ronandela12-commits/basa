package system.basa;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class VocabularyActivity extends AppCompatActivity {

    // ── Views ─────────────────────────────────────────────────────────────────
    private ImageButton  btnBack;
    private RecyclerView rvVocab;
    private ProgressBar  progressBar;
    private TextView     txtEmpty;
    private TextView     txtWordCount;        // words saved counter in header
    private TextView     txtLearnedCount;     // "X learned" badge
    private EditText     etSearch;
    private ChipGroup    chipGroupArticles;   // filter by article
    private HorizontalScrollView scrollChips;
    private MaterialButton btnReviewMode;

    // ── Session ───────────────────────────────────────────────────────────────
    private String accessToken = "";
    private String userId      = "";

    // ── Data ──────────────────────────────────────────────────────────────────
    private List<VocabItem> vocabList     = new ArrayList<>();  // full list from Supabase
    private List<VocabItem> filteredList  = new ArrayList<>();  // shown in RecyclerView
    private VocabAdapter    adapter;

    private String activeArticleFilter = null; // null = show all
    private String searchQuery         = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vocabulary);

        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        accessToken = prefs.getString("access_token", "");
        userId      = prefs.getString("user_id", "");

        initViews();
        setupRecyclerView();
        setupSearch();
        setClickListeners();
        loadVocabulary();
    }

    // =========================================================================
    // Init
    // =========================================================================

    private void initViews() {
        btnBack          = findViewById(R.id.btnBack);
        rvVocab          = findViewById(R.id.rvVocab);
        progressBar      = findViewById(R.id.progressBar);
        txtEmpty         = findViewById(R.id.txtEmpty);
        txtWordCount     = findViewById(R.id.txtWordCount);
        etSearch         = findViewById(R.id.etSearch);
        chipGroupArticles = findViewById(R.id.chipGroupArticles);
        scrollChips      = findViewById(R.id.scrollChips);
        btnReviewMode    = findViewById(R.id.btnReviewMode);
        txtLearnedCount  = findViewById(R.id.txtLearnedCount);
    }

    private void setupRecyclerView() {
        adapter = new VocabAdapter(filteredList);
        rvVocab.setLayoutManager(new LinearLayoutManager(this));
        rvVocab.setAdapter(adapter);
    }

    // =========================================================================
    // Feature 3: Search
    // =========================================================================

    private void setupSearch() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void afterTextChanged(Editable s) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s.toString().trim().toLowerCase();
                applyFilters();
            }
        });
    }

    // =========================================================================
    // Load from Supabase
    // =========================================================================

    private void loadVocabulary() {
        progressBar.setVisibility(View.VISIBLE);
        rvVocab.setVisibility(View.GONE);
        // Replace those red-underlined lines with this:
        if (txtEmpty.getParent() instanceof View) {
            ((View) txtEmpty.getParent()).setVisibility(View.GONE);
        }

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                Request req = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/vocabulary?student_id=eq." + userId
                                + "&select=id,word,definition,taglish,article_title,created_at,is_learned"
                                + "&order=created_at.desc")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response res = http.newCall(req).execute();
                JSONArray arr = new JSONArray(
                        res.body() != null ? res.body().string() : "[]");

                List<VocabItem> items = new ArrayList<>();
                Set<String>     articleSet = new LinkedHashSet<>(); // unique articles in order

                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj    = arr.getJSONObject(i);
                    long   id         = obj.optLong("id", -1);
                    String word       = obj.optString("word", "");
                    String definition = obj.optString("definition", "");
                    String taglish    = obj.optString("taglish", "");
                    String article    = obj.optString("article_title", "");
                    String date       = obj.optString("created_at", "");
                    boolean isLearned = obj.optBoolean("is_learned", false);

                    // Format date
                    String dateStr = "";
                    try {
                        java.text.SimpleDateFormat in =
                                new java.text.SimpleDateFormat(
                                        "yyyy-MM-dd'T'HH:mm:ss",
                                        java.util.Locale.US);
                        java.text.SimpleDateFormat out =
                                new java.text.SimpleDateFormat(
                                        "MMM dd", java.util.Locale.US);
                        dateStr = out.format(in.parse(date.replace("Z", "")));
                    } catch (Exception ignored) {
                        dateStr = "";
                    }

                    items.add(new VocabItem(id, word, definition, taglish, article, dateStr, isLearned));
                    if (!article.isEmpty()) articleSet.add(article);
                }

                final List<String> articleList = new ArrayList<>(articleSet);

                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    vocabList.clear();
                    vocabList.addAll(items);
                    applyFilters();
                    buildArticleChips(articleList);
                    updateCounters();

                    if (items.isEmpty()) {
                        showEmpty("No words saved yet.");
                    } else {
                        hideEmpty();
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    showEmpty("Failed to load vocabulary.");
                });
            }
        }).start();
    }

    // =========================================================================
    // Feature 4: Filter by Article — chip row
    // =========================================================================

    private void buildArticleChips(List<String> articles) {
        if (chipGroupArticles == null) return;
        chipGroupArticles.removeAllViews();

        // "All" chip
        Chip all = makeChip("All");
        all.setChecked(true);
        all.setOnClickListener(v -> {
            activeArticleFilter = null;
            applyFilters();
        });
        chipGroupArticles.addView(all);

        for (String article : articles) {
            Chip chip = makeChip(article);
            chip.setOnClickListener(v -> {
                activeArticleFilter = article;
                applyFilters();
            });
            chipGroupArticles.addView(chip);
        }

        scrollChips.setVisibility(articles.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private Chip makeChip(String label) {
        Chip chip = new Chip(this);
        chip.setText(label);
        chip.setCheckable(true);
        chip.setChipBackgroundColor(ColorStateList.valueOf(Color.parseColor("#EDE8F8")));
        chip.setTextColor(Color.parseColor("#7B2FBE"));
        chip.setChipStrokeWidth(1f);
        chip.setChipStrokeColorResource(android.R.color.transparent);

        // Simple inline tint fallback
        chip.setChipBackgroundColor(
                android.content.res.ColorStateList.valueOf(Color.parseColor("#EDE8F8")));
        return chip;
    }

    // =========================================================================
    // Filter logic (search + article filter combined)
    // =========================================================================

    private void applyFilters() {
        filteredList.clear();

        for (VocabItem item : vocabList) {
            boolean matchSearch  = searchQuery.isEmpty()
                    || item.word.toLowerCase().contains(searchQuery)
                    || item.definition.toLowerCase().contains(searchQuery)
                    || item.taglish.toLowerCase().contains(searchQuery);

            boolean matchArticle = activeArticleFilter == null
                    || item.article.equals(activeArticleFilter);

            if (matchSearch && matchArticle) {
                filteredList.add(item);
            }
        }

        adapter.notifyDataSetChanged();

        if (filteredList.isEmpty() && !vocabList.isEmpty()) {
            showEmpty("No words match your search.");
            rvVocab.setVisibility(View.GONE);
        } else if (!filteredList.isEmpty()) {
            hideEmpty();
            rvVocab.setVisibility(View.VISIBLE);
        }
    }

    // =========================================================================
    // Feature 1 + 6: Counters
    // =========================================================================

    private void updateCounters() {
        if (txtWordCount != null)
            txtWordCount.setText(vocabList.size() + " words saved");

        int learned = 0;
        for (VocabItem item : vocabList) {
            if (item.isLearned) learned++;
        }

        if (txtLearnedCount != null)
            txtLearnedCount.setText("✅ " + learned + " learned");

        // Broadcast learned count to HomeActivity via SharedPreferences
        getSharedPreferences("basa_vocab_stats", MODE_PRIVATE)
                .edit()
                .putInt("learned_count", learned)
                .putInt("total_count",   vocabList.size())
                .apply();
    }

    // =========================================================================
    // Feature 5: Mark as Learned — PATCH to Supabase
    // =========================================================================

    private void toggleLearned(VocabItem item, int position) {
        boolean newState = !item.isLearned;
        item.isLearned = newState;
        adapter.notifyItemChanged(position);
        updateCounters();

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("is_learned", newState);

                Request req = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/vocabulary?id=eq." + item.id)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .patch(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                http.newCall(req).execute();

            } catch (Exception ignored) {}
        }).start();

        android.widget.Toast.makeText(this,
                newState ? "✅ Marked as learned!" : "Unmarked as learned",
                android.widget.Toast.LENGTH_SHORT).show();
    }

    // =========================================================================
    // Feature 6: Review Mode (flashcard)
    // =========================================================================

    private void startReviewMode() {
        List<VocabItem> reviewList = new ArrayList<>();
        for (VocabItem item : vocabList) {
            if (!item.isLearned) reviewList.add(item); // review only unlearned
        }

        if (reviewList.isEmpty()) {
            android.widget.Toast.makeText(this,
                    "🎉 You've learned all your words!",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }

        showFlashcardDialog(reviewList, 0);
    }

    private void showFlashcardDialog(List<VocabItem> list, int index) {
        if (index >= list.size()) {
            android.widget.Toast.makeText(this,
                    "🎉 Review complete!",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }

        VocabItem item = list.get(index);
        final boolean[] flipped = {false};

        android.app.Dialog dialog = new android.app.Dialog(this);

        // Root layout
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.bg_bottom_sheet);
        root.setPadding(60, 52, 60, 52);

        // Progress text  e.g. "3 / 12"
        TextView tvProgress = new TextView(this);
        tvProgress.setText((index + 1) + " / " + list.size());
        tvProgress.setTextSize(12f);
        tvProgress.setTextColor(Color.parseColor("#8A7AA0"));
        tvProgress.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        progressParams.setMargins(0, 0, 0, 8);
        tvProgress.setLayoutParams(progressParams);
        root.addView(tvProgress);

        // Card container (tap to flip)
        androidx.cardview.widget.CardView card =
                new androidx.cardview.widget.CardView(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 340);
        cardParams.setMargins(0, 0, 0, 24);
        card.setLayoutParams(cardParams);
        card.setRadius(20f);
        card.setCardElevation(4f);
        card.setCardBackgroundColor(Color.parseColor("#F4F0FA"));

        LinearLayout cardInner = new LinearLayout(this);
        cardInner.setOrientation(LinearLayout.VERTICAL);
        cardInner.setGravity(android.view.Gravity.CENTER);
        cardInner.setPadding(48, 40, 48, 40);
        cardInner.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT));

        // Front: word
        TextView tvWord = new TextView(this);
        tvWord.setText(item.word);
        tvWord.setTextSize(30f);
        tvWord.setTextColor(Color.parseColor("#3A0CA3"));
        tvWord.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvWord.setGravity(android.view.Gravity.CENTER);
        root.setTag("tvWord");

        // Tap hint
        TextView tvHint = new TextView(this);
        tvHint.setText("Tap card to see definition");
        tvHint.setTextSize(11f);
        tvHint.setTextColor(Color.parseColor("#C4B5D9"));
        tvHint.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        hintParams.setMargins(0, 12, 0, 0);
        tvHint.setLayoutParams(hintParams);

        // Back: definition (hidden initially)
        TextView tvDef = new TextView(this);
        tvDef.setVisibility(View.GONE);
        tvDef.setTextSize(14f);
        tvDef.setTextColor(Color.parseColor("#333333"));
        tvDef.setLineSpacing(0, 1.6f);
        tvDef.setGravity(android.view.Gravity.CENTER);
        String defText = item.taglish.isEmpty() ? item.definition : item.taglish;
        tvDef.setText(defText);

        // Article source
        TextView tvSource = new TextView(this);
        tvSource.setVisibility(View.GONE);
        tvSource.setText("📖 " + item.article);
        tvSource.setTextSize(11f);
        tvSource.setTextColor(Color.parseColor("#8A7AA0"));
        tvSource.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams srcParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        srcParams.setMargins(0, 16, 0, 0);
        tvSource.setLayoutParams(srcParams);

        cardInner.addView(tvWord);
        cardInner.addView(tvHint);
        cardInner.addView(tvDef);
        if (!item.article.isEmpty()) cardInner.addView(tvSource);
        card.addView(cardInner);
        root.addView(card);

        // Tap card to flip
        card.setOnClickListener(v -> {
            flipped[0] = !flipped[0];
            if (flipped[0]) {
                tvWord.setVisibility(View.GONE);
                tvHint.setVisibility(View.GONE);
                tvDef.setVisibility(View.VISIBLE);
                tvSource.setVisibility(View.VISIBLE);
                card.setCardBackgroundColor(Color.parseColor("#FFFFFF"));

                // Flip animation
                card.animate().scaleX(0f).setDuration(120).withEndAction(() -> {
                    card.animate().scaleX(1f).setDuration(120).start();
                }).start();
            } else {
                tvWord.setVisibility(View.VISIBLE);
                tvHint.setVisibility(View.VISIBLE);
                tvDef.setVisibility(View.GONE);
                tvSource.setVisibility(View.GONE);
                card.setCardBackgroundColor(Color.parseColor("#F4F0FA"));

                card.animate().scaleX(0f).setDuration(120).withEndAction(() -> {
                    card.animate().scaleX(1f).setDuration(120).start();
                }).start();
            }
        });

        // Button row
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams btnRowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        btnRowParams.setMargins(0, 0, 0, 0);
        btnRow.setLayoutParams(btnRowParams);

        // "Got it" button
        MaterialButton btnGotIt = new MaterialButton(this);
        btnGotIt.setText("✅ Got it");
        btnGotIt.setTextSize(13f);
        btnGotIt.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams gotParams = new LinearLayout.LayoutParams(
                0, 120, 1f);
        gotParams.setMargins(0, 0, 8, 0);
        btnGotIt.setLayoutParams(gotParams);
        try {
            btnGotIt.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(Color.parseColor("#3A0CA3")));
            btnGotIt.setCornerRadius(28);
        } catch (Exception ignored) {}

        // "Skip" button
        MaterialButton btnSkip = new MaterialButton(this);
        btnSkip.setText("Skip →");
        btnSkip.setTextSize(13f);
        btnSkip.setTextColor(Color.parseColor("#7B2FBE"));
        LinearLayout.LayoutParams skipParams = new LinearLayout.LayoutParams(
                0, 120, 1f);
        btnSkip.setLayoutParams(skipParams);
        try {
            btnSkip.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(Color.parseColor("#EDE8F8")));
            btnSkip.setCornerRadius(28);
        } catch (Exception ignored) {}

        btnRow.addView(btnGotIt);
        btnRow.addView(btnSkip);
        root.addView(btnRow);

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(android.view.Gravity.BOTTOM);
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        dialog.show();

        // "Got it" → mark learned + next card
        btnGotIt.setOnClickListener(v -> {
            // Mark as learned in the master list
            int masterIdx = vocabList.indexOf(item);
            if (masterIdx >= 0) {
                toggleLearned(vocabList.get(masterIdx), masterIdx);
            }
            dialog.dismiss();
            showFlashcardDialog(list, index + 1);
        });

        // Skip → next card without marking
        btnSkip.setOnClickListener(v -> {
            dialog.dismiss();
            showFlashcardDialog(list, index + 1);
        });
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

        if (btnReviewMode != null) {
            btnReviewMode.setOnClickListener(v -> startReviewMode());
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private void showEmpty(String msg) {
        txtEmpty.setText(msg);
        View emptyParent = (View) txtEmpty.getParent();
        if (emptyParent != null) emptyParent.setVisibility(View.VISIBLE);
        rvVocab.setVisibility(View.GONE);
    }

    private void hideEmpty() {
        View emptyParent = (View) txtEmpty.getParent();
        if (emptyParent != null) emptyParent.setVisibility(View.GONE);
        rvVocab.setVisibility(View.VISIBLE);
    }

    // =========================================================================
    // Data Model
    // =========================================================================

    static class VocabItem {
        long    id;
        String  word, definition, taglish, article, date;
        boolean isLearned;

        VocabItem(long id, String word, String definition, String taglish,
                  String article, String date, boolean isLearned) {
            this.id         = id;
            this.word       = word;
            this.definition = definition;
            this.taglish    = taglish;
            this.article    = article;
            this.date       = date;
            this.isLearned  = isLearned;
        }
    }

    // =========================================================================
    // Adapter
    // =========================================================================

    class VocabAdapter extends RecyclerView.Adapter<VocabAdapter.VH> {

        private List<VocabItem> items;

        VocabAdapter(List<VocabItem> items) { this.items = items; }

        @Override
        public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_vocab, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(VH h, int position) {
            VocabItem item = items.get(position);

            h.word.setText(item.word);

            // Show Taglish definition if available, else fall back to English
            String displayDef = item.taglish != null && !item.taglish.isEmpty()
                    ? item.taglish : item.definition;
            h.definition.setText(displayDef);

            h.source.setText(item.article.isEmpty()
                    ? item.date
                    : item.article + "  ·  " + item.date);

            // ── Feature 5: Mark as Learned toggle ────────────────────────────
            if (h.btnLearned != null) {
                h.btnLearned.setText(item.isLearned ? "✅ Learned" : "Mark learned");
                h.btnLearned.setAlpha(item.isLearned ? 0.6f : 1.0f);

                try {
                    h.btnLearned.setBackgroundTintList(
                            android.content.res.ColorStateList.valueOf(
                                    item.isLearned
                                            ? Color.parseColor("#D1FAE5")
                                            : Color.parseColor("#EDE8F8")));
                    h.btnLearned.setTextColor(
                            item.isLearned
                                    ? Color.parseColor("#065F46")
                                    : Color.parseColor("#7B2FBE"));
                } catch (Exception ignored) {}

                h.btnLearned.setOnClickListener(v -> {
                    int adapterPos = h.getAdapterPosition();
                    if (adapterPos == RecyclerView.NO_ID) return;
                    VocabItem clicked = items.get(adapterPos);
                    // Find in master list to persist
                    int masterIdx = vocabList.indexOf(clicked);
                    if (masterIdx >= 0) {
                        toggleLearned(vocabList.get(masterIdx), masterIdx);
                        applyFilters(); // refresh filtered list
                    }
                });
            }

            // Learned visual treatment
            h.word.setAlpha(item.isLearned ? 0.5f : 1.0f);
            h.card.setStrokeColor(item.isLearned
                    ? Color.parseColor("#6EE7B7")
                    : Color.parseColor("#EDE8F8"));
        }

        @Override
        public int getItemCount() { return items.size(); }

        class VH extends RecyclerView.ViewHolder {
            TextView       word, definition, source;
            MaterialButton btnLearned;
            com.google.android.material.card.MaterialCardView card;

            VH(View v) {
                super(v);
                word       = v.findViewById(R.id.txtWord);
                definition = v.findViewById(R.id.txtDefinition);
                source     = v.findViewById(R.id.txtSource);
                btnLearned = v.findViewById(R.id.btnLearned);   // NEW
                card       = v.findViewById(R.id.cardVocab);    // NEW
            }
        }
    }
}