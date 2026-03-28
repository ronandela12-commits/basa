package system.basa;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.button.MaterialButton;

import org.json.JSONObject;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class SettingsActivity extends AppCompatActivity {

    private ImageButton    btnBack;
    private Switch         switchNotifications, switchNewArticles;
    private LinearLayout   rowChangePassword, rowEditProfile, rowPrivacy;
    private MaterialButton btnLogout;
    private TextView       txtVersion;

    private SharedPreferences prefs;
    private SharedPreferences session;

    private static final String PREFS_NAME         = "basa_settings";
    private static final String KEY_NOTIF_PUSH      = "notif_push";
    private static final String KEY_NOTIF_ARTICLES  = "notif_articles";
    private static final String PRIVACY_URL         =
            "https://yourwebsite.com/privacy"; // TODO: replace with real URL

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(0xFF7B2FBE);
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        setContentView(R.layout.activity_settings);

        prefs   = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        session = getSharedPreferences("basa_session", MODE_PRIVATE);

        initViews();
        loadSettings();
        setClickListeners();
    }

    private void initViews() {
        btnBack             = findViewById(R.id.btnBack);
        switchNotifications = findViewById(R.id.switchNotifications);
        switchNewArticles   = findViewById(R.id.switchNewArticles);
        rowChangePassword   = findViewById(R.id.rowChangePassword);
        rowEditProfile      = findViewById(R.id.rowEditProfile);
        rowPrivacy          = findViewById(R.id.rowPrivacy);
        btnLogout           = findViewById(R.id.btnLogout);
        txtVersion          = findViewById(R.id.txtVersion);

        try {
            String versionName = getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionName;
            txtVersion.setText("Version " + versionName);
        } catch (Exception ignored) {
            txtVersion.setText("Version —");
        }
    }

    private void loadSettings() {
        switchNotifications.setChecked(prefs.getBoolean(KEY_NOTIF_PUSH, true));
        switchNewArticles.setChecked(prefs.getBoolean(KEY_NOTIF_ARTICLES, true));
    }

    private void setClickListeners() {

        // Back
        btnBack.setOnClickListener(v -> {
            finish();
            overridePendingTransition(android.R.anim.fade_in,
                    android.R.anim.slide_out_right);
        });

        // Push notifications toggle
        switchNotifications.setOnCheckedChangeListener((btn, checked) -> {
            prefs.edit().putBoolean(KEY_NOTIF_PUSH, checked).apply();
            showToast(checked
                    ? "Push notifications enabled"
                    : "Push notifications disabled");
        });

        // New articles toggle
        switchNewArticles.setOnCheckedChangeListener((btn, checked) -> {
            prefs.edit().putBoolean(KEY_NOTIF_ARTICLES, checked).apply();
            showToast(checked
                    ? "New article alerts enabled"
                    : "New article alerts disabled");
        });

        // ── Change password ───────────────────────────────────────────────────
        rowChangePassword.setOnClickListener(v -> showChangePasswordDialog());

        // Edit profile
        rowEditProfile.setOnClickListener(v ->
                startActivity(new Intent(this, EditProfileActivity.class)));

        // Privacy policy
        rowPrivacy.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse(PRIVACY_URL)));
            } catch (Exception e) {
                showToast("Could not open privacy policy.");
            }
        });

        // Logout
        btnLogout.setOnClickListener(v -> showLogoutConfirmDialog());
    }

    // ─── Change Password Dialog ───────────────────────────────────────────────
    private void showChangePasswordDialog() {
        int dp = (int) getResources().getDisplayMetrics().density;

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(24 * dp, 16 * dp, 24 * dp, 8 * dp);

        TextView lblNew = new TextView(this);
        lblNew.setText("New Password");
        lblNew.setTextSize(12f);
        lblNew.setPadding(0, 0, 0, 4 * dp);
        layout.addView(lblNew);

        EditText etNewPassword = new EditText(this);
        etNewPassword.setHint("At least 8 characters");
        etNewPassword.setInputType(InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etNewPassword.setPadding(0, 8 * dp, 0, 8 * dp);
        layout.addView(etNewPassword);

        TextView lblConfirm = new TextView(this);
        lblConfirm.setText("Confirm New Password");
        lblConfirm.setTextSize(12f);
        lblConfirm.setPadding(0, 12 * dp, 0, 4 * dp);
        layout.addView(lblConfirm);

        EditText etConfirmPassword = new EditText(this);
        etConfirmPassword.setHint("Re-enter new password");
        etConfirmPassword.setInputType(InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etConfirmPassword.setPadding(0, 8 * dp, 0, 8 * dp);
        layout.addView(etConfirmPassword);

        new AlertDialog.Builder(this)
                .setTitle("Change Password")
                .setView(layout)
                .setPositiveButton("Update Password", (dialog, which) -> {
                    String newPass     = etNewPassword.getText().toString();
                    String confirmPass = etConfirmPassword.getText().toString();

                    if (TextUtils.isEmpty(newPass) || newPass.length() < 8) {
                        showToast("Password must be at least 8 characters.");
                        return;
                    }
                    if (!newPass.equals(confirmPass)) {
                        showToast("Passwords do not match.");
                        return;
                    }
                    updatePassword(newPass);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updatePassword(String newPassword) {
        String accessToken = session.getString("access_token", null);

        if (accessToken == null) {
            showToast("Session expired. Please log in again.");
            performLogout();
            return;
        }

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("password", newPassword);

                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL + "/auth/v1/user")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type", "application/json")
                        .put(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response response = http.newCall(request).execute();

                if (response.isSuccessful()) {
                    runOnUiThread(() ->
                            new AlertDialog.Builder(this)
                                    .setTitle("Password Updated ✅")
                                    .setMessage("Your password has been changed successfully.")
                                    .setPositiveButton("OK", null)
                                    .show());
                } else {
                    String responseStr = response.body().string();
                    JSONObject json = new JSONObject(responseStr);
                    String msg = json.optString("message", "Failed to update password.");
                    runOnUiThread(() -> showToast(msg));
                }

            } catch (Exception e) {
                runOnUiThread(() ->
                        showToast("Error updating password: " + e.getMessage()));
            }
        }).start();
    }

    // ─── Logout ───────────────────────────────────────────────────────────────
    private void showLogoutConfirmDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Log Out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Log Out", (d, w) -> performLogout())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performLogout() {
        prefs.edit().clear().apply();
        session.edit().clear().apply();

        Intent intent = new Intent(this, login_page.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in,
                android.R.anim.fade_out);
        finish();
    }

    private void showToast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}