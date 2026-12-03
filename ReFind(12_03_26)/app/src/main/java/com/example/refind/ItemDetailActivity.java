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

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;

/*
 * ======================================================================
 *  ITEM DETAILS + CLAIM FLOW
 * ======================================================================
 *  FOUND report, someone taps "This item is mine":
 *     1. A pop-up asks for additional details (text + photo) to confirm it's theirs.
 *     2. The report turns PENDING (orange). The poster gets a notification and red dots
 *        (burger menu > My report history > that report).
 *     3. The poster opens the report, sees the claim, and taps Approve or Reject.
 *          Approve -> pop-up for pickup details (text + photo) -> report becomes RETURNED.
 *          Reject  -> the report stays as it was (OPEN) for other students.
 *     4. The whole exchange is shown ONLY to the poster and the claimant, in the "claim card".
 *
 *  LOST report, someone taps "I found this item": exactly the same idea, but the finder sends
 *  the details (where / when found, photo) and the owner approves or rejects.
 * ======================================================================
 */
public class ItemDetailActivity extends AppCompatActivity {

    public static final String EXTRA_ID = "item_id";

    /** false = the photo is optional in the pop-ups (the text is always required). Set true to require a photo. */
    private static final boolean PHOTO_REQUIRED = false;

    private interface OnDetails { void onSend(String text, String photoPath); }

    private Item item;
    private Claim claim;          // newest claim on this report that I am part of (poster or claimant)
    private boolean ready;        // true once the screen is built

    // Redraws this screen when ClaimRepository gets new data
    private final Runnable claimsListener = this::bindState;

    // Photo picker used by the pop-ups
    private String dialogPhotoPath;
    private ImageView dialogPreview;
    private MaterialButton dialogPhotoBtn;
    private final ActivityResultLauncher<String> pickImage =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null || dialogPreview == null) return;
                String saved = PhotoUtil.savePhoto(this, uri);
                if (saved == null) {
                    Toast.makeText(this, "Couldn't open that photo", Toast.LENGTH_SHORT).show();
                    return;
                }
                PhotoUtil.delete(dialogPhotoPath);
                dialogPhotoPath = saved;
                dialogPreview.setImageURI(Uri.fromFile(new File(saved)));
                dialogPreview.setVisibility(View.VISIBLE);
                dialogPhotoBtn.setText("Change photo");
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final String id = getIntent().getStringExtra(EXTRA_ID);
        item = ItemRepository.findById(id);
        if (item == null) {
            // e.g. opened from a notification and the report isn't saved on this phone yet: download it first
            ItemRepository.refresh(new ItemRepository.Callback() {
                @Override public void onSuccess() {
                    if (isFinishing() || isDestroyed()) return;
                    if (ItemRepository.findById(id) == null) {
                        Toast.makeText(ItemDetailActivity.this, "This report is no longer available",
                                Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        recreate();
                    }
                }
                @Override public void onError(String message) {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(ItemDetailActivity.this, "Couldn't load this report: " + message,
                            Toast.LENGTH_LONG).show();
                    finish();
                }
            });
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
            ivPhoto.setOnClickListener(v -> openUrl(item.getPhotoUrl()));
        }

        ((TextView) findViewById(R.id.tvName)).setText(item.getName());
        ((TextView) findViewById(R.id.tvCategory)).setText(item.getCategory());
        ((TextView) findViewById(R.id.tvLocation)).setText(item.getLocation());
        ((TextView) findViewById(R.id.tvReported)).setText("Reported " + item.getTimeAgo().toLowerCase());
        ((TextView) findViewById(R.id.tvReportedBy)).setText("Reported by " + item.getReportedBy());
        ((TextView) findViewById(R.id.tvDescription)).setText(
                TextUtils.isEmpty(item.getDescription()) ? "No description provided." : item.getDescription());

        ready = true;
        bindState();   // badge, note, button and claim card
    }

    @Override
    protected void onStart() {
        super.onStart();
        ClaimRepository.addListener(claimsListener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        ClaimRepository.removeListener(claimsListener);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!ready) return;
        bindState();
        // API CALLS: download this one report + my claims, so the state (PENDING / RETURNED) is current
        ItemRepository.refreshOne(item.getId(), new ItemRepository.Callback() {
            @Override public void onSuccess() { if (!isFinishing() && !isDestroyed()) bindState(); }
            @Override public void onError(String message) { }
        });
        ClaimRepository.refresh(null);
    }

    private boolean isMine() {
        return item.getOwnerUid().equals(Session.getUid(this));
    }

    // =====================================================================
    //  Draws everything that depends on the claim state
    // =====================================================================
    private void bindState() {
        if (!ready) return;
        Item fresh = ItemRepository.findById(item.getId());
        if (fresh != null) item = fresh;
        claim = ClaimRepository.latestFor(item.getId());

        UiHelper.styleBadge(findViewById(R.id.tvBadge), item);
        ((TextView) findViewById(R.id.tvStatusNote)).setText(statusNote());
        setupActionButton();
        bindClaimCard();

        // Opening the report = reading the notification: the red dots go away
        if (claim != null) {
            boolean asPoster = claim.isPoster(Session.getUid(this));
            if (asPoster && claim.posterUnread) ClaimRepository.markRead(claim, true);
            else if (!asPoster && claim.claimantUnread) ClaimRepository.markRead(claim, false);
        }
    }

    private String statusNote() {
        if (item.isReturned()) return "This item was handed back. This report is closed.";
        if (item.isPending()) {
            return isMine()
                    ? "A claim is waiting for your review below. Approve it to send the pickup details, or reject it."
                    : "A claim on this item is being reviewed by the person who posted it.";
        }
        return item.isLost()
                ? "Unresolved. If you found this item, tap the button below and send details so the owner can confirm."
                : "Waiting for the owner. If this item is yours, tap the button below and send details to prove it.";
    }

    private void setupActionButton() {
        MaterialButton btn = findViewById(R.id.btnAction);
        btn.setVisibility(View.VISIBLE);
        btn.setEnabled(true);
        btn.setAlpha(1f);

        if (isMine()) {
            if (item.isPending()) {   // review the claim first (claim card below)
                btn.setVisibility(View.GONE);
                return;
            }
            // Your own report: you can delete it
            btn.setText("Delete my report");
            btn.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.lost_button));
            btn.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                    .setTitle("Delete this report?")
                    .setMessage("\"" + item.getName() + "\" will be removed for everyone.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (d, w) -> deleteReport(btn, item))
                    .show());
            return;
        }

        // Someone else's report: claim it / say you found it
        btn.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.brand));
        boolean myClaimWaiting = claim != null && !claim.isPoster(Session.getUid(this)) && claim.isPending();
        if (item.isReturned()) {
            disable(btn, "Already returned");
        } else if (item.isPending() && myClaimWaiting) {
            disable(btn, "Claim sent. Waiting for approval");
        } else if (item.isPending()) {
            disable(btn, "Another claim is pending");
        } else {
            btn.setText(item.isLost() ? "I found this item" : "This item is mine");
            btn.setOnClickListener(v -> startClaim());
        }
    }

    private void disable(MaterialButton btn, String label) {
        btn.setText(label);
        btn.setEnabled(false);
        btn.setAlpha(0.5f);
    }

    // =====================================================================
    //  CLAIMANT: "This item is mine" / "I found this item"
    // =====================================================================
    private void startClaim() {
        boolean lost = item.isLost();
        showDetailsDialog(
                lost ? "You found it?" : "Is this yours?",
                lost ? "Please give details so the owner can confirm: where and when you found it, and anything that shows you have it. Add a photo too."
                        : "Please provide additional details to confirm it's yours: describe it (color, marks, what's inside) and add a photo if you have one.",
                lost ? "Where and when did you find it?" : "Details that prove it's yours",
                "Send claim",
                (text, photo) -> sendClaim(text, photo));
    }

    /** API CALLS: ImgBB (photo) + Firestore (claim + report state PENDING). */
    private void sendClaim(String text, String photo) {
        MaterialButton btn = findViewById(R.id.btnAction);
        btn.setEnabled(false);
        btn.setAlpha(0.5f);
        btn.setText("Sending claim...");
        ClaimRepository.submitClaim(item, text, photo, new ClaimRepository.Callback() {
            @Override public void onSuccess() {
                if (isFinishing() || isDestroyed()) return;
                // TOAST: confirms the claim was sent
                Toast.makeText(ItemDetailActivity.this, "Claim sent. The poster will review it.",
                        Toast.LENGTH_LONG).show();
                bindState();
            }
            @Override public void onError(String message) {
                PhotoUtil.delete(photo);
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(ItemDetailActivity.this, "Couldn't send claim: " + message,
                        Toast.LENGTH_LONG).show();
                bindState();
                ItemRepository.refreshOne(item.getId(), new ItemRepository.Callback() {
                    @Override public void onSuccess() { if (!isFinishing() && !isDestroyed()) bindState(); }
                    @Override public void onError(String m) { }
                });
            }
        });
    }

    // =====================================================================
    //  POSTER: approve / reject
    // =====================================================================
    private void startApprove() {
        boolean lost = item.isLost();
        showDetailsDialog(
                "Approve this claim",
                lost ? "Tell the finder where and when you can meet to get your item. A photo of the place helps."
                        : "Tell the claimant where and when to pick up the item (for example: Guard house, today 3 PM). A photo helps.",
                lost ? "Where and when to meet" : "Where and when to pick it up",
                "Approve",
                (text, photo) -> doApprove(text, photo));
    }

    private void doApprove(String text, String photo) {
        final Claim target = claim;
        if (target == null) return;
        setDecisionBusy(true);
        ClaimRepository.approve(target, text, photo, new ClaimRepository.Callback() {
            @Override public void onSuccess() {
                if (isFinishing() || isDestroyed()) return;
                setDecisionBusy(false);
                // TOAST: confirms the report is now RETURNED
                Toast.makeText(ItemDetailActivity.this, "Approved. The report is now RETURNED.",
                        Toast.LENGTH_LONG).show();
                bindState();
            }
            @Override public void onError(String message) {
                PhotoUtil.delete(photo);
                if (isFinishing() || isDestroyed()) return;
                setDecisionBusy(false);
                Toast.makeText(ItemDetailActivity.this, "Couldn't approve: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void confirmReject() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Reject this claim?")
                .setMessage("The report will stay as it is, and other students can still claim it.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reject", (d, w) -> doReject())
                .show();
    }

    private void doReject() {
        final Claim target = claim;
        if (target == null) return;
        setDecisionBusy(true);
        ClaimRepository.reject(target, new ClaimRepository.Callback() {
            @Override public void onSuccess() {
                if (isFinishing() || isDestroyed()) return;
                setDecisionBusy(false);
                Toast.makeText(ItemDetailActivity.this, "Claim rejected", Toast.LENGTH_SHORT).show();
                bindState();
            }
            @Override public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                setDecisionBusy(false);
                Toast.makeText(ItemDetailActivity.this, "Couldn't reject: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setDecisionBusy(boolean busy) {
        MaterialButton approve = findViewById(R.id.btnApprove);
        MaterialButton reject = findViewById(R.id.btnReject);
        approve.setEnabled(!busy);
        reject.setEnabled(!busy);
        approve.setText(busy ? "Please wait..." : "Approve");
    }

    // =====================================================================
    //  CLAIM CARD: the exchange of information (poster + claimant only)
    // =====================================================================
    private void bindClaimCard() {
        View card = findViewById(R.id.cardClaim);
        if (claim == null) {
            card.setVisibility(View.GONE);
            return;
        }
        card.setVisibility(View.VISIBLE);
        boolean asPoster = claim.isPoster(Session.getUid(this));
        boolean lostReport = Item.LOST.equals(claim.reportType);

        ((TextView) findViewById(R.id.tvClaimTitle)).setText(asPoster
                ? (lostReport ? "Someone says they found your item" : "Someone is claiming this item is theirs")
                : "Your claim");

        TextView status = findViewById(R.id.tvClaimStatus);
        if (claim.isPending()) {
            status.setText(asPoster ? "Waiting for your decision" : "Waiting for approval");
            status.setTextColor(ContextCompat.getColor(this, R.color.pending));
        } else if (claim.isApproved()) {
            status.setText("Approved");
            status.setTextColor(ContextCompat.getColor(this, R.color.found));
        } else {
            status.setText("Rejected");
            status.setTextColor(ContextCompat.getColor(this, R.color.rejected));
        }

        // What the claimant sent
        ((TextView) findViewById(R.id.tvClaimLabel)).setText(asPoster
                ? "From UC ID " + claim.claimantUcId + " (" + claim.claimantEmail + ")"
                : "What you sent");
        ((TextView) findViewById(R.id.tvClaimText)).setText(claim.claimText);
        showPhoto(R.id.ivClaimPhoto, claim.claimPhotoUrl);

        // What the poster sent back (only after approving)
        boolean approved = claim.isApproved();
        findViewById(R.id.layoutReply).setVisibility(approved ? View.VISIBLE : View.GONE);
        if (approved) {
            ((TextView) findViewById(R.id.tvReplyLabel)).setText(asPoster
                    ? "What you sent back"
                    : (lostReport ? "Where to hand it over (from the owner)" : "Where to pick it up (from the finder)"));
            ((TextView) findViewById(R.id.tvReplyText)).setText(claim.replyText);
            showPhoto(R.id.ivReplyPhoto, claim.replyPhotoUrl);
        }

        TextView note = findViewById(R.id.tvClaimNote);
        if (claim.isRejected()) {
            note.setText(asPoster ? "You rejected this claim. The report is open again."
                    : "The poster could not confirm this claim.");
            note.setVisibility(View.VISIBLE);
        } else if (approved) {
            note.setText(asPoster ? "The report is marked RETURNED."
                    : "Please follow the details above. The report is marked RETURNED.");
            note.setVisibility(View.VISIBLE);
        } else {
            note.setVisibility(View.GONE);
        }

        // Approve / Reject buttons: only the poster, only while the claim is waiting
        boolean canDecide = asPoster && claim.isPending() && item.isPending();
        findViewById(R.id.layoutDecision).setVisibility(canDecide ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnApprove).setOnClickListener(v -> startApprove());
        findViewById(R.id.btnReject).setOnClickListener(v -> confirmReject());
    }

    private void showPhoto(int viewId, String url) {
        ImageView iv = findViewById(viewId);
        if (TextUtils.isEmpty(url)) {
            iv.setVisibility(View.GONE);
            return;
        }
        Glide.with(this).load(url).centerCrop().into(iv);
        iv.setVisibility(View.VISIBLE);
        iv.setOnClickListener(v -> openUrl(url));
    }

    // INTENT (implicit): opens a photo link in the browser
    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No app can open this photo", Toast.LENGTH_SHORT).show();
        }
    }

    // =====================================================================
    //  Pop-up with a text box + photo (used for the claim AND for the pickup details)
    // =====================================================================
    private void showDetailsDialog(String title, String message, String hint, String positive, OnDetails onSend) {
        View v = getLayoutInflater().inflate(R.layout.dialog_details, null);
        ((TextView) v.findViewById(R.id.tvDialogMessage)).setText(message);
        TextInputLayout til = v.findViewById(R.id.tilDetails);
        til.setHint(hint);
        TextInputEditText et = v.findViewById(R.id.etDetails);
        dialogPreview = v.findViewById(R.id.ivDialogPhoto);
        dialogPhotoBtn = v.findViewById(R.id.btnDialogPhoto);
        dialogPhotoBtn.setText(PHOTO_REQUIRED ? "Add photo" : "Add photo (optional)");
        dialogPhotoPath = null;
        dialogPhotoBtn.setOnClickListener(x -> pickImage.launch("image/*"));

        final boolean[] sent = {false};
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(v)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(positive, null)   // real click handler below, so the pop-up stays open when something is missing
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            String text = et.getText() == null ? "" : et.getText().toString().trim();
            if (TextUtils.isEmpty(text)) {
                til.setError("Please enter the details");
                return;
            }
            if (PHOTO_REQUIRED && dialogPhotoPath == null) {
                Toast.makeText(this, "Please add a photo", Toast.LENGTH_SHORT).show();
                return;
            }
            til.setError(null);
            sent[0] = true;
            String photo = dialogPhotoPath;
            dialogPhotoPath = null;
            dialog.dismiss();
            onSend.onSend(text, photo);
        }));
        dialog.setOnDismissListener(d -> {
            if (!sent[0]) PhotoUtil.delete(dialogPhotoPath);   // cancelled: remove the temporary photo
            dialogPhotoPath = null;
            dialogPreview = null;
            dialogPhotoBtn = null;
        });
        dialog.show();
    }

    // =====================================================================
    //  Delete my own report
    // =====================================================================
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