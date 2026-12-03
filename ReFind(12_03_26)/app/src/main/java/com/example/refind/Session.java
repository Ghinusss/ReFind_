package com.example.refind;

import android.content.Context;
import android.content.SharedPreferences;

/** Stores the signed-in Firebase user session and the app's theme preference. */
public final class Session {
    private static final String PREFS = "refind_session";
    private static final String KEY_UC_ID = "uc_id";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_UID = "uid";
    private static final String KEY_ID_TOKEN = "id_token";
    private static final String KEY_REFRESH_TOKEN = "refresh_token";
    private static final String KEY_EXPIRES_AT = "expires_at";
    private static final String KEY_REMEMBER = "remember";
    private static final String KEY_DARK = "dark_mode";

    private Session() { }
    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void login(Context c, String ucId, String email, String uid,
                              String idToken, String refreshToken, long expiresInSeconds,
                              boolean remember) {
        long expiresAt = System.currentTimeMillis() + expiresInSeconds * 1000L;
        prefs(c).edit().putString(KEY_UC_ID, ucId).putString(KEY_EMAIL, email)
                .putString(KEY_UID, uid).putString(KEY_ID_TOKEN, idToken)
                .putString(KEY_REFRESH_TOKEN, refreshToken).putLong(KEY_EXPIRES_AT, expiresAt)
                .putBoolean(KEY_REMEMBER, remember).apply();
    }

    public static String getUcId(Context c) { return prefs(c).getString(KEY_UC_ID, ""); }
    public static void setUcId(Context c, String ucId) { prefs(c).edit().putString(KEY_UC_ID, ucId).apply(); }
    public static String getEmail(Context c) { return prefs(c).getString(KEY_EMAIL, ""); }
    public static String getUid(Context c) { return prefs(c).getString(KEY_UID, ""); }
    public static String getIdToken(Context c) { return prefs(c).getString(KEY_ID_TOKEN, ""); }
    public static String getRefreshToken(Context c) { return prefs(c).getString(KEY_REFRESH_TOKEN, ""); }
    public static long getExpiresAt(Context c) { return prefs(c).getLong(KEY_EXPIRES_AT, 0L); }

    public static void updateTokens(Context c, String idToken, String refreshToken, long expiresInSeconds) {
        prefs(c).edit().putString(KEY_ID_TOKEN, idToken).putString(KEY_REFRESH_TOKEN, refreshToken)
                .putLong(KEY_EXPIRES_AT, System.currentTimeMillis() + expiresInSeconds * 1000L).apply();
    }

    public static boolean isLoggedIn(Context c) {
        return !getUid(c).isEmpty() && !getIdToken(c).isEmpty();
    }
    public static boolean isRemembered(Context c) {
        return prefs(c).getBoolean(KEY_REMEMBER, false) && isLoggedIn(c);
    }
    public static void logout(Context c) {
        prefs(c).edit().remove(KEY_UC_ID).remove(KEY_EMAIL).remove(KEY_UID)
                .remove(KEY_ID_TOKEN).remove(KEY_REFRESH_TOKEN).remove(KEY_EXPIRES_AT)
                .remove(KEY_REMEMBER).apply();
    }
    public static boolean isDarkMode(Context c) { return prefs(c).getBoolean(KEY_DARK, false); }
    public static void setDarkMode(Context c, boolean dark) { prefs(c).edit().putBoolean(KEY_DARK, dark).apply(); }
}
