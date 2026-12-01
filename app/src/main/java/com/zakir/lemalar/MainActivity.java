package com.zakir.lemalar;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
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

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView web;
    private android.webkit.ValueCallback<Uri[]> fileCb;
    private static final int PICK_FILE = 41;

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
                String host = u.getHost() == null ? "" : u.getHost();
                if (host.endsWith("risale.online")) openInBrowser(u);
                else { try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {} }
                return true;
            }
        });
        web.setWebChromeClient(new android.webkit.WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, android.webkit.ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                try { startActivityForResult(Intent.createChooser(i, "Dosya seç"), PICK_FILE); }
                catch (Exception e) { fileCb = null; cb.onReceiveValue(null); return false; }
                return true;
            }
        });
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(false);
        bridge = new Bridge(this, web);
        web.addJavascriptInterface(bridge, "Android");
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html");

        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        Reminder.ensureScheduled(this);
    }

    /* Open in the web browser, not in another installed app that claims the link
       (the Risale-i Nur app opens at its last position and ignores the section). */
    private void openInBrowser(Uri u) { openInBrowser(this, u); }
    static void openInBrowser(Activity a, Uri u) {
        Intent i = new Intent(Intent.ACTION_VIEW, u);
        i.addCategory(Intent.CATEGORY_BROWSABLE);
        try {
            android.content.pm.ResolveInfo ri = a.getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com")), PackageManager.MATCH_DEFAULT_ONLY);
            String pkg = ri != null && ri.activityInfo != null ? ri.activityInfo.packageName : null;
            if (pkg == null || "android".equals(pkg)) {
                for (android.content.pm.ResolveInfo r : a.getPackageManager().queryIntentActivities(
                        new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com")), 0)) {
                    pkg = r.activityInfo.packageName; break;
                }
            }
            if (pkg != null && !"android".equals(pkg)) i.setPackage(pkg);
            a.startActivity(i);
        } catch (Exception e) {
            try { i.setPackage(null); a.startActivity(i); } catch (Exception ignored) {}
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_FILE || fileCb == null) return;
        Uri[] out = null;
        if (res == RESULT_OK && data != null) {
            if (data.getClipData() != null && data.getClipData().getItemCount() > 0) out = new Uri[]{data.getClipData().getItemAt(0).getUri()};
            else if (data.getData() != null) out = new Uri[]{data.getData()};
        }
        fileCb.onReceiveValue(out);
        fileCb = null;
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    static boolean pendingInstall = false;
    private Bridge bridge;

    @Override
    protected void onResume() {
        super.onResume();
        if (pendingInstall && bridge != null && (Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls())) {
            pendingInstall = false; bridge.installUpdate();
        }
    }

    static class Bridge {
        private final Activity act;
        private final WebView web;
        private final Object lock = new Object();
        Bridge(Activity a, WebView w) { act = a; web = w; }

        private SharedPreferences prefs() { return act.getSharedPreferences("backup", 0); }

        /* ---- Open a section in the Risale-i Nur app at the right page ---- */
        @JavascriptInterface
        public void openInApp(String sectionUrl, int page) {
            new Thread(() -> {
                String target = null;
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(sectionUrl).openConnection();
                    c.setConnectTimeout(10000); c.setReadTimeout(15000);
                    String html = read(c.getInputStream()); c.disconnect();
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("uygulama\\.risale\\.dev/oku/(\\d+)/(\\d+)").matcher(html);
                    if (m.find()) target = "https://uygulama.risale.dev/oku/" + m.group(1) + "/" + (page > 0 ? page : Integer.parseInt(m.group(2)));
                } catch (Exception ignored) {}
                final String t = target;
                act.runOnUiThread(() -> {
                    if (t == null) { toast("Uygulama bağlantısı bulunamadı, sitede açılıyor"); openInBrowser(act, Uri.parse(sectionUrl)); return; }
                    try { act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(t))); }
                    catch (Exception e) { openInBrowser(act, Uri.parse(sectionUrl)); }
                });
            }).start();
        }

        /* ---- In-app update from the latest GitHub release ---- */
        private static final String REL = "https://api.github.com/repos/zakirugurbiter/lemalar-ders-takibi/releases/latest";
        private static final String APK = "https://github.com/zakirugurbiter/lemalar-ders-takibi/releases/latest/download/LemalarDersi.apk";

        private long myCode() {
            try {
                android.content.pm.PackageInfo pi = act.getPackageManager().getPackageInfo(act.getPackageName(), 0);
                return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
            } catch (Exception e) { return 0; }
        }

        @JavascriptInterface
        public String getVersion() {
            try { return act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionName; }
            catch (Exception e) { return ""; }
        }

        @JavascriptInterface
        public void checkUpdate() {
            new Thread(() -> {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(REL).openConnection();
                    c.setConnectTimeout(15000); c.setReadTimeout(20000);
                    c.setRequestProperty("Accept", "application/vnd.github+json");
                    if (c.getResponseCode() != 200) { c.disconnect(); js("window.onUpToDate&&window.onUpToDate(false)"); return; }
                    String tag = new JSONObject(read(c.getInputStream())).optString("tag_name", "");
                    c.disconnect();
                    long remote = Long.parseLong(tag.substring(tag.lastIndexOf('.') + 1));
                    if (remote > myCode()) {
                        js("window.onUpdate&&window.onUpdate(" + JSONObject.quote(tag) + ")");
                        Reminder.notifyUpdate(act, tag);
                    } else js("window.onUpToDate&&window.onUpToDate(true)");
                } catch (Exception e) { js("window.onUpToDate&&window.onUpToDate(false)"); }
            }).start();
        }

        @JavascriptInterface
        public void installUpdate() {
            if (Build.VERSION.SDK_INT >= 26 && !act.getPackageManager().canRequestPackageInstalls()) {
                pendingInstall = true;
                toast("Bir kereliğine “Bu kaynaktan izin ver”i aç ve geri dön; güncelleme kendiliğinden başlar");
                act.runOnUiThread(() -> {
                    try { act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + act.getPackageName()))); }
                    catch (Exception ignored) {}
                });
                return;
            }
            new Thread(() -> {
                try {
                    File dir = new File(act.getCacheDir(), "update"); dir.mkdirs();
                    File f = new File(dir, "LemalarDersi.apk");
                    HttpURLConnection c = (HttpURLConnection) new URL(APK).openConnection();
                    c.setInstanceFollowRedirects(true);
                    c.setConnectTimeout(20000); c.setReadTimeout(60000);
                    int total = c.getContentLength(); long got = 0; int last = -1;
                    try (InputStream in = c.getInputStream(); FileOutputStream o = new FileOutputStream(f)) {
                        byte[] buf = new byte[16384]; int n;
                        while ((n = in.read(buf)) > 0) {
                            o.write(buf, 0, n); got += n;
                            int pct = total > 0 ? (int) (got * 100 / total) : -1;
                            if (pct != last && pct % 10 == 0) { last = pct; js("window.onUpdateProgress&&window.onUpdateProgress(" + pct + ")"); }
                        }
                    }
                    c.disconnect();
                    Uri uri = FileProvider.getUriForFile(act, "com.zakir.lemalar.files", f);
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(uri, "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.runOnUiThread(() -> act.startActivity(i));
                } catch (Exception e) { toast("Güncelleme indirilemedi"); js("window.onUpdateProgress&&window.onUpdateProgress(-2)"); }
            }).start();
        }

        /* Updates are downloaded in the browser and installed by the user (no install permission). */
        @JavascriptInterface
        public void openExternal(String url) {
            act.runOnUiThread(() -> openInBrowser(act, Uri.parse(url)));
        }

        /* ---- risale.online data for splitting a section into lesson parts ---- */
        @JavascriptInterface
        public void sectionStart(String id, String url) {
            new Thread(() -> {
                String res = "";
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(15000); c.setReadTimeout(30000);
                    String html = read(c.getInputStream()); c.disconnect();
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("uygulama\\.risale\\.dev/oku/(\\d+)/(\\d+)").matcher(html);
                    if (m.find()) res = m.group(1) + "/" + m.group(2);
                } catch (Exception ignored) {}
                js("window.__cb&&window.__cb(" + JSONObject.quote(id) + "," + JSONObject.quote(res) + ")");
            }).start();
        }

        @JavascriptInterface
        public void paragraphs(String id, int eser, int from, int to) {
            new Thread(() -> {
                org.json.JSONArray out = new org.json.JSONArray();
                boolean ok = true;
                try {
                    for (int a = from; a <= to; a += 8) {
                        int b = Math.min(to, a + 7);
                        HttpURLConnection c = (HttpURLConnection) new URL("https://risale.online/risale-api/paragraf?eserid=" + eser + "&ilksayfa=" + a + "&sonsayfa=" + b + "&yazi=latince").openConnection();
                        c.setConnectTimeout(15000); c.setReadTimeout(60000);
                        org.json.JSONArray arr = new org.json.JSONArray(read(c.getInputStream())); c.disconnect();
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.getJSONObject(i);
                            String h = o.optString("latince_html", "");
                            String t = h.replaceAll("<[^>]+>", " ").replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replaceAll("\\s+", " ").trim();
                            if (t.isEmpty()) continue;
                            out.put(new JSONObject().put("s", o.optInt("sayfa")).put("t", t).put("c", h.contains("hizalama-ortali")));
                        }
                    }
                } catch (Exception e) { ok = false; }
                String res = ok ? out.toString() : "";
                js("window.__cb&&window.__cb(" + JSONObject.quote(id) + "," + JSONObject.quote(res) + ")");
            }).start();
        }

        /* ---- Automatic backup to a private GitHub repository ---- */
        @JavascriptInterface
        public void setBackupConfig(String repo, String token) {
            SharedPreferences.Editor e = prefs().edit().putString("repo", repo.trim());
            if (token != null && !token.trim().isEmpty()) e.putString("token", token.trim());
            e.apply();
        }

        @JavascriptInterface
        public String getBackupInfo() {
            SharedPreferences p = prefs();
            try {
                return new JSONObject()
                        .put("repo", p.getString("repo", ""))
                        .put("hasToken", !p.getString("token", "").isEmpty())
                        .put("last", p.getString("last", ""))
                        .put("error", p.getString("error", "")).toString();
            } catch (Exception e) { return "{}"; }
        }

        @JavascriptInterface
        public void backup(String json) {
            final String repo = prefs().getString("repo", ""), token = prefs().getString("token", "");
            if (repo.isEmpty() || token.isEmpty()) return;
            new Thread(() -> {
                synchronized (lock) {
                    try {
                        String api = "https://api.github.com/repos/" + repo + "/contents/yedek.json";
                        String sha = null;
                        HttpURLConnection g = open(api, "GET", token);
                        if (g.getResponseCode() == 200) sha = new JSONObject(read(g.getInputStream())).optString("sha", null);
                        g.disconnect();
                        JSONObject body = new JSONObject()
                                .put("message", "Otomatik yedek " + now())
                                .put("content", Base64.encodeToString(json.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
                        if (sha != null) body.put("sha", sha);
                        HttpURLConnection pu = open(api, "PUT", token);
                        pu.setDoOutput(true);
                        pu.getOutputStream().write(body.toString().getBytes(StandardCharsets.UTF_8));
                        int code = pu.getResponseCode();
                        pu.disconnect();
                        if (code == 200 || code == 201) {
                            prefs().edit().putString("last", now()).putString("error", "").apply();
                            js("window.onBackup&&window.onBackup(true,'')");
                        } else fail("GitHub " + code);
                    } catch (Exception e) { fail("Bağlantı yok"); }
                }
            }).start();
        }

        @JavascriptInterface
        public void restore() {
            final String repo = prefs().getString("repo", ""), token = prefs().getString("token", "");
            new Thread(() -> {
                try {
                    HttpURLConnection g = open("https://api.github.com/repos/" + repo + "/contents/yedek.json", "GET", token);
                    int code = g.getResponseCode();
                    if (code != 200) { g.disconnect(); js("window.onRestore&&window.onRestore(null," + JSONObject.quote("GitHub " + code) + ")"); return; }
                    String c = new JSONObject(read(g.getInputStream())).getString("content");
                    g.disconnect();
                    String data = new String(Base64.decode(c, Base64.DEFAULT), StandardCharsets.UTF_8);
                    js("window.onRestore&&window.onRestore(" + JSONObject.quote(data) + ",'')");
                } catch (Exception e) { js("window.onRestore&&window.onRestore(null,'Bağlantı yok')"); }
            }).start();
        }

        private void fail(String m) {
            prefs().edit().putString("error", m).apply();
            js("window.onBackup&&window.onBackup(false," + JSONObject.quote(m) + ")");
        }
        private void js(String code) { act.runOnUiThread(() -> web.evaluateJavascript(code, null)); }
        private static String now() { return new SimpleDateFormat("dd.MM.yyyy HH:mm", new Locale("tr")).format(new Date()); }
        private static HttpURLConnection open(String url, String method, String token) throws Exception {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(15000); c.setReadTimeout(20000);
            c.setRequestProperty("Authorization", "Bearer " + token);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            c.setRequestProperty("Content-Type", "application/json");
            return c;
        }
        private static String read(InputStream in) throws Exception {
            ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        }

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
