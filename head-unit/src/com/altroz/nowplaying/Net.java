package com.altroz.nowplaying;

import android.content.Context;
import android.net.*;
import java.io.*;
import java.net.*;

/** Small downloads. Uses the internet when the unit has some, and otherwise asks the helper app on an Android phone to fetch them. Never call it on the main thread. */
class Net {
    private static volatile boolean online = true; private static volatile long lookedAt;
    /** Keeps this up to date cheaply; call it now and then from any page. */
    static void look(Context c) { ConnectivityManager m = c.getSystemService(ConnectivityManager.class); NetworkInfo n = m.getActiveNetworkInfo(); online = n != null && n.isConnected(); lookedAt = android.os.SystemClock.elapsedRealtime(); }
    /** True when a download has a way out. */
    static boolean can() { return online || PhoneLink.ready(); }
    /** The answer, or null when the address says there is no such thing (404). Fails with an IOException on anything else. */
    static byte[] get(String url, int max) throws IOException { synchronized (gate) { busy++; } try { return any(url, max); } finally { synchronized (gate) { busy--; rested = android.os.SystemClock.elapsedRealtime(); gate.notifyAll(); } } }
    private static byte[] any(String url, int max) throws IOException {
        if (!online && PhoneLink.ready()) return PhoneLink.fetch(url, max); IOException first;
        try { return direct(url, max); } catch (IOException e) { first = e; } if (PhoneLink.ready()) return PhoneLink.fetch(url, max); throw first;
    }
    private static int busy; private static long rested; private static final Object gate = new Object();
    /** For things that can wait, such as songs being stored ahead: holds back while anything needed now is loading, and for a third of a second after. */
    static byte[] later(String url, int max) throws IOException {
        synchronized (gate) { long give = android.os.SystemClock.elapsedRealtime() + 60000; while (busy > 0 || android.os.SystemClock.elapsedRealtime() - rested < 300) { if (android.os.SystemClock.elapsedRealtime() > give) throw new IOException("too busy"); try { gate.wait(300); } catch (InterruptedException e) { throw new InterruptedIOException(); } } } return any(url, max);
    }
    private static javax.net.ssl.SSLSocketFactory modern;
    /** Android 8.1 stops at TLS 1.2, and the route service wants 1.3; Google's Conscrypt brings it. Certificates are still judged by the unit's own list. Loaded only when a route is asked for. */
    private static synchronized javax.net.ssl.SSLSocketFactory modern() throws IOException {
        if (modern == null) try { javax.net.ssl.TrustManagerFactory f = javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm()); f.init((java.security.KeyStore) null); javax.net.ssl.SSLContext x = javax.net.ssl.SSLContext.getInstance("TLSv1.3", org.conscrypt.Conscrypt.newProvider()); x.init(null, f.getTrustManagers(), null); modern = x.getSocketFactory(); } catch (java.security.GeneralSecurityException | LinkageError e) { throw new IOException("no modern connection: " + e); }
        return modern;
    }
    private static byte[] direct(String url, int max) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(); c.setConnectTimeout(8000); c.setReadTimeout(12000); c.setRequestProperty("User-Agent", "car-now-playing/1.0"); if (url.startsWith("https://routing.openstreetmap.de/")) ((javax.net.ssl.HttpsURLConnection) c).setSSLSocketFactory(modern());
        try { int k = c.getResponseCode(); if (k == 404) return null; if (k != 200) throw new IOException("HTTP " + k); try (InputStream in = c.getInputStream()) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; for (int n; (n = in.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > max) throw new IOException("too large"); } return o.toByteArray(); } } finally { c.disconnect(); }
    }
}
