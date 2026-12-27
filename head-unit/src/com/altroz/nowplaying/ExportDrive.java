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
import android.speech.tts.TextToSpeech;
import android.text.InputFilter;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.widget.ProgressBar;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.Button;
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
    private Button export, send, quiet, read, review, auto, join;
    private LinearLayout detail, link;
    private TextView cost, summary, assumptions;
    private ProgressBar coverage;
    private TextToSpeech speech;
    private EditText code, once;
    private JoyTrip trip;
    private boolean sending, loaded;
    private volatile boolean closed;
    private boolean interrupted() {
        return Car.calling() || Drive.inReverse() || (Obd.fresh() && Obd.engine.kmh > 0);
    }
    private boolean stationary() {
        return !closed && !isFinishing() && !interrupted() && stopGate.ready(SystemClock.elapsedRealtime());
    }
    private static final int SAGE = 0xffb5d8cd, INK = 0xfffaf9f5, DARK = 0xff101315;
    private TextView label(LinearLayout box, int size, int colour) {
        TextView line = new TextView(this);
        line.setTextSize(size);
        line.setTextColor(colour);
        line.setPadding(4, 4, 4, 4);
        box.addView(line);
        return line;
    }
    private Button action(LinearLayout box, String title, View.OnClickListener callback) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_enabled},{}},
                new int[]{INK,0xff838888}));
        b.setBackgroundTintList(ColorStateList.valueOf(0xff253032));
        b.setMinHeight((int)(52 * getResources().getDisplayMetrics().density));
        b.setText(title);
        b.setOnClickListener(callback);
        box.addView(b);
        return b;
    }
    /** A place for the twelve digits; never remembered, never offered to autofill. */
    private EditText digits(LinearLayout box) {
        EditText code = new EditText(this);
        code.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        code.setFilters(new InputFilter[] { new InputFilter.LengthFilter(12) });
        code.setSaveEnabled(false);
        if (android.os.Build.VERSION.SDK_INT >= 26)
            code.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        code.setTextColor(0xffdbf1e4);
        code.setHintTextColor(0xffa5bcb9);
        code.setHint("12 digits from Joy  /  Me  /  Drives  /  Receive");
        code.setEnabled(false);
        box.addView(code);
        return code;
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
        scroll.setBackgroundColor(DARK);
        scroll.addView(layout);
        LinearLayout top = new LinearLayout(this);
        layout.addView(top);
        TextView brand = label(top, 25, SAGE);
        brand.setText("joy");
        brand.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        action(top, "Close", v -> finish());
        quiet = action(top, quietNow() ? "End quiet ride" : "Quiet ride  ·  2 hours", v -> {
            if (!stationary()) return;
            quietUntil = quietNow() ? 0 : SystemClock.elapsedRealtime() + 7200000L;
            finish();
        });
        quiet.setEnabled(false);
        note = label(layout, 19, INK);
        note.setText("Park safely first. Waiting for a stationary GPS fix…");
        review = action(layout, "Review last completed drive", v -> {
            if (trip == null || !stationary()) return;
            note.setText(review.getText());
            detail.setVisibility(View.VISIBLE);
            link.setVisibility(View.GONE);
            review.setVisibility(View.GONE);
        });
        review.setVisibility(View.GONE);
        detail = new LinearLayout(this);
        detail.setOrientation(LinearLayout.VERTICAL);
        detail.setVisibility(View.GONE);
        layout.addView(detail);
        cost = label(detail, 48, INK);
        cost.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        summary = label(detail, 19, INK);
        coverage = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        coverage.setProgressTintList(ColorStateList.valueOf(SAGE));
        coverage.setMax(1000);
        coverage.setIndeterminate(false);
        detail.addView(coverage, new LinearLayout.LayoutParams(-1, 24));
        assumptions = label(detail, 16, 0xffbdc2c2);
        read = action(detail, "Read distance and time aloud", v -> speak());
        label(detail, 15, SAGE).setText("Share only your own drive   /   Start, duration, distance, fuel and coverage");
        code = digits(detail);
        send = action(detail, "Parked  ·  My drive  ·  Send to joy.fly.dev", v -> transfer());
        send.setBackgroundTintList(ColorStateList.valueOf(SAGE));
        send.setTextColor(DARK);
        send.setEnabled(false);
        export = action(detail, "Parked  ·  My drive  ·  Save a local file", v -> choose());
        export.setEnabled(false);
        auto = action(layout, JoyCar.linked(this) ? "Drives send by themselves  ·  Stop" : "Send drives by themselves", v -> automatic());
        auto.setEnabled(false);
        link = new LinearLayout(this);
        link.setOrientation(LinearLayout.VERTICAL);
        link.setVisibility(View.GONE);
        layout.addView(link);
        label(link, 16, 0xffbdc2c2).setText("Only while your phone is connected, and Joy asks you about each drive.\nOn your phone: Joy  /  Me  /  Drives  /  Connect the car");
        once = digits(link);
        join = action(link, "Parked  ·  My phone  ·  Connect to joy.fly.dev", v -> connect());
        join.setBackgroundTintList(ColorStateList.valueOf(SAGE));
        join.setTextColor(DARK);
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
        if (speech != null && Live.turn() != null) silent();
        long now = SystemClock.elapsedRealtime();
        long at = fix.getElapsedRealtimeNanos() / 1000000L;
        if (interrupted() || !fix.hasSpeed() || !fix.hasAccuracy()
                || !stopGate.accept(now, at, fix.getSpeed(), fix.getAccuracy())) {
            // Really moving, reversing or on a call: close. One weak or jumpy fix only holds the
            // buttons until the car is seen still again, and what was typed stays.
            if (interrupted() || (fix.hasSpeed() && fix.getSpeed() > 1.5f)) finish(); else hold();
            return;
        }
        handler.removeCallbacks(stale);
        handler.postDelayed(stale, 20000);
        hold();
        if (stationary() && !loaded) {
            loaded = true;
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

    /** The buttons work only while the car is seen standing still. */
    private void hold() {
        if (sending) return;
        boolean still = stationary();
        quiet.setEnabled(still);
        review.setEnabled(still);
        export.setEnabled(still && trip != null);
        send.setEnabled(still && trip != null);
        auto.setEnabled(still);
        once.setEnabled(still || !once.getText().toString().isEmpty());
        join.setEnabled(still);
    }

    /** Starts or stops sending by itself. Stopping needs no internet: the key is simply forgotten here. */
    private void automatic() {
        if (!stationary() || sending) return;
        if (JoyCar.linked(this)) { JoyCar.forget(this); stop("Drives no longer send by themselves"); return; }
        boolean open = link.getVisibility() != View.VISIBLE;
        link.setVisibility(open ? View.VISIBLE : View.GONE);
        detail.setVisibility(View.GONE);
        review.setVisibility(trip == null ? View.GONE : View.VISIBLE);
    }

    private void connect() {
        if (sending || choosing || !stationary()) return;
        String typed = once.getText().toString();
        if (!typed.matches("[0-9]{12}")) { once.setError("Enter all 12 digits"); return; }
        if (JoyCar.here(this).isEmpty()) { once.setError("Connect your phone first, by Bluetooth or hotspot"); return; }
        silent();
        sending = true;
        once.setText("");
        once.setEnabled(false);
        join.setEnabled(false);
        join.setText("Connecting…");
        new Thread(() -> {
            JoyCar.Reply r = JoyCar.post("/api/hook/drive/connect", "X-Drive-Code", typed, "{}");
            String key = JoyTrip.key(r.text);
            runOnUiThread(() -> {
                // Joy has given the key once: it is kept even if this page has closed meanwhile.
                boolean kept = r.status == 200 && key != null && JoyCar.link(getApplicationContext(), key);
                if (closed || isFinishing()) return;
                if (kept) { stop("Connected. New drives go to Joy by themselves."); return; }
                sending = false;
                join.setText("Parked  ·  My phone  ·  Connect to joy.fly.dev");
                hold();
                once.setError(r.status == 401 ? "Check the code or get a new one" : r.status == 200 ? "This unit could not save the link. Try again" : "Can't reach Joy. Get a new code and try again");
            });
        }).start();
    }

    private void show(String latest) {
        if (closed || isFinishing() || isDestroyed()) return;
        trip = JoyTrip.parse(latest);
        if (trip == null || trip.started > System.currentTimeMillis()) {
            note.setText("No completed drive ready. Check the clock or try again after the next start.");
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ENGLISH);
        fmt.setTimeZone(TimeZone.getTimeZone("Asia/Kolkata"));
        note.setText("Use only when safely parked");
        review.setText("Review drive   ·   " + fmt.format(new Date(trip.started)) + " IST");
        int rate = Math.round(Drives.price() * 100);
        long amount = trip.fuelPaise(rate);
        cost.setText(amount < 0 ? "Check fuel price" : String.format(Locale.ROOT, "₹%.2f", amount / 100.0));
        summary.setText(String.format(Locale.ROOT, "%.2f km   ·   %d active min   ·   Fuel estimate",
                    trip.metres / 1000.0, Math.round(trip.seconds / 60.0)));
        coverage.setProgress((int)(1000 * trip.covered / trip.metres));
        assumptions.setText(String.format(Locale.ROOT, "%d%% fuel coverage   ·   ₹%.2f/L in Setup",
                100 * trip.covered / trip.metres, rate / 100.0)
                + (trip.covered < trip.metres ? "   ·   Rest at 14 km/L" : ""));
        review.setVisibility(View.VISIBLE);
        code.setEnabled(true);
        hold();
    }

    // Opt-in readout only. No microphone, account data, money or place names.
    private void speak() {
        if (!stationary() || sending || choosing || Live.turn() != null || quietNow()) {
            Toast.makeText(this, "Unavailable during guidance or quiet ride", Toast.LENGTH_SHORT).show();
            return;
        }
        if (speech != null) { silent(); return; }
        read.setText("Stop reading");
        try {
            speech = new TextToSpeech(this, status -> handler.post(() -> ready(status)));
        } catch (RuntimeException unavailable) { noVoice(); }
    }
    private void ready(int status) {
        if (speech == null) return;
        if (!stationary() || sending || choosing || Live.turn() != null) { silent(); return; }
        try {
            if (status == TextToSpeech.SUCCESS && speech.getVoices() != null) {
                for (android.speech.tts.Voice voice : speech.getVoices()) {
                    if (voice.isNetworkConnectionRequired() || !"en".equals(voice.getLocale().getLanguage())
                            || voice.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                    if (speech.setVoice(voice) != TextToSpeech.SUCCESS || !voice.equals(speech.getVoice())) continue;
                    if (speech.speak(trip.readout(), TextToSpeech.QUEUE_FLUSH, null, "drive") == TextToSpeech.SUCCESS) {
                        handler.postDelayed(endSpeech, 15000);
                        return;
                    }
                    break;
                }
            }
        } catch (RuntimeException unavailable) { /* Some head units have no working engine. */ }
        noVoice();
    }
    private final Runnable endSpeech = this::silent;
    private void silent() {
        handler.removeCallbacks(endSpeech);
        if (speech != null) {
            speech.stop();
            speech.shutdown();
            speech = null;
        }
        if (read != null) read.setText("Read distance and time aloud");
    }
    private void noVoice() {
        silent();
        read.setText("Offline English voice unavailable");
        read.setEnabled(false);
    }

    private void transfer() {
        if (trip == null || choosing || sending || !stationary()) return;
        String key = code.getText().toString();
        if (!key.matches("[0-9]{12}")) { code.setError("Enter all 12 digits"); return; }
        silent();
        sending = true;
        code.setText("");
        code.setEnabled(false);
        export.setEnabled(false);
        send.setEnabled(false);
        quiet.setEnabled(false);
        send.setText("Sending…");
        new Thread(() -> {
            if (closed) return;
            final int result = JoyCar.post("/api/hook/drive", "X-Drive-Code", key, trip.payload()).status;
            runOnUiThread(() -> {
                if (closed || isFinishing()) return;
                if (result == 204) { stop("Sent. Review and save on your phone."); return; }
                sending = false;
                send.setText("Parked  ·  My drive  ·  Send to joy.fly.dev");
                code.setEnabled(true);
                hold();
                code.setError(result == 401 ? "Check the code or get a new one"
                        : "Check Joy before retrying, or save a file");
            });
        }).start();
    }

    private void choose() {
        if (trip == null || choosing || sending || !stationary()) return;
        silent();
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
        silent();
        if (code != null) code.setText("");
        if (once != null) once.setText("");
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
