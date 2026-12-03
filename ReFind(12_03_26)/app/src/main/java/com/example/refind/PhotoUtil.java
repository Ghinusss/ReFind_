package com.example.refind;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Copies a picked photo into the app, resized to max 1280 px, so the upload to ImgBB is fast. */
final class PhotoUtil {
    private static final int MAX_PHOTO_SIZE = 1280;
    private PhotoUtil() { }

    /** Returns the path of the saved JPEG, or null if the photo could not be read. */
    static String savePhoto(Context context, Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                if (in == null) return null;
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / sample > MAX_PHOTO_SIZE) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bmp;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                if (in == null) return null;
                bmp = BitmapFactory.decodeStream(in, null, opts);
            }
            if (bmp == null) return null;

            File dir = new File(context.getFilesDir(), "photos");
            if (!dir.exists() && !dir.mkdirs()) return null;
            File out = new File(dir, "photo_" + System.currentTimeMillis() + ".jpg");
            try (OutputStream os = new FileOutputStream(out)) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, os);
            } finally {
                bmp.recycle();
            }
            return out.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    static void delete(String path) {
        if (path != null) //noinspection ResultOfMethodCallIgnored
            new File(path).delete();
    }
}