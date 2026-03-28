package system.basa;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class student_list extends AppCompatActivity {

    private ImageButton btnBack;
    private EditText    etSearch;
    private RecyclerView rvStudents;
    private ProgressBar progressBar;
    private TextView    txtEmpty;

    private String accessToken = "";
    private String userId      = "";

    private List<StudentItem> allStudents   = new ArrayList<>();
    private List<StudentItem> filteredStudents = new ArrayList<>();
    private StudentAdapter adapter;

    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Guard: only accessible if teacher role
        SharedPreferences prefs = getSharedPreferences("basa_session", MODE_PRIVATE);
        String role = prefs.getString("role", "student");
        if (!role.equals("teacher")) {
            finish();
            return;
        }

        accessToken = prefs.getString("access_token", "");
        userId      = prefs.getString("user_id", "");

        setContentView(R.layout.student_list);
        initViews();
        setupRecyclerView();
        setClickListeners();
        loadStudents();
    }

    // =========================================================================
    // View Binding
    // =========================================================================

    private void initViews() {
        btnBack     = findViewById(R.id.btnBack);
        etSearch    = findViewById(R.id.etSearch);
        rvStudents  = findViewById(R.id.rvStudents);
        progressBar = findViewById(R.id.progressBar);
        txtEmpty    = findViewById(R.id.txtEmpty);
    }

    // =========================================================================
    // RecyclerView
    // =========================================================================

    private void setupRecyclerView() {
        adapter = new StudentAdapter(filteredStudents);
        rvStudents.setLayoutManager(new LinearLayoutManager(this));
        rvStudents.setAdapter(adapter);
    }

    // =========================================================================
    // Load Students from Supabase
    // =========================================================================

    private void loadStudents() {
        progressBar.setVisibility(View.VISIBLE);
        rvStudents.setVisibility(View.GONE);
        txtEmpty.setVisibility(View.GONE);

        new Thread(() -> {
            try {
                OkHttpClient http = new OkHttpClient();

                // Fetch students in this teacher's class
                Request studentsRequest = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/students?teacher_id=eq." + userId
                                + "&select=id,first_name,last_name,grade,strand,section,level,streak")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response studentsResponse = http.newCall(studentsRequest).execute();
                JSONArray studentsArr = new JSONArray(studentsResponse.body().string());

                // Fetch quiz results for avg scores
                Request quizRequest = new Request.Builder()
                        .url(Config.SUPABASE_URL
                                + "/rest/v1/quiz_results?select=student_id,score")
                        .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .build();

                Response quizResponse = http.newCall(quizRequest).execute();
                JSONArray quizArr = new JSONArray(quizResponse.body().string());

                // Map student_id → total score + count
                java.util.HashMap<String, int[]> scoreMap = new java.util.HashMap<>();
                for (int i = 0; i < quizArr.length(); i++) {
                    JSONObject q      = quizArr.getJSONObject(i);
                    String    sid     = q.optString("student_id");
                    int       score   = q.optInt("score", 0);
                    if (!scoreMap.containsKey(sid)) scoreMap.put(sid, new int[]{0, 0});
                    scoreMap.get(sid)[0] += score;
                    scoreMap.get(sid)[1]++;
                }

                List<StudentItem> items = new ArrayList<>();
                for (int i = 0; i < studentsArr.length(); i++) {
                    JSONObject s      = studentsArr.getJSONObject(i);
                    String id         = s.optString("id");
                    String firstName  = s.optString("first_name", "");
                    String lastName   = s.optString("last_name", "");
                    String grade      = s.optString("grade", "");
                    String strand     = s.optString("strand", "");
                    String section    = s.optString("section", "");
                    String level      = s.optString("level", "Easy");
                    int    streak     = s.optInt("streak", 0);

                    int avgScore = 0;
                    if (scoreMap.containsKey(id)) {
                        int[] data = scoreMap.get(id);
                        avgScore = data[1] > 0 ? data[0] / data[1] : 0;
                    }

                    int articlesRead = scoreMap.containsKey(id) ? scoreMap.get(id)[1] : 0;
                    int progress     = Math.min((articlesRead * 100) / 20, 100);

                    items.add(new StudentItem(
                            id, firstName, lastName,
                            grade, strand, section,
                            level, streak, avgScore, progress));
                }

                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    allStudents.clear();
                    allStudents.addAll(items);
                    filterStudents("");

                    if (items.isEmpty()) {
                        txtEmpty.setVisibility(View.VISIBLE);
                        rvStudents.setVisibility(View.GONE);
                    } else {
                        rvStudents.setVisibility(View.VISIBLE);
                        txtEmpty.setVisibility(View.GONE);
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    txtEmpty.setVisibility(View.VISIBLE);
                    txtEmpty.setText("Failed to load students.");
                });
            }
        }).start();
    }

    // =========================================================================
    // Search / Filter
    // =========================================================================

    private void filterStudents(String query) {
        filteredStudents.clear();
        if (query.isEmpty()) {
            filteredStudents.addAll(allStudents);
        } else {
            String lower = query.toLowerCase();
            for (StudentItem s : allStudents) {
                String full = (s.firstName + " " + s.lastName).toLowerCase();
                if (full.contains(lower)
                        || s.grade.toLowerCase().contains(lower)
                        || s.strand.toLowerCase().contains(lower)
                        || s.section.toLowerCase().contains(lower)) {
                    filteredStudents.add(s);
                }
            }
        }
        adapter.notifyDataSetChanged();
    }

    // =========================================================================
    // Click Listeners
    // =========================================================================

    private void setClickListeners() {
        btnBack.setOnClickListener(v -> {
            finish();
            overridePendingTransition(
                    android.R.anim.fade_in, android.R.anim.slide_out_right);
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {
                filterStudents(s.toString().trim());
            }
            public void afterTextChanged(Editable s) {}
        });
    }

    // =========================================================================
    // Data Model
    // =========================================================================

    static class StudentItem {
        String id, firstName, lastName, grade, strand, section, level;
        int streak, avgScore, progress;

        StudentItem(String id, String firstName, String lastName,
                    String grade, String strand, String section,
                    String level, int streak, int avgScore, int progress) {
            this.id        = id;
            this.firstName = firstName;
            this.lastName  = lastName;
            this.grade     = grade;
            this.strand    = strand;
            this.section   = section;
            this.level     = level;
            this.streak    = streak;
            this.avgScore  = avgScore;
            this.progress  = progress;
        }
    }

    // =========================================================================
    // Adapter
    // =========================================================================

    class StudentAdapter extends RecyclerView.Adapter<StudentAdapter.ViewHolder> {

        private List<StudentItem> items;

        StudentAdapter(List<StudentItem> items) {
            this.items = items;
        }

        @Override
        public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view = getLayoutInflater().inflate(
                    R.layout.item_student, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(ViewHolder holder, int position) {
            StudentItem s = items.get(position);

            // Avatar initials
            String initials = "";
            if (!s.firstName.isEmpty()) initials += s.firstName.charAt(0);
            if (!s.lastName.isEmpty())  initials += s.lastName.charAt(0);
            holder.avatar.setText(initials.toUpperCase());

            holder.name.setText(s.firstName + " " + s.lastName);
            holder.meta.setText("Grade " + s.grade + " · " + s.strand + " · " + s.section);
            holder.score.setText(s.avgScore + "%");
            holder.progress.setProgress(s.progress);

            // Level badge color
            String levelUpper = s.level.toUpperCase();
            switch (levelUpper) {
                case "HARD":
                    holder.level.setText("HARD");
                    holder.level.setTextColor(0xFFDC2626);
                    holder.level.setBackgroundResource(R.drawable.bg_badge_red);
                    break;
                case "MEDIUM":
                case "MED":
                    holder.level.setText("MED");
                    holder.level.setTextColor(0xFF7B2FBE);
                    holder.level.setBackgroundResource(R.drawable.bg_badge_purple);
                    break;
                default:
                    holder.level.setText("EASY");
                    holder.level.setTextColor(0xFF16A34A);
                    holder.level.setBackgroundResource(R.drawable.bg_badge_green);
                    break;
            }

            // Click → open student progress detail
            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(
                        student_list.this, ProgressActivity.class);
                intent.putExtra("student_id",   s.id);
                intent.putExtra("student_name", s.firstName + " " + s.lastName);
                startActivity(intent);
                overridePendingTransition(
                        android.R.anim.slide_in_left, android.R.anim.fade_out);
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView    avatar, name, meta, score, level;
            ProgressBar progress;

            ViewHolder(View v) {
                super(v);
                avatar   = v.findViewById(R.id.studentAvatar);
                name     = v.findViewById(R.id.txtStudentName);
                meta     = v.findViewById(R.id.txtStudentMeta);
                score    = v.findViewById(R.id.txtStudentScore);
                level    = v.findViewById(R.id.txtStudentLevel);
                progress = v.findViewById(R.id.progressStudent);
            }
        }
    }
}