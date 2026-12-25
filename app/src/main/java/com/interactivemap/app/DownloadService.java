package com.interactivemap.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;

// Downloads a map database in a foreground service so it keeps going when the app is in the background.
public class DownloadService extends Service {
    static volatile boolean running;
    static volatile String game = "";
    static volatile long done, total;
    static volatile String text = "";
    // set when a download ended and the launcher has not shown the result yet
    static volatile boolean ended;
    static volatile String error;
    // paused keeps the .part file so the download can continue with a range request
    static volatile boolean paused, pauseReq, cancelReq;

    // "download all missing" runs the games one after the other inside the same service
    static final ArrayList<String> queue = new ArrayList<>();
    static final ArrayList<String> failed = new ArrayList<>();
    static volatile int qDone, qTotal;
    static volatile String qPrefix = "";
    private static volatile ArrayList<String> qUrls;
    private static volatile String lastErr = "";

    private static volatile boolean started;
    private static final String CHANNEL = "download";
    private static final int ID = 1;

    static synchronized boolean isQueued(String g) {
        return queue.contains(g);
    }

    static synchronized void unqueue(String g) {
        if (!queue.remove(g)) return;
        qTotal--;
        if (queue.isEmpty() && qDone == 0) {
            qTotal = 0;
            qPrefix = "";
        } else qPrefix = "(" + (qDone + 1) + "/" + qTotal + ") ";
    }

    static void startQueue(Context c, ArrayList<String> games, ArrayList<String> urls) {
        if (running || games.isEmpty()) return;
        queue.clear();
        queue.addAll(games.subList(1, games.size()));
        failed.clear();
        qDone = 0;
        qTotal = games.size();
        qPrefix = "(1/" + qTotal + ") ";
        qUrls = urls;
        begin(c, games.get(0), urls);
    }

    // a download requested while another one runs waits in the queue and starts when the current one ends
    static synchronized void start(Context c, String game, ArrayList<String> urls) {
        if (running) {
            if (game.equals(DownloadService.game) || queue.contains(game)) return;
            if (qTotal == 0) {
                failed.clear();
                qDone = 0;
                qTotal = 1;
                qUrls = urls;
            }
            queue.add(game);
            qTotal++;
            qPrefix = "(" + (qDone + 1) + "/" + qTotal + ") ";
            return;
        }
        queue.clear();
        qTotal = 0;
        qPrefix = "";
        begin(c, game, urls);
    }

    private static void begin(Context c, String game, ArrayList<String> urls) {
        // set now so the launcher can poll right away, before onStartCommand runs
        boolean resume = paused && game.equals(DownloadService.game);
        DownloadService.game = game;
        if (!resume) {
            done = 0;
            total = 0;
        }
        paused = false;
        pauseReq = false;
        cancelReq = false;
        text = qPrefix + (resume ? "Resuming..." : "Connecting...");
        ended = false;
        error = null;
        running = true;
        Intent i = new Intent(c, DownloadService.class).putExtra("game", game).putExtra("resume", resume).putStringArrayListExtra("urls", urls);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || started) return START_NOT_STICKY;
        started = true;
        final String g = intent.getStringExtra("game");
        final ArrayList<String> urls = intent.getStringArrayListExtra("urls");
        final boolean resume = intent.getBooleanExtra("resume", false);
        if (g == null || urls == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW));
        }
        startForeground(ID, notification(g, "Connecting...", true, 0, 0));
        new Thread(() -> run(g, urls, resume)).start();
        return START_NOT_STICKY;
    }

    private Notification notification(String g, String msg, boolean ongoing, long d, long t) {
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, LauncherActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Database: " + g)
            .setContentText(msg)
            .setContentIntent(pi)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing);
        if (ongoing) {
            if (t > 0) b.setProgress(100, (int) (d * 100 / t), false);
            else b.setProgress(0, 0, true);
        } else {
            b.setSmallIcon(android.R.drawable.stat_sys_download_done);
        }
        return b.build();
    }

    private static class Reject extends Exception {
        Reject(String m) {
            super(m);
        }
    }

    private static String fmtEta(long sec) {
        if (sec >= 3600) return sec / 3600 + "h " + sec % 3600 / 60 + "m";
        if (sec >= 60) return sec / 60 + "m " + sec % 60 + "s";
        return sec + "s";
    }

    private void notify(Notification n) {
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(ID, n);
    }

    // size of a game's database on the first server that answers, or -1
    static long remoteSize(java.util.List<String> urls, String g) {
        for (String server : urls) {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(server + "/" + g + ".db").openConnection();
                c.setRequestMethod("HEAD");
                c.setConnectTimeout(5000);
                c.setReadTimeout(5000);
                if (c.getResponseCode() == 200 && c.getContentLengthLong() > 0) return c.getContentLengthLong();
            } catch (Exception ignored) {
            } finally {
                if (c != null) c.disconnect();
            }
        }
        return -1;
    }

    private void run(String g, ArrayList<String> urls, boolean resume) {
        PowerManager.WakeLock wl = ((PowerManager) getSystemService(POWER_SERVICE))
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "interactivemap:download");
        wl.acquire(3 * 60 * 60 * 1000L);
        File dst = Games.dbFile(this, g);
        File tmp = new File(dst.getPath() + ".part");
        boolean ok = false, pausedNow = false;
        if (!resume) tmp.delete();
        int tried = 0;
        lastErr = "";
        for (String server : urls) {
            tried++;
            String url = server + "/" + g + ".db";
            HttpURLConnection c = null;
            try {
                text = qPrefix + "Connecting... (" + tried + "/" + urls.size() + ")";
                long from = resume && tmp.exists() ? tmp.length() : 0;
                done = from;
                total = 0;
                c = (HttpURLConnection) new URL(url).openConnection();
                if (from > 0) c.setRequestProperty("Range", "bytes=" + from + "-");
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                int code = c.getResponseCode();
                if (code != 200 && code != 206) throw new Exception("HTTP " + code);
                if (code == 200) from = 0;
                total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() + from : 0;
                long lastNotif = 0, t0 = System.currentTimeMillis(), n0 = from;
                try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(tmp, from > 0)) {
                    byte[] buf = new byte[1 << 20];
                    long n = from;
                    if (from == 0) {
                        // check the first bytes before saving anything
                        byte[] hd = new byte[100];
                        int hn = 0, hr;
                        while (hn < 100 && (hr = in.read(hd, hn, 100 - hn)) > 0) hn += hr;
                        String why = Games.verifyHeader(hd, hn, g);
                        if (why != null) throw new Reject(why);
                        out.write(hd, 0, hn);
                        n = hn;
                        done = n;
                    }
                    int r;
                    while (!pauseReq && !cancelReq && (r = in.read(buf)) > 0) {
                        out.write(buf, 0, r);
                        n += r;
                        done = n;
                        long now = System.currentTimeMillis();
                        double speed = (n - n0) / 1e6 / Math.max(0.5, (now - t0) / 1000.0);
                        String eta = total > 0 && speed > 0 ? " - " + fmtEta((long) ((total - n) / 1e6 / speed)) + " left" : "";
                        text = qPrefix + "Downloading... " + n / 1000000 + (total > 0 ? " / " + total / 1000000 : "") + " MB ("
                            + String.format(java.util.Locale.US, "%.1f", speed) + " MB/s" + eta + ")";
                        if (now - lastNotif > 1000) {
                            lastNotif = now;
                            notify(notification(g, text, true, n, total));
                        }
                    }
                    out.getFD().sync();
                    if (cancelReq) break;
                    if (pauseReq) {
                        pausedNow = true;
                        break;
                    }
                    if (n == 0) throw new Exception("empty file");
                }
                String bad = Games.verifyFile(tmp, g);
                if (bad != null) throw new Reject(bad);
                if (dst.exists()) dst.delete();
                if (!tmp.renameTo(dst)) throw new Exception("could not move file");
                ok = true;
                break;
            } catch (Exception e) {
                lastErr = e.getClass().getSimpleName() + (e.getMessage() != null ? ": " + e.getMessage() : "");
                tmp.delete();
            } finally {
                if (c != null) c.disconnect();
            }
        }
        wl.release();
        if (!ok && cancelReq) {
            queue.clear();
            qTotal = 0;
            qPrefix = "";
            tmp.delete();
            paused = false;
            error = null;
            ended = true;
            started = false;
            running = false;
            stopForeground(true);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(ID);
            stopSelf();
            return;
        }
        if (pausedNow) {
            queue.clear();
            qTotal = 0;
            qPrefix = "";
            paused = true;
            text = "Paused at " + done / 1000000 + (total > 0 ? " / " + total / 1000000 : "") + " MB";
            started = false;
            running = false;
            stopForeground(true);
            notify(notification(g, text, false, 0, 0));
            stopSelf();
            return;
        }
        String next = null;
        synchronized (DownloadService.class) {
            if (qTotal > 0 && !ok) failed.add(Games.NAMES[java.util.Arrays.asList(Games.IDS).indexOf(g)] + " (" + lastErr + ")");
            if (!queue.isEmpty()) {
                next = queue.remove(0);
                qDone++;
                qPrefix = "(" + (qDone + 1) + "/" + qTotal + ") ";
                game = next;
                done = 0;
                total = 0;
                text = qPrefix + "Connecting...";
            } else {
                paused = false;
                if (qTotal > 0) {
                    error = failed.isEmpty() ? null : "Failed: " + android.text.TextUtils.join(", ", failed);
                    qTotal = 0;
                    qPrefix = "";
                } else error = ok ? null : Games.NAMES[java.util.Arrays.asList(Games.IDS).indexOf(g)] + " was not found on the address list" + (lastErr.isEmpty() ? "." : " (" + lastErr + ").");
                ended = true;
                started = false;
                running = false;
            }
        }
        if (next != null) {
            run(next, qUrls, false);
            return;
        }
        stopForeground(true);
        notify(notification(g, ok ? "Download complete" : "Download failed", false, 0, 0));
        stopSelf();
    }
}
