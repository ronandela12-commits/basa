package system.basa.adapters;

import android.content.Context;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import system.basa.R;
import system.basa.models.LeaderboardEntry;

import java.util.ArrayList;
import java.util.List;

public class LeaderboardAdapter
        extends RecyclerView.Adapter<LeaderboardAdapter.ViewHolder> {

    private final Context              context;
    private       List<LeaderboardEntry> entries;
    private final String               currentUserId;

    public LeaderboardAdapter(Context context,
                              List<LeaderboardEntry> entries,
                              String currentUserId) {
        this.context       = context;
        this.entries       = new ArrayList<>(entries);
        this.currentUserId = currentUserId;
    }

    // ── Called when switching between Section / Strand tabs ───────────────────
    public void updateData(List<LeaderboardEntry> newEntries) {
        this.entries = new ArrayList<>(newEntries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context)
                .inflate(R.layout.item_leaderboard, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(entries.get(position));
    }

    @Override
    public int getItemCount() { return entries.size(); }

    // ── ViewHolder ────────────────────────────────────────────────────────────
    class ViewHolder extends RecyclerView.ViewHolder {

        private final CardView card;
        private final TextView txtRank;
        private final TextView txtAvatar;
        private final TextView txtName;
        private final TextView txtMeta;
        private final TextView txtScore;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            card      = itemView.findViewById(R.id.cardLeaderboardItem);
            txtRank   = itemView.findViewById(R.id.txtRank);
            txtAvatar = itemView.findViewById(R.id.txtAvatar);
            txtName   = itemView.findViewById(R.id.txtName);
            txtMeta   = itemView.findViewById(R.id.txtMeta);
            txtScore  = itemView.findViewById(R.id.txtScore);
        }

        void bind(LeaderboardEntry entry) {

            // Rank badge — medal emoji for top 3
            switch (entry.getRank()) {
                case 1: txtRank.setText("🥇"); break;
                case 2: txtRank.setText("🥈"); break;
                case 3: txtRank.setText("🥉"); break;
                default: txtRank.setText(String.valueOf(entry.getRank())); break;
            }

            txtAvatar.setText(entry.getInitials());
            txtName.setText(entry.getFullName());
            txtMeta.setText(entry.getArticlesRead() + " articles · "
                    + entry.getStreakDays() + "🔥 streak");
            txtScore.setText(entry.getAvgScore() + "%");

            // Highlight the logged-in student's row
            boolean isMe = entry.getId().equals(currentUserId);
            if (isMe) {
                card.setCardBackgroundColor(0xFFF3EAFD);
                txtName.setTypeface(txtName.getTypeface(), Typeface.BOLD);
            } else {
                card.setCardBackgroundColor(0xFFFFFFFF);
                txtName.setTypeface(Typeface.DEFAULT);
            }
            txtScore.setTextColor(0xFF7B2FBE);
        }
    }
}