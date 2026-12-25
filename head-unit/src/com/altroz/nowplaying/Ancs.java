package com.altroz.nowplaying;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Apple's notification messages, taken apart. Plain Java, so it can be tested away from the car. */
class Ancs {
    static final UUID SERVICE = UUID.fromString("7905F431-B5CE-4E99-A40F-4B1E122D00D0"), SOURCE = UUID.fromString("9FBF120D-6301-42D9-8C58-25E699A21DBD"), CONTROL = UUID.fromString("69D1D8F3-45E1-49A8-9821-9BBDFDAAD9D9"), DATA = UUID.fromString("22EAC6E9-24D6-4BB5-BE44-B36ACE7C7BFB");
    static final int ADDED = 0, MODIFIED = 1, REMOVED = 2, OTHER = 0, LOCATION = 10, APP = 0, TITLE = 1, SUBTITLE = 2, MESSAGE = 3;

    /** One line from the iPhone: something was added, changed or removed. */
    static class Event {
        final int kind, category; final boolean old; final long uid;
        Event(byte[] b) { kind = b[0] & 255; old = (b[1] & 4) != 0; category = b[2] & 255; uid = (b[4] & 255L) | (b[5] & 255L) << 8 | (b[6] & 255L) << 16 | (b[7] & 255L) << 24; }
        static Event of(byte[] b) { return b == null || b.length < 8 ? null : new Event(b); }
        /** Calls, messages, mail and the rest are never looked at. */
        boolean maybeMaps() { return category == LOCATION || category == OTHER; }
    }
    static boolean maps(String app) { return app != null && (app.equals("com.google.Maps") || app.equals("com.apple.Maps")); }

    /** Asks for parts of one notification. The three texts need a length limit; the app name must not have one. */
    static byte[] ask(long uid, int... parts) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); o.write(0); for (int i = 0; i < 4; i++) o.write((int) (uid >> 8 * i) & 255);
        for (int p : parts) { o.write(p); if (p >= TITLE && p <= MESSAGE) { o.write(200); o.write(0); } } return o.toByteArray();
    }

    /** Joins the pieces of an answer. Long answers arrive in several packets with no numbering. */
    static class Answer {
        final long uid; private final int want; private final ByteArrayOutputStream got = new ByteArrayOutputStream();
        Answer(long uid, int want) { this.uid = uid; this.want = want; }
        /** The parts once all have arrived; null while some are missing. Throws when the packet belongs to something else. */
        Map<Integer, String> add(byte[] piece) {
            got.write(piece, 0, piece.length); byte[] b = got.toByteArray(); if (b.length < 5) return null;
            long id = (b[1] & 255L) | (b[2] & 255L) << 8 | (b[3] & 255L) << 16 | (b[4] & 255L) << 24; if (b[0] != 0 || id != uid) throw new IllegalStateException("answer for something else");
            Map<Integer, String> m = new LinkedHashMap<>(); int i = 5;
            while (m.size() < want) { if (i + 3 > b.length) return null; int n = (b[i + 1] & 255) | (b[i + 2] & 255) << 8; if (i + 3 + n > b.length) return null; m.put(b[i] & 255, new String(b, i + 3, n, StandardCharsets.UTF_8)); i += 3 + n; }
            return m;
        }
    }
}
