package com.altroz.nowplaying;

import java.util.*;

/** Checks the adapter's language and the engine sums on the Mac. */
public class EngineTest {
    static int right, wrong; static void check(String s, boolean ok, Object got) { if (ok) right++; else { wrong++; System.out.println("WRONG " + s + ": " + got); } }
    static Engine drive(int fuel) { Engine e = new Engine(); e.fuel = fuel; return e; }
    static boolean near(float a, float b, float by) { return Math.abs(a - b) <= by; }
    public static void main(String[] a) {
        // what may be asked
        for (String s : new String[]{"010C", "010C0D", "03", "07", "0A", "ATRV", "ATZ", "0902", "0100"}) check("may ask " + s, Elm.allowed(s), s);
        for (String s : new String[]{"04", "0400", "0801", "2F0101", "3E00", "ATMA", "ATWS", "ATPP0CSV23", "ATSH7E0", "01", "1101", "0104\r04", "", "ATD"}) check("must refuse " + s, !Elm.allowed(s), s);
        // answers
        Elm.Reply r = Elm.read("010C0D\r410C1AF80D32\r\r", "010C0D"); Engine e = drive(1); check("two values", Elm.values(r, e::value) == 2 && e.rpm == 1726 && e.kmh == 50, e.rpm + " " + e.kmh);
        r = Elm.read("SEARCHING...\r41 05 7B \r\r", "0105"); Elm.values(r, e::value); check("with spaces", e.coolant == 83, e.coolant);
        r = Elm.read("00A\r0:410C1AF80D28\r1:057B0F41AAAAAA\r", "010C0D050F"); e = drive(1); check("over two frames", Elm.values(r, e::value) == 4 && e.kmh == 40 && e.coolant == 83 && e.intake == 25, e.kmh + " " + e.coolant);
        r = Elm.read("410C1A", "010C"); check("a cut answer is dropped", Elm.values(r, drive(1)::value) == 0, "");
        for (String[] s : new String[][]{{"NO DATA", "1"}, {"SEARCHING...\rUNABLE TO CONNECT", "2"}, {"CAN ERROR", "2"}, {"?", "3"}, {"STOPPED", "3"}, {"BUS INIT: ...ERROR", "2"}, {"", "0"}, {"\0\0?\r", "3"}}) { r = Elm.read(s[0] + "\r\r", "010C"); check("state of " + s[0], r.state == Integer.parseInt(s[1]) && r.parts.isEmpty(), r.state); }
        r = Elm.read("410D32\r410D31\r", "010D"); check("two computers answer", r.parts.size() == 2, r.parts.size());
        check("codes with a count", Elm.faults(Elm.read("430203010171", "03")).toString().equals("[P0301, P0171]"), Elm.faults(Elm.read("430203010171", "03")));
        check("codes, old cars", Elm.faults(Elm.read("43030101710000", "03")).toString().equals("[P0301, P0171]"), Elm.faults(Elm.read("43030101710000", "03"))); check("no codes", Elm.faults(Elm.read("4300", "03")).isEmpty(), ""); check("other letters", Elm.faults(Elm.read("4703C1004123815A", "07")).toString().equals("[U0100, C0123, B015A]"), Elm.faults(Elm.read("4703C1004123815A", "07")));
        check("many codes", Elm.faults(Elm.read("00A\r0:430403010302\r1:03030304AAAAAA", "03")).size() == 4, Elm.faults(Elm.read("00A\r0:430403010302\r1:03030304AAAAAA", "03")));
        check("volts", Elm.volts("12.4V") == 12.4f && Float.isNaN(Elm.volts("?")) && Float.isNaN(Elm.volts("0.0V")), ""); BitSet s = new BitSet(); Elm.offers(0, new int[]{0xBE, 0x3F, 0xA8, 0x13}, s); check("offers", s.get(1) && !s.get(2) && s.get(0x0C) && s.get(0x0D) && s.get(0x20) && s.get(0x11), s);
        // fuel, against figures worked out by hand: 6.2 g/s of air at 60 km/h is 2.04 l/h, so 29.4 km/l
        e = drive(1); e.rpm = 1700; e.kmh = 60; e.maf = 6.2f; e.load = 40; check("rate from air", near(e.rate(), 2.04f, .02f), e.rate());
        e = drive(1); e.rpm = 800; e.kmh = 0; e.map = 32; e.intake = 40; e.load = 25; check("idling from pressure is 0.5 to 1 litre an hour", e.rate() > .5f && e.rate() < 1, e.rate());
        e = drive(1); e.rpm = 2400; e.kmh = 70; e.map = 22; e.intake = 40; e.load = 8; check("rolling uses nothing", e.rate() == 0, e.rate()); e = drive(1); e.rpm = 0; check("engine off", e.rate() == 0, e.rate()); check("unknown stays unknown", Float.isNaN(drive(1).rate()), "");
        e = drive(2); e.rpm = 1800; e.maf = 22; e.load = 40; check("diesel in a sane range", e.rate() > 1.2f && e.rate() < 3.5f, e.rate()); e.given = 3; check("the car's own figure wins", e.rate() == 3, e.rate());
        // ten minutes at 60: ten kilometres, 0.34 litres
        e = drive(1); e.begin(0); e.rpm = 1700; e.kmh = 60; e.maf = 6.2f; e.load = 40; for (int i = 0; i <= 3000; i++) e.at(60, 1000 + i * 200L); check("ten kilometres", near(e.metres, 10000, 20), e.metres); check("mileage", near(e.average(), 29.4f, .4f) && near(e.mileage(), 29.4f, .5f), e.average() + " " + e.mileage()); check("graph", e.graph.size() >= 9 && e.graph.size() <= 10, e.graph.size()); check("calm score", e.score() >= 97, e.score()); float[] t = e.take(); check("all of it measured", near(t[2], t[0], 1), t[2]); check("taken once", near(t[0], 10000, 20) && e.take()[0] == 0, t[0]);
        float m = e.metres; e.at(60, 1000 + 3000 * 200L + 60000); check("a gap is not guessed", e.metres == m, e.metres - m);
        e = drive(1); e.begin(0); for (int i = 0; i < 600; i++) e.at(50, 1000 + i * 1000L); check("GPS alone counts distance, not fuel", near(e.metres, 8319, 30) && Float.isNaN(e.average()) && e.fuelled == 0, e.metres + " " + e.average());
        // rough driving
        e = drive(1); e.begin(0); e.rpm = 3000; e.maf = 9; e.load = 50; long now = 1000; for (int k = 0; k < 20; k++) { for (int i = 0; i <= 25; i++) e.at(i * 2.4f, now += 200); for (int i = 0; i < 60; i++) e.at(60, now += 200); for (int i = 0; i <= 20; i++) e.at(60 - i * 3, now += 200); for (int i = 0; i < 40; i++) e.at(0, now += 200); } check("hard starts and stops noticed", e.hardGo >= 18 && e.hardStop >= 18, e.hardGo + " " + e.hardStop); check("rough score", e.score() < 65, e.score());
        // gears
        e = drive(1); check("learning at first", e.gear() == -1, e.gear()); float[] real = {128, 70, 46, 35, 28}; now = 1000; Random q = new Random(4); for (int round = 0; round < 6; round++) for (int g = 0; g < 5; g++) for (int i = 0; i < 90; i++) { float v = Math.round(new float[]{16, 30, 45, 62, 85}[g] + q.nextInt(5)); e.kmh = v; e.rpm = v * real[g] * (1 + (q.nextFloat() - .5f) * .015f); e.load = 40; e.at(v, now += 200); }
        e.sort(); check("five gears", e.gears.length == 5, Arrays.toString(e.gears)); for (int g = 0; g < 5; g++) { e.kmh = 40; e.rpm = 40 * real[g]; check("gear " + (g + 1), e.gear() == g + 1, e.gear()); } e.kmh = 60; e.rpm = 850; check("clutch down", e.gear() == 0, e.gear());
        e.coolant = 85; e.kmh = 45; e.rpm = 45 * 70; e.load = 40; for (int i = 0; i < 12; i++) e.at(45, now += 200); check("shift up", e.advice == Engine.UP, e.advice); e.kmh = 100; e.rpm = 2800; for (int i = 0; i < 12; i++) e.at(100, now += 200); check("nothing above top gear", e.advice == 0, e.advice); e.kmh = 40; e.rpm = 1120; e.load = 90; for (int i = 0; i < 12; i++) e.at(40, now += 200); check("shift down", e.advice == Engine.DOWN, e.advice); e.coolant = 30; e.kmh = 45; e.rpm = 3150; for (int i = 0; i < 12; i++) e.at(45, now += 200); check("cold", e.advice == Engine.COLD, e.advice);
        // battery
        e = drive(1); check("no voltage yet", e.battery(0) == 0, ""); e.volts = 12.6f; e.rpm = 0; check("rested well", e.battery(1) == Engine.GOOD, e.battery(1)); e.volts = 11.8f; check("weak", e.battery(2) == Engine.WEAK, e.battery(2)); e = drive(1); e.rpm = 900; e.volts = 14.1f; check("charging", e.battery(3) == Engine.GOOD, ""); e.volts = 12.2f; e.battery(1000); check("not at once", e.battery(60000) != Engine.NOT_CHARGING, ""); check("not charging", e.battery(130000) == Engine.NOT_CHARGING, e.battery(130000));
        // sprint: 0 to 100 in exactly ten seconds, read five times a second
        e = drive(1); e.timing = true; now = 1000; for (int i = 0; i < 10; i++) e.at(0, now += 200); check("ready", e.race == Engine.READY, e.race); for (int i = 1; i <= 51; i++) e.at(i * 2f, now += 200); check("timer", e.race == Engine.DONE && near(e.to100, 10, .25f) && near(e.to60, 6, .25f), e.to60 + " " + e.to100); e = drive(1); now = 1000; for (int i = 0; i < 60; i++) e.at(i * 2, now += 200); check("timer rests when closed", e.race == Engine.REST, e.race);
        e.rpm = 900; e.volts = 14; e.silent(); check("nothing stays after a lost link", Float.isNaN(e.rpm) && Float.isNaN(e.kmh) && Float.isNaN(e.volts), "");
        System.out.println(right + " right, " + wrong + " wrong");
    }
}
