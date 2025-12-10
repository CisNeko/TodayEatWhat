package com.example.todayeatwhat;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class ProfileActivity extends AppCompatActivity {

    private TextView tvEmail, tvPassword;
    private Button btnLogout, btnChangePassword;
    private Spinner spinnerLanguage;
    private SharedPreferences prefs;
    private boolean isFirstLoad = true; // Prevent Spinner initial trigger

    @SuppressLint("SetTextI18n")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        // Initialize views
        spinnerLanguage = findViewById(R.id.spinnerLanguage);
        tvEmail = findViewById(R.id.tvEmail);
        tvPassword = findViewById(R.id.tvPassword);
        btnLogout = findViewById(R.id.btnLogout);
        btnChangePassword = findViewById(R.id.btnChangePassword);

        prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);

        // Restore language selection
        String lang = prefs.getString("language", "en");
        spinnerLanguage.setSelection(lang.equals("cn") ? 1 : 0);

        // Back button
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> {
            Intent intent = new Intent(ProfileActivity.this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });

        // Get Firebase current user
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user != null && user.getEmail() != null) {
            tvEmail.setText(getString(R.string.email_label) + " " + user.getEmail());
            tvPassword.setText(getString(R.string.password_label) + " ********");

            // Enable change password
            btnChangePassword.setVisibility(View.VISIBLE);
            btnLogout.setText(getString(R.string.logout));

            // Password reset
            btnChangePassword.setOnClickListener(v -> {
                FirebaseAuth auth = FirebaseAuth.getInstance();
                auth.sendPasswordResetEmail(user.getEmail())
                        .addOnSuccessListener(aVoid ->
                                Toast.makeText(this,
                                        getString(R.string.password_reset_sent, user.getEmail()),
                                        Toast.LENGTH_SHORT).show()
                        )
                        .addOnFailureListener(e ->
                                Toast.makeText(this,
                                        getString(R.string.password_reset_failed, e.getMessage()),
                                        Toast.LENGTH_SHORT).show()
                        );
            });

            // Logout
            btnLogout.setOnClickListener(v -> logout());

        } else {
            // No user logged in → hide change password, show "Login" button
            tvEmail.setText(getString(R.string.email_label) + " -");
            tvPassword.setText(getString(R.string.password_label) + " -");

            btnChangePassword.setVisibility(View.GONE);
            btnLogout.setText(getString(R.string.bt_login));

            btnLogout.setOnClickListener(v -> {
                Intent intent = new Intent(this, LoginActivity.class);
                intent.putExtra("fromPlsLogin", true); // prevent auto redirect
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            });

        }

        // Language selection listener
        spinnerLanguage.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (isFirstLoad) {
                    isFirstLoad = false;
                    return;
                }

                String selectedLang = (position == 1) ? "cn" : "en";
                String currentLang = prefs.getString("language", "en");

                if (!selectedLang.equals(currentLang)) {
                    prefs.edit().putString("language", selectedLang).apply();
                    restartActivity();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void restartActivity() {
        Intent intent = getIntent();
        finish();
        startActivity(intent);
        overridePendingTransition(0, 0);
    }

    private void logout() {
        FirebaseAuth.getInstance().signOut();

        SharedPreferences sp = getSharedPreferences("user_session", MODE_PRIVATE);
        sp.edit().clear().apply();

        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences prefs = newBase.getSharedPreferences("UserPrefs", MODE_PRIVATE);
        String lang = prefs.getString("language", "en");
        Context context = BaseRecipeActivity.setLocale(newBase, lang);
        super.attachBaseContext(context);
    }
}
