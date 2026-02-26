package com.example.todayeatwhat;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class LoginActivity extends AppCompatActivity {

    private EditText edtEmail, edtPassword;
    private Button btnLogin, btnSignup;
    private TextView btnForgotPassword, btnGuestLogin;

    private FirebaseAuth mAuth;
    private SharedPreferences sharedPreferences;

    private static final String PREF_NAME = "user_session";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        // Initialize Firebase Auth
        mAuth = FirebaseAuth.getInstance();
        // Only auto-redirect if not coming from ProfileActivity
        boolean fromPlsLogin = getIntent().getBooleanExtra("fromPlsLogin", false);

        // Initialize SharedPreferences
        sharedPreferences = getSharedPreferences(PREF_NAME, MODE_PRIVATE);

        // Only auto-skip if not coming from ProfileActivity
        if (sharedPreferences.contains("uid") && !fromPlsLogin) {
            startActivity(new Intent(LoginActivity.this, MainActivity.class));
            finish();
            return;
        }

        // Bind UI components
        edtEmail = findViewById(R.id.editTextEmail);
        edtPassword = findViewById(R.id.editTextPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnSignup = findViewById(R.id.btnSignup);
        btnForgotPassword = findViewById(R.id.btnForgotPassword);
        btnGuestLogin = findViewById(R.id.btnGuestLogin);

        // Button listeners
        btnLogin.setOnClickListener(v -> loginUser());
        btnSignup.setOnClickListener(v -> signupUser());
        btnForgotPassword.setOnClickListener(v -> resetPassword());
        btnGuestLogin.setOnClickListener(v -> guestLogin());
    }

    /** Login existing user */
    private void loginUser() {
        String email = edtEmail.getText().toString().trim();
        String password = edtPassword.getText().toString().trim();

        if (!validateInput(email, password)) return;

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) saveUserToPrefs(user);

                        Toast.makeText(this, getString(R.string.login_success), Toast.LENGTH_SHORT).show();
                        goToMain();
                    } else {
                        String message = (task.getException() != null)
                                ? task.getException().getMessage()
                                : getString(R.string.login_failed_no_user);
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /** Register new user */
    private void signupUser() {
        String email = edtEmail.getText().toString().trim();
        String password = edtPassword.getText().toString().trim();

        if (!validateInput(email, password)) return;

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) saveUserToPrefs(user);

                        Toast.makeText(this, getString(R.string.register_success), Toast.LENGTH_SHORT).show();
                        goToMain();
                    } else {
                        String message = (task.getException() != null)
                                ? task.getException().getMessage()
                                : getString(R.string.register_failed);
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /** Reset password via email */
    private void resetPassword() {
        String email = edtEmail.getText().toString().trim();

        if (TextUtils.isEmpty(email)) {
            edtEmail.setError(getString(R.string.enter_email_to_reset));
            return;
        }

        mAuth.sendPasswordResetEmail(email)
                .addOnSuccessListener(aVoid ->
                        Toast.makeText(this, getString(R.string.email_success), Toast.LENGTH_LONG).show()
                )
                .addOnFailureListener(e ->
                        Toast.makeText(this,
                                getString(R.string.email_failed, e.getMessage()),
                                Toast.LENGTH_SHORT).show()
                );
    }

    /** Guest login - create temporary session */
    private void guestLogin() {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString("email", "Guest User");
        editor.putString("uid", "guest_" + System.currentTimeMillis());
        editor.putBoolean("isGuest", true);
        editor.apply();

        Toast.makeText(this, "Logged in as Guest", Toast.LENGTH_SHORT).show();

        // Open MainActivity after short delay (UI smoothness)
        new android.os.Handler().postDelayed(() -> {
            goToMain();
        }, 300);
    }

    /** Save Firebase user info to SharedPreferences */
    private void saveUserToPrefs(FirebaseUser user) {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString("email", user.getEmail());
        editor.putString("uid", user.getUid());
        editor.putBoolean("isGuest", false);
        editor.apply();
    }

    /** Validate email and password */
    private boolean validateInput(String email, String password) {
        if (TextUtils.isEmpty(email)) {
            edtEmail.setError(getString(R.string.enter_email));
            return false;
        }
        if (TextUtils.isEmpty(password)) {
            edtPassword.setError(getString(R.string.enter_password));
            return false;
        }
        if (password.length() < 6) {
            edtPassword.setError(getString(R.string.password_text));
            return false;
        }
        return true;
    }

    /** Navigate to MainActivity */
    private void goToMain() {
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }
}
