package com.altroz.nowplaying;

import android.app.Activity;
import android.os.Bundle;

/** In case the unit opens the voice button's job as a page instead of sending a message: passes it on and is gone at once. */
public class SpokeKey extends Activity { @Override protected void onCreate(Bundle b) { super.onCreate(b); Car.begin(this); Spoke.voice(); finish(); } }
