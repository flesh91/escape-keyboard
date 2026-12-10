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
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.util.Locale;

/**
 * A picture of the keyboard at the top of the appearance settings, staying in place while
 * the settings scroll under it: drawn by the keyboard's own view in the chosen theme,
 * language and layout, so it looks as the real one does, but it takes no touches. It
 * follows the sliders while they are dragged.
 */
final class KeyboardPreviewPanel extends FrameLayout
        implements SharedPreferences.OnSharedPreferenceChangeListener,
        SeekBarPreference.LiveListener {
    private static final String TAG = "PCKeyboard";
    /** The most of the screen height the picture takes, so the settings keep room. */
    private static final float MAX_HEIGHT = 0.3f;

    private final SharedPreferences mPrefs;
    private LatinKeyboardView mView;
    private final Path mClip = new Path();
    private final RectF mRect = new RectF();
    private final float[] mRadii = new float[8];

    KeyboardPreviewPanel(Context context) {
        super(context);
        mPrefs = PreferenceManager.getDefaultSharedPreferences(context);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mPrefs.registerOnSharedPreferenceChangeListener(this);
        SeekBarPreference.sLiveListener = this;
        rebuild();
    }

    @Override
    protected void onDetachedFromWindow() {
        mPrefs.unregisterOnSharedPreferenceChangeListener(this);
        if (SeekBarPreference.sLiveListener == this) SeekBarPreference.sLiveListener = null;
        super.onDetachedFromWindow();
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
        removeAllViews();
        mView = null;
        Context context = getContext();
        try {
            OmarchyPalette palette = OmarchyPalette.active(context);
            int layout;
            if (palette != null) {
                layout = palette.light ? R.layout.input_google_light : R.layout.input_google_dark;
            } else {
                int id = Integer.parseInt(mPrefs.getString(KeyboardSwitcher.PREF_KEYBOARD_LAYOUT,
                        KeyboardSwitcher.DEFAULT_LAYOUT_ID));
                layout = KeyboardSwitcher.themeLayout(id, KeyboardSwitcher.isDark(context,
                        KeyboardSwitcher.variant(mPrefs, id)));
            }
            LatinKeyboardView view = (LatinKeyboardView) LayoutInflater.from(context)
                    .inflate(layout, this, false);
            if (palette != null) view.applyPalette(palette);
            view.setPadding(0, 0, 0, 0);
            view.setPreviewEnabled(false);
            view.setPictureAtBottom(true);
            // the rounded top corners of the keyboard panel, as LatinIME sets them (portrait)
            view.setTopCornerRadius(topCornerRadius());
            // a picture: no typing, no popups
            view.setOnTouchListener((v, e) -> true);

            GlobalKeyboardSettings settings = LatinIME.sKeyboardSettings;
            fromSettings(context, settings);
            int mode = settings.keyboardMode;
            int xml = mode == 2 ? R.xml.kbd_full
                    : mode == 1 ? KeyboardSwitcher.compactLayout(context)
                    : KeyboardSwitcher.qwertyLayout();
            int kbMode = mode == 0 && settings.showSettingsKey
                    ? KeyboardSwitcher.KEYBOARDMODE_NORMAL_WITH_SETTINGS_KEY
                    : KeyboardSwitcher.KEYBOARDMODE_NORMAL;
            LatinKeyboard keyboard = new LatinKeyboard(inLanguage(context, mPrefs), xml, kbMode,
                    settings.keyboardHeightPercent);
            view.setKeyboard(keyboard);
            ScaleBox box = new ScaleBox(context);
            box.addView(view);
            addView(box, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            mView = view;
        } catch (RuntimeException e) {
            // no picture rather than no settings
            Log.w(TAG, "keyboard preview", e);
        }
    }

    /** The radius of the panel's top corners, in the keyboard's own pixels; 0 in landscape. */
    private float topCornerRadius() {
        if (getResources().getConfiguration().orientation != Configuration.ORIENTATION_PORTRAIT) {
            return 0;
        }
        return LatinIME.sKeyboardSettings.topCornerRadius * getResources().getDisplayMetrics().density;
    }

    /**
     * The picture cut as the keyboard panel is: its top corners rounded by the setting,
     * scaled as the picture is; the bottom ones square, as on a screen without round corners.
     */
    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (mView == null) {
            super.dispatchDraw(canvas);
            return;
        }
        float scale = mView.getScaleX();
        float left = mView.getTranslationX();
        mRect.set(left, 0, left + mView.getWidth() * scale, mView.getHeight() * scale);
        float top = topCornerRadius() * scale;
        mRadii[0] = mRadii[1] = mRadii[2] = mRadii[3] = top;
        mClip.reset();
        mClip.addRoundRect(mRect, mRadii, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(mClip);
        super.dispatchDraw(canvas);
        canvas.restore();
    }

    /**
     * The mode, height and extra row of this orientation as the settings now say: the
     * keyboard takes them in only when it next opens, the picture shows them at once.
     */
    private void fromSettings(Context context, GlobalKeyboardSettings settings) {
        boolean portrait = context.getResources().getConfiguration().orientation
                != Configuration.ORIENTATION_LANDSCAPE;
        android.content.res.Resources res = context.getResources();
        try {
            settings.keyboardMode = Integer.parseInt(mPrefs.getString(portrait
                    ? "pref_keyboard_mode_portrait" : "pref_keyboard_mode_landscape",
                    res.getString(portrait ? R.string.default_keyboard_mode_portrait
                            : R.string.default_keyboard_mode_landscape)));
            // read as the keyboard reads it (LatinIME.getHeight: whole percent, 15 to 75)
            settings.keyboardHeightPercent = LatinIME.getHeight(mPrefs, portrait
                    ? "settings_height_portrait" : "settings_height_landscape", res.getString(
                    portrait ? R.string.default_height_portrait : R.string.default_height_landscape));
        } catch (NumberFormatException e) {
            // keep what the keyboard set
        }
        settings.useExtension = portrait && mPrefs.getBoolean(LatinIME.PREF_EXTENSION_ROW_PORTRAIT,
                res.getBoolean(R.bool.default_extension_row_portrait));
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
     * The keyboard is as wide as the screen: drawn scaled down, whole, to the panel's width
     * and to at most MAX_HEIGHT of the screen, centred.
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
            View child = getChildAt(0);
            child.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
            float maxHeight = getResources().getDisplayMetrics().heightPixels * MAX_HEIGHT;
            mScale = 1f;
            if (w > avail && w > 0) mScale = (float) avail / w;
            if (h * mScale > maxHeight && h > 0) mScale = maxHeight / h;
            setMeasuredDimension(avail, Math.round(h * mScale));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            if (getChildCount() == 0) return;
            View child = getChildAt(0);
            child.layout(0, 0, child.getMeasuredWidth(), child.getMeasuredHeight());
            child.setPivotX(0);
            child.setPivotY(0);
            child.setScaleX(mScale);
            child.setScaleY(mScale);
            child.setTranslationX(((r - l) - child.getMeasuredWidth() * mScale) / 2f);
        }
    }
}
