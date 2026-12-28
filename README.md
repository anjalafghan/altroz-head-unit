# Altroz head unit: a custom launcher for Android car stereos

An open-source home screen (launcher), Spotify music player with live lyrics, and turn-by-turn directions for a cheap Android car head unit. It was made for a Tata Altroz, on a slow YT9260A unit with an AC8227L chip, and replaces the factory home screen.

![Custom Android car head unit launcher with a 3D Tata Altroz, weather, speed and music](images/home-day.png)

| Night in Mumbai | Rain in Lonavala |
|---|---|
| ![Android car launcher at night with the Mumbai Sea Link](images/home-night.png) | ![Android car launcher in the rain with the Lonavala cliffs](images/home-rain.png) |

| Lyrics, in the colours of the cover | Drive screen, with an OBD2 adapter |
|---|---|
| ![Car music player showing live lyrics in the album's colours](images/lyrics.png) | ![OBD2 car dashboard with speed, revs, mileage, engine health and a 0 to 100 timer](images/drive.png) |

| Phone calls | Steering wheel buttons |
|---|---|
| ![Incoming call screen on an Android car stereo with Answer and Decline](images/call.png) | ![Page for teaching steering wheel buttons to an Android head unit](images/steering.png) |

**Read this first:** it was built for one car and one unit: a YT9260A with an AC8227L chip, Android 8.1, 2 GB of memory and a 1024×600 screen. It hasn't been tried on any other unit. Expect to change things, and keep a way back to the factory home screen.

## Is this for you?

It may help if you have a slow Android head unit and want:

- a lighter, better-looking launcher than the factory one
- lyrics and album art while music plays from a phone over Bluetooth
- to send a place from Google Maps on an iPhone to the car, without CarPlay
- internet on the head unit through the phone's Bluetooth, instead of Wi-Fi
- an OBD2 dashboard for an ELM327 Bluetooth adapter, with mileage and fault codes in plain words

It doesn't add Apple CarPlay or Android Auto.

## What it does

- **Home screen:** a 3D car you can turn, which follows the time of day and the weather, with speed, trip, clock and the current song. The scenery changes with where you are: Mumbai, Navi Mumbai, Lonavala, Pawna, the Western Ghats and Goa, with a sea cliff everywhere else.
- **Three screens side by side:** Drive, Home and Music. Slide along the bottom bar to move between them.
- **Music:** live lyrics, album colours, a queue you can rearrange, and playlists. Swipe sideways for the next song, up or down for volume, and double-tap to pause. Punjabi and Hindi lyrics can be shown in English letters, and Urdu is laid out from right to left.
- **Drive:** speed, trips and mileage from GPS and your fill-ups. With an ELM327 adapter, over ordinary or low-energy Bluetooth, it adds revs, gear, live mileage, engine temperature, battery and fault codes. It only reads from the car. **It has been tested with a simulated adapter, not yet with a real one.**
- **Directions:** search on the unit, or share a place from Google Maps on an iPhone, with stops. The unit follows the route with its own GPS, can speak the turns, and learns your usual trips. There's no moving map and no live traffic. With an optional road file it can find the way again without internet.
- **Phone calls:** a call screen with answer, hold, a second call, keypad and call back, over the scenery of where you are. The unit's own call page stays underneath as a backup. **It has not been tried on a real call yet.**
- **Steering wheel buttons:** a page that shows which presses arrive, and a short list you can work with the volume and middle buttons. **Not tried on real buttons yet.**
- **Internet over Bluetooth:** uses the phone's shared internet with the unit's Wi-Fi off.
- **Android phones:** a small helper app sends the song, turns and internet to the unit. **It has never been tried on a real phone.**

## What's here

| Folder | What it is |
|---|---|
| `head-unit/` | The app for the car's screen |
| `phone-helper/` | The helper for an Android phone |
| `shortcut/` | Makes the iPhone shortcuts "Send to Car" and "Play my liked songs" |
| `offline-roads/` | Makes the optional road and place files from OpenStreetMap data |

It's plain Java with no Gradle, made to run smoothly on a very slow chip. The only library is Google's Conscrypt, fetched and checked by a script.

## Build it

You need a Mac or Linux computer, a JDK, and the Android SDK with platform 30 and build tools 33.0.2 and 30.0.3. It has only been built on a Mac.

```bash
cd head-unit && ./build.sh
cd phone-helper && ./build.sh
```

Then install it on the unit with [ADB](https://developer.android.com/tools/adb):

```bash
adb install -r -g head-unit/build/nowplaying.apk
adb shell cmd package compile -m speed -f com.altroz.nowplaying
```

The second command prepares the app for your unit's processor, which makes it noticeably smoother. The call screen also needs to be allowed over other pages:

```bash
adb shell appops set com.altroz.nowplaying SYSTEM_ALERT_WINDOW allow
```

Caller names come from the contacts your phone shares with the unit. They are shown and never sent anywhere.
 To run the tests on your computer, use `head-unit/test.sh` after building.

**Before you make it your home screen,** open it from its icon and check that your **reversing camera and phone calls** still appear over it. The home screen option is switched off in `AndroidManifest.xml` (`.AsHome`) until you turn it on.

## Spotify

Playlists and the queue need your own Spotify Premium account and your own app ID from [Spotify's developer page](https://developer.spotify.com/dashboard). Add `http://127.0.0.1:8888/callback` as its redirect address, then run:

```bash
python3 head-unit/spotify_login.py YOUR_CLIENT_ID
```

This saves `spotify.json`. Copy it into the app's private `files` folder on the unit, which needs root. **Never share or upload that file:** it gives access to your account. Without it, the app still shows whatever the phone is playing.

## Send to Car

On a Mac, with the address shown at the bottom of the unit's Maps page:

```bash
python3 shortcut/make.py 172.20.10.5 raw.shortcut
shortcuts sign --mode anyone --input raw.shortcut --output "Send to Car.shortcut"
```

Open the result on the iPhone. In Google Maps, share a place from its own page, not from the directions page. The unit only accepts places from the iPhone that shares its internet.

For the voice command "Play my liked songs", which needs Spotify linked as above:

```bash
python3 shortcut/make_liked.py 172.20.10.5 raw.shortcut
shortcuts sign --mode anyone --input raw.shortcut --output "Play my liked songs.shortcut"
```

## Directions without internet (optional)

Download a region from [Geofabrik](https://download.geofabrik.de) as `.osm.pbf`, then:

```bash
javac -d out offline-roads/Cut.java
java -Xmx6g -cp out Cut region.osm.pbf all roads2.bin places.bin
adb push roads2.bin places.bin /sdcard/Android/data/com.altroz.nowplaying/files/
```

The files hold OpenStreetMap data under the [ODbL](https://www.openstreetmap.org/copyright), so they aren't included here.

## Your privacy, and fair use

The app sends these things out, with no name or account attached except Spotify's own sign-in:

| Service | What it gets |
|---|---|
| [routing.openstreetmap.de](https://routing.openstreetmap.de/about.html) | Your start and destination, which it logs |
| [Photon](https://photon.komoot.io) | What you search for, and roughly where you are |
| [Open-Meteo](https://open-meteo.com) | Roughly where you are, for weather and air quality |
| [LRCLIB](https://lrclib.net), Apple's iTunes search | Song and artist names, for the current song and the next few |

These are free, shared services with their own rules. Please keep requests rare, or point the app at your own servers if many people will use it.

## Safety

Set the destination while parked. The app locks typing while the car is moving, but you're responsible for how you use it. Directions can be wrong, so follow the road signs. There's no warranty.

## Licence and credits

The code is under the [MIT licence](LICENSE). The car and landscape pictures in `head-unit/assets` and `images` are [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) by anjalafghan, except the moonlit bridge on the call screen (`call.webp`), which was made with an AI image tool. The car is also a [free 3D model](https://github.com/anjalafghan/tata-altroz-3d).

Thanks to:
- [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, [OSRM](https://project-osrm.org), FOSSGIS and [Photon](https://github.com/komoot/photon) for the maps. Something wrong on the road? [Fix the map](https://www.openstreetmap.org/fixthemap).
- [LRCLIB](https://lrclib.net) for lyrics, and [Open-Meteo](https://open-meteo.com) for weather
- [Conscrypt](https://github.com/google/conscrypt) (Apache 2.0)
- [Lotus](https://github.com/dn0ne/lotus) and [YesPlayMusic](https://github.com/qier222/YesPlayMusic) for design ideas. None of their code is used.
- [Blender](https://www.blender.org) for the scenes, and Claude, which helped write the code

This is a personal project. It isn't connected to Tata Motors, Spotify, Google or Apple, and their names and logos belong to them.
