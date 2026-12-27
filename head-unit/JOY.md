# Joy in Altroz Home

Open **Trip → Joy** while safely parked. A fresh GPS fix showing low speed for five seconds enables the controls. This cannot detect park gear or distinguish traffic lights from parking. Never use it in traffic.

- **Quiet ride** reduces scene and waveform motion and suppresses the welcome for up to two hours in this process. Open the same screen to end it early. It leaves guidance, calls, volume, alerts and the factory camera alone.
- **Review drive** shows only the latest completed drive. The launcher keeps drives of at least 500 m and may finish one on the next startup. Check the time in IST and the distance. Skip it if another driver used the car. Fuel coverage is the fraction of distance with fuel data, which can itself be estimated.
- **Petrol estimate** uses the configured price in Setup, fills only the uncovered distance at 14 km/L and rounds once to paise. Check this price. It excludes tolls and parking. The phone can use different assumptions.
- **Read aloud** is optional. It asks the installed Android speech engine for an English voice marked as local and installed. It reads distance, duration and fuel coverage only. Use a trusted engine. No voice is requested in Quiet ride or during turn guidance. The text view still works without a voice. Use Close or Stop reading to interrupt.
- **Offline** — Save a local file to private media. On a phone or computer open Joy → Me → Drives → Import file. The copy is plaintext. Delete it after review. If GPS or the Android document picker is unavailable, enter the drive manually in Joy.
- **Online** — With the matching Joy backend deployed, choose Me → Drives → Receive on your phone. Enter the 12 digits from your own screen into the parked launcher within five minutes. Check the destination before sending. Review and save on the phone. If the connection drops, check whether the phone received it before trying again. This feature only supports joy.fly.dev.

Sending explicitly posts one summary to `https://joy.fly.dev/api/hook/drive` with an `X-Drive-Code` header. It contains start time (Unix milliseconds), active seconds, distance and fuel coverage (metres), and fuel (tenths of a millilitre). No route, peak speed, score, identity, account token or ledger data is in the payload. The file uses 0 and -1 placeholders for the final two columns. This is the one-drive way; it never retries. Closing the screen cannot retract an already dispatched request. Existing launcher data collection is independent.

## Sending by itself

**Send drives by themselves** connects the car to one Joy account, once. On the phone open Joy → Me → Drives → Connect the car, and type its five-minute code here while your phone is connected by Bluetooth or its hotspot.

- The code is exchanged for a key kept in the app's private settings. It can hand over drives and nothing else. Stop forgets it here; Disconnect the car in Joy makes it worthless.
- Only drives that finish after connecting are sent, oldest first, and only while the phone that made the connection is connected again. Another phone sends nothing. The launcher finishes a drive after ten minutes parked or at the next start, so most arrive then.
- Joy asks "Was this you?" about each one and saves nothing before the answer: the car cannot tell who drove.
- No answer or a busy server is tried again later. A drive Joy finds wrong is skipped, and a refused key is forgotten.

## Verification

Run the existing build and test scripts, including JoyTripTest. Before using this on a vehicle, check the signature against the installed app and preserve a way back to the stock launcher. Do not uninstall to bypass a signing mismatch. With the vehicle safely parked, check small-screen layout and keyboard, permission denial, a stale fix, file cancellation, a bad code, expiry, duplicate sends, phone review and interrupted network. Verify the normal reverse camera, calls, navigation, audio and sleep/wake paths independently. Test movement restrictions with simulated inputs on a bench. This source change does not establish device compatibility.
