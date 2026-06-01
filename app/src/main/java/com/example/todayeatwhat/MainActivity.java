package com.example.todayeatwhat;

import android.Manifest;
import android.app.DownloadManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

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

    private static final String PREF_UPDATE = "update_pref";
    private static final String KEY_SKIP_VERSION = "skip_version";
    private static final String KEY_SKIP_DATE = "skip_date";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        NotificationTrigger.scheduleDailyNotification(this);

        SharedPreferences prefs = getSharedPreferences("user_session", MODE_PRIVATE);
        String lang = getSharedPreferences("user_session", MODE_PRIVATE).getString("language", "en");
        setLocale(lang);

        setContentView(R.layout.activity_main);

        tvNotice = findViewById(R.id.tvNotice);
        tvNotice.setSelected(true);

        userId = prefs.getString("uid", null);
        isGuest = prefs.getBoolean("isGuest", false);

        checkAppUpdate();

        if (!isGuest) {
            checkAndRequestPermissions();
            loadExpiringItems();
        }

        setupClickListeners();
    }

    // ================= UPDATE SYSTEM =================
    private void checkAppUpdate() {

        SharedPreferences prefs = getSharedPreferences(PREF_UPDATE, MODE_PRIVATE);

        FirebaseFirestore.getInstance()
                .collection("app_config")
                .document("version")
                .get()
                .addOnSuccessListener(doc -> {

                    if (!doc.exists()) return;

                    int currentVersion = com.example.todayeatwhat.BuildConfig.VERSION_CODE;

                    Object latestObj = doc.get("latestVersion");
                    int latestVersion = parseVersion(latestObj);

                    String url = doc.getString("apkUrl");
                    String msg = doc.getString("message");
                    boolean force = Boolean.TRUE.equals(doc.getBoolean("forceUpdate"));

                    Log.d("UPDATE", "current=" + currentVersion + " latest=" + latestVersion);

                    if (latestVersion <= currentVersion) return;

                    if (force) {
                        showForceUpdate(url, msg);
                        return;
                    }

                    if (shouldSkipToday(prefs, latestVersion)) return;

                    showUpdate(url, msg, latestVersion, prefs);
                });
    }

    private int parseVersion(Object obj) {
        if (obj instanceof Long) return ((Long) obj).intValue();
        if (obj instanceof Double) return ((Double) obj).intValue();
        if (obj instanceof String) {
            try {
                return Integer.parseInt((String) obj);
            } catch (Exception e) {
                return 0;
            }
        }
        return 0;
    }

    // ================= UPDATE UI =================
    private void showUpdate(String url, String msg, int version, SharedPreferences prefs) {

        if (isFinishing() || isDestroyed()) return;

        View view = getLayoutInflater().inflate(R.layout.dialog_update, null);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(view)
                .setCancelable(true)
                .create();

        TextView tv = view.findViewById(R.id.tvMessage);
        tv.setText((msg != null ? msg : getString(R.string.update_message)) + "\n" + getString(R.string.version) + ": " + version);

        view.findViewById(R.id.btnUpdate).setOnClickListener(v -> {
            dialog.dismiss();
            downloadApk(url);
        });

        view.findViewById(R.id.btnLater).setOnClickListener(v -> dialog.dismiss());

        view.findViewById(R.id.btnDontAsk).setOnClickListener(v -> {
            dialog.dismiss();
            prefs.edit()
                    .putInt(KEY_SKIP_VERSION, version)
                    .putLong(KEY_SKIP_DATE, System.currentTimeMillis())
                    .apply();
        });

        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    private void showForceUpdate(String url, String msg) {

        if (isFinishing() || isDestroyed()) return;

        View view = getLayoutInflater().inflate(R.layout.dialog_update, null);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(view)
                .setCancelable(false)
                .create();

        TextView tv = view.findViewById(R.id.tvMessage);
        tv.setText(msg != null ? msg : "Please update to continue");

        view.findViewById(R.id.btnUpdate).setOnClickListener(v -> {
            dialog.dismiss();
            downloadApk(url);
        });

        view.findViewById(R.id.btnLater).setVisibility(View.GONE);
        view.findViewById(R.id.btnDontAsk).setVisibility(View.GONE);

        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    private boolean shouldSkipToday(SharedPreferences prefs, int version) {

        long last = prefs.getLong(KEY_SKIP_DATE, 0);
        int skipVersion = prefs.getInt(KEY_SKIP_VERSION, -1);

        long oneDay = 24 * 60 * 60 * 1000;

        return (System.currentTimeMillis() - last < oneDay)
                && skipVersion == version;
    }

    // ================= DOWNLOAD =================
    private void downloadApk(String url) {

        if (url == null || url.isEmpty()) return;

        Log.d("UPDATE", "download url=" + url);

        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        startActivity(intent);

        Toast.makeText(this, "Downloading...", Toast.LENGTH_SHORT).show();
    }

    // ================= NAVIGATION =================
    private void setupClickListeners() {
        // Quick mapping for card redirects
        setCardJump(R.id.cardViewRecipe, ViewRecipeActivity.class);
        setCardJump(R.id.cardAddRecipe, AddRecipeActivity.class);
        //setCardJump(R.id.cardMealPlan, MealPlanActivity.class);
        setCardJump(R.id.cardMealPlan, CalendarActivity.class);
        setCardJump(R.id.cardWheel, WheelActivity.class);

        // Image Buttons
        findViewById(R.id.btnFridge).setOnClickListener(v -> startActivity(new Intent(this, FridgeActivity.class)));
        findViewById(R.id.btnProfile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
    }

    private void setCardJump(int id, Class<?> activityClass) {
        findViewById(id).setOnClickListener(v -> startActivity(new Intent(this, activityClass)));
    }

    // ================= FRIDGE =================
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

    // ================= PERMISSIONS =================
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

    // ================= SESSION =================
    @Override
    protected void onStart() {
        super.onStart();
        if (!isGuest && FirebaseAuth.getInstance().getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        }
    }

    // ================= LANGUAGE =================
    private void setLocale(String lang) {
        Locale locale = new Locale(lang);
        Locale.setDefault(locale);
        Configuration config = getResources().getConfiguration();
        config.setLocale(locale);
        getResources().updateConfiguration(config, getResources().getDisplayMetrics());
    }
}