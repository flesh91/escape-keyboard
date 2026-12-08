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
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.AttributeSet;

import androidx.preference.Preference;

/** "Keyboard theme": opens the theme picker; the summary names the theme and its variant. */
public class ThemePickerPreference extends Preference
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    public ThemePickerPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPersistent(false);
        setIntent(new Intent(context, ThemePickerActivity.class));
    }

    @Override
    public void onAttached() {
        super.onAttached();
        SharedPreferences prefs = getSharedPreferences();
        if (prefs != null) prefs.registerOnSharedPreferenceChangeListener(this);
        setSummary(ThemePickerActivity.summary(getContext()));
    }

    @Override
    public void onDetached() {
        SharedPreferences prefs = getSharedPreferences();
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
        super.onDetached();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        // the variant of each theme is its own key (pref_theme_variant_<id>)
        if (key != null && (KeyboardSwitcher.PREF_KEYBOARD_LAYOUT.equals(key)
                || key.startsWith(KeyboardSwitcher.PREF_THEME_VARIANT)
                || ThemePickerActivity.PREF_GOOGLE_YOU.equals(key)
                || OmarchyPalette.PREF_ENABLED.equals(key))) {
            setSummary(ThemePickerActivity.summary(getContext()));
        }
    }
}
