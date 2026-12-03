package com.example.refind;

public final class ApiConfig {

    private ApiConfig() { }

    // ----- Firebase (Cloud Firestore) -----
    // Firebase console > Project settings > General > Your apps > Web app > firebaseConfig
    public static final String FIREBASE_API_KEY = "AIzaSyCy-sqemIJa5p1hcvF9_jON0Cef4wsyTEw";
    public static final String FIREBASE_PROJECT_ID = "refind-d617e";

    // ----- ImgBB (photo hosting) -----
    // https://api.imgbb.com > Get API key
    public static final String IMGBB_API_KEY = "ddc8c7c6a3b0f05e953a6fdf21ea235b";

    /** Stops with a clear message if the keys above were not filled in yet. */
    static void checkKeys() {
        if (FIREBASE_API_KEY.startsWith("PASTE") || FIREBASE_PROJECT_ID.startsWith("PASTE")) {
            throw new IllegalStateException("Add your Firebase API key and project ID in ApiConfig.java");
        }
    }

    static void checkImgbbKey() {
        if (IMGBB_API_KEY.startsWith("PASTE")) {
            throw new IllegalStateException("Add your ImgBB API key in ApiConfig.java");
        }
    }
}
