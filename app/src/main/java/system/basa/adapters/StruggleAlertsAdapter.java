// app/src/main/java/system/basa/adapters/StruggleAlertsAdapter.java
package system.basa.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;
import system.basa.R;
import system.basa.models.StruggleAlert;
import java.util.List;

public class StruggleAlertsAdapter extends RecyclerView.Adapter<StruggleAlertsAdapter.ViewHolder> {

    private List<StruggleAlert> alerts;
    private OnAlertClickListener listener;

    public interface OnAlertClickListener {
        void onAlertClick(StruggleAlert alert);
        void onDismissClick(StruggleAlert alert);
    }

    public StruggleAlertsAdapter(List<StruggleAlert> alerts, OnAlertClickListener listener) {
        this.alerts = alerts;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.card_struggle_alert, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        StruggleAlert alert = alerts.get(position);
        holder.bind(alert);
    }

    @Override
    public int getItemCount() {
        return alerts != null ? alerts.size() : 0;
    }

    public void updateAlerts(List<StruggleAlert> newAlerts) {
        this.alerts = newAlerts;
        notifyDataSetChanged();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        CardView cardAlert;
        TextView txtSeverity, txtStudentName, txtMessage, txtScore;
        LinearLayout btnViewDetails;

        ViewHolder(View itemView) {
            super(itemView);
            cardAlert = itemView.findViewById(R.id.cardAlert);
            txtSeverity = itemView.findViewById(R.id.txtSeverity);
            txtStudentName = itemView.findViewById(R.id.txtStudentName);
            txtMessage = itemView.findViewById(R.id.txtMessage);
            txtScore = itemView.findViewById(R.id.txtScore);
            btnViewDetails = itemView.findViewById(R.id.btnViewDetails);
        }

        void bind(StruggleAlert alert) {
            // Severity badge
            txtSeverity.setText(alert.getSeverityIcon() + " " + alert.severity.toUpperCase());
            txtSeverity.setTextColor(android.graphics.Color.parseColor(alert.getSeverityColor()));

            // Student name
            txtStudentName.setText(alert.studentName);

            // Alert message
            txtMessage.setText(alert.message);

            // Last score
            txtScore.setText("Last: " + alert.lastScore + "%");

            // Click listeners
            btnViewDetails.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onAlertClick(alert);
                }
            });

            cardAlert.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onAlertClick(alert);
                }
            });
        }
    }
}