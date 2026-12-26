package com.altroz.nowplaying;
public class DriveTest { static int ok, bad; static void b(String n, boolean v) { if (v) ok++; else { bad++; System.out.println("WRONG " + n); } }
 public static void main(String[] x) {
  Drive.Shift s = new Drive.Shift(); long M = 60000; int told = 0; long first = 0; for (long t = 0; t <= 170; t++) { boolean light = t % 20 > 17; if (s.at(light ? 0 : 15, t * M)) { told++; if (first == 0) first = t; } } b("two hours, lights do not count as a break: " + first, first == 120); b("again after half an hour: " + told, told == 2);
  s = new Drive.Shift(); told = 0; for (long t = 0; t < 230; t++) { boolean rest = t >= 100 && t < 120; if (s.at(rest ? 0 : 15, t * M)) told++; } b("a real break starts afresh", told == 0); s = new Drive.Shift(); told = 0; for (long t = 0; t < 300; t++) if (s.at(0, t * M)) told++; b("parked says nothing", told == 0);
  b("north", Drive.compass(3, "").equals("N") && Drive.compass(358, "").equals("N")); b("south-west", Drive.compass(225, "").equals("SW")); b("no flicker", Drive.compass(24, "N").equals("N") && Drive.compass(340, "N").equals("N")); b("then turns", Drive.compass(35, "N").equals("NE") && Drive.compass(92, "N").equals("E"));
  b("lower", Drive.lower(20) == 12 && Drive.lower(10) == 7 && Drive.lower(8) == 8 && Drive.lower(3) == 3 && Drive.lower(0) == 0 && Drive.lower(30) == 18);
  b("last drive", Trip.words(12400, 31 * 60, 1000).equals("Last drive 12.4 km in 31 min") && Trip.words(152000, 9300, 1000).equals("Last drive 152 km in 2 h 35 min") && Trip.words(300, 500, 1000).isEmpty() && Trip.words(9000, 900, 9L * 86400000).isEmpty());
  System.out.println(ok + " right, " + bad + " wrong"); } }
