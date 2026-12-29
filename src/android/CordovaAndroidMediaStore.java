package com.heartade;

import org.apache.cordova.CordovaPlugin;
import org.apache.cordova.CallbackContext;

import org.json.JSONArray;
import org.json.JSONException;

import android.content.ContentResolver;
import android.content.Context;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

public class CordovaAndroidMediaStore extends CordovaPlugin {

    private enum ImageFormat {
        PNG("image/png", Bitmap.CompressFormat.PNG),
        JPEG("image/jpeg", Bitmap.CompressFormat.JPEG),
        WEBP("image/webp", Bitmap.CompressFormat.WEBP);

        final String mimeType;
        final Bitmap.CompressFormat compression;

        ImageFormat(String mimeType, Bitmap.CompressFormat compression) {
            this.mimeType = mimeType;
            this.compression = compression;
        }

        static ImageFormat forFileName(String fileName) {
            int dot = fileName.lastIndexOf('.');
            if (dot < 0) {
                return PNG;
            }
            String extension = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
            switch (extension) {
                case "jpg":
                case "jpeg":
                    return JPEG;
                case "webp":
                    return WEBP;
                default:
                    return PNG;
            }
        }

        void write(Bitmap bitmap, OutputStream out) throws IOException {
            Bitmap.CompressFormat outputFormat = compression;
            if (this == WEBP && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                outputFormat = Bitmap.CompressFormat.WEBP_LOSSLESS;
            }
            if (out == null || !bitmap.compress(outputFormat, 100, out)) {
                throw new IOException("Unable to encode image as " + mimeType);
            }
        }
    }

    @Override
    public boolean execute(String action, JSONArray args, CallbackContext callbackContext) throws JSONException {
        if (action.equals("store")) {
            this.store(args.getString(0), args.getString(1), args.getString(2), callbackContext);
            return true;
        }
        return false;
    }

    private void store(String byteString, String fileDir, String fileName, CallbackContext callbackContext) {
        cordova.getThreadPool().execute(() -> {
            try {
                byte[] bytes = Base64.decode(byteString, Base64.DEFAULT);
                Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bitmap == null) {
                    throw new IOException("Unable to decode image");
                }
                ImageFormat format = ImageFormat.forFileName(fileName);
                Context context = cordova.getActivity();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    storeInMediaStore(context.getContentResolver(), bitmap, fileDir, fileName, format);
                } else {
                    File pictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
                    File directory = new File(pictures, fileDir);
                    if (!directory.mkdirs() && !directory.isDirectory()) {
                        throw new IOException("Unable to create image directory");
                    }
                    File file = new File(directory, fileName);
                    try (OutputStream out = new FileOutputStream(file)) {
                        format.write(bitmap, out);
                    }
                    MediaScannerConnection.scanFile(context, new String[]{file.getAbsolutePath()},
                            new String[]{format.mimeType}, null);
                }
                callbackContext.success();
            } catch (RuntimeException | IOException e) {
                callbackContext.error(e.getMessage());
            }
        });
    }

    private void storeInMediaStore(ContentResolver resolver, Bitmap bitmap,
            String fileDir, String fileName, ImageFormat format) throws IOException {
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, format.mimeType);
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, fileDir);
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);

        Uri imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (imageUri == null) {
            throw new IOException("Unable to create MediaStore image");
        }

        try {
            try (OutputStream out = resolver.openOutputStream(imageUri)) {
                format.write(bitmap, out);
            }
            values.clear();
            values.put(MediaStore.MediaColumns.IS_PENDING, 0);
            if (resolver.update(imageUri, values, null, null) == 0) {
                throw new IOException("Unable to publish MediaStore image");
            }
        } catch (RuntimeException | IOException e) {
            try {
                resolver.delete(imageUri, null, null);
            } catch (RuntimeException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            throw e;
        }
    }
}
