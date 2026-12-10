/*
 * Copyright (C) 2008 The Android Open Source Project
 * Modifications Copyright (C) 2026 Yaroslav Bezzubets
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
import android.content.res.Resources;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.InflateException;

import java.lang.ref.SoftReference;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;

public class KeyboardSwitcher implements
        SharedPreferences.OnSharedPreferenceChangeListener {
    private static String TAG = "PCKeyboardKbSw";

    public static final int MODE_NONE = 0;
    public static final int MODE_TEXT = 1;
    public static final int MODE_SYMBOLS = 2;
    public static final int MODE_PHONE = 3;
    public static final int MODE_URL = 4;
    public static final int MODE_EMAIL = 5;
    public static final int MODE_IM = 6;
    public static final int MODE_WEB = 7;

    // Main keyboard layouts without the settings key
    public static final int KEYBOARDMODE_NORMAL = R.id.mode_normal;
    public static final int KEYBOARDMODE_URL = R.id.mode_url;
    public static final int KEYBOARDMODE_EMAIL = R.id.mode_email;
    public static final int KEYBOARDMODE_IM = R.id.mode_im;
    public static final int KEYBOARDMODE_WEB = R.id.mode_webentry;
    // Main keyboard layouts with the settings key
    public static final int KEYBOARDMODE_NORMAL_WITH_SETTINGS_KEY = R.id.mode_normal_with_settings_key;
    public static final int KEYBOARDMODE_URL_WITH_SETTINGS_KEY = R.id.mode_url_with_settings_key;
    public static final int KEYBOARDMODE_EMAIL_WITH_SETTINGS_KEY = R.id.mode_email_with_settings_key;
    public static final int KEYBOARDMODE_IM_WITH_SETTINGS_KEY = R.id.mode_im_with_settings_key;
    public static final int KEYBOARDMODE_WEB_WITH_SETTINGS_KEY = R.id.mode_webentry_with_settings_key;

    // Symbols keyboard layout without the settings key
    public static final int KEYBOARDMODE_SYMBOLS = R.id.mode_symbols;
    // Symbols keyboard layout with the settings key
    public static final int KEYBOARDMODE_SYMBOLS_WITH_SETTINGS_KEY = R.id.mode_symbols_with_settings_key;

    public static final String DEFAULT_LAYOUT_ID = "0";
    public static final String PREF_KEYBOARD_LAYOUT = "pref_keyboard_layout";
    // Light or dark for each theme that has both, under PREF_THEME_VARIANT + "_" + its id:
    // "auto" (as the system, the default), "light" or "dark". PREF_THEME_VARIANT itself only
    // marks the settings as moved over from the separate light and dark themes
    public static final String PREF_THEME_VARIANT = "pref_theme_variant";
    public static final String VARIANT_AUTO = "auto", VARIANT_LIGHT = "light", VARIANT_DARK = "dark";
    private static final int[] THEMES = new int[] {
        R.layout.input_ics,
        R.layout.input_gingerbread,
        R.layout.input_stone_bold,
        R.layout.input_ics, // 3: "Transparent" theme was removed, fall back to ICS
        R.layout.input_material_dark,
        R.layout.input_material_light,
        R.layout.input_ics, // 6: "ICS dark hints" theme was removed, fall back to ICS
        R.layout.input_material_black,
        R.layout.input_google_light, // THEME_GOOGLE_SYSTEM, resolved by night mode
        R.layout.input_google_light,
        R.layout.input_google_dark,
        R.layout.input_google_you_light, // THEME_GOOGLE_YOU, resolved by night mode
        R.layout.input_graphite,
        R.layout.input_ios_light, // THEME_IOS_SYSTEM, resolved by night mode
        R.layout.input_keycap, // THEME_KEYCAP_SYSTEM, resolved by night mode
        // 15-18: light layouts of the PAIRED_DARK_THEMES, resolved by night mode
        R.layout.input_mech,
        R.layout.input_keycap, // 16: theme dropped before release, fall back to Keycap
        R.layout.input_keycap, // 17: theme dropped before release, fall back to Keycap
        R.layout.input_retro,
        R.layout.input_photo, // 19: Real keycaps, light only (not paired, no night variant)
    };

    // Google keyboard style, light or dark following the system theme
    private static final int THEME_GOOGLE_SYSTEM = 8;
    // Same, with the Material You wallpaper colours on Android 12+
    private static final int THEME_GOOGLE_YOU = 11;
    // iPhone keyboard look, light or dark following the system theme
    private static final int THEME_IOS_SYSTEM = 13;
    // Mechanical keycaps, light or dark following the system theme
    private static final int THEME_KEYCAP_SYSTEM = 14;
    // Mechanical, Retro terminal: light or dark following the system
    // theme, each with all its colours in values/colors_P.xml. THEMES holds the light
    // layout from FIRST_PAIRED_THEME on, this the dark one in the same order
    private static final int FIRST_PAIRED_THEME = 15;
    // Google light and dark, Material dark and light: one theme each, light or dark by
    // PREF_THEME_VARIANT (the light and dark ids stay for settings kept from before)
    private static final int THEME_GOOGLE_LIGHT = 9, THEME_GOOGLE_DARK = 10;
    private static final int THEME_MATERIAL_DARK = 4, THEME_MATERIAL_LIGHT = 5;
    private static final int[] PAIRED_DARK_THEMES = new int[] {
        R.layout.input_mech_dark,
        R.layout.input_keycap_dark, // 16: dropped, the Keycap fallback's dark half
        R.layout.input_keycap_dark, // 17: dropped, the Keycap fallback's dark half
        R.layout.input_retro_dark,
    };

    // Tables which contains resource ids for each character theme color
    private static final int KBD_PHONE = R.xml.kbd_phone;
    private static final int KBD_PHONE_SYMBOLS = R.xml.kbd_phone_symbols;
    private static final int KBD_SYMBOLS = R.xml.kbd_symbols;
    private static final int KBD_SYMBOLS_SHIFT = R.xml.kbd_symbols_shift;
    private static final int KBD_QWERTY = R.xml.kbd_qwerty;
    private static final int KBD_FULL = R.xml.kbd_full;
    private static final int KBD_FULL_FN = R.xml.kbd_full_fn;
    private static final int KBD_COMPACT = R.xml.kbd_compact;
    // 11 columns (setting "pref_narrow_rows"): only for these languages, in portrait
    private static final java.util.Set<String> NARROW_LANGUAGES =
            new java.util.HashSet<>(java.util.Arrays.asList("uk", "ru"));

    /** The compact layout: with 11 columns when that is set and the language has it. */
    static int compactLayout(android.content.Context context) {
        GlobalKeyboardSettings s = LatinIME.sKeyboardSettings;
        boolean portrait = context.getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_PORTRAIT;
        java.util.Locale locale = s.inputLocale;
        // ru-rEN is English letters (passwords): it keeps its own layout
        boolean narrowLanguage = locale != null && NARROW_LANGUAGES.contains(locale.getLanguage())
                && !"EN".equals(locale.getCountry());
        return s.narrowRows && portrait && narrowLanguage ? R.xml.kbd_compact_narrow : KBD_COMPACT;
    }
    private static final int KBD_COMPACT_FN = R.xml.kbd_compact_fn;
    // English layouts of other kinds (Dvorak, Colemak, ...) live under these fake countries
    private static final java.util.Set<String> EN_VARIANTS = new java.util.HashSet<>(
            java.util.Arrays.asList("CX", "DV", "RU", "XM", "XN", "XW", "XY", "XZ"));

    /**
     * The 4-row layout: English on the 11-column grid of the Cyrillic layouts when that is set
     * ("pref_en_11_columns"), the language's own layout otherwise.
     */
    static int qwertyLayout() {
        GlobalKeyboardSettings s = LatinIME.sKeyboardSettings;
        java.util.Locale locale = s.inputLocale;
        boolean english = locale != null && "en".equals(locale.getLanguage())
                && !EN_VARIANTS.contains(locale.getCountry());
        return s.en11Columns && english ? R.xml.kbd_qwerty_en11 : KBD_QWERTY;
    }

    private LatinKeyboardView mInputView;
    private static final int[] ALPHABET_MODES = { KEYBOARDMODE_NORMAL,
            KEYBOARDMODE_URL, KEYBOARDMODE_EMAIL, KEYBOARDMODE_IM,
            KEYBOARDMODE_WEB, KEYBOARDMODE_NORMAL_WITH_SETTINGS_KEY,
            KEYBOARDMODE_URL_WITH_SETTINGS_KEY,
            KEYBOARDMODE_EMAIL_WITH_SETTINGS_KEY,
            KEYBOARDMODE_IM_WITH_SETTINGS_KEY,
            KEYBOARDMODE_WEB_WITH_SETTINGS_KEY };

    private LatinIME mInputMethodService;

    private KeyboardId mSymbolsId;
    private KeyboardId mSymbolsShiftedId;

    private KeyboardId mCurrentId;
    private final HashMap<KeyboardId, SoftReference<LatinKeyboard>> mKeyboards = new HashMap<KeyboardId, SoftReference<LatinKeyboard>>();

    private int mMode = MODE_NONE;
    /** One of the MODE_XXX values */
    private int mImeOptions;
    private boolean mIsSymbols;
    private int mFullMode;
    /**
     * mIsAutoCompletionActive indicates that auto completed word will be input
     * instead of what user actually typed.
     */
    private boolean mIsAutoCompletionActive;
    private boolean mHasVoice;
    private boolean mVoiceOnPrimary;
    private boolean mPreferSymbols;

    private static final int AUTO_MODE_SWITCH_STATE_ALPHA = 0;
    private static final int AUTO_MODE_SWITCH_STATE_SYMBOL_BEGIN = 1;
    private static final int AUTO_MODE_SWITCH_STATE_SYMBOL = 2;
    // The following states are used only on the distinct multi-touch panel
    // devices.
    private static final int AUTO_MODE_SWITCH_STATE_MOMENTARY = 3;
    private static final int AUTO_MODE_SWITCH_STATE_CHORDING = 4;
    private int mAutoModeSwitchState = AUTO_MODE_SWITCH_STATE_ALPHA;
    // The last switch to the letters came from the shifted symbols: a momentary
    // symbols key snaps back there, not to the first symbols page
    private boolean mLeftShiftedSymbols;

    private int mLastDisplayWidth;
    private LanguageSwitcher mLanguageSwitcher;

    private int mLayoutId;

    private static final KeyboardSwitcher sInstance = new KeyboardSwitcher();

    public static KeyboardSwitcher getInstance() {
        return sInstance;
    }

    private KeyboardSwitcher() {
        // Intentional empty constructor for singleton.
    }

    public static void init(LatinIME ims) {
        sInstance.mInputMethodService = ims;

        final SharedPreferences prefs = PreferenceManager
                .getDefaultSharedPreferences(ims);
        migrateThemePrefs(prefs);
        sInstance.mLayoutId = Integer.valueOf(prefs.getString(
                PREF_KEYBOARD_LAYOUT, DEFAULT_LAYOUT_ID));
        sInstance.mThemeVariant = variant(prefs, sInstance.mLayoutId);
        sInstance.mPalette = OmarchyPalette.active(ims);
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            // a new theme in omalauncher repaints its wallpaper, and so the keyboard at once
            android.app.WallpaperManager.getInstance(ims).addOnColorsChangedListener(
                    (colors, which) -> sInstance.onPaletteSourceChanged(),
                    new android.os.Handler(android.os.Looper.getMainLooper()));
        }

        prefs.registerOnSharedPreferenceChangeListener(sInstance);

        sInstance.mSymbolsId = sInstance.makeSymbolsId(false);
        sInstance.mSymbolsShiftedId = sInstance.makeSymbolsShiftedId(false);
    }

    /**
     * Sets the input locale, when there are multiple locales for input. If no
     * locale switching is required, then the locale should be set to null.
     *
     * @param locale
     *            the current input locale, or null for default locale with no
     *            locale button.
     */
    public void setLanguageSwitcher(LanguageSwitcher languageSwitcher) {
        mLanguageSwitcher = languageSwitcher;
        languageSwitcher.getInputLocale(); // for side effect
    }

    private KeyboardId makeSymbolsId(boolean hasVoice) {
        if (mFullMode == 1) {
            return new KeyboardId(KBD_COMPACT_FN, KEYBOARDMODE_SYMBOLS, true, hasVoice);
        } else if (mFullMode == 2) {
            return new KeyboardId(KBD_FULL_FN, KEYBOARDMODE_SYMBOLS, true, hasVoice);
        }
        return new KeyboardId(KBD_SYMBOLS,
                LatinIME.sKeyboardSettings.showSettingsKey ? KEYBOARDMODE_SYMBOLS_WITH_SETTINGS_KEY
                        : KEYBOARDMODE_SYMBOLS, false, hasVoice);
    }

    private KeyboardId makeSymbolsShiftedId(boolean hasVoice) {
        if (mFullMode > 0)
            return null;
        return new KeyboardId(KBD_SYMBOLS_SHIFT,
                LatinIME.sKeyboardSettings.showSettingsKey ? KEYBOARDMODE_SYMBOLS_WITH_SETTINGS_KEY
                        : KEYBOARDMODE_SYMBOLS, false, hasVoice);
    }

    public void makeKeyboards(boolean forceCreate) {
        mFullMode = LatinIME.sKeyboardSettings.keyboardMode;
        mSymbolsId = makeSymbolsId(mHasVoice && !mVoiceOnPrimary);
        mSymbolsShiftedId = makeSymbolsShiftedId(mHasVoice && !mVoiceOnPrimary);

        if (forceCreate)
            mKeyboards.clear();
        // Configuration change is coming after the keyboard gets recreated. So
        // don't rely on that.
        // If keyboards have already been made, check if we have a screen width
        // change and
        // create the keyboard layouts again at the correct orientation
        int displayWidth = mInputMethodService.getKeyboardWidth();
        if (displayWidth == mLastDisplayWidth)
            return;
        mLastDisplayWidth = displayWidth;
        if (!forceCreate)
            mKeyboards.clear();
    }

    /**
     * Represents the parameters necessary to construct a new LatinKeyboard,
     * which also serve as a unique identifier for each keyboard type.
     */
    private static class KeyboardId {
        // TODO: should have locale and portrait/landscape orientation?
        public final int mXml;
        public final int mKeyboardMode;
        /** A KEYBOARDMODE_XXX value */
        public final boolean mEnableShiftLock;
        public final boolean mHasVoice;
        public float mKeyboardHeightPercent;
        //*//Pulya Max. Size of keyboard is dynamic.
        //*// Used by Big pin keyboard option
        public final boolean mUsingExtension;

        private final int mHashCode;

        public KeyboardId(int xml, int mode, boolean enableShiftLock,
                boolean hasVoice) {
            this.mXml = xml;
            this.mKeyboardMode = mode;
            this.mEnableShiftLock = enableShiftLock;
            this.mHasVoice = hasVoice;
            this.mKeyboardHeightPercent = LatinIME.sKeyboardSettings.keyboardHeightPercent;
            this.mUsingExtension = LatinIME.sKeyboardSettings.useExtension;

            this.mHashCode = Arrays.hashCode(new Object[] { xml, mode,
                    enableShiftLock, hasVoice });
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof KeyboardId && equals((KeyboardId) other);
        }

        private boolean equals(KeyboardId other) {
            return other != null
                    && other.mXml == this.mXml
                    && other.mKeyboardMode == this.mKeyboardMode
                    && other.mUsingExtension == this.mUsingExtension
                    && other.mEnableShiftLock == this.mEnableShiftLock
                    && other.mHasVoice == this.mHasVoice;
        }

        @Override
        public int hashCode() {
            return mHashCode;
        }
    }

    public void setVoiceMode(boolean enableVoice, boolean voiceOnPrimary) {
        if (enableVoice != mHasVoice || voiceOnPrimary != mVoiceOnPrimary) {
            mKeyboards.clear();
        }
        mHasVoice = enableVoice;
        mVoiceOnPrimary = voiceOnPrimary;
        setKeyboardMode(mMode, mImeOptions, mHasVoice, mIsSymbols);
    }

    private boolean hasVoiceButton(boolean isSymbols) {
        return mHasVoice && (isSymbols != mVoiceOnPrimary);
    }

    public void setKeyboardMode(int mode, int imeOptions, boolean enableVoice) {
        mAutoModeSwitchState = AUTO_MODE_SWITCH_STATE_ALPHA;
        mPreferSymbols = mode == MODE_SYMBOLS;
        if (mode == MODE_SYMBOLS) {
            mode = MODE_TEXT;
        }
        try {
            setKeyboardMode(mode, imeOptions, enableVoice, mPreferSymbols);
        } catch (RuntimeException e) {
            Log.e(TAG, "Got exception: " + mode + "," + imeOptions + ","
                    + mPreferSymbols + " msg=" + e.getMessage());
        }
    }

    private void setKeyboardMode(int mode, int imeOptions, boolean enableVoice,
            boolean isSymbols) {
        if (mInputView == null)
            return;
        mMode = mode;
        mImeOptions = imeOptions;
        LatinIME.sKeyboardSettings.addressField = (mode == MODE_URL || mode == MODE_EMAIL);
        if (enableVoice != mHasVoice) {
            // TODO clean up this unnecessary recursive call.
            setVoiceMode(enableVoice, mVoiceOnPrimary);
        }
        mIsSymbols = isSymbols;

        mInputView.setPreviewEnabled(mInputMethodService.getPopupOn());

        KeyboardId id = getKeyboardId(mode, imeOptions, isSymbols);
        LatinKeyboard keyboard = null;
        keyboard = getKeyboard(id);

        if (mode == MODE_PHONE)mInputView.setPhoneKeyboard(keyboard);

        mCurrentId = id;
        mInputView.setKeyboard(keyboard);
        keyboard.setShiftState(Keyboard.SHIFT_OFF);// ПРОБЛЕМА ЗДЕСЬ
        keyboard.setImeOptions(mInputMethodService.getResources(), mMode,
                imeOptions);
        keyboard.updateSymbolIcons(mIsAutoCompletionActive);
    }

    private LatinKeyboard getKeyboard(KeyboardId id) {
        SoftReference<LatinKeyboard> ref = mKeyboards.get(id);
        LatinKeyboard keyboard = (ref == null) ? null : ref.get();
        if (keyboard == null) {
            Resources orig = mInputMethodService.getResources();
            Configuration conf = orig.getConfiguration();
            Locale saveLocale = conf.locale;
            conf.locale = LatinIME.sKeyboardSettings.inputLocale;
            orig.updateConfiguration(conf, null);
            keyboard = new LatinKeyboard(mInputMethodService, id.mXml,
                    id.mKeyboardMode, id.mKeyboardHeightPercent);
            keyboard.setVoiceMode(hasVoiceButton(id.mXml == R.xml.kbd_symbols), mHasVoice);
            keyboard.setLanguageSwitcher(mLanguageSwitcher, mIsAutoCompletionActive);
//            if (isFullMode()) {
//                keyboard.setExtension(new LatinKeyboard(mInputMethodService,
//                        R.xml.kbd_extension_full, 0, id.mRowHeightPercent));
//            } else if (isAlphabetMode()) { // TODO: not in full keyboard mode? Per-mode extension kbd?
//                keyboard.setExtension(new LatinKeyboard(mInputMethodService,
//                        R.xml.kbd_extension, 0, id.mRowHeightPercent));
//            }

            if (id.mEnableShiftLock) {
                keyboard.enableShiftLock();
            }
            mKeyboards.put(id, new SoftReference<LatinKeyboard>(keyboard));

            conf.locale = saveLocale;
            orig.updateConfiguration(conf, null);
        }
        return keyboard;
    }

    public boolean isFullMode() {
        return mFullMode > 0;
    }

    private KeyboardId getKeyboardId(int mode, int imeOptions, boolean isSymbols) {
        boolean hasVoice = hasVoiceButton(isSymbols);
        if (mFullMode > 0) {
            switch (mode) {
            case MODE_TEXT:
            case MODE_URL:
            case MODE_EMAIL:
            case MODE_IM:
            case MODE_WEB:
                return new KeyboardId(mFullMode == 1 ? compactLayout(mInputMethodService) : KBD_FULL,
                        KEYBOARDMODE_NORMAL, true, hasVoice);
            }
        }
        // TODO: generalize for any KeyboardId
        int keyboardRowsResId = qwertyLayout();
        if (isSymbols) {
            if (mode == MODE_PHONE) {
                return new KeyboardId(KBD_PHONE_SYMBOLS, 0, false, hasVoice);
            } else {
                return new KeyboardId(
                        KBD_SYMBOLS,
                        LatinIME.sKeyboardSettings.showSettingsKey ? KEYBOARDMODE_SYMBOLS_WITH_SETTINGS_KEY
                                : KEYBOARDMODE_SYMBOLS, false, hasVoice);
            }
        }
        switch (mode) {
        case MODE_NONE:
            /* fall through */
        case MODE_TEXT:
            return new KeyboardId(keyboardRowsResId,
                    LatinIME.sKeyboardSettings.showSettingsKey ? KEYBOARDMODE_NORMAL_WITH_SETTINGS_KEY
                            : KEYBOARDMODE_NORMAL, true, hasVoice);
        case MODE_SYMBOLS:
            return new KeyboardId(KBD_SYMBOLS,
                    LatinIME.sKeyboardSettings.showSettingsKey ? KEYBOARDMODE_SYMBOLS_WITH_SETTINGS_KEY
                            : KEYBOARDMODE_SYMBOLS, false, hasVoice);
        case MODE_PHONE:
            return new KeyboardId(KBD_PHONE, 0, false, hasVoice);
        case MODE_URL:
            return new KeyboardId(keyboardRowsResId,
                    LatinIME.sKeyboardSettings.showSettingsKey ? KEYBOARDMODE_URL_WITH_SETTINGS_KEY
                            : KEYBOARDMODE_URL, true, hasVoice);
        case MODE_EMAIL:
            return new KeyboardId(keyboardRowsResId,
                    LatinIME.sKeyboardSettings.showSettingsKey ? KEYBOARDMODE_EMAIL_WITH_SETTINGS_KEY
                            : KEYBOARDMODE_EMAIL, true, hasVoice);
        case MODE_IM:
            return new KeyboardId(keyboardRowsResId,
                    LatinIME.sKeyboardSettings.showSettingsKey ? KEYBOARDMODE_IM_WITH_SETTINGS_KEY
                            : KEYBOARDMODE_IM, true, hasVoice);
        case MODE_WEB:
            return new KeyboardId(keyboardRowsResId,
                    LatinIME.sKeyboardSettings.showSettingsKey ? KEYBOARDMODE_WEB_WITH_SETTINGS_KEY
                            : KEYBOARDMODE_WEB, true, hasVoice);
        }
        return null;
    }

    public int getKeyboardMode() {
        return mMode;
    }

    public boolean isAlphabetMode() {
        if (mCurrentId == null) {
            return false;
        }
        int currentMode = mCurrentId.mKeyboardMode;
        if (mFullMode > 0 && currentMode == KEYBOARDMODE_NORMAL)
            return true;
        for (Integer mode : ALPHABET_MODES) {
            if (currentMode == mode) {
                return true;
            }
        }
        return false;
    }

    public void setShiftState(int shiftState) {
        if (mInputView != null) {
            mInputView.setShiftState(shiftState);
        }
    }

    public void setFn(boolean useFn) {
        if (mInputView == null) return;
        int oldShiftState = mInputView.getShiftState();
        if (useFn) {
            LatinKeyboard kbd = getKeyboard(mSymbolsId);
            kbd.enableShiftLock();
            mCurrentId = mSymbolsId;
            mInputView.setKeyboard(kbd);
            mInputView.setShiftState(oldShiftState);
        } else {
            // Return to default keyboard state
            setKeyboardMode(mMode, mImeOptions, mHasVoice, false);
            mInputView.setShiftState(oldShiftState);
        }
    }

    public void setCtrlIndicator(boolean active) {
        if (mInputView == null) return;
        mInputView.setCtrlIndicator(active);
    }

    public void setAltIndicator(boolean active) {
        if (mInputView == null) return;
        mInputView.setAltIndicator(active);
    }
    
    public void setMetaIndicator(boolean active) {
        if (mInputView == null) return;
        mInputView.setMetaIndicator(active);
    }
    
    public void toggleShift() {
        //Log.i(TAG, "toggleShift isAlphabetMode=" + isAlphabetMode() + " mSettings.fullMode=" + mSettings.fullMode);
        if (isAlphabetMode())
            return;
        if (mFullMode > 0) {
            boolean shifted = mInputView.isShiftAll();
            mInputView.setShiftState(shifted ? Keyboard.SHIFT_OFF : Keyboard.SHIFT_ON);
            return;
        }
        if (mCurrentId.equals(mSymbolsId)
                || !mCurrentId.equals(mSymbolsShiftedId)) {
            LatinKeyboard symbolsShiftedKeyboard = getKeyboard(mSymbolsShiftedId);
            mCurrentId = mSymbolsShiftedId;
            mInputView.setKeyboard(symbolsShiftedKeyboard);
            // Symbol shifted keyboard has a ALT_SYM key that has a caps lock style indicator.
            // To enable the indicator, we need to set the shift state appropriately.
            symbolsShiftedKeyboard.enableShiftLock();
            symbolsShiftedKeyboard.setShiftState(Keyboard.SHIFT_LOCKED);
            symbolsShiftedKeyboard.setImeOptions(mInputMethodService
                    .getResources(), mMode, mImeOptions);
        } else {
            LatinKeyboard symbolsKeyboard = getKeyboard(mSymbolsId);
            mCurrentId = mSymbolsId;
            mInputView.setKeyboard(symbolsKeyboard);
            symbolsKeyboard.enableShiftLock();
            symbolsKeyboard.setShiftState(Keyboard.SHIFT_OFF);
            symbolsKeyboard.setImeOptions(mInputMethodService.getResources(),
                    mMode, mImeOptions);
        }
    }

    public void onCancelInput() {
        // Snap back to the previous keyboard mode if the user cancels sliding
        // input.
        if (mAutoModeSwitchState == AUTO_MODE_SWITCH_STATE_MOMENTARY
                && getPointerCount() == 1)
            mInputMethodService.changeKeyboardMode();
    }

    public void toggleSymbols() {
        boolean backToShiftedSymbols = LatinIME.sKeyboardSettings.momentarySymbols
                && !mIsSymbols && mLeftShiftedSymbols
                && (mAutoModeSwitchState == AUTO_MODE_SWITCH_STATE_MOMENTARY
                        || mAutoModeSwitchState == AUTO_MODE_SWITCH_STATE_CHORDING);
        mLeftShiftedSymbols = mIsSymbols && mSymbolsShiftedId != null
                && mSymbolsShiftedId.equals(mCurrentId);
        setKeyboardMode(mMode, mImeOptions, mHasVoice, !mIsSymbols);
        if (backToShiftedSymbols) toggleShift();
        if (mIsSymbols && !mPreferSymbols) {
            mAutoModeSwitchState = AUTO_MODE_SWITCH_STATE_SYMBOL_BEGIN;
        } else {
            mAutoModeSwitchState = AUTO_MODE_SWITCH_STATE_ALPHA;
        }
    }

    public boolean hasDistinctMultitouch() {
        return mInputView != null && mInputView.hasDistinctMultitouch();
    }

    public void setAutoModeSwitchStateMomentary() {
        mAutoModeSwitchState = AUTO_MODE_SWITCH_STATE_MOMENTARY;
    }

    public boolean isInMomentaryAutoModeSwitchState() {
        return mAutoModeSwitchState == AUTO_MODE_SWITCH_STATE_MOMENTARY;
    }

    public boolean isInChordingAutoModeSwitchState() {
        return mAutoModeSwitchState == AUTO_MODE_SWITCH_STATE_CHORDING;
    }

    public boolean isVibrateAndSoundFeedbackRequired() {
        return mInputView != null && !mInputView.isInSlidingKeyInput();
    }

    private int getPointerCount() {
        return mInputView == null ? 0 : mInputView.getPointerCount();
    }

    /**
     * Updates state machine to figure out when to automatically snap back to
     * the previous mode.
     */
    public void onKey(int key) {
        // Switch back to alpha mode if user types one or more non-space/enter
        // characters
        // followed by a space/enter
        switch (mAutoModeSwitchState) {
        case AUTO_MODE_SWITCH_STATE_MOMENTARY:
            // Only distinct multi touch devices can be in this state.
            // On non-distinct multi touch devices, mode change key is handled
            // by {@link onKey},
            // not by {@link onPress} and {@link onRelease}. So, on such
            // devices,
            // {@link mAutoModeSwitchState} starts from {@link
            // AUTO_MODE_SWITCH_STATE_SYMBOL_BEGIN},
            // or {@link AUTO_MODE_SWITCH_STATE_ALPHA}, not from
            // {@link AUTO_MODE_SWITCH_STATE_MOMENTARY}.
            if (key == LatinKeyboard.KEYCODE_MODE_CHANGE) {
                // Detected only the mode change key has been pressed, and then
                // released.
                if (mIsSymbols && !mPreferSymbols) {
                    mAutoModeSwitchState = AUTO_MODE_SWITCH_STATE_SYMBOL_BEGIN;
                } else {
                    mAutoModeSwitchState = AUTO_MODE_SWITCH_STATE_ALPHA;
                }
            } else if (getPointerCount() == 1) {
                // Snap back to the previous keyboard mode if the user pressed
                // the mode change key
                // and slid to other key, then released the finger.
                // If the user cancels the sliding input, snapping back to the
                // previous keyboard
                // mode is handled by {@link #onCancelInput}.
                mInputMethodService.changeKeyboardMode();
            } else {
                // Chording input is being started. The keyboard mode will be
                // snapped back to the
                // previous mode in {@link onReleaseSymbol} when the mode change
                // key is released.
                mAutoModeSwitchState = AUTO_MODE_SWITCH_STATE_CHORDING;
            }
            break;
        case AUTO_MODE_SWITCH_STATE_SYMBOL_BEGIN:
            if (key != LatinIME.ASCII_SPACE && key != LatinIME.ASCII_ENTER
                    && key >= 0) {
                mAutoModeSwitchState = AUTO_MODE_SWITCH_STATE_SYMBOL;
            }
            break;
        case AUTO_MODE_SWITCH_STATE_SYMBOL:
            // Snap back to alpha keyboard mode if user types one or more
            // non-space/enter
            // characters followed by a space/enter.
            if (key == LatinIME.ASCII_ENTER || key == LatinIME.ASCII_SPACE) {
                mInputMethodService.changeKeyboardMode();
            }
            break;
        }
    }

    public LatinKeyboardView getInputView() {
        return mInputView;
    }

    private String mThemeVariant = VARIANT_AUTO;
    // An Omarchy theme's colours over the chosen theme (OmarchyPalette), null for none
    private OmarchyPalette mPalette;

    private int resolveTheme(int layoutId) {
        // In an Omarchy palette: the Google theme's keys, light or dark as the palette is
        if (mPalette != null) {
            return mPalette.light ? R.layout.input_google_light : R.layout.input_google_dark;
        }
        return themeLayout(layoutId, isDark(mInputMethodService, mThemeVariant));
    }

    static String variantKey(int id) {
        return PREF_THEME_VARIANT + "_" + id;
    }

    /** The light or dark choice of a theme: "auto", "light" or "dark". */
    static String variant(SharedPreferences prefs, int id) {
        return prefs.getString(variantKey(id), VARIANT_AUTO);
    }

    /** Light or dark: as chosen, or as the system with "auto". */
    static boolean isDark(Context context, String variant) {
        if (VARIANT_DARK.equals(variant)) return true;
        if (VARIANT_LIGHT.equals(variant)) return false;
        return (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Whether the theme comes in a light and a dark variant. */
    static boolean hasLightAndDark(int id) {
        int paired = id - FIRST_PAIRED_THEME;
        return id == THEME_GOOGLE_SYSTEM || id == THEME_GOOGLE_LIGHT || id == THEME_GOOGLE_DARK
                || id == THEME_GOOGLE_YOU || id == THEME_IOS_SYSTEM || id == THEME_KEYCAP_SYSTEM
                || id == THEME_MATERIAL_DARK || id == THEME_MATERIAL_LIGHT
                || (paired >= 0 && paired < PAIRED_DARK_THEMES.length);
    }

    /** The layout of a theme, its light or dark variant where it has both. */
    static int themeLayout(int id, boolean dark) {
        if (id < 0 || id >= THEMES.length) id = Integer.parseInt(DEFAULT_LAYOUT_ID);
        switch (id) {
        case THEME_GOOGLE_SYSTEM:
        case THEME_GOOGLE_LIGHT:
        case THEME_GOOGLE_DARK:
            return dark ? R.layout.input_google_dark : R.layout.input_google_light;
        case THEME_GOOGLE_YOU:
            return dark ? R.layout.input_google_you_dark : R.layout.input_google_you_light;
        case THEME_IOS_SYSTEM:
            return dark ? R.layout.input_ios_dark : R.layout.input_ios_light;
        case THEME_KEYCAP_SYSTEM:
            return dark ? R.layout.input_keycap_dark : R.layout.input_keycap;
        case THEME_MATERIAL_DARK:
        case THEME_MATERIAL_LIGHT:
            return dark ? R.layout.input_material_dark : R.layout.input_material_light;
        }
        int paired = id - FIRST_PAIRED_THEME;
        if (paired >= 0 && paired < PAIRED_DARK_THEMES.length && dark) {
            return PAIRED_DARK_THEMES[paired];
        }
        return THEMES[id];
    }

    /**
     * Once, from the settings kept before light and dark became a choice of their own:
     * Google light/dark and Material dark/light become one theme each with that variant
     * fixed; the themes that followed the system keep following it.
     */
    static void migrateThemePrefs(SharedPreferences prefs) {
        if (prefs.contains(PREF_THEME_VARIANT)) return;
        String id = prefs.getString(PREF_KEYBOARD_LAYOUT, DEFAULT_LAYOUT_ID);
        String variant = VARIANT_AUTO;
        if (String.valueOf(THEME_GOOGLE_LIGHT).equals(id)) {
            id = String.valueOf(THEME_GOOGLE_SYSTEM);
            variant = VARIANT_LIGHT;
        } else if (String.valueOf(THEME_GOOGLE_DARK).equals(id)) {
            id = String.valueOf(THEME_GOOGLE_SYSTEM);
            variant = VARIANT_DARK;
        } else if (String.valueOf(THEME_MATERIAL_DARK).equals(id)) {
            id = String.valueOf(THEME_MATERIAL_LIGHT);
            variant = VARIANT_DARK;
        } else if (String.valueOf(THEME_MATERIAL_LIGHT).equals(id)) {
            variant = VARIANT_LIGHT;
        }
        SharedPreferences.Editor edit = prefs.edit().putString(PREF_THEME_VARIANT, VARIANT_AUTO);
        if (!VARIANT_AUTO.equals(variant)) edit.putString(variantKey(Integer.parseInt(id)), variant);
        if (prefs.contains(PREF_KEYBOARD_LAYOUT)) edit.putString(PREF_KEYBOARD_LAYOUT, id);
        edit.apply();
    }

    /** The setting or the Omarchy wallpaper's colours changed: repaints when that changes anything. */
    private void onPaletteSourceChanged() {
        OmarchyPalette palette = OmarchyPalette.active(mInputMethodService);
        // The wallpaper reports its colours again when it shows again: nothing to redraw
        if (palette == null ? mPalette == null : palette.equals(mPalette)) return;
        // Rebuilt while up, the keyboard can be taken down by the app; it waits until hidden
        if (mInputMethodService.isInputViewShown()) {
            mPalettePending = true;
            return;
        }
        mPalette = palette;
        changeLatinKeyboardView(mLayoutId, true);
    }

    private boolean mPalettePending;

    /** The keyboard went down: a palette that came while it was up is drawn now. */
    void applyPendingPalette() {
        if (!mPalettePending) return;
        mPalettePending = false;
        onPaletteSourceChanged();
    }

    /** The Omarchy palette the keyboard is drawn in, null for the theme's own colours. */
    OmarchyPalette getPalette() {
        return mPalette;
    }

    /** Layout resource of the theme in use, with "follow system" resolved. */
    int getThemeLayout() {
        return resolveTheme(THEMES.length <= mLayoutId ? Integer.valueOf(DEFAULT_LAYOUT_ID) : mLayoutId);
    }

    public void recreateInputView() {
        changeLatinKeyboardView(mLayoutId, true);
    }

    private void changeLatinKeyboardView(int newLayout, boolean forceReset) {
        if (mLayoutId != newLayout || mInputView == null || forceReset) {
            if (mInputView != null) {
                mInputView.closing();
            }
            if (THEMES.length <= newLayout) {
                newLayout = Integer.valueOf(DEFAULT_LAYOUT_ID);
            }

            LatinIMEUtil.GCUtils.getInstance().reset();
            boolean tryGC = true;
            for (int i = 0; i < LatinIMEUtil.GCUtils.GC_TRY_LOOP_MAX && tryGC; ++i) {
                try {
                    mInputView = (LatinKeyboardView) mInputMethodService
                            .getLayoutInflater().inflate(resolveTheme(newLayout),
                                    null);
                    tryGC = false;
                } catch (OutOfMemoryError e) {
                    tryGC = LatinIMEUtil.GCUtils.getInstance().tryGCOrWait(
                            mLayoutId + "," + newLayout, e);
                } catch (InflateException e) {
                    tryGC = LatinIMEUtil.GCUtils.getInstance().tryGCOrWait(
                            mLayoutId + "," + newLayout, e);
                }
            }
            mInputView.setExtensionLayoutResId(resolveTheme(newLayout));
            if (mPalette != null) mInputView.applyPalette(mPalette);
            mInputView.setOnKeyboardActionListener(mInputMethodService);
            mInputView.setGestureListener(mInputMethodService);
            mInputView.setPadding(0, 0, 0, 0);
            mLayoutId = newLayout;
        }
        mInputMethodService.mHandler.post(new Runnable() {
            public void run() {
                if (mInputView != null) {
                    //*//Edited by Pulya Max to fix candidates
                    //mInputMethodService.setInputView(mInputMethodService.mCandidateViewAndKeyboardView);
                    mInputMethodService.onKeyboardViewRecreated(mInputView);
                }
                mInputMethodService.updateInputViewShown();
            }
        });
    }

    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences,
            String key) {
        if (PREF_KEYBOARD_LAYOUT.equals(key)) {
            int id = Integer.valueOf(sharedPreferences.getString(key, DEFAULT_LAYOUT_ID));
            mThemeVariant = variant(sharedPreferences, id);
            changeLatinKeyboardView(id, true);
        } else if (variantKey(mLayoutId).equals(key)) {
            mThemeVariant = variant(sharedPreferences, mLayoutId);
            changeLatinKeyboardView(mLayoutId, true);
        } else if (OmarchyPalette.PREF_ENABLED.equals(key)) {
            onPaletteSourceChanged();
        }
    }

    public void onAutoCompletionStateChanged(boolean isAutoCompletion) {
        if (isAutoCompletion != mIsAutoCompletionActive) {
            LatinKeyboardView keyboardView = getInputView();
            mIsAutoCompletionActive = isAutoCompletion;
            keyboardView.invalidateKey(((LatinKeyboard) keyboardView
                    .getKeyboard())
                    .onAutoCompletionStateChanged(isAutoCompletion));
        }
    }

}
