package system.basa;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ListPopupWindow;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.button.MaterialButton;
import android.graphics.drawable.GradientDrawable;

import org.json.JSONArray;
import org.json.JSONObject;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class EditProfileActivity extends AppCompatActivity {

    private static final String TAG = "EditProfileActivity";

    private ImageButton    btnBack;
    private TextView       editAvatar;
    private EditText       etFirstName, etLastName, etEmail, etSection;
    private Spinner        spinnerGrade, spinnerStrand;
    private MaterialButton btnSaveProfile;
    private ProgressBar    progressBar;

    // Teacher-only fields — may be null if not in layout
    private View    lblDepartment;
    private Spinner spinnerDepartment;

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

        setContentView(R.layout.activity_edit_profile);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.scrollView), (v, insets) -> {
                    int imeHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
                    int navHeight = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
                    v.setPadding(0, 0, 0, Math.max(imeHeight, navHeight) + 80);
                    return insets;
                });

        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        accessToken = prefs.getString("access_token", "");
        userId      = prefs.getString("user_id",      "");
        role        = prefs.getString("role",         "student");

        initViews();
        populateSpinners();
        adjustLayoutForRole();
        loadCurrentProfile();
        setClickListeners();
    }

    // =========================================================================
    // View Binding
    // =========================================================================

    private void initViews() {
        btnBack           = findViewById(R.id.btnBack);
        editAvatar        = findViewById(R.id.editAvatar);
        etFirstName       = findViewById(R.id.etFirstName);
        etLastName        = findViewById(R.id.etLastName);
        etEmail           = findViewById(R.id.etEmail);
        etSection         = findViewById(R.id.etSection);
        spinnerGrade      = findViewById(R.id.spinnerGrade);
        spinnerStrand     = findViewById(R.id.spinnerStrand);
        btnSaveProfile    = findViewById(R.id.btnSaveProfile);
        progressBar       = findViewById(R.id.progressBar);
        lblDepartment     = findViewById(R.id.lblDepartment);
        spinnerDepartment = findViewById(R.id.spinnerDepartment);
    }

    // =========================================================================
    // Role-based layout
    // =========================================================================

    /**
     * Hides student-only fields (grade, strand, section) for teachers.
     * Hides teacher-only fields (department) for students.
     */
    private void adjustLayoutForRole() {
        boolean isTeacher = role.equals("teacher");

        View lblGrade   = findViewById(R.id.lblGrade);
        View lblStrand  = findViewById(R.id.lblStrand);
        View lblSection = findViewById(R.id.lblSection);

        int studentVis = isTeacher ? View.GONE : View.VISIBLE;
        int teacherVis = isTeacher ? View.VISIBLE : View.GONE;

        if (lblGrade      != null) lblGrade.setVisibility(studentVis);
        if (spinnerGrade  != null) spinnerGrade.setVisibility(studentVis);
        if (lblStrand     != null) lblStrand.setVisibility(studentVis);
        if (spinnerStrand != null) spinnerStrand.setVisibility(studentVis);
        if (lblSection    != null) lblSection.setVisibility(studentVis);
        if (etSection     != null) etSection.setVisibility(studentVis);

        if (lblDepartment     != null) lblDepartment.setVisibility(teacherVis);
        if (spinnerDepartment != null) spinnerDepartment.setVisibility(teacherVis);
    }

    // =========================================================================
    // Spinners
    // =========================================================================

    private void populateSpinners() {
        setSpinner(spinnerGrade,
                new String[]{"Select Grade", "Grade 11", "Grade 12"});

        setSpinner(spinnerStrand,
                new String[]{"Select Strand", "STEM", "ABM", "HUMSS",
                        "GAS", "TVL", "Sports", "Arts & Design"});

        if (spinnerDepartment != null) {
            setSpinner(spinnerDepartment, new String[]{
                    "Select Department",
                    "Filipino", "English", "Mathematics", "Science",
                    "Araling Panlipunan", "MAPEH", "TLE / TVL",
                    "Values Education", "Computer / ICT",
                    "ABM", "HUMSS", "STEM", "GAS"
            });
        }
    }

    private void setSpinner(Spinner spinner, String[] items) {
        if (spinner == null || items == null || items.length == 0) return;

        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, items) {

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView tv = view.findViewById(android.R.id.text1);
                tv.setGravity(Gravity.CENTER_VERTICAL);
                tv.setTextSize(13f);
                tv.setPadding(10, 0, 10, 0);
                tv.setTextColor(position == 0
                        ? Color.parseColor("#AAAAAA")
                        : Color.parseColor("#7B2FBE"));
                view.setBackgroundColor(Color.TRANSPARENT);
                return view;
            }

            @Override
            public View getDropDownView(int position, View convertView,
                                        ViewGroup parent) {
                TextView tv = new TextView(getContext());
                tv.setText(getItem(position));
                tv.setGravity(Gravity.CENTER_VERTICAL);
                tv.setTextSize(13f);
                tv.setPadding(40, 0, 40, 0);

                if (position == 0) {
                    tv.setHeight(1);
                    tv.setTextColor(Color.TRANSPARENT);
                    tv.setBackgroundColor(Color.WHITE);
                } else {
                    tv.setHeight(130);
                    tv.setTextColor(Color.parseColor("#212121"));
                    boolean isEven = position % 2 == 0;

                    if (position < getCount() - 1) {
                        android.widget.LinearLayout row =
                                new android.widget.LinearLayout(getContext());
                        row.setOrientation(android.widget.LinearLayout.VERTICAL);
                        row.setBackgroundColor(isEven
                                ? Color.parseColor("#F9F5FF") : Color.WHITE);
                        tv.setBackgroundColor(Color.TRANSPARENT);
                        row.addView(tv);

                        View divider = new View(getContext());
                        divider.setLayoutParams(
                                new android.widget.LinearLayout.LayoutParams(
                                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1));
                        divider.setBackgroundColor(Color.parseColor("#E9D8FD"));
                        row.addView(divider);
                        return row;
                    } else {
                        tv.setBackgroundColor(isEven
                                ? Color.parseColor("#F9F5FF") : Color.WHITE);
                    }
                }
                return tv;
            }
        };

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);

        spinner.post(() -> {
            try {
                java.lang.reflect.Field popupField =
                        Spinner.class.getDeclaredField("mPopup");
                popupField.setAccessible(true);
                Object popupObj = popupField.get(spinner);
                if (popupObj instanceof ListPopupWindow) {
                    ListPopupWindow popup = (ListPopupWindow) popupObj;
                    GradientDrawable bg = new GradientDrawable();
                    bg.setColor(Color.WHITE);
                    bg.setCornerRadius(20f);
                    bg.setStroke(3, Color.parseColor("#7B2FBE"));
                    popup.setBackgroundDrawable(bg);
                }
            } catch (Exception ignored) {}
        });
    }

    // =========================================================================
    // Load Profile from Supabase
    // =========================================================================

    /**
     * Queries either students or teachers table depending on role.
     * Populates all relevant form fields after fetch.
     */
    private void loadCurrentProfile() {
        if (accessToken.isEmpty() || userId.isEmpty()) {
            Log.w(TAG, "No session — skipping profile load");
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnSaveProfile.setEnabled(false);

        new Thread(() -> {
            try {
                OkHttpClient http      = new OkHttpClient();
                boolean      isTeacher = role.equals("teacher");
                String       table     = isTeacher ? "teachers" : "students";
                String       fields    = isTeacher
                        ? "first_name,last_name,email,department"
                        : "first_name,last_name,email,grade,strand,section";

                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/" + table + "?id=eq." + userId
                                + "&select=" + fields)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response response = http.newCall(request).execute();
                String bodyStr = response.body() != null
                        ? response.body().string() : "[]";

                Log.d(TAG, "Load (" + table + "): " + bodyStr);

                JSONArray arr = new JSONArray(bodyStr);
                if (arr.length() == 0) {
                    runOnUiThread(() -> {
                        progressBar.setVisibility(View.GONE);
                        btnSaveProfile.setEnabled(true);
                        showToast("Could not load profile.");
                    });
                    return;
                }

                JSONObject p         = arr.getJSONObject(0);
                String firstName     = p.optString("first_name",  "");
                String lastName      = p.optString("last_name",   "");
                String email         = p.optString("email",       "");
                String grade         = p.optString("grade",       "");
                String strand        = p.optString("strand",      "");
                String section       = p.optString("section",     "");
                String department    = p.optString("department",  "");

                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSaveProfile.setEnabled(true);

                    etFirstName.setText(firstName);
                    etLastName.setText(lastName);
                    etEmail.setText(email);
                    updateAvatarInitials(firstName, lastName);

                    if (isTeacher) {
                        if (spinnerDepartment != null) {
                            for (int i = 0; i < spinnerDepartment.getCount(); i++) {
                                if (spinnerDepartment.getItemAtPosition(i)
                                        .toString().equalsIgnoreCase(department)) {
                                    spinnerDepartment.setSelection(i);
                                    break;
                                }
                            }
                        }
                    } else {
                        if (etSection != null) etSection.setText(section);

                        for (int i = 0; i < spinnerGrade.getCount(); i++) {
                            if (spinnerGrade.getItemAtPosition(i)
                                    .toString().contains(grade)) {
                                spinnerGrade.setSelection(i);
                                break;
                            }
                        }
                        for (int i = 0; i < spinnerStrand.getCount(); i++) {
                            if (spinnerStrand.getItemAtPosition(i)
                                    .toString().equalsIgnoreCase(strand)) {
                                spinnerStrand.setSelection(i);
                                break;
                            }
                        }
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Load error: " + e.getMessage());
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSaveProfile.setEnabled(true);
                    showToast("Failed to load profile.");
                });
            }
        }).start();
    }

    // =========================================================================
    // Avatar Initials
    // =========================================================================

    private void updateAvatarInitials(String firstName, String lastName) {
        String initials = "";
        if (!TextUtils.isEmpty(firstName)) initials += firstName.charAt(0);
        if (!TextUtils.isEmpty(lastName))  initials += lastName.charAt(0);
        editAvatar.setText(initials.toUpperCase());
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

        etFirstName.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {
                updateAvatarInitials(s.toString().trim(),
                        etLastName.getText().toString().trim());
            }
            public void afterTextChanged(android.text.Editable s) {}
        });

        etLastName.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {
                updateAvatarInitials(etFirstName.getText().toString().trim(),
                        s.toString().trim());
            }
            public void afterTextChanged(android.text.Editable s) {}
        });

        editAvatar.setOnClickListener(v ->
                showToast("Photo change coming soon."));

        btnSaveProfile.setOnClickListener(v -> {
            if (validateForm()) saveProfile();
        });
    }

    // =========================================================================
    // Validation
    // =========================================================================

    private boolean validateForm() {
        String firstName = etFirstName.getText().toString().trim();
        String lastName  = etLastName.getText().toString().trim();

        if (TextUtils.isEmpty(firstName)) {
            etFirstName.setError("First name is required");
            etFirstName.requestFocus();
            return false;
        }
        if (TextUtils.isEmpty(lastName)) {
            etLastName.setError("Last name is required");
            etLastName.requestFocus();
            return false;
        }

        if (role.equals("teacher")) {
            if (spinnerDepartment != null
                    && spinnerDepartment.getSelectedItemPosition() == 0) {
                showToast("Please select your department");
                return false;
            }
        } else {
            if (spinnerGrade.getSelectedItemPosition() == 0) {
                showToast("Please select your grade");
                return false;
            }
            if (spinnerStrand.getSelectedItemPosition() == 0) {
                showToast("Please select your strand");
                return false;
            }
            if (etSection != null
                    && TextUtils.isEmpty(etSection.getText().toString().trim())) {
                etSection.setError("Section is required");
                etSection.requestFocus();
                return false;
            }
        }
        return true;
    }

    // =========================================================================
    // Save Profile to Supabase
    // =========================================================================

    /**
     * PATCHes either students or teachers table depending on role.
     * After success, caches first/last name in SharedPreferences so the
     * home_page and TeacherDashboardActivity update their greeting + avatar
     * immediately on back navigation without an extra network call.
     */
    private void saveProfile() {
        String firstName = etFirstName.getText().toString().trim();
        String lastName  = etLastName.getText().toString().trim();

        progressBar.setVisibility(View.VISIBLE);
        btnSaveProfile.setEnabled(false);

        new Thread(() -> {
            try {
                OkHttpClient http      = new OkHttpClient();
                boolean      isTeacher = role.equals("teacher");
                String       table     = isTeacher ? "teachers" : "students";

                JSONObject body = new JSONObject();
                body.put("first_name", firstName);
                body.put("last_name",  lastName);

                if (isTeacher) {
                    if (spinnerDepartment != null
                            && spinnerDepartment.getSelectedItemPosition() > 0) {
                        body.put("department",
                                spinnerDepartment.getSelectedItem().toString());
                    }
                } else {
                    String gradeRaw = spinnerGrade.getSelectedItem().toString();
                    body.put("grade",   gradeRaw.replace("Grade ", "").trim());
                    body.put("strand",  spinnerStrand.getSelectedItem().toString());
                    if (etSection != null)
                        body.put("section", etSection.getText().toString().trim());
                }

                Request request = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/" + table + "?id=eq." + userId)
                        .addHeader("apikey",        Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .patch(RequestBody.create(
                                body.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response response = http.newCall(request).execute();

                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSaveProfile.setEnabled(true);

                    if (response.isSuccessful()) {
                        // Cache name so home_page / TeacherDashboard updates
                        // greeting + avatar immediately on back navigation
                        getSharedPreferences("basa_session", MODE_PRIVATE)
                                .edit()
                                .putString("first_name", firstName)
                                .putString("last_name",  lastName)
                                .apply();

                        showToast("Profile updated!");
                        finish();
                        overridePendingTransition(
                                android.R.anim.fade_in,
                                android.R.anim.slide_out_right);
                    } else {
                        Log.e(TAG, "Save failed: " + response.code());
                        showToast("Failed to save. Please try again.");
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Save error: " + e.getMessage());
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSaveProfile.setEnabled(true);
                    showToast("Error saving profile: " + e.getMessage());
                });
            }
        }).start();
    }

    // =========================================================================
    // Utility
    // =========================================================================

    private void showToast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}