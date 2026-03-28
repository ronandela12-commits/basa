package system.basa;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

public class PostTestComparisonDialog {

    public static void show(Context context, int pretestScore, int posttestScore) {
        int improvement = posttestScore - pretestScore;
        String message;
        int messageColor;

        if (improvement > 20) {
            message = "🚀 OUTSTANDING IMPROVEMENT!\n"
                    + "You improved by " + improvement + "% from pre-test to post-test.\n"
                    + "Your hard work paid off!";
            messageColor = Color.parseColor("#4CAF50");
        } else if (improvement > 10) {
            message = "📈 GREAT IMPROVEMENT!\n"
                    + "You improved by " + improvement + "% from pre-test to post-test.";
            messageColor = Color.parseColor("#2196F3");
        } else if (improvement > 0) {
            message = "✓ IMPROVEMENT!\n"
                    + "You improved by " + improvement + "% from pre-test to post-test.";
            messageColor = Color.parseColor("#FF9800");
        } else if (improvement == 0) {
            message = "Your score remained the same.\n"
                    + "Pre-test: " + pretestScore + "% | Post-test: " + posttestScore + "%";
            messageColor = Color.parseColor("#757575");
        } else {
            message = "Your post-test score is " + Math.abs(improvement) + "% lower.\n"
                    + "Continue practicing your reading skills!";
            messageColor = Color.parseColor("#F44336");
        }

        // Build dialog
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 40, 48, 40);

        TextView title = new TextView(context);
        title.setText("📊 PRE/POST COMPARISON");
        title.setTextSize(16f);
        title.setTextColor(messageColor);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams titleP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        titleP.setMargins(0, 0, 0, 24);
        title.setLayoutParams(titleP);
        root.addView(title);

        // Score comparison bars
        LinearLayout scoresRow = new LinearLayout(context);
        scoresRow.setOrientation(LinearLayout.HORIZONTAL);
        scoresRow.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams rowP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowP.setMargins(0, 0, 0, 24);
        scoresRow.setLayoutParams(rowP);

        // Pre-test
        LinearLayout preCol = buildScoreColumn(context, "PRE-TEST", pretestScore, "#3A0CA3");
        scoresRow.addView(preCol);

        // Arrow
        TextView arrow = new TextView(context);
        arrow.setText("→");
        arrow.setTextSize(24f);
        arrow.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams arrowP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        arrowP.setMargins(16, 0, 16, 0);
        arrow.setLayoutParams(arrowP);
        scoresRow.addView(arrow);

        // Post-test
        LinearLayout postCol = buildScoreColumn(context, "POST-TEST", posttestScore, messageColor + "");
        scoresRow.addView(postCol);

        root.addView(scoresRow);

        // Message
        TextView messageText = new TextView(context);
        messageText.setText(message);
        messageText.setTextSize(13f);
        messageText.setTextColor(Color.parseColor("#333333"));
        messageText.setLineSpacing(0, 1.6f);
        messageText.setGravity(android.view.Gravity.CENTER);
        root.addView(messageText);

        new AlertDialog.Builder(context)
                .setView(root)
                .setPositiveButton("OK", null)
                .create()
                .show();
    }

    private static LinearLayout buildScoreColumn(Context context,
                                                 String label,
                                                 int score,
                                                 String colorHex) {
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams colP = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        col.setLayoutParams(colP);

        TextView tvLabel = new TextView(context);
        tvLabel.setText(label);
        tvLabel.setTextSize(10f);
        tvLabel.setTextColor(Color.parseColor("#666666"));
        tvLabel.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams labelP = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        labelP.setMargins(0, 0, 0, 8);
        tvLabel.setLayoutParams(labelP);
        col.addView(tvLabel);

        TextView tvScore = new TextView(context);
        tvScore.setText(score + "%");
        tvScore.setTextSize(24f);
        tvScore.setTextColor(Color.parseColor(colorHex.startsWith("#") ? colorHex : "#" + colorHex));
        tvScore.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        col.addView(tvScore);

        return col;
    }
}