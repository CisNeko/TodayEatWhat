package com.example.todayeatwhat;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class ProfileActivity extends AppCompatActivity {

    private TextView tvUserName, tvEmail;
    private Button btnLogout, btnChangePassword;
    private Spinner spinnerLanguage;
    private SharedPreferences prefs;
    private FirebaseFirestore db;
    private FirebaseUser currentUser;
    private String userDocId;

    @SuppressLint("SetTextI18n")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        // 1. Init Firebase & Views
        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();
        prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);

        tvUserName = findViewById(R.id.tvUserName);
        tvEmail = findViewById(R.id.tvEmail);
        btnLogout = findViewById(R.id.btnLogout);
        btnChangePassword = findViewById(R.id.btnChangePassword);
        spinnerLanguage = findViewById(R.id.spinnerLanguage);

        // 2. Initial UI State
        setupUI();

        // 3. Listeners
        findViewById(R.id.btnBack).setOnClickListener(v -> {
            Intent intent = new Intent(ProfileActivity.this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });
        findViewById(R.id.btnEditName).setOnClickListener(v -> showEditNameDialog());
    }

    private void setupUI() {
        // Restore language selection without triggering the listener
        spinnerLanguage.setSelection(prefs.getString("language", "en").equals("cn") ? 1 : 0, false);

        if (currentUser != null) {
            loadUserName();
            tvEmail.setText(getString(R.string.email_label) + " " + currentUser.getEmail());
            btnChangePassword.setOnClickListener(v -> sendPasswordResetEmail());
            btnLogout.setText(getString(R.string.logout));
            btnLogout.setOnClickListener(v -> logout());
        } else {
            tvEmail.setText(getString(R.string.email_label) + " -");
            btnChangePassword.setVisibility(View.GONE);
            btnLogout.setText(getString(R.string.bt_login));
            btnLogout.setOnClickListener(v -> {
                startActivity(new Intent(this, LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            });
        }

        spinnerLanguage.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                String newLang = (pos == 1) ? "cn" : "en";
                if (!newLang.equals(prefs.getString("language", "en"))) {
                    prefs.edit().putString("language", newLang).apply();
                    recreate(); // Use system recreate() for simpler activity restart
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> p) {}
        });
    }

    private void loadUserName() {
        db.collection("users").whereEqualTo("userId", currentUser.getUid()).limit(1).get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.isEmpty()) {
                        userDocId = snapshot.getDocuments().get(0).getId();
                        String name = snapshot.getDocuments().get(0).getString("username");
                        tvUserName.setText(getString(R.string.username_label) + " " + (name != null ? name : "User"));
                    }
                });
    }

    private void showEditNameDialog() {
        EditText input = new EditText(this);
        new AlertDialog.Builder(this)
                .setTitle(R.string.bt_edit)
                .setView(input)
                .setPositiveButton(R.string.bt_confirm, (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty()) updateNameInFirestore(name);
                })
                .setNegativeButton(R.string.bt_cancel, null)
                .show();
    }

    private void updateNameInFirestore(String name) {
        if (userDocId == null) return;
        db.collection("users").document(userDocId).update("username", name)
                .addOnSuccessListener(v -> tvUserName.setText(getString(R.string.username_label) + " " + name));
    }

    private void logout() {
        FirebaseAuth.getInstance().signOut();
        getSharedPreferences("user_session", MODE_PRIVATE).edit().clear().apply();
        startActivity(new Intent(this, LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    private void sendPasswordResetEmail() {
        FirebaseAuth.getInstance().sendPasswordResetEmail(currentUser.getEmail())
                .addOnSuccessListener(v -> Toast.makeText(this, R.string.password_reset_sent, Toast.LENGTH_SHORT).show());
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        String lang = newBase.getSharedPreferences("UserPrefs", MODE_PRIVATE).getString("language", "en");
        super.attachBaseContext(BaseRecipeActivity.setLocale(newBase, lang));
    }
}