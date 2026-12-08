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
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import java.util.Locale;

/**
 * A picture of the keyboard in the appearance settings: drawn by the keyboard's own view
 * in the chosen theme, language and layout, so it looks as the real one does, but it takes
 * no touches. It follows the sliders on this screen while they are dragged.
 */
public class KeyboardPreviewPreference extends Preference
        implements SharedPreferences.OnSharedPreferenceChangeListener,
        SeekBarPreference.LiveListener {
    private static final String TAG = "PCKeyboard";

    private FrameLayout mFrame;
    private LatinKeyboardView mView;

    public KeyboardPreviewPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setPersistent(false);
        setSelectable(false);
        setLayoutResource(R.layout.preference_keyboard_preview);
    }

    @Override
    public void onAttached() {
        super.onAttached();
        SharedPreferences prefs = getSharedPreferences();
        if (prefs != null) prefs.registerOnSharedPreferenceChangeListener(this);
        SeekBarPreference.sLiveListener = this;
    }

    @Override
    public void onDetached() {
        SharedPreferences prefs = getSharedPreferences();
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
        if (SeekBarPreference.sLiveListener == this) SeekBarPreference.sLiveListener = null;
        super.onDetached();
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        // the row is the frame itself
        mFrame = holder.itemView instanceof FrameLayout ? (FrameLayout) holder.itemView
                : (FrameLayout) holder.findViewById(R.id.keyboard_preview);
        rebuild();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (key == null) return;
        LatinIME.sKeyboardSettings.sharedPreferenceChanged(prefs, key);
        if (LatinIME.PREF_HINT_MODE.equals(key)) {
            LatinIME.sKeyboardSettings.hintMode = Integer.parseInt(prefs.getString(key,
                    getContext().getString(R.string.default_hint_mode)));
        }
        rebuild();
    }

    @Override
    public void onLiveChange(String key, String val) {
        if (!LatinIME.sKeyboardSettings.setLive(key, val)) return;
        if ("pref_hint_raise".equals(key) && mView != null) {
            mView.invalidateAllKeys();
        } else {
            rebuild();
        }
    }

    private void rebuild() {
        if (mFrame == null) return;
        mFrame.removeAllViews();
        mView = null;
        Context context = getContext();
        try {
            SharedPreferences prefs = getSharedPreferences();
            OmarchyPalette palette = OmarchyPalette.active(context);
            int layout;
            if (palette != null) {
                layout = palette.light ? R.layout.input_google_light : R.layout.input_google_dark;
            } else {
                int id = Integer.parseInt(prefs.getString(KeyboardSwitcher.PREF_KEYBOARD_LAYOUT,
                        KeyboardSwitcher.DEFAULT_LAYOUT_ID));
                layout = KeyboardSwitcher.themeLayout(id, KeyboardSwitcher.isDark(context,
                        KeyboardSwitcher.variant(prefs, id)));
            }
            LatinKeyboardView view = (LatinKeyboardView) LayoutInflater.from(context)
                    .inflate(layout, mFrame, false);
            if (palette != null) view.applyPalette(palette);
            view.setPadding(0, 0, 0, 0);
            view.setPreviewEnabled(false);
            view.setPictureAtBottom(true);
            // a picture: no typing, no popups
            view.setOnTouchListener((v, e) -> true);

            GlobalKeyboardSettings settings = LatinIME.sKeyboardSettings;
            int mode = settings.keyboardMode;
            int xml = mode == 2 ? R.xml.kbd_full : mode == 1 ? R.xml.kbd_compact : R.xml.kbd_qwerty;
            int kbMode = mode == 0 && settings.showSettingsKey
                    ? KeyboardSwitcher.KEYBOARDMODE_NORMAL_WITH_SETTINGS_KEY
                    : KeyboardSwitcher.KEYBOARDMODE_NORMAL;
            LatinKeyboard keyboard = new LatinKeyboard(inLanguage(context, prefs), xml, kbMode,
                    settings.keyboardHeightPercent);
            view.setKeyboard(keyboard);
            ScaleBox box = new ScaleBox(context);
            box.addView(view);
            mFrame.addView(box, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            mView = view;
        } catch (RuntimeException e) {
            // no picture rather than no settings
            Log.w(TAG, "keyboard preview", e);
        }
    }

    /** The context in the keyboard's input language, as the keyboard's letters are read in it. */
    private static Context inLanguage(Context context, SharedPreferences prefs) {
        String lang = prefs.getString(LatinIME.PREF_INPUT_LANGUAGE, null);
        if (lang == null || lang.length() < 2) return context;
        Locale locale = lang.length() > 4
                ? new Locale(lang.substring(0, 2), lang.substring(3, 5)) : new Locale(lang);
        Configuration conf = new Configuration(context.getResources().getConfiguration());
        conf.setLocale(locale);
        return context.createConfigurationContext(conf);
    }

    /**
     * The keyboard is as wide as the screen, the settings card a little narrower: the
     * keyboard is drawn scaled down to fit it, whole.
     */
    private static final class ScaleBox extends FrameLayout {
        private float mScale = 1f;

        ScaleBox(Context context) {
            super(context);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int avail = MeasureSpec.getSize(widthSpec);
            if (getChildCount() == 0) {
                setMeasuredDimension(avail, 0);
                return;
            }
            android.view.View child = getChildAt(0);
            child.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int w = child.getMeasuredWidth();
            mScale = w > avail && w > 0 ? (float) avail / w : 1f;
            setMeasuredDimension(avail, Math.round(child.getMeasuredHeight() * mScale));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            if (getChildCount() == 0) return;
            android.view.View child = getChildAt(0);
            child.layout(0, 0, child.getMeasuredWidth(), child.getMeasuredHeight());
            child.setPivotX(0);
            child.setPivotY(0);
            child.setScaleX(mScale);
            child.setScaleY(mScale);
            child.setTranslationX(((r - l) - child.getMeasuredWidth() * mScale) / 2f);
        }
    }
}
