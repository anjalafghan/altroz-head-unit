package com.altroz.nowplaying;

import java.util.*;

/** Fault codes in words anyone understands. Codes not in the list are described by the part of the car they belong to, never guessed closer than that. */
final class Faults {
    private Faults() { }
    /** 0 fine to drive, 1 have it checked soon, 2 stop when safe. */ private static final Map<String, String> LIST = new HashMap<>();
    static {
        String[] l = {
            "P0010 1 Valve timing control fault", "P0011 1 Valve timing too early", "P0014 1 Exhaust valve timing off", "P0016 1 Engine timing doesn't line up", "P0030 0 Oxygen sensor heater fault", "P0036 0 Rear oxygen sensor heater", "P0068 1 Air reading doesn't match throttle", "P0087 1 Fuel pressure too low", "P0088 1 Fuel pressure too high",
            "P0100 1 Air flow sensor fault", "P0101 1 Air flow sensor reads oddly", "P0102 1 Air flow sensor reads low", "P0103 1 Air flow sensor reads high", "P0105 1 Air pressure sensor fault", "P0106 1 Air pressure sensor reads oddly", "P0107 1 Air pressure sensor reads low", "P0108 1 Air pressure sensor reads high", "P0110 0 Intake air sensor fault", "P0112 0 Intake air sensor reads low", "P0113 0 Intake air sensor reads high",
            "P0115 1 Engine temperature sensor fault", "P0116 1 Engine temperature reads oddly", "P0117 1 Temperature sensor reads low", "P0118 1 Temperature sensor reads high", "P0120 1 Throttle sensor fault", "P0121 1 Throttle sensor reads oddly", "P0122 1 Throttle sensor reads low", "P0123 1 Throttle sensor reads high", "P0125 0 Engine warms up too slowly", "P0128 0 Thermostat may be stuck open",
            "P0130 0 Oxygen sensor fault", "P0131 0 Oxygen sensor reads low", "P0132 0 Oxygen sensor reads high", "P0133 0 Oxygen sensor is slow", "P0134 0 Oxygen sensor not responding", "P0135 0 Oxygen sensor heater fault", "P0136 0 Rear oxygen sensor fault", "P0138 0 Rear oxygen sensor reads high", "P0140 0 Rear oxygen sensor silent", "P0141 0 Rear oxygen sensor heater",
            "P0170 1 Fuel mix is off", "P0171 1 Too much air, too little fuel", "P0172 1 Too much fuel, too little air", "P0201 1 Injector 1 fault", "P0202 1 Injector 2 fault", "P0203 1 Injector 3 fault", "P0204 1 Injector 4 fault", "P0217 2 Engine is overheating", "P0219 1 Engine was over-revved", "P0230 1 Fuel pump circuit fault", "P0234 1 Turbo pressure too high", "P0299 1 Turbo pressure too low",
            "P0300 2 Engine is misfiring", "P0301 1 Cylinder 1 is misfiring", "P0302 1 Cylinder 2 is misfiring", "P0303 1 Cylinder 3 is misfiring", "P0304 1 Cylinder 4 is misfiring", "P0325 1 Knock sensor fault", "P0327 1 Knock sensor reads low", "P0335 1 Crankshaft sensor fault", "P0336 1 Crankshaft sensor reads oddly", "P0340 1 Camshaft sensor fault", "P0341 1 Camshaft sensor reads oddly", "P0351 1 Ignition coil 1 fault", "P0352 1 Ignition coil 2 fault", "P0353 1 Ignition coil 3 fault",
            "P0401 0 Exhaust recirculation is low", "P0420 0 Catalytic converter is weak", "P0430 0 Catalytic converter is weak", "P0440 0 Fuel vapour system fault", "P0441 0 Fuel vapour valve fault", "P0442 0 Small fuel vapour leak", "P0443 0 Fuel vapour valve circuit", "P0446 0 Fuel vapour vent fault", "P0455 0 Fuel cap loose, or a vapour leak", "P0456 0 Tiny fuel vapour leak", "P0460 0 Fuel gauge sensor fault", "P0480 1 Cooling fan circuit fault",
            "P0500 1 Road speed sensor fault", "P0505 0 Idle speed control fault", "P0506 0 Idle is too slow", "P0507 0 Idle is too fast", "P0520 2 Oil pressure sensor fault", "P0522 2 Oil pressure reads low", "P0524 2 Oil pressure is too low", "P0560 1 Battery voltage is off", "P0562 1 Battery voltage is low", "P0563 1 Battery voltage is high", "P0571 0 Brake light switch fault", "P0601 1 Engine computer memory fault", "P0606 1 Engine computer fault", "P0620 1 Alternator circuit fault", "P0627 1 Fuel pump circuit fault", "P0638 1 Throttle doesn't follow", "P0700 1 Gearbox reports a fault", "P0704 0 Clutch switch fault", "P0830 0 Clutch switch fault",
            "P2096 0 Fuel mix slightly lean", "P2097 0 Fuel mix slightly rich", "P2106 1 Throttle works in limp mode", "P2111 1 Throttle stuck open", "P2112 1 Throttle stuck closed", "P2122 1 Accelerator sensor reads low", "P2127 1 Accelerator sensor reads low", "P2135 1 Throttle sensors disagree", "P2138 1 Accelerator sensors disagree", "P2187 1 Mix too lean at idle", "P2188 1 Mix too rich at idle", "P2263 1 Turbo pressure is off",
            "U0001 1 Car network fault", "U0100 1 Lost contact with engine computer", "U0101 1 Lost contact with gearbox computer", "U0121 1 Lost contact with ABS computer", "U0140 0 Lost contact with body computer", "U0155 0 Lost contact with the dashboard"};
        for (String s : l) LIST.put(s.substring(0, 5), s.substring(6));
    }
    private static String entry(String c) { return LIST.get(c); }
    static int level(String c) { String e = entry(c); return e != null ? e.charAt(0) - '0' : c.startsWith("C") || c.startsWith("U") || c.startsWith("P03") ? 1 : c.startsWith("B") ? 0 : 1; }
    static String title(String c) {
        String e = entry(c); if (e != null) return e.substring(2); if (c.startsWith("B")) return "Fault in the body electronics"; if (c.startsWith("C")) return "Fault in brakes or steering"; if (c.startsWith("U")) return "Parts of the car lost contact"; if (!c.startsWith("P0")) return "Engine fault, maker's own code";
        switch (c.charAt(2)) { case '0': case '1': case '2': return "Fuel or air supply fault"; case '3': return "Ignition fault"; case '4': return "Exhaust cleaning fault"; case '5': return "Speed or idle control fault"; case '6': return "Engine computer fault"; default: return "Gearbox fault"; }
    }
    static String advice(String c) { return new String[]{"Fine to drive, mention it at the service", "Drive gently, have it checked soon", "Stop when safe, call a garage"}[level(c)]; }
}
