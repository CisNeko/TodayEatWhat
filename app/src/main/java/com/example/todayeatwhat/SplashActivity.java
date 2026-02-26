package com.example.todayeatwhat;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences("user_session", MODE_PRIVATE);
        boolean isGuest = prefs.getBoolean("isGuest", false);
        String uid = prefs.getString("uid", null);

        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();

        Intent intent;

        if (isGuest) {
            // ✅ Guest 用户直接进入主界面
            intent = new Intent(this, MainActivity.class);
        } else if (firebaseUser != null && uid != null) {
            // ✅ 已登录用户（Firebase 已初始化）
            intent = new Intent(this, MainActivity.class);
        } else {
            // ❌ 未登录用户
            intent = new Intent(this, LoginActivity.class);
        }

        startActivity(intent);
        finish();
    }
}
