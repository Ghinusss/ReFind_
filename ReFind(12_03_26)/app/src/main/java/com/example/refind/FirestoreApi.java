package com.example.refind;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/*
 * API 1: FIREBASE CLOUD FIRESTORE (REST) - the online database.
 *   GET    = load reports          POST  = add a report / a claim
 *   PATCH  = change some fields    DELETE = remove a report
 * Collections: reports, users, claims (see ClaimApi).
 */
final class FirestoreApi {
    private static final String COLLECTION = "reports";
    private FirestoreApi() { }

    static String documentsUrl() {
        return "https://firestore.googleapis.com/v1/projects/" + ApiConfig.FIREBASE_PROJECT_ID
                + "/databases/(default)/documents";
    }
    private static String collectionUrl() { return documentsUrl() + "/" + COLLECTION; }
    static String keyParam() { return "key=" + ApiConfig.FIREBASE_API_KEY; }

    static List<Item> listReports(Context context) throws Exception {
        ApiConfig.checkKeys();
        String token = AuthApi.validIdToken(context);
        String reply = Http.request("GET", collectionUrl() + "?pageSize=300&" + keyParam(), null, null, token);
        List<Item> result = new ArrayList<>();
        JSONArray docs = new JSONObject(reply).optJSONArray("documents");
        if (docs != null) for (int i = 0; i < docs.length(); i++) result.add(fromDocument(docs.getJSONObject(i)));
        return result;
    }

    /** Loads ONE report (used to check its latest state before claiming). */
    static Item getReport(Context context, String id) throws Exception {
        ApiConfig.checkKeys();
        String token = AuthApi.validIdToken(context);
        String reply = Http.request("GET", collectionUrl() + "/" + URLEncoder.encode(id, "UTF-8") + "?" + keyParam(),
                null, null, token);
        return fromDocument(new JSONObject(reply));
    }

    static Item createReport(Context context, String name, String category, String location,
                             String description, String status, String reportedBy, long reportedAt,
                             String photoUrl) throws Exception {
        ApiConfig.checkKeys();
        String token = AuthApi.validIdToken(context);
        JSONObject fields = new JSONObject();
        fields.put("name", text(name)); fields.put("category", text(category));
        fields.put("location", text(location)); fields.put("description", text(description));
        fields.put("status", text(status)); fields.put("reportedBy", text(reportedBy));
        fields.put("ownerUid", text(Session.getUid(context)));
        fields.put("reportedAt", num(reportedAt));
        fields.put("photoUrl", text(photoUrl == null ? "" : photoUrl));
        // NEW: claim state of the report. Every new report starts OPEN with no claim.
        fields.put("state", text(Item.OPEN)); fields.put("claimId", text(""));
        byte[] body = new JSONObject().put("fields", fields).toString().getBytes(StandardCharsets.UTF_8);
        String reply = Http.request("POST", collectionUrl() + "?" + keyParam(),
                "application/json; charset=UTF-8", body, token);
        return fromDocument(new JSONObject(reply));
    }

    /** NEW: changes only the claim state of a report: OPEN / PENDING / RETURNED. */
    static void setReportState(Context context, String reportId, String state, String claimId) throws Exception {
        ApiConfig.checkKeys();
        patch(context, COLLECTION, reportId,
                new JSONObject().put("state", text(state)).put("claimId", text(claimId)));
    }

    /** NEW: PATCH = update ONLY the given fields of a document (updateMask lists the fields). */
    static void patch(Context context, String collection, String id, JSONObject fields) throws Exception {
        String token = AuthApi.validIdToken(context);
        StringBuilder mask = new StringBuilder();
        Iterator<String> keys = fields.keys();
        while (keys.hasNext()) {
            mask.append("updateMask.fieldPaths=").append(URLEncoder.encode(keys.next(), "UTF-8")).append('&');
        }
        String url = documentsUrl() + "/" + collection + "/" + URLEncoder.encode(id, "UTF-8")
                + "?" + mask + keyParam();
        byte[] body = new JSONObject().put("fields", fields).toString().getBytes(StandardCharsets.UTF_8);
        Http.request("PATCH", url, "application/json; charset=UTF-8", body, token);
    }

    static String getUserUcId(Context context) throws Exception {
        String token = AuthApi.validIdToken(context);
        String url = documentsUrl() + "/users/" + URLEncoder.encode(Session.getUid(context), "UTF-8")
                + "?" + keyParam();
        String reply = Http.request("GET", url, null, null, token);
        JSONObject fields = new JSONObject(reply).optJSONObject("fields");
        return fields == null ? "" : value(fields, "ucId", "stringValue");
    }

    static void createUserProfile(Context context, String fullName, String ucId, String email) throws Exception {
        String token = AuthApi.validIdToken(context);
        JSONObject fields = new JSONObject().put("uid", text(Session.getUid(context)))
                .put("fullName", text(fullName)).put("ucId", text(ucId)).put("email", text(email));
        byte[] body = new JSONObject().put("fields", fields).toString().getBytes(StandardCharsets.UTF_8);
        String url = documentsUrl() + "/users?documentId="
                + URLEncoder.encode(Session.getUid(context), "UTF-8") + "&" + keyParam();
        Http.request("POST", url, "application/json; charset=UTF-8", body, token);
    }

    static void deleteReport(Context context, String id) throws Exception {
        String token = AuthApi.validIdToken(context);
        String url = collectionUrl() + "/" + URLEncoder.encode(id, "UTF-8") + "?" + keyParam();
        Http.request("DELETE", url, null, null, token);
    }

    // ----- Firestore typed values -----
    static JSONObject text(String value) throws Exception {
        return new JSONObject().put("stringValue", value == null ? "" : value);
    }
    static JSONObject num(long value) throws Exception {
        return new JSONObject().put("integerValue", String.valueOf(value));
    }
    static JSONObject bool(boolean value) throws Exception {
        return new JSONObject().put("booleanValue", value);
    }

    static Item fromDocument(JSONObject doc) {
        String path = doc.optString("name");
        String id = path.substring(path.lastIndexOf('/') + 1);
        JSONObject f = doc.optJSONObject("fields"); if (f == null) f = new JSONObject();
        long reportedAt;
        try { reportedAt = Long.parseLong(value(f, "reportedAt", "integerValue")); }
        catch (NumberFormatException e) { reportedAt = System.currentTimeMillis(); }
        return new Item(id, value(f,"name","stringValue"), value(f,"category","stringValue"),
                value(f,"location","stringValue"), value(f,"description","stringValue"),
                value(f,"status","stringValue"), value(f,"reportedBy","stringValue"), reportedAt,
                value(f,"photoUrl","stringValue"), value(f,"ownerUid","stringValue"),
                value(f,"state","stringValue"), value(f,"claimId","stringValue"));
    }
    static String value(JSONObject fields, String field, String type) {
        JSONObject o = fields.optJSONObject(field); return o == null ? "" : o.optString(type, "");
    }
}