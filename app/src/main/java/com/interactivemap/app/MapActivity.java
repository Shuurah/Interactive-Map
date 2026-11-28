package com.interactivemap.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.os.Message;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class MapActivity extends Activity {
    private static final String HOST = "maps.local";
    private static final int CHOOSE = 2;
    private static final int SAVE = 3;
    private String pendingExport;

    private String game;
    private SQLiteDatabase db;
    private WebView web;
    private ValueCallback<Uri[]> chooser;

    // inside a sub-map, Back returns to the parent map; the page reports whether it handled it
    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(function(){return !!(window.__navBack&&window.__navBack());})()", v -> {
            if (!"true".equals(v)) MapActivity.super.onBackPressed();
        });
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        game = getIntent().getStringExtra("game");
        File f = Games.dbFile(this, game);
        if (game == null || !Games.isDatabase(f)) {
            Toast.makeText(this, "Map data not installed", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        try {
            db = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READONLY);
        } catch (Exception e) {
            Toast.makeText(this, "Map data is corrupted - delete and download it again", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        web = new WebView(this);
        setContentView(web);
        configure(web);
        web.addJavascriptInterface(new Bridge(), "AndroidApp");
        web.setWebChromeClient(new Chrome());
        web.loadUrl("https://" + HOST + "/" + game + "/index.html");
    }

    private void configure(WebView w) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportMultipleWindows(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        w.setWebViewClient(new Client());
    }

    private static final Map<String, String> MIME = new HashMap<>();
    static {
        MIME.put("html", "text/html");
        MIME.put("js", "text/javascript");
        MIME.put("css", "text/css");
        MIME.put("json", "application/json");
        MIME.put("png", "image/png");
        MIME.put("jpg", "image/jpeg");
        MIME.put("jpeg", "image/jpeg");
        MIME.put("webp", "image/webp");
        MIME.put("gif", "image/gif");
        MIME.put("svg", "image/svg+xml");
        MIME.put("woff2", "font/woff2");
        MIME.put("pbf", "application/x-protobuf");
    }

    private WebResourceResponse respond(String mime, int code, InputStream in) {
        Map<String, String> h = new HashMap<>();
        h.put("Access-Control-Allow-Origin", "*");
        return new WebResourceResponse(mime, null, code, code == 200 ? "OK" : "Not Found", h, in);
    }

    // rows over ~2 MB don't fit a CursorWindow, so big blobs are read in chunks
    private byte[] readBlob(String rel) {
        try {
            int len;
            try (Cursor c = db.rawQuery("SELECT length(data) FROM files WHERE path = ?", new String[]{rel})) {
                if (!c.moveToFirst()) return null;
                len = c.getInt(0);
            }
            byte[] out = new byte[len];
            final int CH = 512 * 1024;
            for (int off = 0; off < len; off += CH) {
                try (Cursor c = db.rawQuery("SELECT substr(data, ?, ?) FROM files WHERE path = ?",
                    new String[]{String.valueOf(off + 1), String.valueOf(Math.min(CH, len - off)), rel})) {
                    if (!c.moveToFirst()) return null;
                    byte[] part = c.getBlob(0);
                    System.arraycopy(part, 0, out, off, part.length);
                }
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private WebResourceResponse serve(Uri uri) {
        String path = uri.getPath() == null ? "" : uri.getPath();
        String prefix = "/" + game + "/";
        if (!path.startsWith(prefix)) return respond("text/plain", 404, new ByteArrayInputStream(new byte[0]));
        String rel = path.substring(prefix.length());
        String ext = rel.contains(".") ? rel.substring(rel.lastIndexOf('.') + 1).toLowerCase() : "";
        String mime = MIME.containsKey(ext) ? MIME.get(ext) : "application/octet-stream";
        try {
            if (rel.startsWith("tiles/") || rel.startsWith("assets/media/")) {
                byte[] b = readBlob(rel);
                if (b != null) return respond(mime, 200, new ByteArrayInputStream(b));
                return respond(mime, 404, new ByteArrayInputStream(new byte[0]));
            }
            if (rel.startsWith("data/")) {
                byte[] b = readBlob(rel);
                if (b != null) return respond(mime, 200, new ByteArrayInputStream(b));
            }
            return respond(mime, 200, getAssets().open(game + "/" + rel));
        } catch (IOException e) {
            return respond(mime, 404, new ByteArrayInputStream(new byte[0]));
        }
    }

    private class Client extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            return HOST.equals(u.getHost()) ? serve(u) : null;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (HOST.equals(u.getHost())) return false;
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, u));
            } catch (Exception ignored) {
            }
            return true;
        }
    }

    private class Chrome extends WebChromeClient {
        @Override
        public boolean onJsAlert(WebView v, String url, String msg, JsResult r) {
            new AlertDialog.Builder(MapActivity.this).setMessage(msg)
                .setPositiveButton(android.R.string.ok, (d, i) -> r.confirm())
                .setOnCancelListener(d -> r.confirm()).show();
            return true;
        }

        @Override
        public boolean onJsConfirm(WebView v, String url, String msg, JsResult r) {
            new AlertDialog.Builder(MapActivity.this).setMessage(msg)
                .setPositiveButton(android.R.string.ok, (d, i) -> r.confirm())
                .setNegativeButton(android.R.string.cancel, (d, i) -> r.cancel())
                .setOnCancelListener(d -> r.cancel()).show();
            return true;
        }

        @Override
        public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
            if (chooser != null) chooser.onReceiveValue(null);
            chooser = cb;
            try {
                startActivityForResult(p.createIntent(), CHOOSE);
            } catch (Exception e) {
                chooser = null;
                return false;
            }
            return true;
        }

        // target=_blank links: images open in an in-app viewer, other sites in the browser
        @Override
        public boolean onCreateWindow(WebView v, boolean dialog, boolean gesture, Message msg) {
            WebView tmp = new WebView(MapActivity.this);
            tmp.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) {
                    open(r.getUrl());
                    w.post(w::destroy);
                    return true;
                }

                @Override
                public void onPageStarted(WebView w, String url, android.graphics.Bitmap b) {
                    if (url != null && !url.equals("about:blank")) {
                        w.stopLoading();
                        open(Uri.parse(url));
                        w.post(w::destroy);
                    }
                }

                private void open(Uri u) {
                    if (HOST.equals(u.getHost())) viewer(u);
                    else {
                        try {
                            startActivity(new Intent(Intent.ACTION_VIEW, u));
                        } catch (Exception ignored) {
                        }
                    }
                }
            });
            ((WebView.WebViewTransport) msg.obj).setWebView(tmp);
            msg.sendToTarget();
            return true;
        }

        @Override
        public boolean onConsoleMessage(ConsoleMessage m) {
            return super.onConsoleMessage(m);
        }
    }

    private Dialog viewerDialog;

    private void viewer(Uri u) {
        if (viewerDialog != null && viewerDialog.isShowing()) return;
        WebView w = new WebView(this);
        configure(w);
        w.setBackgroundColor(0xFF000000);
        w.loadUrl(u.toString());
        Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        d.setContentView(w, new ViewGroup.LayoutParams(-1, -1));
        d.setOnDismissListener(x -> { w.destroy(); viewerDialog = null; });
        viewerDialog = d;
        d.show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == CHOOSE && chooser != null) {
            chooser.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            chooser = null;
        } else if (req == SAVE && res == RESULT_OK && data != null && pendingExport != null) {
            try (java.io.OutputStream o = getContentResolver().openOutputStream(data.getData())) {
                o.write(pendingExport.getBytes("UTF-8"));
                Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
            pendingExport = null;
        }
    }

    private class Bridge {
        @JavascriptInterface
        public void saveFile(String name, String text) {
            runOnUiThread(() -> {
                try {
                    pendingExport = text;
                    Intent s = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json").putExtra(Intent.EXTRA_TITLE, name);
                    startActivityForResult(s, SAVE);
                } catch (Exception e) {
                    Toast.makeText(MapActivity.this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) web.destroy();
        if (db != null) db.close();
        super.onDestroy();
    }
}
