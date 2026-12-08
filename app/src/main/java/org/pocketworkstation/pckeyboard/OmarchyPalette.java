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

import android.app.WallpaperColors;
import android.app.WallpaperInfo;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.preference.PreferenceManager;

import androidx.core.graphics.ColorUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * The keyboard in the colours of an Omarchy theme. omalauncher's live wallpaper "Omarchy"
 * (OmarchyWallpaperService) tells Android the theme's colours: its accent as the primary
 * colour, its background as the tertiary one, light or dark as the dark-text hint. With
 * "pref_omarchy_palette" on and that wallpaper set, the keyboard is drawn like the Google
 * theme in these colours, the text, keys and hints made from them; with any other
 * wallpaper it keeps its own theme. Roles: the case is "background", letter keys
 * "lighter_background", text "foreground", hints "dark_foreground", Enter and the locked
 * Shift "accent".
 */
final class OmarchyPalette {
    static final String PREF_ENABLED = "pref_omarchy_palette";
    // omalauncher's live wallpaper, in its own build and in forks (another package)
    static final String WALLPAPER_SERVICE = ".theme.OmarchyWallpaperService";

    final boolean light;
    final int background, letter, function, pressed, sticky, accent;
    final int text, hint, onAccent;

    private OmarchyPalette(Map<String, Integer> c, boolean light) {
        this.light = light;
        background = c.get("background");
        text = c.get("foreground");
        letter = pick(c, "lighter_background", ColorUtils.blendARGB(background, text, 0.12f));
        // function keys between the case and the letters, as Gboard draws them
        function = ColorUtils.blendARGB(letter, background, 0.45f);
        pressed = pick(c, "selection", ColorUtils.blendARGB(letter, text, 0.2f));
        accent = pick(c, "accent", text);
        sticky = ColorUtils.blendARGB(letter, accent, 0.35f);
        int muted = pick(c, "dark_foreground", ColorUtils.blendARGB(text, letter, 0.45f));
        hint = ColorUtils.calculateContrast(muted, letter) >= 2.5 ? muted
                : ColorUtils.blendARGB(text, letter, 0.35f);
        onAccent = ColorUtils.calculateContrast(text, accent) >= 3 ? text
                : ColorUtils.calculateLuminance(accent) > 0.4 ? Color.BLACK : Color.WHITE;
    }

    private static int pick(Map<String, Integer> c, String key, int fallback) {
        Integer v = c.get(key);
        return v != null ? v : fallback;
    }

    /** Whether a launcher with the "Omarchy" live wallpaper (omalauncher or a fork) is installed. */
    static boolean launcherInstalled(Context context) {
        if (Build.VERSION.SDK_INT < 27) return false;
        try {
            for (android.content.pm.ResolveInfo info : context.getPackageManager().queryIntentServices(
                    new android.content.Intent("android.service.wallpaper.WallpaperService"), 0)) {
                if (info.serviceInfo != null && info.serviceInfo.name != null
                        && info.serviceInfo.name.endsWith(WALLPAPER_SERVICE)) {
                    return true;
                }
            }
        } catch (RuntimeException e) {
            // no answer: as if not installed
        }
        return false;
    }

    /** The palette to draw with: null when the setting is off or no Omarchy wallpaper is set. */
    static OmarchyPalette active(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        if (!prefs.getBoolean(PREF_ENABLED, false)) return null;
        return fromWallpaper(context);
    }

    /**
     * Whether omalauncher's live wallpaper "Omarchy" is Android's wallpaper now. Android 14+
     * hides which live wallpaper is set from other apps (getWallpaperInfo() is null), so
     * then it is known by its colours: Omarchy reports three (accent, magenta, background)
     * that are not taken from a picture, as a still image's always are.
     */
    static boolean omarchyWallpaperSet(Context context, WallpaperColors colors) {
        WallpaperManager wm = WallpaperManager.getInstance(context);
        WallpaperInfo info = wm == null ? null : wm.getWallpaperInfo();
        if (info != null) {
            return info.getServiceName() != null && info.getServiceName().endsWith(WALLPAPER_SERVICE);
        }
        if (colors == null || Build.VERSION.SDK_INT < 31) return false;
        final int fromBitmap = 1 << 2;  // WallpaperColors.HINT_FROM_BITMAP, hidden
        return colors.getTertiaryColor() != null && (colors.getColorHints() & fromBitmap) == 0;
    }

    /** The theme's colours as the Omarchy wallpaper reports them; null with another wallpaper. */
    static OmarchyPalette fromWallpaper(Context context) {
        if (Build.VERSION.SDK_INT < 27) return null;
        WallpaperColors colors = WallpaperManager.getInstance(context)
                .getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
        if (colors == null || colors.getTertiaryColor() == null
                || !omarchyWallpaperSet(context, colors)) return null;
        int accent = colors.getPrimaryColor().toArgb();
        int background = colors.getTertiaryColor().toArgb() | 0xFF000000;
        boolean light = Build.VERSION.SDK_INT >= 31
                ? (colors.getColorHints() & WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
                : ColorUtils.calculateLuminance(background) > 0.5;
        Map<String, Integer> c = new HashMap<>();
        c.put("background", background);
        // text near white or near black, a touch of the accent in it as Omarchy's are
        c.put("foreground", ColorUtils.blendARGB(light ? 0xFF1C1C1C : 0xFFE8E8E8, accent, 0.08f));
        c.put("accent", accent | 0xFF000000);
        OmarchyPalette palette = new OmarchyPalette(c, light);
        return ColorUtils.calculateContrast(palette.text, palette.letter) >= 3 ? palette : null;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof OmarchyPalette)) return false;
        OmarchyPalette p = (OmarchyPalette) o;
        return light == p.light && background == p.background && accent == p.accent && text == p.text;
    }

    @Override
    public int hashCode() {
        return background * 31 + accent;
    }

    /** The keys of the Google theme in these colours: the same states, insets and corners. */
    Drawable keyBackground(float density) {
        StateListDrawable keys = new StateListDrawable();
        keys.addState(new int[] {android.R.attr.state_active}, key(accent, density));
        keys.addState(new int[] {android.R.attr.state_checkable, android.R.attr.state_checked},
                key(sticky, density));
        keys.addState(new int[] {android.R.attr.state_checkable, android.R.attr.state_pressed},
                key(pressed, density));
        keys.addState(new int[] {android.R.attr.state_checkable}, key(function, density));
        keys.addState(new int[] {android.R.attr.state_middle, android.R.attr.state_pressed},
                key(pressed, density));
        keys.addState(new int[] {android.R.attr.state_middle}, key(letter, density));
        keys.addState(new int[] {android.R.attr.state_single, android.R.attr.state_pressed},
                key(pressed, density));
        keys.addState(new int[] {android.R.attr.state_single}, key(function, density));
        keys.addState(new int[] {android.R.attr.state_empty, android.R.attr.state_pressed},
                key(pressed, density));
        keys.addState(new int[] {android.R.attr.state_empty}, new GradientDrawable());
        keys.addState(new int[] {android.R.attr.state_pressed}, key(pressed, density));
        keys.addState(new int[] {}, key(letter, density));
        return keys;
    }

    /** Enter in the theme's accent. */
    Drawable enterBackground(float density) {
        StateListDrawable keys = new StateListDrawable();
        keys.addState(new int[] {android.R.attr.state_pressed},
                key(ColorUtils.blendARGB(accent, text, 0.2f), density));
        keys.addState(new int[] {}, key(accent, density));
        return keys;
    }

    /** The key preview and the long-press panel: a raised letter key. */
    Drawable panel(float density) {
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(ColorUtils.blendARGB(letter, text, 0.08f));
        panel.setCornerRadius(10 * density);
        return panel;
    }

    int[] trail() {
        return new int[] {accent, ColorUtils.blendARGB(accent, text, 0.35f)};
    }

    private static Drawable key(int color, float density) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(6 * density);
        return new InsetDrawable(shape, Math.round(2 * density), Math.round(3 * density),
                Math.round(2 * density), Math.round(3 * density));
    }
}
