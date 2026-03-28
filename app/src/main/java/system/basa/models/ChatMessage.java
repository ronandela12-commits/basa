package system.basa.models;

import java.util.ArrayList;
import java.util.List;

public class ChatMessage {

    public enum Type { USER, AI }

    private String text;
    private Type   type;
    private long   timestamp;

    // NEW: Article excerpt reference
    private String excerptReference;  // The actual text quoted from article
    private int    excerptStartChar;  // Character position in article
    private int    excerptEndChar;    // Character position in article
    private String articleId;         // Which article this references

    // NEW: Follow-up context
    private String parentMessageId;   // For follow-up questions
    private List<String> contextTags; // Tags like "paragraph_3", "topic_main_idea"

    public ChatMessage(String text, Type type) {
        this.text      = text;
        this.type      = type;
        this.timestamp = System.currentTimeMillis();
        this.contextTags = new ArrayList<>();
    }

    // ── Getters ───────────────────────────────────────────────────────────
    public String getText()              { return text; }
    public Type   getType()              { return type; }
    public long   getTimestamp()         { return timestamp; }
    public String getExcerptReference()  { return excerptReference; }
    public int    getExcerptStartChar()  { return excerptStartChar; }
    public int    getExcerptEndChar()    { return excerptEndChar; }
    public String getArticleId()         { return articleId; }
    public String getParentMessageId()   { return parentMessageId; }
    public List<String> getContextTags() { return contextTags; }

    // ── Setters ───────────────────────────────────────────────────────────
    public void setExcerptReference(String excerpt, int start, int end, String articleId) {
        this.excerptReference = excerpt;
        this.excerptStartChar = start;
        this.excerptEndChar = end;
        this.articleId = articleId;
    }

    public void setParentMessageId(String parentId) {
        this.parentMessageId = parentId;
    }

    public void addContextTag(String tag) {
        this.contextTags.add(tag);
    }

    // ── Type checks ───────────────────────────────────────────────────────
    public boolean isUser() { return type == Type.USER; }
    public boolean isAi()   { return type == Type.AI; }
    public boolean hasExcerpt() { return excerptReference != null && !excerptReference.isEmpty(); }
}