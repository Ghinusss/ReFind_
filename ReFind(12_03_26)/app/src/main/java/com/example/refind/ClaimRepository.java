package com.example.refind;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/*
 * ======================================================================
 *  CLAIM FLOW  ("This item is mine"  /  "I found this item")
 * ======================================================================
 *  1. Claimant taps the button  -> sends details + photo   (submitClaim)
 *       report.state = PENDING (orange), poster gets a notification + red dots
 *  2. Poster opens the report   -> sees the claim, taps Approve or Reject
 *       Approve (+ pickup details + photo) -> report.state = RETURNED, claimant is notified
 *       Reject                             -> report.state = OPEN again (stays as it was), claimant is notified
 *  3. Only the poster and the claimant can read the claim (see firestore.rules.txt).
 *
 *  Notifications: while the app is open, claims are checked every 30 seconds (startPolling).
 *  A new claim / decision shows a phone notification and the red dots.
 * ======================================================================
 */
final class ClaimRepository {
    interface Callback { void onSuccess(); void onError(String message); }

    private static final String PREFS = "refind_claims", KEY_NOTIFIED = "notified";
    private static final long POLL_MS = 30000L;

    private static final ExecutorService io = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final List<Claim> claims = new ArrayList<>();
    private static final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private static Context app;
    private static boolean polling;
    private static long lastRefresh;

    private ClaimRepository() { }

    static synchronized void init(Context context) {
        if (app == null) app = context.getApplicationContext();
    }

    // ===== screens listen here, to redraw the red dots =====
    static void addListener(Runnable r) { if (!listeners.contains(r)) listeners.add(r); }
    static void removeListener(Runnable r) { listeners.remove(r); }
    private static void fire() { for (Runnable r : listeners) r.run(); }   // always on the main thread

    // ===== polling =====
    private static final Runnable pollTask = new Runnable() {
        @Override public void run() {
            if (!polling) return;
            refresh(null);
            main.postDelayed(this, POLL_MS);
        }
    };
    static void startPolling() { if (polling) return; polling = true; main.post(pollTask); }
    static void stopPolling() { polling = false; main.removeCallbacks(pollTask); }

    /** API CALL (Firestore runQuery): downloads the claims where I am the poster or the claimant. */
    static void refresh(final Callback cb) {
        if (app == null || !Session.isLoggedIn(app)) { if (cb != null) main.post(cb::onSuccess); return; }
        long now = System.currentTimeMillis();
        if (cb == null && now - lastRefresh < 4000L) return;   // avoid duplicate calls
        lastRefresh = now;
        final String uid = Session.getUid(app);
        io.execute(() -> {
            try {
                List<Claim> fresh = new ArrayList<>(ClaimApi.query(app, "posterUid", uid));
                for (Claim c : ClaimApi.query(app, "claimantUid", uid)) {
                    boolean have = false;
                    for (Claim x : fresh) if (x.id.equals(c.id)) { have = true; break; }
                    if (!have) fresh.add(c);
                }
                boolean news = notifyNew(fresh, uid);
                synchronized (ClaimRepository.class) {
                    if (!uid.equals(Session.getUid(app))) return;   // logged out meanwhile
                    claims.clear();
                    claims.addAll(fresh);
                }
                main.post(() -> { fire(); if (cb != null) cb.onSuccess(); });
                if (news) {   // something changed: also refresh the report states (PENDING / RETURNED)
                    ItemRepository.refresh(new ItemRepository.Callback() {
                        @Override public void onSuccess() { fire(); }
                        @Override public void onError(String message) { }
                    });
                }
            } catch (Exception e) {
                final String m = ItemRepository.friendly(e);
                main.post(() -> { if (cb != null) cb.onError(m); });
            }
        });
    }

    /** Shows the phone notification once for every new claim / decision. Returns true if it showed any. */
    private static boolean notifyNew(List<Claim> fresh, String uid) {
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> done = new HashSet<>(prefs.getStringSet(KEY_NOTIFIED, new HashSet<String>()));
        boolean any = false;
        for (Claim c : fresh) {
            String key = null, title = "", text = "";
            String name = "\"" + c.reportName + "\"";
            if (c.isPoster(uid) && c.posterUnread && c.isPending()) {
                key = "P:" + c.id;
                if (Item.FOUND.equals(c.reportType)) {
                    title = "Someone is claiming the item you FOUND is theirs";
                    text = "A student says " + name + " belongs to them. Tap to approve or reject.";
                } else {
                    title = "Someone says they FOUND your lost item";
                    text = "A student says they found " + name + ". Tap to approve or reject.";
                }
            } else if (!c.isPoster(uid) && c.claimantUnread && !c.isPending()) {
                key = "C:" + c.id + ":" + c.decision;
                if (c.isApproved()) {
                    title = "Your claim was approved";
                    text = "Tap to see the details for " + name + ".";
                } else {
                    title = "Your claim was not approved";
                    text = "The poster could not confirm your claim on " + name + ".";
                }
            }
            if (key != null && !done.contains(key)) {
                NotificationHelper.show(app, key.hashCode(), title, text, c.reportId);
                done.add(key);
                any = true;
            }
        }
        if (any) prefs.edit().putStringSet(KEY_NOTIFIED, done).apply();
        return any;
    }

    // ===== reading =====
    /** The newest claim on this report that I am part of (as poster or claimant), or null. */
    static synchronized Claim latestFor(String reportId) {
        Claim best = null;
        for (Claim c : claims) {
            if (!c.reportId.equals(reportId)) continue;
            if (best == null || c.createdAt > best.createdAt) best = c;
        }
        return best;
    }
    /** Red dot on the burger menu: anything new for me? */
    static synchronized boolean hasUnreadAny() { return hasUnreadPoster() || hasUnreadClaimant(); }
    /** Red dot on "My report history": someone claimed one of my reports. */
    static synchronized boolean hasUnreadPoster() {
        String uid = Session.getUid(app);
        for (Claim c : claims) if (c.isPoster(uid) && c.posterUnread && c.isPending()) return true;
        return false;
    }
    /** Red dot on "My claims": a decision on one of my claims. */
    static synchronized boolean hasUnreadClaimant() {
        String uid = Session.getUid(app);
        for (Claim c : claims) if (!c.isPoster(uid) && c.claimantUnread && !c.isPending()) return true;
        return false;
    }
    /** Ids of the reports that get a red dot in the lists. */
    static synchronized Set<String> unreadReportIds() {
        String uid = Session.getUid(app);
        Set<String> ids = new HashSet<>();
        for (Claim c : claims) {
            if (c.isPoster(uid) && c.posterUnread && c.isPending()) ids.add(c.reportId);
            if (!c.isPoster(uid) && c.claimantUnread && !c.isPending()) ids.add(c.reportId);
        }
        return ids;
    }
    /** Ids of the reports I have claimed. */
    static synchronized Set<String> claimedReportIds() {
        String uid = Session.getUid(app);
        Set<String> ids = new HashSet<>();
        for (Claim c : claims) if (!c.isPoster(uid)) ids.add(c.reportId);
        return ids;
    }
    private static synchronized Claim byId(String id) {
        for (Claim c : claims) if (c.id.equals(id)) return c;
        return null;
    }

    // ===== actions =====

    /** CLAIMANT: sends the claim (photo -> ImgBB, claim -> Firestore) and sets the report to PENDING. */
    static void submitClaim(final Item report, final String details, final String localPhoto, final Callback cb) {
        io.execute(() -> {
            try {
                // 1) read the report again: it must still be OPEN
                Item fresh = FirestoreApi.getReport(app, report.getId());
                if (fresh.isReturned()) throw new IllegalStateException("This item was already returned.");
                if (fresh.isPending()) throw new IllegalStateException("Someone else already has a pending claim on this item.");
                if (fresh.getOwnerUid().equals(Session.getUid(app))) throw new IllegalStateException("You can't claim your own report.");
                // 2) upload the photo (optional)
                String photoUrl = localPhoto == null ? "" : ImgbbApi.uploadImage(new File(localPhoto));
                // 3) save the claim
                Claim c = new Claim();
                c.reportId = fresh.getId(); c.reportName = fresh.getName(); c.reportType = fresh.getStatus();
                c.posterUid = fresh.getOwnerUid(); c.posterUcId = fresh.getReportedBy();
                c.claimantUid = Session.getUid(app); c.claimantUcId = Session.getUcId(app);
                c.claimantEmail = Session.getEmail(app);
                c.claimText = details; c.claimPhotoUrl = photoUrl; c.createdAt = System.currentTimeMillis();
                Claim created = ClaimApi.create(app, c);
                // 4) the report turns PENDING (orange)
                FirestoreApi.setReportState(app, fresh.getId(), Item.PENDING, created.id);
                PhotoUtil.delete(localPhoto);
                synchronized (ClaimRepository.class) { claims.add(created); }
                try { ItemRepository.syncOne(fresh.getId()); } catch (Exception ignored) { }
                main.post(() -> { fire(); cb.onSuccess(); });
            } catch (Exception e) {
                final String m = ItemRepository.friendly(e);
                main.post(() -> cb.onError(m));
            }
        });
    }

    /** POSTER: approves the claim and sends the pickup details. The report becomes RETURNED. */
    static void approve(final Claim claim, final String replyText, final String localPhoto, final Callback cb) {
        io.execute(() -> {
            try {
                String photoUrl = localPhoto == null ? "" : ImgbbApi.uploadImage(new File(localPhoto));
                long now = System.currentTimeMillis();
                JSONObject f = new JSONObject()
                        .put("decision", FirestoreApi.text(Claim.APPROVED))
                        .put("replyText", FirestoreApi.text(replyText))
                        .put("replyPhotoUrl", FirestoreApi.text(photoUrl))
                        .put("decidedAt", FirestoreApi.num(now))
                        .put("posterUnread", FirestoreApi.bool(false))
                        .put("claimantUnread", FirestoreApi.bool(true));   // red dot + notification for the claimant
                ClaimApi.update(app, claim.id, f);
                FirestoreApi.setReportState(app, claim.reportId, Item.RETURNED, claim.id);
                PhotoUtil.delete(localPhoto);
                Claim live = byId(claim.id);
                synchronized (ClaimRepository.class) {
                    for (Claim c : new Claim[]{claim, live}) {
                        if (c == null) continue;
                        c.decision = Claim.APPROVED; c.replyText = replyText; c.replyPhotoUrl = photoUrl;
                        c.decidedAt = now; c.posterUnread = false;
                    }
                }
                try { ItemRepository.syncOne(claim.reportId); } catch (Exception ignored) { }
                main.post(() -> { fire(); cb.onSuccess(); });
            } catch (Exception e) {
                final String m = ItemRepository.friendly(e);
                main.post(() -> cb.onError(m));
            }
        });
    }

    /** POSTER: rejects the claim. The report goes back to OPEN, exactly as it was. */
    static void reject(final Claim claim, final Callback cb) {
        io.execute(() -> {
            try {
                long now = System.currentTimeMillis();
                JSONObject f = new JSONObject()
                        .put("decision", FirestoreApi.text(Claim.REJECTED))
                        .put("decidedAt", FirestoreApi.num(now))
                        .put("posterUnread", FirestoreApi.bool(false))
                        .put("claimantUnread", FirestoreApi.bool(true));
                ClaimApi.update(app, claim.id, f);
                FirestoreApi.setReportState(app, claim.reportId, Item.OPEN, "");
                Claim live = byId(claim.id);
                synchronized (ClaimRepository.class) {
                    for (Claim c : new Claim[]{claim, live}) {
                        if (c == null) continue;
                        c.decision = Claim.REJECTED; c.decidedAt = now; c.posterUnread = false;
                    }
                }
                try { ItemRepository.syncOne(claim.reportId); } catch (Exception ignored) { }
                main.post(() -> { fire(); cb.onSuccess(); });
            } catch (Exception e) {
                final String m = ItemRepository.friendly(e);
                main.post(() -> cb.onError(m));
            }
        });
    }

    /** The user opened the claim: remove the red dots and the notification. Call on the main thread. */
    static void markRead(final Claim claim, final boolean asPoster) {
        final String id = claim.id;
        final String key = asPoster ? "P:" + id : "C:" + id + ":" + claim.decision;
        Claim live = byId(id);
        synchronized (ClaimRepository.class) {
            for (Claim c : new Claim[]{claim, live}) {
                if (c == null) continue;
                if (asPoster) c.posterUnread = false; else c.claimantUnread = false;
            }
        }
        NotificationHelper.cancel(app, key.hashCode());
        fire();
        io.execute(() -> {
            try {
                ClaimApi.update(app, id, new JSONObject()
                        .put(asPoster ? "posterUnread" : "claimantUnread", FirestoreApi.bool(false)));
            } catch (Exception ignored) { }
        });
    }

    /** Called on logout. */
    static void clear() {
        synchronized (ClaimRepository.class) { claims.clear(); }
        if (app != null) NotificationHelper.cancelAll(app);
        fire();
    }
}