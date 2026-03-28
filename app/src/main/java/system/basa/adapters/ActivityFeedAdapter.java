// app/src/main/java/system/basa/adapters/ActivityFeedAdapter.java
package system.basa.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;
import system.basa.R;
import system.basa.models.ActivityFeedItem;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class ActivityFeedAdapter extends RecyclerView.Adapter<ActivityFeedAdapter.ViewHolder> {

    private List<ActivityFeedItem> items;
    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(ActivityFeedItem item);
    }

    public ActivityFeedAdapter(List<ActivityFeedItem> items, OnItemClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_activity_feed, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ActivityFeedItem item = items.get(position);
        holder.bind(item);
    }

    @Override
    public int getItemCount() {
        return items != null ? items.size() : 0;
    }

    public void updateItems(List<ActivityFeedItem> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        CardView cardActivity;
        TextView txtInitials, txtStudentName, txtAction, txtArticle;
        TextView txtScore, txtTime, txtTimeAgo;

        ViewHolder(View itemView) {
            super(itemView);
            cardActivity = itemView.findViewById(R.id.cardActivity);
            txtInitials = itemView.findViewById(R.id.txtInitials);
            txtStudentName = itemView.findViewById(R.id.txtStudentName);
            txtAction = itemView.findViewById(R.id.txtAction);
            txtArticle = itemView.findViewById(R.id.txtArticle);
            txtScore = itemView.findViewById(R.id.txtScore);
            txtTime = itemView.findViewById(R.id.txtTime);
            txtTimeAgo = itemView.findViewById(R.id.txtTimeAgo);
        }

        void bind(ActivityFeedItem item) {
            // Avatar initials
            txtInitials.setText(item.avatarInitials);

            // Student name
            txtStudentName.setText(item.studentName);

            // Action label
            txtAction.setText(item.getActionEmoji() + " " + item.getActionLabel());

            // Article title
            txtArticle.setText(item.articleTitle != null ? item.articleTitle : "—");

            // Score (if quiz_completed)
            if ("quiz_completed".equals(item.actionType)) {
                txtScore.setText(item.score + "%");
                txtScore.setVisibility(View.VISIBLE);
            } else {
                txtScore.setVisibility(View.GONE);
            }

            // Time taken
            if (item.timeTaken > 0) {
                txtTime.setText("⏱ " + item.getFormattedTime());
                txtTime.setVisibility(View.VISIBLE);
            } else {
                txtTime.setVisibility(View.GONE);
            }

            // Time ago
            txtTimeAgo.setText(getTimeAgo(item.createdAt));

            // Click listener
            cardActivity.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onItemClick(item);
                }
            });
        }

        private String getTimeAgo(java.util.Date date) {
            if (date == null) return "—";

            long now = System.currentTimeMillis();
            long then = date.getTime();
            long diffMs = now - then;
            long diffMin = diffMs / (60 * 1000);
            long diffHr = diffMs / (60 * 60 * 1000);
            long diffDay = diffMs / (24 * 60 * 60 * 1000);

            if (diffMin < 1) return "now";
            if (diffMin < 60) return diffMin + "m ago";
            if (diffHr < 24) return diffHr + "h ago";
            if (diffDay < 7) return diffDay + "d ago";

            SimpleDateFormat sdf = new SimpleDateFormat("MMM dd", Locale.US);
            return sdf.format(date);
        }
    }
}