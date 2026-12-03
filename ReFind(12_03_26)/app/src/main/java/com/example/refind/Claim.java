package com.example.refind;

/**
 * One claim on a report. It holds the whole exchange of information:
 *   1) what the claimant sent (claimText + claimPhotoUrl)
 *   2) what the poster sent back after approving (replyText + replyPhotoUrl)
 * Stored in the Firestore collection "claims". Only the poster and the claimant can read it.
 *
 * FOUND report -> claimant = the owner who says "This item is mine"; poster = the finder.
 * LOST  report -> claimant = the finder who says "I found this item"; poster = the owner.
 */
final class Claim {
    static final String PENDING = "PENDING", APPROVED = "APPROVED", REJECTED = "REJECTED";

    String id = "";
    String reportId = "", reportName = "", reportType = "";
    String posterUid = "", posterUcId = "";
    String claimantUid = "", claimantUcId = "", claimantEmail = "";
    String claimText = "", claimPhotoUrl = "";
    String decision = PENDING;
    String replyText = "", replyPhotoUrl = "";
    long createdAt, decidedAt;
    boolean posterUnread, claimantUnread;

    boolean isPending() { return PENDING.equals(decision); }
    boolean isApproved() { return APPROVED.equals(decision); }
    boolean isRejected() { return REJECTED.equals(decision); }
    boolean isPoster(String uid) { return posterUid.equals(uid); }
}