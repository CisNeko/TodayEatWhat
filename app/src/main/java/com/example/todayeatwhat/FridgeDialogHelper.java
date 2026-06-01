package com.example.todayeatwhat;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.common.reflect.TypeToken;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.gson.Gson;

import java.lang.reflect.Type;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;

public class FridgeDialogHelper {

    public static final int IMAGE_PICK_CODE = 2001;
    public static TextView currentImageBtnReference;
    private static final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private static final String PREF_GUEST_DATA = "guest_fridge_data";
    public static void showAddDialog(Activity activity, String section, String userId,
                                     FirebaseFirestore db, String ingredientName,
                                     int initialUseTime, Runnable onSuccess) {

        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(activity.getString(R.string.item_add));

        LinearLayout layout = createVerticalLayout(activity);

        // =========================
        // NAME (REQUIRED)
        // =========================
        EditText nameInput = new EditText(activity);
        nameInput.setHint(activity.getString(R.string.item_name));
        if (ingredientName != null) nameInput.setText(ingredientName);
        layout.addView(nameInput);

        // =========================
        // PRICE (OPTIONAL)
        // =========================
        EditText priceInput = new EditText(activity);
        priceInput.setHint("Price (optional)");
        priceInput.setInputType(InputType.TYPE_CLASS_NUMBER |
                InputType.TYPE_NUMBER_FLAG_DECIMAL);
        layout.addView(priceInput);

        // =========================
        // PURCHASE DATE
        // =========================
        final long[] purchaseDate = {System.currentTimeMillis()};

        TextView tvPurchase = createDateTextView(
                activity,
                activity.getString(R.string.item_purchase)
                        + ": " + sdf.format(new Date(purchaseDate[0]))
        );

        tvPurchase.setOnClickListener(v ->
                pickDate(activity, purchaseDate, tvPurchase,
                        activity.getString(R.string.item_purchase))
        );

        layout.addView(tvPurchase);

        // =========================
        // BEST BEFORE DATE
        // =========================
        final long[] bestBeforeDate = {0};

        TextView tvBBD = createDateTextView(
                activity,
                activity.getString(R.string.item_bbd) + ": -"
        );

        tvBBD.setOnClickListener(v ->
                pickDate(activity, bestBeforeDate, tvBBD,
                        activity.getString(R.string.item_bbd))
        );

        layout.addView(tvBBD);

        // =========================
        // IMAGE PICKER
        // =========================
        TextView btnImg = new TextView(activity);
        btnImg.setText("📷 " + activity.getString(R.string.item_image));
        btnImg.setPadding(0, 30, 0, 30);
        btnImg.setGravity(Gravity.CENTER_VERTICAL);
        btnImg.setTextSize(16);

        btnImg.setOnClickListener(v -> {
            currentImageBtnReference = btnImg;
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            activity.startActivityForResult(intent, IMAGE_PICK_CODE);
        });

        layout.addView(btnImg);

        builder.setView(layout);

        // =========================
        // DIALOG BUTTONS
        // =========================
        AlertDialog dialog = builder
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", (d, which) -> d.dismiss())
                .create();

        dialog.setOnShowListener(dlg -> {

            Button saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);

            saveBtn.setOnClickListener(v -> {

                String name = nameInput.getText().toString().trim();
                String priceStr = priceInput.getText().toString().trim();

                // =========================
                // VALIDATION (NAME REQUIRED)
                // =========================
                if (name.isEmpty()) {
                    nameInput.setError("Please enter ingredient name");
                    nameInput.requestFocus();
                    return;
                }

                // =========================
                // PRICE OPTIONAL
                // =========================
                Double price = null;

                if (!priceStr.isEmpty()) {
                    try {
                        price = Double.parseDouble(priceStr);

                        if (price < 0) {
                            priceInput.setError("Price cannot be negative");
                            priceInput.requestFocus();
                            return;
                        }

                    } catch (NumberFormatException e) {
                        priceInput.setError("Invalid price");
                        priceInput.requestFocus();
                        return;
                    }
                }

                // =========================
                // IMAGE SAVE
                // =========================
                String tempUri = activity.getSharedPreferences("TempPrefs", Context.MODE_PRIVATE)
                        .getString("lastUri", null);

                String fileName = null;

                if (tempUri != null) {
                    fileName = BaseRecipeActivity.saveToInternalGallery(
                            activity,
                            Uri.parse(tempUri),
                            name
                    );

                    activity.getSharedPreferences("TempPrefs", Context.MODE_PRIVATE)
                            .edit().clear().apply();
                }

                // =========================
                // CREATE ITEM
                // =========================
                FridgeItem item = new FridgeItem(
                        null,
                        name,
                        price == null ? 0 : price,
                        bestBeforeDate[0],
                        purchaseDate[0],
                        section,
                        userId
                );

                item.setUseTime(initialUseTime);
                item.setImageUri(fileName);

                final double finalPrice = (price == null ? 0 : price);
                // =========================
                // SAVE TO FIRESTORE
                // =========================
                db.collection("fridgeItems")
                        .add(item)
                        .addOnSuccessListener(docRef -> {

                            savePriceHistory(
                                    db,
                                    userId,
                                    name.toLowerCase().trim(),
                                    finalPrice,
                                    purchaseDate[0],
                                    activity,
                                    onSuccess
                            );

                            dialog.dismiss();
                        })
                        .addOnFailureListener(e ->
                                Toast.makeText(activity,
                                        "Save failed: " + e.getMessage(),
                                        Toast.LENGTH_SHORT).show()
                        );
            });
        });

        dialog.show();
    }

    /**
     * ✅ Show EDIT ITEM dialog
     */
    public static void showEditDialog(Activity activity, FridgeItem item, FirebaseFirestore db, Runnable onSuccess) {

        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(activity.getString(R.string.item_edit));

        LinearLayout layout = createVerticalLayout(activity);

        // --- Name ---
        EditText nameInput = new EditText(activity);
        nameInput.setText(item.getName());
        layout.addView(nameInput);

        // --- Price ---
        EditText priceInput = new EditText(activity);
        priceInput.setHint("Price");
        priceInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        priceInput.setText(String.valueOf(item.getPrice()));
        layout.addView(priceInput);

        // --- Purchase Date ---
        final long[] purchaseDate = {item.getPurchaseDate() > 0 ? item.getPurchaseDate() : System.currentTimeMillis()};
        TextView tvPurchase = createDateTextView(activity, activity.getString(R.string.item_purchase) + ": " + sdf.format(new Date(purchaseDate[0])));
        tvPurchase.setOnClickListener(v -> pickDate(activity, purchaseDate, tvPurchase, activity.getString(R.string.item_purchase)));
        layout.addView(tvPurchase);

        // --- Best Before Date ---
        final long[] bestBeforeDate = {item.getBestBeforeDate()};
        String bbdString = bestBeforeDate[0] > 0 ? sdf.format(new Date(bestBeforeDate[0])) : "-";
        TextView tvBBD = createDateTextView(activity, activity.getString(R.string.item_bbd) + ": " + bbdString);
        tvBBD.setOnClickListener(v -> pickDate(activity, bestBeforeDate, tvBBD, activity.getString(R.string.item_bbd)));
        layout.addView(tvBBD);

        // --- Image picker ---
        TextView btnImg = new TextView(activity);
        String imgDisplayText = (item.getImageUri() != null && !item.getImageUri().isEmpty()) ? item.getImageUri() : activity.getString(R.string.item_image);
        btnImg.setText("📷 " + imgDisplayText);
        btnImg.setPadding(0, 30, 0, 30);
        btnImg.setGravity(Gravity.CENTER_VERTICAL);
        btnImg.setTextSize(16);
        btnImg.setOnClickListener(v -> {
            currentImageBtnReference = btnImg;
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*");
            activity.startActivityForResult(intent, IMAGE_PICK_CODE);
        });
        layout.addView(btnImg);

        builder.setView(layout);

        builder.setPositiveButton(activity.getString(R.string.bt_save), (d, w) -> {

            String name = nameInput.getText().toString().trim().toLowerCase();
            String priceStr = priceInput.getText().toString().trim();

            if (name.isEmpty() || priceStr.isEmpty()) {
                Toast.makeText(activity, "Fill all fields", Toast.LENGTH_SHORT).show();
                return;
            }

            double price = Double.parseDouble(priceStr);

            // Image update
            String tempUri = activity.getSharedPreferences("TempPrefs", Context.MODE_PRIVATE).getString("lastUri", null);
            if (tempUri != null) {
                String fileName = BaseRecipeActivity.saveToInternalGallery(activity, Uri.parse(tempUri), name);
                item.setImageUri(fileName);
                activity.getSharedPreferences("TempPrefs", Context.MODE_PRIVATE).edit().clear().apply();
            }

            // Update item
            item.setName(name);
            item.setPrice(price);
            item.setPurchaseDate(purchaseDate[0]);
            item.setBestBeforeDate(bestBeforeDate[0]);

            SimpleDateFormat sdf2 = new SimpleDateFormat("dd/MM/yyyy");
            String purchaseDateStr = sdf2.format(new Date(purchaseDate[0]));

            db.collection("fridgeItems")
                    .document(item.getId())
                    .set(item)
                    .addOnSuccessListener(unused -> saveOrUpdatePriceHistory(db, item, purchaseDateStr, price, onSuccess));
        });

        builder.setNegativeButton(activity.getString(R.string.bt_cancel), (d, w) -> currentImageBtnReference = null);
        builder.show();
    }

    // =========================
    // Helper Methods
    // =========================
    private static LinearLayout createVerticalLayout(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(60, 40, 60, 20);
        return layout;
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

    private static void savePriceHistory(FirebaseFirestore db, String userId, String itemName, double price, long purchaseDate, Context context, Runnable onSuccess) {
        SimpleDateFormat sdf2 = new SimpleDateFormat("dd/MM/yyyy");
        String purchaseDateStr = sdf2.format(new Date(purchaseDate));

        Map<String, Object> priceData = new HashMap<>();
        priceData.put("itemName", itemName);
        priceData.put("price", price);
        priceData.put("purchaseDate", purchaseDateStr);
        priceData.put("userId", userId);

        DocumentReference priceRef = db.collection("priceHistory").document();
        priceData.put("id", priceRef.getId());

        priceRef.set(priceData)
                .addOnSuccessListener(d -> {
                    Toast.makeText(context, "Item saved", Toast.LENGTH_SHORT).show();
                    onSuccess.run();
                })
                .addOnFailureListener(e -> Toast.makeText(context, "Price save failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private static void saveOrUpdatePriceHistory(FirebaseFirestore db, FridgeItem item, String purchaseDateStr, double price, Runnable onSuccess) {
        db.collection("priceHistory")
                .whereEqualTo("userId", item.getUserId())
                .whereEqualTo("itemName", item.getName())
                .whereEqualTo("purchaseDate", purchaseDateStr)
                .get()
                .addOnSuccessListener(query -> {
                    if (!query.isEmpty()) {
                        for (QueryDocumentSnapshot doc : query) {
                            db.collection("priceHistory").document(doc.getId()).update("price", price);
                        }
                    } else {
                        Map<String, Object> priceData = new HashMap<>();
                        priceData.put("itemName", item.getName());
                        priceData.put("price", price);
                        priceData.put("purchaseDate", purchaseDateStr);
                        priceData.put("userId", item.getUserId());
                        db.collection("priceHistory").add(priceData);
                    }
                    currentImageBtnReference = null;
                    onSuccess.run();
                });
    }

    private static void saveGuestItem(Context context, FridgeItem item) {
        SharedPreferences prefs = context.getSharedPreferences("guest_fridge_data", Context.MODE_PRIVATE);

        String json = prefs.getString("items", "[]");

        Gson gson = new Gson();
        Type type = new TypeToken<ArrayList<FridgeItem>>() {}.getType();

        ArrayList<FridgeItem> list = gson.fromJson(json, type);
        if (list == null) list = new ArrayList<>();

        list.add(item);

        prefs.edit().putString("items", gson.toJson(list)).apply();
    }
}