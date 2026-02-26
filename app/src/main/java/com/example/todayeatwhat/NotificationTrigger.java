package com.example.todayeatwhat;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.*;

public class NotificationTrigger extends BroadcastReceiver {

    private static final String CHANNEL_ID = "meal_plan_channel";
    private static final List<String> DAYS =
            Arrays.asList("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday");

    @Override
    public void onReceive(Context context, Intent intent) {
        // 🔹 Step 1: Firebase user
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference planRef = db.collection("mealPlans").document(user.getUid());

        // 🔹 Step 2: Determine tomorrow's day name
        Calendar calendar = Calendar.getInstance();
        // Convert Calendar day to our custom list index (Monday=0 ... Sunday=6)
        int todayIndex = calendar.get(Calendar.DAY_OF_WEEK); // 1 = Sunday, 2 = Monday, etc.

        // Map Calendar day to index in DAYS list
        int mappedIndex = (todayIndex + 5) % 7; // shifts so Monday=0
        int tomorrowIndex = (mappedIndex + 1) % 7;
        String tomorrow = DAYS.get(tomorrowIndex);

        // 🔹 Step 3: Fetch meal plan and show notification
        planRef.get().addOnSuccessListener(documentSnapshot -> {
            String mealName = " - ";
            if (documentSnapshot.exists()) {
                Object obj = documentSnapshot.get(tomorrow);
                if (obj instanceof Map) {
                    Map<String, Object> map = (Map<String, Object>) obj;
                    mealName = (String) map.get("name");
                } else if (obj instanceof String) {
                    mealName = (String) obj;
                }
            }
            showNotification(context, tomorrow, mealName);
        });
    }

    private void showNotification(Context context, String day, String mealName) {
        // 🔹 Create notification channel
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Meal Plan Reminder",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription("Daily meal plan reminder");
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }

        // 🔹 Intent → open MealPlanActivity
        Intent notifyIntent = new Intent(context, MealPlanActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                notifyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // 🔹 Build notification
        String title = "Tomorrow eat what?";
        String message = (mealName != null && !mealName.isEmpty() && !mealName.equals(" - "))
                ? "Tomorrow eat: " + mealName
                : "No meal planned for " + day + " 🍽️";

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_app)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        manager.notify(1001, builder.build());
    }
}
