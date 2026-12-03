package com.example.refind;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

/*
 * ===== LAB ACTIVITY 5 — USER COMMUNICATION (TOAST) =====
 * Activity: ReportActivity (Report lost item / Report found item screen)
 * Feature:  "Submit report" button
 * When the user fills in Item name, Category and Location and taps "Submit report",
 * a Toast saying "Report submitted" appears, then the screen closes and the user
 * returns to the Home screen, where the new report is listed.
 *
 * ===== LAB ACTIVITY 6 — API INTEGRATION =====
 * "Submit report" now SENDS data to two APIs (see ItemRepository.submit):
 *   1. ImgBB      — uploads the photo (if any) and gets back its online link
 *   2. Firestore  — saves the report (with the photo link) in the online database
 * After that, every phone running ReFind sees the new report.
 */
public class ReportActivity extends AppCompatActivity {

    public static final String EXTRA_MODE = "mode"; // Item.LOST or Item.FOUND
    private static final int MAX_PHOTO_SIZE = 1280;  // px, keeps photos small so lists don't run out of memory

    private String mode;
    private TextInputLayout tilName, tilCategory, tilLocation;
    private TextInputEditText etName, etLocation, etDescription;
    private MaterialAutoCompleteTextView actCategory;
    private ImageView ivPreview;
    private MaterialButton btnUpload;
    private String photoPath;     // copy of the chosen photo inside the app
    private boolean submitted = false;
    private boolean submitting = false;
    private MaterialButton btnSubmit;

    // Opens the gallery; the chosen photo is copied into the app so it still works after a restart
    private final ActivityResultLauncher<String> pickImage =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                String saved = savePhoto(uri);
                if (saved == null) {
                    Toast.makeText(this, "Couldn't open that photo", Toast.LENGTH_SHORT).show();
                    return;
                }
                deleteUnsavedPhoto();
                photoPath = saved;
                ivPreview.setImageURI(Uri.fromFile(new File(saved)));
                ivPreview.setVisibility(View.VISIBLE);
                btnUpload.setText("Change photo");
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiHelper.setupEdgeToEdge(this, true);
        setContentView(R.layout.activity_report);

        mode = Item.FOUND.equals(getIntent().getStringExtra(EXTRA_MODE)) ? Item.FOUND : Item.LOST;
        boolean lost = Item.LOST.equals(mode);

        UiHelper.setupHeader(this, lost ? "Report lost item" : "Report found item");
        UiHelper.padBottomForNavBar(findViewById(R.id.scrollContent));

        ((TextView) findViewById(R.id.tvFormHint)).setText(lost
                ? "Tell others what you lost and where you last had it."
                : "Describe what you found and where, so the owner can claim it.");

        tilName = findViewById(R.id.tilName);
        tilCategory = findViewById(R.id.tilCategory);
        tilLocation = findViewById(R.id.tilLocation);
        etName = findViewById(R.id.etName);
        etLocation = findViewById(R.id.etLocation);
        etDescription = findViewById(R.id.etDescription);
        actCategory = findViewById(R.id.actCategory);
        ivPreview = findViewById(R.id.ivPreview);
        btnUpload = findViewById(R.id.btnUpload);

        tilLocation.setHint(lost ? "Where did you lose it?" : "Where did you find it?");

        actCategory.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, ItemRepository.CATEGORIES));
        actCategory.setOnItemClickListener((p, v, pos, id) -> tilCategory.setError(null));

        btnSubmit = findViewById(R.id.btnSubmit);
        btnUpload.setOnClickListener(v -> pickImage.launch("image/*"));
        btnSubmit.setOnClickListener(v -> submit());
    }

    private void submit() {
        String name = text(etName);
        String category = actCategory.getText() == null ? "" : actCategory.getText().toString().trim();
        String location = text(etLocation);
        String description = text(etDescription);

        boolean validCategory = Arrays.asList(ItemRepository.CATEGORIES).contains(category);
        tilName.setError(TextUtils.isEmpty(name) ? "Enter the item name" : null);
        tilCategory.setError(validCategory ? null : "Pick a category");
        tilLocation.setError(TextUtils.isEmpty(location) ? "Enter a location" : null);
        if (TextUtils.isEmpty(name) || !validCategory || TextUtils.isEmpty(location)) {
            return;
        }

        setBusy(true);
        // API CALLS: ImgBB (photo upload) + Firebase Firestore (save report)
        ItemRepository.submit(name, category, location, description, mode,
                Session.getUcId(this), photoPath, new ItemRepository.Callback() {
                    @Override
                    public void onSuccess() {
                        submitted = true;
                        photoPath = null; // uploaded; the repository removed the local copy
                        if (isFinishing() || isDestroyed()) return;
                        // TOAST: tells the user the report was saved successfully
                        Toast.makeText(ReportActivity.this, "Report submitted",
                                Toast.LENGTH_SHORT).show();
                        finish(); // back to the Home screen
                    }

                    @Override
                    public void onError(String message) {
                        if (isFinishing() || isDestroyed()) return;
                        setBusy(false);
                        // TOAST: tells the user the report was NOT sent, so they can try again
                        Toast.makeText(ReportActivity.this, "Couldn't submit: " + message,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    /** Locks the form while the report is being sent. */
    private void setBusy(boolean busy) {
        submitting = busy;
        btnSubmit.setEnabled(!busy);
        btnUpload.setEnabled(!busy);
        btnSubmit.setText(busy
                ? (photoPath != null ? "Uploading photo..." : "Submitting...")
                : "Submit report");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // User left without submitting: remove the photo copy
        if (isFinishing() && !submitted && !submitting) deleteUnsavedPhoto();
    }

    private void deleteUnsavedPhoto() {
        if (photoPath != null) {
            //noinspection ResultOfMethodCallIgnored
            new File(photoPath).delete();
            photoPath = null;
        }
    }

    /** Copies the picked photo into the app (resized to max 1280 px, so the upload is fast). Returns its path, or null. */
    private String savePhoto(Uri uri) {
        try {
            // 1) read only the size
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) return null;
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / sample > MAX_PHOTO_SIZE) sample *= 2;

            // 2) read the smaller version
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bmp;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) return null;
                bmp = BitmapFactory.decodeStream(in, null, opts);
            }
            if (bmp == null) return null;

            // 3) save it as a JPEG inside the app
            File dir = new File(getFilesDir(), "photos");
            if (!dir.exists() && !dir.mkdirs()) return null;
            File out = new File(dir, "photo_" + System.currentTimeMillis() + ".jpg");
            try (OutputStream os = new FileOutputStream(out)) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, os);
            } finally {
                bmp.recycle();
            }
            return out.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    private static String text(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }
}
