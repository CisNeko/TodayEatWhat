package com.example.todayeatwhat;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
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

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

public class ProfileActivity extends AppCompatActivity {

    private TextView tvUserName, tvEmail, tvPassword;
    private ImageButton btnEditName;
    private Button btnLogout, btnChangePassword;
    private Spinner spinnerLanguage;
    private SharedPreferences prefs;

    private FirebaseFirestore db;
    private FirebaseUser currentUser;
    private String userDocId; // store user document ID

    private boolean isFirstLoad = true; // Prevent spinner initial trigger

    @SuppressLint("SetTextI18n")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        // Initialize Firebase
        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        // Initialize views
        tvUserName = findViewById(R.id.tvUserName);
        tvEmail = findViewById(R.id.tvEmail);
        tvPassword = findViewById(R.id.tvPassword);
        btnEditName = findViewById(R.id.btnEditName);
        btnLogout = findViewById(R.id.btnLogout);
        btnChangePassword = findViewById(R.id.btnChangePassword);
        spinnerLanguage = findViewById(R.id.spinnerLanguage);

        prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);

        // Restore language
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

        // Load user info
        if (currentUser != null && currentUser.getEmail() != null) {
            loadUserName();
            tvEmail.setText(getString(R.string.email_label) + " " + currentUser.getEmail());
            tvPassword.setText(getString(R.string.password_label) + " ********");

            // Edit name
            btnEditName.setOnClickListener(v -> showEditNameDialog());

            // Change password
            btnChangePassword.setVisibility(View.VISIBLE);
            btnChangePassword.setOnClickListener(v -> sendPasswordResetEmail());

            // Logout
            btnLogout.setText(getString(R.string.logout));
            btnLogout.setOnClickListener(v -> logout());

        } else {
            // Not logged in
            tvEmail.setText(getString(R.string.email_label) + " -");
            tvPassword.setText(getString(R.string.password_label) + " -");
            btnChangePassword.setVisibility(View.GONE);
            btnLogout.setText(getString(R.string.bt_login));
            btnLogout.setOnClickListener(v -> {
                Intent intent = new Intent(this, LoginActivity.class);
                intent.putExtra("fromPlsLogin", true);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            });
        }

        // Spinner language listener
        spinnerLanguage.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (isFirstLoad) { isFirstLoad = false; return; }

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

    // Restart activity to apply language
    private void restartActivity() {
        Intent intent = getIntent();
        finish();
        startActivity(intent);
        overridePendingTransition(0, 0);
    }

    private void logout() {
        FirebaseAuth.getInstance().signOut();
        getSharedPreferences("user_session", MODE_PRIVATE).edit().clear().apply();

        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        String lang = newBase.getSharedPreferences("UserPrefs", MODE_PRIVATE)
                .getString("language", "en");
        Context context = BaseRecipeActivity.setLocale(newBase, lang);
        super.attachBaseContext(context);
    }

    private void showEditNameDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit Name");

        // Pre-fill EditText with current username
        final EditText input = new EditText(this);
        String currentName = tvUserName.getText().toString().replace(getString(R.string.username_label) + " ", "");
        input.setText(currentName);
        input.setSelection(currentName.length()); // move cursor to the end
        input.setHint("Enter new name");

        builder.setView(input);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String newName = input.getText().toString().trim();
            if (!newName.isEmpty()) {
                saveUserName(newName);
            }
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    // Load username from Firestore (query only once)
    private void loadUserName() {
        if (currentUser == null) return;

        db.collection("users")
                .whereEqualTo("userId", currentUser.getUid())
                .limit(1)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.isEmpty()) {
                        DocumentSnapshot doc = snapshot.getDocuments().get(0);
                        userDocId = doc.getId();
                        String name = doc.getString("username");
                        tvUserName.setText(getString(R.string.username_label) + " " +
                                (name != null && !name.isEmpty() ? name : "User"+ currentUser.getUid()));
                    }
                });
    }

    // Save username using stored document ID
    private void saveUserName(String newName) {
        if (currentUser == null || userDocId == null) return;

        db.collection("users")
                .document(userDocId)
                .update("username", newName)
                .addOnSuccessListener(unused -> {
                    tvUserName.setText(getString(R.string.username_label) + " " + newName);
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to update username: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                );
    }

    private void sendPasswordResetEmail() {
        if (currentUser == null || currentUser.getEmail() == null) return;

        FirebaseAuth.getInstance().sendPasswordResetEmail(currentUser.getEmail())
                .addOnSuccessListener(aVoid ->
                        Toast.makeText(this,
                                getString(R.string.password_reset_sent, currentUser.getEmail()),
                                Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e ->
                        Toast.makeText(this,
                                getString(R.string.password_reset_failed, e.getMessage()),
                                Toast.LENGTH_SHORT).show());
    }
}