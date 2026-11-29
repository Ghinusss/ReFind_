package com.example.refind;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Full details of one report, plus the claim / delete button. */
public class ItemDetailActivity extends AppCompatActivity {

    public static final String EXTRA_ID = "item_id";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Item item = ItemRepository.findById(getIntent().getStringExtra(EXTRA_ID));
        if (item == null) {
            // Report no longer exists (e.g. deleted): don't crash, just go back
            Toast.makeText(this, "This report is no longer available", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        UiHelper.setupEdgeToEdge(this, true);
        setContentView(R.layout.activity_item_detail);
        UiHelper.setupHeader(this, "Item details");
        UiHelper.padBottomForNavBar(findViewById(R.id.scrollContent));

        // Photo from ImgBB, or the category icon on a coloured background
        View mediaBox = findViewById(R.id.mediaBox);
        ImageView ivIcon = findViewById(R.id.ivIcon);
        ImageView ivPhoto = findViewById(R.id.ivPhoto);
        mediaBox.setBackgroundColor(ContextCompat.getColor(this,
                item.isLost() ? R.color.lost_container : R.color.found_container));
        UiHelper.tintIcon(ivIcon, item);
        if (item.getPhotoUrl() != null) {
            Glide.with(this).load(item.getPhotoUrl()).centerCrop().into(ivPhoto);
            ivPhoto.setVisibility(View.VISIBLE);
            ivIcon.setVisibility(View.GONE);
            // INTENT (implicit): tap the photo to open the full-size ImgBB image in the browser
            ivPhoto.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(item.getPhotoUrl())));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(this, "No app can open this photo", Toast.LENGTH_SHORT).show();
                }
            });
        }

        ((TextView) findViewById(R.id.tvName)).setText(item.getName());
        UiHelper.styleBadge(findViewById(R.id.tvBadge), item);

        ((TextView) findViewById(R.id.tvCategory)).setText(item.getCategory());
        ((TextView) findViewById(R.id.tvLocation)).setText(item.getLocation());
        ((TextView) findViewById(R.id.tvReported)).setText("Reported " + item.getTimeAgo().toLowerCase());
        ((TextView) findViewById(R.id.tvReportedBy)).setText("Reported by " + item.getReportedBy());
        ((TextView) findViewById(R.id.tvDescription)).setText(
                TextUtils.isEmpty(item.getDescription()) ? "No description provided." : item.getDescription());

        ((TextView) findViewById(R.id.tvStatusNote)).setText(item.isLost()
                ? "Unresolved. This item is only marked as found after the owner confirms it belongs to them."
                : "Waiting for the owner. Found items are kept at the campus lost and found until the owner claims them.");

        setupActionButton(item);
    }

    private void setupActionButton(Item item) {
        MaterialButton btn = findViewById(R.id.btnAction);
        boolean mine = item.getOwnerUid().equals(Session.getUid(this));

        if (mine) {
            // Your own report: you can delete it
            btn.setText("Delete my report");
            btn.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.lost_button));
            btn.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                    .setTitle("Delete this report?")
                    .setMessage("\"" + item.getName() + "\" will be removed for everyone.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (d, w) -> deleteReport(btn, item))
                    .show());
        } else {
            // Someone else's report: claim it / say you found it
            btn.setText(item.isLost() ? "I found this item" : "This item is mine");
            btn.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                    .setTitle(item.isLost() ? "You found it?" : "Is this yours?")
                    .setMessage(item.isLost()
                            ? "Please bring it to the campus lost and found so "
                                + item.getReportedBy() + " can claim it."
                            : "Go to the campus lost and found with your UC ID to claim it.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("OK", (d, w) ->
                            // TOAST: confirms the next step to the user
                            Toast.makeText(this, "Thank you! Please visit the lost and found.",
                                    Toast.LENGTH_SHORT).show())
                    .show());
        }
    }

    /** API CALL (Firebase Firestore, DELETE): removes the report for everyone. */
    private void deleteReport(MaterialButton btn, Item item) {
        btn.setEnabled(false);
        btn.setText("Deleting...");
        ItemRepository.delete(item.getId(), new ItemRepository.Callback() {
            @Override
            public void onSuccess() {
                if (isFinishing() || isDestroyed()) return;
                // TOAST: confirms the report was deleted
                Toast.makeText(ItemDetailActivity.this, "Report deleted", Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                btn.setEnabled(true);
                btn.setText("Delete my report");
                Toast.makeText(ItemDetailActivity.this, "Couldn't delete: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }
}
