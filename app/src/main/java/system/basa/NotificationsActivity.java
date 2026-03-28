package system.basa;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class NotificationsActivity extends AppCompatActivity {

    private static final String TAG = "NotificationsActivity";

    private ImageButton  btnBack;
    private TextView     txtMarkAllRead, txtEmpty;
    private RecyclerView rvNotifications;
    private View         progressBar;

    private NotifAdapter    adapter;
    private List<NotifItem> notifList = new ArrayList<>();

    private String accessToken = "";
    private String userId      = "";
    private String role        = "student"; // "student" or "teacher"

    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(0xFF7B2FBE);
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        setContentView(R.layout.activity_notifications);

        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        accessToken = prefs.getString("access_token", "");
        userId      = prefs.getString("user_id",      "");
        role        = prefs.getString("role",         "student");

        bindViews();
        setupRecyclerView();
        setClickListeners();
        fetchNotificationsFromSupabase();
    }

    // =========================================================================
    // View Binding
    // =========================================================================

    private void bindViews() {
        btnBack         = findViewById(R.id.btnBack);
        txtMarkAllRead  = findViewById(R.id.txtMarkAllRead);
        rvNotifications = findViewById(R.id.rvNotifications);
        txtEmpty        = findViewById(R.id.txtEmpty);
        progressBar     = findViewById(R.id.progressBar);
    }

    // =========================================================================
    // RecyclerView
    // =========================================================================

    private void setupRecyclerView() {
        rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NotifAdapter(notifList, this::markOneRead);
        rvNotifications.setAdapter(adapter);
    }

    // =========================================================================
    // Click Listeners
    // =========================================================================

    private void setClickListeners() {
        btnBack.setOnClickListener(v -> {
            finish();
            overridePendingTransition(
                    android.R.anim.fade_in,
                    android.R.anim.slide_out_right);
        });

        txtMarkAllRead.setOnClickListener(v -> markAllRead());
    }

    // =========================================================================
    // Supabase — Fetch Notifications
    // =========================================================================

    /**
     * Fetches notifications from Supabase based on role:
     *   - Students  → filter by student_id (their own notifications only)
     *   - Teachers  → fetch all notifications (school-wide view)
     */
    private void fetchNotificationsFromSupabase() {
        if (accessToken.isEmpty() || userId.isEmpty()) {
            showEmpty("No session found.");
            return;
        }

        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        rvNotifications.setVisibility(View.GONE);
        if (txtEmpty != null) txtEmpty.setVisibility(View.GONE);

        boolean isTeacher = role.equals("teacher");

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                String url = isTeacher
                        ? Config.SUPABASE_URL
                        + "/rest/v1/notifications"
                        + "?select=id,title,body,is_read,created_at"
                        + "&order=created_at.desc"
                        : Config.SUPABASE_URL
                        + "/rest/v1/notifications"
                        + "?student_id=eq." + userId
                        + "&select=id,title,body,is_read,created_at"
                        + "&order=created_at.desc";

                Request request = new Request.Builder()
                        .url(url)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response response = http.newCall(request).execute();
                String bodyStr = response.body() != null
                        ? response.body().string() : "[]";

                JSONArray arr = new JSONArray(bodyStr);
                List<NotifItem> fetched = new ArrayList<>();

                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    fetched.add(new NotifItem(
                            obj.optLong("id",           -1),
                            obj.optString("title",      ""),
                            obj.optString("body",       ""),
                            obj.optBoolean("is_read",   false),
                            obj.optString("created_at", "")
                    ));
                }

                runOnUiThread(() -> {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);

                    if (fetched.isEmpty()) {
                        showEmpty(isTeacher
                                ? "No notifications have been sent yet."
                                : "No notifications yet.");
                    } else {
                        notifList.clear();
                        notifList.addAll(fetched);
                        adapter.notifyDataSetChanged();
                        rvNotifications.setVisibility(View.VISIBLE);
                        if (txtEmpty != null) txtEmpty.setVisibility(View.GONE);
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Fetch error: " + e.getMessage());
                runOnUiThread(() -> {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    showEmpty("Failed to load notifications.");
                });
            }
        }).start();
    }

    // =========================================================================
    // Supabase — Mark One as Read
    // =========================================================================

    /**
     * Marks a single notification as read in UI and Supabase.
     *   - Teachers: filter by id only
     *   - Students: filter by id + student_id (RLS safety)
     */
    private void markOneRead(int position) {
        if (position < 0 || position >= notifList.size()) return;

        NotifItem item = notifList.get(position);
        if (item.isRead) return;

        item.isRead = true;
        adapter.notifyItemChanged(position);

        boolean isTeacher = role.equals("teacher");

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("is_read", true);

                String url = isTeacher
                        ? Config.SUPABASE_URL
                        + "/rest/v1/notifications?id=eq." + item.id
                        : Config.SUPABASE_URL
                        + "/rest/v1/notifications?id=eq." + item.id
                        + "&student_id=eq." + userId;

                Request request = new Request.Builder()
                        .url(url)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .patch(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response response = http.newCall(request).execute();
                if (!response.isSuccessful())
                    Log.e(TAG, "Mark read failed: " + response.code());

            } catch (Exception e) {
                Log.e(TAG, "Mark read error: " + e.getMessage());
            }
        }).start();
    }

    // =========================================================================
    // Supabase — Mark All as Read
    // =========================================================================

    /**
     * Marks all unread notifications as read in UI and Supabase.
     *   - Teachers: updates all unread notifications school-wide
     *   - Students: updates only their own unread notifications
     */
    private void markAllRead() {
        boolean anyUnread = false;
        for (NotifItem item : notifList) {
            if (!item.isRead) {
                item.isRead = true;
                anyUnread   = true;
            }
        }

        if (!anyUnread) {
            showToast("All notifications are already read.");
            return;
        }

        adapter.notifyDataSetChanged();
        showToast("All notifications marked as read.");

        boolean isTeacher = role.equals("teacher");

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("is_read", true);

                String url = isTeacher
                        ? Config.SUPABASE_URL
                        + "/rest/v1/notifications?is_read=eq.false"
                        : Config.SUPABASE_URL
                        + "/rest/v1/notifications"
                        + "?student_id=eq." + userId
                        + "&is_read=eq.false";

                Request request = new Request.Builder()
                        .url(url)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .patch(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response response = http.newCall(request).execute();
                if (!response.isSuccessful())
                    Log.e(TAG, "Mark all read failed: " + response.code());

            } catch (Exception e) {
                Log.e(TAG, "Mark all read error: " + e.getMessage());
            }
        }).start();
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private void showEmpty(String message) {
        rvNotifications.setVisibility(View.GONE);
        if (txtEmpty != null) {
            txtEmpty.setText(message);
            txtEmpty.setVisibility(View.VISIBLE);
        }
    }

    private void showToast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    // =========================================================================
    // Data Model
    // =========================================================================

    static class NotifItem {
        long    id;
        String  title;
        String  body;
        boolean isRead;
        String  createdAt;

        NotifItem(long id, String title, String body,
                  boolean isRead, String createdAt) {
            this.id        = id;
            this.title     = title;
            this.body      = body;
            this.isRead    = isRead;
            this.createdAt = createdAt;
        }
    }

    // =========================================================================
    // RecyclerView Adapter
    // =========================================================================

    static class NotifAdapter
            extends RecyclerView.Adapter<NotifAdapter.ViewHolder> {

        interface OnTapListener { void onTap(int position); }

        private final List<NotifItem> items;
        private final OnTapListener   listener;

        NotifAdapter(List<NotifItem> items, OnTapListener listener) {
            this.items    = items;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_notification, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder h, int position) {
            NotifItem item = items.get(position);
            h.bind(item);
            h.itemView.setOnClickListener(v -> {
                if (listener != null) listener.onTap(h.getAdapterPosition());
            });
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class ViewHolder extends RecyclerView.ViewHolder {
            CardView card;
            TextView txtTitle, txtBody, txtTime;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                card     = itemView.findViewById(R.id.cardNotif);
                txtTitle = itemView.findViewById(R.id.txtNotifTitle);
                txtBody  = itemView.findViewById(R.id.txtNotifBody);
                txtTime  = itemView.findViewById(R.id.txtNotifTime);
            }

            void bind(NotifItem item) {
                txtTitle.setText(item.title);
                txtBody.setText(item.body);
                txtTime.setText(formatTime(item.createdAt));
                card.setCardBackgroundColor(
                        android.graphics.Color.parseColor(
                                item.isRead ? "#FFFFFF" : "#F3EAFD"));
            }

            private String formatTime(String iso) {
                if (iso == null || iso.isEmpty()) return "";
                try {
                    String   datePart   = iso.substring(0, 10);
                    String[] parts      = datePart.split("-");
                    int      month      = Integer.parseInt(parts[1]);
                    int      day        = Integer.parseInt(parts[2]);
                    String[] monthNames = {"", "Jan", "Feb", "Mar", "Apr", "May",
                            "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
                    return monthNames[month] + " " + day;
                } catch (Exception e) {
                    return "";
                }
            }
        }
    }
}