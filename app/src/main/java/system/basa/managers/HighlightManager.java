package system.basa.managers;

import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HighlightManager {

    private static final String TAG = "HighlightManager";

    public static class Highlight {
        public String id;
        public String text;
        public String note;
        public String color;
        public long createdAt;
        public String articleId;

        public Highlight(String text, String articleId) {
            this.id = java.util.UUID.randomUUID().toString();
            this.text = text;
            this.articleId = articleId;
            this.color = "#FFD700"; // Default yellow
            this.createdAt = System.currentTimeMillis();
        }
    }

    private Map<String, List<Highlight>> highlightsByArticle = new HashMap<>();

    /**
     * Add a highlight to an article
     */
    public Highlight addHighlight(String text, String articleId, String note, String color) {
        Highlight highlight = new Highlight(text, articleId);
        highlight.note = note;
        highlight.color = color;

        if (!highlightsByArticle.containsKey(articleId)) {
            highlightsByArticle.put(articleId, new ArrayList<>());
        }

        highlightsByArticle.get(articleId).add(highlight);
        Log.d(TAG, "Added highlight in article " + articleId + ": " + text);
        return highlight;
    }

    /**
     * Get all highlights for an article
     */
    public List<Highlight> getHighlights(String articleId) {
        return highlightsByArticle.getOrDefault(articleId, new ArrayList<>());
    }

    /**
     * Remove a highlight
     */
    public boolean removeHighlight(String highlightId, String articleId) {
        List<Highlight> highlights = highlightsByArticle.get(articleId);
        if (highlights == null) return false;

        return highlights.removeIf(h -> h.id.equals(highlightId));
    }

    /**
     * Generate a question based on a highlight
     */
    public String generateQuestionFromHighlight(String highlightedText) {
        return "You highlighted: \"" + highlightedText + "\". Can you explain this more?";
    }

    /**
     * Clear highlights for an article
     */
    public void clearHighlights(String articleId) {
        highlightsByArticle.remove(articleId);
    }
}