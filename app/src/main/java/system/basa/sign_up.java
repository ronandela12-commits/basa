package system.basa;

import android.content.Intent;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import android.widget.TextView;

public class sign_up extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.sign_up);

        // Sign up as Student button
        CardView btnSignUpStudent = findViewById(R.id.btnSignUpStudent);
        btnSignUpStudent.setOnClickListener(v -> {
            Intent intent = new Intent(sign_up.this, register_page_student.class);
            startActivity(intent);
        });

        // Sign up as Professor button
        CardView btnSignUpProfessor = findViewById(R.id.btnSignUpProfessor);
        btnSignUpProfessor.setOnClickListener(v -> {
            Intent intent = new Intent(sign_up.this, register_page_teacher.class);
            startActivity(intent);
        });

        // Already have an account? Login
        TextView txtLoginLink = findViewById(R.id.txtLoginLink);
        txtLoginLink.setOnClickListener(v -> {
            Intent intent = new Intent(sign_up.this, login_page.class);
            startActivity(intent);
        });
    }
}