package com.example.todayeatwhat;

import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.tooltip.TooltipDrawable;
import com.google.android.material.shape.MaterialShapeDrawable;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.view.ViewGroup;
import android.graphics.Color;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.android.material.tooltip.TooltipDrawable;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.checkerframework.checker.nullness.qual.Nullable;

public class FridgeActivity extends AppCompatActivity {

    private LinearLayout containerFrozen, containerFridge, containerDry;
    private FirebaseFirestore db;
    private String userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fridge);

        // UI Initialization
        containerFrozen = findViewById(R.id.containerFrozen);
        containerFridge = findViewById(R.id.containerFridge);
        containerDry = findViewById(R.id.containerDry);

        db = FirebaseFirestore.getInstance();

        // Session Management
        SharedPreferences sp = getSharedPreferences("user_session", MODE_PRIVATE);
        userId = sp.getString("uid", null);

        if (userId == null) {
            Toast.makeText(this, getString(R.string.please_login_first), Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Navigation Buttons
        ImageButton btnDoc = findViewById(R.id.btnDoc);

        btnDoc.setOnClickListener(v -> {
            // 1. Create the text view that will be the "bubble"
            TextView tv = new TextView(this);
            tv.setText("Haven't done, please wait!");
            tv.setTextColor(Color.WHITE);
            tv.setPadding(30, 20, 30, 20); // Adjust padding as needed
            tv.setBackgroundResource(R.drawable.bg_green_bubble);
            tv.setElevation(10);

            // 2. Wrap it in a PopupWindow
            PopupWindow popup = new PopupWindow(tv,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, true);

            // 3. Show it beside the icon (adjusting X and Y to not cover the icon)
            // Offset X by -100 to shift it left, Y by -50 to shift it up
            popup.showAsDropDown(v, -150, 0);

            // 4. Auto-dismiss after 2 seconds
            v.postDelayed(popup::dismiss, 2000);
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        findViewById(R.id.btnNote).setOnClickListener(v -> {
            startActivity(new Intent(this, GroceryList.class));
        });

        // Add Listeners
        findViewById(R.id.btnAddFrozen).setOnClickListener(v -> addItemDialog("frozen"));
        findViewById(R.id.btnAddFridge).setOnClickListener(v -> addItemDialog("fridge"));
        findViewById(R.id.btnAddDry).setOnClickListener(v -> addItemDialog("dry"));

        loadItems();
    }

    private void loadItems() {
        showLoading(true);
        db.collection("fridgeItems")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(query -> {
                    clearAllSections();
                    for (QueryDocumentSnapshot doc : query) {
                        FridgeItem item = doc.toObject(FridgeItem.class);
                        item.setId(doc.getId());
                        displayItem(item);
                    }
                    showLoading(false);
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this, "Load failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void displayItem(FridgeItem item) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_fridge, null);

        TextView tvName = row.findViewById(R.id.tvName);
        TextView tvDate = row.findViewById(R.id.tvDate);
        TextView tvUseTime = row.findViewById(R.id.tvUseTime);
        ImageView imgItem = row.findViewById(R.id.imgItem);

        tvName.setText(item.getName());
        tvUseTime.setText(String.valueOf(item.getUseTime()));

        android.util.Log.d("FridgeDebug", "Loading Image Path: " + item.getImageUri());

        // ✅ NEW: Image loading using the MediaStore Bridge
        Uri localUri = BaseRecipeActivity.getLocalUriFromFilename(this, item.getImageUri());
        Glide.with(this)
                .load(localUri)
                .placeholder(R.drawable.ic_image)
                .error(R.drawable.ic_image)
                .into(imgItem);

        // Date Formatting
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        String bestBeforeStr = item.getBestBeforeDate() > 0 ? sdf.format(new Date(item.getBestBeforeDate())) : "-";
        tvDate.setText("Exp: " + bestBeforeStr);

        applyColorByDate(tvName, tvDate, item.getPurchaseDate(), item.getBestBeforeDate(), item.getUseTime());

        // Buttons
        row.findViewById(R.id.btnPlus).setOnClickListener(v -> {
            item.setUseTime(item.getUseTime() + 1);
            updateFirestore(item);
        });

        row.findViewById(R.id.btnMinus).setOnClickListener(v -> {
            if (item.getUseTime() > 0) {
                item.setUseTime(item.getUseTime() - 1);
                updateFirestore(item);
            }
        });

        row.setOnLongClickListener(v -> {
            showItemOptions(item);
            return true;
        });

        // Add to UI
        addToContainer(item.getSection(), row);
    }

    private void updateFirestore(FridgeItem item) {
        db.collection("fridgeItems").document(item.getId())
                .set(item)
                .addOnSuccessListener(v -> loadItems());
    }

    private void addToContainer(String section, View row) {
        if (section == null) return;
        switch (section) {
            case "frozen": containerFrozen.addView(row); break;
            case "fridge": containerFridge.addView(row); break;
            case "dry": containerDry.addView(row); break;
        }
    }

    private void showItemOptions(FridgeItem item) {
        String[] options = {getString(R.string.item_chg), getString(R.string.item_delete), getString(R.string.item_need_buy)};

        new AlertDialog.Builder(this)
                .setTitle(item.getName())
                .setItems(options, (d, which) -> {
                    if (which == 0) editItem(item);
                    else if (which == 1) deleteItem(item);
                    else if (which == 2) addToGroceryList(item);
                }).show();
    }

    private void addItemDialog(String section) {
        FridgeDialogHelper.showAddDialog(this, section, userId, db, null, 1, this::loadItems);
    }

    private void editItem(FridgeItem item) {
        FridgeDialogHelper.showEditDialog(this, item, db, this::loadItems);
    }

    private void deleteItem(FridgeItem item) {
        db.collection("fridgeItems").document(item.getId()).delete().addOnSuccessListener(v -> loadItems());
    }

    private void addToGroceryList(FridgeItem item) {
        DocumentReference docRef = db.collection("groceryLists").document(userId);
        Map<String, Object> newItem = new HashMap<>();
        newItem.put("name", item.getName());
        newItem.put("checked", false);

        docRef.update("items", FieldValue.arrayUnion(newItem))
                .addOnSuccessListener(aVoid -> Toast.makeText(this, "Added to Grocery List", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> {
                    Map<String, Object> data = new HashMap<>();
                    List<Map<String, Object>> items = new ArrayList<>();
                    items.add(newItem);
                    data.put("items", items);
                    docRef.set(data);
                });
    }

    private void applyColorByDate(TextView tv, TextView exp, long purchaseDate, Long bestBeforeDate, int useTime) {
        if (useTime == 0) {
            tv.setTextColor(Color.GRAY);
            return;
        }
        long now = System.currentTimeMillis();
        if (bestBeforeDate != null && bestBeforeDate > 0) {
            long daysLeft = (bestBeforeDate - now) / (1000 * 60 * 60 * 24);
            if (daysLeft <= 3) {
                exp.setTextColor(Color.RED);
                return;
            }
        }
        exp.setTextColor(Color.BLACK);
    }

    private void clearAllSections() {
        containerFrozen.removeAllViews();
        containerFridge.removeAllViews();
        containerDry.removeAllViews();
    }

    private void showLoading(boolean show) {
        View loading = findViewById(R.id.loadingOverlay);
        if (loading != null) loading.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == FridgeDialogHelper.IMAGE_PICK_CODE && resultCode == RESULT_OK && data != null) {
            Uri selectedImage = data.getData();
            if (selectedImage != null) {
                // 1. Save URI string temporarily for the Dialog's "Save" button
                getSharedPreferences("TempPrefs", MODE_PRIVATE)
                        .edit()
                        .putString("lastUri", selectedImage.toString())
                        .apply();

                // 2. Get the actual filename from the URI
                String fileName = getFileNameFromUri(selectedImage);

                // 3. Update the Dialog UI immediately!
                if (FridgeDialogHelper.currentImageBtnReference != null) {
                    FridgeDialogHelper.currentImageBtnReference.setText("📷 " + fileName);
                    // Optional: change color to green to show a successful selection
                    FridgeDialogHelper.currentImageBtnReference.setTextColor(android.graphics.Color.parseColor("#388E3C"));
                }
            }
        }
    }

    /**
     * Helper method to get the filename from a Gallery/Content URI
     */
    private String getFileNameFromUri(Uri uri) {
        String result = null;
        if (uri.getScheme().equals("content")) {
            try (android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(android.provider.MediaStore.Images.Media.DISPLAY_NAME);
                    if (nameIndex != -1) {
                        result = cursor.getString(nameIndex);
                    }
                }
            }
        }
        if (result == null) {
            result = uri.getPath();
            int cut = result.lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }
        return result;
    }
}