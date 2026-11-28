package com.interactivemap.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.app.AlertDialog;
import android.graphics.drawable.GradientDrawable;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.content.SharedPreferences;
import android.text.InputType;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.ProgressBar;
import java.net.HttpURLConnection;
import java.net.URL;
import android.widget.EditText;
import android.widget.Toast;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class LauncherActivity extends Activity {
    private static final int PICK = 1;
    private static final int SAVE_ZIP = 4;
    private static final int LOAD_ZIP = 5;
    private TextView settingsStatus;
    private byte[] pendingZip;
    private int current = -1;
    private Button openBtn, deleteBtn, selectBtn, downloadBtn, pauseBtn, cancelBtn;
    private ProgressBar progress;
    private volatile boolean busy;
    private TextView status;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        showList();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (current >= 0) { refresh(); poll(current); }
        if (current == -4 && pendingApk != null && canInstall()) installApk(pendingApk);
        if (getIntent().getBooleanExtra("update", false)) {
            getIntent().removeExtra("update");
            showUpdates();
            checkUpdate();
        } else if (current == -1) autoCheck();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
    }

    // while the app is open, the hourly check also runs here (the background job covers the closed app)
    private void autoCheck() {
        final SharedPreferences sp = prefs();
        final String slug = repoSlug();
        if (!sp.getBoolean("auto_update", false) || slug == null || checking
            || System.currentTimeMillis() - sp.getLong("update_last_check", 0) < UpdateChecker.HOUR) return;
        sp.edit().putLong("update_last_check", System.currentTimeMillis()).apply();
        new Thread(() -> {
            try {
                final String[] r = UpdateChecker.latest(this, slug);
                if (r.length > 1) runOnUiThread(() -> {
                    if (current != -1) return;
                    new AlertDialog.Builder(this)
                        .setTitle("Update available")
                        .setMessage("Version " + r[0] + " is available (installed " + appVersion() + "). Install it now?")
                        .setPositiveButton("Install", (d, w) -> { showUpdates(); checkUpdate(); })
                        .setNegativeButton("Later", null)
                        .show();
                });
            } catch (Exception ignored) {
            }
        }).start();
    }

    @Override
    public void onBackPressed() {
        if (current == -5 || current == -6) showSettings();
        else if (current == -3 || current == -4) showUpdatesDownloads();
        else if (current != -1) showList();
        else if (searchBox != null && searchBox.getVisibility() == View.VISIBLE) closeSearch();
        else super.onBackPressed();
    }

    private EditText searchBox;

    private void closeSearch() {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
        searchBox.setText("");
        searchBox.setVisibility(View.GONE);
        View p = (View) searchBox.getParent();
        p.setFocusableInTouchMode(true);
        p.requestFocus();
    }

    private LinearLayout page() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(20, 20, 24));
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);
        return root;
    }

    private TextView text(String t, int size, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(size);
        v.setTextColor(color);
        return v;
    }

    private ImageView card(int i) {
        ImageView img = new ImageView(this);
        img.setImageResource(getResources().getIdentifier(
            "card_" + Games.IDS[i], "drawable", getPackageName()));
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setAdjustViewBounds(true);
        return img;
    }

    private void showList() {
        current = -1;
        LinearLayout root = page();
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, 0, 0, dp(16));
        ImageView searchIcon = new ImageView(this);
        searchIcon.setImageResource(android.R.drawable.ic_menu_search);
        searchIcon.setColorFilter(Color.WHITE);
        searchIcon.setPadding(dp(8), 0, dp(8), 0);
        final boolean gridOn = prefs().getBoolean("grid_view", false);
        // shows the layout it switches to
        View toggle = new View(this) {
            @Override
            protected void onDraw(android.graphics.Canvas c) {
                android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                p.setColor(Color.WHITE);
                float s = dp(20), x = (getWidth() - s) / 2, y = (getHeight() - s) / 2, r = dp(2);
                if (!gridOn) {
                    float q = s * 0.42f;
                    for (int i = 0; i < 2; i++)
                        for (int j = 0; j < 2; j++) {
                            float l = x + i * (s - q), t = y + j * (s - q);
                            c.drawRoundRect(l, t, l + q, t + q, r, r, p);
                        }
                } else {
                    float h = s * 0.2f;
                    for (int i = 0; i < 3; i++) {
                        float t = y + i * (s - h) / 2;
                        c.drawRoundRect(x, t, x + s, t + h, r, r, p);
                    }
                }
            }
        };
        toggle.setContentDescription(gridOn ? "Show 1 column" : "Show 2 columns");
        pressFx(toggle);
        toggle.setOnClickListener(v -> {
            prefs().edit().putBoolean("grid_view", !gridOn).apply();
            showList();
        });
        TextView title = text("Interactive Map", 28, Color.WHITE);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setPadding(dp(4), 0, 0, 0);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(searchIcon, new LinearLayout.LayoutParams(dp(44), dp(36)));
        bar.addView(toggle, new LinearLayout.LayoutParams(dp(44), dp(36)));
        TextView cog = text("\u2699", 28, Color.WHITE);
        cog.setPadding(dp(8), 0, dp(8), 0);
        pressFx(cog);
        cog.setOnClickListener(v -> showSettings());
        cog.setMinWidth(dp(44));
        cog.setGravity(Gravity.CENTER);
        bar.addView(cog);
        root.addView(bar);

        final EditText search = new EditText(this) {
            // fires even while the keyboard is open, before the keyboard consumes Back
            @Override
            public boolean onKeyPreIme(int keyCode, KeyEvent event) {
                if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP && hasFocus()) {
                    closeSearch();
                    return true;
                }
                return super.onKeyPreIme(keyCode, event);
            }
        };
        searchBox = search;
        search.setHint("Search a game");
        search.setHintTextColor(Color.GRAY);
        search.setTextColor(Color.WHITE);
        search.setSingleLine();
        search.setVisibility(View.GONE);
        root.addView(search, new LinearLayout.LayoutParams(-1, -2));
        final boolean grid = prefs().getBoolean("grid_view", false);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        final TextView none = text("No game found", 16, Color.LTGRAY);
        none.setGravity(Gravity.CENTER);
        none.setPadding(0, dp(16), 0, 0);
        none.setVisibility(View.GONE);
        final View[] items = new View[Games.IDS.length];
        // favorites first, each group keeps the usual order
        java.util.List<Integer> order = new java.util.ArrayList<>();
        for (int i = 0; i < Games.IDS.length; i++) if (isFavorite(i)) order.add(i);
        for (int i = 0; i < Games.IDS.length; i++) if (!isFavorite(i)) order.add(i);
        for (int i : order) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.rgb(34, 34, 42));
            bg.setCornerRadius(dp(10));
            item.setBackground(bg);
            item.setClipToOutline(true);
            item.addView(card(i), new LinearLayout.LayoutParams(-1, -2));
            TextView name = text(Games.NAMES[i], grid ? 13 : 18, Color.WHITE);
            name.setPadding(dp(grid ? 8 : 14), dp(grid ? 6 : 10), dp(grid ? 8 : 14), dp(grid ? 8 : 12));
            if (grid) { name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.END); }
            item.addView(name);
            pressFx(item);
            item.setOnClickListener(v -> showGame(idx));
            FrameLayout wrap = new FrameLayout(this);
            wrap.addView(item, new FrameLayout.LayoutParams(-1, -2));
            View flag = flagView(isFavorite(i));
            flag.setContentDescription("Favorite");
            flag.setOnClickListener(v -> {
                setFavorite(idx, !isFavorite(idx));
                showList();
            });
            FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(dp(grid ? 22 : 30), dp(grid ? 31 : 42), Gravity.TOP | Gravity.END);
            fp.rightMargin = dp(grid ? 8 : 14);
            wrap.addView(flag, fp);
            items[i] = wrap;
        }
        final Runnable reflow = () -> {
            for (View v : items) if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
            list.removeAllViews();
            LinearLayout row = null;
            int n = 0;
            for (int i : order) {
                if (items[i].getVisibility() != View.VISIBLE) continue;
                if (grid) {
                    if (n % 2 == 0) {
                        row = new LinearLayout(this);
                        list.addView(row, new LinearLayout.LayoutParams(-1, -2));
                    }
                    LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(0, -2, 1);
                    gp.setMargins(dp(4), 0, dp(4), dp(8));
                    row.addView(items[i], gp);
                } else {
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                    lp.bottomMargin = dp(16);
                    list.addView(items[i], lp);
                }
                n++;
            }
            if (grid && n % 2 == 1) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
            list.addView(none);
        };
        reflow.run();
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
            public void afterTextChanged(Editable e) {
                String q = e.toString();
                int shown = 0;
                for (int i = 0; i < items.length; i++) {
                    boolean m = Games.matches(i, q);
                    items[i].setVisibility(m ? View.VISIBLE : View.GONE);
                    if (m) shown++;
                }
                none.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
                reflow.run();
            }
        });
        pressFx(searchIcon);
        searchIcon.setOnClickListener(v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (search.getVisibility() == View.VISIBLE) {
                search.setText("");
                search.setVisibility(View.GONE);
                imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
            } else {
                search.setVisibility(View.VISIBLE);
                search.requestFocus();
                imm.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
            }
        });
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private boolean isFavorite(int i) {
        return java.util.Arrays.asList(prefs().getString("favorites", "").split(",")).contains(Games.IDS[i]);
    }

    private void setFavorite(int i, boolean on) {
        java.util.List<String> l = new java.util.ArrayList<>(java.util.Arrays.asList(prefs().getString("favorites", "").split(",")));
        l.remove("");
        l.remove(Games.IDS[i]);
        if (on) l.add(Games.IDS[i]);
        prefs().edit().putString("favorites", android.text.TextUtils.join(",", l)).apply();
    }

    // vertical flag (ribbon with a notch at the bottom) holding a star; gold when the game is a favorite
    private View flagView(final boolean fav) {
        return new View(this) {
            @Override
            protected void onDraw(android.graphics.Canvas c) {
                float w = getWidth(), h = getHeight();
                android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                android.graphics.Path flag = new android.graphics.Path();
                flag.moveTo(0, 0);
                flag.lineTo(w, 0);
                flag.lineTo(w, h);
                flag.lineTo(w / 2, h * 0.82f);
                flag.lineTo(0, h);
                flag.close();
                p.setColor(fav ? Color.rgb(255, 193, 7) : Color.argb(170, 0, 0, 0));
                c.drawPath(flag, p);
                android.graphics.Path star = new android.graphics.Path();
                float cx = w / 2, cy = h * 0.40f, R = w * 0.36f, r = R * 0.45f;
                for (int i = 0; i < 10; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 5;
                    float rad = i % 2 == 0 ? R : r;
                    float x = cx + (float) Math.cos(a) * rad, y = cy + (float) Math.sin(a) * rad;
                    if (i == 0) star.moveTo(x, y);
                    else star.lineTo(x, y);
                }
                star.close();
                if (fav) {
                    p.setColor(Color.rgb(20, 20, 24));
                } else {
                    p.setStyle(android.graphics.Paint.Style.STROKE);
                    p.setStrokeWidth(dp(2));
                    p.setColor(Color.WHITE);
                }
                c.drawPath(star, p);
            }
        };
    }

    private void showSettings() {
        current = -2;
        LinearLayout root = page();
        TextView back = text("\u2190", 30, Color.WHITE);
        back.setPadding(dp(8), 0, dp(16), dp(8));
        pressFx(back);
        back.setOnClickListener(v -> showList());
        root.addView(back, new LinearLayout.LayoutParams(-2, -2));
        TextView title = text("Settings", 24, Color.WHITE);
        title.setPadding(0, 0, 0, dp(16));
        root.addView(title);
        Button upd = button("Updates and downloads");
        upd.setOnClickListener(v -> showUpdatesDownloads());
        root.addView(upd);
        Button dbs = button("Databases and saves");
        dbs.setOnClickListener(v -> showDatabases());
        root.addView(dbs);
        setContentView(root);
    }

    private void showUpdatesDownloads() {
        current = -6;
        LinearLayout root = page();
        TextView back = text("\u2190", 30, Color.WHITE);
        back.setPadding(dp(8), 0, dp(16), dp(8));
        pressFx(back);
        back.setOnClickListener(v -> showSettings());
        root.addView(back, new LinearLayout.LayoutParams(-2, -2));
        TextView title = text("Updates and downloads", 24, Color.WHITE);
        title.setPadding(0, 0, 0, dp(16));
        root.addView(title);
        final TextView current = text("", 14, Color.LTGRAY);
        current.setPadding(0, dp(8), 0, 0);
        current.setText(serverText());
        Button add = button("Add server url (to get maps)");
        add.setOnClickListener(v -> {
            final EditText in = new EditText(this);
            in.setSingleLine();
            in.setHint("https://example.com or 192.168.1.10:8080");
            in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            new AlertDialog.Builder(this)
                .setTitle("Add server url")
                .setMessage("Web address or IP of a server hosting the maps. You can add several; each one is tried when downloading.")
                .setView(in)
                .setPositiveButton("Add", (d, w) -> {
                    String u = normalizeUrl(in.getText().toString());
                    if (u.isEmpty()) return;
                    java.util.List<String> l = servers();
                    if (l.contains(u)) {
                        Toast.makeText(this, "Address already registered", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    l.add(u);
                    saveServers(l);
                    current.setText(serverText());
                    Toast.makeText(this, "Server added", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
        });
        Button addresses = button("Current address");
        addresses.setOnClickListener(v -> showAddresses());
        Button updates = button("Updates");
        updates.setOnClickListener(v -> showUpdates());
        Button links = button("Check for links");
        links.setOnClickListener(v -> checkLinks(current));
        root.addView(add);
        root.addView(links);
        root.addView(addresses);
        root.addView(updates);
        root.addView(current);
        setContentView(root);
    }

    private void showDatabases() {
        current = -5;
        LinearLayout root = page();
        TextView back = text("\u2190", 30, Color.WHITE);
        back.setPadding(dp(8), 0, dp(16), dp(8));
        pressFx(back);
        back.setOnClickListener(v -> showSettings());
        root.addView(back, new LinearLayout.LayoutParams(-2, -2));
        TextView title = text("Databases and saves", 24, Color.WHITE);
        title.setPadding(0, 0, 0, dp(16));
        root.addView(title);
        final TextView saveStatus = text("", 14, Color.LTGRAY);
        saveStatus.setPadding(0, dp(8), 0, 0);
        Button saveAll = button("Save all maps (progress as zip)");
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(56));
        sp.topMargin = dp(24);
        saveAll.setLayoutParams(sp);
        saveAll.setOnClickListener(v -> exportProgress(saveStatus));
        settingsStatus = saveStatus;
        Button loadAll = button("Load all maps progress (from zip)");
        loadAll.setOnClickListener(v -> {
            Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            startActivityForResult(in, LOAD_ZIP);
        });
        Button deleteAll = button("Delete all databases");
        LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(-1, dp(56));
        dp2.topMargin = dp(24);
        deleteAll.setLayoutParams(dp2);
        deleteAll.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Delete all databases?")
            .setMessage("This will permanently delete the map data of every game from this device. "
                + "You will need to download or select the databases again to use the maps."
                + "\n\nYour saves (found locations) will not be lost.")
            .setPositiveButton("Delete all", (d, w) -> {
                int n = 0;
                for (String g : Games.IDS) if (Games.dbFile(this, g).delete()) n++;
                settingsStatus.setText(n + " database(s) deleted.");
            })
            .setNegativeButton("Cancel", null)
            .show());
        root.addView(saveAll);
        root.addView(loadAll);
        root.addView(deleteAll);
        TextView danger = text("DANGER ZONE", 16, Color.rgb(255, 82, 82));
        danger.setTypeface(null, android.graphics.Typeface.BOLD);
        danger.setPadding(0, dp(32), 0, dp(4));
        Button deleteSaves = button("Delete every save (all games)");
        deleteSaves.setTextColor(Color.rgb(255, 82, 82));
        deleteSaves.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Delete every save?")
            .setMessage("This will permanently erase the found locations and filters of ALL games on this device."
                + "\n\nThis cannot be undone. Export your progress first if you want a backup.")
            .setPositiveButton("Delete all saves", (d, w) -> new AlertDialog.Builder(this)
                .setTitle("Are you sure?")
                .setMessage("Every save of every game will be lost.")
                .setPositiveButton("Yes, delete", (d2, w2) -> deleteSaves(Games.IDS, settingsStatus, "All saves deleted"))
                .setNegativeButton("Cancel", null)
                .show())
            .setNegativeButton("Cancel", null)
            .show());
        root.addView(danger);
        root.addView(deleteSaves);
        root.addView(saveStatus);
        setContentView(root);
    }

    // Progress lives in the map WebView's localStorage (origin https://maps.local),
    // so a headless WebView on the same origin is used to read it.
    private void exportProgress(final TextView out) {
        out.setText("Collecting progress...");
        final WebView w = new WebView(this);
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setDomStorageEnabled(true);
        w.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return new WebResourceResponse("text/html", "UTF-8",
                    new ByteArrayInputStream("<html></html>".getBytes()));
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                v.evaluateJavascript("(function(){var o={};for(var i=0;i<localStorage.length;i++){"
                    + "var k=localStorage.key(i);o[k]=localStorage.getItem(k);}return JSON.stringify(o);})()",
                    (ValueCallback<String>) val -> {
                        try {
                            String json = (String) new JSONTokener(val).nextValue();
                            pendingZip = buildZip(new JSONObject(json));
                            w.destroy();
                            out.setText("");
                            Intent in = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip")
                                .putExtra(Intent.EXTRA_TITLE, "hyrule-maps-progress.zip");
                            startActivityForResult(in, SAVE_ZIP);
                        } catch (Exception e) {
                            w.destroy();
                            out.setText("Could not read progress: " + e.getMessage());
                        }
                    });
            }
        });
        w.loadUrl("https://maps.local/_storage.html");
    }

    private void importProgress(Uri uri) {
        final Map<String, String> toStore = new LinkedHashMap<>();
        final StringBuilder summary = new StringBuilder();
        try (ZipInputStream z = new ZipInputStream(getContentResolver().openInputStream(uri))) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                String name = e.getName();
                for (String g : Games.IDS) {
                    if (!name.equals(g + "-progress.json")) continue;
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = z.read(buf)) > 0) bos.write(buf, 0, n);
                    JSONObject src = new JSONObject(bos.toString("UTF-8"));
                    JSONArray found = src.getJSONArray("found");
                    if (src.has("visible")) toStore.put(g + ".visible.v1", src.getJSONArray("visible").toString());
                    if (src.has("show_dlc")) toStore.put(g + ".showdlc.v1", src.getBoolean("show_dlc") ? "1" : "0");
                    JSONObject o = new JSONObject();
                    for (int i = 0; i < found.length(); i++) o.put(String.valueOf(found.get(i)), 1);
                    toStore.put(g + ".found.v1", o.toString());
                    summary.append("\n").append(Games.NAMES[java.util.Arrays.asList(Games.IDS).indexOf(g)])
                        .append(": ").append(found.length()).append(" found")
                        .append(src.has("visible") ? ", filters" : "");
                }
            }
        } catch (Exception ex) {
            settingsStatus.setText("Import failed: not a valid progress zip (" + ex.getMessage() + ")");
            return;
        }
        if (toStore.isEmpty()) {
            settingsStatus.setText("Import failed: no progress files found in this zip.");
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle("Replace progress?")
            .setMessage("The progress of these maps will be replaced by the one in the zip:" + summary)
            .setPositiveButton("Replace", (d, w) -> applyProgress(toStore))
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applyProgress(final Map<String, String> items) {
        final TextView out = settingsStatus;
        out.setText("Importing progress...");
        final WebView w = new WebView(this);
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setDomStorageEnabled(true);
        w.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return new WebResourceResponse("text/html", "UTF-8",
                    new ByteArrayInputStream("<html></html>".getBytes()));
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                StringBuilder js = new StringBuilder();
                for (Map.Entry<String, String> en : items.entrySet())
                    js.append("localStorage.setItem(").append(JSONObject.quote(en.getKey())).append(",")
                        .append(JSONObject.quote(en.getValue())).append(");");
                js.append("localStorage.length;");
                v.evaluateJavascript(js.toString(), (ValueCallback<String>) val -> {
                    w.destroy();
                    out.setText("Progress imported for " + items.size() + " map(s).");
                });
            }
        });
        w.loadUrl("https://maps.local/_storage.html");
    }

    private void deleteSaves(final String[] games, final TextView out, final String done) {
        out.setText("Deleting saves...");
        final WebView w = new WebView(this);
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setDomStorageEnabled(true);
        w.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return new WebResourceResponse("text/html", "UTF-8",
                    new ByteArrayInputStream("<html></html>".getBytes()));
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                StringBuilder ids = new StringBuilder();
                for (String g : games) ids.append(ids.length() > 0 ? "," : "").append(JSONObject.quote(g));
                v.evaluateJavascript("(function(){var g=[" + ids + "],n=0,ks=[];"
                    + "for(var i=0;i<localStorage.length;i++)ks.push(localStorage.key(i));"
                    + "ks.forEach(function(k){if(g.some(function(x){return k.indexOf(x+'.')===0;})){localStorage.removeItem(k);n++;}});"
                    + "return n;})()", (ValueCallback<String>) val -> {
                    w.destroy();
                    out.setText(done + " (" + val + " entries).");
                });
            }
        });
        w.loadUrl("https://maps.local/_storage.html");
    }

    private byte[] buildZip(JSONObject storage) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(bos)) {
            for (String g : Games.IDS) {
                JSONArray found = new JSONArray();
                String raw = storage.optString(g + ".found.v1", "");
                if (!raw.isEmpty()) {
                    JSONObject o = new JSONObject(raw);
                    java.util.Iterator<String> it = o.keys();
                    while (it.hasNext()) found.put(it.next());
                }
                JSONObject doc = new JSONObject();
                doc.put("version", 1);
                doc.put("exported_at", new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",
                    java.util.Locale.US).format(new java.util.Date()));
                doc.put("found", found);
                String vis = storage.optString(g + ".visible.v1", "");
                if (!vis.isEmpty()) doc.put("visible", new JSONArray(vis));
                String dlc = storage.optString(g + ".showdlc.v1", "");
                if (!dlc.isEmpty()) doc.put("show_dlc", dlc.equals("1"));
                z.putNextEntry(new ZipEntry(g + "-progress.json"));
                z.write(doc.toString(2).getBytes("UTF-8"));
                z.closeEntry();
            }
        }
        return bos.toByteArray();
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("settings", MODE_PRIVATE);
    }

    private String normalizeUrl(String raw) {
        String u = raw.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    private java.util.List<String> servers() {
        java.util.List<String> l = new java.util.ArrayList<>();
        String raw = prefs().getString("server_urls", null);
        if (raw == null) raw = prefs().getString("server_url", "");
        for (String x : raw.split("\\n")) if (!x.trim().isEmpty()) l.add(x.trim());
        return l;
    }

    private void saveServers(java.util.List<String> l) {
        prefs().edit().putString("server_urls", android.text.TextUtils.join("\n", l)).remove("server_url").apply();
    }

    // fetches database_links.json from the root of the configured repo; the file lists more server addresses
    // (quoted strings, possibly inside {} or []) and an empty file adds nothing
    private void checkLinks(final TextView label) {
        final String slug = repoSlug();
        if (slug == null) {
            Toast.makeText(this, "No valid repo link set - use Updates > Repo link first", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "Checking for links...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            java.util.List<String> found = new java.util.ArrayList<>();
            boolean reached = false;
            for (String branch : new String[]{"HEAD", "main", "master"}) {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL("https://raw.githubusercontent.com/" + slug + "/" + branch + "/database_links.json").openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(8000);
                    if (c.getResponseCode() != 200) continue;
                    reached = true;
                    ByteArrayOutputStream o = new ByteArrayOutputStream();
                    try (InputStream in = c.getInputStream()) {
                        byte[] buf = new byte[4096];
                        int n;
                        while ((n = in.read(buf)) > 0 && o.size() < 1 << 20) o.write(buf, 0, n);
                    }
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"([^\"]+)\"").matcher(o.toString("UTF-8"));
                    while (m.find()) {
                        String u = normalizeUrl(m.group(1));
                        if (!u.isEmpty() && !found.contains(u)) found.add(u);
                    }
                    break;
                } catch (Exception ignored) {
                }
            }
            java.util.List<String> cur = servers();
            int added = 0;
            for (String u : found) {
                if (!cur.contains(u)) {
                    cur.add(u);
                    added++;
                }
            }
            if (added > 0) saveServers(cur);
            final int n = added;
            final boolean ok = reached;
            runOnUiThread(() -> {
                label.setText(serverText());
                Toast.makeText(this, !ok ? "Could not reach database_links.json in the repo" : n == 0 ? "No new links" : n + (n == 1 ? " link added" : " links added"), Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private String serverText() {
        int n = servers().size();
        return n == 0 ? "No server set" : n + (n == 1 ? " server registered" : " servers registered");
    }

    private File pendingApk;
    private boolean checking;
    private TextView updStatus;
    private ProgressBar updProgress;

    private String repoSlug() {
        return UpdateChecker.slug(prefs().getString("update_repo", ""));
    }

    private void showUpdates() {
        current = -4;
        LinearLayout root = page();
        TextView back = text("\u2190", 30, Color.WHITE);
        back.setPadding(dp(8), 0, dp(16), dp(8));
        pressFx(back);
        back.setOnClickListener(v -> showUpdatesDownloads());
        root.addView(back, new LinearLayout.LayoutParams(-2, -2));
        TextView title = text("Updates", 24, Color.WHITE);
        title.setPadding(0, 0, 0, dp(16));
        root.addView(title);
        final TextView info = text("", 14, Color.LTGRAY);
        info.setPadding(0, dp(8), 0, dp(8));
        String r = prefs().getString("update_repo", "");
        info.setText("Installed version: " + appVersion() + "\nRepository: " + (r.isEmpty() ? "none set" : r));
        Button repo = button("Repo link");
        repo.setOnClickListener(v -> {
            final EditText in = new EditText(this);
            in.setSingleLine();
            in.setHint("https://github.com/owner/repo");
            in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            String cur = prefs().getString("update_repo", "");
            in.setText(cur);
            in.setSelection(cur.length());
            new AlertDialog.Builder(this)
                .setTitle("Repo link")
                .setMessage("GitHub repository that publishes the app releases (public).")
                .setView(in)
                .setPositiveButton("Save", (d, w) -> {
                    String u = in.getText().toString().trim();
                    prefs().edit().putString("update_repo", u).apply();
                    if (!u.isEmpty() && repoSlug() == null) Toast.makeText(this, "That does not look like a GitHub repository", Toast.LENGTH_LONG).show();
                    showUpdates();
                })
                .setNegativeButton("Cancel", null)
                .show();
        });
        Button check = button("Check for update");
        check.setOnClickListener(v -> checkUpdate());
        updStatus = text("", 14, Color.LTGRAY);
        updStatus.setPadding(0, dp(12), 0, dp(6));
        updProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        updProgress.setMax(100);
        updProgress.setVisibility(View.GONE);
        final android.widget.CheckBox auto = new android.widget.CheckBox(this);
        auto.setText("Check for updates every hour");
        auto.setTextColor(Color.WHITE);
        auto.setChecked(prefs().getBoolean("auto_update", false));
        auto.setOnCheckedChangeListener((v, on) -> {
            prefs().edit().putBoolean("auto_update", on).apply();
            if (on && repoSlug() == null) Toast.makeText(this, "Set a repo link first", Toast.LENGTH_SHORT).show();
            if (on && android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 8);
            }
            UpdateChecker.schedule(this, on);
        });
        root.addView(info);
        root.addView(repo);
        root.addView(check);
        root.addView(auto);
        root.addView(updStatus);
        root.addView(updProgress, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    private String appVersion() {
        return UpdateChecker.version(this);
    }

    private void updMsg(final String m) {
        runOnUiThread(() -> { if (current == -4 && updStatus != null) updStatus.setText(m); });
    }

    private void checkUpdate() {
        if (checking) return;
        final String slug = repoSlug();
        if (slug == null) {
            updStatus.setText(prefs().getString("update_repo", "").isEmpty() ? "No repo link set - use \"Repo link\" first." : "The repo link is not a valid GitHub repository.");
            return;
        }
        checking = true;
        updStatus.setText("Checking for updates...");
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://api.github.com/repos/" + slug + "/releases/latest").openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "InteractiveMapApp");
                int code = c.getResponseCode();
                if (code == 404) throw new Exception("no release found for " + slug);
                if (code != 200) throw new Exception("GitHub answered HTTP " + code);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                try (InputStream in = c.getInputStream()) {
                    byte[] b = new byte[8192];
                    int n;
                    while ((n = in.read(b)) > 0) bo.write(b, 0, n);
                }
                JSONObject rel = new JSONObject(bo.toString("UTF-8"));
                String tag = rel.optString("tag_name", "");
                String cur = appVersion();
                if (tag.isEmpty() || !UpdateChecker.newer(tag, cur)) {
                    updMsg("You are up to date (installed " + cur + ", latest " + (tag.isEmpty() ? "unknown" : tag) + ").");
                    return;
                }
                String apkUrl = null;
                JSONArray assets = rel.optJSONArray("assets");
                for (int i = 0; assets != null && i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.optString("name").toLowerCase().endsWith(".apk")) {
                        apkUrl = a.getString("browser_download_url");
                        break;
                    }
                }
                if (apkUrl == null) throw new Exception("release " + tag + " has no .apk file attached");
                downloadApk(apkUrl, tag);
            } catch (Exception e) {
                updMsg("Update check failed: " + e.getMessage());
            } finally {
                checking = false;
            }
        }).start();
    }

    private void downloadApk(String url, String tag) throws Exception {
        File dir = new File(getCacheDir(), "exports");
        dir.mkdirs();
        File apk = new File(dir, "update.apk");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setInstanceFollowRedirects(true);
        if (c.getResponseCode() != 200) throw new Exception("download failed (HTTP " + c.getResponseCode() + ")");
        long total = c.getContentLengthLong();
        runOnUiThread(() -> { if (updProgress != null) { updProgress.setIndeterminate(total <= 0); updProgress.setVisibility(View.VISIBLE); } });
        try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(apk)) {
            byte[] b = new byte[1 << 16];
            long n = 0, last = 0;
            int r;
            while ((r = in.read(b)) > 0) {
                out.write(b, 0, r);
                n += r;
                long now = System.currentTimeMillis();
                if (now - last > 300) {
                    last = now;
                    final long d = n;
                    updMsg("Downloading " + tag + "... " + d / 1000000 + " MB");
                    runOnUiThread(() -> { if (updProgress != null && total > 0) updProgress.setProgress((int) (d * 100 / total)); });
                }
            }
        }
        runOnUiThread(() -> { if (updProgress != null) updProgress.setVisibility(View.GONE); });
        byte[] h = new byte[2];
        try (InputStream in = new java.io.FileInputStream(apk)) {
            if (in.read(h) != 2 || h[0] != 'P' || h[1] != 'K') throw new Exception("the downloaded file is not an apk");
        }
        updMsg("Version " + tag + " downloaded.");
        runOnUiThread(() -> installApk(apk));
    }

    private boolean canInstall() {
        return android.os.Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls();
    }

    private void installApk(File apk) {
        if (!canInstall()) {
            pendingApk = apk;
            if (updStatus != null) updStatus.setText("Allow \"Install unknown apps\" for this app, then come back - the update installs automatically.");
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            return;
        }
        pendingApk = null;
        Uri u = androidx.core.content.FileProvider.getUriForFile(this, "com.interactivemap.app.files", apk);
        startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void showAddresses() {
        current = -3;
        LinearLayout root = page();
        TextView back = text("\u2190", 30, Color.WHITE);
        back.setPadding(dp(8), 0, dp(16), dp(8));
        pressFx(back);
        back.setOnClickListener(v -> showUpdatesDownloads());
        root.addView(back, new LinearLayout.LayoutParams(-2, -2));
        TextView title = text("Current address", 24, Color.WHITE);
        title.setPadding(0, 0, 0, dp(16));
        root.addView(title);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        java.util.List<String> l = servers();
        if (l.isEmpty()) {
            TextView none = text("No address registered", 16, Color.LTGRAY);
            none.setPadding(0, dp(8), 0, 0);
            list.addView(none);
        }
        for (final String u : l) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.rgb(34, 34, 42));
            bg.setCornerRadius(dp(10));
            row.setBackground(bg);
            row.setPadding(dp(14), dp(4), dp(4), dp(4));
            TextView t = text(u, 16, Color.WHITE);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            ImageView pen = new ImageView(this);
            pen.setImageResource(android.R.drawable.ic_menu_edit);
            pen.setColorFilter(Color.WHITE);
            pen.setPadding(dp(12), dp(12), dp(12), dp(12));
            pressFx(pen);
            pen.setOnClickListener(v -> {
                final EditText in = new EditText(this);
                in.setSingleLine();
                in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
                in.setText(u);
                in.setSelection(u.length());
                new AlertDialog.Builder(this)
                    .setTitle("Edit address")
                    .setView(in)
                    .setPositiveButton("Save", (d, w) -> {
                        String n = normalizeUrl(in.getText().toString());
                        if (n.isEmpty() || n.equals(u)) return;
                        java.util.List<String> cur = servers();
                        if (cur.contains(n)) {
                            Toast.makeText(this, "Address already registered", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        cur.set(cur.indexOf(u), n);
                        saveServers(cur);
                        showAddresses();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            });
            row.addView(pen, new LinearLayout.LayoutParams(dp(48), dp(48)));
            ImageView bin = new ImageView(this);
            bin.setImageResource(android.R.drawable.ic_menu_delete);
            bin.setColorFilter(Color.rgb(255, 82, 82));
            bin.setPadding(dp(12), dp(12), dp(12), dp(12));
            pressFx(bin);
            bin.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Delete this address?")
                .setMessage(u)
                .setPositiveButton("Delete", (d, w) -> {
                    java.util.List<String> cur = servers();
                    cur.remove(u);
                    saveServers(cur);
                    showAddresses();
                })
                .setNegativeButton("Cancel", null)
                .show());
            row.addView(bin, new LinearLayout.LayoutParams(dp(48), dp(48)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(8);
            list.addView(row, lp);
        }
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private void showGame(final int idx) {
        current = idx;
        LinearLayout root = page();
        TextView back = text("\u2190", 30, Color.WHITE);
        back.setPadding(dp(8), 0, dp(16), dp(8));
        pressFx(back);
        back.setOnClickListener(v -> showList());
        root.addView(back, new LinearLayout.LayoutParams(-2, -2));
        root.addView(card(idx), new LinearLayout.LayoutParams(-1, -2));
        TextView name = text(Games.NAMES[idx], 24, Color.WHITE);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, dp(14), 0, dp(4));
        root.addView(name);
        status = text("", 14, Color.LTGRAY);
        status.setPadding(0, 0, 0, dp(6));
        root.addView(status);

        openBtn = button("Open map");
        openBtn.setOnClickListener(v -> startActivity(
            new Intent(this, MapActivity.class).putExtra("game", Games.IDS[idx])));
        selectBtn = button("Select database (" + Games.IDS[idx] + ".db)");
        selectBtn.setOnClickListener(v -> {
            Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            startActivityForResult(in, PICK);
        });
        deleteBtn = button("Delete database");
        deleteBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Delete database?")
            .setMessage("This will permanently delete the " + Games.NAMES[idx]
                + " map data from this device. You will need to download or select the database again to use the map."
                + "\n\nYour saves (found locations) will not be lost.")
            .setPositiveButton("Delete", (d, w) -> {
                Games.dbFile(this, Games.IDS[idx]).delete();
                refresh();
            })
            .setNegativeButton("Cancel", null)
            .show());
        downloadBtn = button("Download database");
        downloadBtn.setOnClickListener(v -> download(idx));
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.bottomMargin = dp(16);
        root.addView(progress, plp);
        pauseBtn = button("[||] Pause download");
        pauseBtn.setVisibility(View.GONE);
        pauseBtn.setOnClickListener(v -> {
            if (DownloadService.running) {
                DownloadService.pauseReq = true;
                pauseBtn.setEnabled(false);
                pauseBtn.setText("[...] Pausing");
            } else download(idx);
        });
        root.addView(pauseBtn);
        cancelBtn = button("[x] Cancel download");
        cancelBtn.setVisibility(View.GONE);
        cancelBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Cancel download?")
            .setMessage("The partially downloaded data will be deleted.")
            .setPositiveButton("Cancel download", (d, w) -> {
                if (DownloadService.running) {
                    DownloadService.cancelReq = true;
                    cancelBtn.setEnabled(false);
                    pauseBtn.setEnabled(false);
                    status.setText("Cancelling...");
                } else {
                    new File(Games.dbFile(this, Games.IDS[idx]).getPath() + ".part").delete();
                    DownloadService.paused = false;
                    finishDownload(idx, null);
                }
            })
            .setNegativeButton("Keep downloading", null)
            .show());
        root.addView(cancelBtn);
        section(root, "MAP", Color.LTGRAY, false);
        root.addView(openBtn);
        section(root, "DATABASE", Color.LTGRAY, true);
        root.addView(downloadBtn);
        root.addView(selectBtn);
        root.addView(deleteBtn);
        section(root, "DANGER ZONE", Color.rgb(255, 82, 82), true);
        Button saveBtn = button("Delete save");
        saveBtn.setTextColor(Color.rgb(255, 82, 82));
        saveBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Delete save?")
            .setMessage("This will permanently erase the found locations and filters of " + Games.NAMES[idx]
                + " on this device.\n\nThis cannot be undone. The map database is not affected.")
            .setPositiveButton("Delete save", (d, w) -> new AlertDialog.Builder(this)
                .setTitle("Are you sure?")
                .setMessage("The save of " + Games.NAMES[idx] + " will be lost.")
                .setPositiveButton("Yes, delete", (d2, w2) -> deleteSaves(new String[]{Games.IDS[idx]}, status, "Save deleted"))
                .setNegativeButton("Cancel", null)
                .show())
            .setNegativeButton("Cancel", null)
            .show());
        root.addView(saveBtn);
        setContentView(root);
        refresh();
        poll(idx);
    }

    private void section(LinearLayout root, String title, int color, boolean line) {
        if (line) {
            View hr = new View(this);
            hr.setBackgroundColor(Color.argb(90, 255, 255, 255));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(1));
            lp.topMargin = dp(20);
            root.addView(hr, lp);
        }
        TextView t = text(title, 14, color);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setLetterSpacing(0.1f);
        t.setPadding(0, dp(line ? 10 : 0), 0, dp(4));
        root.addView(t);
    }

    // Squeeze while pressed, springy release; the click is fired after the animation so it stays visible
    private void pressFx(View v) {
        final boolean[] inside = {false};
        v.setOnTouchListener((view, e) -> {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    inside[0] = true;
                    view.animate().scaleX(0.90f).scaleY(0.90f).alpha(0.7f).setDuration(90)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
                    return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (inside[0] && (e.getX() < 0 || e.getY() < 0 || e.getX() > view.getWidth() || e.getY() > view.getHeight())) {
                        inside[0] = false;
                        view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(200).start();
                    }
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                    view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(2.5f)).start();
                    if (inside[0]) view.postDelayed(view::performClick, 110);
                    inside[0] = false;
                    return true;
                case android.view.MotionEvent.ACTION_CANCEL:
                    inside[0] = false;
                    view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(200).start();
                    return true;
            }
            return false;
        });
    }

    private Button button(String t) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(56)));
        pressFx(b);
        return b;
    }

    private void download(final int idx) {
        File existing = Games.dbFile(this, Games.IDS[idx]);
        if (!DownloadService.paused && Games.isDatabase(existing)) {
            new AlertDialog.Builder(this)
                .setTitle("Database already registered")
                .setMessage("There is already a database for " + Games.NAMES[idx] + " (" + existing.length() / 1000000
                    + " MB). It will only be replaced if the downloaded file is the right one for this game.\n\nDownload anyway?")
                .setPositiveButton("Download", (d, w) -> startDownload(idx))
                .setNegativeButton("Cancel", null)
                .show();
            return;
        }
        startDownload(idx);
    }

    private void startDownload(final int idx) {
        final java.util.List<String> urls = new java.util.ArrayList<>();
        for (String a : servers()) {
            if (a.matches("(?i)^https?://.*")) urls.add(a);
            else { urls.add("https://" + a); urls.add("http://" + a); }
        }
        if (urls.isEmpty()) {
            status.setText("No address set - add a server url in the settings (cogwheel on the main menu).");
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 33
            && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
        DownloadService.start(this, Games.IDS[idx], new java.util.ArrayList<>(urls));
        busy = true;
        setButtons(false);
        progress.setIndeterminate(true);
        progress.setVisibility(View.VISIBLE);
        status.setText(DownloadService.text);
        poll(idx);
    }

    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());

    // mirrors the background download in the game page; also used to catch up after returning to the app
    private void poll(final int idx) {
        if (current != idx || !Games.IDS[idx].equals(DownloadService.game)) return;
        if (DownloadService.running) {
            busy = true;
            setButtons(false);
            progress.setVisibility(View.VISIBLE);
            long t = DownloadService.total;
            if (t > 0) {
                progress.setIndeterminate(false);
                progress.setProgress((int) (DownloadService.done * 100 / t));
            } else progress.setIndeterminate(true);
            status.setText(DownloadService.text);
            if (!DownloadService.pauseReq && !DownloadService.cancelReq) {
                pauseBtn.setText("[||] Pause download");
                pauseBtn.setEnabled(true);
                cancelBtn.setEnabled(true);
            }
            pauseBtn.setVisibility(View.VISIBLE);
            cancelBtn.setVisibility(View.VISIBLE);
            ui.postDelayed(() -> poll(idx), 500);
        } else if (DownloadService.paused) {
            busy = true;
            setButtons(false);
            progress.setVisibility(View.VISIBLE);
            progress.setIndeterminate(false);
            progress.setProgress(DownloadService.total > 0 ? (int) (DownloadService.done * 100 / DownloadService.total) : 0);
            status.setText(DownloadService.text);
            pauseBtn.setText("[>] Resume download");
            pauseBtn.setEnabled(true);
            pauseBtn.setVisibility(View.VISIBLE);
            cancelBtn.setEnabled(true);
            cancelBtn.setVisibility(View.VISIBLE);
        } else if (DownloadService.ended) {
            DownloadService.ended = false;
            finishDownload(idx, DownloadService.error);
        }
    }

    private void finishDownload(int idx, String error) {
        busy = false;
        if (current != idx) return;
        progress.setVisibility(View.GONE);
        pauseBtn.setVisibility(View.GONE);
        cancelBtn.setVisibility(View.GONE);
        setButtons(true);
        refresh();
        if (error != null) status.setText(error);
    }

    private void setButtons(boolean on) {
        openBtn.setEnabled(on);
        deleteBtn.setEnabled(on);
        selectBtn.setEnabled(on);
        downloadBtn.setEnabled(on);
    }

    private void refresh() {
        if (current < 0 || busy) return;
        File f = Games.dbFile(this, Games.IDS[current]);
        boolean ok = Games.isDatabase(f);
        openBtn.setEnabled(ok);
        deleteBtn.setEnabled(ok);
        status.setText(ok
            ? "Map data installed (" + f.length() / 1000000 + " MB)"
            : "Map data not installed - select " + Games.IDS[current] + ".db");
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == LOAD_ZIP) {
            if (res == RESULT_OK && data != null && data.getData() != null) importProgress(data.getData());
            return;
        }
        if (req == SAVE_ZIP) {
            byte[] zip = pendingZip;
            pendingZip = null;
            if (res != RESULT_OK || data == null || data.getData() == null || zip == null) return;
            try (OutputStream o = getContentResolver().openOutputStream(data.getData())) {
                o.write(zip);
                Toast.makeText(this, "Progress saved", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (req != PICK || res != RESULT_OK || data == null || data.getData() == null || current < 0) return;
        final int idx = current;
        final Uri uri = data.getData();
        final File dst = Games.dbFile(this, Games.IDS[idx]);
        final File tmp = new File(dst.getPath() + ".part");
        openBtn.setEnabled(false);
        deleteBtn.setEnabled(false);
        selectBtn.setEnabled(false);
        new Thread(() -> {
            try (InputStream in = getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[1 << 20];
                long total = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    total += n;
                    final long t = total;
                    runOnUiThread(() -> { if (current == idx) status.setText("Importing... " + t / 1000000 + " MB"); });
                }
                out.getFD().sync();
                out.close();
                String bad = Games.verifyFile(tmp, Games.IDS[idx]);
                if (bad != null) throw new Exception(bad);
                if (dst.exists()) dst.delete();
                if (!tmp.renameTo(dst)) throw new Exception("could not move file");
                runOnUiThread(() -> { selectBtn.setEnabled(true); refresh(); });
            } catch (Exception e) {
                tmp.delete();
                runOnUiThread(() -> {
                    selectBtn.setEnabled(true);
                    refresh();
                    status.setText("Import failed: " + e.getMessage());
                });
            }
        }).start();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
