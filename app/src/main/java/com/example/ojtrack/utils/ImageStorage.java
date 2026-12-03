package com.example.ojtrack.utils;

import android.content.Context;
import android.net.Uri;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class ImageStorage {

    public static final String FOLDER_NAME = "OJTImages";

    /** Returns the OJTImages folder, creating it if it doesn't exist yet. */
    public static File getImageDir(Context context) {
        File base = context.getExternalFilesDir(null);
        if (base == null) base = context.getFilesDir(); // fallback
        File dir = new File(base, FOLDER_NAME);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    /**
     * Duplicates the picked image into OJTImages.
     * @return absolute path of the copy, or null if copying failed
     */
    public static String copyToAppFolder(Context context, Uri source) {
        File dest = new File(getImageDir(context),
                "OJT_" + System.currentTimeMillis() + guessExtension(context, source));

        try (InputStream in = context.getContentResolver().openInputStream(source);
             OutputStream out = new FileOutputStream(dest)) {

            if (in == null) return null;

            byte[] buffer = new byte[8192];
            int len;
            while ((len = in.read(buffer)) > 0) {
                out.write(buffer, 0, len);
            }
            return dest.getAbsolutePath();

        } catch (IOException e) {
            dest.delete();
            return null;
        }
    }

    public static boolean exists(String path) {
        return path != null && !path.isEmpty() && new File(path).exists();
    }

    public static void delete(String path) {
        if (path != null && !path.isEmpty()) {
            new File(path).delete();
        }
    }

    private static String guessExtension(Context context, Uri uri) {
        String mime = context.getContentResolver().getType(uri);
        String ext = mime != null
                ? MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) : null;
        return ext != null ? "." + ext : ".jpg";
    }
}