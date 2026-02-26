package com.example.todayeatwhat;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

import androidx.annotation.NonNull;

import com.bumptech.glide.Glide;

public class FridgeDialogHelper {

    public static final int IMAGE_PICK_CODE = 2001;

    /** Add Ingredient Dialog */
    public static void showAddDialog(Activity activity, String section, String userId,
                                     FirebaseFirestore db, String ingredientName,
                                     int initialUseTime, Runnable onSuccess) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(activity.getString(R.string.item_add));

        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);

        // Name
        final EditText inputName = new EditText(activity);
        inputName.setHint(activity.getString(R.string.item_name));
        if (ingredientName != null && !ingredientName.isEmpty()) inputName.setText(ingredientName);
        layout.addView(inputName);

        // Price
        final EditText inputPrice = new EditText(activity);
        inputPrice.setHint(activity.getString(R.string.item_price));
        inputPrice.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        layout.addView(inputPrice);

        // Image picker
        final ImageView imagePreview = new ImageView(activity);
        imagePreview.setAdjustViewBounds(true);
        imagePreview.setMaxHeight(300);
        imagePreview.setPadding(0, 20, 0, 20);
        layout.addView(imagePreview);

        final TextView btnSelectImage = new TextView(activity);
        btnSelectImage.setText("📷 ingredient image");
        btnSelectImage.setPadding(0, 10, 0, 10);
        layout.addView(btnSelectImage);

        final Uri[] selectedImageUri = {null};
        btnSelectImage.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK);
            intent.setType("image/*");
            activity.startActivityForResult(intent, IMAGE_PICK_CODE);
        });

        // Best Before Date
        final TextView tvBestBefore = new TextView(activity);
        tvBestBefore.setText(activity.getString(R.string.item_bbd) + ": - ");
        tvBestBefore.setPadding(0, 20, 0, 20);
        layout.addView(tvBestBefore);

        final long[] bestBeforeDate = {0};
        tvBestBefore.setOnClickListener(v -> pickDate(activity, bestBeforeDate, tvBestBefore, activity.getString(R.string.item_bbd)));

        // Purchase Date
        final TextView tvPurchaseDate = new TextView(activity);
        tvPurchaseDate.setText(activity.getString(R.string.item_purchase) + ": - ");
        tvPurchaseDate.setPadding(0, 20, 0, 20);
        layout.addView(tvPurchaseDate);

        final long[] purchaseDate = {System.currentTimeMillis()};
        tvPurchaseDate.setOnClickListener(v -> pickDate(activity, purchaseDate, tvPurchaseDate, activity.getString(R.string.item_purchase)));

        builder.setView(layout);

        builder.setPositiveButton(activity.getString(R.string.bt_add), (dialog, which) -> {
            String name = inputName.getText().toString().trim();
            String priceStr = inputPrice.getText().toString().trim();
            double price = priceStr.isEmpty() ? 0.0 : Double.parseDouble(priceStr);

            if (name.isEmpty()) {
                Toast.makeText(activity, activity.getString(R.string.enter_ingredients), Toast.LENGTH_SHORT).show();
                return;
            }

            FridgeItem item = new FridgeItem(null, name, price, bestBeforeDate[0], purchaseDate[0], section, userId);
            item.setUseTime(initialUseTime);

            // Load selected image URI from temp SharedPreferences
            SharedPreferences tempPrefs = activity.getSharedPreferences("TempFridgeImage", Context.MODE_PRIVATE);
            String imageUriStr = tempPrefs.getString("lastUri", null);
            if (imageUriStr != null) {
                selectedImageUri[0] = Uri.parse(imageUriStr);
                item.setImageUri(selectedImageUri[0].toString());
                tempPrefs.edit().remove("lastUri").apply();
            }

            // Save to Firestore
            db.collection("fridgeItems")
                    .add(item)
                    .addOnSuccessListener(doc -> {
                        item.setId(doc.getId());

                        // Persist image URI locally
                        if (item.getImageUri() != null) {
                            SharedPreferences prefs = activity.getSharedPreferences("FridgePrefs", Context.MODE_PRIVATE);
                            prefs.edit().putString("image_" + item.getId(), item.getImageUri()).apply();
                        }

                        onSuccess.run();
                    })
                    .addOnFailureListener(e ->
                            Toast.makeText(activity, activity.getString(R.string.save_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                    );
        });

        builder.setNegativeButton(activity.getString(R.string.bt_cancel), null);
        builder.show();
    }

    /** Edit Ingredient Dialog */
    public static void showEditDialog(Context activity, FridgeItem item, FirebaseFirestore db, Runnable onSuccess) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(activity.getString(R.string.item_edit));

        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);

        // Name
        final EditText inputName = new EditText(activity);
        inputName.setText(item.getName());
        layout.addView(inputName);

        // Price
        final EditText inputPrice = new EditText(activity);
        inputPrice.setText(String.valueOf(item.getPrice()));
        inputPrice.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        layout.addView(inputPrice);

        // Image picker
        final ImageView imagePreview = new ImageView(activity);
        imagePreview.setAdjustViewBounds(true);
        imagePreview.setMaxHeight(300);
        imagePreview.setPadding(0, 20, 0, 20);
        layout.addView(imagePreview);

        final TextView btnSelectImage = new TextView(activity);
        btnSelectImage.setText("📷 ingredient image");
        btnSelectImage.setPadding(0, 10, 0, 10);
        layout.addView(btnSelectImage);

        final Uri[] selectedImageUri = {null};

        // Load saved image
        SharedPreferences prefs = activity.getSharedPreferences("FridgePrefs", Context.MODE_PRIVATE);
        String savedUri = prefs.getString("image_" + item.getId(), null);
        if (savedUri != null) {
            selectedImageUri[0] = Uri.parse(savedUri);
            Glide.with(activity).load(selectedImageUri[0]).into(imagePreview);
        }

        btnSelectImage.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK);
            intent.setType("image/*");
            if (activity instanceof Activity) {
                ((Activity) activity).startActivityForResult(intent, IMAGE_PICK_CODE);
            }
        });

        // Best Before Date
        final TextView tvBestBefore = new TextView(activity);
        tvBestBefore.setPadding(0, 20, 0, 20);
        layout.addView(tvBestBefore);

        final long[] bestBeforeDate = {item.getBestBeforeDate()};
        if (bestBeforeDate[0] > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            tvBestBefore.setText(activity.getString(R.string.item_bbd) + sdf.format(new Date(bestBeforeDate[0])));
        } else {
            tvBestBefore.setText(activity.getString(R.string.item_bbd) + ": - ");
        }

        tvBestBefore.setOnClickListener(v -> pickDate(activity, bestBeforeDate, tvBestBefore, activity.getString(R.string.item_bbd)));

        // Purchase Date
        final TextView tvPurchaseDate = new TextView(activity);
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        tvPurchaseDate.setText(activity.getString(R.string.item_purchase) + sdf.format(new Date(item.getPurchaseDate())));
        tvPurchaseDate.setPadding(0, 20, 0, 20);
        layout.addView(tvPurchaseDate);

        final long[] purchaseDate = {item.getPurchaseDate()};
        tvPurchaseDate.setOnClickListener(v -> pickDate(activity, purchaseDate, tvPurchaseDate, activity.getString(R.string.item_purchase)));

        builder.setView(layout);

        builder.setPositiveButton(activity.getString(R.string.bt_save), (dialog, which) -> {
            String newName = inputName.getText().toString().trim();
            String priceStr = inputPrice.getText().toString().trim();
            double newPrice = priceStr.isEmpty() ? 0.0 : Double.parseDouble(priceStr);

            if (newName.isEmpty()) {
                Toast.makeText(activity, activity.getString(R.string.enter_ingredients), Toast.LENGTH_SHORT).show();
                return;
            }

            item.setName(newName);
            item.setPrice(newPrice);
            item.setBestBeforeDate(bestBeforeDate[0]);
            item.setPurchaseDate(purchaseDate[0]);

            // Load selected image URI from temp SharedPreferences
            SharedPreferences tempPrefs = activity.getSharedPreferences("TempFridgeImage", Context.MODE_PRIVATE);
            String imageUriStr = tempPrefs.getString("lastUri", null);
            if (imageUriStr != null) {
                selectedImageUri[0] = Uri.parse(imageUriStr);
                item.setImageUri(selectedImageUri[0].toString());
                tempPrefs.edit().remove("lastUri").apply();

                // Persist image
                prefs.edit().putString("image_" + item.getId(), item.getImageUri()).apply();
            }

            db.collection("fridgeItems").document(item.getId())
                    .set(item)
                    .addOnSuccessListener(unused -> onSuccess.run())
                    .addOnFailureListener(e -> Toast.makeText(activity, activity.getString(R.string.save_failed, e.getMessage()), Toast.LENGTH_SHORT).show());
        });

        builder.setNegativeButton(activity.getString(R.string.bt_cancel), null);
        builder.show();
    }

    /** Common date picker */
    private static void pickDate(Context context, long[] targetDate, TextView tv, String label) {
        Calendar calendar = Calendar.getInstance();
        if (targetDate[0] > 0) calendar.setTimeInMillis(targetDate[0]);

        DatePickerDialog dialog = new DatePickerDialog(context,
                (view, year, month, dayOfMonth) -> {
                    Calendar selected = Calendar.getInstance();
                    selected.set(year, month, dayOfMonth, 0, 0, 0);
                    targetDate[0] = selected.getTimeInMillis();
                    tv.setText(label + ": " + year + "-" + (month + 1) + "-" + dayOfMonth);
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH));
        dialog.show();
    }
}
