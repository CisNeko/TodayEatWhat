package com.example.todayeatwhat;

import android.annotation.SuppressLint;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class ViewRecipeDetailActivity extends AppCompatActivity {

    private FirebaseFirestore db = FirebaseFirestore.getInstance();
    private TextView tvName, tvIngredients, tvSteps, tvCategoryHashtag, tvCookHistory;
    private ImageView imgRecipe;
    private ActivityResultLauncher<Intent> editLauncher;

    private String currentId, currentName, currentSteps, currentFileName;
    private ArrayList<String> currentIngredients, currentCategories;

    @SuppressLint("StringFormatInvalid")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_view_recipe_detail);

        tvName = findViewById(R.id.tvName);
        tvIngredients = findViewById(R.id.tvIngredients);
        tvSteps = findViewById(R.id.tvSteps);
        imgRecipe = findViewById(R.id.imgRecipe);
        tvCategoryHashtag = findViewById(R.id.tvCategoryHashtag);
        tvCookHistory = findViewById(R.id.tvCookHistory); // 🌟 New UI Link element

        editLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Intent data = result.getData();
                        currentName = data.getStringExtra("name");
                        currentSteps = data.getStringExtra("steps");
                        currentFileName = data.getStringExtra("imageUrl");
                        currentIngredients = data.getStringArrayListExtra("ingredients");
                        currentCategories = data.getStringArrayListExtra("categories");

                        refreshUI();
                        setResult(RESULT_OK);
                    }
                }
        );

        currentId = getIntent().getStringExtra("id");
        currentName = getIntent().getStringExtra("name");
        currentSteps = getIntent().getStringExtra("steps");
        currentFileName = getIntent().getStringExtra("imageUrl");
        currentIngredients = getIntent().getStringArrayListExtra("ingredients");
        currentCategories = getIntent().getStringArrayListExtra("categories");

        refreshUI();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        findViewById(R.id.btnShare).setOnClickListener(v -> {
            String ingredientsText = currentIngredients != null ? "• " + TextUtils.join("\n• ", currentIngredients) : "-";
            Uri imageUri = getLocalUriFromFilename(currentFileName);
            Bitmap bitmap = createRecipeBitmap(currentName, ingredientsText, currentSteps, imageUri);
            Uri savedUri = saveImageToGallery(bitmap);
            if (savedUri != null) shareImage(savedUri);
        });

        findViewById(R.id.btnDelete).setOnClickListener(v -> {
            if (currentId == null) return;
            new AlertDialog.Builder(this)
                    .setTitle(R.string.tv_delete_recipe)
                    .setMessage(getString(R.string.cfm_delete_recipe, currentName))
                    .setPositiveButton(R.string.bt_confirm, (d, w) -> deleteRecipe(currentId))
                    .setNegativeButton(R.string.bt_cancel, null)
                    .show();
        });

        findViewById(R.id.btnEdit).setOnClickListener(v -> {
            Intent intent = new Intent(this, EditRecipeActivity.class);
            intent.putExtra("id", currentId);
            intent.putExtra("name", currentName);
            intent.putExtra("steps", currentSteps);
            intent.putExtra("imageUrl", currentFileName);
            intent.putStringArrayListExtra("ingredients", currentIngredients);
            intent.putStringArrayListExtra("categories", currentCategories);
            editLauncher.launch(intent);
        });
    }

    private void refreshUI() {
        tvName.setText(currentName);
        tvSteps.setText(currentSteps);
        tvIngredients.setText(currentIngredients != null ? TextUtils.join(", ", currentIngredients) : "-");

        if (currentCategories != null && !currentCategories.isEmpty()) {
            tvCategoryHashtag.setVisibility(View.VISIBLE);
            StringBuilder sb = new StringBuilder();
            for (String cat : currentCategories) {
                if (sb.length() > 0) sb.append(" ");
                sb.append("#").append(cat.toLowerCase());
            }
            tvCategoryHashtag.setText(sb.toString());
        } else {
            tvCategoryHashtag.setVisibility(View.GONE);
        }

        Uri localUri = getLocalUriFromFilename(currentFileName);
        Glide.with(this)
                .load(localUri)
                .placeholder(R.drawable.ic_image)
                .error(R.drawable.ic_image)
                .into(imgRecipe);

        // 🌟 Pull individual cooking history logs from calendar records database
        fetchCookingHistory();
    }

    private void fetchCookingHistory() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || currentId == null) {
            tvCookHistory.setText("History: Log data unavailable");
            return;
        }

        db.collection("mealPlans").document(uid).collection("dates")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<String> matchedDates = new ArrayList<>();

                    for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                        String dateKey = doc.getId(); // E.g., "2026-5-29"

                        if (isRecipeInSlot(doc.get("breakfast")) ||
                                isRecipeInSlot(doc.get("lunch")) ||
                                isRecipeInSlot(doc.get("dinner"))) {
                            matchedDates.add(dateKey);
                        }
                    }

                    if (!matchedDates.isEmpty()) {
                        // Sort chronologically (oldest to newest)
                        Collections.sort(matchedDates);

                        StringBuilder sb = new StringBuilder();
                        for (String date : matchedDates) {
                            sb.append("• ").append(date).append("\n");
                        }
                        tvCookHistory.setText(sb.toString());
                    } else {
                        tvCookHistory.setText("Not cooked via schedule assistant yet.");
                    }
                })
                .addOnFailureListener(e -> tvCookHistory.setText("History: Failed to load log data"));
    }

    @SuppressWarnings("unchecked")
    private boolean isRecipeInSlot(Object slotObj) {
        if (slotObj instanceof Map) {
            Map<String, Object> mealMap = (Map<String, Object>) slotObj;
            String slotRecipeId = (String) mealMap.get("recipeId");
            return currentId.equals(slotRecipeId);
        }
        return false;
    }

    private void deleteRecipe(String recipeId) {
        db.collection("recipes").document(recipeId).delete().addOnSuccessListener(aVoid -> {
            Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        });
    }

    private Uri getLocalUriFromFilename(String filename) {
        if (TextUtils.isEmpty(filename)) return null;
        String[] projection = { MediaStore.Images.Media._ID };
        String selection = MediaStore.Images.Media.DISPLAY_NAME + " = ?";
        try (Cursor cursor = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, selection, new String[]{filename}, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID));
                return ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
            }
        } catch (Exception e) { e.printStackTrace(); }
        return null;
    }

    private Bitmap createRecipeBitmap(String name, String ingredients, String steps, Uri imageUri) {
        View view = getLayoutInflater().inflate(R.layout.layout_recipe_export, null);
        ((TextView) view.findViewById(R.id.tvExportName)).setText(name);
        ((TextView) view.findViewById(R.id.tvExportIngredients)).setText(ingredients);
        ((TextView) view.findViewById(R.id.tvExportSteps)).setText(steps);
        if (imageUri != null) ((ImageView) view.findViewById(R.id.imgExport)).setImageURI(imageUri);
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(view.getMeasuredWidth(), view.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        return bitmap;
    }

    private Uri saveImageToGallery(Bitmap bitmap) {
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, "recipe_" + System.currentTimeMillis() + ".png");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/TodayEatWhat");
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri != null) {
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
                }
            }
            return uri;
        } catch (Exception e) { return null; }
    }

    private void shareImage(Uri uri) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("image/png");
        shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
        shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(shareIntent, "Share Recipe"));
    }
}