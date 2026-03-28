package system.basa.managers;

import android.util.Log;
import java.util.HashMap;
import java.util.Map;

public class ArticleContextManager {

    private static final String TAG = "ArticleContextManager";
    private static final int MAX_ARTICLE_LENGTH = 3000; // Increased from 1500

    // Cache for article contexts
    private Map<String, ArticleContext> contextCache = new HashMap<>();
    private String currentArticleId;

    public static class ArticleContext {
        public String id;
        public String title;
        public String body;
        public String truncatedBody;
        public long loadedAt;

        public ArticleContext(String id, String title, String body) {
            this.id = id;
            this.title = title;
            this.body = body;
            this.truncatedBody = truncateArticle(body);
            this.loadedAt = System.currentTimeMillis();
        }

        private static String truncateArticle(String body) {
            if (body == null) return "";
            return body.length() > MAX_ARTICLE_LENGTH
                    ? body.substring(0, MAX_ARTICLE_LENGTH) + "..."
                    : body;
        }
    }

    /**
     * Load or switch to a different article context
     */
    public void setCurrentArticle(String articleId, String title, String body) {
        if (articleId == null || articleId.isEmpty()) {
            currentArticleId = null;
            return;
        }

        // Check if already cached
        if (!contextCache.containsKey(articleId)) {
            contextCache.put(articleId, new ArticleContext(articleId, title, body));
            Log.d(TAG, "Cached article: " + articleId);
        }

        currentArticleId = articleId;
        Log.d(TAG, "Switched to article: " + articleId);
    }

    /**
     * Get current article context
     */
    public ArticleContext getCurrentArticle() {
        if (currentArticleId == null) return null;
        return contextCache.get(currentArticleId);
    }

    /**
     * Get article by ID from cache
     */
    public ArticleContext getArticle(String articleId) {
        return contextCache.get(articleId);
    }

    /**
     * Find excerpt in article and return its position
     * Returns int[] { startIndex, endIndex } or null if not found
     */
    public int[] findExcerptPosition(String excerpt, String articleId) {
        ArticleContext context = getArticle(articleId);
        if (context == null || context.body == null) return null;

        int startIndex = context.body.indexOf(excerpt);
        if (startIndex == -1) return null;

        int endIndex = startIndex + excerpt.length();
        return new int[]{startIndex, endIndex};
    }

    /**
     * Extract context around a position (e.g., paragraph containing position)
     */
    public String getContextAroundPosition(int position, String articleId, int contextLength) {
        ArticleContext context = getArticle(articleId);
        if (context == null || context.body == null) return null;

        int startPos = Math.max(0, position - contextLength);
        int endPos = Math.min(context.body.length(), position + contextLength);
        return context.body.substring(startPos, endPos);
    }

    /**
     * Get article excerpt with surrounding context
     */
    public String getExcerptWithContext(String excerpt, String articleId) {
        int[] positions = findExcerptPosition(excerpt, articleId);
        if (positions == null) return excerpt;

        ArticleContext context = getArticle(articleId);
        int startPos = Math.max(0, positions[0] - 100);
        int endPos = Math.min(context.body.length(), positions[1] + 100);

        return context.body.substring(startPos, endPos);
    }

    /**
     * Check if a question is about current article
     */
    public boolean isQuestionAboutCurrentArticle(String question, String articleId) {
        ArticleContext context = getArticle(articleId);
        if (context == null) return false;

        String lowerQuestion = question.toLowerCase();
        String lowerBody = context.body.toLowerCase();

        // Extract key words from question (more than 3 chars)
        String[] words = lowerQuestion.split("\\s+");
        int matchCount = 0;

        for (String word : words) {
            if (word.length() > 3 && lowerBody.contains(word)) {
                matchCount++;
            }
        }

        // If at least 2 key words match, it's likely about the article
        return matchCount >= 2;
    }

    /**
     * Clear cache for memory management
     */
    public void clearCache(String articleId) {
        contextCache.remove(articleId);
        if (currentArticleId != null && currentArticleId.equals(articleId)) {
            currentArticleId = null;
        }
    }

    public void clearAllCache() {
        contextCache.clear();
        currentArticleId = null;
    }

    public boolean hasCurrentArticle() {
        return currentArticleId != null && contextCache.containsKey(currentArticleId);
    }
}