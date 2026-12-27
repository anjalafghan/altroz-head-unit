package com.altroz.nowplaying;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.WindowManager;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.Button;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Parked, one completed drive, local copy or an explicit single-use Joy transfer. */
public final class ExportDrive extends Activity implements LocationListener {
    private static final int SAVE = 81;
    private final Handler handler = new Handler();
    private final JoyTrip.Stop stopGate = new JoyTrip.Stop();
    private static long quietUntil;
    static boolean quietNow() { return SystemClock.elapsedRealtime() < quietUntil; }
    private Button export, send, quiet;
    private EditText code;
    private JoyTrip trip;
    private boolean sending, loaded;
    private volatile boolean closed;
    private boolean interrupted() {
        return Car.calling() || Drive.inReverse() || (Obd.fresh() && Obd.engine.kmh > 0);
    }
    private boolean stationary() {
        return !closed && !isFinishing() && !interrupted() && stopGate.ready(SystemClock.elapsedRealtime());
    }
    private Button action(LinearLayout box, String title, View.OnClickListener callback) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setTextSize(18);
        b.setMinHeight((int)(52 * getResources().getDisplayMetrics().density));
        b.setText(title);
        b.setOnClickListener(callback);
        box.addView(b);
        return b;
    }
    private TextView note;
    private LocationManager gps;
    private boolean choosing;
    private final Runnable stale = () -> { if (!choosing) finish(); };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        // On recreation discard the pending export rather than substitute a different drive.
        if (state != null) { finish(); return; }
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 20);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xff0c1213);
        scroll.addView(layout);
        LinearLayout top = new LinearLayout(this);
        layout.addView(top);
        action(top, "Back", v -> finish());
        quiet = action(top, quietNow() ? "End quiet ride" : "Quiet ride  ·  2 hours", v -> {
            if (!stationary()) return;
            quietUntil = quietNow() ? 0 : SystemClock.elapsedRealtime() + 7200000L;
            finish();
        });
        quiet.setEnabled(false);
        note = new TextView(this);
        note.setTextSize(21);
        note.setTextColor(0xffdbf1e4);
        note.setPadding(0, 16, 0, 16);
        note.setText("Joy   /   Park safely first. Waiting for a stationary GPS fix…");
        layout.addView(note);
        code = new EditText(this);
        code.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        code.setFilters(new InputFilter[] { new InputFilter.LengthFilter(12) });
        code.setSaveEnabled(false);
        if (android.os.Build.VERSION.SDK_INT >= 26)
            code.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        code.setTextColor(0xffdbf1e4);
        code.setHintTextColor(0xffa5bcb9);
        code.setHint("12 digits from Joy  /  Me  /  Drives  /  Receive");
        code.setEnabled(false);
        layout.addView(code);
        send = action(layout, "Parked  ·  My drive  ·  Send to joy.fly.dev", v -> transfer());
        send.setEnabled(false);
        export = action(layout, "Parked  ·  My drive  ·  Save a local file", v -> choose());
        export.setEnabled(false);
        setContentView(scroll);
        gps = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (gps == null) { finish(); return; }
        try {
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
            handler.postDelayed(stale, 20000);
        } catch (SecurityException | IllegalArgumentException e) { stop("GPS unavailable"); }
    }

    @Override public void onLocationChanged(Location fix) {
        if (choosing || isFinishing()) return;
        long now = SystemClock.elapsedRealtime();
        long at = fix.getElapsedRealtimeNanos() / 1000000L;
        if (interrupted() || !fix.hasSpeed() || !fix.hasAccuracy()
                || !stopGate.accept(now, at, fix.getSpeed(), fix.getAccuracy())) {
            finish();
            return;
        }
        handler.removeCallbacks(stale);
        handler.postDelayed(stale, 3000 - (now - at));
        if (stationary() && !loaded) {
            loaded = true;
            quiet.setEnabled(true);
            new Thread(() -> {
                String latest = null;
                try (BufferedReader file = new BufferedReader(new InputStreamReader(
                        openFileInput("drives.txt"), StandardCharsets.UTF_8))) {
                    String next;
                    while ((next = file.readLine()) != null) latest = next;
                } catch (IOException unavailable) { latest = null; }
                final String selected = latest;
                runOnUiThread(() -> show(selected));
            }).start();
        }
    }

    private void show(String latest) {
        if (!stationary() || isDestroyed()) return;
        trip = JoyTrip.parse(latest);
        if (trip == null || trip.started > System.currentTimeMillis()) {
            note.setText("No completed drive ready. Check the clock or try again after the next start.");
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ENGLISH);
        fmt.setTimeZone(TimeZone.getTimeZone("Asia/Kolkata"));
        note.setText("Last completed   /   " + fmt.format(new Date(trip.started)) + " IST\n"
                + String.format(Locale.ROOT, "%.2f km     %d min     %.0f%% fuel coverage",
                    trip.metres / 1000.0, Math.round(trip.seconds / 60.0), 100.0 * trip.covered / trip.metres)
                + "\nShare start, duration, distance, fuel and coverage only.");
        export.setEnabled(true);
        code.setEnabled(true);
        send.setEnabled(true);
    }

    private void transfer() {
        if (trip == null || choosing || sending || !stationary()) return;
        String key = code.getText().toString();
        if (!key.matches("[0-9]{12}")) { code.setError("Enter all 12 digits"); return; }
        sending = true;
        code.setText("");
        code.setEnabled(false);
        export.setEnabled(false);
        send.setEnabled(false);
        quiet.setEnabled(false);
        send.setText("Sending…");
        byte[] bytes = trip.payload().getBytes(StandardCharsets.UTF_8);
        new Thread(() -> {
            HttpsURLConnection conn = null;
            int status = 0;
            try {
                conn = (HttpsURLConnection) new URL("https://joy.fly.dev/api/hook/drive").openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setUseCaches(false);
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("X-Drive-Code", key);
                conn.setFixedLengthStreamingMode(bytes.length);
                conn.setDoOutput(true);
                if (closed) return;
                try (OutputStream out = conn.getOutputStream()) { out.write(bytes); }
                status = conn.getResponseCode();
            } catch (IOException | RuntimeException ignored) {
                // No automatic retry. The phone may have received the summary.
            } finally {
                if (conn != null) conn.disconnect();
            }
            final int result = status;
            runOnUiThread(() -> {
                if (!stationary()) return;
                if (result == 204) { stop("Sent. Review and save on your phone."); return; }
                sending = false;
                send.setText("Parked  ·  My drive  ·  Send to joy.fly.dev");
                code.setEnabled(true);
                export.setEnabled(true);
                send.setEnabled(true);
                quiet.setEnabled(true);
                code.setError(result == 401 ? "Check the code or get a new one"
                        : "Check Joy before retrying, or save a file");
            });
        }).start();
    }

    private void choose() {
        if (trip == null || choosing || sending || !stationary()) return;
        choosing = true;
        export.setEnabled(false);
        try {
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain")
                    .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    .putExtra(Intent.EXTRA_TITLE, "drives.txt"), SAVE);
        } catch (ActivityNotFoundException e) { stop("No document picker. Add the drive manually in Joy."); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        Uri dest = data == null ? null : data.getData();
        if (request != SAVE || result != RESULT_OK || trip == null || !choosing
                || dest == null || !"content".equals(dest.getScheme())) { finish(); return; }
        final byte[] bytes = trip.localCopy().getBytes(StandardCharsets.UTF_8);
        new Thread(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(dest, "wt")) {
                if (out == null) throw new IOException();
                out.write(bytes);
            } catch (IOException | RuntimeException e) {
                runOnUiThread(() -> stop("Could not save drive")); return;
            }
            runOnUiThread(() -> stop("Drive copied"));
        }).start();
    }

    private void stop(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
        finish();
    }
    @Override public void onProviderDisabled(String provider) { if (!choosing) finish(); }
    @Override public void onProviderEnabled(String provider) {}
    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
    @Override protected void onPause() {
        closed = true;
        if (code != null) code.setText("");
        if (!choosing) finish();
        super.onPause();
    }
    @Override protected void onStop() {
        if (gps != null) gps.removeUpdates(this);
        handler.removeCallbacks(stale);
        if (!choosing) finish();
        super.onStop();
    }
}
