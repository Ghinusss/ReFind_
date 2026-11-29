package com.example.refind;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Runs once when the app starts, before any screen.
 * Declared in AndroidManifest.xml with android:name=".ReFindApp".
 */
public class ReFindApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Apply the saved Light / Dark theme to every screen
        AppCompatDelegate.setDefaultNightMode(Session.isDarkMode(this)
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
        // Load saved reports
        ItemRepository.init(this);
    }
}
