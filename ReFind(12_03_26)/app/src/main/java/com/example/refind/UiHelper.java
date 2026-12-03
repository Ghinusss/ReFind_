package com.example.refind;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/** Shared UI helpers used by every screen. */
public final class UiHelper {

    private UiHelper() { }

    public static boolean isNight(Context c) {
        int mode = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    /**
     * Lets the screen draw behind the status bar (call BEFORE setContentView).
     * @param headerScreen true when the top of the screen is the coloured header
     *                     (white status-bar icons); false for the plain login screen.
     */
    public static void setupEdgeToEdge(Activity a, boolean headerScreen) {
        Window w = a.getWindow();
        WindowCompat.setDecorFitsSystemWindows(w, false);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        boolean night = isNight(a);
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(w, w.getDecorView());
        c.setAppearanceLightStatusBars(!headerScreen && !night);
        c.setAppearanceLightNavigationBars(!night);
    }

    /** Pushes a view's content below the status bar (fixes text under the clock). */
    public static void padTopForStatusBar(View v) {
        final int start = v.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(view.getPaddingLeft(), start + bars.top,
                    view.getPaddingRight(), view.getPaddingBottom());
            return insets;
        });
    }

    /** Keeps a view's last content above the gesture bar and the keyboard. */
    public static void padBottomForNavBar(View v) {
        final int start = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            view.setPadding(view.getPaddingLeft(), view.getPaddingTop(),
                    view.getPaddingRight(), start + bars.bottom);
            return insets;
        });
    }

    /** Sets up the shared top bar (view_header.xml): title, back button, status bar spacing. */
    public static void setupHeader(Activity a, String title) {
        padTopForStatusBar(a.findViewById(R.id.header));
        ((TextView) a.findViewById(R.id.tvHeaderTitle)).setText(title);
        a.findViewById(R.id.btnBack).setOnClickListener(v -> a.finish());
    }

    /** Pill: orange "PENDING" (a claim waits), blue "RETURNED", otherwise orange "LOST" / green "FOUND". */
    public static void styleBadge(TextView badge, Item item) {
        Context c = badge.getContext();
        if (item.isPending()) {
            badge.setText("PENDING");
            badge.setTextColor(ContextCompat.getColor(c, R.color.on_pending));
            ViewCompat.setBackgroundTintList(badge, ColorStateList.valueOf(ContextCompat.getColor(c, R.color.pending)));
            return;
        }
        if (item.isReturned()) {
            badge.setText("RETURNED");
            badge.setTextColor(ContextCompat.getColor(c, R.color.returned));
            ViewCompat.setBackgroundTintList(badge, ColorStateList.valueOf(ContextCompat.getColor(c, R.color.returned_container)));
            return;
        }
        badge.setText(item.isLost() ? "LOST" : "FOUND");
        badge.setTextColor(ContextCompat.getColor(c, item.isLost() ? R.color.lost : R.color.found));
        ViewCompat.setBackgroundTintList(badge, ColorStateList.valueOf(ContextCompat.getColor(c,
                item.isLost() ? R.color.lost_container : R.color.found_container)));
    }

    /** Category icon on an orange (lost) or green (found) tile. */
    public static void styleIcon(View box, ImageView icon, Item item) {
        Context c = box.getContext();
        ViewCompat.setBackgroundTintList(box, ColorStateList.valueOf(ContextCompat.getColor(c,
                item.isLost() ? R.color.lost_container : R.color.found_container)));
        tintIcon(icon, item);
    }

    /** Category icon coloured orange (lost) or green (found). */
    public static void tintIcon(ImageView icon, Item item) {
        icon.setImageResource(item.getIconRes());
        icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(icon.getContext(),
                item.isLost() ? R.color.lost : R.color.found)));
    }
}