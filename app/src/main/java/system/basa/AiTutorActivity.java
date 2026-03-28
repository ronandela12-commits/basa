package system.basa;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONObject;

import system.basa.adapters.ChatAdapter;
import system.basa.managers.ArticleContextManager;
import system.basa.models.ChatMessage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.*;

public class AiTutorActivity extends AppCompatActivity {

    // ─── Views ────────────────────────────────────────────────────────────────
    private ImageButton      btnBack, btnSend;
    private EditText         etMessage;
    private RecyclerView     rvChat;
    private TextView         txtTyping, txtInteractionCount, txtContextArticle, txtLanguage;
    private LinearLayout     bannerArticleContext, chipContainer;
    private HorizontalScrollView layoutSuggestions;
    private View             inputBar;

    // ─── Chat data ────────────────────────────────────────────────────────────
    private List<ChatMessage> messages = new ArrayList<>();
    private ChatAdapter       adapter;

    // ─── Groq ─────────────────────────────────────────────────────────────────
    private static final String GROQ_API_KEY = Config.GROQ_API_KEY;
    private static final String GROQ_URL     = Config.GROQ_URL;
    private static final String GROQ_MODEL   = Config.GROQ_MODEL;

    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30,    TimeUnit.SECONDS)
            .writeTimeout(15,   TimeUnit.SECONDS)
            .build();

    // ─── State ────────────────────────────────────────────────────────────────
    private boolean isWaitingForResponse = false;

    // ─── Article context ──────────────────────────────────────────────────────
    private String articleTitle   = null;
    private String articleBody    = null;
    private String articleId      = null;
    private ArticleContextManager articleContextManager = new ArticleContextManager();

    // ─── Interaction counter ──────────────────────────────────────────────────
    private int interactionCount  = 0;
    private static final int MAX_INTERACTIONS = 10;

    // ─── Session ───────────────────────────────────────────────────────────────
    private String accessToken = "";
    private String userId      = "";

    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(0xFF1a1a2e);
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        setContentView(R.layout.activity_ai_tutor);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.inputBar), (v, insets) -> {
                    int imeHeight = insets.getInsets(
                            WindowInsetsCompat.Type.ime()).bottom;
                    int navHeight = insets.getInsets(
                            WindowInsetsCompat.Type.navigationBars()).bottom;
                    v.setPadding(
                            v.getPaddingLeft(), v.getPaddingTop(),
                            v.getPaddingRight(),
                            Math.max(imeHeight, navHeight) > 0
                                    ? Math.max(imeHeight, navHeight)
                                    : (int)(8 * getResources()
                                    .getDisplayMetrics().density));
                    return insets;
                });

        // ── Load session ──────────────────────────────────────────────────────
        SharedPreferences prefs =
                getSharedPreferences("basa_session", MODE_PRIVATE);
        accessToken = prefs.getString("access_token", "");
        userId      = prefs.getString("user_id", "");

        // ── Get article context from intent ───────────────────────────────────
        articleId    = getIntent().getStringExtra("article_id");
        articleTitle = getIntent().getStringExtra("article_title");
        articleBody  = getIntent().getStringExtra("article_body");
        String highlightedText = getIntent().getStringExtra("highlighted_text");

        // ── Get language preference from intent, default to TAGLISH ───────────
        String intentLang = getIntent().getStringExtra("preferred_language");
        if (intentLang == null || intentLang.isEmpty()) {
            LanguagePreference.set(LanguagePreference.TAGLISH);
        } else if (intentLang.equalsIgnoreCase("english")) {
            LanguagePreference.set(LanguagePreference.ENGLISH);
        } else if (intentLang.equalsIgnoreCase("tagalog")) {
            LanguagePreference.set(LanguagePreference.TAGALOG);
        } else {
            LanguagePreference.set(LanguagePreference.TAGLISH);
        }

        initViews();
        setupRecyclerView();
        setupArticleContext();
        setupSuggestions();
        setClickListeners();

        // ── Show language dialog if not set ────────────────────────────────────
        if (getIntent().getStringExtra("preferred_language") == null) {
            showLanguageSelectionDialog();
        } else {
            sendWelcomeMessage();
        }

        // ── Handle highlighted text from ReadingQuizActivity ──────────────────
        if (highlightedText != null && !highlightedText.isEmpty()) {
            String question = "You highlighted: \"" + highlightedText + "\". Can you explain this more?";
            etMessage.setText(question);
            etMessage.postDelayed(this::sendMessage, 500);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        httpClient.dispatcher().cancelAll();
        articleContextManager.clearAllCache();
    }

    // =========================================================================
    // View Binding
    // =========================================================================

    private void initViews() {
        btnBack              = findViewById(R.id.btnBack);
        btnSend              = findViewById(R.id.btnSend);
        etMessage            = findViewById(R.id.etMessage);
        rvChat               = findViewById(R.id.rvChat);
        txtTyping            = findViewById(R.id.txtTyping);
        txtInteractionCount  = findViewById(R.id.txtInteractionCount);
        txtContextArticle    = findViewById(R.id.txtContextArticle);
        bannerArticleContext = findViewById(R.id.bannerArticleContext);
        chipContainer        = findViewById(R.id.chipContainer);
        layoutSuggestions    = findViewById(R.id.layoutSuggestions);
        inputBar             = findViewById(R.id.inputBar);

        // ── Try to find language button (optional, if you add it to XML) ───────
        try {
            txtLanguage = findViewById(R.id.txtLanguage);
            txtLanguage = findViewById(R.id.txtLanguage);
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // RecyclerView Setup
    // =========================================================================

    private void setupRecyclerView() {
        LinearLayoutManager llm = new LinearLayoutManager(this);
        llm.setStackFromEnd(true);
        rvChat.setLayoutManager(llm);
        adapter = new ChatAdapter(this, messages, articleContextManager);
        rvChat.setAdapter(adapter);
    }

    // =========================================================================
    // Article Context Setup
    // =========================================================================

    private void setupArticleContext() {
        if (articleTitle != null && !articleTitle.isEmpty() && articleBody != null) {
            articleContextManager.setCurrentArticle(articleId, articleTitle, articleBody);

            bannerArticleContext.setVisibility(View.VISIBLE);
            txtContextArticle.setText("📖 Discussing: " + articleTitle);
        } else {
            bannerArticleContext.setVisibility(View.GONE);
        }
    }

    /**
     * Switch to a different article mid-conversation
     */
    public void switchArticle(String newArticleId, String newTitle, String newBody) {
        articleId = newArticleId;
        articleTitle = newTitle;
        articleBody = newBody;
        articleContextManager.setCurrentArticle(newArticleId, newTitle, newBody);
        setupArticleContext();
        setupSuggestions();
    }

    // =========================================================================
    // Suggested Questions
    // =========================================================================

    private void setupSuggestions() {
        String[] suggestions;

        if (articleTitle != null && !articleTitle.isEmpty()) {
            suggestions = new String[]{
                    "What is the main idea?",
                    "What is the tone?",
                    "Give me a hint",
                    "Explain a difficult word",
                    "What is the author's purpose?"
            };
        } else {
            suggestions = new String[]{
                    "What is main idea?",
                    "What is theme?",
                    "What is inference?",
                    "Explain figurative language",
                    "What is text structure?"
            };
        }

        chipContainer.removeAllViews();
        int dp = (int) getResources().getDisplayMetrics().density;

        for (String suggestion : suggestions) {
            TextView chip = new TextView(this);
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT);
            params.setMargins(0, 0, 8 * dp, 0);
            chip.setLayoutParams(params);
            chip.setText(suggestion);
            chip.setTextSize(11f);
            chip.setTextColor(Color.parseColor("#7B2FBE"));
            chip.setBackgroundResource(R.drawable.bg_chip_unselected);
            chip.setPadding(20 * dp / 3, 8 * dp / 3, 20 * dp / 3, 8 * dp / 3);
            chip.setFocusable(true);
            chip.setClickable(true);

            chip.setOnClickListener(v -> {
                etMessage.setText(suggestion);
                sendMessage();
            });

            chipContainer.addView(chip);
        }
    }

    // =========================================================================
    // Welcome Message
    // =========================================================================

    private void sendWelcomeMessage() {
        String welcome;
        String emoji = "😊";
        String lang = LanguagePreference.get();

        if (articleTitle != null && !articleTitle.isEmpty()) {
            switch (lang) {
                case LanguagePreference.TAGALOG:
                    welcome = "Kamusta! Ako si BASA AI Tutor. Handang-handa akong tumulong sa iyo "
                            + "tungkol sa artikulong \"" + articleTitle + "\". "
                            + "Magtanong ka lang sa Tagalog! " + emoji;
                    break;
                case LanguagePreference.ENGLISH:
                    welcome = "Hi there! I'm BASA AI Tutor. I'm ready to help you "
                            + "with the article \"" + articleTitle + "\". "
                            + "Feel free to ask me questions in English! " + emoji;
                    break;
                case LanguagePreference.TAGLISH:
                default:
                    welcome = "Kamusta! Ako si BASA AI Tutor. Handa akong tumulong sa iyo "
                            + "tungkol sa artikulong \"" + articleTitle + "\". "
                            + "Magtanong ka lang sa Taglish! " + emoji;
                    break;
            }
        } else {
            switch (lang) {
                case LanguagePreference.TAGALOG:
                    welcome = "Kamusta! Ako si BASA AI Tutor. Magtanong ka tungkol sa mga artikulo mo sa Tagalog. "
                            + "Nandito ako para tumulong! " + emoji;
                    break;
                case LanguagePreference.ENGLISH:
                    welcome = "Hello! I'm BASA AI Tutor. Ask me about your articles in English. "
                            + "I'm here to help! " + emoji;
                    break;
                case LanguagePreference.TAGLISH:
                default:
                    welcome = "Kamusta! Ako si BASA AI Tutor. Magtanong ka tungkol sa mga artikulo mo sa Taglish. "
                            + "Nandito ako para tumulong! " + emoji;
                    break;
            }
        }
        addAiMessage(welcome);
    }

    // =========================================================================
    // Language Selection Dialog
    // =========================================================================

    private void showLanguageSelectionDialog() {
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
        tvHeader.setText("Choose Your Language");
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
        String[] languages = {LanguagePreference.TAGALOG, LanguagePreference.ENGLISH, LanguagePreference.TAGLISH};
        String[] subtitles = {"Sumasagot sa purong Filipino", "Responds in English only", "Mix ng Filipino at English"};
        int[] bgColors = {
                Color.parseColor("#F4F0FA"),
                Color.parseColor("#EEF2FF"),
                Color.parseColor("#F0FDF4")
        };
        int[] textColors = {
                Color.parseColor("#3A0CA3"),
                Color.parseColor("#4338CA"),
                Color.parseColor("#7B2FBE")
        };
        int[] strokeColors = {
                Color.parseColor("#C4B5D9"),
                Color.parseColor("#A5B4FC"),
                Color.parseColor("#D8B4FE")
        };

        android.app.Dialog langDialog = new android.app.Dialog(this);

        for (int i = 0; i < languages.length; i++) {
            final String langCode = languages[i];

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
            rowBg.setStroke(2, strokeColors[i]);
            row.setBackground(rowBg);

            android.widget.LinearLayout.LayoutParams rowParams =
                    new android.widget.LinearLayout.LayoutParams(
                            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
            rowParams.setMargins(0, 0, 0, 12);
            row.setLayoutParams(rowParams);

            // Emoji circle
            android.widget.TextView tvFlag = new android.widget.TextView(this);
            tvFlag.setTextSize(22f);
            tvFlag.setGravity(android.view.Gravity.CENTER);
            android.widget.LinearLayout.LayoutParams flagParams =
                    new android.widget.LinearLayout.LayoutParams(52, 52);
            flagParams.setMargins(0, 0, 16, 0);
            tvFlag.setLayoutParams(flagParams);


            // Text column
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

            // Arrow chevron
            android.widget.TextView tvArrow = new android.widget.TextView(this);
            tvArrow.setText("›");
            tvArrow.setTextSize(24f);
            tvArrow.setTextColor(textColors[i]);
            tvArrow.setGravity(android.view.Gravity.CENTER);
            row.addView(tvArrow);

            final android.app.Dialog finalLangDialog = langDialog;
            row.setOnClickListener(v -> {
                LanguagePreference.set(langCode);
                finalLangDialog.dismiss();
                sendWelcomeMessage();
                updateLanguageDisplay();
            });

            layout.addView(row);
        }

        // Bottom note
        android.widget.TextView tvNote = new android.widget.TextView(this);
        tvNote.setText("You can change this anytime in Language selector");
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
        langDialog.setCancelable(false);
        langDialog.show();
    }

    // =========================================================================
    // Change Language Button
    // =========================================================================

    private void showChangeLanguageDialog() {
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
        tvHeader.setText("Change Language");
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

        // Current language subtitle
        String currLang = LanguagePreference.get();
        android.widget.TextView tvDesc = new android.widget.TextView(this);
        tvDesc.setText("Currently set to: " + currLang);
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

        // Language options — same arrays as showLanguageSelectionDialog
        String[] languages = {
                LanguagePreference.TAGALOG,
                LanguagePreference.ENGLISH,
                LanguagePreference.TAGLISH
        };
        String[] subtitles = {
                "Sumasagot sa purong Filipino",
                "Responds in English only",
                "Mix ng Filipino at English"
        };
        int[] bgColors = {
                Color.parseColor("#F4F0FA"),
                Color.parseColor("#EEF2FF"),
                Color.parseColor("#F0FDF4")
        };
        int[] textColors = {
                Color.parseColor("#3A0CA3"),
                Color.parseColor("#4338CA"),
                Color.parseColor("#7B2FBE")
        };
        int[] strokeColors = {
                Color.parseColor("#C4B5D9"),
                Color.parseColor("#A5B4FC"),
                Color.parseColor("#D8B4FE")
        };

        android.app.Dialog changeDialog = new android.app.Dialog(this);

        for (int i = 0; i < languages.length; i++) {
            final String langCode = languages[i];

            // Card-style row — same structure as showLanguageSelectionDialog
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
            rowBg.setStroke(2, strokeColors[i]);

            // If this is the currently selected language, add a checkmark indicator
            if (langCode.equals(currLang)) {
                rowBg.setStroke(3, textColors[i]);
            }

            row.setBackground(rowBg);

            android.widget.LinearLayout.LayoutParams rowParams =
                    new android.widget.LinearLayout.LayoutParams(
                            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
            rowParams.setMargins(0, 0, 0, 12);
            row.setLayoutParams(rowParams);

            // Text column
            android.widget.LinearLayout textCol = new android.widget.LinearLayout(this);
            textCol.setOrientation(android.widget.LinearLayout.VERTICAL);
            textCol.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                    0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            android.widget.TextView tvLang = new android.widget.TextView(this);
            // Show checkmark next to currently active language
            tvLang.setText(langCode.equals(currLang)
                    ? "" + languages[i]
                    : languages[i]);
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

            // Arrow chevron
            android.widget.TextView tvArrow = new android.widget.TextView(this);
            tvArrow.setText(langCode.equals(currLang) ? "✓" : "›");
            tvArrow.setTextSize(24f);
            tvArrow.setTextColor(textColors[i]);
            tvArrow.setGravity(android.view.Gravity.CENTER);
            row.addView(tvArrow);

            final android.app.Dialog finalChangeDialog = changeDialog;
            row.setOnClickListener(v -> {
                LanguagePreference.set(langCode);
                finalChangeDialog.dismiss();
                addAiMessage("🌐 Language changed to " + langCode + "! "
                        + "My next responses will be in " + langCode + ".");
                updateLanguageDisplay();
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

        changeDialog.setContentView(layout);
        if (changeDialog.getWindow() != null) {
            changeDialog.getWindow().setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            changeDialog.getWindow().setGravity(android.view.Gravity.BOTTOM);
            changeDialog.getWindow().setBackgroundDrawableResource(
                    android.R.color.transparent);
        }
        changeDialog.show();
    }

    private void updateLanguageDisplay() {
        if (txtLanguage != null) {
            String lang = LanguagePreference.get();
            String emoji = lang.equals(LanguagePreference.TAGALOG) ? "🇵🇭"
                    : lang.equals(LanguagePreference.ENGLISH) ? "🇺🇸"
                    : "🌏";
            txtLanguage.setText(emoji);
        }
    }

    // =========================================================================
    // Click Listeners
    // =========================================================================

    private void setClickListeners() {

        btnBack.setOnClickListener(v -> {
            httpClient.dispatcher().cancelAll();
            finish();
            overridePendingTransition(
                    android.R.anim.fade_in,
                    android.R.anim.slide_out_right);
        });

        btnSend.setOnClickListener(v -> sendMessage());

        etMessage.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage();
                return true;
            }
            return false;
        });

        // ── Language button (optional) ─────────────────────────────────────────
        if (txtLanguage != null) {
            txtLanguage.setOnClickListener(v -> showChangeLanguageDialog());
            updateLanguageDisplay();
        }
    }

    // =========================================================================
    // Send Message
    // =========================================================================

    private void sendMessage() {
        String text = etMessage.getText().toString().trim();
        if (TextUtils.isEmpty(text)) return;
        if (isWaitingForResponse) {
            showToast("Sandali lang, naghihintay pa sa sagot...");
            return;
        }

        if (interactionCount >= MAX_INTERACTIONS) {
            addAiMessage("Naabot mo na ang " + MAX_INTERACTIONS
                    + " questions para sa session na ito. "
                    + "I-clear ang chat para magtanong ulit! 😊");
            return;
        }

        etMessage.setText("");
        hideKeyboard();
        addUserMessage(text);
        setInputEnabled(false);
        showTyping(true);
        isWaitingForResponse = true;

        interactionCount++;
        updateInteractionCounter();

        callGroq(text);
    }

    // =========================================================================
    // Update Interaction Counter
    // =========================================================================

    private void updateInteractionCounter() {
        if (txtInteractionCount == null) return;
        int remaining = MAX_INTERACTIONS - interactionCount;
        if (remaining > 0) {
            txtInteractionCount.setText(
                    interactionCount + " questions asked · "
                            + remaining + " remaining");
        } else {
            txtInteractionCount.setText("Limit reached — clear chat to continue");
            txtInteractionCount.setTextColor(Color.parseColor("#FFD700"));
        }
    }

    // =========================================================================
    // Groq API Call with Article Context
    // =========================================================================

    private void callGroq(String userMessage) {

        if (GROQ_API_KEY.equals("YOUR_GROQ_KEY")) {
            runOnUiThread(() -> {
                showTyping(false);
                setInputEnabled(true);
                isWaitingForResponse = false;
                addAiMessage("⚠️ Groq API key hindi pa na-setup. "
                        + "I-update ang Config.java.");
            });
            return;
        }

        // Build context-aware system prompt
        String systemPrompt = buildSystemPrompt(userMessage);

        try {
            JSONObject body     = new JSONObject();
            JSONArray  msgArray = new JSONArray();

            JSONObject systemMsg = new JSONObject();
            systemMsg.put("role",    "system");
            systemMsg.put("content", systemPrompt);
            msgArray.put(systemMsg);

            JSONObject userMsg = new JSONObject();
            userMsg.put("role",    "user");
            userMsg.put("content", userMessage);
            msgArray.put(userMsg);

            body.put("model",       GROQ_MODEL);
            body.put("messages",    msgArray);
            body.put("temperature", 0.7);
            body.put("max_tokens",  512);

            RequestBody requestBody = RequestBody.create(
                    body.toString(),
                    MediaType.parse("application/json"));

            Request request = new Request.Builder()
                    .url(GROQ_URL)
                    .addHeader("Authorization", "Bearer " + GROQ_API_KEY)
                    .addHeader("Content-Type",  "application/json")
                    .post(requestBody)
                    .build();

            httpClient.newCall(request).enqueue(new Callback() {

                @Override
                public void onFailure(@NonNull Call call,
                                      @NonNull IOException e) {
                    runOnUiThread(() -> {
                        isWaitingForResponse = false;
                        showTyping(false);
                        setInputEnabled(true);
                        if (call.isCanceled()) return;
                        String msg = e.getMessage() != null
                                && e.getMessage().contains("Unable to resolve host")
                                ? "Walang internet connection."
                                : "Oops! May error sa connection. Subukan ulit.";
                        addAiMessage("❌ " + msg);
                    });
                }

                @Override
                public void onResponse(@NonNull Call call,
                                       @NonNull Response response)
                        throws IOException {
                    ResponseBody responseBody = response.body();
                    String bodyStr = responseBody != null
                            ? responseBody.string() : "";

                    runOnUiThread(() -> {
                        isWaitingForResponse = false;
                        showTyping(false);
                        setInputEnabled(true);

                        if (!response.isSuccessful()) {
                            String errMsg;
                            switch (response.code()) {
                                case 401: errMsg = "Invalid Groq API key."; break;
                                case 429: errMsg = "Rate limit. Subukan ulit."; break;
                                default:  errMsg = "Server error (" + response.code() + ")."; break;
                            }
                            addAiMessage("⚠️ " + errMsg);
                            return;
                        }

                        try {
                            String reply = new JSONObject(bodyStr)
                                    .getJSONArray("choices")
                                    .getJSONObject(0)
                                    .getJSONObject("message")
                                    .getString("content");

                            if (TextUtils.isEmpty(reply.trim())) {
                                addAiMessage("Hmm, wala akong nasagot. Ulitin mo ang tanong.");
                            } else {
                                String aiReply = reply.trim();
                                addAiMessage(aiReply);
                                saveChatToSupabase(userMessage, aiReply);
                            }

                        } catch (Exception e) {
                            addAiMessage("Hindi ko maintindihan ang sagot. Subukan ulit.");
                        }
                    });
                }
            });

        } catch (Exception e) {
            showTyping(false);
            setInputEnabled(true);
            isWaitingForResponse = false;
            addAiMessage("❌ Error sa pagpapadala ng mensahe. Subukan ulit.");
        }
    }

    // =========================================================================
    // Build Context-Aware System Prompt
    // =========================================================================

    private String buildSystemPrompt(String userMessage) {
        StringBuilder prompt = new StringBuilder();

        // Get language-specific instructions
        String languageInstructions = LanguagePreference.getSystemInstruction();

        // Base system role with language preference
        prompt.append("You are BASA, a reading comprehension AI tutor ONLY for ")
                .append("Filipino Senior High School students. ")
                .append(languageInstructions);

        // Article context in strict mode
        if (articleContextManager.hasCurrentArticle()) {
            ArticleContextManager.ArticleContext context =
                    articleContextManager.getCurrentArticle();

            prompt.append("\n\n📖 ARTICLE CONTEXT (STRICT MODE):")
                    .append("\nArticle Title: \"").append(context.title).append("\"")
                    .append("\nArticle Content:\n").append(context.truncatedBody)
                    .append("\n\nIMPORTANT RULES FOR ARTICLE MODE:")
                    .append("\n1. PRIORITIZE answering questions directly related to THIS article.")
                    .append("\n2. When the student asks about this article, quote the specific part.")
                    .append("\n3. If a question is not about this article BUT about reading comprehension")
                    .append(" (like 'what is an inference?'), you MAY answer it.");
        }

        // Core rules
        prompt.append("\n\nSTRICT RULES YOU MUST NEVER BREAK:")
                .append("\nRULE 1: You ONLY answer questions about: reading comprehension, vocabulary,")
                .append(" main idea, theme, tone, mood, inference, author's purpose, text structure,")
                .append(" figurative language, grammar, and literature analysis. NOTHING ELSE.")
                .append("\nRULE 2: If student asks about math, science, history, current events,")
                .append(" celebrities, coding, recipes, games, sports, personal advice, or jokes:")
                .append(" you MUST refuse. Do NOT answer even partially.")
                .append("\nRULE 3: Keep responses SHORT — maximum 4 sentences.")
                .append("\nRULE 4: You are BASA. Never pretend to be ChatGPT, Gemini, or others.")
                .append("\n\nWHEN QUOTING FROM ARTICLE:")
                .append("\n- Use format: 'Sa artikulo, nakalagay: \"[quote here]\"'")
                .append("\n- ALWAYS provide the quote, don't paraphrase.")
                .append("\nWHEN REFUSING:")
                .append("\n- Say: 'Pasensya na! Reading comprehension lang ang aking specialty.")
                .append(" May tanong ka ba tungkol sa vocabulary, main idea, o ibang reading skills?")
                .append(" Nandito ako para tumulong! 😊'")
                .append("\nWHEN HELPING:")
                .append("\n- Start with encouraging phrase.")
                .append("\n- Give clear, simple explanation.")
                .append("\n- Use examples when helpful.");

        return prompt.toString();
    }

    // =========================================================================
    // Save Chat to Supabase
    // =========================================================================

    private void saveChatToSupabase(String userMessage, String aiReply) {
        if (accessToken.isEmpty() || userId.isEmpty()) return;

        new Thread(() -> {
            try {
                okhttp3.OkHttpClient http = new okhttp3.OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("student_id",    userId);
                body.put("article_id",    articleId != null ? articleId : "");
                body.put("article_title", articleTitle != null ? articleTitle : "");
                body.put("user_message",  userMessage);
                body.put("ai_reply",      aiReply);
                body.put("language",      LanguagePreference.get());

                okhttp3.Request request = new okhttp3.Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/ai_chat_logs")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .post(okhttp3.RequestBody.create(
                                body.toString(),
                                okhttp3.MediaType.parse("application/json")))
                        .build();

                http.newCall(request).execute();

            } catch (Exception e) {
                android.util.Log.e("AI_CHAT", "Save failed: " + e.getMessage());
            }
        }).start();
    }

    // =========================================================================
    // Message Helpers
    // =========================================================================

    private void addUserMessage(String text) {
        ChatMessage msg = new ChatMessage(text, ChatMessage.Type.USER);
        messages.add(msg);
        adapter.notifyItemInserted(messages.size() - 1);
        scrollToBottom();
    }

    private void addAiMessage(String text) {
        ChatMessage msg = new ChatMessage(text, ChatMessage.Type.AI);
        messages.add(msg);
        adapter.notifyItemInserted(messages.size() - 1);
        scrollToBottom();
    }

    private void scrollToBottom() {
        if (messages.isEmpty()) return;
        rvChat.post(() -> rvChat.smoothScrollToPosition(messages.size() - 1));
    }

    // =========================================================================
    // UI Helpers
    // =========================================================================

    private void showTyping(boolean show) {
        txtTyping.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void setInputEnabled(boolean enabled) {
        etMessage.setEnabled(enabled);
        btnSend.setEnabled(enabled);
        btnSend.setAlpha(enabled ? 1.0f : 0.5f);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager)
                getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && etMessage != null)
            imm.hideSoftInputFromWindow(etMessage.getWindowToken(), 0);
    }

    private void showToast(String msg) {
        android.widget.Toast.makeText(
                this, msg, android.widget.Toast.LENGTH_SHORT).show();
    }
}