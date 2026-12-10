/*
 * Modifications Copyright (C) 2026 Yaroslav Bezzubets
 * Licensed under the Apache License, Version 2.0
 */

package org.pocketworkstation.pckeyboard;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import android.content.SharedPreferences;
import android.content.res.Resources;
import android.util.Log;

/**
 * Global current settings for the keyboard.
 * 
 * <p>
 * Yes, globals are evil. But the persisted shared preferences are global data
 * by definition, and trying to hide this by propagating the current manually
 * just adds a lot of complication. This is especially annoying due to Views
 * getting constructed in a way that doesn't support adding additional
 * constructor arguments, requiring post-construction method calls, which is
 * error-prone and fragile.
 * 
 * <p>
 * The comments below indicate which class is responsible for updating the
 * value, and for recreating keyboards or views as necessary. Other classes
 * MUST treat the fields as read-only values, and MUST NOT attempt to save
 * these values or results derived from them across re-initializations.

 * 
 * @author klaus.weidner@gmail.com
 */
public final class GlobalKeyboardSettings {
    protected static final String TAG = "HK/Globals";

    /* Simple prefs updated by this class */
    //
    // Read by Keyboard
    public int popupKeyboardFlags = 0x1;
    public float topRowScale = 1.0f;
    //
    // Read by LatinKeyboardView
    public boolean showTouchPos = false;
    // Key left of the space bar: "tab", "emoji" or "voice"
    public String spaceLeftKey = "tab";
    // Gear key on the keyboard; when off, the emoji key takes its place
    public boolean showSettingsKey = true;
    // What the gear key does: "settings", or another key in its place ("emoji" also drops the
    // gear from the 4-row layout); Settings then stay in its long-press popup
    public String settingsKeyMode = "settings";
    //
    // Read by LatinIME
    public String suggestedPunctuation = "!?,.";
    public int keyboardModePortrait = 0;
    public int keyboardModeLandscape = 2;
    public boolean compactModeEnabled = true;  // always on
    public int ctrlAOverride = 2;
    public int chordingCtrlKey = 0;
    public int chordingAltKey = 0;
    public int chordingMetaKey = 0;
    public float keyClickVolume = 0.0f;
    public int keyClickMethod = 0;
    public boolean capsLock = true;
    public boolean shiftLockModifiers = false;
    // A tap on Shift while text is selected changes its case: UPPER, lower, Capitalised
    public boolean shiftChangesCase = false;
    // Two spaces after a word type ". " (only while auto-correction or quick fixes are on)
    public boolean doubleSpacePeriod = true;
    // A word picked from the suggestion strip is followed by a space
    public boolean spaceAfterSuggestion = true;
    // Web addresses, emails and paths are left as typed: their . / : @ _ don't end the word
    public boolean keepAddresses = false;
    // ?123 switches as soon as it's pressed: slide to a symbol and let go to type it and
    // come back to the letters (also read by KeyboardSwitcher and LatinKeyboardBaseView)
    public boolean momentarySymbols = false;
    // Words typed by tracing them over the letters (gesture typing), and its trail
    // (also read by LatinKeyboardBaseView)
    public boolean gestureTyping = false;
    public boolean gestureTrail = true;
    // The emoji panel closes after an emoji is picked, back to the keys it covered
    public boolean emojiCloseAfterPick = false;
    // Text copied in the last minute is offered once as the first item of the suggestion strip
    public boolean clipboardOffer = false;
    // Where the mic key sends voice input: "auto", "ime:<id>[:<subtype hash>]" or
    // "recognizer:<component>" (see VoiceEngines)
    public String voiceEngine = VoiceEngines.AUTO;
    //
    // Read by Suggest
    // How different a dictionary word may be from the typed one to replace it:
    // "modest", "normal" or "aggressive"
    public String autoCorrectStrength = "normal";
    //
    // Read by LatinKeyboardBaseView
    public float labelScalePref = 1.0f;
    public float keyGap = 100;  // % of the theme's gaps between its tile keys
    public float hintRaise = 0;  // dp the hint labels are drawn higher (less: lower)
    // Rounding of the keyboard's top corners in dp, 0 = square
    public float topCornerRadius = 20f;
    // Space bar swipe: "language" switches it, "cursor" moves the cursor
    public boolean spaceSwipeCursor = false;
    // Sliding left from Backspace selects text to delete: "off", "chars" or "words"
    public String deleteSwipe = "off";
    // Long-press on "." offers .com, .ua... in URI and email fields
    public boolean domainPopup = false;
    // Long-press on space offers ZWNJ in the Persian layouts (popup_zwnj in their XML)
    public boolean spaceZwnj = false;
    // One-handed mode (portrait): "off", "left" or "right", keys taking oneHandWidth % of the width
    public String oneHandMode = "off";
    public float oneHandWidth = 80f;
    // One-handed mode in landscape too
    public boolean oneHandLandscape = false;
    public boolean landscapeUnderCutout = false;
    // The one-hand key in the comma and settings key popups
    public boolean oneHandPopupKey = false;
    // Row of custom keys and text macros above the keys
    public boolean macroRow = false;
    public String macroKeys = "";
    //
    // Read by CandidateView
    public float candidateScalePref = 1.0f;
    //
    // Read by PointerTracker
    public int sendSlideKeys = 0;
    
    /* Updated by LatinIME */
    //
    // Read by KeyboardSwitcher
    public int keyboardMode = 0;
    public boolean useExtension = false;
    // The extension row's keys: "symbols" (the layout's own) or "navigation" (kbd_row_nav)
    public String extensionRowKeys = "symbols";
    // The arrow keys in the bottom row; off gives their room to the space bar
    public boolean bottomRowArrows = true;
    // 11 columns in portrait for the languages whose letters make three rows of 11 (uk, ru)
    public boolean narrowRows = false;
    public boolean en11Columns = false;
    public float bottomLiftMm = 0f; // empty space under the keys (a case's edge, the Recents swipe)
    //
    // Read by LatinKeyboardView and KeyboardSwitcher
    public float keyboardHeightPercent = 40.0f; // percent of screen height
    //
    // Read by LatinKeyboardBaseView
    public int hintMode = 0;
    public int renderMode = 1;
    //
    // Read by PointerTracker
    public int longpressTimeout = 400;
    //
    // Read by LatinIMESettings
    // These are cached values for informational display, don't use for other purposes
    public String editorPackageName; 
    public String editorFieldName; 
    public int editorFieldId; 
    public int editorInputType;

    /* Updated by KeyboardSwitcher */
    //
    // Used by LatinKeyboardBaseView and LatinIME
    // The field takes a web address or an email (its keyboard mode is URL or EMAIL)
    public boolean addressField = false;

    /* Updated by LanguageSwitcher */
    //
    // Used by Keyboard and KeyboardSwitcher
    public Locale inputLocale = Locale.getDefault();

    // Auto pref implementation follows
    private Map<String, BooleanPref> mBoolPrefs = new HashMap<String, BooleanPref>();
    private Map<String, StringPref> mStringPrefs = new HashMap<String, StringPref>();
    static final String PREF_GESTURE_TYPING = "pref_gesture_typing";

    public static final int FLAG_PREF_NONE = 0;
    public static final int FLAG_PREF_NEED_RELOAD = 0x1;
    public static final int FLAG_PREF_NEW_PUNC_LIST = 0x2;
    public static final int FLAG_PREF_RECREATE_INPUT_VIEW = 0x4;
    public static final int FLAG_PREF_RESET_KEYBOARDS = 0x8;
    public static final int FLAG_PREF_RESET_MODE_OVERRIDE = 0x10;
    private int mCurrentFlags = 0;
    
    private interface BooleanPref {
        void set(boolean val);
        boolean getDefault();
        int getFlags();
    }

    private interface StringPref {
        void set(String val);
        String getDefault();
        int getFlags();
    }

    public void initPrefs(SharedPreferences prefs, Resources resources) {
        final Resources res = resources;

        addStringPref("pref_keyboard_mode_portrait", new StringPref() {
            public void set(String val) { keyboardModePortrait = Integer.valueOf(val); }
            public String getDefault() { return res.getString(R.string.default_keyboard_mode_portrait); }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS | FLAG_PREF_RESET_MODE_OVERRIDE; }
        });

        addStringPref("pref_keyboard_mode_landscape", new StringPref() {
            public void set(String val) { keyboardModeLandscape = Integer.valueOf(val); }
            public String getDefault() { return res.getString(R.string.default_keyboard_mode_landscape); }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS | FLAG_PREF_RESET_MODE_OVERRIDE; }
        });

        addStringPref("pref_slide_keys_int", new StringPref() {
            public void set(String val) { sendSlideKeys = Integer.valueOf(val); }
            public String getDefault() { return "0"; }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addStringPref(LatinIMESettings.PREF_SETTINGS_KEY, new StringPref() {
            public void set(String val) {
                // One choice for both spare keys: the Tab key left of the space bar (Compact) and
                // the gear (the other layouts)
                settingsKeyMode = val;
                spaceLeftKey = "settings".equals(val) ? "tab" : val;
            }
            public String getDefault() { return "settings"; }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addBooleanPref("pref_touch_pos", new BooleanPref() {
            public void set(boolean val) { showTouchPos = val; }
            public boolean getDefault() { return false; }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addStringPref("pref_popup_content", new StringPref() {
            public void set(String val) { popupKeyboardFlags = Integer.valueOf(val); }
            public String getDefault() { return res.getString(R.string.default_popup_content); }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addStringPref("pref_suggested_punctuation", new StringPref() {
            public void set(String val) { suggestedPunctuation = val; }
            public String getDefault() { return res.getString(R.string.suggested_punctuations_default); }
            public int getFlags() { return FLAG_PREF_NEW_PUNC_LIST; }
        });

        addStringPref("pref_extension_row_keys", new StringPref() {
            public void set(String val) { extensionRowKeys = val; }
            public String getDefault() { return "symbols"; }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addBooleanPref("pref_bottom_row_arrows", new BooleanPref() {
            public void set(boolean val) { bottomRowArrows = val; }
            public boolean getDefault() { return true; }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addBooleanPref("pref_narrow_rows", new BooleanPref() {
            public void set(boolean val) { narrowRows = val; }
            public boolean getDefault() { return false; }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addStringPref("pref_bottom_lift", new StringPref() {
            public void set(String val) {
                try { bottomLiftMm = Float.parseFloat(val); } catch (NumberFormatException e) { bottomLiftMm = 0f; }
            }
            public String getDefault() { return "0"; }
            public int getFlags() { return FLAG_PREF_RECREATE_INPUT_VIEW; }
        });

        addBooleanPref("pref_en_11_columns", new BooleanPref() {
            public void set(boolean val) { en11Columns = val; }
            public boolean getDefault() { return false; }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addStringPref("pref_hint_raise", new StringPref() {
            public void set(String val) { hintRaise = Float.valueOf(val); }
            public String getDefault() { return "0"; }
            public int getFlags() { return FLAG_PREF_RECREATE_INPUT_VIEW; }
        });

        addStringPref("pref_key_gap", new StringPref() {
            public void set(String val) { keyGap = Float.valueOf(val); }
            public String getDefault() { return "100"; }
            public int getFlags() { return FLAG_PREF_RECREATE_INPUT_VIEW; }
        });

        addStringPref("pref_label_scale_v2", new StringPref() {
            public void set(String val) { labelScalePref = Float.valueOf(val); }
            public String getDefault() { return "1.0"; }
            public int getFlags() { return FLAG_PREF_RECREATE_INPUT_VIEW; }
        });

        addStringPref("pref_top_corner_radius", new StringPref() {
            public void set(String val) { topCornerRadius = Float.valueOf(val); }
            public String getDefault() { return "20"; }
            public int getFlags() { return FLAG_PREF_RECREATE_INPUT_VIEW; }
        });

        addStringPref("pref_space_swipe", new StringPref() {
            public void set(String val) { spaceSwipeCursor = "cursor".equals(val); }
            public String getDefault() { return "language"; }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; } // the space bar's arrows
        });

        addStringPref(VoiceEngines.PREF_KEY, new StringPref() {
            public void set(String val) { voiceEngine = val; }
            public String getDefault() { return VoiceEngines.AUTO; }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addStringPref("pref_delete_swipe", new StringPref() {
            public void set(String val) { deleteSwipe = val; }
            public String getDefault() { return "off"; }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addStringPref("pref_one_hand_mode", new StringPref() {
            public void set(String val) { oneHandMode = val; }
            public String getDefault() { return "off"; }
            public int getFlags() { return FLAG_PREF_RECREATE_INPUT_VIEW | FLAG_PREF_RESET_KEYBOARDS; }
        });

        addStringPref("pref_one_hand_width", new StringPref() {
            public void set(String val) { oneHandWidth = Float.valueOf(val); }
            public String getDefault() { return "80"; }
            public int getFlags() { return FLAG_PREF_RECREATE_INPUT_VIEW | FLAG_PREF_RESET_KEYBOARDS; }
        });

        addBooleanPref("pref_one_hand_landscape", new BooleanPref() {
            public void set(boolean val) { oneHandLandscape = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_one_hand_landscape); }
            public int getFlags() { return FLAG_PREF_RECREATE_INPUT_VIEW | FLAG_PREF_RESET_KEYBOARDS; }
        });

        addBooleanPref("pref_landscape_under_cutout", new BooleanPref() {
            public void set(boolean val) { landscapeUnderCutout = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_landscape_under_cutout); }
            public int getFlags() { return FLAG_PREF_RECREATE_INPUT_VIEW | FLAG_PREF_RESET_KEYBOARDS; }
        });

        addBooleanPref("pref_one_hand_popup_key", new BooleanPref() {
            public void set(boolean val) { oneHandPopupKey = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_one_hand_popup_key); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_macro_row", new BooleanPref() {
            public void set(boolean val) { macroRow = val; }
            public boolean getDefault() { return false; }
            public int getFlags() { return FLAG_PREF_RECREATE_INPUT_VIEW; }
        });

        addStringPref("pref_macro_keys", new StringPref() {
            public void set(String val) { macroKeys = val; }
            public String getDefault() { return res.getString(R.string.default_macro_keys); }
            public int getFlags() { return FLAG_PREF_RECREATE_INPUT_VIEW; }
        });

        addStringPref("pref_candidate_scale", new StringPref() {
            // the slider goes to 200%; larger values of older versions are cut there
            public void set(String val) { candidateScalePref = Math.min(Float.valueOf(val), 2.0f); }
            public String getDefault() { return "1.0"; }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addStringPref("pref_top_row_scale", new StringPref() {
            public void set(String val) { topRowScale = Float.valueOf(val); }
            public String getDefault() { return "1.0"; }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addStringPref("pref_ctrl_a_override", new StringPref() {
            public void set(String val) { ctrlAOverride = Integer.valueOf(val); }
            public String getDefault() { return res.getString(R.string.default_ctrl_a_override); }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addStringPref("pref_chording_ctrl_key", new StringPref() {
            public void set(String val) { chordingCtrlKey = Integer.valueOf(val); }
            public String getDefault() { return res.getString(R.string.default_chording_ctrl_key); }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addStringPref("pref_chording_alt_key", new StringPref() {
            public void set(String val) { chordingAltKey = Integer.valueOf(val); }
            public String getDefault() { return res.getString(R.string.default_chording_alt_key); }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addStringPref("pref_chording_meta_key", new StringPref() {
            public void set(String val) { chordingMetaKey = Integer.valueOf(val); }
            public String getDefault() { return res.getString(R.string.default_chording_meta_key); }
            public int getFlags() { return FLAG_PREF_RESET_KEYBOARDS; }
        });

        addStringPref("pref_click_volume", new StringPref() {
            public void set(String val) { keyClickVolume = Float.valueOf(val); }
            public String getDefault() { return res.getString(R.string.default_click_volume); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addStringPref("pref_click_method", new StringPref() {
            public void set(String val) { keyClickMethod = Integer.valueOf(val); }
            public String getDefault() { return res.getString(R.string.default_click_method); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_caps_lock", new BooleanPref() {
            public void set(boolean val) { capsLock = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_caps_lock); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_shift_lock_modifiers", new BooleanPref() {
            public void set(boolean val) { shiftLockModifiers = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_shift_lock_modifiers); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_shift_changes_case", new BooleanPref() {
            public void set(boolean val) { shiftChangesCase = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_shift_changes_case); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_double_space_period", new BooleanPref() {
            public void set(boolean val) { doubleSpacePeriod = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_double_space_period); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_space_after_suggestion", new BooleanPref() {
            public void set(boolean val) { spaceAfterSuggestion = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_space_after_suggestion); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_keep_addresses", new BooleanPref() {
            public void set(boolean val) { keepAddresses = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_keep_addresses); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_domain_popup", new BooleanPref() {
            public void set(boolean val) { domainPopup = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_domain_popup); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_space_zwnj", new BooleanPref() {
            public void set(boolean val) { spaceZwnj = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_space_zwnj); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_momentary_symbols", new BooleanPref() {
            public void set(boolean val) { momentarySymbols = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_momentary_symbols); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref(PREF_GESTURE_TYPING, new BooleanPref() {
            public void set(boolean val) { gestureTyping = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_gesture_typing); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_gesture_trail", new BooleanPref() {
            public void set(boolean val) { gestureTrail = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_gesture_trail); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_emoji_close_after_pick", new BooleanPref() {
            public void set(boolean val) { emojiCloseAfterPick = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_emoji_close_after_pick); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addBooleanPref("pref_clipboard_offer", new BooleanPref() {
            public void set(boolean val) { clipboardOffer = val; }
            public boolean getDefault() { return res.getBoolean(R.bool.default_clipboard_offer); }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        addStringPref("pref_auto_correct_strength", new StringPref() {
            public void set(String val) { autoCorrectStrength = val; }
            public String getDefault() { return "normal"; }
            public int getFlags() { return FLAG_PREF_NONE; }
        });

        // Set initial values
        for (String key : mBoolPrefs.keySet()) {
            BooleanPref pref = mBoolPrefs.get(key);
            pref.set(prefs.getBoolean(key, pref.getDefault()));
        }
        for (String key : mStringPrefs.keySet()) {
            StringPref pref = mStringPrefs.get(key);
            pref.set(prefs.getString(key, pref.getDefault()));
        }
    }
    
    /**
     * A slider's value while it is being dragged, before it is saved: the settings preview
     * draws with it. Returns false for a key that is not a setting kept here.
     */
    public boolean setLive(String key, String val) {
        StringPref pref = mStringPrefs.get(key);
        if (pref == null) return false;
        pref.set(val);
        return true;
    }

    public void sharedPreferenceChanged(SharedPreferences prefs, String key) {
        boolean found = false;
        mCurrentFlags = FLAG_PREF_NONE;
        BooleanPref bPref = mBoolPrefs.get(key);
        if (bPref != null) {
            found = true;
            bPref.set(prefs.getBoolean(key, bPref.getDefault()));
            mCurrentFlags |= bPref.getFlags(); 
        }
        StringPref sPref = mStringPrefs.get(key);
        if (sPref != null) {
            found = true;
            sPref.set(prefs.getString(key, sPref.getDefault()));
            mCurrentFlags |= sPref.getFlags(); 
        }
        //if (!found) Log.i(TAG, "sharedPreferenceChanged: unhandled key=" + key);
    }
    
    public boolean hasFlag(int flag) {
        if ((mCurrentFlags & flag) != 0) {
            mCurrentFlags &= ~flag;
            return true;
        }
        return false;
    }
    
    public int unhandledFlags() {
        return mCurrentFlags;
    }

    private void addBooleanPref(String key, BooleanPref setter) {
        mBoolPrefs.put(key, setter);
    }

    private void addStringPref(String key, StringPref setter) {
        mStringPrefs.put(key, setter);
    }
}
