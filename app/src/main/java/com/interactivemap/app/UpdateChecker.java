package com.interactivemap.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

// Checks the GitHub releases of the configured repo; also runs hourly in the background when auto-check is on.
public class UpdateChecker extends JobService {
    private static final int JOB = 42;
    static final long HOUR = 60 * 60 * 1000L;
    static final String DEFAULT_REPO = "Shuurah/Interactive-Map";

    static String slug(String r) {
        java.util.regex.Matcher m = java.util.regex.Pattern
            .compile("(?i)^(?:https?://)?(?:www\\.)?(?:github\\.com/)?([\\w.-]+)/([\\w.-]+?)(?:\\.git)?(?:[/?#].*)?$").matcher(r.trim());
        return m.matches() ? m.group(1) + "/" + m.group(2) : null;
    }

    // true when a is a higher version than b (numeric parts, a leading "v" is ignored)
    static boolean newer(String a, String b) {
        String[] x = a.replaceFirst("(?i)^v", "").split("[^0-9]+"), y = b.replaceFirst("(?i)^v", "").split("[^0-9]+");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            long p = i < x.length && !x[i].isEmpty() ? Long.parseLong(x[i]) : 0;
            long q = i < y.length && !y[i].isEmpty() ? Long.parseLong(y[i]) : 0;
            if (p != q) return p > q;
        }
        return false;
    }

    static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    // returns {tag, apkUrl} when a newer release exists, {tag} when up to date (no apk needed), throws on failure
    static String[] latest(Context c, String slug) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL("https://api.github.com/repos/" + slug + "/releases/latest").openConnection();
        h.setConnectTimeout(10000);
        h.setReadTimeout(15000);
        h.setRequestProperty("Accept", "application/vnd.github+json");
        h.setRequestProperty("User-Agent", "InteractiveMapApp");
        int code = h.getResponseCode();
        if (code == 404) throw new Exception("no release found for " + slug);
        if (code != 200) throw new Exception("GitHub answered HTTP " + code);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (InputStream in = h.getInputStream()) {
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        }
        JSONObject rel = new JSONObject(bo.toString("UTF-8"));
        String tag = rel.optString("tag_name", "");
        if (tag.isEmpty() || !newer(tag, version(c))) return new String[]{tag};
        org.json.JSONArray assets = rel.optJSONArray("assets");
        for (int i = 0; assets != null && i < assets.length(); i++) {
            JSONObject a = assets.getJSONObject(i);
            if (a.optString("name").toLowerCase().endsWith(".apk")) return new String[]{tag, a.getString("browser_download_url")};
        }
        throw new Exception("release " + tag + " has no .apk file attached");
    }

    // reads database_links.json from the repo root (quoted addresses, in {} or []) and adds new ones
    // to the server list; returns how many were added, or -1 when the file could not be reached
    static int fetchLinks(android.content.SharedPreferences sp, String slug) {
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
                    String u = m.group(1).trim();
                    while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
                    if (!u.isEmpty() && !found.contains(u)) found.add(u);
                }
                break;
            } catch (Exception ignored) {
            }
        }
        if (!reached) return -1;
        String raw = sp.getString("server_urls", null);
        if (raw == null) raw = sp.getString("server_url", "");
        java.util.List<String> cur = new java.util.ArrayList<>();
        for (String x : raw.split("\\n")) if (!x.trim().isEmpty()) cur.add(x.trim());
        int added = 0;
        for (String u : found) {
            if (!cur.contains(u)) {
                cur.add(u);
                added++;
            }
        }
        if (added > 0) sp.edit().putString("server_urls", android.text.TextUtils.join("\n", cur)).remove("server_url").apply();
        return added;
    }

    static void schedule(Context c, boolean on) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (!on) {
            js.cancel(JOB);
            return;
        }
        js.schedule(new JobInfo.Builder(JOB, new ComponentName(c, UpdateChecker.class))
            .setPeriodic(HOUR)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .build());
    }

    @Override
    public boolean onStartJob(final JobParameters p) {
        final android.content.SharedPreferences sp = getSharedPreferences("settings", MODE_PRIVATE);
        if (!sp.getBoolean("auto_update", true)) return false;
        new Thread(() -> {
            try {
                String s = slug(sp.getString("update_repo", DEFAULT_REPO));
                if (s != null) {
                    fetchLinks(sp, s);
                    String[] r = latest(this, s);
                    sp.edit().putLong("update_last_check", System.currentTimeMillis()).apply();
                    if (r.length > 1 && !r[0].equals(sp.getString("update_notified", ""))) {
                        sp.edit().putString("update_notified", r[0]).apply();
                        notifyUpdate(r[0]);
                    }
                }
            } catch (Exception ignored) {
            }
            jobFinished(p, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters p) {
        return true;
    }

    private void notifyUpdate(String tag) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel("updates", "Updates", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent pi = PendingIntent.getActivity(this, 1, new Intent(this, LauncherActivity.class).putExtra("update", true)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "updates") : new Notification.Builder(this);
        nm.notify(2, b.setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Update available")
            .setContentText("Version " + tag + " is available. Tap to install.")
            .setContentIntent(pi).setAutoCancel(true).build());
    }
}
