package com.example.refind;
import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/*
 * CLAIMS API (Firebase Firestore, REST) - collection "claims".
 * One document = one claim = the exchange of information between the poster and the claimant.
 *   create()  POST  -> the claimant sends a claim (details + photo link)
 *   query()   POST :runQuery -> loads the claims where I am the poster OR the claimant
 *   update()  PATCH -> the poster approves / rejects, or someone marks it as read
 */
final class ClaimApi {
    private static final String COLLECTION = "claims";
    private ClaimApi() { }

    static Claim create(Context context, Claim c) throws Exception {
        ApiConfig.checkKeys();
        String token = AuthApi.validIdToken(context);
        JSONObject f = new JSONObject();
        f.put("reportId", FirestoreApi.text(c.reportId));
        f.put("reportName", FirestoreApi.text(c.reportName));
        f.put("reportType", FirestoreApi.text(c.reportType));
        f.put("posterUid", FirestoreApi.text(c.posterUid));
        f.put("posterUcId", FirestoreApi.text(c.posterUcId));
        f.put("claimantUid", FirestoreApi.text(c.claimantUid));
        f.put("claimantUcId", FirestoreApi.text(c.claimantUcId));
        f.put("claimantEmail", FirestoreApi.text(c.claimantEmail));
        f.put("claimText", FirestoreApi.text(c.claimText));
        f.put("claimPhotoUrl", FirestoreApi.text(c.claimPhotoUrl));
        f.put("decision", FirestoreApi.text(Claim.PENDING));
        f.put("replyText", FirestoreApi.text(""));
        f.put("replyPhotoUrl", FirestoreApi.text(""));
        f.put("createdAt", FirestoreApi.num(c.createdAt));
        f.put("decidedAt", FirestoreApi.num(0));
        f.put("posterUnread", FirestoreApi.bool(true));    // red dot for the poster
        f.put("claimantUnread", FirestoreApi.bool(false));
        byte[] body = new JSONObject().put("fields", f).toString().getBytes(StandardCharsets.UTF_8);
        String reply = Http.request("POST", FirestoreApi.documentsUrl() + "/" + COLLECTION + "?" + FirestoreApi.keyParam(),
                "application/json; charset=UTF-8", body, token);
        return fromDocument(new JSONObject(reply));
    }

    /** field = "posterUid" (claims on MY reports) or "claimantUid" (claims I made). */
    static List<Claim> query(Context context, String field, String uid) throws Exception {
        ApiConfig.checkKeys();
        String token = AuthApi.validIdToken(context);
        JSONObject filter = new JSONObject().put("fieldFilter", new JSONObject()
                .put("field", new JSONObject().put("fieldPath", field))
                .put("op", "EQUAL")
                .put("value", new JSONObject().put("stringValue", uid)));
        JSONObject structured = new JSONObject()
                .put("from", new JSONArray().put(new JSONObject().put("collectionId", COLLECTION)))
                .put("where", filter);
        byte[] body = new JSONObject().put("structuredQuery", structured).toString().getBytes(StandardCharsets.UTF_8);
        String reply = Http.request("POST", FirestoreApi.documentsUrl() + ":runQuery?" + FirestoreApi.keyParam(),
                "application/json; charset=UTF-8", body, token);
        List<Claim> out = new ArrayList<>();
        JSONArray rows = new JSONArray(reply);
        for (int i = 0; i < rows.length(); i++) {
            JSONObject doc = rows.optJSONObject(i) == null ? null : rows.optJSONObject(i).optJSONObject("document");
            if (doc != null) out.add(fromDocument(doc));
        }
        return out;
    }

    static void update(Context context, String claimId, JSONObject fields) throws Exception {
        ApiConfig.checkKeys();
        FirestoreApi.patch(context, COLLECTION, claimId, fields);
    }

    private static Claim fromDocument(JSONObject doc) {
        String path = doc.optString("name");
        JSONObject f = doc.optJSONObject("fields"); if (f == null) f = new JSONObject();
        Claim c = new Claim();
        c.id = path.substring(path.lastIndexOf('/') + 1);
        c.reportId = FirestoreApi.value(f, "reportId", "stringValue");
        c.reportName = FirestoreApi.value(f, "reportName", "stringValue");
        c.reportType = FirestoreApi.value(f, "reportType", "stringValue");
        c.posterUid = FirestoreApi.value(f, "posterUid", "stringValue");
        c.posterUcId = FirestoreApi.value(f, "posterUcId", "stringValue");
        c.claimantUid = FirestoreApi.value(f, "claimantUid", "stringValue");
        c.claimantUcId = FirestoreApi.value(f, "claimantUcId", "stringValue");
        c.claimantEmail = FirestoreApi.value(f, "claimantEmail", "stringValue");
        c.claimText = FirestoreApi.value(f, "claimText", "stringValue");
        c.claimPhotoUrl = FirestoreApi.value(f, "claimPhotoUrl", "stringValue");
        String d = FirestoreApi.value(f, "decision", "stringValue");
        c.decision = Claim.APPROVED.equals(d) ? Claim.APPROVED : Claim.REJECTED.equals(d) ? Claim.REJECTED : Claim.PENDING;
        c.replyText = FirestoreApi.value(f, "replyText", "stringValue");
        c.replyPhotoUrl = FirestoreApi.value(f, "replyPhotoUrl", "stringValue");
        c.createdAt = parseLong(FirestoreApi.value(f, "createdAt", "integerValue"));
        c.decidedAt = parseLong(FirestoreApi.value(f, "decidedAt", "integerValue"));
        JSONObject pu = f.optJSONObject("posterUnread"), cu = f.optJSONObject("claimantUnread");
        c.posterUnread = pu != null && pu.optBoolean("booleanValue", false);
        c.claimantUnread = cu != null && cu.optBoolean("booleanValue", false);
        return c;
    }
    private static long parseLong(String s) {
        try { return Long.parseLong(s); } catch (NumberFormatException e) { return 0L; }
    }
}