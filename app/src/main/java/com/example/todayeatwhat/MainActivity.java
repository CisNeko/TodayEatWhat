package com.example.todayeatwhat;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private String userId;
    private boolean isGuest;
    private TextView tvNotice;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 1. Setup Language
        SharedPreferences prefs = getSharedPreferences("user_session", MODE_PRIVATE);
        String lang = getSharedPreferences("UserPrefs", MODE_PRIVATE).getString("language", "en");
        setLocale(lang);

        setContentView(R.layout.activity_main);

        // 2. Initialize UI & Data
        tvNotice = findViewById(R.id.tvNotice);
        tvNotice.setSelected(true);

        userId = prefs.getString("uid", null);
        isGuest = prefs.getBoolean("isGuest", false);

        if (!isGuest) {
            checkAndRequestPermissions();
            loadExpiringItems();
        }

        setupClickListeners();
    }

    private void setupClickListeners() {
        // Quick mapping for card redirects
        setCardJump(R.id.cardViewRecipe, ViewRecipeActivity.class);
        setCardJump(R.id.cardAddRecipe, AddRecipeActivity.class);
        setCardJump(R.id.cardMealPlan, MealPlanActivity.class);
        setCardJump(R.id.cardWheel, WheelActivity.class);

        // Image Buttons
        findViewById(R.id.btnFridge).setOnClickListener(v -> startActivity(new Intent(this, FridgeActivity.class)));
        findViewById(R.id.btnProfile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
    }

    private void setCardJump(int id, Class<?> activityClass) {
        findViewById(id).setOnClickListener(v -> startActivity(new Intent(this, activityClass)));
    }

    private void setLocale(String lang) {
        Locale locale = new Locale(lang);
        Locale.setDefault(locale);
        Configuration config = getResources().getConfiguration();
        config.setLocale(locale);
        getResources().updateConfiguration(config, getResources().getDisplayMetrics());
    }

    private void loadExpiringItems() {
        FirebaseFirestore.getInstance().collection("fridgeItems")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    long now = System.currentTimeMillis();
                    long fiveDays = 5L * 24 * 60 * 60 * 1000;
                    StringBuilder notice = new StringBuilder();

                    for (DocumentSnapshot doc : snapshot) {
                        FridgeItem item = doc.toObject(FridgeItem.class);
                        if (item != null && item.getBestBeforeDate() > 0 && item.getUseTime() > 0) {
                            if ((item.getBestBeforeDate() - now) < fiveDays) {
                                notice.append(item.getName()).append("、");
                            }
                        }
                    }

                    if (notice.length() > 0) {
                        notice.deleteCharAt(notice.length() - 1);
                        tvNotice.setText(getString(R.string.notice_expiring) + " " + notice);
                    } else {
                        tvNotice.setText(getString(R.string.notice_fresh));
                    }
                })
                .addOnFailureListener(e -> Log.e("MainActivity", "Load failed", e));
    }

    private void checkAndRequestPermissions() {
        String[] perms = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                ? new String[]{Manifest.permission.READ_MEDIA_IMAGES}
                : new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE};

        List<String> needed = new ArrayList<>();
        for (String p : perms) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) needed.add(p);
        }

        if (!needed.isEmpty()) ActivityCompat.requestPermissions(this, needed.toArray(new String[0]), 1001);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!isGuest && FirebaseAuth.getInstance().getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        }
    }
}