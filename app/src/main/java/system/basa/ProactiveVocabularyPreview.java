package system.basa;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class ProactiveVocabularyPreview {

    // --- Main preview dialog ---
    public static void showPreviewDialog(Context context,
                                         String articleText,
                                         String articleTitle,
                                         String accessToken,
                                         Runnable onDismiss) {
        List<String> difficultWords = extractDifficultWords(articleText);
        List<Boolean> tapped = new ArrayList<>();
        for (int i = 0; i < difficultWords.size(); i++) tapped.add(false);

        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("📚 Preview: Key Words in \"" + articleTitle + "\"");

        ScrollView scrollView = new ScrollView(context);
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 32, 40, 32);

        for (int i = 0; i < Math.min(5, difficultWords.size()); i++) {
            final int index = i;
            String word = difficultWords.get(i);

            TextView tvWord = new TextView(context);
            tvWord.setText(word);
            tvWord.setTextSize(16f);
            tvWord.setTextColor(Color.parseColor("#7B2FBE"));
            tvWord.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);

            TextView tvDef = new TextView(context);
            tvDef.setText("Tap to reveal definition");
            tvDef.setTextSize(12f);
            tvDef.setTextColor(Color.parseColor("#C4B5D9"));
            tvDef.setLineSpacing(0, 1.5f);
            tvDef.setVisibility(View.GONE);

            // Add margin between words
            LinearLayout.LayoutParams wordParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            wordParams.setMargins(0, 16, 0, 8);
            tvWord.setLayoutParams(wordParams);

            LinearLayout.LayoutParams defParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            defParams.setMargins(0, 0, 0, 16);
            tvDef.setLayoutParams(defParams);

            tvWord.setOnClickListener(v -> {
                tvDef.setVisibility(View.VISIBLE);
                tvDef.setText("Loading...");

                fetchDefinition(context, word, accessToken, (english, taglish) -> {
                    tvDef.setText("EN: " + english + "\n\nTL: " + taglish);
                    tapped.set(index, true);
                    saveWordToVocabularyOnline(context, accessToken, word, english, taglish, articleTitle);

                    // Check if all words have been tapped
                    boolean allTapped = true;
                    for (Boolean tap : tapped) {
                        if (!tap) {
                            allTapped = false;
                            break;
                        }
                    }

                    // Enable button if all tapped
                    if (allTapped) {
                        AlertDialog dialog = (AlertDialog) scrollView.getTag();
                        if (dialog != null) {
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setAlpha(1.0f);
                        }
                    }
                });
            });

            layout.addView(tvWord);
            layout.addView(tvDef);
        }

        scrollView.addView(layout);

        builder.setView(scrollView);
        builder.setPositiveButton("Start Reading →", (d, w) -> {
            d.dismiss();
            if (onDismiss != null) onDismiss.run();
        });

        builder.setCancelable(false);
        AlertDialog dialog = builder.create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setAlpha(0.4f);
        });

        dialog.show();

        // Store dialog reference for use in click listeners
        scrollView.setTag(dialog);
    }

    // --- Definition Async Callback ---
    public interface DefinitionCallback {
        void onDefinition(String english, String taglish);
    }

    // --- Fetches EN + TL definition from AI (Groq) JSON format ---
    public static void fetchDefinition(Context context, String word, String accessToken, DefinitionCallback callback) {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                String prompt =
                        "You are a Filipino-English bilingual reading assistant for high school students. " +
                                "Given the word: \"" + word + "\" " +
                                "Respond in this EXACT JSON format only, no extra text:\n" +
                                "{\n" +
                                "  \"english\": \"A clear, simple English definition in 1-2 sentences.\",\n" +
                                "  \"taglish\": \"Isang madaling paliwanag sa Taglish. Halimbawa, ang salitang ito ay...\"\n" +
                                "}";

                JSONObject body = new JSONObject();
                body.put("model", Config.GROQ_MODEL);
                body.put("max_tokens", 80);
                body.put("temperature", 0.3);

                org.json.JSONArray messages = new org.json.JSONArray();
                JSONObject msg = new JSONObject();
                msg.put("role", "user");
                msg.put("content", prompt);
                messages.put(msg);
                body.put("messages", messages);

                Request request = new Request.Builder()
                        .url(Config.GROQ_URL)
                        .addHeader("Authorization", "Bearer " + Config.GROQ_API_KEY)
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(body.toString(), MediaType.parse("application/json")))
                        .build();

                Response response = http.newCall(request).execute();
                String result = response.body() != null ? response.body().string() : "{}";

                JSONObject groqJson = new JSONObject(result);
                String content = groqJson
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                        .trim();

                // Clean up if response wrapped in markdown
                if (content.startsWith("```")) {
                    content = content.replaceAll("```json|```", "").trim();
                }

                JSONObject defJson = new JSONObject(content);
                String englishDef = defJson.optString("english", "Definition unavailable");
                String taglishDef = defJson.optString("taglish", "Paliwanag hindi makuha");

                ((android.app.Activity) context).runOnUiThread(() -> {
                    callback.onDefinition(englishDef, taglishDef);
                });

            } catch (Exception e) {
                e.printStackTrace();
                ((android.app.Activity) context).runOnUiThread(() -> {
                    callback.onDefinition("Definition unavailable", "Paliwanag hindi makuha");
                });
            }
        }).start();
    }

    // --- Save each acknowledged word to student's vocabulary (Supabase) ---
    public static void saveWordToVocabularyOnline(Context context, String accessToken,
                                                  String word, String english, String taglish, String articleTitle) {
        new Thread(() -> {
            try {
                SharedPreferences prefs = context.getSharedPreferences("basa_session", Context.MODE_PRIVATE);
                String userId = prefs.getString("user_id", "");
                OkHttpClient http = new OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("student_id", userId);
                body.put("word", word);
                body.put("definition", english);
                body.put("taglish", taglish);
                body.put("article_title", articleTitle != null ? articleTitle : "");

                Request req = new Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/vocabulary")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type", "application/json")
                        .addHeader("Prefer", "return=minimal")
                        .post(RequestBody.create(body.toString(), MediaType.parse("application/json")))
                        .build();

                http.newCall(req).execute();

            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    // --- Simple most-frequent/rare/long word extractor ---
    public static List<String> extractDifficultWords(String text) {
        List<String> difficult = new ArrayList<>();
        if (text == null || text.isEmpty()) return difficult;

        String[] words = text.toLowerCase().split("\\s+");
        Set<String> stopWords = new HashSet<>(Arrays.asList(
                "the", "a", "an", "and", "or", "but", "in", "on", "at", "to", "for", "of", "with", "by", "from",
                "is", "was", "are", "been", "be", "have", "has", "had", "do", "does", "did",
                "will", "would", "could", "should", "may", "might", "can", "this", "that", "these", "those",
                "sa", "ng", "ang", "si", "ni", "na", "kay", "ito", "yan", "iyon", "sila", "kami", "tayo"
        ));

        Map<String, Integer> candidates = new HashMap<>();
        for (String word : words) {
            word = word.replaceAll("[^a-z]", "");
            if (word.length() <= 5 || stopWords.contains(word)) continue;
            candidates.put(word, candidates.getOrDefault(word, 0) + 1);
        }

        List<Map.Entry<String, Integer>> entries = new ArrayList<>(candidates.entrySet());
        entries.sort((a, b) -> a.getValue().equals(b.getValue())
                ? a.getKey().compareTo(b.getKey())
                : Integer.compare(a.getValue(), b.getValue()));

        for (int i = 0; i < Math.min(5, entries.size()); i++) {
            difficult.add(entries.get(i).getKey());
        }
        return difficult;
    }
}