package com.altroz.nowplaying;

import java.util.*;

/**
 * What plays next, in the order the user put it. Spotify lets an app add a song and skip, but not move or remove one. So the wanted order is kept here, and
 * each song is handed over in time: a handed song always plays before the playlist goes on. Nothing restarts, and the playlist is not lost.
 * Plain Java, so it can be tested on its own.
 */
class Order {
    /** What Spotify can be asked. The answer is null, or says what went wrong. */
    interface Phone { /** Adds a song, or none, and then skips so many times. */ void push(String add, int skip, Covers.Found<String> done); /** Goes to one of the songs Spotify itself has lined up. */ void play(Spotify.Now now, int index, Covers.Found<String> done); /** Goes on from the first of these songs in one step, in the same playlist where possible. */ default void restart(Spotify.Now now, List<Spotify.Song> songs, Covers.Found<String> done) { done.on("not here"); } }
    /** Spotify's own list needs a moment to show what was handed over. */ static final long LAG = 12000; /** After arranging, wait a little: more may follow. */ static final long REST = 3000; static final long LATE = 20000, END = 1500, RETRY = 10000;
    /** How long the phone lets songs overlap. Its next song is settled that much earlier, and the answer has to get there first. */ long lead; long end() { return lead > 0 ? lead + 3500 : END; }
    private final Phone phone; private Spotify.Now last = new Spotify.Now(); /** As Spotify has it. */ private List<Spotify.Song> own = new ArrayList<>(); /** As the user wants it; null while that is the same. */ private List<Spotify.Song> plan;
    /** Handed over and not played yet, in order. */ private final List<String> sent = new ArrayList<>(); /** Every song already counted in, so a removed one does not come back. */ private final Set<String> known = new HashSet<>(); /** Added by the user; and put in its place by the user. */ private final Set<String> mine = new HashSet<>(), placed = new HashSet<>();
    /** After shuffle was switched: the user's own songs and their places. Everything between them follows Spotify's new order. */ private static final class Pin { final Spotify.Song s; int at; Pin(Spotify.Song s, int at) { this.s = s; this.at = at; } } private List<Pin> pins; /** Removed by the user, or already played out of turn. */ private final Set<String> gone = new HashSet<>();
    /** The song that plays, and those before it. */ private Spotify.Song now; private final ArrayDeque<Spotify.Song> past = new ArrayDeque<>(); /** The next song, and the one playing, came by a jump over others: Spotify would go back to one that was only passed. */ private boolean odd, strayed; /** Previous was just pressed. */ private boolean returning;
    private String at = ""; private long sentAt = -LAG, touchedAt = -REST, retryAt; private int busy;
    Order(Phone p) { phone = p; }

    List<Spotify.Song> songs() { return plan != null ? plan : own; }
    /** True while the order differs from what Spotify would play by itself. */
    boolean changed() { return plan != null; }
    boolean playing(String uri) { return at.equals(uri); }
    private static int index(List<Spotify.Song> l, String uri) { for (int i = 0; i < l.size(); i++) if (uri.equals(l.get(i).uri)) return i; return -1; }

    /** What was handed over stands in front in Spotify's list; the same song further back is the playlist's own. */
    private boolean first(int k) { return k < own.size() && own.get(k).uri.equals(sent.get(k)); }

    /** On repeat Spotify lists the same songs again and again, or only the playing one. One round is enough. A song that is both lined up and in the playlist is no round. */
    private static List<Spotify.Song> once(Spotify.Now n) {
        List<Spotify.Song> l = new ArrayList<>(n.next); if (n.repeat.equals("track")) { l.clear(); return l; } if (!n.repeat.equals("context")) return l;
        for (int from = 0; from < 6; from++) for (int p = 1; from + p < l.size(); p++) { boolean round = true; for (int k = from + p; k < l.size() && round; k++) round = l.get(k).uri.equals(l.get(k - p).uri); if (round) return new ArrayList<>(l.subList(0, from + p)); } return l;
    }

    // ---- what the phone says
    /** The song has changed, or is about to. Returns the rest of the queue, or null when the song was in neither list. */
    Spotify.Now advance(Spotify.Now q, String title, String artist) {
        Spotify.Now n = q.after(title, artist); String k = Guess.key(title, artist); if (plan != null) for (Spotify.Song s : plan) if (Guess.key(s.title, s.artist).equals(k)) { if (n == null || !s.uri.equals(n.current.uri)) { n = copy(q, q.next); n.current = s; } break; }
        if (n == null && now != null && !past.isEmpty() && Guess.key(past.peek().title, past.peek().artist).equals(k)) { n = copy(q, own); n.next.add(0, now); n.current = past.peek(); }
        if (n == null) return null; String uri = n.current.uri;
        // A song that was handed over did not move the playlist along, so everything else is still to come.
        if (sent.contains(uri)) { List<Spotify.Song> rest = new ArrayList<>(own); int i = index(rest, uri), to = sent.indexOf(uri); if (i >= 0) rest.remove(i); for (int j = 0; j < to; j++) if ((i = index(rest, sent.get(j))) >= 0) rest.remove(i); n = copy(n, rest); }
        last = n; Spotify.Song left = step(n.current); own = once(n); if (left != null) back(left); return n;
    }
    private static Spotify.Now copy(Spotify.Now q, List<Spotify.Song> next) { Spotify.Now n = new Spotify.Now(); n.current = q.current; n.context = q.context; n.shuffle = q.shuffle; n.repeat = q.repeat; n.liked = q.liked; n.next = new ArrayList<>(next); return n; }
    /** This song plays now. When that is the one from before, returns the song that was left by going back. */
    private Spotify.Song step(Spotify.Song s) { String uri = s.uri; if (uri.equals(at)) { returning = false; return null; } Spotify.Song left = now; now = s; /* The song from before may also have been lined up again; then this is a step forward. */ boolean ahead = !returning && (odd || !songs().isEmpty() && songs().get(0).uri.equals(uri)), known = !ahead && !past.isEmpty() && past.peek().uri.equals(uri), back = known || returning; returning = false; strayed = odd; odd = false; if (known) past.pop(); else if (back) { } else if (left != null) { past.push(left); if (past.size() > 30) past.removeLast(); } forth(uri); return back ? left : null; }
    /** After going back, the song that was left comes next again, as in any player. Spotify does that by itself only for songs of the playlist. */
    private void back(Spotify.Song left) {
        boolean ours = seen.containsKey(left.uri); if (plan == null) { if (!ours) return; begin(); } int i = index(plan, left.uri); if (i > 0) plan.remove(i); if (i != 0) { plan.add(0, left); if (pins != null) for (Pin q : pins) q.at++; } known.add(left.uri); gone.remove(left.uri); if (ours) { mine.add(left.uri); placed.add(left.uri); if (pins != null) pins.add(0, new Pin(left, 0)); }
    }
    private void forth(String uri) {
        at = uri; if (plan != null) gone.add(uri); if (pins != null) for (Iterator<Pin> k = pins.iterator(); k.hasNext(); ) { Pin q = k.next(); if (q.s.uri.equals(uri)) k.remove(); else if (q.at > 0) q.at--; } int i = sent.indexOf(uri); if (i >= 0) sent.subList(0, i + 1).clear(); mine.remove(uri); placed.remove(uri); if (plan != null && (i = index(plan, uri)) >= 0) plan.remove(i);
    }
    /** Spotify's own list, asked for every now and then. */
    void read(Spotify.Now n, long now) {
        boolean same = Objects.equals(last.context, n.context); last = n; Spotify.Song left = step(n.current); own = once(n); boolean all = true; for (int k = 0; k < sent.size(); k++) all &= first(k);
        // While one song repeats, Spotify does not say what is lined up, so what was handed over stays remembered.
        if (n.repeat.equals("track")) { if (plan == null) return; } else if (now - sentAt >= LAG) for (Iterator<String> i = sent.iterator(); i.hasNext(); ) { int k = index(own, i.next()); if (k < 0 || k > sent.size()) i.remove(); }
        else for (int k = 0; k < sent.size(); k++) if (!first(k)) { Spotify.Song s = find(sent.get(k)); if (s != null) own.add(Math.min(k, own.size()), s); }
        if (left != null) back(left);
        if (pins != null) { if (!same && !known.contains(at) && !sent.contains(at)) { clear(); return; } fit(); if (all && busy == 0 && plan.size() == own.size() && alike(0, 0)) { plan = null; pins = null; } return; }
        if (plan == null) return;
        // Something else was started on the phone: that is what the user wants now.
        boolean any = own.isEmpty(); for (Spotify.Song s : own) any |= known.contains(s.uri); if (!any || !same && !known.contains(at)) { clear(); return; }
        for (Spotify.Song s : own) if (known.add(s.uri)) plan.add(s); if (all && busy == 0 && now - touchedAt >= REST && own.size() <= plan.size() && alike(0, 0)) plan = null;
    }
    private final Map<String, Spotify.Song> seen = new LinkedHashMap<String, Spotify.Song>() { @Override protected boolean removeEldestEntry(Map.Entry<String, Spotify.Song> e) { return size() > 60; } }; private Spotify.Song find(String uri) { return seen.get(uri); }
    /** Spotify's list from here on is the wanted one from there on. */
    private boolean alike(int from, int to) {
        List<Spotify.Song> p = songs(); int a = own.size() - from, b = p.size() - to; if (a < b && own.size() < 20) return false; for (int i = 0; i < Math.min(a, b); i++) if (!own.get(from + i).uri.equals(p.get(to + i).uri)) return false; return a > 0 && b > 0 || a <= 0 && b <= 0;
    }
    /** Something else is being started. What Spotify already has from us still plays first, as in Spotify itself. */
    void clear() { plan = null; pins = null; known.clear(); placed.clear(); gone.clear(); mine.retainAll(sent); }
    /** Shuffle was switched on or off: what the user added or moved up keeps its place, the rest will come in Spotify's new order. */
    void mix() { List<Pin> l = new ArrayList<>(); List<Spotify.Song> now = songs(); for (int i = 0; i < now.size(); i++) if (mine.contains(now.get(i).uri) || placed.contains(now.get(i).uri)) l.add(new Pin(now.get(i), i)); begin(); pins = l; }
    private void fit() {
        Set<String> had = new HashSet<>(gone); had.add(at); for (Pin q : pins) had.add(q.s.uri); plan = new ArrayList<>(); for (Spotify.Song s : own) { known.add(s.uri); if (had.add(s.uri)) plan.add(s); } for (Pin q : pins) plan.add(Math.min(q.at, plan.size()), q.s);
    }

    // ---- what the user wants
    private void begin() { pins = null; if (plan != null) return; gone.clear(); plan = new ArrayList<>(); known.clear(); for (Spotify.Song s : own) if (known.add(s.uri)) plan.add(s); known.add(at); }
    /** Puts a song first, or behind the ones the user already lined up. Returns its place, counted from 1; 0 when it is playing right now. */
    int add(Spotify.Song s, boolean first, long now, Covers.Found<String> done) {
        if (s.uri.equals(at)) return 0; begin(); int i = index(plan, s.uri); if (i >= 0) plan.remove(i); i = 0; if (!first) while (i < plan.size() && placed.contains(plan.get(i).uri)) i++;
        plan.add(i, s); gone.remove(s.uri); known.add(s.uri); mine.add(s.uri); placed.add(s.uri); seen.put(s.uri, s); hand(now, done); return i + 1;
    }
    /** Moves a song in front of another, or to the end when that is null. */
    void move(String uri, String before, long now) {
        if (uri.equals(before)) return; begin(); int i = index(plan, uri); if (i < 0) return; Spotify.Song s = plan.remove(i); int to = before == null ? plan.size() : index(plan, before); if (to < 0) to = Math.min(i, plan.size()); plan.add(to, s); if (to < i) placed.add(uri); else placed.remove(uri); touchedAt = now;
    }
    void remove(String uri, long now) { begin(); int i = index(plan, uri); if (i < 0) return; plan.remove(i); gone.add(uri); mine.remove(uri); placed.remove(uri); touchedAt = now; }

    // ---- handing over
    /** Songs the user added go to Spotify at once when they fit behind what it already has. Then they also play when this app is closed. */
    private void hand(long now, Covers.Found<String> done) {
        int k = sent.size(); if (plan == null || busy > 0 || k >= plan.size() || !fits() || !mine.contains(plan.get(k).uri)) { if (done != null) done.on(null); return; }
        if (k == 0 && !own.isEmpty() && own.get(0).uri.equals(plan.get(0).uri)) { if (done != null) done.on(null); return; } give(plan.get(k), now, bad -> { if (done != null) done.on(bad); if (bad == null) hand(now, null); });
    }
    /** What Spotify has from us is what should come first. */
    private boolean fits() { for (int i = 0; i < sent.size(); i++) if (i >= plan.size() || !plan.get(i).uri.equals(sent.get(i))) return false; return true; }
    private void give(Spotify.Song s, long now, Covers.Found<String> done) {
        final String uri = s.uri; seen.put(uri, s); own.add(Math.min(sent.size(), own.size()), s); sent.add(uri); sentAt = now; busy++;
        phone.push(uri, 0, bad -> { busy--; if (bad != null) { sent.remove(uri); int i = index(own, uri); if (i >= 0) own.remove(i); retryAt = now + RETRY; } done.on(bad); });
    }
    /**
     * Called every second. Hands over the next song once the list has been left alone, or shortly before the playing one ends.
     * True when the wanted song can only come next by skipping now, in the very last moment.
     */
    boolean work(long now, long left, boolean closed) {
        if (plan == null || plan.isEmpty() || busy > 0 || now < retryAt || now - touchedAt < REST || !closed && left > LATE + lead) return false; String first = plan.get(0).uri; if (rejoins()) return left >= 0 && left < end();
        if (sent.isEmpty()) { if (own.isEmpty() || !own.get(0).uri.equals(first)) give(plan.get(0), now, bad -> { }); return false; } return left >= 0 && left < end() && !sent.get(0).equals(first);
    }
    /**
     * Songs handed over do not move Spotify's own place in the playlist. Before the known songs run out, that place has to catch up, or it would play old ones
     * again. This can only be done by going to the next song directly, which happens in the last second of the one that plays.
     */
    private boolean rejoins() { if (!sent.isEmpty() || plan == null || plan.isEmpty()) return false; int i = index(own, plan.get(0).uri); return i > 0 && alike(i, 0) && (plan.size() <= (listed() ? 12 : 3) || !listed() && i >= 2 && i <= 4); }
    /** Spotify can go straight to a song in a playlist or album. Shuffled, that would mix the rest anew. */ private boolean listed() { return !last.shuffle && last.context != null && (last.context.contains(":playlist:") || last.context.contains(":album:")); }
    /** More than this many skips by itself is heard as songs flying past, so it never happens. */ private static final int FEW = 2;
    /**
     * The song is about to end by itself and the wanted one would not follow. Never skips through a row of songs: Spotify is told once where to go on, and
     * where its queue already holds other songs of ours, those come first and the list here says so.
     * True when the wanted song has been asked for now.
     */
    boolean turn(long now, Covers.Found<String> done) {
        if (plan == null || plan.isEmpty() || busy > 0) { done.on(null); return false; } final Spotify.Song s = plan.get(0); returning = false;
        if (rejoins()) {
            if (!listed() && index(own, s.uri) < FEW) return jump(0, now, done); final List<Spotify.Song> want = new ArrayList<>(plan); boolean mixes = last.shuffle; odd = true; busy++;
            phone.restart(last, want, bad -> { busy--; if (bad != null) { odd = false; retryAt = now + RETRY; done.on(bad); return; } if (mixes && !(mine.isEmpty() && placed.isEmpty())) mix(); else clear(); own = new ArrayList<>(want); done.on(null); }); return true;
        }
        int k = sent.indexOf(s.uri); if ((k >= 0 ? k : sent.size()) < FEW) return jump(0, now, done);
        for (int i = sent.size() - 1; i >= 0; i--) { Spotify.Song o = find(sent.get(i)); if (o == null) continue; int j = index(plan, o.uri); if (j >= 0) plan.remove(j); plan.add(0, o); } done.on(null); return false;
    }
    /** True when the next song needs a skip in the last second, so someone has to be there then. */
    boolean waits() { return plan != null && !plan.isEmpty() && (rejoins() || !sent.isEmpty() && !sent.get(0).equals(plan.get(0).uri)); }
    /** Previous was pressed. False when the phone's ordinary button is right; otherwise the song heard before is being asked for. */
    boolean goBack(long time, Covers.Found<String> done) {
        returning = true; if (!strayed || past.isEmpty()) return false; final Spotify.Song s = past.peek(); if (plan == null) begin(); int skip = sent.size() + 1; for (String u : sent) { int j = index(own, u); if (j >= 0) own.remove(j); }
        sent.clear(); sent.add(s.uri); own.add(0, s); sentAt = time; busy++; phone.push(s.uri, skip, bad -> { busy--; if (bad != null) { sent.remove(s.uri); returning = false; } done.on(bad); }); return true;
    }
    Spotify.Song before() { return past.peek(); }
    /** Goes to one of these songs. False when the phone's ordinary skip does it. */
    boolean jump(int n, long now, Covers.Found<String> done) {
        final Spotify.Song s = songs().get(n); int i = index(own, s.uri); returning = false; boolean straight = i >= 0 && alike(i, n) && (i <= 4 || listed() && sent.isEmpty() || plan != null && plan.size() - n <= 3); if (!straight) begin(); if (plan != null) plan.subList(0, n).clear(); odd = straight && i > 0; if (straight && i == 0 && busy == 0) return false;
        Covers.Found<String> end = bad -> { busy--; if (bad != null) { sent.remove(s.uri); retryAt = now + RETRY; if (plan != null && index(plan, s.uri) < 0) plan.add(0, s); } done.on(bad); }; busy++;
        if (straight) { Spotify.Now q = copy(last, own); boolean ours = !sent.isEmpty(); for (int k = 0; k < i; k++) sent.remove(own.get(k).uri); if (ours || i == 0 || !listed()) phone.push(null, i + 1, end); else phone.play(q, i, end); return true; }
        // Behind everything handed over before, or already first among it.
        int k = sent.indexOf(s.uri), skip = k >= 0 ? k + 1 : sent.size() + 1; odd = skip > 1; List<String> gone = new ArrayList<>(sent.subList(0, k >= 0 ? k : sent.size())); for (String u : gone) { int j = index(own, u); if (j >= 0) own.remove(j); } sent.removeAll(gone);
        seen.put(s.uri, s); if (k < 0) { sent.add(s.uri); own.add(0, s); sentAt = now; } phone.push(k >= 0 ? null : s.uri, skip, end); return true;
    }
}
