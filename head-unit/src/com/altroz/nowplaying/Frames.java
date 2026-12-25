package com.altroz.nowplaying;

import java.io.*;

/** How the car and the helper app on an Android phone talk over Bluetooth: a letter, a length, then the content. The same file is used in both apps. */
class Frames {
    /** Phone to car: S battery and signal, T next turn, M song, C its cover, R an answer. Car to phone: H hello, G please fetch, K move within the song. */
    static final char STATE = 'S', TURN = 'T', SONG = 'M', COVER = 'C', REPLY = 'R', HELLO = 'H', GET = 'G', SEEK = 'K'; static final int MAX = 3 << 20;
    static final java.util.UUID ID = java.util.UUID.fromString("a17c0de0-0002-4c6e-9d5e-a1720b7e5702");
    final char type; final byte[] data; Frames(char t, byte[] d) { type = t; data = d; }
    String text() { return new String(data, java.nio.charset.StandardCharsets.UTF_8); }
    static void send(OutputStream o, char type, byte[] data) throws IOException { byte[] all = new byte[data.length + 5]; all[0] = (byte) type; put(all, 1, data.length); System.arraycopy(data, 0, all, 5, data.length); synchronized (o) { o.write(all); o.flush(); } }
    static void send(OutputStream o, char type, String s) throws IOException { send(o, type, s.getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
    static Frames read(DataInputStream in) throws IOException { int t = in.readUnsignedByte(), n = in.readInt(); if (n < 0 || n > MAX || "STMCRHGKP".indexOf(t) < 0) throw new IOException("not our messages"); byte[] b = new byte[n]; in.readFully(b); return new Frames((char) t, b); }
    static void put(byte[] b, int at, int v) { for (int i = 0; i < 4; i++) b[at + i] = (byte) (v >>> 24 - 8 * i); }
    static int take(byte[] b, int at) { return (b[at] & 255) << 24 | (b[at + 1] & 255) << 16 | (b[at + 2] & 255) << 8 | b[at + 3] & 255; }
    /** An answer: which question, the result code, then the content. */
    static byte[] reply(int id, int code, byte[] body) { byte[] b = new byte[8 + body.length]; put(b, 0, id); put(b, 4, code); System.arraycopy(body, 0, b, 8, body.length); return b; }
    static byte[] ask(int id, String url) { byte[] u = url.getBytes(java.nio.charset.StandardCharsets.UTF_8), b = new byte[4 + u.length]; put(b, 0, id); System.arraycopy(u, 0, b, 4, u.length); return b; }
    /** The only places the phone will fetch from for the car: covers, lyrics, weather and air quality. */
    static boolean allowed(String url) { try { java.net.URI u = new java.net.URI(url); String h = u.getHost(); return "https".equals(u.getScheme()) && u.getUserInfo() == null && u.getPort() == -1 && h != null && (h.equals("itunes.apple.com") || h.endsWith(".mzstatic.com") || h.equals("lrclib.net") || h.equals("api.open-meteo.com") || h.equals("air-quality-api.open-meteo.com") || h.equals("photon.komoot.io") || h.equals("routing.openstreetmap.de")); } catch (java.net.URISyntaxException e) { return false; } }
}
