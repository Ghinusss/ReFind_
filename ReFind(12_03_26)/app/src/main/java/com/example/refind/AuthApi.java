
package com.example.refind;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

final class AuthApi {

    private AuthApi() { }

    static final class AuthResult {
        final String uid, email, idToken, refreshToken;
        final long expiresIn;

        AuthResult(JSONObject o) {
            uid = o.optString("localId");
            email = o.optString("email");
            idToken = o.optString("idToken");
            refreshToken = o.optString("refreshToken");
            expiresIn = parseLong(o.optString("expiresIn", "3600"), 3600);
        }
    }

    private static String authUrl(String method) {
        return "https://identitytoolkit.googleapis.com/v1/"
                + method + "?key=" + ApiConfig.FIREBASE_API_KEY;
    }

    private static JSONObject post(String method, JSONObject body) throws Exception {
        ApiConfig.checkKeys();

        String reply = Http.request(
                "POST",
                authUrl(method),
                "application/json; charset=UTF-8",
                body.toString().getBytes(StandardCharsets.UTF_8)
        );

        return new JSONObject(reply);
    }

    // Registration
    static AuthResult register(String email, String password) throws Exception {
        JSONObject body = new JSONObject()
                .put("email", email)
                .put("password", password)
                .put("returnSecureToken", true);

        return new AuthResult(post("accounts:signUp", body));
    }

    // Normal Gmail and password login
    static AuthResult login(String email, String password) throws Exception {
        JSONObject body = new JSONObject()
                .put("email", email)
                .put("password", password)
                .put("returnSecureToken", true);

        return new AuthResult(post("accounts:signInWithPassword", body));
    }

    // Send Gmail verification
    static void sendEmailVerification(String idToken) throws Exception {
        JSONObject body = new JSONObject()
                .put("requestType", "VERIFY_EMAIL")
                .put("idToken", idToken);

        post("accounts:sendOobCode", body);
    }

    // Check whether Gmail has been verified
    static boolean isEmailVerified(String idToken) throws Exception {
        JSONObject body = new JSONObject()
                .put("idToken", idToken);

        JSONObject response = post("accounts:lookup", body);
        JSONArray users = response.optJSONArray("users");

        if (users == null || users.length() == 0) {
            return false;
        }

        return users.getJSONObject(0).optBoolean("emailVerified", false);
    }

    // Forgot password
    static void sendPasswordReset(String email) throws Exception {
        JSONObject body = new JSONObject()
                .put("requestType", "PASSWORD_RESET")
                .put("email", email);

        post("accounts:sendOobCode", body);
    }

    // Refresh Firebase session
    static String validIdToken(Context context) throws Exception {
        long expiry = Session.getExpiresAt(context);

        if (System.currentTimeMillis() < expiry - 60000L) {
            return Session.getIdToken(context);
        }

        String refreshToken = Session.getRefreshToken(context);

        if (refreshToken.isEmpty()) {
            throw new Exception("Your session expired. Please log in again.");
        }

        String body = "grant_type=refresh_token&refresh_token="
                + URLEncoder.encode(refreshToken, "UTF-8");

        String url = "https://securetoken.googleapis.com/v1/token?key="
                + ApiConfig.FIREBASE_API_KEY;

        String reply = Http.request(
                "POST",
                url,
                "application/x-www-form-urlencoded",
                body.getBytes(StandardCharsets.UTF_8)
        );

        JSONObject response = new JSONObject(reply);

        String token = response.optString("id_token");
        String newRefresh = response.optString("refresh_token", refreshToken);
        long expires = parseLong(response.optString("expires_in", "3600"), 3600);

        if (token.isEmpty()) {
            throw new Exception("Could not refresh your session. Please log in again.");
        }

        Session.updateTokens(context, token, newRefresh, expires);

        return token;
    }

    private static long parseLong(String value, long fallback) {
        try {
            return Long.parseLong(value);
        } catch (Exception e) {
            return fallback;
        }
    }
}
