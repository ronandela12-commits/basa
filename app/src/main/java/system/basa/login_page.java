package system.basa;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.Patterns;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class login_page extends AppCompatActivity {

    // ─── Password visibility state ────────────────────────────────────────────
    private boolean passwordVisible = false;

    // ─── Form fields ──────────────────────────────────────────────────────────
    private EditText etEmail, etPassword;

    // =========================================================================
    // Lifecycle
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // ── Auto-login: skip login if session already exists ──────────────────
        android.content.SharedPreferences prefs =
                getSharedPreferences("basa_session", MODE_PRIVATE);
        String accessToken = prefs.getString("access_token", "");
        String role        = prefs.getString("role", "");

        if (!accessToken.isEmpty() && !role.isEmpty()) {
            startActivity(new Intent(this,
                    role.equals("teacher")
                            ? TeacherDashboardActivity.class
                            : home_page.class));
            finish();
            return;
        }

        // ── No session — load login UI normally ───────────────────────────────

        // Purple status bar with white icons
        getWindow().setStatusBarColor(0xFF7B2FBE);
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        setContentView(R.layout.login_page);

        // Adjust scroll view padding when keyboard appears
        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.scrollView), (v, insets) -> {
                    int imeHeight = insets.getInsets(
                            WindowInsetsCompat.Type.ime()).bottom;
                    int navHeight = insets.getInsets(
                            WindowInsetsCompat.Type.navigationBars()).bottom;
                    v.setPadding(0, 0, 0, Math.max(imeHeight, navHeight));
                    return insets;
                });

        bindViews();
    }

    // =========================================================================
    // View Binding
    private void bindViews() {
        etEmail    = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);

        ImageButton    btnTogglePassword = findViewById(R.id.btnTogglePassword);
        MaterialButton btnLogin          = findViewById(R.id.btnLogin);
        TextView       txtForgotPassword = findViewById(R.id.txtForgotPassword);
        TextView       txtSignUpLink     = findViewById(R.id.txtSignUpLink);

        // ── Password eye toggle ───────────────────────────────────────────────
        btnTogglePassword.setOnClickListener(v -> {
            passwordVisible = !passwordVisible;
            etPassword.setInputType(passwordVisible
                    ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            btnTogglePassword.setImageResource(passwordVisible
                    ? R.drawable.baseline_visibility_off_24
                    : R.drawable.baseline_remove_red_eye_24);
            etPassword.setSelection(etPassword.getText().length());
        });

        // ── Forgot password ───────────────────────────────────────────────────
        txtForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());

        // ── Sign Up link — highlight "Sign Up" in purple ──────────────────────
        String full  = "Sign Up";
        SpannableString ss = new SpannableString(full);
        int start = full.indexOf("Sign Up");
        ss.setSpan(new ForegroundColorSpan(
                        ContextCompat.getColor(this, R.color.purple_primary)),
                start, full.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        txtSignUpLink.setText(ss);
        txtSignUpLink.setOnClickListener(v ->
                startActivity(new Intent(this, sign_up.class)));

        // ── Login button ──────────────────────────────────────────────────────
        btnLogin.setOnClickListener(v -> {
            if (validateForm()) attemptLogin();
        });
    }

    // =========================================================================
    // Forgot Password
    private void showForgotPasswordDialog() {
        EditText etResetEmail = new EditText(this);
        etResetEmail.setHint("Enter your email address");
        etResetEmail.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        int dp = (int) getResources().getDisplayMetrics().density;
        etResetEmail.setPadding(24 * dp, 16 * dp, 24 * dp, 8 * dp);

        new AlertDialog.Builder(this)
                .setTitle("Reset Password")
                .setMessage("We'll send a password reset link to your email.")
                .setView(etResetEmail)
                .setPositiveButton("Send Reset Link", (dialog, which) -> {
                    String email = etResetEmail.getText().toString().trim();
                    if (TextUtils.isEmpty(email) ||
                            !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                        showToast("Please enter a valid email address.");
                        return;
                    }
                    sendPasswordResetEmail(email);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void sendPasswordResetEmail(String email) {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("email", email);

                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL + "/auth/v1/recover")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                http.newCall(request).execute();

                // Always show success to avoid leaking whether email exists
                runOnUiThread(() ->
                        new AlertDialog.Builder(this)
                                .setTitle("Email Sent ✅")
                                .setMessage("If an account exists for " + email
                                        + ", a password reset link has been sent. "
                                        + "Please check your inbox.")
                                .setPositiveButton("OK", null)
                                .show());

            } catch (Exception e) {
                runOnUiThread(() ->
                        showToast("Error sending reset email: " + e.getMessage()));
            }
        }).start();
    }

    // =========================================================================
    // Form Validation
    private boolean validateForm() {
        String email    = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Email is required");
            etEmail.requestFocus(); return false;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Enter a valid email address");
            etEmail.requestFocus(); return false;
        }
        if (TextUtils.isEmpty(password)) {
            etPassword.setError("Password is required");
            etPassword.requestFocus(); return false;
        }
        if (password.length() < 8) {
            etPassword.setError("Password must be at least 8 characters");
            etPassword.requestFocus(); return false;
        }
        return true;
    }

    // =========================================================================
    // Login Logic
    private void attemptLogin() {
        String email    = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        findViewById(R.id.btnLogin).setEnabled(false);

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                JSONObject body = new JSONObject();
                body.put("email", email);
                body.put("password", password);

                // ── Step 1: Authenticate with Supabase ────────────────────────
                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/auth/v1/token?grant_type=password")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response response = http.newCall(request).execute();
                String responseStr = response.body().string();
                JSONObject json = new JSONObject(responseStr);

                // Handle auth failure
                if (!response.isSuccessful()) {
                    String msg = json.optString("error_description", "Login failed.");

                    // Special case: email not yet confirmed
                    if (msg.toLowerCase().contains("email not confirmed")) {
                        runOnUiThread(() -> {
                            findViewById(R.id.btnLogin).setEnabled(true);
                            new AlertDialog.Builder(this)
                                    .setTitle("Email Not Confirmed")
                                    .setMessage("Please check your email and click "
                                            + "the confirmation link before logging in.")
                                    .setPositiveButton("Resend Email", (d, w) ->
                                            sendPasswordResetEmail(email))
                                    .setNegativeButton("OK", null)
                                    .show();
                        });
                    } else {
                        runOnUiThread(() -> {
                            findViewById(R.id.btnLogin).setEnabled(true);
                            etPassword.setError(msg);
                        });
                    }
                    return;
                }

                // ── Step 2: Extract tokens and user ID ────────────────────────
                String accessToken = json.getString("access_token");
                String userId      = json.getJSONObject("user").getString("id");

                // Save session to SharedPreferences for use across the app
                getSharedPreferences("basa_session", MODE_PRIVATE).edit()
                        .putString("access_token", accessToken)
                        .putString("user_id", userId)
                        .apply();

                // ── Step 3: Check students table ──────────────────────────────
                Request checkStudent = new Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/students?id=eq."
                                + userId + "&select=is_approved")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response studentResponse = http.newCall(checkStudent).execute();
                org.json.JSONArray students =
                        new org.json.JSONArray(studentResponse.body().string());

                if (students.length() > 0) {
                    getSharedPreferences("basa_session", MODE_PRIVATE).edit()
                            .putString("role", "student")
                            .apply();
                    // ← Call pretest check instead of going directly to home
                    checkPretestThenNavigate(userId, accessToken);
                    return;
                }



                // ── Step 4: Check teachers table ──────────────────────────────
                Request checkTeacher = new Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/teachers?id=eq."
                                + userId + "&select=is_approved")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response teacherResponse = http.newCall(checkTeacher).execute();
                org.json.JSONArray teachers =
                        new org.json.JSONArray(teacherResponse.body().string());

                if (teachers.length() > 0) {
                    boolean isApproved = teachers.getJSONObject(0)
                            .getBoolean("is_approved");

                    // Teacher not yet approved by admin
                    if (!isApproved) {
                        runOnUiThread(() -> {
                            findViewById(R.id.btnLogin).setEnabled(true);
                            new AlertDialog.Builder(this)
                                    .setTitle("Pending Approval")
                                    .setMessage("Your teacher account is still being "
                                            + "reviewed by the administrator.")
                                    .setPositiveButton("OK", null)
                                    .show();
                        });
                        return;
                    }

                    // Approved teacher — save role and go to dashboard
                    getSharedPreferences("basa_session", MODE_PRIVATE).edit()
                            .putString("role", "teacher")
                            .apply();
                    runOnUiThread(() -> {
                        startActivity(new Intent(
                                this, TeacherDashboardActivity.class));
                        finish();
                    });
                    return;
                }

                // ── Step 5: Not found in either table ─────────────────────────
                runOnUiThread(() -> {
                    findViewById(R.id.btnLogin).setEnabled(true);
                    showToast("Account not found. Please register first.");
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    findViewById(R.id.btnLogin).setEnabled(true);
                    showToast("Login error: " + e.getMessage());
                });
            }
        }).start();
    }

    // =========================================================================
    // Utility
    private void showToast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    // Replace your existing "go to home_page" navigation with:
    private void checkPretestThenNavigate(String userId, String accessToken) {
        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?id=eq." + userId
                                + "&select=has_taken_pretest")
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response response = http.newCall(request).execute();
                JSONArray arr = new JSONArray(
                        response.body() != null
                                ? response.body().string() : "[]");

                boolean hasTakenPretest = arr.length() > 0
                        && arr.getJSONObject(0)
                        .optBoolean("has_taken_pretest", false);

                runOnUiThread(() -> {
                    Intent intent = hasTakenPretest
                            ? new Intent(this, home_page.class)
                            : new Intent(this, DiagnosticTestActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    overridePendingTransition(
                            android.R.anim.fade_in, android.R.anim.fade_out);
                    finish();
                });

            } catch (Exception e) {
                // Default to home on error
                runOnUiThread(() -> {
                    startActivity(new Intent(this, home_page.class));
                    finish();
                });
            }
        }).start();
    }
}