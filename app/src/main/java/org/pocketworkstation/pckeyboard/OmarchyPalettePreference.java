/*
 * Copyright (C) 2026 Yaroslav Bezzubets
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

package org.pocketworkstation.pckeyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;

import androidx.preference.SwitchPreferenceCompat;

/**
 * "Colours of the launcher's theme": the switch, its summary saying whether omalauncher's
 * live wallpaper "Omarchy" is set (the colours come from it).
 */
public class OmarchyPalettePreference extends SwitchPreferenceCompat
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    public OmarchyPalettePreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public void onAttached() {
        super.onAttached();
        SharedPreferences prefs = getSharedPreferences();
        if (prefs != null) prefs.registerOnSharedPreferenceChangeListener(this);
        // only for omalauncher users (and whoever has it on, to turn it off)
        setVisible(OmarchyPalette.launcherInstalled(getContext()) || isChecked());
        update();
    }

    @Override
    public void onDetached() {
        SharedPreferences prefs = getSharedPreferences();
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
        super.onDetached();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (OmarchyPalette.PREF_ENABLED.equals(key)) update();
    }

    /** On: whether the Omarchy wallpaper is set, so the keyboard is in its colours. */
    private void update() {
        setSummaryOff(R.string.summary_omarchy_palette_off);
        setSummaryOn(OmarchyPalette.fromWallpaper(getContext()) != null
                ? R.string.summary_omarchy_palette_on : R.string.summary_omarchy_palette_none);
    }
}
