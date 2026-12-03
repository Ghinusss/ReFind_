package com.example.refind;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.ProtocolException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Small HTTPS helper. All calls must run on a background thread. */
final class Http {
    private Http() { }

    static String request(String method, String url, String contentType, byte[] body) throws IOException {
        return request(method, url, contentType, body, null);
    }

    /** Optional Firebase ID token adds Authorization: Bearer <token>. */
    static String request(String method, String url, String contentType, byte[] body,
                          String bearerToken) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            try {
                c.setRequestMethod(method);
            } catch (ProtocolException e) {
                // Some devices refuse PATCH: send it as POST + "X-HTTP-Method-Override: PATCH" (Google APIs accept this)
                if (!"PATCH".equals(method)) throw e;
                c.setRequestMethod("POST");
                c.setRequestProperty("X-HTTP-Method-Override", "PATCH");
            }
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setRequestProperty("Accept", "application/json");
            if (bearerToken != null && !bearerToken.isEmpty()) {
                c.setRequestProperty("Authorization", "Bearer " + bearerToken);
            }
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", contentType);
                c.setFixedLengthStreamingMode(body.length);
                try (OutputStream os = c.getOutputStream()) { os.write(body); }
            }
            int code = c.getResponseCode();
            InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String reply = is == null ? "" : readAll(is);
            if (code >= 400) throw new IOException("Server replied " + code + ": " + shorten(reply));
            return reply;
        } finally { c.disconnect(); }
    }

    private static String readAll(InputStream is) throws IOException {
        try (InputStream in = is; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
    private static String shorten(String s) { return s.length() > 300 ? s.substring(0, 300) + "..." : s; }
}