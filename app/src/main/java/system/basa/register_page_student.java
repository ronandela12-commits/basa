package system.basa;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListPopupWindow;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.button.MaterialButton;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;

import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class register_page_student extends AppCompatActivity {

    // ─── Password visibility state ────────────────────────────────────────────
    private boolean passwordVisible        = false;
    private boolean confirmPasswordVisible = false;

    // ─── Image URIs and face bitmap ───────────────────────────────────────────
    private Uri    idImageUri   = null;
    private Uri    faceImageUri = null;
    private Bitmap faceBitmap   = null;

    // ─── CameraX components ───────────────────────────────────────────────────
    private PreviewView    cameraPreview;
    private ImageCapture   imageCapture;
    private ExecutorService cameraExecutor;
    private MaterialButton btnCaptureFace;
    private TextView       scanStatusLabel;
    private AlertDialog    scanDialog;

    // ─── Activity result launchers ────────────────────────────────────────────
    private ActivityResultLauncher<Intent>  idImagePicker;
    private ActivityResultLauncher<String>  cameraPermissionLauncher;

    // ─── Form fields ──────────────────────────────────────────────────────────
    private EditText etLastName, etFirstName, etEmail,
            etPassword, etConfirmPassword, etBirthdate;

    // ─── Spinners ─────────────────────────────────────────────────────────────
    private Spinner spinnerAge, spinnerGender, spinnerGrade,
            spinnerStrand, spinnerSection;

    // ─── Card views ───────────────────────────────────────────────────────────
    private LinearLayout cardSubmitId, cardScanFace;
    private ImageView    imgIdPreview, imgFacePreview;
    private TextView     lblCardId, lblCardFace;

    // ─── Progress + submit ────────────────────────────────────────────────────
    private ProgressBar    progressSignUp;
    private MaterialButton btnSignUp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Purple status bar with white icons
        getWindow().setStatusBarColor(0xFF7B2FBE);
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        setContentView(R.layout.register_page_student);

        // Adjust scroll view padding when keyboard appears
        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.scrollView), (v, insets) -> {
                    int imeHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
                    int navHeight = insets.getInsets(
                            WindowInsetsCompat.Type.navigationBars()).bottom;
                    v.setPadding(0, 0, 0, Math.max(imeHeight, navHeight));
                    return insets;
                });

        // Single-thread executor for CameraX analysis
        cameraExecutor = Executors.newSingleThreadExecutor();

        // Camera permission launcher
        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) openFaceScanner();
                    else showToast("Camera permission is required to scan your face.");
                });

        bindViews();
        setupSpinners();
        setupPasswordToggles();
        setupIdVerification();
        setupSignUpButton();
        setupLoginLink();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cameraExecutor.shutdown();
    }

    // =========================================================================
    // View Binding
    private void bindViews() {
        etLastName        = findViewById(R.id.etLastName);
        etFirstName       = findViewById(R.id.etFirstName);
        etEmail           = findViewById(R.id.etEmail);
        etPassword        = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        etBirthdate       = findViewById(R.id.spinnerBirthdate);

        spinnerAge     = findViewById(R.id.spinnerAge);
        spinnerGender  = findViewById(R.id.spinnerGender);
        spinnerGrade   = findViewById(R.id.spinnerGrade);
        spinnerStrand  = findViewById(R.id.spinnerStrand);
        spinnerSection = findViewById(R.id.spinnerSection);

        cardSubmitId = findViewById(R.id.cardSubmitId);
        cardScanFace = findViewById(R.id.cardScanFace);

        progressSignUp = findViewById(R.id.progressSignUp);
        btnSignUp      = findViewById(R.id.btnSignUp);

        // Safely find ImageView and TextView inside each card
        imgIdPreview   = findImageView(cardSubmitId);
        imgFacePreview = findImageView(cardScanFace);
        lblCardId      = findTextView(cardSubmitId);
        lblCardFace    = findTextView(cardScanFace);
    }

    /** Returns the first ImageView found inside a LinearLayout card. */
    private ImageView findImageView(LinearLayout card) {
        for (int i = 0; i < card.getChildCount(); i++) {
            if (card.getChildAt(i) instanceof ImageView)
                return (ImageView) card.getChildAt(i);
        }
        return null;
    }

    /** Returns the first TextView found inside a LinearLayout card. */
    private TextView findTextView(LinearLayout card) {
        for (int i = 0; i < card.getChildCount(); i++) {
            if (card.getChildAt(i) instanceof TextView)
                return (TextView) card.getChildAt(i);
        }
        return null;
    }

    // =========================================================================
    // Spinners & Birthdate Picker
    private void setupSpinners() {
        // Birthdate picker must be set up first so spinnerAge is ready
        setupBirthdatePicker();

        // Age spinner — auto-filled from birthdate, range 5–70
        List<String> ages = new ArrayList<>();
        ages.add("Age");
        for (int i = 5; i <= 70; i++) ages.add(String.valueOf(i));
        setSpinner(spinnerAge, ages.toArray(new String[0]));

        setSpinner(spinnerGender,
                new String[]{"Gender", "Male", "Female", "Prefer not to say"});

        setSpinner(spinnerGrade,
                new String[]{"Grade", "11", "12"});

        setSpinner(spinnerStrand,
                new String[]{"Strand", "ABM", "HUMSS", "STEM",
                        "GAS", "TVL", "SPORTS", "ARTS"});

        // Section spinner — Section 1 to 10
        List<String> sections = new ArrayList<>();
        sections.add("Section");
        for (int i = 1; i <= 10; i++) sections.add("Section " + i);
        setSpinner(spinnerSection, sections.toArray(new String[0]));

        // Strand label is always visible for students
        spinnerStrand.setVisibility(View.VISIBLE);
        findViewById(R.id.lblStrand).setVisibility(View.VISIBLE);
    }

    /**
     * Sets up the birthdate DatePickerDialog.
     * Age spinner is disabled and auto-filled based on selected birthdate.
     */
    private void setupBirthdatePicker() {
        // Age is calculated automatically — user cannot tap it directly
        spinnerAge.setEnabled(false);
        spinnerAge.setAlpha(0.6f);

        etBirthdate.setOnClickListener(v -> {
            Calendar cal   = Calendar.getInstance();
            int year  = cal.get(Calendar.YEAR);
            int month = cal.get(Calendar.MONTH);
            int day   = cal.get(Calendar.DAY_OF_MONTH);

            new android.app.DatePickerDialog(this, (view, y, m, d) -> {

                // Reject future dates
                Calendar selected = Calendar.getInstance();
                selected.set(y, m, d);
                if (selected.after(Calendar.getInstance())) {
                    showToast("Birthdate cannot be in the future.");
                    return;
                }

                // Format and display birthdate
                String date = String.format(java.util.Locale.US,
                        "%02d/%02d/%04d", m + 1, d, y);
                etBirthdate.setText(date);
                etBirthdate.setError(null);

                // Calculate exact age accounting for birthday this year
                int age = year - y;
                if (month < m || (month == m && day < d)) age--;

                // Auto-select age in spinner
                boolean found = false;
                for (int i = 0; i < spinnerAge.getCount(); i++) {
                    if (spinnerAge.getItemAtPosition(i).toString()
                            .equals(String.valueOf(age))) {
                        spinnerAge.setSelection(i);
                        found = true;
                        break;
                    }
                }

                // Warn if age is outside spinner range
                if (!found) {
                    spinnerAge.setSelection(0);
                    showToast("Age " + age + " is outside the selectable range.");
                }

            }, year, month, day).show();
        });
    }
    private void setSpinner(Spinner spinner, String[] items) {
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, items) {

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView tv = view.findViewById(android.R.id.text1);
                tv.setGravity(Gravity.CENTER);
                tv.setTextSize(13f);
                tv.setPadding(10, 0, 10, 0);
                tv.setTextColor(position == 0
                        ? Color.parseColor("#AAAAAA")   // placeholder gray
                        : Color.parseColor("#7B2FBE")); // selected purple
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
                    // Hide placeholder row in dropdown
                    tv.setHeight(1);
                    tv.setTextColor(Color.TRANSPARENT);
                    tv.setBackgroundColor(Color.WHITE);
                } else {
                    tv.setHeight(130);
                    tv.setTextColor(Color.parseColor("#212121"));
                    boolean isEven = position % 2 == 0;

                    if (position < getCount() - 1) {
                        // Alternating background with divider
                        LinearLayout row = new LinearLayout(getContext());
                        row.setOrientation(LinearLayout.VERTICAL);
                        row.setBackgroundColor(isEven
                                ? Color.parseColor("#F9F5FF")
                                : Color.WHITE);
                        tv.setBackgroundColor(Color.TRANSPARENT);
                        row.addView(tv);

                        View divider = new View(getContext());
                        divider.setLayoutParams(new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT, 1));
                        divider.setBackgroundColor(Color.parseColor("#E9D8FD"));
                        row.addView(divider);
                        return row;
                    } else {
                        tv.setBackgroundColor(isEven
                                ? Color.parseColor("#F9F5FF")
                                : Color.WHITE);
                    }
                }
                return tv;
            }
        };

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);

        // Apply rounded purple border to the dropdown popup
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
    // ID & Face Verification
    private void setupIdVerification() {
        // Gallery picker for school ID image
        idImagePicker = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK
                            && result.getData() != null) {
                        idImageUri = result.getData().getData();
                        if (imgIdPreview != null)
                            imgIdPreview.setImageURI(idImageUri);
                        updateCardState(cardSubmitId, imgIdPreview, true, false);
                    }
                });

        // Tap ID card to upload or view options
        cardSubmitId.setOnClickListener(v -> {
            if (idImageUri != null) showImageOptionsDialog(true);
            else launchIdPicker();
        });

        // Tap face card to scan or view options
        cardScanFace.setOnClickListener(v -> {
            if (faceImageUri != null) {
                showImageOptionsDialog(false);
            } else {
                if (ContextCompat.checkSelfPermission(
                        this, Manifest.permission.CAMERA)
                        == PackageManager.PERMISSION_GRANTED) {
                    openFaceScanner();
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
                }
            }
        });
    }

    /** Opens the system gallery to pick a school ID image. */
    private void launchIdPicker() {
        try {
            Intent pick = new Intent(Intent.ACTION_PICK,
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            pick.setType("image/*");
            idImagePicker.launch(pick);
        } catch (Exception e) {
            showToast("No app found to pick images.");
        }
    }

    /** Returns true if the given URI can still be opened. */
    private boolean isUriAccessible(Uri uri) {
        if (uri == null) return false;
        try {
            InputStream s = getContentResolver().openInputStream(uri);
            if (s != null) { s.close(); return true; }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    // =========================================================================
    // Image Options Dialog (View / Delete / Replace)
    private void showImageOptionsDialog(boolean isId) {
        int dp = (int) getResources().getDisplayMetrics().density;

        // Validate image still accessible before showing dialog
        if (isId) {
            if (!isUriAccessible(idImageUri)) {
                idImageUri = null;
                updateCardState(cardSubmitId, imgIdPreview, false, false);
                if (lblCardId != null) lblCardId.setText("Submit your ID here");
                showToast("ID image is no longer accessible. Please re-upload.");
                return;
            }
        } else {
            if (faceBitmap == null && !isUriAccessible(faceImageUri)) {
                faceImageUri = null;
                faceBitmap   = null;
                updateCardState(cardScanFace, imgFacePreview, false, true);
                if (lblCardFace != null) lblCardFace.setText("Scan your face here");
                showToast("Face scan data was lost. Please scan again.");
                return;
            }
        }

        // ── Build dialog layout ───────────────────────────────────────────────
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable dialogBg = new GradientDrawable();
        dialogBg.setColor(Color.WHITE);
        dialogBg.setCornerRadius(20 * dp);
        root.setBackground(dialogBg);
        root.setPadding(20 * dp, 24 * dp, 20 * dp, 20 * dp);

        // Title
        TextView title = new TextView(this);
        title.setText(isId ? "School ID" : "Face Scan");
        title.setTextColor(Color.parseColor("#7B2FBE"));
        title.setTextSize(16f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 16 * dp);
        root.addView(title);

        // Image preview
        ImageView previewImage = new ImageView(this);
        LinearLayout.LayoutParams imgParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 220 * dp);
        imgParams.bottomMargin = 16 * dp;
        previewImage.setLayoutParams(imgParams);
        previewImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable imgBg = new GradientDrawable();
        imgBg.setColor(Color.parseColor("#F0F0F0"));
        imgBg.setCornerRadius(12 * dp);
        previewImage.setBackground(imgBg);
        previewImage.setClipToOutline(true);

        try {
            if (isId) {
                previewImage.setImageURI(idImageUri);
            } else {
                if (faceBitmap != null) previewImage.setImageBitmap(faceBitmap);
                else previewImage.setImageURI(faceImageUri);
            }
        } catch (Exception e) {
            previewImage.setBackgroundColor(Color.parseColor("#F0F0F0"));
            showToast("Could not load image preview.");
        }
        root.addView(previewImage);

        // Divider line
        View divider = new View(this);
        divider.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1));
        divider.setBackgroundColor(Color.parseColor("#EEEEEE"));
        root.addView(divider);

        // ── Button row (Delete + Replace) ─────────────────────────────────────
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = 12 * dp;
        btnRow.setLayoutParams(rowParams);

        // Delete button
        MaterialButton btnDelete = new MaterialButton(this);
        btnDelete.setText("🗑  Delete");
        btnDelete.setTextColor(Color.parseColor("#E53935"));
        btnDelete.setTextSize(13f);
        LinearLayout.LayoutParams delParams =
                new LinearLayout.LayoutParams(0, 44 * dp, 1f);
        delParams.setMarginEnd(8 * dp);
        btnDelete.setLayoutParams(delParams);
        GradientDrawable deleteBg = new GradientDrawable();
        deleteBg.setColor(Color.parseColor("#FFEBEE"));
        deleteBg.setCornerRadius(10 * dp);
        btnDelete.setBackground(deleteBg);
        btnRow.addView(btnDelete);

        // Replace / Rescan button
        MaterialButton btnReplace = new MaterialButton(this);
        btnReplace.setText(isId ? "📁  Replace" : "📷  Rescan");
        btnReplace.setTextColor(Color.WHITE);
        btnReplace.setTextSize(13f);
        LinearLayout.LayoutParams repParams =
                new LinearLayout.LayoutParams(0, 44 * dp, 1f);
        repParams.setMarginStart(8 * dp);
        btnReplace.setLayoutParams(repParams);
        GradientDrawable replaceBg = new GradientDrawable();
        replaceBg.setColor(Color.parseColor("#7B2FBE"));
        replaceBg.setCornerRadius(10 * dp);
        btnReplace.setBackground(replaceBg);
        btnRow.addView(btnReplace);

        root.addView(btnRow);

        AlertDialog optionsDialog = new AlertDialog.Builder(this)
                .setView(root)
                .setCancelable(true)
                .create();
        if (optionsDialog.getWindow() != null) {
            optionsDialog.getWindow().setBackgroundDrawable(
                    new ColorDrawable(Color.TRANSPARENT));
        }
        optionsDialog.show();

        // Delete — confirm before removing
        btnDelete.setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Delete " + (isId ? "ID" : "Face Scan"))
                        .setMessage("Are you sure you want to remove this "
                                + (isId ? "ID photo" : "face scan") + "?")
                        .setPositiveButton("Delete", (d, w) -> {
                            if (isId) {
                                idImageUri = null;
                                if (imgIdPreview != null)
                                    imgIdPreview.setImageResource(R.drawable.face);
                                updateCardState(cardSubmitId, imgIdPreview, false, false);
                                if (lblCardId != null)
                                    lblCardId.setText("Submit your ID here");
                            } else {
                                faceImageUri = null;
                                faceBitmap   = null;
                                if (imgFacePreview != null)
                                    imgFacePreview.setImageResource(R.drawable.id);
                                updateCardState(cardScanFace, imgFacePreview, false, true);
                                if (lblCardFace != null)
                                    lblCardFace.setText("Scan your face here");
                            }
                            optionsDialog.dismiss();
                        })
                        .setNegativeButton("Cancel", null)
                        .show());

        // Replace — relaunch picker or face scanner
        btnReplace.setOnClickListener(v -> {
            optionsDialog.dismiss();
            if (isId) {
                launchIdPicker();
            } else {
                faceImageUri = null;
                faceBitmap   = null;
                if (ContextCompat.checkSelfPermission(
                        this, Manifest.permission.CAMERA)
                        == PackageManager.PERMISSION_GRANTED) {
                    openFaceScanner();
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
                }
            }
        });
    }

    // =========================================================================
    // Card Visual State
    private void updateCardState(LinearLayout card, ImageView icon,
                                 boolean uploaded, boolean isFace) {
        if (card == null) return;

        if (uploaded) {
            if (icon != null) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(80, 80);
                p.gravity = Gravity.CENTER_HORIZONTAL;
                icon.setLayoutParams(p);
                icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
            }
            GradientDrawable border = new GradientDrawable();
            border.setShape(GradientDrawable.RECTANGLE);
            border.setCornerRadius(12);
            border.setStroke(3, Color.parseColor("#4CAF50"));
            border.setColor(Color.parseColor("#F1FFF4"));
            card.setBackground(border);
        } else {
            card.setBackgroundResource(R.drawable.bg_id_card_dashed);
            if (icon != null) {
                int iconW = (int)(48 * getResources().getDisplayMetrics().density);
                int iconH = (int)(36 * getResources().getDisplayMetrics().density);
                LinearLayout.LayoutParams p =
                        new LinearLayout.LayoutParams(iconW, iconH);
                p.gravity = Gravity.CENTER_HORIZONTAL;
                icon.setLayoutParams(p);
                icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            }
        }
    }

    private void updateCardLabel(LinearLayout card, String text) {
        if (card == null) return;
        for (int i = 0; i < card.getChildCount(); i++) {
            View child = card.getChildAt(i);
            if (child instanceof TextView) {
                ((TextView) child).setText(text);
                break;
            }
        }
    }

    // =========================================================================
    // Face Scanner (CameraX + ML Kit)
    private void openFaceScanner() {
        int dp = (int) getResources().getDisplayMetrics().density;

        // ── Build scanner dialog layout ───────────────────────────────────────
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#1A1A2E"));
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(24 * dp, 32 * dp, 24 * dp, 32 * dp);

        TextView title = new TextView(this);
        title.setText("Face Scan");
        title.setTextColor(Color.WHITE);
        title.setTextSize(18f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 6 * dp);
        root.addView(title);

        // Status label — updates as face is detected
        scanStatusLabel = new TextView(this);
        scanStatusLabel.setText("Position your face inside the oval");
        scanStatusLabel.setTextColor(Color.parseColor("#BBBBBB"));
        scanStatusLabel.setTextSize(12f);
        scanStatusLabel.setGravity(Gravity.CENTER);
        scanStatusLabel.setPadding(0, 0, 0, 16 * dp);
        root.addView(scanStatusLabel);

        // Camera preview inside a square frame
        int previewSize = 260 * dp;
        FrameLayout previewFrame = new FrameLayout(this);
        LinearLayout.LayoutParams frameParams =
                new LinearLayout.LayoutParams(previewSize, previewSize);
        frameParams.gravity = Gravity.CENTER_HORIZONTAL;
        previewFrame.setLayoutParams(frameParams);

        cameraPreview = new PreviewView(this);
        cameraPreview.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        previewFrame.addView(cameraPreview);

        // Purple oval overlay on top of camera preview
        ImageView ovalOverlay = new ImageView(this);
        ovalOverlay.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        GradientDrawable oval = new GradientDrawable();
        oval.setShape(GradientDrawable.OVAL);
        oval.setStroke(5 * dp, Color.parseColor("#7B2FBE"));
        oval.setColor(Color.TRANSPARENT);
        ovalOverlay.setImageDrawable(oval);
        previewFrame.addView(ovalOverlay);
        root.addView(previewFrame);

        // Capture button — enabled only when a face is detected
        btnCaptureFace = new MaterialButton(this);
        btnCaptureFace.setText("Capture Face");
        btnCaptureFace.setTextColor(Color.WHITE);
        btnCaptureFace.setEnabled(false);
        LinearLayout.LayoutParams capParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, 48 * dp);
        capParams.gravity = Gravity.CENTER_HORIZONTAL;
        capParams.topMargin = 20 * dp;
        btnCaptureFace.setLayoutParams(capParams);
        btnCaptureFace.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        Color.parseColor("#7B2FBE")));
        root.addView(btnCaptureFace);

        // Cancel button
        MaterialButton btnCancel = new MaterialButton(this);
        btnCancel.setText("Cancel");
        btnCancel.setTextColor(Color.parseColor("#7B2FBE"));
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, 48 * dp);
        cancelParams.gravity = Gravity.CENTER_HORIZONTAL;
        cancelParams.topMargin = 8 * dp;
        btnCancel.setLayoutParams(cancelParams);
        btnCancel.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
        root.addView(btnCancel);

        scanDialog = new AlertDialog.Builder(this)
                .setView(root)
                .setCancelable(false)
                .create();
        if (scanDialog.getWindow() != null) {
            scanDialog.getWindow().setBackgroundDrawable(
                    new ColorDrawable(Color.TRANSPARENT));
        }
        scanDialog.show();

        startCamera();

        btnCaptureFace.setOnClickListener(v -> captureAndVerifyFace());
        btnCancel.setOnClickListener(v -> {
            stopCamera();
            scanDialog.dismiss();
        });
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(this);

        future.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = future.get();
                cameraProvider.unbindAll();

                // Preview use case
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(cameraPreview.getSurfaceProvider());

                // Capture use case
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build();

                // Real-time face detection for live feedback
                FaceDetector realtimeDetector = FaceDetection.getClient(
                        new FaceDetectorOptions.Builder()
                                .setPerformanceMode(
                                        FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                                .setMinFaceSize(0.2f)
                                .build());

                // Analysis use case — enables/disables capture button based on face presence
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(
                                ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();

                analysis.setAnalyzer(cameraExecutor, imageProxy -> {
                    @SuppressWarnings("UnsafeOptInUsageError")
                    android.media.Image mediaImage = imageProxy.getImage();
                    if (mediaImage == null) { imageProxy.close(); return; }

                    InputImage inputImage = InputImage.fromMediaImage(
                            mediaImage,
                            imageProxy.getImageInfo().getRotationDegrees());

                    realtimeDetector.process(inputImage)
                            .addOnSuccessListener(faces ->
                                    runOnUiThread(() -> {
                                        if (btnCaptureFace == null) return;
                                        if (!faces.isEmpty()) {
                                            btnCaptureFace.setEnabled(true);
                                            scanStatusLabel.setText(
                                                    "✓ Face detected! Tap Capture.");
                                            scanStatusLabel.setTextColor(
                                                    Color.parseColor("#4CAF50"));
                                        } else {
                                            btnCaptureFace.setEnabled(false);
                                            scanStatusLabel.setText(
                                                    "No face detected — adjust position");
                                            scanStatusLabel.setTextColor(
                                                    Color.parseColor("#FF5252"));
                                        }
                                    }))
                            .addOnCompleteListener(t -> imageProxy.close());
                });

                // Use front camera
                cameraProvider.bindToLifecycle(
                        this,
                        new CameraSelector.Builder()
                                .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                                .build(),
                        preview, imageCapture, analysis);

            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (scanDialog != null && scanDialog.isShowing())
                        scanDialog.dismiss();
                    showToast("Camera error: " + e.getMessage());
                });
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void captureAndVerifyFace() {
        if (imageCapture == null) {
            showToast("Camera not ready. Please wait.");
            return;
        }

        btnCaptureFace.setEnabled(false);
        scanStatusLabel.setText("Capturing...");
        scanStatusLabel.setTextColor(Color.WHITE);

        File photoFile = new File(getCacheDir(),
                "face_" + System.currentTimeMillis() + ".jpg");

        imageCapture.takePicture(
                new ImageCapture.OutputFileOptions.Builder(photoFile).build(),
                cameraExecutor,
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(
                            @NonNull ImageCapture.OutputFileResults result) {

                        Bitmap bmp = BitmapFactory.decodeFile(
                                photoFile.getAbsolutePath());

                        if (bmp == null) {
                            runOnUiThread(() -> {
                                if (btnCaptureFace != null)
                                    btnCaptureFace.setEnabled(true);
                                if (scanStatusLabel != null) {
                                    scanStatusLabel.setText(
                                            "Could not read photo. Try again.");
                                    scanStatusLabel.setTextColor(
                                            Color.parseColor("#FF5252"));
                                }
                            });
                            return;
                        }

                        // Run accurate detection on captured frame
                        InputImage image = InputImage.fromBitmap(bmp, 0);
                        FaceDetection.getClient(
                                        new FaceDetectorOptions.Builder()
                                                .setPerformanceMode(
                                                        FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                                                .build())
                                .process(image)
                                .addOnSuccessListener(faces -> {
                                    if (!faces.isEmpty()) {
                                        // Face confirmed — save and close
                                        faceImageUri = Uri.fromFile(photoFile);
                                        faceBitmap   = bmp;
                                        runOnUiThread(() -> {
                                            if (imgFacePreview != null)
                                                imgFacePreview.setImageBitmap(bmp);
                                            updateCardState(cardScanFace,
                                                    imgFacePreview, true, true);
                                            if (lblCardFace != null)
                                                lblCardFace.setText("Face scanned ✓");
                                            stopCamera();
                                            if (scanDialog != null &&
                                                    scanDialog.isShowing())
                                                scanDialog.dismiss();
                                            showToast("Face captured successfully!");
                                        });
                                    } else {
                                        // No face in captured photo
                                        runOnUiThread(() -> {
                                            if (btnCaptureFace != null)
                                                btnCaptureFace.setEnabled(true);
                                            if (scanStatusLabel != null) {
                                                scanStatusLabel.setText(
                                                        "No face found. Try again.");
                                                scanStatusLabel.setTextColor(
                                                        Color.parseColor("#FF5252"));
                                            }
                                        });
                                    }
                                })
                                .addOnFailureListener(e ->
                                        runOnUiThread(() -> {
                                            if (btnCaptureFace != null)
                                                btnCaptureFace.setEnabled(true);
                                            showToast("Verification error: "
                                                    + e.getMessage());
                                        }));
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException e) {
                        runOnUiThread(() -> {
                            if (btnCaptureFace != null)
                                btnCaptureFace.setEnabled(true);
                            showToast("Capture failed: " + e.getMessage());
                        });
                    }
                });
    }

    private void stopCamera() {
        try {
            ProcessCameraProvider.getInstance(this).get().unbindAll();
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // Password Toggles
    private void setupPasswordToggles() {
        ImageButton btnTogglePassword        = findViewById(R.id.btnTogglePassword);
        ImageButton btnToggleConfirmPassword = findViewById(R.id.btnToggleConfirmPassword);

        btnTogglePassword.setOnClickListener(v -> {
            passwordVisible = !passwordVisible;
            toggleVisibility(etPassword, passwordVisible, btnTogglePassword);
        });

        btnToggleConfirmPassword.setOnClickListener(v -> {
            confirmPasswordVisible = !confirmPasswordVisible;
            toggleVisibility(etConfirmPassword, confirmPasswordVisible,
                    btnToggleConfirmPassword);
        });
    }
    private void toggleVisibility(EditText field, boolean show, ImageButton btn) {
        field.setInputType(show
                ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        btn.setImageResource(show
                ? R.drawable.baseline_visibility_off_24
                : R.drawable.baseline_remove_red_eye_24);
        field.setSelection(field.getText().length());
    }

    // =========================================================================
    // Form Validation & Registration
    private void setupSignUpButton() {
        btnSignUp.setOnClickListener(v -> {
            if (validateForm()) submitRegistration();
        });
    }
    private boolean validateForm() {
        String lastName  = etLastName.getText().toString().trim();
        String firstName = etFirstName.getText().toString().trim();
        String email     = etEmail.getText().toString().trim();
        String password  = etPassword.getText().toString();
        String confirm   = etConfirmPassword.getText().toString();

        if (TextUtils.isEmpty(lastName)) {
            etLastName.setError("Last name is required");
            etLastName.requestFocus(); return false;
        }
        if (TextUtils.isEmpty(firstName)) {
            etFirstName.setError("First name is required");
            etFirstName.requestFocus(); return false;
        }
        if (TextUtils.isEmpty(etBirthdate.getText().toString())) {
            etBirthdate.setError("Please select your birthdate");
            etBirthdate.requestFocus(); return false;
        }
        if (spinnerGender.getSelectedItemPosition() == 0) {
            showToast("Please select your gender"); return false;
        }
        if (spinnerGrade.getSelectedItemPosition() == 0) {
            showToast("Please select your grade level"); return false;
        }
        if (spinnerStrand.getSelectedItemPosition() == 0) {
            showToast("Please select your strand"); return false;
        }
        if (spinnerSection.getSelectedItemPosition() == 0) {
            showToast("Please select your section"); return false;
        }
        if (idImageUri == null) {
            showToast("Please submit your school ID"); return false;
        }
        if (faceImageUri == null) {
            showToast("Please scan your face"); return false;
        }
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
        if (!password.equals(confirm)) {
            etConfirmPassword.setError("Passwords do not match");
            etConfirmPassword.requestFocus(); return false;
        }
        return true;
    }
    private void submitRegistration() {
        btnSignUp.setEnabled(false);
        progressSignUp.setVisibility(View.VISIBLE);

        String email     = etEmail.getText().toString().trim();
        String password  = etPassword.getText().toString();
        String firstName = etFirstName.getText().toString().trim();
        String lastName  = etLastName.getText().toString().trim();
        String birthdate = etBirthdate.getText().toString();
        String age       = spinnerAge.getSelectedItem().toString();
        String gender    = spinnerGender.getSelectedItem().toString();
        String grade     = spinnerGrade.getSelectedItem().toString();
        String strand    = spinnerStrand.getSelectedItem().toString();
        String section   = spinnerSection.getSelectedItem().toString();

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                // ── Step 1: Create auth user ──────────────────────────────────
                JSONObject authBody = new JSONObject();
                authBody.put("email", email);
                authBody.put("password", password);

                Request authRequest = new Request.Builder()
                        .url(Config.SUPABASE_URL + "/auth/v1/signup")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(
                                authBody.toString(),
                                MediaType.parse("application/json")))
                        .build();

                Response authResponse = http.newCall(authRequest).execute();
                String authStr = authResponse.body().string();
                JSONObject authJson = new JSONObject(authStr);

                // Handle auth errors (e.g. email already registered)
                if (authJson.has("error")) {
                    String msg = authJson.optString("error_description",
                            "Registration failed.");
                    runOnUiThread(() -> {
                        progressSignUp.setVisibility(View.GONE);
                        btnSignUp.setEnabled(true);
                        showToast(msg);
                    });
                    return;
                }

                // ── Extract userId from response or JWT token ─────────────────
                String userId = null;
                if (authJson.has("user") && !authJson.isNull("user")) {
                    userId = authJson.getJSONObject("user").getString("id");
                }
                if (userId == null && authJson.has("access_token")) {
                    // Fallback: decode JWT to get sub (user ID)
                    String token = authJson.getString("access_token");
                    String[] parts = token.split("\\.");
                    if (parts.length >= 2) {
                        String payload = new String(android.util.Base64.decode(
                                parts[1], android.util.Base64.URL_SAFE));
                        JSONObject jwt = new JSONObject(payload);
                        userId = jwt.optString("sub", null);
                    }
                }
                if (userId == null) {
                    runOnUiThread(() -> {
                        progressSignUp.setVisibility(View.GONE);
                        btnSignUp.setEnabled(true);
                        showToast("Signup failed. Please try again.");
                    });
                    return;
                }

                // ── Step 2: Upload images to Supabase Storage ─────────────────
                String idPath   = uploadImage(http, userId, idImageUri,   "id-images");
                String facePath = uploadImage(http, userId, faceImageUri, "face-images");

                // ── Step 3: Insert student row into students table ─────────────
                JSONObject userData = new JSONObject();
                userData.put("id",             userId);
                userData.put("first_name",     firstName);
                userData.put("last_name",      lastName);
                userData.put("email",          email);
                userData.put("birthdate",      birthdate);
                userData.put("age",            Integer.parseInt(age));
                userData.put("gender",         gender);
                userData.put("grade",          grade);
                userData.put("strand",         strand);
                userData.put("section",        section);
                userData.put("id_image_url",   idPath);
                userData.put("face_image_url", facePath);
                userData.put("is_approved",    true);

                Request insertRequest = new Request.Builder()
                        .url(Config.SUPABASE_URL + "/rest/v1/students")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Content-Type", "application/json")
                        .addHeader("Prefer", "return=minimal")
                        .post(RequestBody.create(
                                userData.toString(),
                                MediaType.parse("application/json")))
                        .build();

                http.newCall(insertRequest).execute();

                runOnUiThread(this::onRegistrationSuccess);

            } catch (Exception e) {
                runOnUiThread(() -> onRegistrationFailure(e));
            }
        }).start();
    }
    private String uploadImage(OkHttpClient http, String userId,
                               Uri imageUri, String bucket) throws Exception {
        InputStream stream = getContentResolver().openInputStream(imageUri);
        java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
        int nRead;
        byte[] data = new byte[4096];
        while ((nRead = stream.read(data, 0, data.length)) != -1) {
            buffer.write(data, 0, nRead);
        }
        byte[] bytes = buffer.toByteArray();
        stream.close();

        String path = userId + "/" + System.currentTimeMillis() + ".jpg";

        Request req = new Request.Builder()
                .url(Config.SUPABASE_URL + "/storage/v1/object/" + bucket + "/" + path)
                .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer " + Config.SUPABASE_ANON_KEY)
                .addHeader("Content-Type", "image/jpeg")
                .post(RequestBody.create(bytes, MediaType.parse("image/jpeg")))
                .build();

        http.newCall(req).execute();
        return path;
    }

    private void onRegistrationSuccess() {
        progressSignUp.setVisibility(View.GONE);
        btnSignUp.setEnabled(true);
        new AlertDialog.Builder(this)
                .setTitle("Registration Successful! 🎉")
                .setMessage("Your account has been created. You can now log in.")
                .setPositiveButton("Go to Login", (d, w) -> {
                    Intent intent = new Intent(this, login_page.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .show();
    }

    private void onRegistrationFailure(Exception e) {
        progressSignUp.setVisibility(View.GONE);
        btnSignUp.setEnabled(true);
        showToast("Registration failed: " + e.getMessage());
    }

    // =========================================================================
    // Login Link
    private void setupLoginLink() {
        TextView txtLoginLink = findViewById(R.id.txtLoginLink);
        String full = "Already have an account? Login";
        SpannableString ss = new SpannableString(full);
        int start = full.indexOf("Login");
        ss.setSpan(new ForegroundColorSpan(
                        ContextCompat.getColor(this, R.color.purple_primary)),
                start, full.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        txtLoginLink.setText(ss);
        txtLoginLink.setOnClickListener(v -> {
            startActivity(new Intent(this, login_page.class));
            finish();
        });
    }

    // =========================================================================
    // Utility
    private void showToast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}