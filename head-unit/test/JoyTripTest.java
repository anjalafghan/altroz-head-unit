package com.altroz.nowplaying;

public final class JoyTripTest {
    private static void check(boolean test) { if (!test) throw new AssertionError(); }
    public static void main(String[] args) {
        String line = "1700000000000,3480,24.000,1.0000,14000,64,82";
        JoyTrip t = JoyTrip.parse(line);
        check(t != null && t.covered == 14000 && t.fuel == 10000 && t.metres == 24000);
        check(t.fuelPaise(10500) == 18000 && t.fuelPaise(0) == -1);
        check(t.readout().contains("58 active minutes") && !t.readout().contains("170000"));
        JoyTrip gps = JoyTrip.parse("1700000000000,800,14.000,0.0000,0,0,-1");
        check(gps.fuelPaise(10150) == 10150 && gps.readout().contains("No fuel readings"));
        check(JoyTrip.parse("1700000000000,20,0.500,0.0001,500,0,-1").fuelPaise(5000) == 1);
        check(JoyTrip.parse("1700000000000,20,10000.000,1000.0000,1,0,-1").fuelPaise(20000) == 34285713L);
        check(t.payload().equals("{\"started_ms\":1700000000000,\"distance_m\":24000,\"active_s\":3480,\"covered_m\":14000,\"fuel_tenth_ml\":10000}"));
        check(t.localCopy().trim().equals("1700000000000,3480,24.000,1.0000,14000,0,-1"));
        check(JoyTrip.parse(line+",0,0,0,0") == null && JoyTrip.parse(null) == null);
        check(JoyTrip.parse(line.replace("14000","24001")) == null);
        check(JoyTrip.parse(line.replace("24.000","NaN")) == null);
        check(JoyTrip.parse(line.replace("1.0000","0.0001")).fuel == 1);
        check(JoyTrip.greeting(8).equals("Good morning") && JoyTrip.greeting(22).equals("Good evening"));
        check(JoyTrip.calm(false,true,0,false) && JoyTrip.calm(true,false,0,false));
        check(JoyTrip.calm(false,false,.25f,false) && !JoyTrip.calm(false,false,0,false));
        JoyTrip.Stop gate = new JoyTrip.Stop();
        for (int ms = 1000; ms <= 6000; ms += 1000) {
            check(gate.accept(ms, ms, 0, 10));
            check(gate.ready(ms) == (ms == 6000));
        }
        check(!gate.ready(9000));
        check(!gate.accept(9050, 9000, 0, 10));
        check(!gate.accept(9100, 9100, .5f, 10));
        check(!gate.accept(9100, 9100, Float.NaN, 10));
        check(!gate.accept(9100, 9100, 0, 31));
        check(!gate.accept(9100, 9200, 0, 10));
        check(!gate.accept(9100, 6100, 0, 10));
        check(gate.accept(9100, 9100, 0, 10) && !gate.ready(9100));
        check(!gate.accept(9200, 9100, 0, 10));
        java.util.Set<String> mine = new java.util.HashSet<>(java.util.Arrays.asList("bluetooth 1", "wifi \"My phone\""));
        check(JoyTrip.together(mine, java.util.Collections.singleton("bluetooth 1")) && JoyTrip.together(mine, mine));
        check(!JoyTrip.together(mine, java.util.Collections.singleton("bluetooth 2")) && !JoyTrip.together(mine, java.util.Collections.<String>emptySet()));
        check(JoyTrip.wifi("<unknown ssid>") == null && JoyTrip.wifi(null) == null && JoyTrip.wifi("\"My phone\"").equals("\"My phone\""));
        check(JoyTrip.after(204) == JoyTrip.DONE && JoyTrip.after(422) == JoyTrip.DONE && JoyTrip.after(401) == JoyTrip.UNLINKED);
        for (int later : new int[]{0, 409, 429, 500, 503}) check(JoyTrip.after(later) == JoyTrip.LATER);
        String k = new String(new char[43]).replace('\0', 'a');
        check(k.equals(JoyTrip.key("\"" + k + "\"")) && JoyTrip.key("\"short\"") == null && JoyTrip.key("") == null && JoyTrip.key("<html>") == null);
        System.out.println("JoyTripTest passed");
    }
}
