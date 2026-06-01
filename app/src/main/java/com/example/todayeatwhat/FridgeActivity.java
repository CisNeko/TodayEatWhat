package com.example.todayeatwhat;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import android.graphics.Color;
import android.graphics.Paint;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.TextView;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.checkerframework.checker.nullness.qual.Nullable;
import net.sourceforge.pinyin4j.PinyinHelper;

public class FridgeActivity extends AppCompatActivity {

    private LinearLayout containerFrozen, containerFridge, containerDry;
    private FirebaseFirestore db;
    private String userId;
    private boolean hideUsedUp = false;
    private TextView tvUsedUp;
    private List<FridgeItem> allItems = new ArrayList<>();
    private androidx.appcompat.widget.SearchView searchView;
    private String currentKeyword = "";

    private static final String PREF_NAME = "fridge_prefs";
    private static final String KEY_HIDE_USED_UP = "hide_used_up";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fridge);

        containerFrozen = findViewById(R.id.containerFrozen);
        containerFridge = findViewById(R.id.containerFridge);
        containerDry = findViewById(R.id.containerDry);

        tvUsedUp = findViewById(R.id.tv_used_up);

        SharedPreferences fridgeSp  = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        hideUsedUp = fridgeSp.getBoolean(KEY_HIDE_USED_UP, false);

        tvUsedUp.setText(hideUsedUp ? R.string.show_all_item : R.string.hide_used_up_item);

        tvUsedUp.setPaintFlags(tvUsedUp.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        tvUsedUp.setTextColor(Color.GRAY);

        searchView = findViewById(R.id.searchView);

        searchView.setOnQueryTextListener(new androidx.appcompat.widget.SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                currentKeyword = query;
                filter(query);
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                currentKeyword = newText;
                filter(newText);
                return true;
            }
        });

        db = FirebaseFirestore.getInstance();

        SharedPreferences sp = getSharedPreferences("user_session", MODE_PRIVATE);
        userId = sp.getString("uid", null);

        if (userId == null) {
            Toast.makeText(this, getString(R.string.please_login_first), Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Navigation Buttons
        tvUsedUp.setOnClickListener(v -> {
            hideUsedUp = !hideUsedUp;

            tvUsedUp.setText(hideUsedUp
                    ? R.string.show_all_item
                    : R.string.hide_used_up_item);

            // save to SharedPreferences
            getSharedPreferences(PREF_NAME, MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_HIDE_USED_UP, hideUsedUp)
                    .apply();

            loadItems();
        });

        findViewById(R.id.btnDoc).setOnClickListener(v -> {

            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

            if (user == null) {
                Toast.makeText(this, "Please login first", Toast.LENGTH_SHORT).show();
            } else {
                startActivity(new Intent(this, GroceryGraphActivity.class));
            }

        });

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        });

        findViewById(R.id.btnNote).setOnClickListener(v -> {
            startActivity(new Intent(this, GroceryList.class));
        });

        // Add Listeners
        findViewById(R.id.btnAddFrozen).setOnClickListener(v -> addItemDialog("frozen"));
        findViewById(R.id.btnAddFridge).setOnClickListener(v -> addItemDialog("fridge"));
        findViewById(R.id.btnAddDry).setOnClickListener(v -> addItemDialog("dry"));

        loadItems();
    }

    // =========================
    // 🔥 MAIN LOAD SYSTEM
    // =========================
    private void loadItems() {
        showLoading(true);

        db.collection("fridgeItems")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(query -> {

                    clearAllSections();

                    // reset list for search system
                    allItems.clear();

                    for (QueryDocumentSnapshot doc : query) {
                        FridgeItem item = doc.toObject(FridgeItem.class);
                        item.setId(doc.getId());

                        allItems.add(item);
                    }

                    Collections.sort(allItems, (a, b) -> {
                        String nameA = a.getName() == null ? "" : a.getName();
                        String nameB = b.getName() == null ? "" : b.getName();
                        return nameA.compareToIgnoreCase(nameB);
                    });

                    filter(currentKeyword);

                    showLoading(false);
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    // =========================
    // 🔥 UI DISPLAY
    // =========================
    private void displayItem(FridgeItem item) {

        View row = LayoutInflater.from(this).inflate(R.layout.item_fridge, null);

        TextView tvName = row.findViewById(R.id.tvName);
        TextView tvDate = row.findViewById(R.id.tvDate);
        EditText etUseTime = row.findViewById(R.id.etUseTime);
        ImageView imgItem = row.findViewById(R.id.imgItem);

        tvName.setText(item.getName());
        etUseTime.setText(String.valueOf(item.getUseTime()));

        // Image loading using the MediaStore Bridge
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

        // buttons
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

        etUseTime.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (s.toString().isEmpty()) return;

                try {
                    int value = Integer.parseInt(s.toString());

                    item.setUseTime(value);
                    updateFirestore(item);

                } catch (NumberFormatException e) {
                    etUseTime.setText("0");
                }
            }

            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
        });

        row.setOnLongClickListener(v -> {
            showItemOptions(item);
            return true;
        });

        // Add to UI
        addToContainer(item.getSection(), row);
    }

    // =========================
    // 🔥 FIRESTORE UPDATE
    // =========================
    private void updateFirestore(FridgeItem item) {
        db.collection("fridgeItems").document(item.getId())
                .set(item)
                .addOnSuccessListener(v -> loadItems());
    }

    // =========================
    // 🔥 SECTION LOGIC
    // =========================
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

    private void filter(String text) {

        clearAllSections();

        CardView bigContainerFrozen = findViewById(R.id.bigContainerFrozen);
        CardView bigContainerFridge = findViewById(R.id.bigContainerRefrigerated);
        CardView bigContainerDry = findViewById(R.id.bigContainerDry);

        bigContainerFrozen.setVisibility(View.GONE);
        bigContainerFridge.setVisibility(View.GONE);
        bigContainerDry.setVisibility(View.GONE);

        String keyword = text.toLowerCase().trim();

        boolean frozenHasItem = false;
        boolean fridgeHasItem = false;
        boolean dryHasItem = false;

        for (FridgeItem item : allItems) {

            String name = item.getName() == null ? "" : item.getName().toLowerCase();
            String section = item.getSection();

            //boolean match = name.contains(keyword);
            String pinyin = toPinyin(name);
            String initials = toPinyinInitials(name);

            boolean match =
                    name.contains(keyword) ||
                            (pinyin != null && pinyin.contains(keyword)) ||
                            (initials != null && initials.contains(keyword));
            boolean usable = !hideUsedUp || item.getUseTime() > 0;

            if (!match || !usable) continue;

            displayItem(item);

            if ("frozen".equals(section)) {
                frozenHasItem = true;
            } else if ("fridge".equals(section)) {
                fridgeHasItem = true;
            } else if ("dry".equals(section)) {
                dryHasItem = true;
            }
        }

        bigContainerFrozen.setVisibility(frozenHasItem ? View.VISIBLE : View.GONE);
        bigContainerFridge.setVisibility(fridgeHasItem ? View.VISIBLE : View.GONE);
        bigContainerDry.setVisibility(dryHasItem ? View.VISIBLE : View.GONE);

    }

    private String toPinyin(String chinese) {
        if (chinese == null) return "";

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < chinese.length(); i++) {
            char c = chinese.charAt(i);

            if (isChinese(c)) {
                String[] pinyinArray = PinyinHelper.toHanyuPinyinStringArray(c);
                if (pinyinArray != null && pinyinArray.length > 0) {
                    result.append(pinyinArray[0].replaceAll("\\d", ""));
                }
            } else {
                result.append(c);
            }
        }

        return result.toString().toLowerCase();
    }

    private String toPinyinInitials(String chinese) {
        if (chinese == null) return "";

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < chinese.length(); i++) {
            char c = chinese.charAt(i);

            if (isChinese(c)) {
                String[] pinyinArray = PinyinHelper.toHanyuPinyinStringArray(c);
                if (pinyinArray != null && pinyinArray.length > 0) {
                    result.append(pinyinArray[0].charAt(0));
                }
            } else {
                result.append(c);
            }
        }

        return result.toString().toLowerCase();
    }

    private boolean isChinese(char c) {
        return c >= 0x4E00 && c <= 0x9FFF;
    }
}