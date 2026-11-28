package com.zakir.lemalar;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.core.content.FileProvider;
import androidx.webkit.WebViewAssetLoader;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.parseColor("#6B1D2F"));
        web = new WebView(this);
        setContentView(web);

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if ("appassets.androidplatform.net".equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                return true;
            }
        });
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(false);
        web.addJavascriptInterface(new Bridge(this), "Android");
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html");

        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        Reminder.ensureScheduled(this);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    static class Bridge {
        private final Activity act;
        Bridge(Activity a) { act = a; }

        @JavascriptInterface
        public void shareText(String text) {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            launch(i);
        }

        @JavascriptInterface
        public void shareImage(String dataUrl) {
            try {
                File dir = new File(act.getCacheDir(), "share");
                dir.mkdirs();
                File f = new File(dir, "lemalar-ders.png");
                try (FileOutputStream o = new FileOutputStream(f)) { o.write(decode(dataUrl)); }
                Uri uri = FileProvider.getUriForFile(act, "com.zakir.lemalar.files", f);
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("image/png");
                i.putExtra(Intent.EXTRA_STREAM, uri);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                launch(i);
            } catch (Exception e) { toast("Resim paylaşılamadı"); }
        }

        @JavascriptInterface
        public void saveImage(String dataUrl) {
            try {
                byte[] bytes = decode(dataUrl);
                String name = "lemalar-ders-" + System.currentTimeMillis() + ".png";
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                    v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                    v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Lemalar");
                    Uri uri = act.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                    try (OutputStream o = act.getContentResolver().openOutputStream(uri)) { o.write(bytes); }
                    toast("Resim Galeri'ye kaydedildi");
                } else {
                    shareImage(dataUrl);
                }
            } catch (Exception e) { toast("Resim kaydedilemedi"); }
        }

        @JavascriptInterface
        public void copy(String text) {
            ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Lem'alar", text));
        }

        @JavascriptInterface
        public void setReminder(boolean on, int day, int hour, int minute) {
            Reminder.save(act, on, day, hour, minute);
        }

        private void launch(Intent i) {
            Intent wa = new Intent(i).setPackage("com.whatsapp");
            act.runOnUiThread(() -> {
                try { act.startActivity(wa); }
                catch (Exception e) {
                    try { act.startActivity(Intent.createChooser(i, "Paylaş")); } catch (Exception ignored) {}
                }
            });
        }

        private static byte[] decode(String dataUrl) {
            return Base64.decode(dataUrl.substring(dataUrl.indexOf(',') + 1), Base64.DEFAULT);
        }

        private void toast(String t) {
            act.runOnUiThread(() -> Toast.makeText(act, t, Toast.LENGTH_SHORT).show());
        }
    }
}
