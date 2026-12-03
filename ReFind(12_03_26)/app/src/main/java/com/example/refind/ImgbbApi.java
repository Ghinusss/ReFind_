package com.example.refind;

import android.util.Base64;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/*
 * ======================================================================
 *  API 2: IMGBB (REST API) — photo hosting
 * ======================================================================
 *  HOW IT WORKS
 *  1. The photo the user picked (already resized by ReportActivity) is read
 *     from the phone and turned into Base64 text.
 *  2. It is sent to ImgBB:
 *       POST https://api.imgbb.com/1/upload?key=IMGBB_API_KEY
 *       body: image=<base64 photo>          (form data)
 *  3. ImgBB stores the photo and replies with JSON, for example:
 *       { "data": { "url": "https://i.ibb.co/abc123/photo.jpg", ... },
 *         "success": true, "status": 200 }
 *  4. uploadImage() returns data.url. ItemRepository saves this link in
 *     Firestore with the report, so every phone can show the photo.
 *  You can see all uploaded photos on your imgbb.com account page.
 * ======================================================================
 */
final class ImgbbApi {

    private static final String UPLOAD_URL = "https://api.imgbb.com/1/upload";

    private ImgbbApi() { }

    /** Uploads a photo and returns its online link. */
    static String uploadImage(File photo) throws Exception {
        ApiConfig.checkImgbbKey();

        String base64 = Base64.encodeToString(readBytes(photo), Base64.NO_WRAP);
        byte[] body = ("image=" + URLEncoder.encode(base64, "UTF-8"))
                .getBytes(StandardCharsets.UTF_8);

        String reply = Http.request("POST",
                UPLOAD_URL + "?key=" + URLEncoder.encode(ApiConfig.IMGBB_API_KEY, "UTF-8"),
                "application/x-www-form-urlencoded", body);

        JSONObject data = new JSONObject(reply).optJSONObject("data");
        String url = data == null ? "" : data.optString("url", "");
        if (url.isEmpty()) throw new IOException("ImgBB did not return a photo link");
        return url;
    }

    private static byte[] readBytes(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            byte[] bytes = new byte[(int) file.length()];
            int off = 0, n;
            while (off < bytes.length && (n = in.read(bytes, off, bytes.length - off)) > 0) off += n;
            return bytes;
        }
    }
}
