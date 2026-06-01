package com.example.todayeatwhat;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

public class TodayEatWhat extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // Day Mode
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
    }
}
