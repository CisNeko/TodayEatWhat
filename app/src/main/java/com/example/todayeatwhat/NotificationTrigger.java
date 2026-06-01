package com.example.todayeatwhat;

import android.app.AlarmManager;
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
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

public class NotificationTrigger extends BroadcastReceiver {

    private static final String CHANNEL_ID = "meal_plan_channel";
    private static final List<String> DAYS = Arrays.asList(
            "Monday", "Tuesday", "Wednesday", "Thursday",
            "Friday", "Saturday", "Sunday"
    );

    @Override
    public void onReceive(Context context, Intent intent) {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // 🔹 Get tomorrow day name
        Calendar calendar = Calendar.getInstance();
        int todayIndex = calendar.get(Calendar.DAY_OF_WEEK); // 1=Sunday
        int mappedIndex = (todayIndex + 5) % 7; // Monday=0
        String tomorrow = DAYS.get((mappedIndex + 1) % 7);

        // 🔹 Fetch meal
        db.collection("mealPlans")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(doc -> {

                    String mealName = null;

                    if (doc.exists()) {
                        Object obj = doc.get(tomorrow);

                        if (obj instanceof Map) {
                            mealName = (String) ((Map<?, ?>) obj).get("name");
                        } else if (obj instanceof String) {
                            mealName = (String) obj;
                        }
                    }

                    // Only notify if valid
                    if (isValidMeal(mealName)) {
                        showNotification(context, mealName);
                    }
                });
    }

    private boolean isValidMeal(String mealName) {
        return mealName != null &&
                !mealName.trim().isEmpty() &&
                !mealName.equals(" - ");
    }

    private void showNotification(Context context, String mealName) {

        // 🔹 Create channel (only once needed, but safe here)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Meal Plan Reminder",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            NotificationManager manager =
                    context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }

        // 🔹 Open app when clicked
        Intent intent = new Intent(context, MealPlanActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // 🔹 Build notification
        String message = "Tomorrow eat: " + mealName;

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle("Tomorrow eat what?")
                        .setContentText(message)
                        .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                        .setContentIntent(pendingIntent)
                        .setAutoCancel(true)
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT);

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        if (manager != null) {
            manager.notify(1001, builder.build());
        }
    }

    public static void scheduleDailyNotification(Context context) {

        Intent intent = new Intent(context, NotificationTrigger.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 17);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);

        if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1);
        }

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        if (alarmManager != null) {
            alarmManager.setRepeating(
                    AlarmManager.RTC_WAKEUP,
                    calendar.getTimeInMillis(),
                    AlarmManager.INTERVAL_DAY,
                    pendingIntent
            );
        }
    }
}