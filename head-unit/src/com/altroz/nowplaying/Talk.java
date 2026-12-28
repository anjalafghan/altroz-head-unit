package com.altroz.nowplaying;

import android.content.Context;
import android.media.*;
import android.os.Bundle;
import android.speech.tts.*;
import android.util.Log;
import java.util.Locale;

/** Speaks the turns with the voice already on the unit. The music is asked to get quieter, not to stop. Off until switched on, as the phone usually speaks too. */
class Talk {
    static final String KEY = "spokenTurns"; private static TextToSpeech voice; private static boolean ready, failed; private static AudioFocusRequest focus; private static AudioManager audio; private static String wait;
    private static final AudioAttributes HOW = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
    static boolean on(Context c) { return Prefs.of(c).getBoolean(KEY, false); }
    static void flip(Context c) { boolean n = !on(c); Prefs.of(c).edit().putBoolean(KEY, n).apply(); if (n) say(c, "Voice on"); else quiet(); }
    /** True when the unit has no usable voice. */ static boolean failed() { return failed; }
    static void say(Context c, String s) {
        if (s == null || !on(c) || Car.calling() || failed) return; Context a = c.getApplicationContext(); if (audio == null) audio = a.getSystemService(AudioManager.class);
        if (voice == null) { wait = s; voice = new TextToSpeech(a, k -> { if (k != TextToSpeech.SUCCESS) { failed = true; log("no voice on this unit"); return; } int l = voice.setLanguage(new Locale("en", "IN")); if (l < 0) l = voice.setLanguage(Locale.UK); if (l < 0) l = voice.setLanguage(Locale.US); if (l < 0) { failed = true; log("the voice has no English"); return; } voice.setAudioAttributes(HOW); voice.setOnUtteranceProgressListener(new UtteranceProgressListener() { @Override public void onStart(String i) { } @Override public void onDone(String i) { release(); } @Override public void onError(String i) { release(); log("could not speak"); } }); ready = true; String w = wait; wait = null; if (w != null) speak(w); }); return; }
        if (ready) speak(s); else wait = s;
    }
    private static void speak(String s) { if (focus == null) focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(HOW).build(); audio.requestAudioFocus(focus); voice.speak(s, TextToSpeech.QUEUE_FLUSH, new Bundle(), "turn"); log("says: " + s); }
    private static void release() { if (focus != null) audio.abandonAudioFocusRequest(focus); }
    static void quiet() { if (voice != null && ready) { voice.stop(); release(); } }
    private static void log(String s) { Log.i("NowPlaying", "voice: " + s); }
}
