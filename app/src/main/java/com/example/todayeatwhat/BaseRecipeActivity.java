package com.example.todayeatwhat;

import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

public abstract class BaseRecipeActivity extends AppCompatActivity {

    protected TextView tvTitle;
    protected EditText edtName, edtIngredients, edtSteps;
    protected Button btnSave, btnChooseImage;
    protected ImageView imgPreview;
    protected FirebaseFirestore db;
    protected Uri imageUri;
    protected String recipeId;
    protected static final int PICK_IMAGE_REQUEST = 1;

    /** * ✅ ADDED: Public Static Method
     * This allows ProfileActivity and others to call BaseRecipeActivity.setLocale()
     */
    public static Context setLocale(Context context, String langCode) {
        Locale locale = new Locale(langCode);
        Locale.setDefault(locale);
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(locale);
        return context.createConfigurationContext(config);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_recipe);

        tvTitle = findViewById(R.id.tvTitle);
        edtName = findViewById(R.id.edtName);
        edtIngredients = findViewById(R.id.edtIngredients);
        edtSteps = findViewById(R.id.edtSteps);
        btnSave = findViewById(R.id.btnSave);
        btnChooseImage = findViewById(R.id.btnChooseImage);
        imgPreview = findViewById(R.id.imgPreview);
        db = FirebaseFirestore.getInstance();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnChooseImage.setOnClickListener(v -> openFileChooser());
        btnSave.setOnClickListener(v -> onSaveClicked());
    }

    protected void openFileChooser() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        startActivityForResult(intent, PICK_IMAGE_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == RESULT_OK && data != null) {
            imageUri = data.getData();
            imgPreview.setImageURI(imageUri);
        }
    }

    protected void loadImageFromUrl(String fileNameInFirestore) {
        if (fileNameInFirestore == null || fileNameInFirestore.isEmpty()) return;

        Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {MediaStore.Images.Media._ID};
        String selection = MediaStore.Images.Media.DISPLAY_NAME + " = ?";

        try (Cursor cursor = getContentResolver().query(collection, projection, selection, new String[]{fileNameInFirestore}, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID));
                Uri finalUri = ContentUris.withAppendedId(collection, id);
                Glide.with(this).load(finalUri).into(imgPreview);
            }
        } catch (Exception e) {
            Log.e("BaseRecipe", "Recovery failed: " + e.getMessage());
        }
    }

    protected abstract void onSaveClicked();

    /**
     * Saves an image from a temporary URI to the public Gallery
     * @param context The activity or application context
     * @param sourceUri The URI of the picked image
     * @param recipeName The name to use for the file
     * @return The filename string to be stored in Firestore
     */
    public static String saveToInternalGallery(Context context, Uri sourceUri, String recipeName) {
        // 1. Generate a clean filename
        String fileName = recipeName.replaceAll("\\s+", "_") + "_" + System.currentTimeMillis() + ".jpg";

        // 2. Prepare metadata for the MediaStore
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");

        // Scoped Storage logic for Android 10 (Q) and above
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/TodayEatWhat");
            values.put(MediaStore.Images.Media.IS_PENDING, 1); // Hide from other apps until finished
        }

        // ✅ FIXED: Use context.getContentResolver()
        Uri destUri = context.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);

        try {
            if (destUri != null) {
                // ✅ FIXED: Use context.getContentResolver() for streams
                try (InputStream is = context.getContentResolver().openInputStream(sourceUri);
                     OutputStream os = context.getContentResolver().openOutputStream(destUri)) {

                    if (is == null || os == null) return null;

                    byte[] buffer = new byte[1024];
                    int chunks;
                    while ((chunks = is.read(buffer)) != -1) {
                        os.write(buffer, 0, chunks);
                    }
                }

                // 3. Reveal the file to the system once writing is done
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear();
                    values.put(MediaStore.Images.Media.IS_PENDING, 0);
                    context.getContentResolver().update(destUri, values, null, null);
                }
                return fileName; // Return the string for Firestore
            }
        } catch (Exception e) {
            Log.e("BaseRecipe", "Save to gallery failed: " + e.getMessage());
        }
        return null;
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences prefs = newBase.getSharedPreferences("user_session", MODE_PRIVATE);
        String lang = prefs.getString("language", "en");
        // ✅ Call our own static method internally
        super.attachBaseContext(setLocale(newBase, lang));
    }

    public static Uri getLocalUriFromFilename(Context context, String filename) {
        if (filename == null || filename.isEmpty()) return null;

        Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {MediaStore.Images.Media._ID};
        String selection = MediaStore.Images.Media.DISPLAY_NAME + " = ?";
        String[] selectionArgs = {filename};

        try (Cursor cursor = context.getContentResolver().query(collection, projection, selection, selectionArgs, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID));
                return ContentUris.withAppendedId(collection, id);
            }
        } catch (Exception e) {
            Log.e("BaseRecipe", "Error finding local URI: " + e.getMessage());
        }
        return null; // Return null if file was deleted from gallery
    }
}