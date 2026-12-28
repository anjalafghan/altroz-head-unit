package com.altroz.nowplaying;

import android.content.Context;
import android.os.*;
import android.util.Log;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** Listens for a place sent by the phone that shares its internet, and by nobody else. It can only suggest a destination; it gives nothing away. */
class Post {
    static final int PORT = 8765; private static Post me; private final Context app; private final Handler h = new Handler(Looper.getMainLooper()); private static String lastLink = ""; private static Share lastShare;
    static void begin(Context c) { if (me == null) me = new Post(c); }
    private Post(Context c) { app = c; Thread t = new Thread(this::listen, "post"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); t.start(); }
    private static void log(String s) { Log.i("NowPlaying", "send to car: " + s); }
    /** This unit's address on the phone's network, or "". */
    static String address() { try { for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && !n.isLoopback()) for (InetAddress a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress(); } catch (SocketException e) { } return ""; }
    /** The phone is always the first address of its own small network. */
    private static boolean phone(InetAddress a) { if (Tether.SIM && a.isLoopbackAddress()) return true; byte[] b = a.getAddress(); return b.length == 4 && (b[0] & 255) == 172 && b[1] == 20 && b[2] == 10 && b[3] == 1; }

    private void listen() {
        ExecutorService work = Executors.newSingleThreadExecutor(); for (;;) try (ServerSocket s = new ServerSocket(PORT, 4)) { log("listening"); for (;;) { Socket k = s.accept(); if (!phone(k.getInetAddress())) { log("a stranger was turned away"); k.close(); continue; } work.execute(() -> serve(k)); } } catch (IOException e) { SystemClock.sleep(10000); }
    }
    private void serve(Socket k) {
        try (Socket s = k) { s.setSoTimeout(6000); InputStream in = s.getInputStream(); String[] first = line(in).split(" "); int size = 0; for (String l; !(l = line(in)).isEmpty(); ) if (l.toLowerCase(Locale.ENGLISH).startsWith("content-length:")) try { size = Integer.parseInt(l.substring(15).trim()); } catch (NumberFormatException e) { }
            StringBuilder body = new StringBuilder(); if (size > 0 && size <= 8000) { byte[] b = new byte[size]; new DataInputStream(in).readFully(b); body.append(new String(b, "UTF-8")); } String say; try { say = first.length < 2 ? "Try again" : answer(first[1], body.toString()); } catch (IOException e) { say = "The car could not open the link. Check its internet."; } catch (RuntimeException e) { log("bad request: " + e.getClass().getSimpleName()); say = "The car did not understand that."; }
            byte[] b = say.getBytes("UTF-8"); OutputStream o = s.getOutputStream(); o.write(("HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8")); o.write(b); o.flush();
        } catch (IOException e) { log("dropped: " + e.getClass().getSimpleName()); }
    }
    private static String line(InputStream in) throws IOException { StringBuilder b = new StringBuilder(); for (int c; (c = in.read()) >= 0 && c != '\n'; ) { if (c != '\r') b.append((char) c); if (b.length() > 6000) throw new IOException("too long"); } return b.toString(); }

    /** /go with a link, and the position too when the phone has found it; /name gives back the place's address, for the phone to look up. */
    private String answer(String target, String body) throws IOException {
        int i = target.indexOf('?'); String path = i < 0 ? target : target.substring(0, i), all = i < 0 ? "" : target.substring(i + 1); if (path.equals("/liked")) return liked(); if (!path.equals("/go") && !path.equals("/name")) return "Altroz is listening. Send a place with the Share button in Google Maps.";
        int u = all.startsWith("u=") ? 0 : all.indexOf("&u="); String link = Share.link(u < 0 ? body : Share.plain(all.substring(u + (u == 0 ? 2 : 3)))), rest = u < 0 ? all : all.substring(0, u); Double la = null, lo = null; for (String s : rest.split("&")) try { if (s.startsWith("lat=")) la = Double.valueOf(Share.plain(s.substring(4)).trim().replace(',', '.')); if (s.startsWith("lon=")) lo = Double.valueOf(Share.plain(s.substring(4)).trim().replace(',', '.')); } catch (NumberFormatException e) { }
        Share p = link.isEmpty() ? null : open(link); if (p == null) return link.isEmpty() ? "No link arrived." : "That link has no destination. Open the place itself, then Share."; if (path.equals("/name")) return p.where.isEmpty() ? p.name : p.name + ", " + p.where;
        Share s = p.with(la, lo); boolean named = !s.name.isEmpty(); if (!named) s.name = "Shared place"; h.post(() -> Guide.of(app).receive(s, named)); return s.lat != null ? "Sent to your Altroz: " + s.name : "Your Altroz is looking for " + s.name;
    }
    /** "Play my liked songs", asked of the phone's assistant. Answers with what happened, for it to say. */
    private String liked() {
        log("liked songs asked for"); String[] said = {null}; CountDownLatch l = new CountDownLatch(1); h.post(() -> Spotify.liked(app, x -> { said[0] = x; l.countDown(); }));
        boolean in = false; try { in = l.await(25, TimeUnit.SECONDS); } catch (InterruptedException e) { } String r = in ? said[0] : "The car is still trying. Its internet is slow."; log(r); return r;
    }
    /** Follows the short link step by step, never leaving the maps sites, and stops as soon as a destination shows. */
    private static synchronized Share open(String link) throws IOException {
        if (link.equals(lastLink)) return lastShare; String u = link; Share r = null; for (int hop = 0; hop < 4; hop++) { if (!Share.known(u)) break; r = Share.read(u); if (r != null || !u.contains("goo.gl")) break; HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection(); try { c.setInstanceFollowRedirects(false); c.setConnectTimeout(8000); c.setReadTimeout(8000); c.setRequestProperty("User-Agent", "car-directions/1.0"); c.getResponseCode(); String n = c.getHeaderField("Location"); if (n == null) break; u = n; } finally { c.disconnect(); } } lastLink = link; lastShare = r; return r;
    }
}
