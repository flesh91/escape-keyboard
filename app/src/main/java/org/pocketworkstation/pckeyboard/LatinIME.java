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

import org.pocketworkstation.pckeyboard.LatinIMEUtil.RingCharBuffer;
import org.pocketworkstation.pckeyboard.gesture.GesturePath;
import org.pocketworkstation.pckeyboard.gesture.GestureResult;

import com.google.android.voiceime.VoiceRecognitionTrigger;

import org.xmlpull.v1.XmlPullParserException;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.inputmethodservice.InputMethodService;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.SystemClock;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.preference.PreferenceActivity;
import android.preference.PreferenceManager;
import android.provider.Settings;
import androidx.annotation.RequiresApi;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import android.text.InputType;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.PrintWriterPrinter;
import android.util.Printer;
import android.util.TypedValue;
import android.view.Display;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.CompletionInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Color;

import androidx.emoji2.emojipicker.DefaultRecentEmojiProvider;
import androidx.emoji2.emojipicker.EmojiPickerView;
import androidx.emoji2.emojipicker.RecentEmojiProvider;
import androidx.autofill.inline.UiVersions;
import androidx.autofill.inline.common.ImageViewStyle;
import androidx.autofill.inline.common.TextViewStyle;
import androidx.autofill.inline.common.ViewStyle;
import androidx.autofill.inline.v1.InlineSuggestionUi;
import androidx.core.graphics.ColorUtils;

import java.io.FileDescriptor;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

/**
 * Input method implementation for Qwerty'ish keyboard.
 */
public class LatinIME extends InputMethodService implements
        ComposeSequencing,
        LatinKeyboardBaseView.OnKeyboardActionListener,
        LatinKeyboardBaseView.GestureListener,
        SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String TAG = "PCKeyboardIME";
    static Map<Integer, String> ESC_SEQUENCES;
    static Map<Integer, Integer> CTRL_SEQUENCES;

    private static final String PREF_VIBRATE_ON = "vibrate_on";
    static final String PREF_VIBRATE_LEN = "vibrate_len";
    private static final String PREF_VIBRATE_IN_DND = "vibrate_in_dnd";
    private static final String PREF_SOUND_ON = "sound_on";
    private static final String PREF_POPUP_ON = "popup_on";
    private static final String PREF_AUTO_CAP = "auto_cap";
    private static final String PREF_QUICK_FIXES = "quick_fixes";
    private static final String PREF_SHOW_SUGGESTIONS = "show_suggestions";
    private static final String PREF_AUTO_COMPLETE = "auto_complete";
    // private static final String PREF_BIGRAM_SUGGESTIONS =
    // "bigram_suggestion";
    private static final String PREF_VOICE_MODE = "voice_mode";

    // The private IME option used to indicate that no microphone should be
    // shown for a
    // given text field. For instance this is specified by the search dialog
    // when the
    // dialog is already showing a voice search button.
    private static final String IME_OPTION_NO_MICROPHONE = "nm";

    public static final String PREF_SELECTED_LANGUAGES = "selected_languages";
    public static final String PREF_INPUT_LANGUAGE = "input_language";
    static final String PREF_REMEMBER_LANGUAGE_PER_APP = "remember_language_per_app";
    // Separate file, so the package names stay out of the backed up settings
    private static final String PREFS_APP_LANGUAGES = "app_languages";
    static final String PREF_INCOGNITO_PRIVATE_FIELDS = "incognito_private_fields";
    static final String PREF_INCOGNITO_ALWAYS = "incognito_always";
    static final String PREF_LEARN_NEW_WORDS = "learn_new_words";
    private static final String PREF_RECORRECTION_ENABLED = "recorrection_enabled";
    static final String PREF_FULLSCREEN_OVERRIDE = "fullscreen_override";
    static final String PREF_FORCE_KEYBOARD_ON = "force_keyboard_on";
    static final String PREF_NAV_BAR_SPACE = "nav_bar_space";
    static final String PREF_EXTENSION_ROW_PORTRAIT = "extension_row_portrait";
    static final String PREF_CONNECTBOT_TAB_HACK = "connectbot_tab_hack";
    static final String PREF_FULL_KEYBOARD_IN_PORTRAIT = "full_keyboard_in_portrait";
    static final String PREF_SUGGESTIONS_IN_LANDSCAPE = "suggestions_in_landscape";
    static final String PREF_HEIGHT_PORTRAIT = "settings_height_portrait";
    static final String PREF_HEIGHT_LANDSCAPE = "settings_height_landscape";
    static final String PREF_HINT_MODE = "pref_hint_mode";
    static final String PREF_LONGPRESS_TIMEOUT = "pref_long_press_duration";
    static final String PREF_RENDER_MODE = "pref_render_mode";
    static final String PREF_SWIPE_UP = "pref_swipe_up";
    static final String PREF_SWIPE_DOWN = "pref_swipe_down";
    static final String PREF_SWIPE_LEFT = "pref_swipe_left";
    static final String PREF_SWIPE_RIGHT = "pref_swipe_right";
    static final String PREF_VOL_UP = "pref_vol_up";
    static final String PREF_VOL_DOWN = "pref_vol_down";

    private static final int MSG_UPDATE_SUGGESTIONS = 0;
    private static final int MSG_START_TUTORIAL = 1;
    private static final int MSG_UPDATE_SHIFT_STATE = 2;
    private static final int MSG_VOICE_RESULTS = 3;
    private static final int MSG_UPDATE_OLD_SUGGESTIONS = 4;

    // How many continuous deletes at which to start deleting at a higher speed.
    private static final int DELETE_ACCELERATE_AT = 20;
    // Key events coming any faster than this are long-presses.
    private static final int QUICK_PRESS = 200;

    static final int ASCII_ENTER = '\n';
    static final int ASCII_SPACE = ' ';
    static final int ASCII_PERIOD = '.';
    // Punctuation that may sit inside a web address, an email or a path (pref_keep_addresses)
    private static final String ADDRESS_PUNCTUATION = "./:@_";

    // Contextual menu positions
    private static final int POS_METHOD = 0;
    private static final int POS_SETTINGS = 1;

    // private LatinKeyboardView mInputView;
    private LinearLayout mCandidateViewContainer;
    private CandidateView mCandidateView;

    public LinearLayout mCandidateViewAndKeyboardView;
    private Suggest mSuggest;
    private CompletionInfo[] mCompletions;
    private CompletionInfo[] mCompletionsFullText;

    private AlertDialog mOptionsDialog;

    /* package */KeyboardSwitcher mKeyboardSwitcher;

    private UserDictionary mUserDictionary;
    private UserBigramDictionary mUserBigramDictionary;
    //private ContactsDictionary mContactsDictionary;
    private AutoDictionary mAutoDictionary;

    private Resources mResources;

    private String mInputLocale;
    private String mSystemLocale;
    private LanguageSwitcher mLanguageSwitcher;

    private StringBuilder mComposing = new StringBuilder();
    private WordComposer mWord = new WordComposer();
    private int mCommittedLength;
    private boolean mPredicting;
    private boolean mEnableVoiceButton;
    private CharSequence mBestWord;
    private boolean mPredictionOnForMode;
    private boolean mPredictionOnPref;    
    private boolean mCompletionOn;
    private boolean mHasDictionary;
    private boolean mAutoSpace;
    private boolean mJustAddedAutoSpace;
    private boolean mAutoCorrectEnabled;
    private boolean mReCorrectionEnabled;
    // Pairs of words: the previous word's likely followers, from the main dictionary (uk, ru,
    // en) and the pairs the user typed, rank the suggestions
    private final boolean mBigramSuggestionEnabled = true;
    private boolean mAutoCorrectOn;
    // TODO move this state variable outside LatinIME
    private boolean mModCtrl;
    // Shift + arrows select text: a tapped Shift stays on through further navigation keys
    // (and space bar cursor swipes) until another key is pressed. mSelectingCtrl: Ctrl too.
    private boolean mSelecting;
    private boolean mSelectingCtrl;
    private boolean mShiftTapEndsSelection;
    private boolean mModAlt;
    private boolean mModMeta;
    private boolean mModFn;

    //*// added by Pulya Max
    private boolean mModsPressed=false;

    // Saved shift state when leaving alphabet mode, or when applying multitouch shift
    private int mSavedShiftState;
    private boolean mPasswordText;
    private boolean mVibrateOn;
    private int mVibrateLen;
    private boolean mVibrateInDnd;
    private boolean mSoundOn;
    private boolean mPopupOn;
    private boolean mAutoCapPref;
    private boolean mAutoCapActive;
    private boolean mDeadKeysActive;
    private boolean mQuickFixes;
    private boolean mShowSuggestions;
    private boolean mIsShowingHint;
    private boolean mTabHack;
    private boolean mRememberLanguagePerApp;
    private boolean mIncognitoPrivateFields;
    private boolean mIncognitoAlways;
    private boolean mLearnNewWords;
    private boolean mFullscreenOverride;
    private boolean mForceKeyboardOn;
    private boolean mNavBarSpace;
    private boolean mExtensionRowPortrait;
    private boolean mSuggestionsInLandscape;
    private boolean mSuggestionForceOn;
    private boolean mSuggestionForceOff;
    private String mSwipeUpAction;
    private String mSwipeDownAction;
    private String mSwipeLeftAction;
    private String mSwipeRightAction;
    private String mVolUpAction;
    private String mVolDownAction;

    public static final GlobalKeyboardSettings sKeyboardSettings = new GlobalKeyboardSettings(); 
    static LatinIME sInstance;
    
    private int mHeightPortrait;
    private int mHeightLandscape;
    private int mNumKeyboardModes = 3;
    private int mKeyboardModeOverridePortrait;
    private int mKeyboardModeOverrideLandscape;
    private int mCorrectionMode;


    private boolean mEnableVoice = true;
    private boolean mVoiceOnPrimary;
    private int mOrientation;
    private List<CharSequence> mSuggestPuncList;
    // Keep track of the last selection range to decide if we need to show word
    // alternatives
    private int mLastSelectionStart;
    private int mLastSelectionEnd;

    // Input type is such that we should not auto-correct
    private boolean mInputTypeNoAutoCorrect;

    // Indicates whether the suggestion strip is to be on in landscape
    private boolean mJustAccepted;
    private CharSequence mJustRevertedSeparator;
    private int mDeleteCount;
    private long mLastKeyTime;

    // Modifier keys state
    private ModifierKeyState mShiftKeyState = new ModifierKeyState();
    private ModifierKeyState mSymbolKeyState = new ModifierKeyState();
    private ModifierKeyState mCtrlKeyState = new ModifierKeyState();
    private ModifierKeyState mAltKeyState = new ModifierKeyState();
    private ModifierKeyState mMetaKeyState = new ModifierKeyState();
    private ModifierKeyState mFnKeyState = new ModifierKeyState();

    // Compose sequence handling
    private boolean mComposeMode = false;
    private ComposeSequence mComposeBuffer = new ComposeSequence(this);
    private ComposeSequence mDeadAccentBuffer = new DeadAccentSequence(this);

    private AudioManager mAudioManager;
    // Align sound effect volume on music volume
    private final float FX_VOLUME = -1.0f;
    private final float FX_VOLUME_RANGE_DB = 72.0f;
    private boolean mSilentMode;

    /* package */String mWordSeparators;
    private String mSentenceSeparators;
    private boolean mConfigurationChanging;

    // Keeps track of most recently inserted text (multi-character key) for
    // reverting
    private CharSequence mEnteredText;
    private boolean mRefreshKeyboardRequired;

    // For each word, a list of potential replacements, usually from voice.
    private Map<String, List<CharSequence>> mWordToSuggestions = new HashMap<String, List<CharSequence>>();

    private ArrayList<WordAlternatives> mWordHistory = new ArrayList<WordAlternatives>();
    
    private PluginManager mPluginManager;
    private boolean mNormalKeyboardShown=false;
    private int mEditorImeOptions;

    /** The field the keyboard was last set up for (onStartInputView). */
    private boolean isSameEditor(EditorInfo attribute) {
        return attribute.inputType == sKeyboardSettings.editorInputType
                && attribute.imeOptions == mEditorImeOptions
                && attribute.fieldId == sKeyboardSettings.editorFieldId
                && TextUtils.equals(attribute.packageName, sKeyboardSettings.editorPackageName)
                && TextUtils.equals(attribute.fieldName, sKeyboardSettings.editorFieldName);
    }
    // Keyboard view was recreated (theme, label scale...) while hidden: rebuild on next show
    private boolean mInputViewStale=false;

    private VoiceRecognitionTrigger mVoiceRecognitionTrigger;

    // Gesture typing (pref_gesture_typing): the word of the last gesture is still composing
    // text, so a tap on an alternative in the strip replaces it and Backspace takes it whole
    private GestureTypingEngine mGestureEngine;
    private boolean mGestureComposing;
    private int mGestureShiftState;

    public abstract static class WordAlternatives {
        protected CharSequence mChosenWord;

        public WordAlternatives() {
            // Nothing
        }

        public WordAlternatives(CharSequence chosenWord) {
            mChosenWord = chosenWord;
        }

        @Override
        public int hashCode() {
            return mChosenWord.hashCode();
        }

        public abstract CharSequence getOriginalWord();

        public CharSequence getChosenWord() {
            return mChosenWord;
        }

        public abstract List<CharSequence> getAlternatives();
    }

    public class TypedWordAlternatives extends WordAlternatives {
        private WordComposer word;

        public TypedWordAlternatives() {
            // Nothing
        }

        public TypedWordAlternatives(CharSequence chosenWord,
                WordComposer wordComposer) {
            super(chosenWord);
            word = wordComposer;
        }

        @Override
        public CharSequence getOriginalWord() {
            return word.getTypedWord();
        }

        @Override
        public List<CharSequence> getAlternatives() {
            return getTypedSuggestions(word);
        }
    }

    /* package */Handler mHandler = new Handler() {
        @Override
        public void handleMessage(Message msg) {
            switch (msg.what) {
            case MSG_UPDATE_SUGGESTIONS:
                updateSuggestions();
                break;
            case MSG_UPDATE_OLD_SUGGESTIONS:
                setOldSuggestions();
                break;
            case MSG_UPDATE_SHIFT_STATE:
                updateShiftKeyState(getCurrentInputEditorInfo());
                break;
            }
        }
    };

    @Override
    public void onCreate() {
        Log.i("PCKeyboard", "onCreate(), os.version=" + System.getProperty("os.version"));
        KeyboardSwitcher.init(this);
        super.onCreate();
        KeyboardNotification.update(this);
        sInstance = this;
        mGestureEngine = new GestureTypingEngine(this);
        // setStatusIcon(R.drawable.ime_qwerty);
        mResources = getResources();
        final Configuration conf = mResources.getConfiguration();
        mOrientation = conf.orientation;
        // Clipboard history: Android lets the active keyboard read what gets copied
        final ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) {
            mClipListener = () -> {
                ClipboardHistory.get(this).rememberPrimaryClip(clipboard, true, isIncognito());
                onClipCopied(clipboard);
            };
            clipboard.addPrimaryClipChangedListener(mClipListener);
        }
        final SharedPreferences prefs = PreferenceManager
                .getDefaultSharedPreferences(this);
        mLanguageSwitcher = new LanguageSwitcher(this);
        mLanguageSwitcher.loadLocales(prefs);
        mKeyboardSwitcher = KeyboardSwitcher.getInstance();
        mKeyboardSwitcher.setLanguageSwitcher(mLanguageSwitcher);
        mSystemLocale = conf.locale.toString();
        mLanguageSwitcher.setSystemLocale(conf.locale);
        String inputLanguage = mLanguageSwitcher.getInputLanguage();
        if (inputLanguage == null) {
            inputLanguage = conf.locale.toString();
        }
        Resources res = getResources();
        mReCorrectionEnabled = prefs.getBoolean(PREF_RECORRECTION_ENABLED,
                res.getBoolean(R.bool.default_recorrection_enabled));
        mTabHack = prefs.getBoolean(PREF_CONNECTBOT_TAB_HACK,
                res.getBoolean(R.bool.default_connectbot_tab_hack));
        mRememberLanguagePerApp = prefs.getBoolean(PREF_REMEMBER_LANGUAGE_PER_APP,
                res.getBoolean(R.bool.default_remember_language_per_app));
        if (!mRememberLanguagePerApp) forgetAppLanguages();
        mIncognitoPrivateFields = prefs.getBoolean(PREF_INCOGNITO_PRIVATE_FIELDS,
                res.getBoolean(R.bool.default_incognito_private_fields));
        mIncognitoAlways = prefs.getBoolean(PREF_INCOGNITO_ALWAYS,
                res.getBoolean(R.bool.default_incognito_always));
        mLearnNewWords = prefs.getBoolean(PREF_LEARN_NEW_WORDS,
                res.getBoolean(R.bool.default_learn_new_words));
        mFullscreenOverride = prefs.getBoolean(PREF_FULLSCREEN_OVERRIDE,
                res.getBoolean(R.bool.default_fullscreen_override));
        mForceKeyboardOn = prefs.getBoolean(PREF_FORCE_KEYBOARD_ON,
                res.getBoolean(R.bool.default_force_keyboard_on));
        mNavBarSpace = prefs.getBoolean(PREF_NAV_BAR_SPACE,
                res.getBoolean(R.bool.default_nav_bar_space));
        mExtensionRowPortrait = prefs.getBoolean(PREF_EXTENSION_ROW_PORTRAIT,
                res.getBoolean(R.bool.default_extension_row_portrait));
        mSuggestionsInLandscape = prefs.getBoolean(PREF_SUGGESTIONS_IN_LANDSCAPE,
                res.getBoolean(R.bool.default_suggestions_in_landscape));
        mHeightPortrait = getHeight(prefs, PREF_HEIGHT_PORTRAIT, res.getString(R.string.default_height_portrait));
        mHeightLandscape = getHeight(prefs, PREF_HEIGHT_LANDSCAPE, res.getString(R.string.default_height_landscape));
        LatinIME.sKeyboardSettings.hintMode = Integer.parseInt(prefs.getString(PREF_HINT_MODE, res.getString(R.string.default_hint_mode)));
        LatinIME.sKeyboardSettings.longpressTimeout = getPrefInt(prefs, PREF_LONGPRESS_TIMEOUT, res.getString(R.string.default_long_press_duration));
        LatinIME.sKeyboardSettings.renderMode = getPrefInt(prefs, PREF_RENDER_MODE, res.getString(R.string.default_render_mode));
        mSwipeUpAction = prefs.getString(PREF_SWIPE_UP, res.getString(R.string.default_swipe_up));
        mSwipeDownAction = prefs.getString(PREF_SWIPE_DOWN, res.getString(R.string.default_swipe_down));
        mSwipeLeftAction = prefs.getString(PREF_SWIPE_LEFT, res.getString(R.string.default_swipe_left));
        mSwipeRightAction = prefs.getString(PREF_SWIPE_RIGHT, res.getString(R.string.default_swipe_right));
        mVolUpAction = prefs.getString(PREF_VOL_UP, res.getString(R.string.default_vol_up));
        mVolDownAction = prefs.getString(PREF_VOL_DOWN, res.getString(R.string.default_vol_down));
        sKeyboardSettings.initPrefs(prefs, res);
        mGestureEngine.setLanguage(inputLanguage);
        mGestureEngine.setEnabled(sKeyboardSettings.gestureTyping);

        mVoiceRecognitionTrigger = new VoiceRecognitionTrigger(this);
        
        updateKeyboardOptions();

        PluginManager.getPluginDictionaries(getApplicationContext());
        mPluginManager = new PluginManager(this);
        final IntentFilter pFilter = new IntentFilter();
        pFilter.addDataScheme("package");
        pFilter.addAction("android.intent.action.PACKAGE_ADDED");
        pFilter.addAction("android.intent.action.PACKAGE_REPLACED");
        pFilter.addAction("android.intent.action.PACKAGE_REMOVED");
        ContextCompat.registerReceiver(this, mPluginManager, pFilter, ContextCompat.RECEIVER_EXPORTED);

        LatinIMEUtil.GCUtils.getInstance().reset();
        boolean tryGC = true;
        for (int i = 0; i < LatinIMEUtil.GCUtils.GC_TRY_LOOP_MAX && tryGC; ++i) {
            try {
                initSuggest(inputLanguage);
                tryGC = false;
            } catch (OutOfMemoryError e) {
                tryGC = LatinIMEUtil.GCUtils.getInstance().tryGCOrWait(
                        inputLanguage, e);
            }
        }

        mOrientation = conf.orientation;

        // register to receive ringer mode changes for silent mode
        IntentFilter filter = new IntentFilter(
                AudioManager.RINGER_MODE_CHANGED_ACTION);
        ContextCompat.registerReceiver(this, mReceiver, filter, ContextCompat.RECEIVER_EXPORTED);
        prefs.registerOnSharedPreferenceChangeListener(this);
    }

    private int getKeyboardModeNum(int origMode, int override) {
        if (mNumKeyboardModes == 2 && origMode == 2) origMode = 1; // skip "compact". FIXME!
        int num = (origMode + override) % mNumKeyboardModes;
        if (mNumKeyboardModes == 2 && num == 1) num = 2; // skip "compact". FIXME!
        return num;
    }
    
    private void updateKeyboardOptions() {
        //Log.i(TAG, "setFullKeyboardOptions " + fullInPortrait + " " + heightPercentPortrait + " " + heightPercentLandscape);
        boolean isPortrait = isPortrait();
        int kbMode;
        mNumKeyboardModes = sKeyboardSettings.compactModeEnabled ? 3 : 2; // FIXME!
        if (isPortrait) {
            kbMode = getKeyboardModeNum(sKeyboardSettings.keyboardModePortrait, mKeyboardModeOverridePortrait);
        } else {
            kbMode = getKeyboardModeNum(sKeyboardSettings.keyboardModeLandscape, mKeyboardModeOverrideLandscape);
        }
        // Convert overall keyboard height to per-row percentage
        int screenHeightPercent = isPortrait ? mHeightPortrait : mHeightLandscape;
        LatinIME.sKeyboardSettings.keyboardMode = kbMode;
        LatinIME.sKeyboardSettings.keyboardHeightPercent = (float) screenHeightPercent;
    }

    public boolean isPortrait() {
        return (mOrientation == Configuration.ORIENTATION_PORTRAIT);
    }

    private boolean suggestionsDisabled() {
        if (mSuggestionForceOff) return true;
        if (mSuggestionForceOn) return false;
        return !(mSuggestionsInLandscape || isPortrait());
    }

    /**
     * Loads a dictionary or multiple separated dictionary
     *
     * @return returns array of dictionary resource ids
     */
    /* package */static int[] getDictionary(Resources res) {
        // The resources belong to the application id (app.escapekeyboard), not the Java package
        String packageName = res.getResourcePackageName(R.xml.dictionary);
        XmlResourceParser xrp = res.getXml(R.xml.dictionary);
        ArrayList<Integer> dictionaries = new ArrayList<Integer>();

        try {
            int current = xrp.getEventType();
            while (current != XmlResourceParser.END_DOCUMENT) {
                if (current == XmlResourceParser.START_TAG) {
                    String tag = xrp.getName();
                    if (tag != null) {
                        if (tag.equals("part")) {
                            String dictFileName = xrp.getAttributeValue(null,
                                    "name");
                            dictionaries.add(res.getIdentifier(dictFileName,
                                    "raw", packageName));
                        }
                    }
                }
                xrp.next();
                current = xrp.getEventType();
            }
        } catch (XmlPullParserException e) {
            Log.e(TAG, "Dictionary XML parsing failure");
        } catch (IOException e) {
            Log.e(TAG, "Dictionary XML IOException");
        }

        int count = dictionaries.size();
        int[] dict = new int[count];
        for (int i = 0; i < count; i++) {
            dict[i] = dictionaries.get(i);
        }

        return dict;
    }

    private void initSuggest(String locale) {
        mInputLocale = locale;

        Resources orig = getResources();
        Configuration conf = orig.getConfiguration();
        Locale saveLocale = conf.locale;
        // "en_US" is language "en", country "US" (as LanguageSwitcher reads it), so that the
        // language's dictionary (raw-en/main.dict) is found
        conf.locale = locale.length() > 4
                ? new Locale(locale.substring(0, 2), locale.substring(3, 5)) : new Locale(locale);
        orig.updateConfiguration(conf, orig.getDisplayMetrics());
        if (mSuggest != null) {
            mSuggest.close();
        }
        SharedPreferences sp = PreferenceManager
                .getDefaultSharedPreferences(this);
        mQuickFixes = sp.getBoolean(PREF_QUICK_FIXES, getResources()
                .getBoolean(R.bool.default_quick_fixes));

        int[] dictionaries = getDictionary(orig);
        mSuggest = new Suggest(this, dictionaries);
        updateAutoTextEnabled(saveLocale);
        if (mUserDictionary != null)
            mUserDictionary.close();
        mUserDictionary = new UserDictionary(this, mInputLocale);
        //if (mContactsDictionary == null) {
        //    mContactsDictionary = new ContactsDictionary(this,
        //            Suggest.DIC_CONTACTS);
        //}
        if (mAutoDictionary != null) {
            mAutoDictionary.close();
        }
        mAutoDictionary = new AutoDictionary(this, this, mInputLocale,
                Suggest.DIC_AUTO);
        if (mUserBigramDictionary != null) {
            mUserBigramDictionary.close();
        }
        mUserBigramDictionary = new UserBigramDictionary(this, this,
                mInputLocale, Suggest.DIC_USER);
        mSuggest.setUserBigramDictionary(mUserBigramDictionary);
        mSuggest.setUserDictionary(mUserDictionary);
        //mSuggest.setContactsDictionary(mContactsDictionary);
        mSuggest.setAutoDictionary(mAutoDictionary);
        updateCorrectionMode();
        mWordSeparators = mResources.getString(R.string.word_separators);
        mSentenceSeparators = mResources
                .getString(R.string.sentence_separators);
        initSuggestPuncList();

        conf.locale = saveLocale;
        orig.updateConfiguration(conf, orig.getDisplayMetrics());
    }

    @Override
    public void onDestroy() {
        KeyboardNotification.cancel(this);  // another keyboard took over
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null && mClipListener != null) {
            clipboard.removePrimaryClipChangedListener(mClipListener);
        }
        dropClipOffer();
        dismissClipboardWindow();
        if (mUserDictionary != null) {
            mUserDictionary.close();
        }
        //if (mContactsDictionary != null) {
        //    mContactsDictionary.close();
        //}
        unregisterReceiver(mReceiver);
        unregisterReceiver(mPluginManager);
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration conf) {
        Log.i("PCKeyboard", "onConfigurationChanged()");
        // If the system locale changes and is different from the saved
        // locale (mSystemLocale), then reload the input locale list from the
        // latin ime settings (shared prefs) and reset the input locale
        // to the first one.
        final String systemLocale = conf.locale.toString();
        if (!TextUtils.equals(systemLocale, mSystemLocale)) {
            mSystemLocale = systemLocale;
            if (mLanguageSwitcher != null) {
                mLanguageSwitcher.loadLocales(PreferenceManager
                        .getDefaultSharedPreferences(this));
                mLanguageSwitcher.setSystemLocale(conf.locale);
                toggleLanguage(true, true,false);
            } else {
                reloadKeyboards();
            }
        }
        // If orientation changed while predicting, commit the change
        if (conf.orientation != mOrientation) {
            InputConnection ic = getCurrentInputConnection();
            commitTyped(ic, true);
            if (ic != null)
                ic.finishComposingText(); // For voice input
            mOrientation = conf.orientation;

            sKeyboardSettings.useExtension = isPortrait() && mExtensionRowPortrait;

            reloadKeyboards();
            removeCandidateViewContainer();
        }
        mConfigurationChanging = true;
        super.onConfigurationChanged(conf);
        mConfigurationChanging = false;
    }
    //*//patched by pulya max for fix candidates
    @Override
    public View onCreateInputView() {
        allowWindowUnderCutout();
        mEmojiPanel = null; // belongs to the old container
        dismissClipboardWindow(); // anchored to the old keyboard view
        setCandidatesViewShown(false);  // Workaround for "already has a parent" when reconfiguring
        mKeyboardSwitcher.recreateInputView();
        mKeyboardSwitcher.makeKeyboards(true);
        mKeyboardSwitcher.setKeyboardMode(KeyboardSwitcher.MODE_TEXT, 0,
                shouldShowVoiceButton(getCurrentInputEditorInfo()));

        View keyboard = mKeyboardSwitcher.getInputView();
        View candidates = createCandidatesView();
        applyCandidateTheme();

        mCandidateViewAndKeyboardView=new LinearLayout(this);
        mCandidateViewAndKeyboardView.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams
                (LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        layoutParams.setMargins(0, 0, 0, 0);

        keyboard.setLayoutParams(layoutParams);
        candidates.setLayoutParams(layoutParams);

        mCandidateViewAndKeyboardView.addView(candidates);
        mCandidateViewAndKeyboardView.addView(keyboard);
        applyKeysSidePadding(keyboard);
        setupNavBarInsets(keyboard);
        applyTopCorners(keyboard);
        reattachAutofillBar();
        mMacroRow = sKeyboardSettings.macroRow ? buildMacroRow() : null;
        if (mMacroRow != null) {
            mCandidateViewAndKeyboardView.addView(mMacroRow,
                    mCandidateViewAndKeyboardView.indexOfChild(keyboard));
            padMacroRow();
        }
        // After a rotation the view is rebuilt for the editor that is still open, and
        // onStartInputView() skips it: drop the strip here if this editor has none
        setCandidatesViewShownInternal(isCandidateStripVisible(), false);

        return mCandidateViewAndKeyboardView;
    }

    /**
     * Rounds the top corners of the whole panel (suggestion strip, keys, emoji picker), the
     * app showing through the corners; the corner keys follow the same curve. Portrait only:
     * in landscape most apps pan their window up out of the keyboard's way, leaving nothing
     * but black behind it, and in fullscreen mode the IME's own extract area is there.
     */
    private void applyTopCorners(View keyboard) {
        if (mCandidateViewAndKeyboardView == null) return;
        final float r = isPortrait() && !isFullscreenMode()
                ? sKeyboardSettings.topCornerRadius * getResources().getDisplayMetrics().density
                : 0;
        if (keyboard instanceof LatinKeyboardBaseView) {
            ((LatinKeyboardBaseView) keyboard).setTopCornerRadius(r);
        }
        if (r <= 0) {
            mCandidateViewAndKeyboardView.setClipToOutline(false);
            return;
        }
        mCandidateViewAndKeyboardView.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View v, android.graphics.Outline outline) {
                // Taller than the view so only the top corners are round
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight() + Math.round(r), r);
            }
        });
        mCandidateViewAndKeyboardView.setClipToOutline(true);
    }

    // Autofill (Android 11+): logins, passwords and SMS codes offered by the password
    // manager, in a row of their own above the keys. It stands in for the suggestion
    // strip while it has something to show, and shows even with the strip turned off.
    private LinearLayout mAutofillBar;
    private LinearLayout mAutofillChips;   // scrolls
    private LinearLayout mAutofillPinned;  // stays at the end, e.g. the service's own icon
    private int mAutofillGeneration;       // drops chips still inflating for an old field

    @RequiresApi(Build.VERSION_CODES.R)
    @Override
    public InlineSuggestionsRequest onCreateInlineSuggestionsRequest(android.os.Bundle uiExtras) {
        Resources res = getResources();
        float d = res.getDisplayMetrics().density;
        int height = res.getDimensionPixelSize(R.dimen.candidate_strip_height) - Math.round(10 * d);
        boolean light = isLightTheme();
        android.graphics.drawable.Icon chip = android.graphics.drawable.Icon.createWithResource(this,
                light ? R.drawable.autofill_chip_light : R.drawable.autofill_chip_dark);
        int pad = Math.round(12 * d);
        InlineSuggestionUi.Style style = InlineSuggestionUi.newStyleBuilder()
                .setSingleIconChipStyle(new ViewStyle.Builder().setBackground(chip)
                        .setPadding(pad / 2, 0, pad / 2, 0).build())
                .setChipStyle(new ViewStyle.Builder().setBackground(chip)
                        .setPadding(pad, 0, pad, 0).build())
                .setStartIconStyle(new ImageViewStyle.Builder()
                        .setLayoutMargin(0, 0, pad / 2, 0).build())
                .setTitleStyle(new TextViewStyle.Builder()
                        .setLayoutMargin(0, 0, pad / 3, 0)
                        .setTextColor(light ? 0xFF1F1F1F : 0xFFE3E3E3).setTextSize(14).build())
                .setSubtitleStyle(new TextViewStyle.Builder()
                        .setTextColor(light ? 0xFF5F6368 : 0xFFA8A8A8).setTextSize(12).build())
                .build();
        android.widget.inline.InlinePresentationSpec spec =
                new android.widget.inline.InlinePresentationSpec.Builder(
                        new android.util.Size(height, height),
                        new android.util.Size(res.getDisplayMetrics().widthPixels, height))
                .setStyle(UiVersions.newStylesBuilder().addStyle(style).build())
                .build();
        return new InlineSuggestionsRequest.Builder(Collections.singletonList(spec))
                .setMaxSuggestionCount(6)
                .build();
    }

    @RequiresApi(Build.VERSION_CODES.R)
    @Override
    public boolean onInlineSuggestionsResponse(InlineSuggestionsResponse response) {
        final List<InlineSuggestion> list = response.getInlineSuggestions();
        final int generation = ++mAutofillGeneration;
        if (list.isEmpty()) {
            hideAutofill();
            return true;
        }
        final android.widget.inline.InlineContentView[] views =
                new android.widget.inline.InlineContentView[list.size()];
        final int[] pending = { list.size() };
        android.util.Size size = new android.util.Size(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        for (int i = 0; i < list.size(); i++) {
            final int index = i;
            // The view is null when the service could not render this suggestion
            list.get(i).inflate(this, size, getMainExecutor(), view -> {
                views[index] = view;
                if (--pending[0] == 0 && generation == mAutofillGeneration) {
                    showAutofill(list, views);
                }
            });
        }
        return true;
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private void showAutofill(List<InlineSuggestion> list, android.widget.inline.InlineContentView[] views) {
        LinearLayout container = mCandidateViewAndKeyboardView;
        if (container == null) return;
        if (mAutofillBar == null) buildAutofillBar();
        mAutofillChips.removeAllViews();
        mAutofillPinned.removeAllViews();
        int gap = Math.round(3 * getResources().getDisplayMetrics().density);
        for (int i = 0; i < views.length; i++) {
            if (views[i] == null) continue;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.CENTER_VERTICAL;
            lp.setMargins(gap, 0, gap, 0);
            (list.get(i).getInfo().isPinned() ? mAutofillPinned : mAutofillChips).addView(views[i], lp);
        }
        if (mAutofillChips.getChildCount() + mAutofillPinned.getChildCount() == 0) {
            hideAutofill();
            return;
        }
        reattachAutofillBar();
        mAutofillBar.setVisibility(View.VISIBLE);
        if (mCandidateViewContainer != null) mCandidateViewContainer.setVisibility(View.GONE);
    }

    private void hideAutofill() {
        if (mAutofillBar == null) return;
        mAutofillChips.removeAllViews();
        mAutofillPinned.removeAllViews();
        mAutofillBar.setVisibility(View.GONE);
        if (mCandidateViewContainer != null) mCandidateViewContainer.setVisibility(View.VISIBLE);
    }

    private boolean isAutofillShown() {
        return mAutofillBar != null && mAutofillBar.getVisibility() == View.VISIBLE;
    }

    private void buildAutofillBar() {
        mAutofillBar = new LinearLayout(this);
        mAutofillBar.setOrientation(LinearLayout.HORIZONTAL);
        mAutofillBar.setGravity(Gravity.CENTER_VERTICAL);
        mAutofillBar.setVisibility(View.GONE);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        mAutofillChips = new LinearLayout(this);
        mAutofillChips.setOrientation(LinearLayout.HORIZONTAL);
        mAutofillChips.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(mAutofillChips, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mAutofillBar.addView(scroll, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        mAutofillPinned = new LinearLayout(this);
        mAutofillPinned.setOrientation(LinearLayout.HORIZONTAL);
        mAutofillPinned.setGravity(Gravity.CENTER_VERTICAL);
        mAutofillBar.addView(mAutofillPinned, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
    }

    /** Puts the autofill row on top of the current panel (it survives a rotation or a theme change). */
    private void reattachAutofillBar() {
        LinearLayout container = mCandidateViewAndKeyboardView;
        if (mAutofillBar == null || container == null) return;
        if (mAutofillBar.getParent() != container) {
            if (mAutofillBar.getParent() instanceof ViewGroup) {
                ((ViewGroup) mAutofillBar.getParent()).removeView(mAutofillBar);
            }
            container.addView(mAutofillBar, 0);
        }
        mAutofillBar.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                getResources().getDimensionPixelSize(R.dimen.candidate_strip_height)));
        applyStripBackground(mAutofillBar);
        LatinKeyboardView keyboard = mKeyboardSwitcher.getInputView();
        padAutofillBar(Math.max(keyboard != null ? keyboard.getPaddingLeft() : 0, mStripInsetLeft),
                Math.max(keyboard != null ? keyboard.getPaddingRight() : 0, mStripInsetRight));
        if (isAutofillShown() && mCandidateViewContainer != null) {
            mCandidateViewContainer.setVisibility(View.GONE);
        }
    }

    /**
     * Keeps the chips out of the camera cutout and inside the rounded top corners: the
     * chips are surfaces the corner clipping does not reach.
     */
    private void padAutofillBar(int left, int right) {
        if (mAutofillBar == null) return;
        float d = getResources().getDisplayMetrics().density;
        float r = isPortrait() && !isFullscreenMode() ? sKeyboardSettings.topCornerRadius * d : 0;
        float top = 5 * d; // where a chip begins: (strip height - chip height) / 2
        int corner = r > top ? (int) Math.ceil(r - Math.sqrt(r * r - (r - top) * (r - top))) : 0;
        int edge = Math.round(4 * d);
        mAutofillBar.setPadding(Math.max(left, corner) + edge, 0, Math.max(right, corner) + edge, 0);
    }

    // ---- One-handed mode (portrait, landscape too by pref): the keys narrower, against one side ----

    private int mSideInsetLeft, mSideInsetRight; // camera cutout or side navigation bar
    // The same for the strip above the keys, which keeps out of the cutout even when the
    // keys go beside the camera (pref)
    private int mStripInsetLeft, mStripInsetRight;

    private boolean isLandscapeNow() {
        return getResources().getConfiguration().orientation != Configuration.ORIENTATION_PORTRAIT;
    }

    /** Portrait, or landscape when the mode is turned on for it too. */
    private boolean canBeOneHanded() {
        return !isLandscapeNow() || sKeyboardSettings.oneHandLandscape;
    }

    private boolean isOneHanded() {
        return !"off".equals(sKeyboardSettings.oneHandMode) && canBeOneHanded();
    }

    /**
     * What the one-handed width is a percentage of: the window's width in portrait. In
     * landscape the screen's short side (the width in portrait), so the keys stay as wide as
     * in portrait: 80% of the long side is wider than a thumb reaches.
     */
    int getOneHandFullWidth() {
        int width = getAvailableWidth();
        if (!isLandscapeNow()) return width;
        float d = getResources().getDisplayMetrics().density;
        return Math.min(width, Math.round(getResources().getConfiguration().smallestScreenWidthDp * d));
    }

    /** The width the keys are laid out in: the window's, or a part of it in one-handed mode. */
    int getKeyboardWidth() {
        return isOneHanded()
                ? Math.round(getOneHandFullWidth() * sKeyboardSettings.oneHandWidth / 100f)
                : getAvailableWidth();
    }

    /**
     * Landscape with "pref_landscape_under_cutout": the keys go beside the camera too. From
     * Android 15, where the insets listener keeps the strip above out of the cutout.
     */
    private boolean keysUnderCutout() {
        return Build.VERSION.SDK_INT >= 35 && sKeyboardSettings.landscapeUnderCutout && isLandscapeNow();
    }

    /**
     * The window's width for the keys: getMaxWidth() leaves out the camera cutout and a
     * side navigation bar; with the keys beside the camera only the navigation bar.
     */
    int getAvailableWidth() {
        if (!keysUnderCutout()) return getMaxWidth();
        android.view.WindowMetrics metrics =
                getSystemService(WindowManager.class).getCurrentWindowMetrics();
        android.graphics.Insets nav = metrics.getWindowInsets()
                .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars());
        return metrics.getBounds().width() - nav.left - nav.right;
    }

    /** Keeps the keys out of the cutout and, in one-handed mode, leaves the other side empty. */
    private void applyKeysSidePadding(View keyboard) {
        int gap = isOneHanded() ? Math.max(0, getAvailableWidth() - getKeyboardWidth()) : 0;
        boolean keysRight = "right".equals(sKeyboardSettings.oneHandMode);
        keyboard.setPadding(mSideInsetLeft + (keysRight ? gap : 0), keyboard.getPaddingTop(),
                mSideInsetRight + (keysRight ? 0 : gap), keyboard.getPaddingBottom());
        if (keyboard instanceof LatinKeyboardView) {
            ((LatinKeyboardView) keyboard).setOneHandGap(gap, keysRight, getOneHandFullWidth());
        }
    }

    /** Saved like any setting; the settings listener rebuilds the keyboard (after this touch). */
    private void setOneHandMode(final String mode) {
        mHandler.post(() -> PreferenceManager.getDefaultSharedPreferences(this).edit()
                .putString("pref_one_hand_mode", mode).apply());
    }

    /** The one-hand key and the OneHand macro: on (keys right) or back to the full width. */
    private void toggleOneHandMode() {
        if (canBeOneHanded()) setOneHandMode(isOneHanded() ? "off" : "right");
    }

    /** The width the handle was dragged to; saved once, when the finger lifts, like the mode. */
    void setOneHandWidth(final int percent) {
        if (percent == Math.round(sKeyboardSettings.oneHandWidth)) return;
        mHandler.post(() -> PreferenceManager.getDefaultSharedPreferences(this).edit()
                .putString("pref_one_hand_width", Float.toString(percent)).apply());
    }

    // ---- Space bar swipe moving the cursor ----

    private void moveCursor(boolean left) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (mPredicting) commitTyped(ic, true);
        int key = left ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
        if (mSelecting || isShiftMod()) {
            sendNavigationKey(key);
        } else {
            sendDownUpKeyEvents(key);
        }
    }

    // ---- Sliding left from Backspace selecting text to delete (pref, off by default) ----

    // How far back a swipe can reach; the finger runs out of keyboard long before
    private static final int DELETE_SWIPE_MAX_CHARS = 2000;
    private int mDeleteSwipeEnd = -1; // the cursor when the swipe started, -1: no swipe
    private int mDeleteSwipeStart;
    private CharSequence mDeleteSwipeText; // the text before mDeleteSwipeEnd
    private boolean mDeleteSwipeWords;

    /**
     * The finger left Backspace sideways. With the swipe on, Backspace deletes when let go
     * or held, not when touched, so nothing is deleted yet.
     * False where text can't be selected: terminals, editors that don't report the cursor,
     * and with Alt or Meta on, which make Backspace a shortcut there.
     */
    boolean startDeleteSwipe() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || isTerminalEditor() || mModAlt || mModMeta) return false;
        if (mPredicting) commitTyped(ic, true);
        ExtractedText et = ic.getExtractedText(new ExtractedTextRequest(), 0);
        CharSequence before = ic.getTextBeforeCursor(DELETE_SWIPE_MAX_CHARS, 0);
        if (et == null || et.selectionStart < 0 || before == null) return false;
        mDeleteSwipeEnd = et.startOffset + Math.min(et.selectionStart, et.selectionEnd);
        mDeleteSwipeStart = mDeleteSwipeEnd;
        mDeleteSwipeText = before;
        // Ctrl+Backspace deletes a word, so with Ctrl the swipe goes by words too
        mDeleteSwipeWords = mModCtrl || "words".equals(sKeyboardSettings.deleteSwipe);
        return true;
    }

    /** Selects steps characters or words before the cursor; 0 puts the cursor back. */
    void updateDeleteSwipe(int steps) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || mDeleteSwipeEnd < 0) return;
        CharSequence text = mDeleteSwipeText;
        int pos = text.length();
        for (int i = 0; i < steps && pos > 0; i++) {
            if (!mDeleteSwipeWords) {
                pos -= Character.charCount(Character.codePointBefore(text, pos));
                continue;
            }
            // A word: the spaces before it, then a run of letters and digits or of other signs
            while (pos > 0 && Character.isWhitespace(text.charAt(pos - 1))) pos--;
            if (pos == 0) break;
            boolean letters = Character.isLetterOrDigit(Character.codePointBefore(text, pos));
            while (pos > 0) {
                int c = Character.codePointBefore(text, pos);
                if (Character.isWhitespace(c) || Character.isLetterOrDigit(c) != letters) break;
                pos -= Character.charCount(c);
            }
        }
        int start = mDeleteSwipeEnd - (text.length() - pos);
        if (start == mDeleteSwipeStart) return;
        mDeleteSwipeStart = start;
        ic.setSelection(start, mDeleteSwipeEnd);
    }

    /** The finger is lifted: deletes the selected text, or just leaves the cursor where it was. */
    void finishDeleteSwipe(boolean delete) {
        InputConnection ic = getCurrentInputConnection();
        int start = mDeleteSwipeStart, end = mDeleteSwipeEnd;
        mDeleteSwipeEnd = -1;
        mDeleteSwipeText = null;
        if (ic == null || end < 0) return;
        ic.beginBatchEdit();
        ic.setSelection(end, end);
        if (delete && start < end) {
            ic.deleteSurroundingText(end - start, 0);
            TextEntryState.reset();
        }
        ic.endBatchEdit();
    }

    // ---- Row of the user's own keys and text macros (pref, off by default) ----

    private LinearLayout mMacroRow;
    private final List<TextView> mMacroCtrlViews = new ArrayList<>();
    private final List<TextView> mMacroAltViews = new ArrayList<>();

    private static final int MACRO_CTRL = 1;
    private static final int MACRO_ALT = 2;

    // Named keys that run an editor or keyboard command instead of sending a key code
    private static final int MACRO_COPY = 1;
    private static final int MACRO_CUT = 2;
    private static final int MACRO_PASTE = 3;
    private static final int MACRO_SELECT_ALL = 4;
    private static final int MACRO_SELECT_WORD = 5;
    private static final int MACRO_UNDO = 6;
    private static final int MACRO_REDO = 7;
    private static final int MACRO_CLIPBOARD = 8;
    private static final int MACRO_EMOJI = 9;
    private static final int MACRO_VOICE = 10;
    private static final int MACRO_ONE_HAND = 11;
    private static final int MACRO_DATE = 12;
    private static final int MACRO_TIME = 13;
    private static final int MACRO_DATE_TIME = 14;
    private static final int MACRO_PLAY = 15;
    private static final int MACRO_NEXT = 16;
    private static final int MACRO_PREV = 17;
    private static final int MACRO_VOL_UP = 18;
    private static final int MACRO_VOL_DOWN = 19;
    private static final int MACRO_MUTE = 20;
    private static final int MACRO_PASTE_PLAIN = 21;

    /** One key of the row: a key code, a modifier (alone or with a key), or text to type. */
    static final class MacroKey {
        String label;
        int code;       // key code to send, 0 for none
        int modifier;   // MACRO_CTRL or MACRO_ALT: toggled alone, or held for the code
        String text;    // typed as is
        boolean repeat; // repeats while held: arrows and deleting
        int action;     // MACRO_COPY...: a command, 0 for none
        String format;  // Date, Time, DateTime: the user's SimpleDateFormat pattern, or null
        int icon;       // drawn in place of the label, like the same key on the keyboard
    }

    // "quoted text", Date:"d MMMM yyyy" (a format with spaces), or a word
    private static final Pattern MACRO_TOKEN = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\""
            + "|((?i:date|time|datetime):\"(?:[^\"\\\\]|\\\\.)*\")(?=\\s|$)|(\\S+)");

    /**
     * Parses the row's definition: keys by name (Esc, Tab, Ctrl, Alt, Up, F5, Copy, Emoji,
     * Date:yyyy-MM-dd...), Ctrl+C or Alt+F style combinations, single characters, and
     * "quoted text" typed as is.
     */
    static List<MacroKey> parseMacroKeys(String spec) {
        List<MacroKey> keys = new ArrayList<>();
        if (spec == null) return keys;
        Matcher m = MACRO_TOKEN.matcher(spec);
        while (m.find()) {
            MacroKey k = new MacroKey();
            if (m.group(1) != null) {
                k.text = unescapeMacro(m.group(1));
                if (k.text.isEmpty()) continue;
                k.label = k.text.replace("\n", "⏎").replace("\t", "⇥").trim();
                if (k.label.isEmpty()) k.label = "␣";
                keys.add(k);
                continue;
            }
            String token = m.group(2) != null ? m.group(2) : m.group(3);
            String lower = token.toLowerCase(Locale.ROOT);
            if (lower.length() > 2 && (lower.startsWith("ctrl+") || lower.startsWith("alt+"))) {
                int plus = lower.indexOf('+');
                MacroKey inner = namedMacroKey(token.substring(plus + 1));
                if (inner == null && plus + 2 == token.length()) {
                    inner = new MacroKey();
                    inner.code = Character.toLowerCase(token.charAt(plus + 1));
                    inner.label = String.valueOf(Character.toUpperCase(token.charAt(plus + 1)));
                }
                if (inner != null && inner.code != 0 && inner.modifier == 0) {
                    k.modifier = lower.startsWith("ctrl") ? MACRO_CTRL : MACRO_ALT;
                    k.code = inner.code;
                    k.label = (k.modifier == MACRO_CTRL ? "Ctrl+" : "Alt+") + inner.label;
                    keys.add(k);
                    continue;
                }
            }
            MacroKey named = namedMacroKey(token);
            if (named != null) {
                keys.add(named);
            } else if (token.codePointCount(0, token.length()) == 1) {
                k.code = token.codePointAt(0);
                k.label = token;
                keys.add(k);
            } else {
                k.text = token;
                k.label = token;
                keys.add(k);
            }
        }
        return keys;
    }

    private static MacroKey namedMacroKey(String name) {
        MacroKey k = new MacroKey();
        String n = name.toLowerCase(Locale.ROOT);
        int colon = n.indexOf(':');
        if (colon > 0) {
            // Only the date and time keys take something after a colon: their format
            n = n.substring(0, colon);
            if (!n.equals("date") && !n.equals("time") && !n.equals("datetime")) return null;
            String format = name.substring(colon + 1);
            if (format.length() >= 2 && format.startsWith("\"") && format.endsWith("\"")) {
                format = unescapeMacro(format.substring(1, format.length() - 1));
            }
            if (!format.isEmpty()) k.format = format;
        }
        switch (n) {
        case "esc": k.code = LatinKeyboardView.KEYCODE_ESCAPE; k.label = "Esc"; break;
        case "tab": k.code = 9; k.label = "Tab"; break;
        case "enter": k.code = ASCII_ENTER; k.label = "⏎"; break;
        case "space": k.code = ASCII_SPACE; k.label = "␣"; break;
        case "bksp": case "backspace":
            k.code = Keyboard.KEYCODE_DELETE; k.label = "⌫"; k.repeat = true; break;
        case "del": k.code = LatinKeyboardView.KEYCODE_FORWARD_DEL; k.label = "Del"; k.repeat = true; break;
        case "ins": k.code = LatinKeyboardView.KEYCODE_INSERT; k.label = "Ins"; break;
        case "home": k.code = LatinKeyboardView.KEYCODE_HOME; k.label = "Home"; break;
        case "end": k.code = LatinKeyboardView.KEYCODE_END; k.label = "End"; break;
        case "pgup": k.code = LatinKeyboardView.KEYCODE_PAGE_UP; k.label = "PgUp"; break;
        case "pgdn": k.code = LatinKeyboardView.KEYCODE_PAGE_DOWN; k.label = "PgDn"; break;
        case "up": k.code = LatinKeyboardView.KEYCODE_DPAD_UP; k.label = "↑"; k.repeat = true; break;
        case "down": k.code = LatinKeyboardView.KEYCODE_DPAD_DOWN; k.label = "↓"; k.repeat = true; break;
        case "left": k.code = LatinKeyboardView.KEYCODE_DPAD_LEFT; k.label = "←"; k.repeat = true; break;
        case "right": k.code = LatinKeyboardView.KEYCODE_DPAD_RIGHT; k.label = "→"; k.repeat = true; break;
        case "ctrl": k.modifier = MACRO_CTRL; k.label = "Ctrl"; break;
        case "alt": k.modifier = MACRO_ALT; k.label = "Alt"; break;
        case "delword": // Ctrl+Backspace
            k.modifier = MACRO_CTRL; k.code = Keyboard.KEYCODE_DELETE; k.label = "⌫ word"; break;
        case "copy": k.action = MACRO_COPY; k.label = "Copy"; break;
        case "cut": k.action = MACRO_CUT; k.label = "Cut"; break;
        case "paste": k.action = MACRO_PASTE; k.label = "Paste"; break;
        case "pasteplain": k.action = MACRO_PASTE_PLAIN; k.label = "Paste text"; break;
        case "selectall": k.action = MACRO_SELECT_ALL; k.label = "Sel all"; break;
        case "selectword": k.action = MACRO_SELECT_WORD; k.label = "Sel word"; break;
        case "undo": k.action = MACRO_UNDO; k.label = "Undo"; break;
        case "redo": k.action = MACRO_REDO; k.label = "Redo"; break;
        case "clipboard":
            k.action = MACRO_CLIPBOARD; k.label = "Clipboard"; k.icon = R.drawable.sym_keyboard_clipboard;
            break;
        case "emoji":
            k.action = MACRO_EMOJI; k.label = "Emoji"; k.icon = R.drawable.sym_keyboard_emoji; break;
        case "voice":
            k.action = MACRO_VOICE; k.label = "Voice"; k.icon = R.drawable.sym_keyboard_mic; break;
        case "onehand": k.action = MACRO_ONE_HAND; k.label = "One hand"; break;
        case "date": k.action = MACRO_DATE; k.label = "Date"; break;
        case "time": k.action = MACRO_TIME; k.label = "Time"; break;
        case "datetime": k.action = MACRO_DATE_TIME; k.label = "Date time"; break;
        case "play": k.action = MACRO_PLAY; k.label = "Play"; break;
        case "next": k.action = MACRO_NEXT; k.label = "Next"; break;
        case "prev": k.action = MACRO_PREV; k.label = "Prev"; break;
        case "volup": k.action = MACRO_VOL_UP; k.label = "Vol+"; break;
        case "voldown": k.action = MACRO_VOL_DOWN; k.label = "Vol−"; break;
        case "mute": k.action = MACRO_MUTE; k.label = "Mute"; break;
        default:
            if (n.matches("f([1-9]|1[0-2])")) {
                int f = Integer.parseInt(n.substring(1));
                k.code = LatinKeyboardView.KEYCODE_FKEY_F1 - (f - 1);
                k.label = "F" + f;
                break;
            }
            return null;
        }
        return k;
    }

    private static String unescapeMacro(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char e = s.charAt(++i);
                out.append(e == 'n' ? '\n' : e == 't' ? '\t' : e);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private LinearLayout buildMacroRow() {
        List<MacroKey> keys = parseMacroKeys(sKeyboardSettings.macroKeys);
        mMacroCtrlViews.clear();
        mMacroAltViews.clear();
        if (keys.isEmpty()) return null;
        LatinKeyboardView keyboard = mKeyboardSwitcher.getInputView();
        int textColor = keyboard != null ? keyboard.getKeyTextColor() : 0xFFFFFFFF;
        float d = getResources().getDisplayMetrics().density;

        LinearLayout row = new LinearLayout(this);
        row.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                getResources().getDimensionPixelSize(R.dimen.candidate_strip_height)));
        applyStripBackground(row);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        LinearLayout items = new LinearLayout(this);
        items.setOrientation(LinearLayout.HORIZONTAL);
        scroll.addView(items, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        row.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

        for (final MacroKey k : keys) {
            TextView v = new TextView(this);
            v.setText(k.label);
            v.setSingleLine(true);
            v.setGravity(Gravity.CENTER);
            v.setTextColor(textColor);
            v.setTextSize(TypedValue.COMPLEX_UNIT_SP, k.label.length() > 6 ? 14 : 16);
            v.setMinWidth(Math.round(40 * d));
            v.setPadding(Math.round(8 * d), 0, Math.round(8 * d), 0);
            // The content colour marks Ctrl or Alt while on
            android.graphics.drawable.ColorDrawable lit = new android.graphics.drawable.ColorDrawable(0);
            v.setTag(lit);
            v.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf((textColor & 0x00FFFFFF) | 0x33000000),
                    lit, new android.graphics.drawable.ColorDrawable(0xFFFFFFFF)));
            if (k.icon != 0) {
                // Alone on the key: the padding either side centres it in the minimum width
                android.graphics.drawable.Drawable icon = getDrawable(k.icon).mutate();
                icon.setTint(textColor);
                int size = Math.round(24 * d);
                icon.setBounds(0, 0, size, size);
                v.setText("");
                v.setCompoundDrawables(icon, null, null, null);
                v.setContentDescription(k.label);
            }
            v.setOnTouchListener(macroTouch(k));
            if (k.modifier != 0 && k.code == 0) {
                (k.modifier == MACRO_CTRL ? mMacroCtrlViews : mMacroAltViews).add(v);
            }
            items.addView(v, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        }
        mMacroRow = row;
        updateMacroModifiers();
        return row;
    }

    /**
     * Arrows and deleting fire on touch and repeat while held; the rest fire on release,
     * so scrolling a long row types nothing. Feedback comes on touch, like the keys.
     */
    private View.OnTouchListener macroTouch(final MacroKey k) {
        return new View.OnTouchListener() {
            private final Runnable mRepeat = new Runnable() {
                public void run() {
                    onMacroKey(k);
                    mHandler.postDelayed(this, 50);
                }
            };

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.setPressed(true);
                    if (Build.VERSION.SDK_INT >= 21) {
                        v.getBackground().setHotspot(event.getX(), event.getY());
                    }
                    buttonFeedback(k.code);
                    if (k.repeat) {
                        onMacroKey(k);
                        mHandler.postDelayed(mRepeat, 400);
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!k.repeat && v.isPressed()) onMacroKey(k);
                    v.setPressed(false);
                    mHandler.removeCallbacks(mRepeat);
                    return true;
                default: // cancel: the row scrolled
                    v.setPressed(false);
                    mHandler.removeCallbacks(mRepeat);
                    return true;
                }
            }
        };
    }

    private void onMacroKey(MacroKey k) {
        if (k.text != null) {
            onText(k.text);
            return;
        }
        if (k.action != 0) {
            onMacroAction(k);
            return;
        }
        if (k.modifier != 0 && k.code == 0) {
            if (k.modifier == MACRO_CTRL) setModCtrl(!mModCtrl);
            else setModAlt(!mModAlt);
            return;
        }
        if (k.modifier != 0) {
            // Held just for this key, unless it was already on
            boolean wasOn = k.modifier == MACRO_CTRL ? mModCtrl : mModAlt;
            if (k.modifier == MACRO_CTRL) setModCtrl(true);
            else setModAlt(true);
            onKey(k.code, new int[] { k.code }, 0, 0);
            if (!wasOn) {
                if (k.modifier == MACRO_CTRL) setModCtrl(false);
                else setModAlt(false);
            }
            return;
        }
        onKey(k.code, new int[] { k.code }, 0, 0);
    }

    private void onMacroAction(MacroKey k) {
        InputConnection ic = getCurrentInputConnection();
        switch (k.action) {
        case MACRO_CLIPBOARD: toggleClipboardWindow(); return;
        case MACRO_EMOJI: showEmojiPanel(); return;
        case MACRO_VOICE: startVoiceInput(); return;
        case MACRO_ONE_HAND:
            // Like the swipe: not in landscape unless turned on there, and the same key
            // brings the full width back
            toggleOneHandMode();
            return;
        case MACRO_DATE: onText(formatNow(k.format, "yyyy-MM-dd")); return;
        case MACRO_TIME: onText(formatNow(k.format, "HH:mm")); return;
        case MACRO_DATE_TIME: onText(formatNow(k.format, "yyyy-MM-dd HH:mm")); return;
        case MACRO_PLAY: sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); return;
        case MACRO_NEXT: sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT); return;
        case MACRO_PREV: sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS); return;
        case MACRO_VOL_UP: adjustMusicVolume(AudioManager.ADJUST_RAISE); return;
        case MACRO_VOL_DOWN: adjustMusicVolume(AudioManager.ADJUST_LOWER); return;
        case MACRO_MUTE:
            if (Build.VERSION.SDK_INT >= 23) adjustMusicVolume(AudioManager.ADJUST_TOGGLE_MUTE);
            return;
        }
        // The rest edit the text: the word being typed goes in first
        if (ic == null) return;
        commitTyped(ic, true);
        switch (k.action) {
        case MACRO_COPY:
            // Editors that ignore the command get the Copy key, never Ctrl+C (an interrupt
            // in a terminal)
            if (!ic.performContextMenuAction(android.R.id.copy)) {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_COPY);
            }
            break;
        case MACRO_CUT:
            if (!ic.performContextMenuAction(android.R.id.cut)) {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_CUT);
            }
            break;
        case MACRO_PASTE:
            if (!ic.performContextMenuAction(android.R.id.paste)) pasteClipboardText(ic);
            break;
        case MACRO_PASTE_PLAIN:
            // the text alone: no links, styles or other markup the copy carried
            if (Build.VERSION.SDK_INT < 23
                    || !ic.performContextMenuAction(android.R.id.pasteAsPlainText)) {
                pasteClipboardText(ic);
            }
            break;
        case MACRO_SELECT_ALL:
            if (!ic.performContextMenuAction(android.R.id.selectAll) && !isTerminalEditor()) {
                sendCtrlShortcut(ic, KeyEvent.KEYCODE_A, false);
            }
            break;
        case MACRO_SELECT_WORD:
            EditingUtil.Range range = new EditingUtil.Range();
            if (mLastSelectionStart >= 0
                    && !TextUtils.isEmpty(EditingUtil.getWordAtCursor(ic, mWordSeparators, range))) {
                ic.setSelection(mLastSelectionStart - range.charsBefore,
                        mLastSelectionEnd + range.charsAfter);
            }
            break;
        case MACRO_UNDO:
        case MACRO_REDO:
            // Text fields undo from Android 6; web pages and older fields take Ctrl+Z, terminals
            // don't get it at all (it suspends the program there)
            boolean undo = k.action == MACRO_UNDO;
            boolean done = Build.VERSION.SDK_INT >= 23
                    && ic.performContextMenuAction(undo ? android.R.id.undo : android.R.id.redo);
            if (!done && !isTerminalEditor()) sendCtrlShortcut(ic, KeyEvent.KEYCODE_Z, !undo);
            break;
        }
    }

    /** The date or time now in the user's pattern, or the default one when it isn't valid. */
    private static String formatNow(String format, String fallback) {
        java.util.Date now = new java.util.Date();
        if (format != null) {
            try {
                return new java.text.SimpleDateFormat(format, Locale.getDefault()).format(now);
            } catch (IllegalArgumentException e) {
                // not a pattern: the default below
            }
        }
        return new java.text.SimpleDateFormat(fallback, Locale.ROOT).format(now);
    }

    /** Paste in editors without the paste command (terminals): the clip typed as text. */
    private void pasteClipboardText(InputConnection ic) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        CharSequence text = null;
        try {
            android.content.ClipData clip = cm != null ? cm.getPrimaryClip() : null;
            if (clip != null && clip.getItemCount() > 0) text = clip.getItemAt(0).coerceToText(this);
        } catch (SecurityException e) {
            // not the active keyboard
        }
        if (!TextUtils.isEmpty(text)) {
            ic.commitText(text.toString(), 1);  // plain text, without the copy's styles
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_PASTE);
        }
    }

    /** Terminals and SSH clients: Ctrl+A and Ctrl+Z mean something else there. */
    private boolean isTerminalEditor() {
        EditorInfo ei = getCurrentInputEditorInfo();
        // Termux's terminal view (also in Termux:Float, AndroidIDE) may set no-suggestions
        // flags on the null class: only the class tells a terminal
        if (ei == null || (ei.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_NULL
                || isConnectbot()) {
            return true;
        }
        String pkg = getEditorPackageName();
        return pkg.equals("com.termux") || pkg.equals("org.connectbot")
                || pkg.equals("com.sonelli.juicessh") || pkg.equals("jackpal.androidterm")
                || pkg.equals("com.termux.window") || pkg.equals("com.itsaky.androidide");
    }

    private void sendCtrlShortcut(InputConnection ic, int key, boolean shifted) {
        int meta = KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
        if (shifted) meta |= KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON;
        sendKeyDown(ic, KeyEvent.KEYCODE_CTRL_LEFT, meta);
        sendKeyDown(ic, key, meta);
        sendKeyUp(ic, key, meta);
        sendKeyUp(ic, KeyEvent.KEYCODE_CTRL_LEFT, 0);
    }

    /** Play/pause, next and previous for whatever is playing, as headset buttons do. */
    private void sendMediaKey(int key) {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        long now = SystemClock.uptimeMillis();
        am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, key, 0));
        am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, key, 0));
    }

    private void adjustMusicVolume(int direction) {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        try {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);
        } catch (SecurityException e) {
            // Do Not Disturb may refuse it
        }
    }

    /** Ctrl and Alt in the row light up while the modifier is on, like the keys. */
    private void updateMacroModifiers() {
        if (mMacroRow == null) return;
        for (TextView v : mMacroCtrlViews) markMacroModifier(v, mModCtrl);
        for (TextView v : mMacroAltViews) markMacroModifier(v, mModAlt);
    }

    private void markMacroModifier(TextView v, boolean on) {
        int text = v.getCurrentTextColor();
        ((android.graphics.drawable.ColorDrawable) v.getTag())
                .setColor(on ? (text & 0x00FFFFFF) | 0x40000000 : 0);
        v.setTypeface(null, on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    /** Lines the row up with the keys (cutout, one-handed side). */
    private void padMacroRow() {
        LatinKeyboardView keyboard = mKeyboardSwitcher.getInputView();
        if (mMacroRow == null || keyboard == null) return;
        mMacroRow.setPadding(keyboard.getPaddingLeft(), 0, keyboard.getPaddingRight(), 0);
    }

    private LinearLayout mEmojiPanel;

    /** Shows the emoji picker in place of the keys, same height and theme background. */
    private void showEmojiPanel() {
        LatinKeyboardView keyboard = mKeyboardSwitcher.getInputView();
        LinearLayout container = mCandidateViewAndKeyboardView;
        if (keyboard == null || container == null || keyboard.getParent() != container) return;
        if (mEmojiPanel == null || mEmojiPanel.getParent() != container) {
            if (mEmojiPanel != null && mEmojiPanel.getParent() instanceof ViewGroup) {
                ((ViewGroup) mEmojiPanel.getParent()).removeView(mEmojiPanel);
            }
            mEmojiPanel = buildEmojiPanel(keyboard);
            container.addView(mEmojiPanel);
        }
        mEmojiPanel.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, keyboard.getHeight()));
        mEmojiPanel.setPadding(keyboard.getPaddingLeft(), 0, keyboard.getPaddingRight(),
                keyboard.getPaddingBottom());
        keyboard.setVisibility(View.GONE);
        if (mMacroRow != null) mMacroRow.setVisibility(View.GONE);
        mEmojiPanel.setVisibility(View.VISIBLE);
    }

    private void hideEmojiPanel() {
        if (mEmojiPanel == null || mEmojiPanel.getVisibility() != View.VISIBLE) return;
        mEmojiPanel.setVisibility(View.GONE);
        LatinKeyboardView keyboard = mKeyboardSwitcher.getInputView();
        if (keyboard != null) keyboard.setVisibility(View.VISIBLE);
        if (mMacroRow != null) mMacroRow.setVisibility(View.VISIBLE);
    }

    private LinearLayout buildEmojiPanel(LatinKeyboardView keyboard) {
        boolean light = isLightTheme();
        Context ctx = new ContextThemeWrapper(this,
                light ? R.style.HK_EmojiPanel_Light : R.style.HK_EmojiPanel_Dark);
        int textColor = light ? 0xFF1F1F1F : 0xFFE3E3E3;
        float d = getResources().getDisplayMetrics().density;

        LinearLayout panel = new LinearLayout(ctx);
        panel.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.Drawable bg = keyboard.getBackground();
        if (bg != null && bg.getConstantState() != null) {
            panel.setBackground(bg.getConstantState().newDrawable().mutate());
        }

        EmojiPickerView picker = new EmojiPickerView(ctx);
        // The picker's own recent list, which keeps no picks made in incognito
        final RecentEmojiProvider recent = new DefaultRecentEmojiProvider(ctx);
        picker.setRecentEmojiProvider(new RecentEmojiProvider() {
            @Override
            public void recordSelection(String emoji) {
                if (!isIncognito()) recent.recordSelection(emoji);
            }

            @Override
            public Object getRecentEmojiList(
                    kotlin.coroutines.Continuation<? super List<String>> continuation) {
                return recent.getRecentEmojiList(continuation);
            }
        });
        picker.setOnEmojiPickedListener(item -> {
            // On the pick, not the touch: a touch may start scrolling the grid
            buttonFeedback(0);
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.commitText(item.getEmoji(), 1);
            if (sKeyboardSettings.emojiCloseAfterPick) hideEmojiPanel();
        });
        panel.addView(picker, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        android.util.TypedValue ripple = new android.util.TypedValue();
        ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true);
        int pad = (int) (20 * d);

        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView abc = new TextView(ctx);
        abc.setText(R.string.emoji_back_to_keyboard);
        abc.setTextColor(textColor);
        abc.setTextSize(16);
        abc.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        abc.setGravity(Gravity.CENTER);
        abc.setPadding(pad, 0, pad, 0);
        abc.setBackgroundResource(ripple.resourceId);
        abc.setOnClickListener(v -> hideEmojiPanel());
        abc.setOnTouchListener(feedbackOnTouch(0));
        bar.addView(abc, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
        bar.addView(new View(ctx), new LinearLayout.LayoutParams(0, 1, 1f));
        ImageView delete = new ImageView(ctx);
        delete.setImageResource(R.drawable.sym_keyboard_delete);
        delete.setColorFilter(textColor, android.graphics.PorterDuff.Mode.SRC_IN);
        delete.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        delete.setPadding(pad, (int) (10 * d), pad, (int) (10 * d));
        delete.setBackgroundResource(ripple.resourceId);
        delete.setContentDescription("Backspace");
        // KEYCODE_DEL lets the editor delete a whole emoji (surrogate pairs, ZWJ sequences)
        delete.setOnClickListener(v -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL));
        delete.setOnTouchListener(feedbackOnTouch(Keyboard.KEYCODE_DELETE));
        bar.addView(delete, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
        panel.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (48 * d)));
        return panel;
    }

    private ClipboardManager.OnPrimaryClipChangedListener mClipListener;
    private ClipboardWindow mClipboardWindow;

    /** How long after the copy a text is offered in the suggestion strip. */
    private static final long CLIP_OFFER_MS = 60000;
    /** Longest part of the offered text shown in the strip. */
    private static final int CLIP_OFFER_LABEL_LENGTH = 20;
    /** The text last copied while our listener was on, and when. */
    private int mClipCopiedHash;
    private long mClipCopiedAt;
    /** The text offered in the strip now (null for none), its strip item and its clip. */
    private String mClipOfferText;
    private String mClipOfferLabel;
    private long mClipOfferKey;
    /** The clip last shown in the strip: each clip is offered once. */
    private long mClipOfferedKey;
    private final Runnable mClipOfferExpiry = () -> {
        boolean shown = isClipOfferInStrip();
        dropClipOffer();
        if (shown) setNextSuggestions();
    };

    /** Something was copied: notes when, and offers it right away if nothing is being typed. */
    private void onClipCopied(ClipboardManager cm) {
        if (!sKeyboardSettings.clipboardOffer) return;
        CharSequence text = clipText(primaryClip(cm));
        if (text == null) return;
        mClipCopiedHash = text.toString().hashCode();
        mClipCopiedAt = System.currentTimeMillis();
        LatinKeyboardView inputView = mKeyboardSwitcher.getInputView();
        if (!getCurrentInputStarted() || inputView == null || !inputView.isShown()) return;
        checkClipOffer();
        if (mClipOfferText != null && !mPredicting && !TextEntryState.isCorrecting()
                && mCandidateView != null && !mCandidateView.isShowingAddToDictionaryHint()) {
            setNextSuggestions();
        }
    }

    /** What is on the clipboard, or null when there is nothing or it is marked sensitive. */
    private static android.content.ClipData primaryClip(ClipboardManager cm) {
        android.content.ClipData clip;
        try {
            clip = cm != null ? cm.getPrimaryClip() : null;
        } catch (SecurityException e) {
            return null; // not the active keyboard
        }
        if (clip == null || clip.getItemCount() == 0
                || ClipboardHistory.isSensitive(clip.getDescription())) return null;
        return clip;
    }

    /** The clip's text, or null when it has none (a picture, a file) or it is blank. */
    private static CharSequence clipText(android.content.ClipData clip) {
        CharSequence text = clip != null ? clip.getItemAt(0).getText() : null;
        return text == null || TextUtils.getTrimmedLength(text) == 0 ? null : text;
    }

    /**
     * Looks for a text to offer in the suggestion strip: copied less than a minute ago, not
     * offered yet, and not into a password field, in incognito or on the lock screen.
     */
    private void checkClipOffer() {
        if (!sKeyboardSettings.clipboardOffer || mPasswordText || isIncognito()
                || ClipboardHistory.isDeviceLocked(this)) {
            dropClipOffer();
            return;
        }
        android.content.ClipData clip = primaryClip(
                (ClipboardManager) getSystemService(CLIPBOARD_SERVICE));
        CharSequence text = clipText(clip);
        if (text == null) {
            dropClipOffer();
            return;
        }
        int hash = text.toString().hashCode();
        long copiedAt = 0;
        if (mClipCopiedAt > 0 && mClipCopiedHash == hash) {
            copiedAt = mClipCopiedAt; // our listener saw it copied
        } else if (Build.VERSION.SDK_INT >= 26 && clip.getDescription() != null) {
            // ClipDescription.getTimestamp() (API 26): when it was really copied
            copiedAt = clip.getDescription().getTimestamp();
        }
        long age = System.currentTimeMillis() - copiedAt;
        if (copiedAt <= 0 || age < 0 || age >= CLIP_OFFER_MS) {
            dropClipOffer();
            return;
        }
        long key = hash * 31L + copiedAt;
        if (key == mClipOfferedKey || (key == mClipOfferKey && mClipOfferText != null)) return;
        dropClipOffer();
        mClipOfferText = text.toString();
        mClipOfferLabel = clipOfferLabel(mClipOfferText);
        mClipOfferKey = key;
        mHandler.postDelayed(mClipOfferExpiry, CLIP_OFFER_MS - age);
    }

    /** The strip item: a clipboard sign and the start of the text on one line. */
    private static String clipOfferLabel(String text) {
        String line = text.replaceAll("\\s+", " ").trim();
        if (line.codePointCount(0, line.length()) > CLIP_OFFER_LABEL_LENGTH) {
            line = line.substring(0, line.offsetByCodePoints(0, CLIP_OFFER_LABEL_LENGTH)).trim()
                    + "\u2026";
        }
        return "\uD83D\uDCCB " + line; // U+1F4CB clipboard
    }

    private void dropClipOffer() {
        mHandler.removeCallbacks(mClipOfferExpiry);
        mClipOfferText = null;
        mClipOfferLabel = null;
    }

    /** Whether the offer is the first item of the strip now. */
    private boolean isClipOfferInStrip() {
        if (mClipOfferLabel == null || mCandidateView == null) return false;
        List<CharSequence> shown = mCandidateView.getSuggestions();
        return !shown.isEmpty() && shown.get(0) == mClipOfferLabel;
    }

    /** The offered text was tapped: pastes it, and it isn't offered again. */
    private void pasteClipOffer() {
        String text = mClipOfferText;
        dropClipOffer();
        pasteFromClipboardHistory(text);
        setNextSuggestions();
        updateShiftKeyState(getCurrentInputEditorInfo());
    }

    /** The floating clipboard history window: opens it, or closes it when it is open. */
    private void toggleClipboardWindow() {
        if (mClipboardWindow != null && mClipboardWindow.isShowing()) {
            mClipboardWindow.dismiss();
            return;
        }
        LatinKeyboardView keyboard = mKeyboardSwitcher.getInputView();
        if (keyboard == null || keyboard.getWindowToken() == null) return;
        if (ClipboardHistory.isHiddenNow(this)) {
            Toast.makeText(this, R.string.clipboard_locked, Toast.LENGTH_SHORT).show();
            return;
        }
        if (mClipboardWindow == null) mClipboardWindow = new ClipboardWindow(this);
        View inputArea = mCandidateViewAndKeyboardView != null ? mCandidateViewAndKeyboardView : keyboard;
        mClipboardWindow.show(keyboard, inputArea, clipboardStyle());
    }

    /**
     * The clipboard window in the keyboard's colours: the case behind the keys as its title
     * bar, a key colour as its list, the theme accent for pinned entries.
     */
    private ClipboardWindow.Style clipboardStyle() {
        int theme = mKeyboardSwitcher.getThemeLayout();
        Resources res = getResources();
        ClipboardWindow.Style s = ClipboardWindow.Style.plain(isLightTheme());
        int[] own = ownColorTheme(theme);
        boolean you = theme == R.layout.input_google_you_light || theme == R.layout.input_google_you_dark;
        if (you) {
            boolean dark = theme == R.layout.input_google_you_dark;
            s.colors(res, dark ? R.color.google_you_dark_bg : R.color.google_you_light_bg,
                    dark ? R.color.google_you_dark_letter : R.color.google_you_light_letter,
                    dark ? R.color.google_you_dark_text : R.color.google_you_light_text,
                    dark ? R.color.google_you_dark_hint : R.color.google_you_light_hint,
                    dark ? R.color.google_you_dark_accent : R.color.google_you_light_accent);
        } else if (theme == R.layout.input_google_light || theme == R.layout.input_google_dark) {
            boolean dark = theme == R.layout.input_google_dark;
            s.colors(res, dark ? R.color.google_dark_bg : R.color.google_light_bg,
                    dark ? R.color.google_dark_letter : R.color.google_light_letter,
                    dark ? R.color.google_dark_text : R.color.google_light_text,
                    dark ? R.color.google_dark_hint : R.color.google_light_hint,
                    dark ? R.color.google_dark_accent : R.color.google_light_accent);
        } else if (theme == R.layout.input_ios_light || theme == R.layout.input_ios_dark) {
            boolean dark = theme == R.layout.input_ios_dark;
            s.colors(res, dark ? R.color.ios_dark_bg : R.color.ios_light_bg,
                    dark ? R.color.ios_dark_func : R.color.ios_light_letter,
                    dark ? R.color.ios_dark_text : R.color.ios_light_text,
                    dark ? R.color.ios_dark_hint : R.color.ios_light_hint,
                    dark ? R.color.ios_dark_active : R.color.ios_light_active);
            s.radius = 13;
        } else if (theme == R.layout.input_keycap || theme == R.layout.input_keycap_dark) {
            boolean dark = theme == R.layout.input_keycap_dark;
            s.colors(res, dark ? R.color.keycap_dark_bg_top : R.color.keycap_bg_top,
                    dark ? R.color.keycap_dark_letter_pressed : R.color.keycap_letter,
                    dark ? R.color.keycap_dark_text : R.color.keycap_func_text,
                    dark ? R.color.keycap_dark_hint : R.color.keycap_hint,
                    dark ? R.color.keycap_dark_recommended : R.color.keycap_recommended);
            s.outline = s.divider = res.getColor(dark ? R.color.keycap_dark_letter_side
                    : R.color.keycap_letter_side);
            s.radius = 10;
        } else if (theme == R.layout.input_graphite) {
            s.colors(res, R.color.graphite_bg_end, R.color.graphite_bg_center, R.color.graphite_text,
                    R.color.graphite_hint, R.color.graphite_lock_bottom);
            s.outline = res.getColor(R.color.graphite_bg_line);
            s.radius = 8;
        } else if (theme == R.layout.input_material_black) {
            s.colors(res, R.color.key_background_material_black, R.color.key_background_material_black,
                    R.color.key_text_color_material_black, R.color.key_hint_letter_color_material_black,
                    R.color.candidate_recommended);
            s.outline = 0x33FFFFFF;  // black on a dark app would have no edge
        } else if (own != null) {
            s.colors(res, own[OWN_CLIP_BAR], own[OWN_CLIP_SURFACE], own[OWN_CLIP_TEXT],
                    own[OWN_CLIP_SECONDARY], own[OWN_CLIP_ACCENT]);
            s.outline = res.getColor(own[OWN_CLIP_OUTLINE]);
            s.divider = res.getColor(own[OWN_CLIP_DIVIDER]);
            s.radius = res.getInteger(own[OWN_CLIP_RADIUS]);
        }
        // A part of the keyboard: its case behind, the entries as its keys, in the colours
        // the keyboard is drawn with (so every theme matches, the classic ones too)
        LatinKeyboardView keyboard = mKeyboardSwitcher.getInputView();
        if (keyboard != null) {
            int[] c = keyboard.clipboardColors();
            int back = c[0], key = c[1];
            if (Color.alpha(back) == 255 && Color.alpha(key) == 255) {
                // Flat themes draw keys in the case's colour: lift the tiles off it a little
                if (ColorUtils.calculateContrast(key, back) < 1.15) {
                    key = ColorUtils.blendARGB(key, isDark(back) ? Color.WHITE : Color.BLACK,
                            isDark(back) ? 0.08f : 0.06f);
                }
                s.bar = s.surface = back;
                s.key = key;
                s.light = !isDark(key);  // ripples on the tiles
                // each colour checked on what it is drawn on: text, hints and the accent on
                // the tiles, the bar's buttons and the empty list on the case
                s.text = readable(key, 4.5f, c[3], s.text);
                s.secondary = readable(key, 3f, c[4], s.secondary,
                        ColorUtils.blendARGB(s.text, key, 0.35f));
                s.accent = readable(key, 3f, s.accent, s.text);
                s.barText = readable(back, 4.5f, s.text, c[3]);
            }
            float d = res.getDisplayMetrics().density;
            s.keyRadius = Math.max(2, Math.min(14, c[2] / d));
        }
        return s;
    }

    private static boolean isDark(int color) {
        return ColorUtils.calculateLuminance(color) < 0.4;
    }

    /** The first opaque candidate that reads on the background, else black or white. */
    private static int readable(int background, float contrast, int... candidates) {
        for (int c : candidates) {
            if (Color.alpha(c) == 255 && ColorUtils.calculateContrast(c, background) >= contrast) return c;
        }
        return isDark(background) ? Color.WHITE : Color.BLACK;
    }

    private void dismissClipboardWindow() {
        if (mClipboardWindow != null) mClipboardWindow.dismiss();
    }

    /** Pastes a clipboard history entry at the cursor (after the word being typed). */
    void pasteFromClipboardHistory(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitTyped(ic, true);
        ic.commitText(text, 1);
    }

    void editClipboardEntry(long id) {
        Intent intent = new Intent(this, ClipboardEditActivity.class)
                .putExtra(ClipboardEditActivity.EXTRA_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    /**
     * Voice input: switch to an enabled voice typing keyboard (e.g. Google voice typing),
     * which returns here when done, or to the one picked in "Voice input app", or ask the
     * speech recognizer app picked there. Escape Keyboard itself never records audio.
     */
    private void startVoiceInput() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        // A choice that is gone (app removed, keyboard turned off) falls back to Automatic
        String engine = sKeyboardSettings.voiceEngine;
        if (engine.startsWith(VoiceEngines.PREFIX_IME)) {
            if (switchToChosenKeyboard(imm, engine)) return;
        } else if (engine.startsWith(VoiceEngines.PREFIX_RECOGNIZER)) {
            ComponentName recognizer = VoiceEngines.recognizer(this, engine);
            if (recognizer != null && startRecognizer(recognizer)) return;
        }
        for (InputMethodInfo imi : imm.getEnabledInputMethodList()) {
            if (imi.getPackageName().equals(getPackageName())) continue;
            for (InputMethodSubtype subtype : imm.getEnabledInputMethodSubtypeList(imi, true)) {
                if (!"voice".equals(subtype.getMode())) continue;
                switchToKeyboard(imm, imi.getId(), subtype);
                return;
            }
        }
        Toast.makeText(this, R.string.voice_input_not_found, Toast.LENGTH_LONG).show();
        try {
            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (android.content.ActivityNotFoundException e) {
            // nothing to open
        }
    }

    /** Subtype null: the keyboard as it last was, for keyboards with no voice subtype. */
    private void switchToKeyboard(InputMethodManager imm, String id, InputMethodSubtype subtype) {
        if (Build.VERSION.SDK_INT >= 28) {
            if (subtype != null) switchInputMethod(id, subtype);
            else switchInputMethod(id);
        } else if (mToken != null) {
            if (subtype != null) imm.setInputMethodAndSubtype(mToken, id, subtype);
            else imm.setInputMethod(mToken, id);
        }
    }

    /**
     * "ime:<id>[:<subtype hash>]": that keyboard's voice subtype, or the keyboard itself
     * (VoiceEngines.resolveIme). False when it's no longer enabled.
     */
    private boolean switchToChosenKeyboard(InputMethodManager imm, String engine) {
        VoiceEngines.ImeChoice choice = VoiceEngines.resolveIme(this, imm, engine);
        if (choice == null) return false;
        switchToKeyboard(imm, choice.id, choice.subtype);
        return true;
    }

    // Text from a speech recognizer app, typed into the field the mic key was pressed in once
    // that field is back (VoiceRecognitionActivity covers it meanwhile). Static, so the activity
    // never holds the keyboard; used once, and only for a few seconds.
    private static final long VOICE_RESULT_TIMEOUT_MS = 10000;
    private static String sVoiceFieldPackage;
    private static int sVoiceFieldId;
    private static String sVoiceText;
    private static long sVoiceTextUntil;

    private boolean startRecognizer(ComponentName recognizer) {
        EditorInfo editor = getCurrentInputEditorInfo();
        if (editor == null) return false;
        sVoiceFieldPackage = editor.packageName;
        sVoiceFieldId = editor.fieldId;
        sVoiceText = null;
        Intent intent = new Intent(this, VoiceRecognitionActivity.class)
                .putExtra(VoiceRecognitionActivity.EXTRA_RECOGNIZER, recognizer.flattenToString())
                .putExtra(VoiceRecognitionActivity.EXTRA_LANGUAGE,
                        sKeyboardSettings.inputLocale.toLanguageTag())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException e) {
            return false;
        }
        return true;
    }

    /** From VoiceRecognitionActivity: the recognized text, or null when there is none. */
    static void onVoiceResult(String text) {
        sVoiceText = text;
        sVoiceTextUntil = SystemClock.uptimeMillis() + VOICE_RESULT_TIMEOUT_MS;
        if (text == null) sVoiceFieldPackage = null;
    }

    @Override
    public void onStartInput(EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        // The keyboard notification was tapped: the field coming back gets the keyboard
        if (KeyboardNotification.takeShowRequest() && attribute != null
                && attribute.inputType != InputType.TYPE_NULL && Build.VERSION.SDK_INT >= 28) {
            mHandler.postDelayed(() -> requestShowSelf(0), 150);
        }
        if (sVoiceText == null || attribute == null) return;
        if (SystemClock.uptimeMillis() > sVoiceTextUntil) {
            sVoiceText = null;
            sVoiceFieldPackage = null;
            return;
        }
        if (!TextUtils.equals(attribute.packageName, sVoiceFieldPackage)
                || attribute.fieldId != sVoiceFieldId) return;
        final String text = sVoiceText;
        sVoiceText = null;
        sVoiceFieldPackage = null;
        // After the start is done, like typing into the field
        mHandler.post(() -> commitVoiceText(text));
    }

    private void commitVoiceText(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        // Keep it apart from a word right before the cursor
        CharSequence before = ic.getTextBeforeCursor(1, 0);
        if (before != null && before.length() > 0
                && (Character.isLetterOrDigit(before.charAt(0))
                        || ".,;:!?".indexOf(before.charAt(0)) >= 0)) {
            text = " " + text;
        }
        ic.commitText(text, 1);
    }

    /**
     * The keyboard view is recreated when the theme, label scale or settings key
     * changes. Swap the new view into the window's container, otherwise later
     * language switches only update a view that is never shown.
     */
    void onKeyboardViewRecreated(View keyboard) {
        LinearLayout container = mCandidateViewAndKeyboardView;
        if (container == null || keyboard.getParent() == container) return;
        mInputViewStale = true;
        for (int i = container.getChildCount() - 1; i >= 0; i--) {
            if (container.getChildAt(i) instanceof LatinKeyboardBaseView) container.removeViewAt(i);
        }
        if (keyboard.getParent() instanceof ViewGroup) {
            ((ViewGroup) keyboard.getParent()).removeView(keyboard);
        }
        keyboard.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        container.addView(keyboard);
        applyKeysSidePadding(keyboard);
        setupNavBarInsets(keyboard);
        applyTopCorners(keyboard);
        reattachAutofillBar();
        padMacroRow();
        applyCandidateTheme();  // the strip follows a new theme or palette at once
    }

    /**
     * Android 15+ draws the IME window edge-to-edge, so the system navigation bar
     * buttons (back, IME switcher, OEM extras) land on top of the bottom key row.
     * With "nav_bar_space" on, the keyboard view gets bottom padding (its own theme
     * background fills it) so the buttons sit below the keys like in Gboard; with
     * it off, the keyboard keeps the full height and on Android 16+ the IME
     * navigation bar is hidden so nothing overlaps the keys.
     */
    private void setupNavBarInsets(View inputView) {
        if (Build.VERSION.SDK_INT < 35) {
            inputView.setPadding(inputView.getPaddingLeft(), inputView.getPaddingTop(),
                    inputView.getPaddingRight(), bottomLiftPx());
            return;
        }
        inputView.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                // Landscape: the camera cutout (or a side navigation bar) gets the theme
                // background, the keys stay in the safe area as before
                android.graphics.Insets side = insets.getInsets(
                        WindowInsets.Type.displayCutout() | WindowInsets.Type.navigationBars());
                if (mCandidateViewContainer != null) {
                    mCandidateViewContainer.setPadding(side.left, mCandidateViewContainer.getPaddingTop(),
                            side.right, mCandidateViewContainer.getPaddingBottom());
                }
                padAutofillBar(side.left, side.right);
                mStripInsetLeft = side.left;
                mStripInsetRight = side.right;
                int bottom;
                if (mNavBarSpace) {
                    // Ignoring visibility: right after the bar is shown again (setting turned
                    // back on) it is still reported hidden, and the space would stay 0
                    int types = WindowInsets.Type.navigationBars() | WindowInsets.Type.captionBar();
                    bottom = Math.max(insets.getInsets(types).bottom,
                            insets.getInsetsIgnoringVisibility(types).bottom);
                } else {
                    // Our own bar (back, keyboard switch) is hidden, but a navigation bar the
                    // system still shows, like the gesture handle, must not cover the keys.
                    // With the system bar hidden this is 0 and the keys reach the bottom edge
                    bottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
                }
                // The keys beside the camera too (by pref): only a side navigation bar is
                // kept clear; the strip above keeps its words out of the cutout
                if (keysUnderCutout()) {
                    side = insets.getInsets(WindowInsets.Type.navigationBars());
                }
                mSideInsetLeft = side.left;
                mSideInsetRight = side.right;
                bottom += bottomLiftPx();
                v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), bottom);
                applyKeysSidePadding(v);
                padMacroRow();
                return insets;
            }
        });
        inputView.requestApplyInsets();
    }

    /**
     * "Raise above the bottom edge": empty space (the theme's background) under the keys, so a
     * case's rim or the system's swipe from the bottom edge does not get in the way.
     */
    private int bottomLiftPx() {
        float mm = sKeyboardSettings.bottomLiftMm;
        if (mm <= 0) return 0;
        return Math.round(mm / 25.4f * getResources().getDisplayMetrics().ydpi);
    }

    /** The suggestion strip follows the Google themes; other themes keep the original dark strip. */
    private void applyCandidateTheme() {
        if (mCandidateViewContainer == null || mCandidateView == null) return;
        applyStripBackground(mCandidateViewContainer);
        OmarchyPalette palette = mKeyboardSwitcher.getPalette();
        if (palette != null) {
            mCandidateView.setThemeColors(palette.text, palette.accent, palette.text, true);
            return;
        }
        int theme = mKeyboardSwitcher.getThemeLayout();
        Resources res = getResources();
        int[] own = ownColorTheme(theme);
        boolean you = theme == R.layout.input_google_you_light || theme == R.layout.input_google_you_dark;
        if (you || theme == R.layout.input_google_light || theme == R.layout.input_google_dark) {
            boolean dark = theme == R.layout.input_google_dark || theme == R.layout.input_google_you_dark;
            int text = res.getColor(you ? (dark ? R.color.google_you_dark_text : R.color.google_you_light_text)
                    : (dark ? R.color.google_dark_text : R.color.google_light_text));
            int accent = res.getColor(you ? (dark ? R.color.google_you_dark_accent : R.color.google_you_light_accent)
                    : (dark ? R.color.google_dark_accent : R.color.google_light_accent));
            mCandidateView.setThemeColors(text, accent, text, true);
        } else if (theme == R.layout.input_ios_light || theme == R.layout.input_ios_dark) {
            boolean dark = theme == R.layout.input_ios_dark;
            int text = res.getColor(dark ? R.color.ios_dark_text : R.color.ios_light_text);
            mCandidateView.setThemeColors(text, text, text, true);
        } else if (theme == R.layout.input_keycap || theme == R.layout.input_keycap_dark) {
            boolean dark = theme == R.layout.input_keycap_dark;
            int text = res.getColor(dark ? R.color.keycap_dark_text : R.color.keycap_text);
            mCandidateView.setThemeColors(text, res.getColor(dark ? R.color.keycap_dark_recommended
                    : R.color.keycap_recommended), text, true);
        } else if (theme == R.layout.input_graphite) {
            mCandidateView.setThemeColors(res.getColor(R.color.graphite_text),
                    res.getColor(R.color.graphite_candidate_recommended),
                    res.getColor(R.color.graphite_candidate_other), true);
        } else if (own != null) {
            mCandidateView.setThemeColors(res.getColor(own[OWN_STRIP_TEXT]),
                    res.getColor(own[OWN_STRIP_RECOMMENDED]), res.getColor(own[OWN_STRIP_OTHER]), true);
        } else if (mKeyboardSwitcher.getInputView() != null) {
            // Other themes: the strip continues the keyboard's background and label colour
            LatinKeyboardView keyboard = mKeyboardSwitcher.getInputView();
            int text = keyboard.getKeyTextColor();
            int accent = isLightTheme() ? text : res.getColor(R.color.candidate_recommended);
            mCandidateView.setThemeColors(text, accent, text, true);
        } else {
            mCandidateView.setThemeColors(res.getColor(R.color.candidate_normal),
                    res.getColor(R.color.candidate_recommended),
                    res.getColor(R.color.candidate_other), false);
        }
    }

    /** The background of the suggestion strip, also used by the autofill row. */
    private void applyStripBackground(View strip) {
        OmarchyPalette palette = mKeyboardSwitcher.getPalette();
        if (palette != null) {
            strip.setBackgroundColor(palette.background);
            return;
        }
        int theme = mKeyboardSwitcher.getThemeLayout();
        Resources res = getResources();
        int[] own = ownColorTheme(theme);
        boolean you = theme == R.layout.input_google_you_light || theme == R.layout.input_google_you_dark;
        if (you || theme == R.layout.input_google_light || theme == R.layout.input_google_dark) {
            boolean dark = theme == R.layout.input_google_dark || theme == R.layout.input_google_you_dark;
            strip.setBackgroundColor(res.getColor(
                    you ? (dark ? R.color.google_you_dark_bg : R.color.google_you_light_bg)
                    : (dark ? R.color.google_dark_bg : R.color.google_light_bg)));
        } else if (theme == R.layout.input_ios_light || theme == R.layout.input_ios_dark) {
            strip.setBackgroundColor(res.getColor(theme == R.layout.input_ios_dark
                    ? R.color.ios_dark_bg : R.color.ios_light_bg));
        } else if (theme == R.layout.input_keycap || theme == R.layout.input_keycap_dark) {
            strip.setBackgroundColor(res.getColor(theme == R.layout.input_keycap_dark
                    ? R.color.keycap_dark_bg_top : R.color.keycap_bg_top));
        } else if (theme == R.layout.input_graphite) {
            strip.setBackgroundResource(R.drawable.candidate_graphite_background);
        } else if (own != null) {
            strip.setBackgroundResource(own[OWN_STRIP]);
        } else if (mKeyboardSwitcher.getInputView() != null) {
            android.graphics.drawable.Drawable bg = mKeyboardSwitcher.getInputView().getBackground();
            if (bg != null && bg.getConstantState() != null) {
                strip.setBackground(bg.getConstantState().newDrawable().mutate());
            }
        } else {
            strip.setBackgroundResource(R.drawable.keyboard_suggest_strip);
        }
    }

    private boolean isLightTheme() {
        int theme = mKeyboardSwitcher.getThemeLayout();
        int[] own = ownColorTheme(theme);
        if (own != null) return getResources().getBoolean(own[OWN_IS_LIGHT]);
        return theme == R.layout.input_google_light || theme == R.layout.input_google_you_light
                || theme == R.layout.input_material_light || theme == R.layout.input_ios_light
                || theme == R.layout.input_keycap;
    }

    // Themes with all their colours in their own values/colors_P.xml (P = mech, retro or photo),
    // a row per layout, light and dark. The columns are names every such file defines,
    // listed at its top; drawable/candidate_P_background.xml paints P_strip_bg
    private static final int OWN_LAYOUT = 0, OWN_IS_LIGHT = 1, OWN_STRIP = 2, OWN_STRIP_TEXT = 3,
            OWN_STRIP_RECOMMENDED = 4, OWN_STRIP_OTHER = 5, OWN_CLIP_BAR = 6, OWN_CLIP_SURFACE = 7,
            OWN_CLIP_TEXT = 8, OWN_CLIP_SECONDARY = 9, OWN_CLIP_ACCENT = 10, OWN_CLIP_OUTLINE = 11,
            OWN_CLIP_DIVIDER = 12, OWN_CLIP_RADIUS = 13;
    private static final int[][] OWN_COLOR_THEMES = {
        { R.layout.input_mech, R.bool.mech_is_light, R.drawable.candidate_mech_background,
            R.color.mech_strip_text, R.color.mech_strip_recommended, R.color.mech_strip_other,
            R.color.mech_clip_bar, R.color.mech_clip_surface, R.color.mech_clip_text,
            R.color.mech_clip_secondary, R.color.mech_clip_accent, R.color.mech_clip_outline,
            R.color.mech_clip_divider, R.integer.mech_clip_radius },
        { R.layout.input_mech_dark, R.bool.mech_dark_is_light,
            R.drawable.candidate_mech_dark_background, R.color.mech_dark_strip_text,
            R.color.mech_dark_strip_recommended, R.color.mech_dark_strip_other,
            R.color.mech_dark_clip_bar, R.color.mech_dark_clip_surface, R.color.mech_dark_clip_text,
            R.color.mech_dark_clip_secondary, R.color.mech_dark_clip_accent,
            R.color.mech_dark_clip_outline, R.color.mech_dark_clip_divider,
            R.integer.mech_dark_clip_radius },
        { R.layout.input_retro, R.bool.retro_is_light, R.drawable.candidate_retro_background,
            R.color.retro_strip_text, R.color.retro_strip_recommended, R.color.retro_strip_other,
            R.color.retro_clip_bar, R.color.retro_clip_surface, R.color.retro_clip_text,
            R.color.retro_clip_secondary, R.color.retro_clip_accent, R.color.retro_clip_outline,
            R.color.retro_clip_divider, R.integer.retro_clip_radius },
        { R.layout.input_retro_dark, R.bool.retro_dark_is_light,
            R.drawable.candidate_retro_dark_background, R.color.retro_dark_strip_text,
            R.color.retro_dark_strip_recommended, R.color.retro_dark_strip_other,
            R.color.retro_dark_clip_bar, R.color.retro_dark_clip_surface,
            R.color.retro_dark_clip_text, R.color.retro_dark_clip_secondary,
            R.color.retro_dark_clip_accent, R.color.retro_dark_clip_outline,
            R.color.retro_dark_clip_divider, R.integer.retro_dark_clip_radius },
        { R.layout.input_photo, R.bool.photo_is_light, R.drawable.candidate_photo_background,
            R.color.photo_strip_text, R.color.photo_strip_recommended, R.color.photo_strip_other,
            R.color.photo_clip_bar, R.color.photo_clip_surface, R.color.photo_clip_text,
            R.color.photo_clip_secondary, R.color.photo_clip_accent, R.color.photo_clip_outline,
            R.color.photo_clip_divider, R.integer.photo_clip_radius },
    };

    /** The OWN_COLOR_THEMES row of a theme layout, null for the other themes. */
    private static int[] ownColorTheme(int theme) {
        for (int[] row : OWN_COLOR_THEMES) {
            if (row[OWN_LAYOUT] == theme) return row;
        }
        return null;
    }

    /**
     * Android 15+ draws windows edge-to-edge, but the keyboard window still avoided the
     * camera cutout in landscape, leaving a black strip beside it. Let the window cover
     * the cutout; setupNavBarInsets() pads the keys out of it, unless they go beside the
     * camera (pref).
     */
    private void allowWindowUnderCutout() {
        if (Build.VERSION.SDK_INT < 35 || getWindow() == null || getWindow().getWindow() == null) return;
        android.view.Window window = getWindow().getWindow();
        android.view.WindowManager.LayoutParams lp = window.getAttributes();
        if (lp.layoutInDisplayCutoutMode
                != android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS) {
            lp.layoutInDisplayCutoutMode =
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            window.setAttributes(lp);
        }
    }

    private void applyImeNavBarVisibility() {
        if (Build.VERSION.SDK_INT < 30 || getWindow() == null || getWindow().getWindow() == null) return;
        android.view.WindowInsetsController controller =
                getWindow().getWindow().getInsetsController();
        if (controller == null) return;
        // Dark system buttons on light keyboard themes, light ones otherwise
        controller.setSystemBarsAppearance(
                isLightTheme() ? android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS : 0,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        if (Build.VERSION.SDK_INT < 36) return;
        // In the IME window the IME navigation bar is exposed as the caption bar
        if (mNavBarSpace) {
            controller.show(WindowInsets.Type.captionBar());
        } else {
            controller.hide(WindowInsets.Type.captionBar());
        }
    }

    @Override
    public void onWindowShown() {
        super.onWindowShown();
        applyImeNavBarVisibility();
        View keyboard = mKeyboardSwitcher.getInputView();
        if (keyboard != null) keyboard.requestApplyInsets();
    }

    @Override
    public AbstractInputMethodImpl onCreateInputMethodInterface() {
    	return new MyInputMethodImpl();
    }
    
    IBinder mToken;
    public class MyInputMethodImpl extends InputMethodImpl {
    	@Override
    	public void attachToken(IBinder token) {
    		super.attachToken(token);
    		Log.i(TAG, "attachToken " + token);
    		if (mToken == null) {
    			mToken = token;
    		}
    	}
    }
    
    //*//Patched by Pulya Max to fix candidates on new android
    public View createCandidatesView() {
        //Log.i(TAG, "onCreateCandidatesView(), mCandidateViewContainer=" + mCandidateViewContainer);
        //mKeyboardSwitcher.makeKeyboards(true);
        if (mCandidateViewContainer == null) {
            mCandidateViewContainer = (LinearLayout) getLayoutInflater().inflate(
                    R.layout.candidates, null);
            mCandidateView = (CandidateView) mCandidateViewContainer
            .findViewById(R.id.candidates);
            mCandidateView.setPadding(0, 0, 0, 0);
            mCandidateView.setService(this);
            //setCandidatesView(mCandidateViewContainer);
            // The strip is created again each time it shows up
            applyCandidateTheme();
        }
        return mCandidateViewContainer;
    }

    private void removeCandidateViewContainer() {
        //Log.i(TAG, "removeCandidateViewContainer(), mCandidateViewContainer=" + mCandidateViewContainer);
        if (mCandidateViewContainer != null) {
            mCandidateViewContainer.removeAllViews();
            ViewParent parent = mCandidateViewContainer.getParent();
            if (parent != null && parent instanceof ViewGroup) {
                ((ViewGroup) parent).removeView(mCandidateViewContainer);
            }
            mCandidateViewContainer = null;
            mCandidateView = null;
        }
        resetPrediction();
    }

    private void resetPrediction() {
        mComposing.setLength(0);
        mPredicting = false;
        mGestureComposing = false;
        mDeleteCount = 0;
        mJustAddedAutoSpace = false;
    }
    @Override
    public void onStartInputView(EditorInfo attribute, boolean restarting) {
        mSelecting = mSelectingCtrl = false;
        // Shown already for this very field (a rotation rebuilds the view for it): nothing
        // to set up again. Another field while the keyboard stays up (digits, then text)
        // gets its own layout.
        if (mNormalKeyboardShown && isSameEditor(attribute)) return;
        hideEmojiPanel();
        if (mInputViewStale) {
            // Same path as a fresh IME start, which picks up the new theme reliably
            mInputViewStale = false;
            setInputView(onCreateInputView());
        }


        mNormalKeyboardShown=true;
        // Fullscreen mode is decided per editor
        applyTopCorners(mKeyboardSwitcher.getInputView());
        sKeyboardSettings.editorPackageName = attribute.packageName;
        sKeyboardSettings.editorFieldName = attribute.fieldName;
        sKeyboardSettings.editorFieldId = attribute.fieldId;
        sKeyboardSettings.editorInputType = attribute.inputType;
        mEditorImeOptions = attribute.imeOptions;

        Log.i("PCKeyboard", "onStartInputView " + attribute + ", inputType= " + Integer.toHexString(attribute.inputType) + ", restarting=" + restarting);
        LatinKeyboardView inputView = mKeyboardSwitcher.getInputView();
        // In landscape mode, this method gets called without the input view
        // being created.
        if (inputView == null) {
            return;
        }

        if (mRefreshKeyboardRequired) {
            mRefreshKeyboardRequired = false;
            toggleLanguage(true, true,false);
        }
        restoreAppLanguage(attribute.packageName);

        mKeyboardSwitcher.makeKeyboards(false);

        TextEntryState.newSession(this);

        // Most such things we decide below in the switch statement, but we need to know
        // now whether this is a password text field, because we need to know now (before
        // the switch statement) whether we want to enable the voice button.
        mPasswordText = false;
        int variation = attribute.inputType & EditorInfo.TYPE_MASK_VARIATION;
        if (variation == EditorInfo.TYPE_TEXT_VARIATION_PASSWORD
                || variation == EditorInfo.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || variation == 0xe0 /* EditorInfo.TYPE_TEXT_VARIATION_WEB_PASSWORD */
        ) {
            if ((attribute.inputType & EditorInfo.TYPE_MASK_CLASS) == EditorInfo.TYPE_CLASS_TEXT) {
                mPasswordText = true;
            }
        }

        mEnableVoiceButton = shouldShowVoiceButton(attribute);
        final boolean enableVoiceButton = mEnableVoiceButton && mEnableVoice;

        if (mVoiceRecognitionTrigger != null) {
            mVoiceRecognitionTrigger.onStartInputView();
        }
        
        mInputTypeNoAutoCorrect = false;
        mPredictionOnForMode = false;
        mCompletionOn = false;
        mCompletions = null;
        mCompletionsFullText = null;
        mModCtrl = false;
        mModAlt = false;
        mModMeta = false;
        mModFn = false;
        mEnteredText = null;
        mSuggestionForceOn = false;
        mSuggestionForceOff = false;
        mKeyboardModeOverridePortrait = 0;
        mKeyboardModeOverrideLandscape = 0;
        sKeyboardSettings.useExtension = isPortrait() && mExtensionRowPortrait;

        switch (attribute.inputType & EditorInfo.TYPE_MASK_CLASS) {
        case EditorInfo.TYPE_CLASS_NUMBER:
        case EditorInfo.TYPE_CLASS_DATETIME:
            // fall through
            // NOTE: For now, we use the phone keyboard for NUMBER and DATETIME
            // until we get
            // a dedicated number entry keypad.
            // TODO: Use a dedicated number entry keypad here when we get one.
        case EditorInfo.TYPE_CLASS_PHONE:
            mKeyboardSwitcher.setKeyboardMode(KeyboardSwitcher.MODE_PHONE,
                    attribute.imeOptions, enableVoiceButton);
            break;
        case EditorInfo.TYPE_CLASS_TEXT:
            mKeyboardSwitcher.setKeyboardMode(KeyboardSwitcher.MODE_TEXT,
                    attribute.imeOptions, enableVoiceButton);
            // startPrediction();
            mPredictionOnForMode = true;
            // Make sure that passwords are not displayed in candidate view
            if (mPasswordText) {
                mPredictionOnForMode = false;
            }
            if (variation == EditorInfo.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    || variation == EditorInfo.TYPE_TEXT_VARIATION_PERSON_NAME
                    || !mLanguageSwitcher.allowAutoSpace()) {
                mAutoSpace = false;
            } else {
                mAutoSpace = true;
            }
            //*//edited by Maxim Pulya
            if (variation == EditorInfo.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                    variation == EditorInfo.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS )  {
                mPredictionOnForMode = false;
                mKeyboardSwitcher.setKeyboardMode(KeyboardSwitcher.MODE_EMAIL,
                        attribute.imeOptions, enableVoiceButton);
            } else if (variation == EditorInfo.TYPE_TEXT_VARIATION_URI) {
                mPredictionOnForMode = true;
                mKeyboardSwitcher.setKeyboardMode(KeyboardSwitcher.MODE_URL,
                        attribute.imeOptions, enableVoiceButton);
            } else if (variation == EditorInfo.TYPE_TEXT_VARIATION_SHORT_MESSAGE) {
                mKeyboardSwitcher.setKeyboardMode(KeyboardSwitcher.MODE_IM,
                        attribute.imeOptions, enableVoiceButton);
            } else if (variation == EditorInfo.TYPE_TEXT_VARIATION_FILTER) {
                mPredictionOnForMode = true; //*//Pulya max: I enabled prediction there because
                //*// Youtube search bar uses this mode
            } else if (variation == EditorInfo.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT) {
                mKeyboardSwitcher.setKeyboardMode(KeyboardSwitcher.MODE_WEB,
                        attribute.imeOptions, enableVoiceButton);
                // If it's a browser edit field and auto correct is not ON
                // explicitly, then
                // disable auto correction, but keep suggestions on.
                if ((attribute.inputType & EditorInfo.TYPE_TEXT_FLAG_AUTO_CORRECT) == 0) {
                    mInputTypeNoAutoCorrect = true;
                }
            }

            //OLD: If NO_SUGGESTIONS is set, don't do prediction.

            //*//Maxim Pulya: If NO_SUGGESTIONS is set, do prediction because Google Chrome
            //*//authors set this flag to false in search bar
            //*//Gboard also ignores this flag
            if ((attribute.inputType & EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0) {
                //mPredictionOnForMode = false;
                mInputTypeNoAutoCorrect = true;
            }
            // If it's not multiline and the autoCorrect flag is not set, then
            // don't correct
            if ((attribute.inputType & EditorInfo.TYPE_TEXT_FLAG_AUTO_CORRECT) == 0
                    && (attribute.inputType & EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE) == 0) {
                mInputTypeNoAutoCorrect = true;
            }
            //*//Max Pulya: What?
            if ((attribute.inputType & EditorInfo.TYPE_TEXT_FLAG_AUTO_COMPLETE) != 0) {
                mPredictionOnForMode = false;
                mCompletionOn = isFullscreenMode();
            }
            break;
        default:
            mKeyboardSwitcher.setKeyboardMode(KeyboardSwitcher.MODE_TEXT,
                    attribute.imeOptions, enableVoiceButton);
        }
        inputView.closing();
        resetPrediction();
        loadSettings();
        updateShiftKeyState(attribute);

        mPredictionOnPref = (mCorrectionMode > 0 || mShowSuggestions);
        checkClipOffer();
        setCandidatesViewShownInternal(isCandidateStripVisible()
                || mCompletionOn, false /* needsInputViewShown */);
        updateSuggestions();

        // If the dictionary is not big enough, don't auto correct
        mHasDictionary = mSuggest.hasMainDictionary();

        updateCorrectionMode();

        inputView.setPreviewEnabled(mPopupOn);
        inputView.setProximityCorrectionEnabled(true);
        // If we just entered a text field, maybe it has some old text that
        // requires correction
        checkReCorrectionOnStart();

        if (sKeyboardSettings.gestureTyping) {
            mGestureEngine.setLanguage(mLanguageSwitcher.getInputLanguage());
            updateGestureWords();
        }


    }

    private boolean shouldShowVoiceButton(EditorInfo attribute) {
        // TODO Auto-generated method stub
        return true;
    }

    private void checkReCorrectionOnStart() {
        if (mReCorrectionEnabled && isPredictionOn()) {
            // First get the cursor position. This is required by
            // setOldSuggestions(), so that
            // it can pass the correct range to setComposingRegion(). At this
            // point, we don't
            // have valid values for mLastSelectionStart/Stop because
            // onUpdateSelection() has
            // not been called yet.
            InputConnection ic = getCurrentInputConnection();
            if (ic == null)
                return;
            ExtractedTextRequest etr = new ExtractedTextRequest();
            etr.token = 0; // anything is fine here
            ExtractedText et = ic.getExtractedText(etr, 0);
            if (et == null)
                return;

            mLastSelectionStart = et.startOffset + et.selectionStart;
            mLastSelectionEnd = et.startOffset + et.selectionEnd;

            // Then look for possible corrections in a delayed fashion
            if (!TextUtils.isEmpty(et.text) && isCursorTouchingWord()) {
                postUpdateOldSuggestions();
            }
        }
    }

    @Override
    public void onFinishInput() {
        super.onFinishInput();
        mSelecting = mSelectingCtrl = false;
        mGestureComposing = false;
        mDeleteSwipeEnd = -1; // a swipe going on belongs to the old editor
        mDeleteSwipeText = null;

        onAutoCompletionStateChanged(false);

        if (mKeyboardSwitcher.getInputView() != null)
            mKeyboardSwitcher.getInputView().closing();
        if (mAutoDictionary != null)
            mAutoDictionary.flushPendingWrites();
        if (mUserBigramDictionary != null)
            mUserBigramDictionary.flushPendingWrites();
        mAutofillGeneration++;
        hideAutofill();
        mNormalKeyboardShown=false;
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
        super.onFinishInputView(finishingInput);
        mKeyboardSwitcher.applyPendingPalette();
        hideEmojiPanel();
        dismissClipboardWindow();
        dropClipOffer(); // not shown yet: looked at again in the next field
        mAutofillGeneration++;
        hideAutofill();
        // Remove penging messages related to update suggestions
        mHandler.removeMessages(MSG_UPDATE_SUGGESTIONS);
        mHandler.removeMessages(MSG_UPDATE_OLD_SUGGESTIONS);
        mNormalKeyboardShown=false;
    }

    @Override
    public void onUpdateExtractedText(int token, ExtractedText text) {
        super.onUpdateExtractedText(token, text);
        InputConnection ic = getCurrentInputConnection();
    }

    @Override
    public void onUpdateSelection(int oldSelStart, int oldSelEnd,
            int newSelStart, int newSelEnd, int candidatesStart,
            int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd,
                candidatesStart, candidatesEnd);

        // If the current selection in the text view changes, we should
        // clear whatever candidate text we have.
        if ((((mComposing.length() > 0 && mPredicting))
                && (newSelStart != candidatesEnd || newSelEnd != candidatesEnd) && mLastSelectionStart != newSelStart)) {
            mComposing.setLength(0);
            mPredicting = false;
            mGestureComposing = false;
            postUpdateSuggestions();
            TextEntryState.reset();
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) {
                ic.finishComposingText();
            }
        } else if (!mPredicting && !mJustAccepted) {
            switch (TextEntryState.getState()) {
            case ACCEPTED_DEFAULT:
                TextEntryState.reset();
                // fall through
            case SPACE_AFTER_PICKED:
                mJustAddedAutoSpace = false; // The user moved the cursor.
                break;
            }
        }
        mJustAccepted = false;
        postUpdateShiftKeyState();

        // Make a note of the cursor position
        mLastSelectionStart = newSelStart;
        mLastSelectionEnd = newSelEnd;

        if (mReCorrectionEnabled) {
            // Don't look for corrections if the keyboard is not visible
            if (mKeyboardSwitcher != null
                    && mKeyboardSwitcher.getInputView() != null
                    && mKeyboardSwitcher.getInputView().isShown()) {
                // Check if we should go in or out of correction mode.
                if (isPredictionOn()
                        && mJustRevertedSeparator == null
                        && (candidatesStart == candidatesEnd
                                || newSelStart != oldSelStart || TextEntryState
                                .isCorrecting())
                        && (newSelStart < newSelEnd - 1 || (!mPredicting))) {
                    if (isCursorTouchingWord()
                            || mLastSelectionStart < mLastSelectionEnd) {
                        postUpdateOldSuggestions();
                    } else {
                        abortCorrection(false);
                        // Show the punctuation suggestions list if the current
                        // one is not
                        // and if not showing "Touch again to save".
                        if (mCandidateView != null
                                && !mSuggestPuncList.equals(mCandidateView
                                        .getSuggestions())
                                && !mCandidateView
                                        .isShowingAddToDictionaryHint()) {
                            setNextSuggestions();
                        }
                    }
                }
            }
        }
    }
    //TODO REMOVE THIS USELESS CODE BECAUSE CANDIDATES VIEW IS REMOVED
    /**
     * This is called when the user has clicked on the extracted text view, when
     * running in fullscreen mode. The default implementation hides the
     * candidates view when this happens, but only if the extracted text editor
     * has a vertical scroll bar because its text doesn't fit. Here we override
     * the behavior due to the possibility that a re-correction could cause the
     * candidate strip to disappear and re-appear.
     */
    @Override
    public void onExtractedTextClicked() {
        if (mReCorrectionEnabled && isPredictionOn())
            return;

        super.onExtractedTextClicked();
    }

    /**
     * This is called when the user has performed a cursor movement in the
     * extracted text view, when it is running in fullscreen mode. The default
     * implementation hides the candidates view when a vertical movement
     * happens, but only if the extracted text editor has a vertical scroll bar
     * because its text doesn't fit. Here we override the behavior due to the
     * possibility that a re-correction could cause the candidate strip to
     * disappear and re-appear.
     */
    @Override
    public void onExtractedCursorMovement(int dx, int dy) {
        if (mReCorrectionEnabled && isPredictionOn())
            return;

        super.onExtractedCursorMovement(dx, dy);
    }

    @Override
    public void hideWindow() {
        onAutoCompletionStateChanged(false);
        dismissClipboardWindow();

        if (mOptionsDialog != null && mOptionsDialog.isShowing()) {
            mOptionsDialog.dismiss();
            mOptionsDialog = null;
        }
        mWordToSuggestions.clear();
        mWordHistory.clear();
        super.hideWindow();
        TextEntryState.endSession();
    }

    //*//Code below not used
    @Override
    public void onDisplayCompletions(CompletionInfo[] completions) {
        if (mCompletionOn) {
            mCompletions = completions;
            if (completions == null) {
                clearSuggestions();
                return;
            }

            List<CharSequence> stringList = new ArrayList<CharSequence>();
            for (int i = 0; i < (completions != null ? completions.length : 0); i++) {
                CompletionInfo ci = completions[i];
                if (ci != null)
                    stringList.add(ci.getText());
            }
            // When in fullscreen mode, show completions generated by the
            // application
            setSuggestions(stringList, true, true, true);
            mBestWord = null;
            setCandidatesViewShown(true);
        }
    }

    //*// Edited by Maxim Pulya to fix candidates view
    private void setCandidatesViewShownInternal(boolean shown,
            boolean needsInputViewShown) {
//        Log.i(TAG, "setCandidatesViewShownInternal(" + shown + ", " + needsInputViewShown +
//                " mCompletionOn=" + mCompletionOn +
//                " mPredictionOnForMode=" + mPredictionOnForMode +
//                " mPredictionOnPref=" + mPredictionOnPref +
//                " mPredicting=" + mPredicting
//                );
        // TODO: Remove this if we support candidates with hard keyboard
        boolean visible = shown
        && onEvaluateInputViewShown()
        && mKeyboardSwitcher.getInputView() != null
        && isCandidateStripVisible()
        && (needsInputViewShown
                ? mKeyboardSwitcher.getInputView().isShown()
                        : true);
        if (visible) {
            if (mCandidateViewContainer == null) {
                mCandidateViewAndKeyboardView.addView(createCandidatesView(),0);
                if (isAutofillShown()) mCandidateViewContainer.setVisibility(View.GONE);
                setNextSuggestions();
            }
        } else {
            if (mCandidateViewContainer != null) {
                mCandidateViewAndKeyboardView.removeView(mCandidateViewContainer);
                removeCandidateViewContainer();
                commitTyped(getCurrentInputConnection(), true);
            }
        }
        //super.setCandidatesViewShown(visible);
    }

    @Override
    public void onFinishCandidatesView(boolean finishingInput) {
        //Log.i(TAG, "onFinishCandidatesView(), mCandidateViewContainer=" + mCandidateViewContainer);
        super.onFinishCandidatesView(finishingInput);
        if (mCandidateViewContainer != null) {
            removeCandidateViewContainer();
        }
    }

    @Override
    public boolean onEvaluateInputViewShown() {
    	boolean parent = super.onEvaluateInputViewShown();
    	boolean wanted = mForceKeyboardOn || parent;
    	//Log.i(TAG, "OnEvaluateInputViewShown, parent=" + parent + " + " wanted=" + wanted);
    	return wanted;
    }
    
    @Override
    public void setCandidatesViewShown(boolean shown) {
        setCandidatesViewShownInternal(shown, true /* needsInputViewShown */);
    }

    @Override
    public void onComputeInsets(InputMethodService.Insets outInsets) {
        super.onComputeInsets(outInsets);
        if (!isFullscreenMode()) {
            outInsets.contentTopInsets = outInsets.visibleTopInsets;
        }
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float displayHeight = dm.heightPixels;
        // If the display is more than X inches high, don't go to fullscreen
        // mode
        float dimen = getResources().getDimension(
                R.dimen.max_height_for_fullscreen);
        if (displayHeight > dimen || mFullscreenOverride || isConnectbot()) {
            return false;
        } else {
            return super.onEvaluateFullscreenMode();
        }
    }

    public boolean isKeyboardVisible() {
        return (mKeyboardSwitcher != null
                && mKeyboardSwitcher.getInputView() != null
                && mKeyboardSwitcher.getInputView().isShown());
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
        case KeyEvent.KEYCODE_BACK:
            if (event.getRepeatCount() == 0
                    && mKeyboardSwitcher.getInputView() != null) {
                if (mKeyboardSwitcher.getInputView().handleBack()) {
                    return true;
                }
            }
            break;
        case KeyEvent.KEYCODE_VOLUME_UP:
            if (!mVolUpAction.equals("none") && isKeyboardVisible()) {
                return true;
            }
            break;
        case KeyEvent.KEYCODE_VOLUME_DOWN:
            if (!mVolDownAction.equals("none") && isKeyboardVisible()) {
                return true;
            }
            break;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        switch (keyCode) {
        case KeyEvent.KEYCODE_DPAD_DOWN:
        case KeyEvent.KEYCODE_DPAD_UP:
        case KeyEvent.KEYCODE_DPAD_LEFT:
        case KeyEvent.KEYCODE_DPAD_RIGHT:
            LatinKeyboardView inputView = mKeyboardSwitcher.getInputView();
            // Enable shift key and DPAD to do selections
            if (inputView != null && inputView.isShown()
                    && inputView.getShiftState() == Keyboard.SHIFT_ON) {
                event = new KeyEvent(event.getDownTime(), event.getEventTime(),
                        event.getAction(), event.getKeyCode(), event
                                .getRepeatCount(), event.getDeviceId(), event
                                .getScanCode(), KeyEvent.META_SHIFT_LEFT_ON
                                | KeyEvent.META_SHIFT_ON);
                InputConnection ic = getCurrentInputConnection();
                if (ic != null)
                    ic.sendKeyEvent(event);
                return true;
            }
            break;
        case KeyEvent.KEYCODE_VOLUME_UP:
            if (!mVolUpAction.equals("none") && isKeyboardVisible()) {
                return doSwipeAction(mVolUpAction);
            }
            break;
        case KeyEvent.KEYCODE_VOLUME_DOWN:
            if (!mVolDownAction.equals("none") && isKeyboardVisible()) {
                return doSwipeAction(mVolDownAction);
            }
            break;
        }
        return super.onKeyUp(keyCode, event);
    }

    private void reloadKeyboards() {
        mKeyboardSwitcher.setLanguageSwitcher(mLanguageSwitcher);
        if (mKeyboardSwitcher.getInputView() != null
                && mKeyboardSwitcher.getKeyboardMode() != KeyboardSwitcher.MODE_NONE) {
            mKeyboardSwitcher.setVoiceMode(mEnableVoice && mEnableVoiceButton,
                    mVoiceOnPrimary);
        }
        updateKeyboardOptions();
        mKeyboardSwitcher.makeKeyboards(true);
    }

    private void commitTyped(InputConnection inputConnection, boolean manual) {
        mGestureComposing = false;
        // Punctuation the word only kept at its end ("tomorow." when the app takes the text):
        // the word is corrected as that punctuation would have done without keepAddresses,
        // then the punctuation follows it as typed
        String held = null;
        if (mPredicting && sKeyboardSettings.keepAddresses) {
            held = takeTrailingAddressChars();
            if (held != null && inputConnection != null
                    && mKeyboardSwitcher.getInputView() != null
                    && mAutoCorrectOn && !isAddressWord()
                    && (mJustRevertedSeparator == null
                            || mJustRevertedSeparator.length() == 0
                            || mJustRevertedSeparator.charAt(0) != held.charAt(0))) {
                pickDefaultSuggestion(); // sets mPredicting=false when it picks a word
            }
        }
        if (mPredicting) {
            mPredicting = false;
            if (mComposing.length() > 0) {
                if (inputConnection != null) {
                    inputConnection.commitText(mComposing, 1);
                }
                mCommittedLength = mComposing.length();
                if (manual) {
                    TextEntryState.manualTyped(mComposing);
                } else {
                    TextEntryState.acceptedTyped(mComposing);
                }
                // An address or a path kept whole (keepsAddressChar) is not a word to learn
                if (!hasAddressChar(mComposing,
                        mComposing.length() - addressCharsAtEnd(mComposing))) {
                    addToDictionaries(mComposing,
                            AutoDictionary.FREQUENCY_FOR_TYPED);
                }
            }
            updateSuggestions();
        }
        if (held != null && inputConnection != null) {
            inputConnection.commitText(held, 1);
            // as handleSeparator does: a backspace now deletes the punctuation, not the correction
            for (int i = 0; i < held.length(); ++i) TextEntryState.typedCharacter(held.charAt(i), true);
        }
    }

    private void postUpdateShiftKeyState() {
        // TODO(klausw): disabling, I have no idea what this is supposed to accomplish.
//        //updateShiftKeyState(getCurrentInputEditorInfo());
//
//        // FIXME: why the delay?
//        mHandler.removeMessages(MSG_UPDATE_SHIFT_STATE);
//        // TODO: Should remove this 300ms delay?
//        mHandler.sendMessageDelayed(mHandler
//                .obtainMessage(MSG_UPDATE_SHIFT_STATE), 300);
    }

    public void updateShiftKeyState(EditorInfo attr) {
        if (mSelecting) return; // the cursor moved because of the selection itself
        InputConnection ic = getCurrentInputConnection();
        if (ic != null && attr != null && mKeyboardSwitcher.isAlphabetMode()) {
            int oldState = getShiftState();
            boolean isShifted = mShiftKeyState.isChording();
            boolean isCapsLock = (oldState == Keyboard.SHIFT_CAPS_LOCKED || oldState == Keyboard.SHIFT_LOCKED);
            boolean isCaps = isCapsLock || getCursorCapsMode(ic, attr) != 0;
            //Log.i(TAG, "updateShiftKeyState isShifted=" + isShifted + " isCaps=" + isCaps + " isMomentary=" + mShiftKeyState.isMomentary() + " cursorCaps=" + getCursorCapsMode(ic, attr));
            int newState = Keyboard.SHIFT_OFF;
            if (isShifted) {
                newState = (mSavedShiftState == Keyboard.SHIFT_LOCKED) ? Keyboard.SHIFT_CAPS : Keyboard.SHIFT_ON;
            } else if (isCaps) {
                newState = isCapsLock ? getCapsOrShiftLockState() : Keyboard.SHIFT_CAPS;
            }
            //Log.i(TAG, "updateShiftKeyState " + oldState + " -> " + newState);
            mKeyboardSwitcher.setShiftState(newState);
        }
        if (ic != null) {
            // Clear modifiers other than shift, to avoid them getting stuck
            int states = 
                KeyEvent.META_FUNCTION_ON
                | KeyEvent.META_ALT_MASK
                | KeyEvent.META_CTRL_MASK
                | KeyEvent.META_META_MASK
                | KeyEvent.META_SYM_ON;
            ic.clearMetaKeyStates(states);
        }
    }

    private int getShiftState() {
        if (mKeyboardSwitcher != null) {
            LatinKeyboardView view = mKeyboardSwitcher.getInputView();
            if (view != null) {
                return view.getShiftState();
            }
        }
        return Keyboard.SHIFT_OFF;
    }

    private boolean isShiftCapsMode() {
        if (mKeyboardSwitcher != null) {
            LatinKeyboardView view = mKeyboardSwitcher.getInputView();
            if (view != null) {
                return view.isShiftCaps();
            }
        }
        return false;
    }

    private int getCursorCapsMode(InputConnection ic, EditorInfo attr) {
        int caps = 0;
        EditorInfo ei = getCurrentInputEditorInfo();
        if (mAutoCapActive && ei != null && ei.inputType != EditorInfo.TYPE_NULL) {
            caps = ic.getCursorCapsMode(attr.inputType);
            if (caps == 0 && wantsSentenceCapsAnyway(attr.inputType)) {
                // Plain text fields that ask for no capitalization at all (many apps, our own
                // test field) still get a capital after ". " — but not at the start of the field,
                // which may be a name or a login
                CharSequence before = ic.getTextBeforeCursor(1, 0);
                if (before != null && before.length() > 0) {
                    caps = ic.getCursorCapsMode(InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
                }
            }
        }
        return caps;
    }

    private static boolean wantsSentenceCapsAnyway(int inputType) {
        if ((inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
        if ((inputType & (InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_CAP_WORDS
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)) != 0) return false;
        switch (inputType & InputType.TYPE_MASK_VARIATION) {
            case InputType.TYPE_TEXT_VARIATION_NORMAL:
            case InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE:
            case InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE:
            case InputType.TYPE_TEXT_VARIATION_EMAIL_SUBJECT:
                return true;
            default:
                return false;
        }
    }

    private void swapPunctuationAndSpace() {
        final InputConnection ic = getCurrentInputConnection();
        if (ic == null)
            return;
        CharSequence lastTwo = ic.getTextBeforeCursor(2, 0);
        if (lastTwo != null && lastTwo.length() == 2
                && lastTwo.charAt(0) == ASCII_SPACE
                && isSentenceSeparator(lastTwo.charAt(1))) {
            ic.beginBatchEdit();
            ic.deleteSurroundingText(2, 0);
            ic.commitText(lastTwo.charAt(1) + " ", 1);
            ic.endBatchEdit();
            updateShiftKeyState(getCurrentInputEditorInfo());
            mJustAddedAutoSpace = true;
        }
    }

    private void reswapPeriodAndSpace() {
        final InputConnection ic = getCurrentInputConnection();
        if (ic == null)
            return;
        CharSequence lastThree = ic.getTextBeforeCursor(3, 0);
        if (lastThree != null && lastThree.length() == 3
                && lastThree.charAt(0) == ASCII_PERIOD
                && lastThree.charAt(1) == ASCII_SPACE
                && lastThree.charAt(2) == ASCII_PERIOD) {
            ic.beginBatchEdit();
            ic.deleteSurroundingText(3, 0);
            ic.commitText(" ..", 1);
            ic.endBatchEdit();
            updateShiftKeyState(getCurrentInputEditorInfo());
        }
    }

    private void doubleSpace() {
        // if (!mAutoPunctuate) return;
        if (mCorrectionMode == Suggest.CORRECTION_NONE
                || !sKeyboardSettings.doubleSpacePeriod)
            return;
        final InputConnection ic = getCurrentInputConnection();
        if (ic == null)
            return;
        CharSequence lastThree = ic.getTextBeforeCursor(3, 0);
        if (lastThree != null && lastThree.length() == 3
                && Character.isLetterOrDigit(lastThree.charAt(0))
                && lastThree.charAt(1) == ASCII_SPACE
                && lastThree.charAt(2) == ASCII_SPACE) {
            ic.beginBatchEdit();
            ic.deleteSurroundingText(2, 0);
            ic.commitText(". ", 1);
            ic.endBatchEdit();
            updateShiftKeyState(getCurrentInputEditorInfo());
            mJustAddedAutoSpace = true;
        }
    }

    private void maybeRemovePreviousPeriod(CharSequence text) {
        final InputConnection ic = getCurrentInputConnection();
        if (ic == null || text.length() == 0)
            return;

        // When the text's first character is '.', remove the previous period
        // if there is one.
        CharSequence lastOne = ic.getTextBeforeCursor(1, 0);
        if (lastOne != null && lastOne.length() == 1
                && lastOne.charAt(0) == ASCII_PERIOD
                && text.charAt(0) == ASCII_PERIOD) {
            ic.deleteSurroundingText(1, 0);
        }
    }

    private void removeTrailingSpace() {
        final InputConnection ic = getCurrentInputConnection();
        if (ic == null)
            return;

        CharSequence lastOne = ic.getTextBeforeCursor(1, 0);
        if (lastOne != null && lastOne.length() == 1
                && lastOne.charAt(0) == ASCII_SPACE) {
            ic.deleteSurroundingText(1, 0);
        }
    }

    public boolean addWordToDictionary(String word) {
        if (word.equals(mClipOfferLabel)) return false; // long press on the copied text
        mUserDictionary.addWord(word, 128);
        // Suggestion strip should be updated after the operation of adding word
        // to the
        // user dictionary
        postUpdateSuggestions();
        return true;
    }

    private boolean isAlphabet(int code) {
        if (Character.isLetter(code)) {
            return true;
        } else {
            return false;
        }
    }

    private void showInputMethodPicker() {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .showInputMethodPicker();
    }

    private void onOptionKeyPressed() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            // Input method selector is available as a button in the soft key area, so just launch
            // HK settings directly. This also works around the alert dialog being clipped
            // in Android O.
            Intent intent = new Intent(this, LatinIMESettings.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } else {
            // Show an options menu with choices to change input method or open HK settings.
            if (!isShowingOptionDialog()) {
                 showOptionsMenu();
            }
        }
    }

    private void onOptionKeyLongPressed() {
        if (!isShowingOptionDialog()) {
            showInputMethodPicker();
        }
    }

    private boolean isShowingOptionDialog() {
        return mOptionsDialog != null && mOptionsDialog.isShowing();
    }
    private String getEditorPackageName(){ //*//Refactored by Maxim Pulya
        EditorInfo ei = getCurrentInputEditorInfo();
        String pkg = null;
        if (ei!=null) pkg=ei.packageName;
        if (pkg==null)pkg="";
        return pkg;
    }
    private boolean isConnectbot() {
        String pkg = getEditorPackageName();
        return ((pkg.equalsIgnoreCase("org.connectbot")
            || pkg.equalsIgnoreCase("org.woltage.irssiconnectbot")
            || pkg.equalsIgnoreCase("com.pslib.connectbot")
            || pkg.equalsIgnoreCase("sk.vx.connectbot")
        ) && getCurrentInputEditorInfo().inputType == 0); // FIXME
    }


    private int getMetaState(boolean shifted) {
        int meta = 0;
        if (shifted) meta |= KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON;
        if (mModCtrl) meta |= KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
        if (mModAlt) meta |= KeyEvent.META_ALT_ON | KeyEvent.META_ALT_LEFT_ON;
        if (mModMeta) meta |= KeyEvent.META_META_ON | KeyEvent.META_META_LEFT_ON;
        return meta;
    }

    private void sendKeyDown(InputConnection ic, int key, int meta) {
        long now = System.currentTimeMillis();
        if (ic != null) ic.sendKeyEvent(new KeyEvent(
                now, now, KeyEvent.ACTION_DOWN, key, 0, meta));
    }

    private void sendKeyUp(InputConnection ic, int key, int meta) {
        long now = System.currentTimeMillis();
        if (ic != null) ic.sendKeyEvent(new KeyEvent(
                now, now, KeyEvent.ACTION_UP, key, 0, meta));
    }

    private void sendModifiedKeyDownUp(int key, boolean shifted) {
        InputConnection ic = getCurrentInputConnection();
        int meta = getMetaState(shifted);
        sendModifierKeysDown(shifted);
        sendKeyDown(ic, key, meta);
        sendKeyUp(ic, key, meta);
        sendModifierKeysUp(shifted);
    }

    private boolean isShiftMod() {
        if (mShiftKeyState.isChording()) return true;
        if (mKeyboardSwitcher != null) {
            LatinKeyboardView kb = mKeyboardSwitcher.getInputView();
            if (kb != null) return kb.isShiftAll();
        }
        return false;
    }

    private boolean delayChordingCtrlModifier() {
        return sKeyboardSettings.chordingCtrlKey == 0;
    }

    private boolean delayChordingAltModifier() {
        return sKeyboardSettings.chordingAltKey == 0;
    }

    private boolean delayChordingMetaModifier() {
        return sKeyboardSettings.chordingMetaKey == 0;
    }

    private void sendModifiedKeyDownUp(int key) {
        sendModifiedKeyDownUp(key, isShiftMod());
    }

    private void sendShiftKey(InputConnection ic, boolean isDown) {
        int key = KeyEvent.KEYCODE_SHIFT_LEFT;
        int meta = KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON;
        if (isDown) {
            sendKeyDown(ic, key, meta);
        } else {
            sendKeyUp(ic, key, meta);
        }
    }

    private void sendCtrlKey(InputConnection ic, boolean isDown, boolean chording) {
        if (chording && delayChordingCtrlModifier()) return;

        int key = sKeyboardSettings.chordingCtrlKey;
        if (key == 0) key = KeyEvent.KEYCODE_CTRL_LEFT;
        int meta = KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
        if (isDown) {
            sendKeyDown(ic, key, meta);
        } else {
            sendKeyUp(ic, key, meta);
        }
    }

    private void sendAltKey(InputConnection ic, boolean isDown, boolean chording) {
        if (chording && delayChordingAltModifier()) return;

        int key = sKeyboardSettings.chordingAltKey;
        if (key == 0) key = KeyEvent.KEYCODE_ALT_LEFT;
        int meta = KeyEvent.META_ALT_ON | KeyEvent.META_ALT_LEFT_ON;
        if (isDown) {
            sendKeyDown(ic, key, meta);
        } else {
            sendKeyUp(ic, key, meta);
        }
    }

    private void sendMetaKey(InputConnection ic, boolean isDown, boolean chording) {
        if (chording && delayChordingMetaModifier()) return;

        int key = sKeyboardSettings.chordingMetaKey;
        if (key == 0) key = KeyEvent.KEYCODE_META_LEFT;
        int meta = KeyEvent.META_META_ON | KeyEvent.META_META_LEFT_ON;
        if (isDown) {
            sendKeyDown(ic, key, meta);
        } else {
            sendKeyUp(ic, key, meta);
        }
    }

    private void sendModifierKeysDown(boolean shifted) {
        InputConnection ic = getCurrentInputConnection();
        if (shifted) {
            //Log.i(TAG, "send SHIFT down");
            sendShiftKey(ic, true);
        }
        if (mModCtrl && (!mCtrlKeyState.isChording() || delayChordingCtrlModifier())) {
            sendCtrlKey(ic, true, false);
        }
        if (mModAlt && (!mAltKeyState.isChording() || delayChordingAltModifier())) {
            sendAltKey(ic, true, false);
        }
        if (mModMeta && (!mMetaKeyState.isChording() || delayChordingMetaModifier())) {
            sendMetaKey(ic, true, false);
        }
    }

    private void handleModifierKeysUp(boolean shifted, boolean sendKey) {
        InputConnection ic = getCurrentInputConnection();
        if (mModMeta && (!mMetaKeyState.isChording() || delayChordingMetaModifier())) {
            if (sendKey) sendMetaKey(ic, false, false);
            if (!mMetaKeyState.isChording()) setModMeta(false);
        }
        if (mModAlt && (!mAltKeyState.isChording() || delayChordingAltModifier())) {
            if (sendKey) sendAltKey(ic, false, false);
            if (!mAltKeyState.isChording()) setModAlt(false);
        }
        if (mModCtrl && (!mCtrlKeyState.isChording()  || delayChordingCtrlModifier())) {
            if (sendKey) sendCtrlKey(ic, false, false);
            if (!mCtrlKeyState.isChording()) setModCtrl(false);
        }
        if (shifted) {
            //Log.i(TAG, "send SHIFT up");
            if (sendKey) sendShiftKey(ic, false);
            int shiftState = getShiftState();
            if (!(mShiftKeyState.isChording() || shiftState == Keyboard.SHIFT_LOCKED)) {
                resetShift();
            }
        }
    }

    private void sendModifierKeysUp(boolean shifted) {
        handleModifierKeysUp(shifted, true);
    }

    private static boolean isNavigationKey(int primaryCode) {
        switch (primaryCode) {
            case LatinKeyboardView.KEYCODE_DPAD_UP:
            case LatinKeyboardView.KEYCODE_DPAD_DOWN:
            case LatinKeyboardView.KEYCODE_DPAD_LEFT:
            case LatinKeyboardView.KEYCODE_DPAD_RIGHT:
            case LatinKeyboardView.KEYCODE_HOME:
            case LatinKeyboardView.KEYCODE_END:
            case LatinKeyboardView.KEYCODE_PAGE_UP:
            case LatinKeyboardView.KEYCODE_PAGE_DOWN:
                return true;
            default:
                return false;
        }
    }

    /** Keys that leave a selection going: the other modifiers and layout switches. */
    private static boolean keepsSelecting(int primaryCode) {
        return primaryCode == LatinKeyboardView.KEYCODE_CTRL_LEFT
                || primaryCode == LatinKeyboardView.KEYCODE_ALT_LEFT
                || primaryCode == LatinKeyboardView.KEYCODE_META_LEFT
                || primaryCode == LatinKeyboardView.KEYCODE_FN
                || primaryCode == Keyboard.KEYCODE_MODE_CHANGE;
    }

    /**
     * An arrow, Home/End or PgUp/PgDn (Android key code). With a tapped Shift it extends the
     * selection and Shift (and Ctrl, for whole words) stays on for the next one; a held Shift
     * works as before, as does a key without Shift.
     */
    private void sendNavigationKey(int code) {
        boolean shiftTapped = mSelecting
                || (isShiftMod() && !mShiftKeyState.isChording());
        if (!shiftTapped) {
            commitTyped(getCurrentInputConnection(), true);
            sendModifiedKeyDownUp(code);
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        commitTyped(ic, true);
        mSelecting = true;
        if (mModCtrl) mSelectingCtrl = true;
        final boolean ctrl = mModCtrl;
        int meta = getMetaState(true);
        sendModifierKeysDown(true);
        sendKeyDown(ic, code, meta);
        sendKeyUp(ic, code, meta);
        handleModifierKeysUp(false, true); // Ctrl/Alt/Meta up, but not Shift
        sendShiftKey(ic, false);
        if (ctrl && !mModCtrl) setModCtrl(true);
    }

    /**
     * A tapped Shift over text selected in the editor (not with Shift + arrows) turns it to
     * UPPER CASE, then lower case, then Capitalised Words, and keeps it selected, when
     * "Shift changes the case of selected text" is on. Returns false, for Shift to work as
     * usual, when there's nothing selected or the editor (a terminal) doesn't give the text.
     */
    private boolean changeSelectionCase() {
        if (!sKeyboardSettings.shiftChangesCase || mSelecting || mPredicting
                || !mKeyboardSwitcher.isAlphabetMode()
                || mLastSelectionStart == mLastSelectionEnd) return false;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return false;
        CharSequence selected = ic.getSelectedText(0);
        int start = Math.min(mLastSelectionStart, mLastSelectionEnd);
        int end = Math.max(mLastSelectionStart, mLastSelectionEnd);
        // A length that doesn't match means our idea of the selection is out of date
        if (TextUtils.isEmpty(selected) || selected.length() != end - start) return false;
        String text = selected.toString();
        Locale locale = mLanguageSwitcher.getInputLocale();
        if (locale == null) locale = Locale.getDefault();
        String upper = text.toUpperCase(locale);
        String lower = text.toLowerCase(locale);
        if (upper.equals(lower)) return false; // no letters that have a case
        String next;
        if (text.equals(upper)) {
            next = lower;
        } else if (text.equals(lower)) {
            next = capitalizeWords(lower, locale);
            if (next.equals(text)) next = upper; // no word starts with a letter
        } else {
            next = upper;
        }
        // The length may change (German ß -> SS), the selection follows the new text
        ic.beginBatchEdit();
        ic.finishComposingText();
        ic.commitText(next, 1);
        ic.setSelection(start, start + next.length());
        ic.endBatchEdit();
        return true;
    }

    // The first letter of each word in upper case. A letter after an apostrophe in a word
    // (don't, м'ята) or after a digit (3d) doesn't start a new one.
    private static String capitalizeWords(String text, Locale locale) {
        StringBuilder sb = new StringBuilder(text.length());
        boolean inWord = false;
        for (int i = 0; i < text.length(); ) {
            int c = text.codePointAt(i);
            int n = Character.charCount(c);
            if (Character.isLetter(c) && !inWord) {
                sb.append(text.substring(i, i + n).toUpperCase(locale));
            } else {
                sb.appendCodePoint(c);
            }
            // An apostrophe or accent mark goes on with the word it's in ('quoted' still starts one)
            int type = Character.getType(c);
            inWord = Character.isLetterOrDigit(c)
                    || (inWord && (type == Character.NON_SPACING_MARK
                            || type == Character.COMBINING_SPACING_MARK
                            || c == '\'' || c == '\u2019' || c == '\u02BC'));
            i += n;
        }
        return sb.toString();
    }

    private void endSelecting() {
        mSelecting = false;
        if (mSelectingCtrl && mModCtrl && !mCtrlKeyState.isChording()) setModCtrl(false);
        mSelectingCtrl = false;
        if (!mShiftKeyState.isChording()) resetShift();
    }

    private void sendSpecialKey(int code) {
        if (!isConnectbot()) {
            commitTyped(getCurrentInputConnection(), true);
            sendModifiedKeyDownUp(code);
            return;
        }

        // TODO(klausw): properly support xterm sequences for Ctrl/Alt modifiers?
        // See http://slackware.osuosl.org/slackware-12.0/source/l/ncurses/xterm.terminfo
        // and the output of "$ infocmp -1L". Support multiple sets, and optional 
        // true numpad keys?
        if (ESC_SEQUENCES == null) {
            ESC_SEQUENCES = new HashMap<Integer, String>();
            CTRL_SEQUENCES = new HashMap<Integer, Integer>();

            // VT escape sequences without leading Escape
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_HOME, "[1~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_END, "[4~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_PAGE_UP, "[5~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_PAGE_DOWN, "[6~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F1, "OP");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F2, "OQ");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F3, "OR");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F4, "OS");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F5, "[15~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F6, "[17~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F7, "[18~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F8, "[19~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F9, "[20~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F10, "[21~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F11, "[23~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F12, "[24~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FORWARD_DEL, "[3~");
            ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_INSERT, "[2~");

            // Special ConnectBot hack: Ctrl-1 to Ctrl-0 for F1-F10.
            CTRL_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F1, KeyEvent.KEYCODE_1);
            CTRL_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F2, KeyEvent.KEYCODE_2);
            CTRL_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F3, KeyEvent.KEYCODE_3);
            CTRL_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F4, KeyEvent.KEYCODE_4);
            CTRL_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F5, KeyEvent.KEYCODE_5);
            CTRL_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F6, KeyEvent.KEYCODE_6);
            CTRL_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F7, KeyEvent.KEYCODE_7);
            CTRL_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F8, KeyEvent.KEYCODE_8);
            CTRL_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F9, KeyEvent.KEYCODE_9);
            CTRL_SEQUENCES.put(-LatinKeyboardView.KEYCODE_FKEY_F10, KeyEvent.KEYCODE_0);

            // Natively supported by ConnectBot
            // ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_DPAD_UP, "OA");
            // ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_DPAD_DOWN, "OB");
            // ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_DPAD_LEFT, "OD");
            // ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_DPAD_RIGHT, "OC");

            // No VT equivalents?
            // ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_DPAD_CENTER, "");
            // ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_SYSRQ, "");
            // ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_BREAK, "");
            // ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_NUM_LOCK, "");
            // ESC_SEQUENCES.put(-LatinKeyboardView.KEYCODE_SCROLL_LOCK, "");
        }
        InputConnection ic = getCurrentInputConnection();
        Integer ctrlseq = null;
        if (mTabHack) {
            ctrlseq = CTRL_SEQUENCES.get(code);
        }
        String seq = ESC_SEQUENCES.get(code);

        if (ctrlseq != null) {
            if (mModAlt) {
                // send ESC prefix for "Alt"
                ic.commitText(Character.toString((char) 27), 1);
            }
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,
                    KeyEvent.KEYCODE_DPAD_CENTER));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,
                    KeyEvent.KEYCODE_DPAD_CENTER));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,
                    ctrlseq));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,
                    ctrlseq));
        } else if (seq != null) {
            if (mModAlt) {
                // send ESC prefix for "Alt"
                ic.commitText(Character.toString((char) 27), 1);
            }
            // send ESC prefix of escape sequence
            ic.commitText(Character.toString((char) 27), 1);
            ic.commitText(seq, 1);
        } else {
            // send key code, let connectbot handle it
            sendDownUpKeyEvents(code);
        }
        handleModifierKeysUp(false, false);
    }

    private final static int asciiToKeyCode[] = new int[127];
    private final static int KF_MASK = 0xffff;
    private final static int KF_SHIFTABLE = 0x10000;
    private final static int KF_UPPER = 0x20000;
    private final static int KF_LETTER = 0x40000;

    {
        // Include RETURN in this set even though it's not printable.
        // Most other non-printable keys get handled elsewhere.
        asciiToKeyCode['\n'] = KeyEvent.KEYCODE_ENTER | KF_SHIFTABLE;

        // Non-alphanumeric ASCII codes which have their own keys
        // (on some keyboards)
        asciiToKeyCode[' '] = KeyEvent.KEYCODE_SPACE | KF_SHIFTABLE;
        //asciiToKeyCode['!'] = KeyEvent.KEYCODE_;
        //asciiToKeyCode['"'] = KeyEvent.KEYCODE_;
        asciiToKeyCode['#'] = KeyEvent.KEYCODE_POUND;
        //asciiToKeyCode['$'] = KeyEvent.KEYCODE_;
        //asciiToKeyCode['%'] = KeyEvent.KEYCODE_;
        //asciiToKeyCode['&'] = KeyEvent.KEYCODE_;
        asciiToKeyCode['\''] = KeyEvent.KEYCODE_APOSTROPHE;
        //asciiToKeyCode['('] = KeyEvent.KEYCODE_;
        //asciiToKeyCode[')'] = KeyEvent.KEYCODE_;
        asciiToKeyCode['*'] = KeyEvent.KEYCODE_STAR;
        asciiToKeyCode['+'] = KeyEvent.KEYCODE_PLUS;
        asciiToKeyCode[','] = KeyEvent.KEYCODE_COMMA;
        asciiToKeyCode['-'] = KeyEvent.KEYCODE_MINUS;
        asciiToKeyCode['.'] = KeyEvent.KEYCODE_PERIOD;
        asciiToKeyCode['/'] = KeyEvent.KEYCODE_SLASH;
        //asciiToKeyCode[':'] = KeyEvent.KEYCODE_;
        asciiToKeyCode[';'] = KeyEvent.KEYCODE_SEMICOLON;
        //asciiToKeyCode['<'] = KeyEvent.KEYCODE_;
        asciiToKeyCode['='] = KeyEvent.KEYCODE_EQUALS;
        //asciiToKeyCode['>'] = KeyEvent.KEYCODE_;
        //asciiToKeyCode['?'] = KeyEvent.KEYCODE_;
        asciiToKeyCode['@'] = KeyEvent.KEYCODE_AT;
        asciiToKeyCode['['] = KeyEvent.KEYCODE_LEFT_BRACKET;
        asciiToKeyCode['\\'] = KeyEvent.KEYCODE_BACKSLASH;
        asciiToKeyCode[']'] = KeyEvent.KEYCODE_RIGHT_BRACKET;
        //asciiToKeyCode['^'] = KeyEvent.KEYCODE_;
        //asciiToKeyCode['_'] = KeyEvent.KEYCODE_;
        asciiToKeyCode['`'] = KeyEvent.KEYCODE_GRAVE;
        //asciiToKeyCode['{'] = KeyEvent.KEYCODE_;
        //asciiToKeyCode['|'] = KeyEvent.KEYCODE_;
        //asciiToKeyCode['}'] = KeyEvent.KEYCODE_;
        //asciiToKeyCode['~'] = KeyEvent.KEYCODE_;


        for (int i = 0; i <= 25; ++i) {
            asciiToKeyCode['a' + i] = KeyEvent.KEYCODE_A + i | KF_LETTER;
            asciiToKeyCode['A' + i] = KeyEvent.KEYCODE_A + i | KF_UPPER | KF_LETTER;
        }

        for (int i = 0; i <= 9; ++i) {
            asciiToKeyCode['0' + i] = KeyEvent.KEYCODE_0 + i;
        }
    }

    public void sendModifiableKeyChar(char ch) {
        // Support modified key events
        boolean modShift = isShiftMod();
        if ((modShift || mModCtrl || mModAlt || mModMeta) && ch > 0 && ch < 127) {
            InputConnection ic = getCurrentInputConnection();
            if (isConnectbot()) {
                if (mModAlt) {
                    // send ESC prefix
                    ic.commitText(Character.toString((char) 27), 1);
                }
                if (mModCtrl) {
                    int code = ch & 31;
                    if (code == 9) {
                        sendTab();
                    } else {
                        ic.commitText(Character.toString((char) code), 1);
                    }
                } else {
                    ic.commitText(Character.toString(ch), 1);
                }
                handleModifierKeysUp(false, false);
                return;
            }

            // Non-ConnectBot

            // Restrict Shift modifier to ENTER and SPACE, supporting Shift-Enter etc.
            // Note that most special keys such as DEL or cursor keys aren't handled
            // by this charcode-based method.

            int combinedCode = asciiToKeyCode[ch];
            if (combinedCode > 0) {
                int code = combinedCode & KF_MASK;
                boolean shiftable = (combinedCode & KF_SHIFTABLE) > 0;
                boolean upper = (combinedCode & KF_UPPER) > 0;
                boolean letter = (combinedCode & KF_LETTER) > 0;
                boolean shifted = modShift && (upper || shiftable);
                if (letter && !mModCtrl && !mModAlt && !mModMeta) {
                    // Try workaround for issue 179 where letters don't get upcased
                    ic.commitText(Character.toString(ch), 1);
                    handleModifierKeysUp(false, false);
                } else if ((ch == 'a' || ch == 'A') && mModCtrl) {
                    // Special case for Ctrl-A to work around accidental select-all-then-replace.
                    if (sKeyboardSettings.ctrlAOverride == 0) {
                        // Ignore Ctrl-A, treat Ctrl-Alt-A as Ctrl-A.
                        if (mModAlt) {
                            boolean isChordingAlt = mAltKeyState.isChording();
                            setModAlt(false);
                            sendModifiedKeyDownUp(code, shifted);
                            if (isChordingAlt) setModAlt(true);
                        } else {
                            Toast.makeText(getApplicationContext(),
                                getResources()
                                .getString(R.string.toast_ctrl_a_override_info), Toast.LENGTH_LONG)
                                .show();
                            // Clear the Ctrl modifier (and others)
                            sendModifierKeysDown(shifted);
                            sendModifierKeysUp(shifted);
                            return;  // ignore the key
                        }

                    } else if (sKeyboardSettings.ctrlAOverride == 1) {
                        // Clear the Ctrl modifier (and others)
                        sendModifierKeysDown(shifted);
                        sendModifierKeysUp(shifted);
                        return;  // ignore the key
                    } else {
                        // Standard Ctrl-A behavior.
                        sendModifiedKeyDownUp(code, shifted);
                    }
                } else {
                    sendModifiedKeyDownUp(code, shifted);
                }
                return;
            }
        }

        if (ch >= '0' && ch <= '9') {
            //WIP
            InputConnection ic = getCurrentInputConnection();
            ic.clearMetaKeyStates(KeyEvent.META_SHIFT_ON | KeyEvent.META_ALT_ON | KeyEvent.META_SYM_ON);
            //EditorInfo ei = getCurrentInputEditorInfo();
            //Log.i(TAG, "capsmode=" + ic.getCursorCapsMode(ei.inputType));
            //sendModifiedKeyDownUp(KeyEvent.KEYCODE_0 + ch - '0');
            //return;
        }

        // Default handling for anything else, including unmodified ENTER and SPACE.
        sendKeyChar(ch);
    }
    
    private void sendTab() {
        InputConnection ic = getCurrentInputConnection();
        boolean tabHackConnectBot = isConnectbot() && mTabHack;

        // FIXME: tab and ^I don't work in connectbot, hackish workaround
        if (tabHackConnectBot) {
            if (mModAlt) {
                // send ESC prefix
                ic.commitText(Character.toString((char) 27), 1);
            }
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,
                    KeyEvent.KEYCODE_DPAD_CENTER));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,
                    KeyEvent.KEYCODE_DPAD_CENTER));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,
                    KeyEvent.KEYCODE_I));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,
                    KeyEvent.KEYCODE_I));
        } else {
            sendModifiedKeyDownUp(KeyEvent.KEYCODE_TAB);
        }
    }

    private void sendEscape() {
        if (isConnectbot()) {
            sendKeyChar((char) 27);
        } else {
            sendModifiedKeyDownUp(111 /*KeyEvent.KEYCODE_ESCAPE */);
        }
    }

    private boolean processMultiKey(int primaryCode) {
        if (mDeadAccentBuffer.composeBuffer.length() > 0) {
            //Log.i(TAG, "processMultiKey: pending DeadAccent, length=" + mDeadAccentBuffer.composeBuffer.length());
            mDeadAccentBuffer.execute(primaryCode);
            mDeadAccentBuffer.clear();
            return true;
        }
        if (mComposeMode) {
            mComposeMode = mComposeBuffer.execute(primaryCode);
            return true;
        }
        return false;
    }

    // Implementation of KeyboardViewListener

    public void onKey(int primaryCode, int[] keyCodes, int x, int y) {

        InputConnection ic =getCurrentInputConnection();//This check prevents from text to
        if(EditingUtil.textViewIsEmpty(ic)){
            mComposing=new StringBuilder();
            mWord=new WordComposer();
            mBestWord=null;
        }

        long when = SystemClock.uptimeMillis();
        if (primaryCode != Keyboard.KEYCODE_DELETE
                || when > mLastKeyTime + QUICK_PRESS) {
            mDeleteCount = 0;
        }
        mLastKeyTime = when;
        // Any key but Backspace and Shift leaves the gesture's word as it is
        if (mGestureComposing && primaryCode != Keyboard.KEYCODE_DELETE
                && primaryCode != Keyboard.KEYCODE_SHIFT) {
            commitGestureWord(ic);
        }
        if (mSelecting && !isNavigationKey(primaryCode) && !keepsSelecting(primaryCode)) {
            endSelecting();
            if (primaryCode == Keyboard.KEYCODE_SHIFT) return; // that tap only ends the selection
        }
        final boolean distinctMultiTouch = mKeyboardSwitcher
                .hasDistinctMultitouch();
        switch (primaryCode) {
        case Keyboard.KEYCODE_DELETE:
            if (processMultiKey(primaryCode)) {
                break;
            }
            handleBackspace();
            mDeleteCount++;
            break;
        case Keyboard.KEYCODE_SHIFT:
            // Shift key is handled in onPress() when device has distinct
            // multi-touch panel.
            if (!distinctMultiTouch && !changeSelectionCase())
                handleShift();
            break;
        case Keyboard.KEYCODE_MODE_CHANGE:
            //OLD: Symbol key is handled in onPress() when device has distinct
            // multi-touch panel.
            // With the momentary symbols key it still is: onPress() has switched already.
            if (!distinctMultiTouch || !sKeyboardSettings.momentarySymbols)
                changeKeyboardMode(); //*//Pulya max: Fix of changing keyboard mode if extension is enabled
            break;
        case LatinKeyboardView.KEYCODE_CTRL_LEFT:
            // Ctrl key is handled in onPress() when device has distinct
            // multi-touch panel.
            if (!distinctMultiTouch)
                setModCtrl(!mModCtrl);
            break;
        case LatinKeyboardView.KEYCODE_ALT_LEFT:
            // Alt key is handled in onPress() when device has distinct
            // multi-touch panel.
            if (!distinctMultiTouch)
                setModAlt(!mModAlt);
            break;
        case LatinKeyboardView.KEYCODE_META_LEFT:
            // Meta key is handled in onPress() when device has distinct
            // multi-touch panel.
            if (!distinctMultiTouch)
                setModMeta(!mModMeta);
            break;
        case LatinKeyboardView.KEYCODE_FN:
            //*//Pulya max: Fix of changing keyboard mode if extension is enabled
            setModFn(!mModFn);
            break;
        case Keyboard.KEYCODE_CANCEL:
            if (!isShowingOptionDialog()) {
                handleClose();
            }
            break;
        case LatinKeyboardView.KEYCODE_OPTIONS:
            onOptionKeyPressed();
            break;
        case LatinKeyboardView.KEYCODE_OPTIONS_LONGPRESS:
            onOptionKeyLongPressed();
            break;
        case LatinKeyboardView.KEYCODE_COMPOSE:
            mComposeMode = !mComposeMode;
            mComposeBuffer.clear();
            break;
        case LatinKeyboardView.KEYCODE_NEXT_LANGUAGE:
            toggleLanguage(false, true,false);
            break;
        case LatinKeyboardView.KEYCODE_PREV_LANGUAGE:
            toggleLanguage(false, false,false);
            break;
        case LatinKeyboardView.KEYCODE_VOICE:
            startVoiceInput();
            break;
        case LatinKeyboardView.KEYCODE_EMOJI:
            showEmojiPanel();
            break;
        case LatinKeyboardView.KEYCODE_CLIPBOARD:
            toggleClipboardWindow();
            break;
        case LatinKeyboardView.KEYCODE_CLIPBOARD_LONGPRESS:
            buttonFeedback(0);
            toggleClipboardWindow();
            break;
        case LatinKeyboardView.KEYCODE_CURSOR_LEFT:
        case LatinKeyboardView.KEYCODE_CURSOR_RIGHT:
            moveCursor(primaryCode == LatinKeyboardView.KEYCODE_CURSOR_LEFT);
            break;
        case LatinKeyboardView.KEYCODE_ONE_HAND_SWAP:
            buttonFeedback(0);
            setOneHandMode("left".equals(sKeyboardSettings.oneHandMode) ? "right" : "left");
            break;
        case LatinKeyboardView.KEYCODE_ONE_HAND_EXIT:
            buttonFeedback(0);
            setOneHandMode("off");
            break;
        case LatinKeyboardView.KEYCODE_ONE_HAND:
            toggleOneHandMode();
            break;
        case 9 /* Tab */:
            if (processMultiKey(primaryCode)) {
                break;
            }
            sendTab();
            break;
        case LatinKeyboardView.KEYCODE_ESCAPE:
            if (processMultiKey(primaryCode)) {
                break;
            }
            sendEscape();
            break;
        case LatinKeyboardView.KEYCODE_DPAD_UP:
        case LatinKeyboardView.KEYCODE_DPAD_DOWN:
        case LatinKeyboardView.KEYCODE_DPAD_LEFT:
        case LatinKeyboardView.KEYCODE_DPAD_RIGHT:
        case LatinKeyboardView.KEYCODE_DPAD_CENTER:
        case LatinKeyboardView.KEYCODE_HOME:
        case LatinKeyboardView.KEYCODE_END:
        case LatinKeyboardView.KEYCODE_PAGE_UP:
        case LatinKeyboardView.KEYCODE_PAGE_DOWN:
        case LatinKeyboardView.KEYCODE_FKEY_F1:
        case LatinKeyboardView.KEYCODE_FKEY_F2:
        case LatinKeyboardView.KEYCODE_FKEY_F3:
        case LatinKeyboardView.KEYCODE_FKEY_F4:
        case LatinKeyboardView.KEYCODE_FKEY_F5:
        case LatinKeyboardView.KEYCODE_FKEY_F6:
        case LatinKeyboardView.KEYCODE_FKEY_F7:
        case LatinKeyboardView.KEYCODE_FKEY_F8:
        case LatinKeyboardView.KEYCODE_FKEY_F9:
        case LatinKeyboardView.KEYCODE_FKEY_F10:
        case LatinKeyboardView.KEYCODE_FKEY_F11:
        case LatinKeyboardView.KEYCODE_FKEY_F12:
        case LatinKeyboardView.KEYCODE_FORWARD_DEL:
        case LatinKeyboardView.KEYCODE_INSERT:
        case LatinKeyboardView.KEYCODE_SYSRQ:
        case LatinKeyboardView.KEYCODE_BREAK:
        case LatinKeyboardView.KEYCODE_NUM_LOCK:
        case LatinKeyboardView.KEYCODE_SCROLL_LOCK:
            if (processMultiKey(primaryCode)) {
                break;
            }
            if (isNavigationKey(primaryCode) && !isConnectbot()) {
                sendNavigationKey(-primaryCode);
                break;
            }
            // send as plain keys, or as escape sequence if needed
            sendSpecialKey(-primaryCode);
            break;
        default:
            if (!mComposeMode && mDeadKeysActive && Character.getType(primaryCode) == Character.NON_SPACING_MARK) {
                //Log.i(TAG, "possible dead character: " + primaryCode);
                if (!mDeadAccentBuffer.execute(primaryCode)) {
                    //Log.i(TAG, "double dead key");
                    break; // pressing a dead key twice produces spacing equivalent
                }
                updateShiftKeyState(getCurrentInputEditorInfo());
                break;
            }
            if (processMultiKey(primaryCode)) {
                break;
            }
            if (primaryCode != ASCII_ENTER) {
                mJustAddedAutoSpace = false;
            }
            RingCharBuffer.getInstance().push((char) primaryCode, x, y);
            if (isWordSeparator(primaryCode) && !keepsAddressChar(primaryCode)) {
                handleSeparator(primaryCode);
            } else {
                handleCharacter(primaryCode, keyCodes);
            }
            // Cancel the just reverted state
            mJustRevertedSeparator = null;
        }
        mKeyboardSwitcher.onKey(primaryCode);
        // Reset after any single keystroke
        mEnteredText = null;
        //mDeadAccentBuffer.clear();  // FIXME
    }

    public void onText(CharSequence text) {
        //mDeadAccentBuffer.clear();  // FIXME
        InputConnection ic = getCurrentInputConnection();
        if (ic == null)
            return;
        if (mGestureComposing) commitGestureWord(ic);
        if (mPredicting && text.length() == 1) {
            // If adding a single letter, treat it as a regular keystroke so
            // that completion works as expected.
            int c = text.charAt(0);
            if (!isWordSeparator(c)) {
                int[] codes = {c};
                handleCharacter(c, codes);
                return;
            }
        }
        abortCorrection(false);
        ic.beginBatchEdit();
        if (mPredicting) {
            commitTyped(ic, true);
        }
        maybeRemovePreviousPeriod(text);
        ic.commitText(text, 1);
        ic.endBatchEdit();
        updateShiftKeyState(getCurrentInputEditorInfo());
        mKeyboardSwitcher.onKey(0); // dummy key code.
        mJustRevertedSeparator = null;
        mJustAddedAutoSpace = false;
        mEnteredText = text;
    }

    // Gesture typing (LatinKeyboardBaseView.GestureListener)

    public boolean isGestureTypingAllowed(Keyboard keyboard) {
        // Until the word list is laid onto these keys (in the background) a slide types keys
        if (!sKeyboardSettings.gestureTyping || !mGestureEngine.isLaidOut(keyboard)) return false;
        // Letters of the 4-row and compact layouts; not symbols, not the full layout
        if (!mKeyboardSwitcher.isAlphabetMode() || sKeyboardSettings.keyboardMode == 2) return false;
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ei == null || (ei.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) {
            return false;
        }
        // The address bar of a browser (Chrome's search too) is a URL field: gestures type
        // search words there; an email field is not for words
        if (mPasswordText || isTerminalEditor()
                || mKeyboardSwitcher.getKeyboardMode() == KeyboardSwitcher.MODE_EMAIL) {
            return false;
        }
        return !mModCtrl && !mModAlt && !mModMeta && !mModFn && !mComposeMode && !mSelecting;
    }

    public void onGestureStarted() {
        // Shift as it was when the gesture began: one capital, or all of them
        mGestureShiftState = getShiftState();
    }

    public boolean onGestureCompleted(GesturePath path, Keyboard keyboard) {
        final GestureResult result = mGestureEngine.decode(path, keyboard);
        if (result.isEmpty()) return false; // not a word: nothing is typed, the trail fades
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return false;
        ic.beginBatchEdit();
        abortCorrection(false);
        if (mGestureComposing) {
            commitGestureWord(ic);
        } else if (mPredicting) {
            commitTyped(ic, true); // typed with taps: stays as typed
        }
        final boolean spaced = needsSpaceBefore(ic);
        if (spaced) ic.commitText(" ", 1);
        // A word right before the cursor gets a space after the gesture's word too (newCursor
        // 0: the cursor stays before that space)
        CharSequence after = ic.getTextAfterCursor(1, 0);
        if (after != null && after.length() > 0 && Character.isLetterOrDigit(after.charAt(0))) {
            ic.commitText(" ", 0);
        }
        // Shift as at the start of the gesture, or a capital where the space just typed
        // began a sentence (after ". ") or a word in a field of names
        int shiftState = mGestureShiftState;
        if (spaced && shiftState == Keyboard.SHIFT_OFF
                && getCursorCapsMode(ic, getCurrentInputEditorInfo()) != 0) {
            shiftState = Keyboard.SHIFT_CAPS;
        }
        final List<CharSequence> words = applyGestureCase(result.words, shiftState);
        final String word = words.get(0).toString();
        mBestWord = word; // what the word history keeps for this composer
        mWord.reset();
        for (int i = 0; i < word.length(); i++) {
            final char c = word.charAt(i);
            mWord.add(c, new int[] { c });
        }
        mComposing.setLength(0);
        mComposing.append(word);
        mPredicting = true;
        mGestureComposing = true;
        ic.setComposingText(mComposing, 1);
        ic.endBatchEdit();
        // The strip shows the gesture's words, not what the dictionary makes of the first one
        mHandler.removeMessages(MSG_UPDATE_SUGGESTIONS);
        if (isCandidateStripVisible()) setSuggestions(words, false, true, true);
        mJustAddedAutoSpace = false;
        mJustRevertedSeparator = null;
        mEnteredText = null;
        TextEntryState.reset();
        updateShiftKeyState(getCurrentInputEditorInfo());
        return true;
    }

    public void onGestureCanceled() {
    }

    public void onKeyboardGeometryChanged(Keyboard keyboard) {
        if (sKeyboardSettings.gestureTyping) mGestureEngine.prepare(keyboard);
    }

    /** Leaves the gesture's word in the text as it is (without learning it as typed). */
    private void commitGestureWord(InputConnection ic) {
        mGestureComposing = false;
        if (!mPredicting) return;
        mPredicting = false;
        if (mComposing.length() > 0) {
            if (ic != null) ic.commitText(mComposing, 1);
            mCommittedLength = mComposing.length();
            TextEntryState.acceptedTyped(mComposing);
            mGestureEngine.noteAccepted(mComposing, isLearningAllowed());
        }
        updateSuggestions();
    }

    /** Words may be learned from what is typed (as in checkAddToDictionary). */
    private boolean isLearningAllowed() {
        return mLearnNewWords && !isIncognito();
    }

    /** A word typed by a gesture right after another word or a sign gets a space before it. */
    private boolean needsSpaceBefore(InputConnection ic) {
        if (!mLanguageSwitcher.allowAutoSpace()) return false;
        CharSequence before = ic.getTextBeforeCursor(1, 0);
        if (before == null || before.length() == 0) return false;
        final char c = before.charAt(0);
        // In an address only a word before gets a space: "example." + "com" stays an address
        if (mKeyboardSwitcher.getKeyboardMode() == KeyboardSwitcher.MODE_URL) {
            return Character.isLetterOrDigit(c);
        }
        return !Character.isWhitespace(c) && c != '\u00A0' && "([{<«„“‘\"'¿¡/@#-_".indexOf(c) < 0;
    }

    /** Shift on (or caps at the start of a sentence): a capital; Caps Lock: all capitals. */
    private List<CharSequence> applyGestureCase(String[] words, int shiftState) {
        final Locale locale = mLanguageSwitcher.getInputLocale();
        ArrayList<CharSequence> out = new ArrayList<CharSequence>(words.length);
        for (String w : words) {
            if (shiftState == Keyboard.SHIFT_LOCKED || shiftState == Keyboard.SHIFT_CAPS_LOCKED) {
                w = w.toUpperCase(locale);
            } else if (shiftState != Keyboard.SHIFT_OFF && w.length() > 0) {
                w = w.substring(0, 1).toUpperCase(locale) + w.substring(1);
            }
            out.add(w);
        }
        return out;
    }

    /**
     * Gives gesture typing the user's own words in the current language: the user
     * dictionary and the words learned by the auto dictionary. A dictionary still loading is
     * asked again on the next field.
     */
    private void updateGestureWords() {
        final ArrayList<String> userWords = new ArrayList<String>();
        final ArrayList<String> learnedWords = new ArrayList<String>();
        if (mUserDictionary != null) {
            mUserDictionary.forEachWord(new ExpandableDictionary.WordVisitor() {
                public void visit(char[] word, int length, int frequency) {
                    userWords.add(new String(word, 0, length));
                }
            });
        }
        if (mAutoDictionary != null) {
            mAutoDictionary.forEachValidWord(new ExpandableDictionary.WordVisitor() {
                public void visit(char[] word, int length, int frequency) {
                    learnedWords.add(new String(word, 0, length));
                }
            });
        }
        mGestureEngine.setUserWords(mLanguageSwitcher.getInputLanguage(), userWords, learnedWords);
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_RUNNING_LOW && mGestureEngine != null) mGestureEngine.trim();
    }

    public void onCancel() {
        // User released a finger outside any key
        mKeyboardSwitcher.onCancelInput();
    }
    //*//Edited by Pulya Max //*// Added ctrl+backspace hotkey
    private void handleBackspace() {
        boolean ctrl_backspace_hotkey_enabled=true;
        boolean deleteChar = false;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null)
            return;

        if(mModCtrl&&ctrl_backspace_hotkey_enabled){
            mPredicting = false;
            ic.setComposingText("", 0);
            mWord.reset();
            mComposing=new StringBuilder();
            mJustRevertedSeparator = " ";
            EditingUtil.deleteWordAndSeparatorAtCursor(ic," .,?!:;(){}[]<>'\"@-=+*/#\\&~$%^|`");
        }
        else if (mGestureComposing && mPredicting) {
            // Right after a gesture Backspace takes its whole word (the space before stays)
            ic.beginBatchEdit();
            ic.setComposingText("", 1);
            ic.endBatchEdit();
            mComposing.setLength(0);
            mWord.reset();
            mPredicting = false;
            mGestureComposing = false;
            TextEntryState.reset();
            setNextSuggestions();
            updateShiftKeyState(getCurrentInputEditorInfo());
        }
        else {
        ic.beginBatchEdit();
        if (mPredicting) {
            final int length = mComposing.length();
            if (length > 0) {
                mComposing.delete(length - 1, length);
                mWord.deleteLast();
                ic.setComposingText(mComposing, 1);
                if (mComposing.length() == 0) {
                    mPredicting = false;
                }
                postUpdateSuggestions();
            } else {
                ic.deleteSurroundingText(1, 0);
            }
        } else {
                deleteChar = true;
            }
            postUpdateShiftKeyState();
            TextEntryState.backspace();
            if (TextEntryState.getState() == TextEntryState.State.UNDO_COMMIT) {
                revertLastWord(deleteChar);
                ic.endBatchEdit();
                return;
            } else if (mEnteredText != null
                    && sameAsTextBeforeCursor(ic, mEnteredText)) {
                ic.deleteSurroundingText(mEnteredText.length(), 0);
            } else if (deleteChar) {
                if (mCandidateView != null
                        && mCandidateView.dismissAddToDictionaryHint()) {
                    // Go back to the suggestion mode if the user canceled the
                    // "Touch again to save".
                    // NOTE: In gerenal, we don't revert the word when backspacing
                    // from a manual suggestion pick. We deliberately chose a
                    // different behavior only in the case of picking the first
                    // suggestion (typed word). It's intentional to have made this
                    // inconsistent with backspacing after selecting other
                    // suggestions.
                    revertLastWord(deleteChar);
                } else {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                    if (mDeleteCount > DELETE_ACCELERATE_AT) {
                        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                    }
                }
            }
            mJustRevertedSeparator = null;
            ic.endBatchEdit();
        }
    }
    //*// Patched by Pulya Max(added force english when modifier keys are pressed) //*//
    private void p_max_check_mkeys(){
        if (!mModsPressed&&(mModCtrl||mModAlt||mModMeta)&&!mModFn){
            mModsPressed=true;
            toggleLanguage(false,false,true);}
        if ((!mModCtrl&&!mModAlt&&!mModMeta)&&!mModFn){
            mModsPressed=false;
            toggleLanguage(true,false,true);}
    }
    private void p_max_set_indicators(){
        mKeyboardSwitcher.setCtrlIndicator(mModCtrl);
        mKeyboardSwitcher.setAltIndicator(mModAlt);
        mKeyboardSwitcher.setMetaIndicator(mModMeta);
        updateMacroModifiers();

    }
    private void setModCtrl(boolean val) {

        // Log.i("LatinIME", "setModCtrl "+ mModCtrl + "->" + val + ", chording=" + mCtrlKeyState.isChording());
        System.out.println("mModCtrl="+val);
        mModCtrl = val;
        p_max_check_mkeys();
        p_max_set_indicators();
    }

    private void setModAlt(boolean val) {
        //Log.i("LatinIME", "setModAlt "+ mModAlt + "->" + val + ", chording=" + mAltKeyState.isChording());
        System.out.println("mModAlt="+val);
        mModAlt = val;
        p_max_check_mkeys();
        p_max_set_indicators();
    }

    private void setModMeta(boolean val) {
        //Log.i("LatinIME", "setModMeta "+ mModMeta + "->" + val + ", chording=" + mMetaKeyState.isChording());
        System.out.println("mModMeta="+val);
        mModMeta = val;
        p_max_check_mkeys();
        p_max_set_indicators();
    }

    private void setModFn(boolean val) {
        System.out.println("mModFn="+val);
        //Log.i("LatinIME", "setModFn " + mModFn + "->" + val + ", chording=" + mFnKeyState.isChording());
        mModFn = val;
        p_max_check_mkeys();
        mKeyboardSwitcher.setFn(val);
        p_max_set_indicators();
    }

    private void startMultitouchShift() {
        int newState = Keyboard.SHIFT_ON;
        if (mKeyboardSwitcher.isAlphabetMode()) {
            mSavedShiftState = getShiftState();
            if (mSavedShiftState == Keyboard.SHIFT_LOCKED) newState = Keyboard.SHIFT_CAPS;
        }
        handleShiftInternal(true, newState);
    }

    private void commitMultitouchShift() {
        if (mKeyboardSwitcher.isAlphabetMode()) {
            int newState = nextShiftState(mSavedShiftState, true);
            handleShiftInternal(true, newState);
        } else {
            // do nothing, keyboard is already flipped
        }
    }

    private void resetMultitouchShift() {
        int newState = Keyboard.SHIFT_OFF;
        if (mSavedShiftState == Keyboard.SHIFT_CAPS_LOCKED || mSavedShiftState == Keyboard.SHIFT_LOCKED) {
            newState = mSavedShiftState;
        }
        handleShiftInternal(true, newState);
    }

    private void resetShift() {
        handleShiftInternal(true, Keyboard.SHIFT_OFF);
    }

    private void handleShift() {
        handleShiftInternal(false, -1);
    }

    private static int getCapsOrShiftLockState() {
        return sKeyboardSettings.capsLock ? Keyboard.SHIFT_CAPS_LOCKED : Keyboard.SHIFT_LOCKED;
    }

    // Two taps of Shift this close make the lock; a slower second tap only turns Shift off
    private static final long SHIFT_DOUBLE_TAP_MS = 400;
    private static long sLastShiftTap;

    // Rotate through shift states by successively pressing and releasing the Shift key: one
    // tap for one capital, a quick double tap for the lock (as Gboard), a tap to end either.
    private static int nextShiftState(int prevState, boolean allowCapsLock) {
        if (allowCapsLock) {
            long now = android.os.SystemClock.uptimeMillis();
            boolean quick = now - sLastShiftTap < SHIFT_DOUBLE_TAP_MS;
            sLastShiftTap = now;
            if (prevState == Keyboard.SHIFT_OFF) {
                return Keyboard.SHIFT_ON;
            } else if (prevState == Keyboard.SHIFT_ON) {
                // Shift turned on by the sentence start or a tap long ago: off again
                return quick ? getCapsOrShiftLockState() : Keyboard.SHIFT_OFF;
            } else {
                return Keyboard.SHIFT_OFF;
            }
        } else {
            // currently unused, see toggleShift()
            if (prevState == Keyboard.SHIFT_OFF) {
                return Keyboard.SHIFT_ON;
            } else {
                return Keyboard.SHIFT_OFF;
            }
        }
    }

    private void handleShiftInternal(boolean forceState, int newState) {
        //Log.i(TAG, "handleShiftInternal forceNormal=" + forceNormal);
        mHandler.removeMessages(MSG_UPDATE_SHIFT_STATE);
        KeyboardSwitcher switcher = mKeyboardSwitcher;
        if (switcher.isAlphabetMode()) {
            if (forceState) {
                switcher.setShiftState(newState);
            } else {
                switcher.setShiftState(nextShiftState(getShiftState(), true));
            }
        } else {
            switcher.toggleShift();
        }
    }

    private void abortCorrection(boolean force) {
        if (force || TextEntryState.isCorrecting()) {
            getCurrentInputConnection().finishComposingText();
            clearSuggestions();
        }
    }

    private void handleCharacter(int primaryCode, int[] keyCodes) {
        if (mLastSelectionStart == mLastSelectionEnd
                && TextEntryState.isCorrecting()) {
            abortCorrection(false);
        }

        if (isAlphabet(primaryCode) && isPredictionOn()
                && !mModCtrl && !mModAlt && !mModMeta
                && !isCursorTouchingWord()) {
            if (!mPredicting) {
                mPredicting = true;
                mComposing.setLength(0);
                saveWordInHistory(mBestWord);
                mWord.reset();
            }
        }

        if (mModCtrl || mModAlt || mModMeta) {
            commitTyped(getCurrentInputConnection(), true); // sets mPredicting=false
        }

        if (mPredicting) {
            if (isShiftCapsMode()
                    && mKeyboardSwitcher.isAlphabetMode()
                    && mComposing.length() == 0) {
                // Show suggestions with initial caps if starting out shifted,
                // could be either auto-caps or manual shift.
                mWord.setFirstCharCapitalized(true);
            }
            mComposing.append((char) primaryCode);
            mWord.add(primaryCode, keyCodes);
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) {
                // If it's the first letter, make note of auto-caps state
                if (mWord.size() == 1) {
                    mWord.setAutoCapitalized(getCursorCapsMode(ic,
                            getCurrentInputEditorInfo()) != 0);
                }
                ic.setComposingText(mComposing, 1);
            }
            postUpdateSuggestions();
        } else {
            sendModifiableKeyChar((char) primaryCode);
        }
        updateShiftKeyState(getCurrentInputEditorInfo());
        TextEntryState.typedCharacter((char) primaryCode,
                isWordSeparator(primaryCode));
    }

    private void handleSeparator(int primaryCode) {
        if (mPredicting && sKeyboardSettings.keepAddresses) {
            releaseAddressChars();
        }

        // Should dismiss the "Touch again to save" message when handling
        // separator
        if (mCandidateView != null
                && mCandidateView.dismissAddToDictionaryHint()) {
            postUpdateSuggestions();
        }

        boolean pickedDefault = false;
        // Handle separator
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.beginBatchEdit();
            abortCorrection(false);
        }
        if (mPredicting) {
            // In certain languages where single quote is a separator, it's
            // better
            // not to auto correct, but accept the typed word. For instance,
            // in Italian dov' should not be expanded to dove' because the
            // elision
            // requires the last vowel to be removed.
            if (mAutoCorrectOn
                    && primaryCode != '\''
                    && !isAddressWord()
                    && (mJustRevertedSeparator == null
                            || mJustRevertedSeparator.length() == 0
                            || mJustRevertedSeparator.charAt(0) != primaryCode)) {
                pickedDefault = pickDefaultSuggestion();
                // Picked the suggestion by the space key. We consider this
                // as "added an auto space" in autocomplete mode, but as manually
                // typed space in "quick fixes" mode.
                if (primaryCode == ASCII_SPACE) {
                    if (mAutoCorrectEnabled) {
                        mJustAddedAutoSpace = true;
                    } else {
                        TextEntryState.manualTyped("");
                    }
                }
            } else {
                // A correction undone with Backspace and the same separator typed again: the
                // word was meant ("нп", not "на"), so it is not corrected next time
                if (mAutoCorrectOn && mJustRevertedSeparator != null
                        && mJustRevertedSeparator.length() > 0
                        && mJustRevertedSeparator.charAt(0) == primaryCode && mSuggest != null) {
                    if (mHandler.hasMessages(MSG_UPDATE_SUGGESTIONS)) {
                        mHandler.removeMessages(MSG_UPDATE_SUGGESTIONS);
                        updateSuggestions();
                    }
                    if (mSuggest.isLikelyTypoOfAWord(mComposing)) learnKeptWord(mComposing);
                }
                commitTyped(ic, true);
            }
        }
        if (mJustAddedAutoSpace && primaryCode == ASCII_ENTER) {
            removeTrailingSpace();
            mJustAddedAutoSpace = false;
        }
        sendModifiableKeyChar((char) primaryCode);

        // Handle the case of ". ." -> " .." with auto-space if necessary
        // before changing the TextEntryState.
        if (TextEntryState.getState() == TextEntryState.State.PUNCTUATION_AFTER_ACCEPTED
                && primaryCode == ASCII_PERIOD) {
            reswapPeriodAndSpace();
        }

        TextEntryState.typedCharacter((char) primaryCode, true);
        if (TextEntryState.getState() == TextEntryState.State.PUNCTUATION_AFTER_ACCEPTED
                && primaryCode != ASCII_ENTER) {
            swapPunctuationAndSpace();
        } else if (isPredictionOn() && primaryCode == ASCII_SPACE) {
            doubleSpace();
        }
        if (pickedDefault) {
            TextEntryState.backToAcceptedDefault(mWord.getTypedWord());
        }
        updateShiftKeyState(getCurrentInputEditorInfo());
        if (ic != null) {
            ic.endBatchEdit();
        }
    }

    private void handleClose() {
        commitTyped(getCurrentInputConnection(), true);
        requestHideSelf(0);
        if (mKeyboardSwitcher != null) {
            LatinKeyboardView inputView = mKeyboardSwitcher.getInputView();
            if (inputView != null) {
                inputView.closing();
            }
        }
        TextEntryState.endSession();
    }

    private void saveWordInHistory(CharSequence result) {
        if (mWord.size() <= 1) {
            mWord.reset();
            return;
        }
        // Skip if result is null. It happens in some edge case.
        if (TextUtils.isEmpty(result)) {
            return;
        }

        // Make a copy of the CharSequence, since it is/could be a mutable
        // CharSequence
        final String resultCopy = result.toString();
        TypedWordAlternatives entry = new TypedWordAlternatives(resultCopy,
                new WordComposer(mWord));
        mWordHistory.add(entry);
    }

    private void postUpdateSuggestions() {
        mHandler.removeMessages(MSG_UPDATE_SUGGESTIONS);
        mHandler.sendMessageDelayed(mHandler
                .obtainMessage(MSG_UPDATE_SUGGESTIONS), 100);
    }

    private void postUpdateOldSuggestions() {
        mHandler.removeMessages(MSG_UPDATE_OLD_SUGGESTIONS);
        mHandler.sendMessageDelayed(mHandler
                .obtainMessage(MSG_UPDATE_OLD_SUGGESTIONS), 300);
    }

    private boolean isPredictionOn() {
        return mPredictionOnForMode && isPredictionWanted();
    }

    /** The suggestion strip is wanted: turned on (in landscape only if that is on too). */
    private boolean isStripWanted() {
        return (mShowSuggestions || mSuggestionForceOn) && !suggestionsDisabled();
    }

    private boolean isPredictionWanted() {
        // Autocorrect looks the words up even when the strip is hidden
        return isStripWanted() || (mAutoCorrectEnabled && !mSuggestionForceOff);
    }

    private boolean isCandidateStripVisible() {
        return isPredictionOn() && isStripWanted();
    }

    private void switchToKeyboardView() {
        mHandler.post(new Runnable() {
            public void run() {
                LatinKeyboardView view = mKeyboardSwitcher.getInputView(); 
                if (view != null) {
                    ViewParent p = view.getParent();
                    if (p != null && p instanceof ViewGroup) {
                        ((ViewGroup) p).removeView(view);
                    }
                    setInputView(mKeyboardSwitcher.getInputView());
                }
                setCandidatesViewShown(true);
                updateInputViewShown();
                postUpdateSuggestions();
            }
        });
    }

    private void clearSuggestions() {
        setSuggestions(null, false, false, false);
    }

    private void setSuggestions(List<CharSequence> suggestions,
            boolean completions, boolean typedWordValid,
            boolean haveMinimalSuggestion) {

        if (mIsShowingHint) {
            setCandidatesViewShown(true);
            mIsShowingHint = false;
        }

        if (mCandidateView != null) {
            mCandidateView.setSuggestions(suggestions, completions,
                    typedWordValid, haveMinimalSuggestion);
        }
    }
    private void setSuggestions(List<CharSequence> suggestions,
                                List<CharSequence> suggestions_fullText,
                                boolean completions, boolean typedWordValid,
                                boolean haveMinimalSuggestion) {

        if (mIsShowingHint) {
            setCandidatesViewShown(true);
            mIsShowingHint = false;
        }

        if (mCandidateView != null) {
            mCandidateView.setSuggestions(suggestions, suggestions_fullText, completions,
                    typedWordValid, haveMinimalSuggestion);
        }
    }

    private void updateSuggestions() {
        LatinKeyboardView inputView = mKeyboardSwitcher.getInputView();
        ((LatinKeyboard) inputView.getKeyboard()).setPreferredLetters(null);

        // Check if we have a suggestion engine attached.
        if ((mSuggest == null || !isPredictionOn())) {
            return;
        }
        
        if (!mPredicting) {
            setNextSuggestions();
            return;
        }
        showSuggestions(mWord);
    }

    private List<CharSequence> getTypedSuggestions(WordComposer word) {
        List<CharSequence> stringList = mSuggest.getSuggestions(
                mKeyboardSwitcher.getInputView(), word, false, null);
        return stringList;
    }

    private void showCorrections(WordAlternatives alternatives) {
        List<CharSequence> stringList = alternatives.getAlternatives();
        ((LatinKeyboard) mKeyboardSwitcher.getInputView().getKeyboard())
                .setPreferredLetters(null);
        showSuggestions(stringList, alternatives.getOriginalWord(), false,
                false);
    }

    private void showSuggestions(WordComposer word) {
        // A word is being typed instead: the offer is gone
        if (mClipOfferText != null && mClipOfferKey == mClipOfferedKey) dropClipOffer();
        // long startTime = System.currentTimeMillis(); // TIME MEASUREMENT!
        // TODO Maybe need better way of retrieving previous word
        CharSequence prevWord = EditingUtil.getPreviousWord(
                getCurrentInputConnection(), mWordSeparators);
        List<CharSequence> stringList = mSuggest.getSuggestions(
                mKeyboardSwitcher.getInputView(), word, false, prevWord);
        // long stopTime = System.currentTimeMillis(); // TIME MEASUREMENT!
        // Log.d("LatinIME","Suggest Total Time - " + (stopTime - startTime));

        int[] nextLettersFrequencies = mSuggest.getNextLettersFrequencies();

        ((LatinKeyboard) mKeyboardSwitcher.getInputView().getKeyboard())
                .setPreferredLetters(nextLettersFrequencies);

        boolean correctionAvailable = !mInputTypeNoAutoCorrect
                && mSuggest.hasMinimalCorrection();
        // || mCorrectionMode == mSuggest.CORRECTION_FULL;
        CharSequence typedWord = word.getTypedWord();
        // If we're in basic correct
        boolean typedWordValid = mSuggest.isValidWord(typedWord)
                || (preferCapitalization() && mSuggest.isValidWord(typedWord
                        .toString().toLowerCase()));
        // A rare word far less likely than the first suggestion ("нп" for "на") gets corrected
        // like any typo
        if (typedWordValid && mSuggest.isLikelyTypoOfAWord(typedWord)) {
            typedWordValid = false;
        }
        if (mCorrectionMode == Suggest.CORRECTION_FULL
                || mCorrectionMode == Suggest.CORRECTION_FULL_BIGRAM) {
            correctionAvailable |= typedWordValid;
        }
        // Don't auto-correct words with multiple capital letter
        correctionAvailable &= !word.isMostlyCaps();
        correctionAvailable &= !isAddressWord();
        correctionAvailable &= !TextEntryState.isCorrecting();

        showSuggestions(stringList, typedWord, typedWordValid,
                correctionAvailable);
    }

    private void showSuggestions(List<CharSequence> stringList,
            CharSequence typedWord, boolean typedWordValid,
            boolean correctionAvailable) {
        setSuggestions(stringList, false, typedWordValid, correctionAvailable);
        if (stringList.size() > 0) {
            if (correctionAvailable && !typedWordValid && stringList.size() > 1) {
                mBestWord = stringList.get(1);
            } else {
                mBestWord = typedWord;
            }
        } else {
            mBestWord = null;
        }
        setCandidatesViewShown(isCandidateStripVisible() || mCompletionOn);
    }

    private boolean pickDefaultSuggestion() {
        // Complete any pending candidate query first
        if (mHandler.hasMessages(MSG_UPDATE_SUGGESTIONS)) {
            mHandler.removeMessages(MSG_UPDATE_SUGGESTIONS);
            updateSuggestions();
        }
        if (mBestWord != null && mBestWord.length() > 0) {
            TextEntryState.acceptedDefault(mWord.getTypedWord(), mBestWord);
            mJustAccepted = true;
            pickSuggestion(mBestWord, false);
            // Add the word to the auto dictionary if it's not a known word
            addToDictionaries(mBestWord, AutoDictionary.FREQUENCY_FOR_TYPED);
            return true;

        }
        return false;
    }


    public void pickSuggestionManually(int index) {
        if (index == 0 && isClipOfferInStrip()) {
            pasteClipOffer();
            return;
        }
        boolean suppressAutospace;
        List<CharSequence> suggestions = mCandidateView.getSuggestions();
        List<CharSequence> suggestions_FullText = mCandidateView.getSuggestions_fullText();
        CharSequence suggestion;
        if (suggestions_FullText!=null) suggestion = suggestions_FullText.get(index);
        else suggestion = suggestions.get(index);

        final boolean correcting = TextEntryState.isCorrecting();
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.beginBatchEdit();
        }
        if (mCompletionOn && mCompletions != null && index >= 0
                && index < mCompletions.length) {

            CompletionInfo ci;
            if(mCompletionsFullText!=null) ci = mCompletionsFullText[index];
            else  ci = mCompletions[index];

            if (ic != null) {
                ic.commitCompletion(ci);
            }
            mCommittedLength = suggestion.length();
            if (mCandidateView != null) {
                mCandidateView.clear();
            }
            updateShiftKeyState(getCurrentInputEditorInfo());
            if (ic != null) {
                ic.endBatchEdit();
            }
            return;
        }

        // If this is a punctuation, apply it through the normal key press
        if (suggestion.length() == 1
                && (isWordSeparator(suggestion.charAt(0)) || isSuggestedPunctuation(suggestion
                .charAt(0)))) {
            final char primaryCode = suggestion.charAt(0);
            onKey(primaryCode, new int[] { primaryCode },
                    LatinKeyboardBaseView.NOT_A_TOUCH_COORDINATE,
                    LatinKeyboardBaseView.NOT_A_TOUCH_COORDINATE);
            if (ic != null) {
                ic.endBatchEdit();
            }
            return;
        }
        mJustAccepted = true;
        // The strip holds a gesture's words: none of them is "the typed word"
        final boolean gesture = mGestureComposing && mPredicting;
        suppressAutospace=pickSuggestion(suggestion, correcting);
        // Add the word to the auto dictionary if it's not a known word
        if (index == 0 || gesture) {
            // The typed word picked over the correction the space would make ("нп", not "на")
            if (index == 0 && !gesture && mSuggest != null
                    && mSuggest.isLikelyTypoOfAWord(suggestion)) {
                learnKeptWord(suggestion);
            }
            addToDictionaries(suggestion, AutoDictionary.FREQUENCY_FOR_PICKED);
        } else {
            addToBigramDictionary(suggestion, 1);
        }
        if (gesture) mGestureEngine.noteAccepted(suggestion, isLearningAllowed());
        TextEntryState.acceptedSuggestion(mComposing.toString(), suggestion);
        // Follow it with a space
        if (mAutoSpace && sKeyboardSettings.spaceAfterSuggestion
                && !suppressAutospace && !correcting) {
            sendSpace();
            mJustAddedAutoSpace = true;
        }

        final boolean showingAddToDictionaryHint = index == 0 && !gesture
                && mCorrectionMode > 0 && !mSuggest.isValidWord(suggestion)
                && !mSuggest.isValidWord(suggestion.toString().toLowerCase());

        if (!correcting) {
            // Fool the state watcher so that a subsequent backspace will not do
            // a revert, unless
            // we just did a correction, in which case we need to stay in
            // TextEntryState.State.PICKED_SUGGESTION state.
            TextEntryState.typedCharacter((char) ASCII_SPACE, true);
            setNextSuggestions();
        } else if (!showingAddToDictionaryHint) {
            // If we're not showing the "Touch again to save", then show
            // corrections again.
            // In case the cursor position doesn't change, make sure we show the
            // suggestions again.
            clearSuggestions();
            postUpdateOldSuggestions();
        }
        if (showingAddToDictionaryHint) {
            mCandidateView.showAddToDictionaryHint(suggestion);
        }
        if (ic != null) {
            ic.endBatchEdit();
        }
    }


    private void rememberReplacedWord(CharSequence suggestion) {
    }

    /**
     * Commits the chosen word to the text field and saves it for later
     * retrieval.
     *
     * @param suggestion
     *            the suggestion picked by the user to be committed to the text
     *            field
     * @param correcting
     *            whether this is due to a correction of an existing word.
     * @return
     *       boolean suppressAutospace
     *       false - you should place space after suggestion is picked
     *       true - you should not place space after suggestion is picked
     */
    private boolean pickSuggestion(CharSequence suggestion, boolean correcting) {
        LatinKeyboardView inputView = mKeyboardSwitcher.getInputView();
        int shiftState = getShiftState();
        boolean suppressAutospace= false;
        if (shiftState == Keyboard.SHIFT_LOCKED || shiftState == Keyboard.SHIFT_CAPS_LOCKED) {
            suggestion = suggestion.toString().toUpperCase(); // all UPPERCASE
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            rememberReplacedWord(suggestion);
            ic.commitText(suggestion, 1);
        }
        saveWordInHistory(suggestion);
        mPredicting = false;
        mGestureComposing = false;
        mCommittedLength = suggestion.length();
        ((LatinKeyboard) inputView.getKeyboard()).setPreferredLetters(null);
        // If we just corrected a word, then don't show punctuations
        if (!correcting) {
            setNextSuggestions();
        }
        updateShiftKeyState(getCurrentInputEditorInfo());
        if(suggestion.equals("/del")){
            EditingUtil.SetText(ic,"");
            suppressAutospace=true;
        }
        return suppressAutospace;
    }

    /**
     * Tries to apply any typed alternatives for the word if we have any cached
     * alternatives, otherwise tries to find new corrections and completions for
     * the word.
     *
     * @param touching
     *            The word that the cursor is touching, with position
     *            information
     * @return true if an alternative was found, false otherwise.
     */
    private boolean applyTypedAlternatives(EditingUtil.SelectedWord touching) {
        // If we didn't find a match, search for result in typed word history
        WordComposer foundWord = null;
        WordAlternatives alternatives = null;
        for (WordAlternatives entry : mWordHistory) {
            if (TextUtils.equals(entry.getChosenWord(), touching.word)) {
                if (entry instanceof TypedWordAlternatives) {
                    foundWord = ((TypedWordAlternatives) entry).word;
                }
                alternatives = entry;
                break;
            }
        }
        // If we didn't find a match, at least suggest completions
        if (foundWord == null
                && (mSuggest.isValidWord(touching.word) || mSuggest
                        .isValidWord(touching.word.toString().toLowerCase()))) {
            foundWord = new WordComposer();
            for (int i = 0; i < touching.word.length(); i++) {
                foundWord.add(touching.word.charAt(i),
                        new int[] { touching.word.charAt(i) });
            }
            foundWord.setFirstCharCapitalized(Character
                    .isUpperCase(touching.word.charAt(0)));
        }
        // Found a match, show suggestions
        if (foundWord != null || alternatives != null) {
            if (alternatives == null) {
                alternatives = new TypedWordAlternatives(touching.word,
                        foundWord);
            }
            showCorrections(alternatives);
            if (foundWord != null) {
                mWord = new WordComposer(foundWord);
            } else {
                mWord.reset();
            }
            return true;
        }
        return false;
    }

    private void setOldSuggestions() {
        if (mCandidateView != null
                && mCandidateView.isShowingAddToDictionaryHint()) {
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null)
            return;
        if (!mPredicting) {
            // Extract the selected or touching text
            EditingUtil.SelectedWord touching = EditingUtil
                    .getWordAtCursorOrSelection(ic, mLastSelectionStart,
                            mLastSelectionEnd, mWordSeparators);

            abortCorrection(true);
            setNextSuggestions(); // Show the punctuation suggestions list
        } else {
            abortCorrection(true);
        }
    }

    //*//Edited by Maxim Pulya
    private void setNextSuggestions() {
        List<CharSequence> suggestions = null;
        List<CharSequence> suggestions_fullText = null;
        switch (getEditorPackageName()) {
            case "com.mojang.minecraftpe":
            case "net.kdt.pojavlaunch":
                suggestions=new ArrayList<CharSequence>();
                if(EditingUtil.textViewIsEmpty(getCurrentInputConnection())) {
                    suggestions.add("/tp");
                    suggestions.add("/gamemode");
                    suggestions.add("/give");
                    suggestions.add("/time set");
                    suggestions.add("/summon");
                    suggestions.add("/weather");
                    suggestions.add("/kill");
                    suggestions.add("/setworldspawn");
                }
                break;
            case "com.android.browser":
            case "com.android.chrome":
            case "com.brave.browser":
            case "com.duckduckgo.app.browser":
            case "com.lineageos.jelly":
            case "com.microsoft.emmx":
            case "com.microsoft.emmx.dev":
            case "com.opera.browser":
            case "com.sec.android.app.sbrowser":
            case "com.sec.android.app.sbrowser.beta":
            case "org.mozilla.firefox":
            case "org.torproject.torbrowser":
            case "org.torproject.torbrowser_alpha":
                suggestions=new ArrayList<CharSequence>();
                suggestions.add("https://");
                if(!EditingUtil.textViewIsEmpty(getCurrentInputConnection())) {
                    suggestions.add("com");
                    suggestions.add("org");
                    suggestions.add("net");
                    suggestions.add("io");
                    suggestions.add("xyz");
                    suggestions.add("рф");
                    suggestions.add("ru");
                    suggestions.add("tk");
                    suggestions.add("cn");
                    suggestions.add("de");
                    suggestions.add("info");
                    suggestions.add("top");
                }
                suggestions.add("https://www.");



                break;
            default:

                suggestions = mSuggestPuncList;
        }
        // Text just copied goes first, until it is pasted or a word is typed
        if (mClipOfferText != null && sKeyboardSettings.clipboardOffer && !isIncognito()) {
            suggestions = new ArrayList<CharSequence>(suggestions);
            suggestions.add(0, mClipOfferLabel);
            if (mCandidateView != null) mClipOfferedKey = mClipOfferKey;
        }
        if (suggestions_fullText!=null) setSuggestions(suggestions, suggestions_fullText,
                false, false, false);
        else setSuggestions(suggestions, false, false, false);
    }


    private void addToDictionaries(CharSequence suggestion, int frequencyDelta) {
        checkAddToDictionary(suggestion, frequencyDelta, false);
    }

    /**
     * A word the user kept against the correction Suggest.isLikelyTypoOfAWord() makes: into the
     * learned words at once, so the space leaves it alone from now on. Not when learning is off
     * or the field is private.
     */
    private void learnKeptWord(CharSequence word) {
        if (word == null || word.length() < 2 || mAutoDictionary == null) return;
        if (!mLearnNewWords || isIncognito()) return;
        mAutoDictionary.addWord(word.toString(), AutoDictionary.FREQUENCY_FOR_KEPT);
    }

    private void addToBigramDictionary(CharSequence suggestion,
            int frequencyDelta) {
        checkAddToDictionary(suggestion, frequencyDelta, true);
    }

    /**
     * Adds to the UserBigramDictionary and/or AutoDictionary
     *
     * @param addToBigramDictionary
     *            true if it should be added to bigram dictionary if possible
     */
    private void checkAddToDictionary(CharSequence suggestion,
            int frequencyDelta, boolean addToBigramDictionary) {
        if (suggestion == null || suggestion.length() < 1)
            return;
        if (!mLearnNewWords || isIncognito())
            return;
        // Only auto-add to dictionary if auto-correct is ON. Otherwise we'll be
        // adding words in situations where the user or application really
        // didn't
        // want corrections enabled or learned.
        if (!(mCorrectionMode == Suggest.CORRECTION_FULL || mCorrectionMode == Suggest.CORRECTION_FULL_BIGRAM)) {
            return;
        }
        if (suggestion != null) {
            if (!addToBigramDictionary
                    && mAutoDictionary.isValidWord(suggestion)
                    || (!mSuggest.isValidWord(suggestion.toString()) && !mSuggest
                            .isValidWord(suggestion.toString().toLowerCase()))) {
                mAutoDictionary.addWord(suggestion.toString(), frequencyDelta);
                // A word picked often enough becomes one that gestures can type
                if (sKeyboardSettings.gestureTyping && mAutoDictionary.isValidWord(suggestion)) {
                    mGestureEngine.addLearnedWord(suggestion.toString());
                }
            }

            if (mUserBigramDictionary != null) {
                CharSequence prevWord = EditingUtil.getPreviousWord(
                        getCurrentInputConnection(), mSentenceSeparators);
                if (!TextUtils.isEmpty(prevWord)) {
                    mUserBigramDictionary.addBigrams(prevWord.toString(),
                            suggestion.toString());
                }
            }
        }
    }

    private boolean isCursorTouchingWord() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null)
            return false;
        CharSequence toLeft = ic.getTextBeforeCursor(1, 0);
        CharSequence toRight = ic.getTextAfterCursor(1, 0);
        if (!TextUtils.isEmpty(toLeft) && !isWordSeparator(toLeft.charAt(0))
                && !isSuggestedPunctuation(toLeft.charAt(0))) {
            return true;
        }
        if (!TextUtils.isEmpty(toRight) && !isWordSeparator(toRight.charAt(0))
                && !isSuggestedPunctuation(toRight.charAt(0))) {
            return true;
        }
        return false;
    }

    private boolean sameAsTextBeforeCursor(InputConnection ic, CharSequence text) {
        CharSequence beforeText = ic.getTextBeforeCursor(text.length(), 0);
        return TextUtils.equals(text, beforeText);
    }

    public void revertLastWord(boolean deleteChar) {
        final int length = mComposing.length();
        if (!mPredicting && length > 0) {
            final InputConnection ic = getCurrentInputConnection();
            mPredicting = true;
            mJustRevertedSeparator = ic.getTextBeforeCursor(1, 0);
            if (deleteChar)
                ic.deleteSurroundingText(1, 0);
            int toDelete = mCommittedLength;
            CharSequence toTheLeft = ic
                    .getTextBeforeCursor(mCommittedLength, 0);
            if (toTheLeft != null && toTheLeft.length() > 0
                    && isWordSeparator(toTheLeft.charAt(0))) {
                toDelete--;
            }
            ic.deleteSurroundingText(toDelete, 0);
            ic.setComposingText(mComposing, 1);
            TextEntryState.backspace();
            postUpdateSuggestions();
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
            mJustRevertedSeparator = null;
        }
    }

    protected String getWordSeparators() {
        return mWordSeparators;
    }

    public boolean isWordSeparator(int code) {
        String separators = getWordSeparators();
        return separators.contains(String.valueOf((char) code));
    }

    /**
     * With pref_keep_addresses on, . / : @ _ typed right after a letter or a digit of the word
     * being typed stay in it instead of ending it, so that github.com, me@mail.ua, src/app or
     * https://... is one word. If nothing follows them (a period at the end of a sentence),
     * the next separator lets them split the word as usual, see releaseAddressChars().
     */
    private boolean keepsAddressChar(int primaryCode) {
        if (!sKeyboardSettings.keepAddresses || !mPredicting || mComposing.length() == 0
                || mModCtrl || mModAlt || mModMeta
                || ADDRESS_PUNCTUATION.indexOf(primaryCode) < 0) {
            return false;
        }
        char last = mComposing.charAt(mComposing.length() - 1);
        // "https://": the slashes follow the colon
        return Character.isLetterOrDigit(last)
                || (primaryCode == '/' && (last == ':' || last == '/'));
    }

    // Number of . / : @ _ at the end of the word, kept by keepsAddressChar()
    private int addressCharsAtEnd(CharSequence word) {
        int end = word.length();
        while (end > 0 && ADDRESS_PUNCTUATION.indexOf(word.charAt(end - 1)) >= 0) end--;
        return word.length() - end;
    }

    private boolean hasAddressChar(CharSequence word, int end) {
        for (int i = 0; i < end; ++i) {
            if (ADDRESS_PUNCTUATION.indexOf(word.charAt(i)) >= 0) return true;
        }
        return false;
    }

    /**
     * The word being typed is ending. If the punctuation it kept is all at its end ("word."
     * before a space, "user@" before a comma), it wasn't an address: the punctuation is
     * typed again as separators, which corrects the word as if it had never been kept.
     */
    private void releaseAddressChars() {
        String chars = takeTrailingAddressChars();
        if (chars == null) return;
        for (int i = 0; i < chars.length(); ++i) handleSeparator(chars.charAt(i));
    }

    /**
     * When the punctuation the word kept is all at its end, takes it off the word being typed
     * and returns it; otherwise (none, or an address) returns null and leaves the word.
     */
    private String takeTrailingAddressChars() {
        int held = addressCharsAtEnd(mComposing);
        int end = mComposing.length() - held;
        if (held == 0 || end == 0 || hasAddressChar(mComposing, end)) return null;
        String chars = mComposing.substring(end);
        mComposing.setLength(end);
        for (int i = 0; i < held; ++i) mWord.deleteLast();
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.setComposingText(mComposing, 1);
        // The suggestions were for the word with its punctuation: picking the default
        // suggestion runs this pending update first
        postUpdateSuggestions();
        return chars;
    }

    /**
     * The word being typed is (part of) a web address, an email or a path, so it is left as
     * typed: it has . / : @ _ inside it (github.com, me@mail.ua, https://..., src/app), or it
     * follows one of them (~/src, /etc/hosts).
     */
    private boolean isAddressWord() {
        if (!sKeyboardSettings.keepAddresses || !mPredicting) return false;
        if (hasAddressChar(mComposing, mComposing.length() - addressCharsAtEnd(mComposing))) {
            return true;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return false;
        int length = mComposing.length() + 1;
        CharSequence before = ic.getTextBeforeCursor(length, 0);
        return before != null && before.length() == length
                && ADDRESS_PUNCTUATION.indexOf(before.charAt(0)) >= 0;
    }

    private boolean isSentenceSeparator(int code) {
        return mSentenceSeparators.contains(String.valueOf((char) code));
    }

    private void sendSpace() {
        sendModifiableKeyChar((char) ASCII_SPACE);
        updateShiftKeyState(getCurrentInputEditorInfo());
        // onKey(KEY_SPACE[0], KEY_SPACE);
    }

    public boolean preferCapitalization() {
        return mWord.isFirstCharCapitalized();
    }
    /**
     * <p>Patched by Pulya Max</p>
     * <p>reset=false,force_en=true toggles english when mod keys pressed.</p>
     * <p>eset=true,force_en=true toggles previous lang when mod keys releasing</p>
     * <p>Indicator sets when language changed</p>
     */
    void toggleLanguage(boolean reset, boolean next,boolean force_en) {
        boolean lang_changed=true;
        int shiftState = getShiftState();
        if (force_en&&!reset)lang_changed=mLanguageSwitcher.force_en();
        else if (force_en)lang_changed=mLanguageSwitcher.restore_previous_lang();
        else{
                if (reset) {
                mLanguageSwitcher.reset();
            } else {
                if (next) {
                    mLanguageSwitcher.next();
                } else {
                    mLanguageSwitcher.prev();
                }
            }
        }
        if(lang_changed) {
            onInputLanguageChanged();
            // Only a switch the user made picks the language for the app
            if (!reset && !force_en) rememberAppLanguage();
        }
    }

    private void onInputLanguageChanged() {
        if (mGestureComposing) commitGestureWord(getCurrentInputConnection());
        int currentKeyboardMode = mKeyboardSwitcher.getKeyboardMode();
        reloadKeyboards();
        mKeyboardSwitcher.makeKeyboards(true);
        mKeyboardSwitcher.setKeyboardMode(currentKeyboardMode, 0,
                mEnableVoiceButton && mEnableVoice);
        initSuggest(mLanguageSwitcher.getInputLanguage());
        if (mGestureEngine != null) {
            mGestureEngine.setLanguage(mLanguageSwitcher.getInputLanguage());
            if (sKeyboardSettings.gestureTyping) updateGestureWords();
        }
        mLanguageSwitcher.persist();
        mAutoCapActive = mAutoCapPref && mLanguageSwitcher.allowAutoCap();
        mDeadKeysActive = mLanguageSwitcher.allowDeadKeys();
        updateShiftKeyState(getCurrentInputEditorInfo());
        setCandidatesViewShown(isCandidateStripVisible());
        p_max_set_indicators();
    }

    /** Package of the editor whose language is remembered, or null if none should be. */
    private String appLanguageKey(String packageName) {
        if (!mRememberLanguagePerApp || TextUtils.isEmpty(packageName)
                || packageName.equals(getPackageName())) return null;
        return packageName;
    }

    private void rememberAppLanguage() {
        EditorInfo ei = getCurrentInputEditorInfo();
        String pkg = appLanguageKey(ei != null ? ei.packageName : null);
        if (pkg == null) return;
        SharedPreferences.Editor editor =
                getSharedPreferences(PREFS_APP_LANGUAGES, MODE_PRIVATE).edit();
        editor.putString(pkg, mLanguageSwitcher.getInputLanguage());
        SharedPreferencesCompat.apply(editor);
    }

    private void restoreAppLanguage(String packageName) {
        String pkg = appLanguageKey(packageName);
        if (pkg == null) return;
        String language = getSharedPreferences(PREFS_APP_LANGUAGES, MODE_PRIVATE)
                .getString(pkg, null);
        if (language != null && mLanguageSwitcher.setInputLanguage(language)) {
            onInputLanguageChanged();
        }
    }

    /**
     * Nothing typed, picked or copied is learned: "Always incognito" is on, or the editor
     * asks for it (incognito tabs set IME_FLAG_NO_PERSONALIZED_LEARNING). The editor info
     * outlives the field, so it only counts while input is started in it.
     */
    boolean isIncognito() {
        if (mIncognitoAlways) return true;
        if (!mIncognitoPrivateFields || Build.VERSION.SDK_INT < 26) return false;
        if (!getCurrentInputStarted()) return false;
        EditorInfo ei = getCurrentInputEditorInfo();
        return ei != null && (ei.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0;
    }

    /**
     * Forgets the words and word pairs learned from typing, in the running keyboard and on
     * disk. The Android user dictionary is kept: it also holds words the user added on purpose.
     */
    static void clearLearnedWords(Context context) {
        LatinIME ime = sInstance;
        if (ime != null) {
            if (ime.mAutoDictionary != null) ime.mAutoDictionary.clearLearnedWords();
            if (ime.mUserBigramDictionary != null) ime.mUserBigramDictionary.clearLearnedWords();
            if (ime.mGestureEngine != null) ime.mGestureEngine.clearLearned();
        }
        AutoDictionary.clearDatabase(context);
        UserBigramDictionary.clearDatabase(context);
    }

    private void forgetAppLanguages() {
        SharedPreferences sp = getSharedPreferences(PREFS_APP_LANGUAGES, MODE_PRIVATE);
        if (sp.getAll().isEmpty()) return;
        SharedPreferencesCompat.apply(sp.edit().clear());
    }

    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences,
            String key) {
        Log.i("PCKeyboard", "onSharedPreferenceChanged()");
        if (KeyboardNotification.PREF.equals(key)) KeyboardNotification.update(this);
        boolean needReload = false;
        Resources res = getResources();
        
        // Apply globally handled shared prefs
        sKeyboardSettings.sharedPreferenceChanged(sharedPreferences, key);
        if (sKeyboardSettings.hasFlag(GlobalKeyboardSettings.FLAG_PREF_NEED_RELOAD)) {
            needReload = true;
        }
        if (sKeyboardSettings.hasFlag(GlobalKeyboardSettings.FLAG_PREF_NEW_PUNC_LIST)) {
            initSuggestPuncList();
        }
        if (sKeyboardSettings.hasFlag(GlobalKeyboardSettings.FLAG_PREF_RECREATE_INPUT_VIEW)) {
            mKeyboardSwitcher.recreateInputView();
        }
        if (sKeyboardSettings.hasFlag(GlobalKeyboardSettings.FLAG_PREF_RESET_MODE_OVERRIDE)) {
            mKeyboardModeOverrideLandscape = 0;
            mKeyboardModeOverridePortrait = 0;
        }
        if (sKeyboardSettings.hasFlag(GlobalKeyboardSettings.FLAG_PREF_RESET_KEYBOARDS)) {
            toggleLanguage(true, true,false);
        }
        int unhandledFlags = sKeyboardSettings.unhandledFlags();
        if (unhandledFlags != GlobalKeyboardSettings.FLAG_PREF_NONE) {
            Log.w(TAG, "Not all flag settings handled, remaining=" + unhandledFlags);
        }

        if (GlobalKeyboardSettings.PREF_GESTURE_TYPING.equals(key)) {
            // Turning it on reads the word list of the language in use, off frees it
            mGestureEngine.setEnabled(sKeyboardSettings.gestureTyping);
            if (sKeyboardSettings.gestureTyping) {
                mGestureEngine.setLanguage(mLanguageSwitcher.getInputLanguage());
                updateGestureWords();
            }
        }
        if (PREF_SELECTED_LANGUAGES.equals(key)) {
            mLanguageSwitcher.loadLocales(sharedPreferences);
            mRefreshKeyboardRequired = true;
        } else if (PREF_RECORRECTION_ENABLED.equals(key)) {
            mReCorrectionEnabled = sharedPreferences.getBoolean(
                    PREF_RECORRECTION_ENABLED, res
                            .getBoolean(R.bool.default_recorrection_enabled));
            if (mReCorrectionEnabled) {
                // It doesn't work right on pre-Gingerbread phones.
                Toast.makeText(getApplicationContext(),
                        res.getString(R.string.recorrect_warning), Toast.LENGTH_LONG)
                        .show();
            }
        } else if (PREF_CONNECTBOT_TAB_HACK.equals(key)) {
            mTabHack = sharedPreferences.getBoolean(
                    PREF_CONNECTBOT_TAB_HACK, res
                            .getBoolean(R.bool.default_connectbot_tab_hack));
        } else if (PREF_REMEMBER_LANGUAGE_PER_APP.equals(key)) {
            mRememberLanguagePerApp = sharedPreferences.getBoolean(
                    PREF_REMEMBER_LANGUAGE_PER_APP, res
                            .getBoolean(R.bool.default_remember_language_per_app));
            if (!mRememberLanguagePerApp) forgetAppLanguages();
        } else if (PREF_INCOGNITO_PRIVATE_FIELDS.equals(key)) {
            mIncognitoPrivateFields = sharedPreferences.getBoolean(
                    PREF_INCOGNITO_PRIVATE_FIELDS, res
                            .getBoolean(R.bool.default_incognito_private_fields));
        } else if (PREF_INCOGNITO_ALWAYS.equals(key)) {
            mIncognitoAlways = sharedPreferences.getBoolean(
                    PREF_INCOGNITO_ALWAYS, res
                            .getBoolean(R.bool.default_incognito_always));
        } else if (PREF_LEARN_NEW_WORDS.equals(key)) {
            mLearnNewWords = sharedPreferences.getBoolean(
                    PREF_LEARN_NEW_WORDS, res
                            .getBoolean(R.bool.default_learn_new_words));
        } else if (PREF_FULLSCREEN_OVERRIDE.equals(key)) {
            mFullscreenOverride = sharedPreferences.getBoolean(
                    PREF_FULLSCREEN_OVERRIDE, res
                            .getBoolean(R.bool.default_fullscreen_override));
            needReload = true;
        } else if (PREF_FORCE_KEYBOARD_ON.equals(key)) {
            mForceKeyboardOn = sharedPreferences.getBoolean(
                    PREF_FORCE_KEYBOARD_ON, res
                            .getBoolean(R.bool.default_force_keyboard_on));
            needReload = true;
        } else if (PREF_EXTENSION_ROW_PORTRAIT.equals(key)) {
            // Applied on the next onStartInputView, which picks the keyboard by useExtension
            mExtensionRowPortrait = sharedPreferences.getBoolean(
                    PREF_EXTENSION_ROW_PORTRAIT, res.getBoolean(R.bool.default_extension_row_portrait));
        } else if (PREF_NAV_BAR_SPACE.equals(key)) {
            mNavBarSpace = sharedPreferences.getBoolean(
                    PREF_NAV_BAR_SPACE, res.getBoolean(R.bool.default_nav_bar_space));
            applyImeNavBarVisibility();
            if (mKeyboardSwitcher.getInputView() != null) mKeyboardSwitcher.getInputView().requestApplyInsets();
        } else if (PREF_SUGGESTIONS_IN_LANDSCAPE.equals(key)) {
            mSuggestionsInLandscape = sharedPreferences.getBoolean(
                    PREF_SUGGESTIONS_IN_LANDSCAPE, res
                            .getBoolean(R.bool.default_suggestions_in_landscape));
            // Respect the suggestion settings in legacy Gingerbread mode,
            // in portrait mode, or if suggestions in landscape enabled.
            mSuggestionForceOff = false;
            mSuggestionForceOn = false;
            setCandidatesViewShown(isCandidateStripVisible());
        } else if (PREF_SHOW_SUGGESTIONS.equals(key)) {
            mShowSuggestions = sharedPreferences.getBoolean(
                    PREF_SHOW_SUGGESTIONS, res.getBoolean(R.bool.default_suggestions));
            mSuggestionForceOff = false;
            mSuggestionForceOn = false;
            needReload = true;
        } else if (PREF_HEIGHT_PORTRAIT.equals(key)) {
            mHeightPortrait = getHeight(sharedPreferences,
                    PREF_HEIGHT_PORTRAIT, res.getString(R.string.default_height_portrait));
            needReload = true;
        } else if (PREF_HEIGHT_LANDSCAPE.equals(key)) {
            mHeightLandscape = getHeight(sharedPreferences,
                    PREF_HEIGHT_LANDSCAPE, res.getString(R.string.default_height_landscape));
            needReload = true;
        } else if (PREF_HINT_MODE.equals(key)) {
            LatinIME.sKeyboardSettings.hintMode = Integer.parseInt(sharedPreferences.getString(PREF_HINT_MODE,
                    res.getString(R.string.default_hint_mode)));
            needReload = true;
        } else if (PREF_LONGPRESS_TIMEOUT.equals(key)) {
               LatinIME.sKeyboardSettings.longpressTimeout = getPrefInt(sharedPreferences, PREF_LONGPRESS_TIMEOUT,
                       res.getString(R.string.default_long_press_duration));
        } else if (PREF_RENDER_MODE.equals(key)) {
            LatinIME.sKeyboardSettings.renderMode = getPrefInt(sharedPreferences, PREF_RENDER_MODE,
                    res.getString(R.string.default_render_mode));
            needReload = true;
        } else if (PREF_SWIPE_UP.equals(key)) {
            mSwipeUpAction = sharedPreferences.getString(PREF_SWIPE_UP, res.getString(R.string.default_swipe_up));
        } else if (PREF_SWIPE_DOWN.equals(key)) {
            mSwipeDownAction = sharedPreferences.getString(PREF_SWIPE_DOWN, res.getString(R.string.default_swipe_down));
        } else if (PREF_SWIPE_LEFT.equals(key)) {
            mSwipeLeftAction = sharedPreferences.getString(PREF_SWIPE_LEFT, res.getString(R.string.default_swipe_left));
        } else if (PREF_SWIPE_RIGHT.equals(key)) {
            mSwipeRightAction = sharedPreferences.getString(PREF_SWIPE_RIGHT, res.getString(R.string.default_swipe_right));
        } else if (PREF_VOL_UP.equals(key)) {
            mVolUpAction = sharedPreferences.getString(PREF_VOL_UP, res.getString(R.string.default_vol_up));
        } else if (PREF_VOL_DOWN.equals(key)) {
            mVolDownAction = sharedPreferences.getString(PREF_VOL_DOWN, res.getString(R.string.default_vol_down));
        } else if (PREF_VIBRATE_LEN.equals(key)) {
            mVibrateLen = getPrefInt(sharedPreferences, PREF_VIBRATE_LEN, getResources().getString(R.string.vibrate_duration_ms));
        } else if (PREF_VIBRATE_IN_DND.equals(key)) {
            mVibrateInDnd = sharedPreferences.getBoolean(PREF_VIBRATE_IN_DND, false);
        }

        updateKeyboardOptions();
        if (needReload) {
            mKeyboardSwitcher.makeKeyboards(true);
        }
    }

    private boolean doSwipeAction(String action) {
        //Log.i(TAG, "doSwipeAction + " + action);
        if (action == null || action.equals("") || action.equals("none")) {
            return false;
        } else if (action.equals("close")) {
            handleClose();
        } else if (action.equals("settings")) {
            launchSettings();
        } else if (action.equals("suggestions")) {
            if (mSuggestionForceOn) {
                mSuggestionForceOn = false;
                mSuggestionForceOff = true;
            } else if (mSuggestionForceOff) {
                mSuggestionForceOn = true;
                mSuggestionForceOff = false;                
            } else if (isPredictionWanted()) {
                mSuggestionForceOff = true;
            } else {
                mSuggestionForceOn = true;
            }
            setCandidatesViewShown(isCandidateStripVisible());
        } else if (action.equals("lang_prev")) {
            toggleLanguage(false, false,false);
        } else if (action.equals("lang_next")) {
            toggleLanguage(false, true,false);
        } else if (action.equals("one_hand_left") || action.equals("one_hand_right")) {
            // A second swipe the same way brings the full width back
            if (!canBeOneHanded()) return false;
            String side = action.equals("one_hand_left") ? "left" : "right";
            setOneHandMode(side.equals(sKeyboardSettings.oneHandMode) ? "off" : side);
        } else if (action.equals("full_mode")) {
            if (isPortrait()) {
                mKeyboardModeOverridePortrait = (mKeyboardModeOverridePortrait + 1) % mNumKeyboardModes;
            } else {
                mKeyboardModeOverrideLandscape = (mKeyboardModeOverrideLandscape + 1) % mNumKeyboardModes;
            }
            toggleLanguage(true, true,false);
        } else if (action.equals("extension")) {
            sKeyboardSettings.useExtension = !sKeyboardSettings.useExtension;
            reloadKeyboards();
        } else if (action.equals("height_up")) {
            if (isPortrait()) {
                mHeightPortrait += 5;
                if (mHeightPortrait > 70) mHeightPortrait = 70;
            } else {
                mHeightLandscape += 5;
                if (mHeightLandscape > 70) mHeightLandscape = 70;                
            }
            toggleLanguage(true, true,false);
        } else if (action.equals("height_down")) {
            if (isPortrait()) {
                mHeightPortrait -= 5;
                if (mHeightPortrait < 15) mHeightPortrait = 15;
            } else {
                mHeightLandscape -= 5;
                if (mHeightLandscape < 15) mHeightLandscape = 15;                
            }
            toggleLanguage(true, true,false);
        } else {
            Log.i(TAG, "Unsupported swipe action config: " + action);
        }
        return true;
    }

    public boolean swipeRight() {
        return doSwipeAction(mSwipeRightAction);
    }

    public boolean swipeLeft() {
        return doSwipeAction(mSwipeLeftAction);
    }

    public boolean swipeDown() {
        return doSwipeAction(mSwipeDownAction);
    }

    public boolean swipeUp() {
        return doSwipeAction(mSwipeUpAction);
    }

    public void onPress(int primaryCode) {
        InputConnection ic = getCurrentInputConnection();
        if (mKeyboardSwitcher.isVibrateAndSoundFeedbackRequired()) {
            vibrate();
            playKeyClick(primaryCode);
        }
        final boolean distinctMultiTouch = mKeyboardSwitcher
                .hasDistinctMultitouch();
        if (distinctMultiTouch && primaryCode == Keyboard.KEYCODE_SHIFT && mSelecting) {
            // Shift is on for a selection: this tap only turns it off (see onRelease)
            endSelecting();
            mShiftTapEndsSelection = true;
            mShiftKeyState.onPress();
        } else if (distinctMultiTouch && primaryCode == Keyboard.KEYCODE_SHIFT) {
            mShiftKeyState.onPress();
            startMultitouchShift();
        } else if (distinctMultiTouch
                && primaryCode == Keyboard.KEYCODE_MODE_CHANGE) {
            //*//changeKeyboardMode();    Pulya max: Fix of changing keyboard mode if extension is enabled
            // Switching under the finger moved the keys when the letters have the extension
            // row and the symbols don't; the keyboard view now follows the finger on the
            // screen through such a switch, so the momentary symbols key can switch here.
            if (sKeyboardSettings.momentarySymbols)
                changeKeyboardMode();
            mSymbolKeyState.onPress();
            mKeyboardSwitcher.setAutoModeSwitchStateMomentary();
        } else if (distinctMultiTouch
                && primaryCode == LatinKeyboardView.KEYCODE_CTRL_LEFT) {
            setModCtrl(!mModCtrl);
            mCtrlKeyState.onPress();
            sendCtrlKey(ic, true, true);
        } else if (distinctMultiTouch
                && primaryCode == LatinKeyboardView.KEYCODE_ALT_LEFT) {
            setModAlt(!mModAlt);
            mAltKeyState.onPress();
            sendAltKey(ic, true, true);
        } else if (distinctMultiTouch
                && primaryCode == LatinKeyboardView.KEYCODE_META_LEFT) {
            setModMeta(!mModMeta);
            mMetaKeyState.onPress();
            sendMetaKey(ic, true, true);
        } else if (distinctMultiTouch
                && primaryCode == LatinKeyboardView.KEYCODE_FN) {
            //*//setModFn(!mModFn);        Pulya max: Fix of changing keyboard mode if extension is enabled
            mFnKeyState.onPress();
        } else {
            mShiftKeyState.onOtherKeyPressed();
            mSymbolKeyState.onOtherKeyPressed();
            mCtrlKeyState.onOtherKeyPressed();
            mAltKeyState.onOtherKeyPressed();
            mMetaKeyState.onOtherKeyPressed();
            mFnKeyState.onOtherKeyPressed();
        }
    }

    public void onRelease(int primaryCode) {
        // Reset any drag flags in the keyboard
        ((LatinKeyboard) mKeyboardSwitcher.getInputView().getKeyboard())
                .keyReleased();
        // vibrate();
        final boolean distinctMultiTouch = mKeyboardSwitcher
                .hasDistinctMultitouch();
        InputConnection ic = getCurrentInputConnection();
        if (distinctMultiTouch && primaryCode == Keyboard.KEYCODE_SHIFT && mShiftTapEndsSelection) {
            mShiftTapEndsSelection = false;
            mShiftKeyState.onRelease();
            resetShift();
        } else if (distinctMultiTouch && primaryCode == Keyboard.KEYCODE_SHIFT) {
            if (mShiftKeyState.isChording()) {
                resetMultitouchShift();
            } else if (!mKeyboardSwitcher.getInputView().isInSlidingKeyInput()
                    && changeSelectionCase()) {
                // the tap went to the selected text, Shift stays as it was before the press
                // (not when the finger slid off Shift onto a letter: that's one capital)
                handleShiftInternal(true, mSavedShiftState);
            } else {
                commitMultitouchShift();
            }
            mShiftKeyState.onRelease();
        } else if (distinctMultiTouch
                && primaryCode == Keyboard.KEYCODE_MODE_CHANGE) {
            // Snap back to the previous keyboard mode if the user chords the
            // mode change key and
            // other key, then released the mode change key.

            //if (mKeyboardSwitcher.isInChordingAutoModeSwitchState())
                //*//changeKeyboardMode();    Pulya max: Fix of changing keyboard mode if extension is enabled
            if (sKeyboardSettings.momentarySymbols
                    && mKeyboardSwitcher.isInChordingAutoModeSwitchState())
                changeKeyboardMode();
            mSymbolKeyState.onRelease();
        } else if (distinctMultiTouch
                && primaryCode == LatinKeyboardView.KEYCODE_CTRL_LEFT) {
            if (mCtrlKeyState.isChording()) {
                setModCtrl(false);
            }
            sendCtrlKey(ic, false, true);
            mCtrlKeyState.onRelease();
        } else if (distinctMultiTouch
                && primaryCode == LatinKeyboardView.KEYCODE_ALT_LEFT) {
            if (mAltKeyState.isChording()) {
                setModAlt(false);
            }
            sendAltKey(ic, false, true);
            mAltKeyState.onRelease();
        } else if (distinctMultiTouch
                && primaryCode == LatinKeyboardView.KEYCODE_META_LEFT) {
            if (mMetaKeyState.isChording()) {
                setModMeta(false);
            }
            sendMetaKey(ic, false, true);
            mMetaKeyState.onRelease();
        } else if (distinctMultiTouch
                && primaryCode == LatinKeyboardView.KEYCODE_FN) {
            /*if (mFnKeyState.isChording()) {
                setModFn(false);
            }*/
            mFnKeyState.onRelease();
        }
        // WARNING: Adding a chording modifier key? Make sure you also
        // edit PointerTracker.isModifierInternal(), otherwise it will
        // force a release event instead of chording.
    }

    // receive ringer mode changes to detect silent mode
    private BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateRingerMode();
        }
    };

    // update flags for silent mode
    private void updateRingerMode() {
        if (mAudioManager == null) {
            mAudioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        }
        if (mAudioManager != null) {
            mSilentMode = (mAudioManager.getRingerMode() != AudioManager.RINGER_MODE_NORMAL);
        }
    }

    private float getKeyClickVolume() {
        if (mAudioManager == null) return 0.0f; // shouldn't happen
        
        // The volume calculations are poorly documented, this is the closest I could
        // find for explaining volume conversions:
        // http://developer.android.com/reference/android/media/MediaPlayer.html#setAuxEffectSendLevel(float)
        //
        //   Note that the passed level value is a raw scalar. UI controls should be scaled logarithmically:
        //   the gain applied by audio framework ranges from -72dB to 0dB, so an appropriate conversion 
        //   from linear UI input x to level is: x == 0 -> level = 0 0 < x <= R -> level = 10^(72*(x-R)/20/R)
        
        int method = sKeyboardSettings.keyClickMethod; // See click_method_values in strings.xml
        if (method == 0) return FX_VOLUME;
        
        float targetVol = sKeyboardSettings.keyClickVolume;

        if (method > 1) {
            // TODO(klausw): on some devices the media volume controls the click volume?
            // If that's the case, try to set a relative target volume.
            int mediaMax = mAudioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int mediaVol = mAudioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            //Log.i(TAG, "getKeyClickVolume relative, media vol=" + mediaVol + "/" + mediaMax);
            float channelVol = (float) mediaVol / mediaMax;
            if (method == 2) {
                targetVol *= channelVol;
            } else if (method == 3) {
                if (channelVol == 0) return 0.0f; // Channel is silent, won't get audio
                targetVol = Math.min(targetVol / channelVol, 1.0f); // Cap at 1.0
            }
        }
        // Set absolute volume, treating the percentage as a logarithmic control
        float vol = (float) Math.pow(10.0, FX_VOLUME_RANGE_DB * (targetVol - 1) / 20);
        //Log.i(TAG, "getKeyClickVolume absolute, target=" + targetVol + " amp=" + vol);
        return vol;
    }
    
    private void playKeyClick(int primaryCode) {
        // if mAudioManager is null, we don't have the ringer state yet
        // mAudioManager will be set by updateRingerMode
        if (mAudioManager == null) {
            if (mKeyboardSwitcher.getInputView() != null) {
                updateRingerMode();
            }
        }
        if (mSoundOn && !mSilentMode) {
            // FIXME: Volume and enable should come from UI settings
            // FIXME: These should be triggered after auto-repeat logic
            int sound = AudioManager.FX_KEYPRESS_STANDARD;
            switch (primaryCode) {
            case Keyboard.KEYCODE_DELETE:
                sound = AudioManager.FX_KEYPRESS_DELETE;
                break;
            case ASCII_ENTER:
                sound = AudioManager.FX_KEYPRESS_RETURN;
                break;
            case ASCII_SPACE:
                sound = AudioManager.FX_KEYPRESS_SPACEBAR;
                break;
            }
            mAudioManager.playSoundEffect(sound, getKeyClickVolume());
        }
    }

    /**
     * The vibration and click of a key press for buttons outside the keys (emoji panel,
     * clipboard window), following the same settings.
     */
    void buttonFeedback(int primaryCode) {
        vibrate();
        playKeyClick(primaryCode);
    }

    /** Key-press feedback the moment a button is touched, like the keys give it. */
    View.OnTouchListener feedbackOnTouch(final int primaryCode) {
        return (v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) buttonFeedback(primaryCode);
            return false; // the button still handles the touch (ripple, click)
        };
    }

    private void vibrate() {
        if (!mVibrateOn) {
            return;
        }
        vibrate(mVibrateLen);
    }

    void vibrate(int len) {
        Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null) {
            if (mVibrateInDnd) {
                vibrateUnmuted(v, len);
            } else {
                v.vibrate(len);
            }
            return;
        }

        if (mKeyboardSwitcher.getInputView() != null) {
            mKeyboardSwitcher.getInputView().performHapticFeedback(
                    HapticFeedbackConstants.KEYBOARD_TAP,
                    HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        }
    }
    
    /**
     * A vibration with the accessibility usage (pref_vibrate_in_dnd). Do Not Disturb never mutes
     * it (AudioAttributes.SUPPRESSIBLE_NEVER), while a plain vibrate() counts as media there and
     * is silenced in "Alarms only" and "Total silence". Newer Android versions also don't turn
     * it off with the system touch feedback switch. No permission needed, unlike the flag that
     * bypasses the interruption policy. Battery saver still stops it.
     */
    @SuppressWarnings("deprecation")
    private static void vibrateUnmuted(Vibrator v, int len) {
        if (Build.VERSION.SDK_INT >= 33) {
            v.vibrate(VibrationEffect.createOneShot(len, VibrationEffect.DEFAULT_AMPLITUDE),
                    VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ACCESSIBILITY));
        } else {
            v.vibrate(len, new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
        }
    }

    /* package */void promoteToUserDictionary(String word, int frequency) {
        if (mUserDictionary.isValidWord(word))
            return;
        mUserDictionary.addWord(word, frequency);
    }

    /* package */WordComposer getCurrentWord() {
        return mWord;
    }

    /* package */boolean getPopupOn() {
        return mPopupOn;
    }

    private void updateCorrectionMode() {
        mHasDictionary = mSuggest != null ? mSuggest.hasMainDictionary()
                : false;
        mAutoCorrectOn = (mAutoCorrectEnabled || mQuickFixes)
                && !mInputTypeNoAutoCorrect && mHasDictionary;
        mCorrectionMode = (mAutoCorrectOn && mAutoCorrectEnabled) ? Suggest.CORRECTION_FULL
                : (mAutoCorrectOn ? Suggest.CORRECTION_BASIC
                        : Suggest.CORRECTION_NONE);
        mCorrectionMode = (mBigramSuggestionEnabled && mAutoCorrectOn && mAutoCorrectEnabled) ? Suggest.CORRECTION_FULL_BIGRAM
                : mCorrectionMode;
        if (mSuggestionForceOff) {
            mAutoCorrectOn = false;
            mCorrectionMode = Suggest.CORRECTION_NONE;
        }
        if (mSuggest != null) {
            mSuggest.setCorrectionMode(mCorrectionMode);
        }
    }

    private void updateAutoTextEnabled(Locale systemLocale) {
        if (mSuggest == null)
            return;
        boolean different = !systemLocale.getLanguage().equalsIgnoreCase(
                mInputLocale.substring(0, 2));
        mSuggest.setAutoTextEnabled(!different && mQuickFixes);
    }

    protected void launchSettings() {
        launchSettings(LatinIMESettings.class);
    }

    protected void launchSettings(
            Class<? extends android.app.Activity> settingsClass) {
        handleClose();
        Intent intent = new Intent();
        intent.setClass(LatinIME.this, settingsClass);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private void loadSettings() {
        // Get the settings preferences
        SharedPreferences sp = PreferenceManager
                .getDefaultSharedPreferences(this);
        mVibrateOn = sp.getBoolean(PREF_VIBRATE_ON, false);
        mVibrateLen = getPrefInt(sp, PREF_VIBRATE_LEN, getResources().getString(R.string.vibrate_duration_ms));
        mVibrateInDnd = sp.getBoolean(PREF_VIBRATE_IN_DND, false);
        mSoundOn = sp.getBoolean(PREF_SOUND_ON, false);
        mPopupOn = sp.getBoolean(PREF_POPUP_ON, mResources
                .getBoolean(R.bool.default_popup_preview));
        mAutoCapPref = sp.getBoolean(PREF_AUTO_CAP, getResources().getBoolean(
                R.bool.default_auto_cap));
        mQuickFixes = sp.getBoolean(PREF_QUICK_FIXES, true);

        mShowSuggestions = sp.getBoolean(PREF_SHOW_SUGGESTIONS, mResources
                .getBoolean(R.bool.default_suggestions));

        // the same default as the setting shows (prefs_advanced): the mic on the symbols keys
        final String voiceMode = sp.getString(PREF_VOICE_MODE,
                getString(R.string.voice_mode_symbols));
        boolean enableVoice = !voiceMode
                .equals(getString(R.string.voice_mode_off))
                && mEnableVoiceButton;
        boolean voiceOnPrimary = voiceMode
                .equals(getString(R.string.voice_mode_main));
        if (mKeyboardSwitcher != null
                && (enableVoice != mEnableVoice || voiceOnPrimary != mVoiceOnPrimary)) {
            mKeyboardSwitcher.setVoiceMode(enableVoice, voiceOnPrimary);
        }
        mEnableVoice = enableVoice;
        mVoiceOnPrimary = voiceOnPrimary;

        // Independent of the strip: autocorrect works with the strip hidden
        mAutoCorrectEnabled = sp.getBoolean(PREF_AUTO_COMPLETE, mResources
                .getBoolean(R.bool.enable_autocorrect));
        // mBigramSuggestionEnabled = sp.getBoolean(
        // PREF_BIGRAM_SUGGESTIONS, true) & mShowSuggestions;
        updateCorrectionMode();
        updateAutoTextEnabled(mResources.getConfiguration().locale);
        mLanguageSwitcher.loadLocales(sp);
        mAutoCapActive = mAutoCapPref && mLanguageSwitcher.allowAutoCap();
        mDeadKeysActive = mLanguageSwitcher.allowDeadKeys();
    }

    private void initSuggestPuncList() {
        mSuggestPuncList = new ArrayList<CharSequence>();
        String suggestPuncs = sKeyboardSettings.suggestedPunctuation;
        String defaultPuncs = getResources().getString(R.string.suggested_punctuations_default);
        if (suggestPuncs.equals(defaultPuncs) || suggestPuncs.equals("")) {
            // Not user-configured, load the language-specific default.
            suggestPuncs = getResources().getString(R.string.suggested_punctuations);
        }
        if (suggestPuncs != null) {
            for (int i = 0; i < suggestPuncs.length(); i++) {
                mSuggestPuncList.add(suggestPuncs.subSequence(i, i + 1));
            }
        }
        setNextSuggestions();
    }

    private boolean isSuggestedPunctuation(int code) {
        return sKeyboardSettings.suggestedPunctuation.contains(String.valueOf((char) code));
    }

    private void showOptionsMenu() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setCancelable(true);
        builder.setIcon(R.drawable.ic_dialog_keyboard);
        builder.setNegativeButton(android.R.string.cancel, null);
        CharSequence itemSettings = getString(R.string.english_ime_settings);
        CharSequence itemInputMethod = getString(R.string.selectInputMethod);
        builder.setItems(new CharSequence[] { itemInputMethod, itemSettings },
                new DialogInterface.OnClickListener() {

                    public void onClick(DialogInterface di, int position) {
                        di.dismiss();
                        switch (position) {
                        case POS_SETTINGS:
                            launchSettings();
                            break;
                        case POS_METHOD:
                            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                                    .showInputMethodPicker();
                            break;
                        }
                    }
                });
        builder.setTitle(mResources
                .getString(R.string.english_ime_input_options));
        mOptionsDialog = builder.create();
        Window window = mOptionsDialog.getWindow();
        WindowManager.LayoutParams lp = window.getAttributes();
        lp.token = mKeyboardSwitcher.getInputView().getWindowToken();
        lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
        window.setAttributes(lp);
        window.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        mOptionsDialog.show();
    }

    public void changeKeyboardMode() {
        KeyboardSwitcher switcher = mKeyboardSwitcher;
        if (switcher.isAlphabetMode()) {
            mSavedShiftState = getShiftState();
        }
        switcher.toggleSymbols();
        if (switcher.isAlphabetMode()) {
            switcher.setShiftState(mSavedShiftState);
        }

        updateShiftKeyState(getCurrentInputEditorInfo());
    }

    public static <E> ArrayList<E> newArrayList(E... elements) {
        int capacity = (elements.length * 110) / 100 + 5;
        ArrayList<E> list = new ArrayList<E>(capacity);
        Collections.addAll(list, elements);
        return list;
    }

    @Override
    protected void dump(FileDescriptor fd, PrintWriter fout, String[] args) {
        super.dump(fd, fout, args);

        final Printer p = new PrintWriterPrinter(fout);
        p.println("LatinIME state :");
        p.println("  Keyboard mode = " + mKeyboardSwitcher.getKeyboardMode());
        p.println("  mComposing=" + mComposing.toString());
        p.println("  mPredictionOnForMode=" + mPredictionOnForMode);
        p.println("  mCorrectionMode=" + mCorrectionMode);
        p.println("  mPredicting=" + mPredicting);
        p.println("  mAutoCorrectOn=" + mAutoCorrectOn);
        p.println("  mAutoSpace=" + mAutoSpace);
        p.println("  mCompletionOn=" + mCompletionOn);
        p.println("  TextEntryState.state=" + TextEntryState.getState());
        p.println("  mSoundOn=" + mSoundOn);
        p.println("  mVibrateOn=" + mVibrateOn);
        p.println("  mVibrateInDnd=" + mVibrateInDnd);
        p.println("  mPopupOn=" + mPopupOn);
    }

    // Characters per second measurement

    private long mLastCpsTime;
    private static final int CPS_BUFFER_SIZE = 16;
    private long[] mCpsIntervals = new long[CPS_BUFFER_SIZE];
    private int mCpsIndex;
    private static Pattern NUMBER_RE = Pattern.compile("(\\d+).*");

    private void measureCps() {
        long now = System.currentTimeMillis();
        if (mLastCpsTime == 0)
            mLastCpsTime = now - 100; // Initial
        mCpsIntervals[mCpsIndex] = now - mLastCpsTime;
        mLastCpsTime = now;
        mCpsIndex = (mCpsIndex + 1) % CPS_BUFFER_SIZE;
        long total = 0;
        for (int i = 0; i < CPS_BUFFER_SIZE; i++)
            total += mCpsIntervals[i];
        System.out.println("CPS = " + ((CPS_BUFFER_SIZE * 1000f) / total));
    }

    public void onAutoCompletionStateChanged(boolean isAutoCompletion) {
        mKeyboardSwitcher.onAutoCompletionStateChanged(isAutoCompletion);
    }

    static int getIntFromString(String val, int defVal) {
        Matcher num = NUMBER_RE.matcher(val);
        if (!num.matches()) return defVal;
        return Integer.parseInt(num.group(1));
    }

    static int getPrefInt(SharedPreferences prefs, String prefName, int defVal) {
        String prefVal = prefs.getString(prefName, Integer.toString(defVal));
        //Log.i("PCKeyboard", "getPrefInt " + prefName + " = " + prefVal + ", default " + defVal);
        return getIntFromString(prefVal, defVal);
    }

    static int getPrefInt(SharedPreferences prefs, String prefName, String defStr) {
        int defVal = getIntFromString(defStr, 0);
        return getPrefInt(prefs, prefName, defVal);
    }

    static int getHeight(SharedPreferences prefs, String prefName, String defVal) {
        int val = getPrefInt(prefs, prefName, defVal);
        if (val < 15)
            val = 15;
        if (val > 75)
            val = 75;
        return val;
    }
}
