package com.example.todayeatwhat;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.Locale;
import android.content.res.Configuration;

public class MainActivity extends AppCompatActivity {

    MaterialCardView cardViewRecipe, cardAddRecipe, cardMealPlan, cardWheel;
    private boolean isGuest = false;
    private String userId;

    /** ✅ Define this method BEFORE onCreate() so it's visible when called */
    private void setLocale(String lang) {
        Locale locale = new Locale(lang);
        Locale.setDefault(locale);
        Configuration config = getResources().getConfiguration();
        config.setLocale(locale);
        getResources().updateConfiguration(config, getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SharedPreferences prefsLang = getSharedPreferences("UserPrefs", MODE_PRIVATE);
        String lang = prefsLang.getString("language", "en");
        setLocale(lang); // set app language
        setContentView(R.layout.activity_main);

        TextView tvNotice = findViewById(R.id.tvNotice);
        tvNotice.setSelected(true); // ✅ 开启跑马灯效果

        // 获取用户信息
        SharedPreferences prefs = getSharedPreferences("user_session", MODE_PRIVATE);
        userId = prefs.getString("uid", null);
        isGuest = prefs.getBoolean("isGuest", false);

        if (!isGuest) {
            loadExpiringItems(userId);
        }

        // 初始化卡片
        cardViewRecipe = findViewById(R.id.cardViewRecipe);
        cardAddRecipe = findViewById(R.id.cardAddRecipe);
        cardMealPlan = findViewById(R.id.cardMealPlan);
        cardWheel = findViewById(R.id.cardWheel);

        ImageButton btnFridge = findViewById(R.id.btnFridge);
        ImageButton btnProfile = findViewById(R.id.btnProfile);

        btnFridge.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, FridgeActivity.class));
        });

        btnProfile.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, ProfileActivity.class));
        });

        // 🔸 卡片跳转
        cardViewRecipe.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, ViewRecipeActivity.class)));

        cardAddRecipe.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, AddRecipeActivity.class)));

        cardMealPlan.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, MealPlanActivity.class)));

        cardWheel.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, WheelActivity.class)));
    }

    @Override
    protected void onStart() {
        super.onStart();

        // 🔸if no guest check FirebaseAuth
        if (!isGuest) {
            FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
            if (currentUser == null) {
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            }
        }
    }

    /** 加载即将过期食材 */
    private void loadExpiringItems(String userId) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("fridgeItems")
                .whereEqualTo("userId", userId)  // ✅ 按用户过滤
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    long now = System.currentTimeMillis();
                    long fiveDays = 5L * 24 * 60 * 60 * 1000; // 5天毫秒数
                    StringBuilder notice = new StringBuilder();

                    for (DocumentSnapshot doc : querySnapshot) {
                        FridgeItem item = doc.toObject(FridgeItem.class);
                        if (item != null && item.getBestBeforeDate() > 0) {
                            long quantity = item.getUseTime();
                            long exp = item.getBestBeforeDate() - now;
                            if (quantity > 0 && exp < fiveDays) {
                                notice.append(item.getName()).append("、");
                            }
                        }
                    }

                    TextView tvNotice = findViewById(R.id.tvNotice);
                    if (notice.length() > 0) {
                        notice.deleteCharAt(notice.length() - 1);
                        tvNotice.setText(getString(R.string.notice_expiring) + notice);
                    } else {
                        tvNotice.setText(getString(R.string.notice_fresh));
                    }
                    tvNotice.setSelected(true); // ✅ 开启跑马灯
                })
                .addOnFailureListener(e -> Log.e("MainActivity", "load failed", e));
    }

}
