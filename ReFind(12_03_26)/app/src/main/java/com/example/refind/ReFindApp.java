package com.example.refind;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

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

        // CLAIMS + NOTIFICATIONS: create the notification channel and prepare the claim data
        NotificationHelper.createChannel(this);
        ClaimRepository.init(this);

        // While ANY screen of the app is visible, check for new claims every 30 seconds.
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            private int started = 0;
            @Override public void onActivityStarted(Activity a) { if (++started == 1) ClaimRepository.startPolling(); }
            @Override public void onActivityStopped(Activity a) { if (--started == 0) ClaimRepository.stopPolling(); }
            @Override public void onActivityCreated(Activity a, Bundle b) { }
            @Override public void onActivityResumed(Activity a) { }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) { }
        });
    }
}