package system.basa.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.RecyclerView;

import system.basa.R;
import system.basa.models.Article;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for the article list screen.
 * Displays articles with difficulty color bar, badge, and score if attempted.
 */
public class ArticleAdapter extends RecyclerView.Adapter<ArticleAdapter.ViewHolder> {

    // ─── Listener interface ───────────────────────────────────────────────────
    public interface OnArticleClickListener {
        void onArticleClick(Article article);
    }

    // ─── Fields ───────────────────────────────────────────────────────────────
    private final Context                context;
    private       List<Article>          articles; // currently displayed list
    private final OnArticleClickListener listener;

    // =========================================================================
    // Constructor
    // =========================================================================

    public ArticleAdapter(Context context, List<Article> articles,
                          OnArticleClickListener listener) {
        this.context  = context;
        this.articles = new ArrayList<>(articles);
        this.listener = listener;
    }

    // =========================================================================
    // Update list
    // =========================================================================

    /**
     * Replaces the displayed list and refreshes the RecyclerView.
     * Called after Supabase fetch or when filter/search changes.
     */
    public void updateList(List<Article> newList) {
        this.articles = new ArrayList<>(newList);
        notifyDataSetChanged();
    }

    // =========================================================================
    // RecyclerView boilerplate
    // =========================================================================

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context)
                .inflate(R.layout.item_article, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Article article = articles.get(position);
        holder.bind(article);

        holder.itemView.setOnClickListener(v -> {
            if (article.isLocked()) {
                showLockedDialog();
                return;
            }
            if (listener != null) listener.onArticleClick(article);
        });
    }

    // ── Locked dialog ─────────────────────────────────────────────────────────
    // Replace the showLockedDialog method with this:
    private void showLockedDialog() {
        android.app.Dialog dialog = new android.app.Dialog(context);

        // Root layout
        android.widget.LinearLayout layout = new android.widget.LinearLayout(context);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setBackgroundResource(R.drawable.bg_bottom_sheet);
        layout.setPadding(60, 48, 60, 48);

        // Lock icon
        android.widget.TextView tvIcon = new android.widget.TextView(context);
        tvIcon.setText("🔒");
        tvIcon.setTextSize(48f);
        tvIcon.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams iconParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        iconParams.setMargins(0, 0, 0, 16);
        tvIcon.setLayoutParams(iconParams);
        layout.addView(tvIcon);

        // Title
        android.widget.TextView tvTitle = new android.widget.TextView(context);
        tvTitle.setText("Article Locked");
        tvTitle.setTextSize(20f);
        tvTitle.setTextColor(android.graphics.Color.parseColor("#1A1A2E"));
        tvTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvTitle.setGravity(android.view.Gravity.CENTER);
        android.widget.LinearLayout.LayoutParams titleParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        titleParams.setMargins(0, 0, 0, 12);
        tvTitle.setLayoutParams(titleParams);
        layout.addView(tvTitle);

        // Message
        android.widget.TextView tvMessage = new android.widget.TextView(context);
        tvMessage.setText("Complete the previous article to unlock this one:");
        tvMessage.setTextSize(14f);
        tvMessage.setTextColor(android.graphics.Color.parseColor("#666666"));
        tvMessage.setGravity(android.view.Gravity.CENTER);
        tvMessage.setLineSpacing(0, 1.4f);
        android.widget.LinearLayout.LayoutParams msgParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        msgParams.setMargins(0, 0, 0, 24);
        tvMessage.setLayoutParams(msgParams);
        layout.addView(tvMessage);

        // Requirements card
        androidx.cardview.widget.CardView reqCard =
                new androidx.cardview.widget.CardView(context);
        android.widget.LinearLayout.LayoutParams cardParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, 0, 0, 24);
        reqCard.setLayoutParams(cardParams);
        reqCard.setRadius(12f);
        reqCard.setCardElevation(0f);
        reqCard.setCardBackgroundColor(android.graphics.Color.parseColor("#F4F0FA"));

        android.widget.LinearLayout reqLayout = new android.widget.LinearLayout(context);
        reqLayout.setOrientation(android.widget.LinearLayout.VERTICAL);
        reqLayout.setPadding(24, 20, 24, 20);

        // Requirement 1
        android.widget.LinearLayout req1 = new android.widget.LinearLayout(context);
        req1.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        req1.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.LinearLayout.LayoutParams req1Params =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        req1Params.setMargins(0, 0, 0, 12);
        req1.setLayoutParams(req1Params);

        android.widget.TextView check1 = new android.widget.TextView(context);
        check1.setText("📖");
        check1.setTextSize(18f);
        android.widget.LinearLayout.LayoutParams check1Params =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        check1Params.setMargins(0, 0, 12, 0);
        check1.setLayoutParams(check1Params);
        req1.addView(check1);

        android.widget.TextView text1 = new android.widget.TextView(context);
        text1.setText("Read the article completely");
        text1.setTextSize(13f);
        text1.setTextColor(android.graphics.Color.parseColor("#3A0CA3"));
        text1.setTypeface(ResourcesCompat.getFont(context, R.font.poppins_medium));
        req1.addView(text1);
        reqLayout.addView(req1);

        // Requirement 2
        android.widget.LinearLayout req2 = new android.widget.LinearLayout(context);
        req2.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        req2.setGravity(android.view.Gravity.CENTER_VERTICAL);

        android.widget.TextView check2 = new android.widget.TextView(context);
        check2.setText("✅");
        check2.setTextSize(18f);
        android.widget.LinearLayout.LayoutParams check2Params =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        check2Params.setMargins(0, 0, 12, 0);
        check2.setLayoutParams(check2Params);
        req2.addView(check2);

        android.widget.TextView text2 = new android.widget.TextView(context);
        text2.setText("Pass the quiz with 80% or higher");
        text2.setTextSize(13f);
        text2.setTextColor(android.graphics.Color.parseColor("#3A0CA3"));
        text2.setTypeface(ResourcesCompat.getFont(context, R.font.poppins_medium));
        req2.addView(text2);
        reqLayout.addView(req2);

        reqCard.addView(reqLayout);
        layout.addView(reqCard);

        // Got it button
        com.google.android.material.button.MaterialButton btnGotIt =
                new com.google.android.material.button.MaterialButton(context);
        btnGotIt.setText("Got it!");
        btnGotIt.setTextSize(15f);
        btnGotIt.setTextColor(android.graphics.Color.WHITE);
        android.widget.LinearLayout.LayoutParams btnParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 140);
        btnGotIt.setLayoutParams(btnParams);
        try {
            btnGotIt.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            android.graphics.Color.parseColor("#3A0CA3")));
            btnGotIt.setCornerRadius(28);
        } catch (Exception ignored) {}
        layout.addView(btnGotIt);

        btnGotIt.setOnClickListener(v -> dialog.dismiss());

        // Build dialog
        dialog.setContentView(layout);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(android.view.Gravity.BOTTOM);
            dialog.getWindow().setBackgroundDrawableResource(
                    android.R.color.transparent);
        }
        dialog.show();
    }

    @Override
    public int getItemCount() { return articles.size(); }

    // =========================================================================
    // ViewHolder
    // =========================================================================

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final View     viewDifficultyBar;
        private final TextView txtArticleType;
        private final TextView txtArticleTitle;
        private final TextView txtArticleMeta;
        private final TextView txtDifficultyBadge;
        private final TextView txtScore;
        private final TextView overlayLocked;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            viewDifficultyBar  = itemView.findViewById(R.id.viewDifficultyBar);
            txtArticleType     = itemView.findViewById(R.id.txtArticleType);
            txtArticleTitle    = itemView.findViewById(R.id.txtArticleTitle);
            txtArticleMeta     = itemView.findViewById(R.id.txtArticleMeta);
            txtDifficultyBadge = itemView.findViewById(R.id.txtDifficultyBadge);
            txtScore           = itemView.findViewById(R.id.txtScore);
            overlayLocked      = itemView.findViewById(R.id.overlayLocked);
        }

        void bind(Article article) {
            // Difficulty color bar
            viewDifficultyBar.setBackgroundColor(
                    article.getDifficultyColor());

            // Text fields
            txtArticleType.setText(
                    article.getType() != null
                            ? article.getType().toUpperCase() : "");
            txtArticleTitle.setText(article.getTitle());
            txtArticleMeta.setText(
                    article.getQuestions() + " questions · ~"
                            + article.getReadMinutes() + " min read");

            // Difficulty badge text and color
            txtDifficultyBadge.setText(article.getDifficultyBadge());
            txtDifficultyBadge.setTextColor(article.getBadgeTextColor());

            // Score badge — only visible if already attempted
            if (txtScore != null) {
                if (article.isAttempted()) {
                    txtScore.setVisibility(View.VISIBLE);
                    txtScore.setText(article.getUserScore() + "%");
                } else {
                    txtScore.setVisibility(View.GONE);
                }
            }
            if (overlayLocked != null) {
                overlayLocked.setVisibility(
                        article.isLocked() ? View.VISIBLE : View.GONE);
            }
            itemView.setAlpha(article.isLocked() ? 0.45f : 1.0f);
        }
    }
}