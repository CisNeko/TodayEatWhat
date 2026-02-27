package com.example.todayeatwhat;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class FridgeDialogHelper {
    public static final int IMAGE_PICK_CODE = 2001;
    public static TextView currentImageBtnReference;
    private static final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

    /**
     * ✅ ADD DIALOG
     */
    public static void showAddDialog(Activity activity, String section, String userId, FirebaseFirestore db, String ingredientName, int initialUseTime, Runnable onSuccess) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(activity.getString(R.string.item_add));

        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(60, 40, 60, 20);

        final EditText nameInput = new EditText(activity);
        nameInput.setHint(activity.getString(R.string.item_name));
        if (ingredientName != null) nameInput.setText(ingredientName);
        layout.addView(nameInput);

        // --- Purchase Date (Defaults to Today) ---
        final long[] purchaseDate = {System.currentTimeMillis()};
        final TextView tvPurchase = createDateTextView(activity, activity.getString(R.string.item_purchase) + ": " + sdf.format(new Date(purchaseDate[0])));
        tvPurchase.setOnClickListener(v -> pickDate(activity, purchaseDate, tvPurchase, activity.getString(R.string.item_purchase)));
        layout.addView(tvPurchase);

        // --- Best Before Date ---
        final long[] bestBeforeDate = {0};
        final TextView tvBBD = createDateTextView(activity, activity.getString(R.string.item_bbd) + ": - ");
        tvBBD.setOnClickListener(v -> pickDate(activity, bestBeforeDate, tvBBD, activity.getString(R.string.item_bbd)));
        layout.addView(tvBBD);

        // --- Image Picker Trigger ---
        final TextView btnImg = new TextView(activity);
        btnImg.setText("📷 " + activity.getString(R.string.item_image));
        btnImg.setPadding(0, 30, 0, 30);
        btnImg.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*");
            activity.startActivityForResult(intent, IMAGE_PICK_CODE);
        });
        layout.addView(btnImg);

        builder.setView(layout);
        builder.setPositiveButton(activity.getString(R.string.bt_save), (d, w) -> {
            String name = nameInput.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(activity, R.string.enter_ingredients, Toast.LENGTH_SHORT).show();
                return;
            }

            String tempUri = activity.getSharedPreferences("TempPrefs", Context.MODE_PRIVATE).getString("lastUri", null);
            String fileName = null;
            if (tempUri != null) {
                fileName = BaseRecipeActivity.saveToInternalGallery(activity, Uri.parse(tempUri), name);
                activity.getSharedPreferences("TempPrefs", Context.MODE_PRIVATE).edit().clear().apply();
            }

            // Save item with purchaseDate
            FridgeItem item = new FridgeItem(null, name, 0, bestBeforeDate[0], purchaseDate[0], section, userId);
            item.setUseTime(initialUseTime);
            item.setImageUri(fileName);

            db.collection("fridgeItems").add(item).addOnSuccessListener(doc -> onSuccess.run());
        });
        builder.setNegativeButton(activity.getString(R.string.bt_cancel), null);
        builder.show();
    }

    /**
     * ✅ EDIT DIALOG
     */
    public static void showEditDialog(Activity activity, FridgeItem item, FirebaseFirestore db, Runnable onSuccess) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(activity.getString(R.string.item_edit));

        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(60, 40, 60, 20);

        // 1. Name Input
        final EditText nameInput = new EditText(activity);
        nameInput.setText(item.getName());
        layout.addView(nameInput);

        // 2. Purchase Date
        final long[] purchaseDate = {item.getPurchaseDate() > 0 ? item.getPurchaseDate() : System.currentTimeMillis()};
        final TextView tvPurchase = createDateTextView(activity, activity.getString(R.string.item_purchase) + ": " + sdf.format(new Date(purchaseDate[0])));
        tvPurchase.setOnClickListener(v -> pickDate(activity, purchaseDate, tvPurchase, activity.getString(R.string.item_purchase)));
        layout.addView(tvPurchase);

        // 3. Best Before Date
        final long[] bestBeforeDate = {item.getBestBeforeDate()};
        String bbdString = bestBeforeDate[0] > 0 ? sdf.format(new Date(bestBeforeDate[0])) : "-";
        final TextView tvBBD = createDateTextView(activity, activity.getString(R.string.item_bbd) + ": " + bbdString);
        tvBBD.setOnClickListener(v -> pickDate(activity, bestBeforeDate, tvBBD, activity.getString(R.string.item_bbd)));
        layout.addView(tvBBD);

        // 4. Dynamic Image Text
        final TextView btnImg = new TextView(activity);
        // Initial display logic
        String imgDisplayText = (item.getImageUri() != null && !item.getImageUri().isEmpty())
                ? item.getImageUri()
                : activity.getString(R.string.item_image);

        btnImg.setText("📷 " + imgDisplayText);
        btnImg.setPadding(0, 30, 0, 30);
        btnImg.setTextSize(16);

        btnImg.setOnClickListener(v -> {
            // ✅ Store this view so FridgeActivity can find it in onActivityResult
            currentImageBtnReference = btnImg;

            Intent intent = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*");
            activity.startActivityForResult(intent, IMAGE_PICK_CODE);
        });
        layout.addView(btnImg);

        builder.setView(layout);

        // 5. Save Logic
        builder.setPositiveButton(activity.getString(R.string.bt_save), (d, w) -> {
            String name = nameInput.getText().toString().trim();
            if (name.isEmpty()) return;

            // Retrieve the URI saved by FridgeActivity
            String tempUri = activity.getSharedPreferences("TempPrefs", Context.MODE_PRIVATE).getString("lastUri", null);
            if (tempUri != null) {
                // Save the actual file and get new filename
                String fileName = BaseRecipeActivity.saveToInternalGallery(activity, Uri.parse(tempUri), name);
                item.setImageUri(fileName);
                // Clear temp storage
                activity.getSharedPreferences("TempPrefs", Context.MODE_PRIVATE).edit().clear().apply();
            }

            item.setName(name);
            item.setPurchaseDate(purchaseDate[0]);
            item.setBestBeforeDate(bestBeforeDate[0]);

            db.collection("fridgeItems").document(item.getId())
                    .set(item)
                    .addOnSuccessListener(unused -> {
                        currentImageBtnReference = null; // Clear reference
                        onSuccess.run();
                    });
        });

        builder.setNegativeButton(activity.getString(R.string.bt_cancel), (d, w) -> currentImageBtnReference = null);
        builder.show();
    }

    private static TextView createDateTextView(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setPadding(10, 30, 10, 30);
        tv.setTextSize(16);
        return tv;
    }

    private static void pickDate(Context context, long[] targetDate, TextView tv, String label) {
        Calendar cal = Calendar.getInstance();
        if (targetDate[0] > 0) cal.setTimeInMillis(targetDate[0]);

        new DatePickerDialog(context, (view, year, month, day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day);
            targetDate[0] = selected.getTimeInMillis();
            tv.setText(label + ": " + sdf.format(selected.getTime()));
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }
}