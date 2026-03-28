package system.basa.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import system.basa.R;
import system.basa.managers.ArticleContextManager;
import system.basa.models.ChatMessage;

import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_USER = 0;
    private static final int VIEW_TYPE_AI   = 1;

    private final Context context;
    private final List<ChatMessage> messages;
    private final ArticleContextManager contextManager;

    public ChatAdapter(Context context, List<ChatMessage> messages,
                       ArticleContextManager contextManager) {
        this.context = context;
        this.messages = messages;
        this.contextManager = contextManager;
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).isUser() ? VIEW_TYPE_USER : VIEW_TYPE_AI;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(context);
        if (viewType == VIEW_TYPE_USER) {
            View view = inflater.inflate(R.layout.item_chat_user, parent, false);
            return new UserViewHolder(view);
        } else {
            View view = inflater.inflate(R.layout.item_chat_ai, parent, false);
            return new AiViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ChatMessage msg = messages.get(position);
        if (holder instanceof UserViewHolder) {
            ((UserViewHolder) holder).bind(msg);
        } else {
            ((AiViewHolder) holder).bind(msg, contextManager);
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    // ── User ViewHolder ───────────────────────────────────────��───────────
    static class UserViewHolder extends RecyclerView.ViewHolder {
        private final TextView txtMessage;

        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            txtMessage = itemView.findViewById(R.id.txtMessage);
        }

        void bind(ChatMessage msg) {
            txtMessage.setText(msg.getText());
        }
    }

    // ── AI ViewHolder (ENHANCED) ──────────────────────────────────────────
    static class AiViewHolder extends RecyclerView.ViewHolder {
        private final TextView txtMessage;
        private final LinearLayout excerptContainer;
        private final TextView txtExcerpt;

        AiViewHolder(@NonNull View itemView) {
            super(itemView);
            txtMessage = itemView.findViewById(R.id.txtMessage);
            excerptContainer = itemView.findViewById(R.id.excerptContainer);
            txtExcerpt = itemView.findViewById(R.id.txtExcerpt);
        }

        void bind(ChatMessage msg, ArticleContextManager contextManager) {
            txtMessage.setText(msg.getText());

            // Show excerpt if available
            if (msg.hasExcerpt() && excerptContainer != null) {
                excerptContainer.setVisibility(View.VISIBLE);
                txtExcerpt.setText("\"" + msg.getExcerptReference() + "\"");
            } else if (excerptContainer != null) {
                excerptContainer.setVisibility(View.GONE);
            }
        }
    }
}