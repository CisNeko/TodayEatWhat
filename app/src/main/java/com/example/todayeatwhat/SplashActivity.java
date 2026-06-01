package com.example.todayeatwhat;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class SplashActivity extends AppCompatActivity {

    private static final long TEXT_DELAY = 500; // delay before text appears
    private static final long SPLASH_DURATION = 3000; // total splash duration

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        ImageView logo = findViewById(R.id.imgLogo);
        TextView flyText = findViewById(R.id.tvFlyText);

        // Delay before showing text
        new Handler().postDelayed(() -> {
            flyText.setVisibility(TextView.VISIBLE);
            Animation scaleAnim = AnimationUtils.loadAnimation(SplashActivity.this, R.anim.scale_up);
            flyText.startAnimation(scaleAnim);
        }, TEXT_DELAY);

        // Move to MainActivity after splash
        new Handler().postDelayed(() -> {
            startActivity(new Intent(SplashActivity.this, MainActivity.class));
            finish();
        }, SPLASH_DURATION);
    }
}