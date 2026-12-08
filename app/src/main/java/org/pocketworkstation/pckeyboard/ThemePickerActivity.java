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
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

/**
 * Keyboard themes as cards, each with a small keyboard in its colours. The themes that come
 * in light and dark are on top, split in half; the one in use shows its choice of "auto"
 * (as the system), light or dark. The themes with one variant are below.
 */
public class ThemePickerActivity extends SettingsActivity {

    // The themes in the order shown: ids of KeyboardSwitcher.THEMES and their names
    static final int[] THEME_IDS = {8, 11, 13, 14, 15, 18, 5, 12, 19, 7, 0, 1, 2};
    static final int[] THEME_NAMES = {
        R.string.theme_name_google, R.string.theme_name_you, R.string.theme_name_cupertino,
        R.string.theme_name_keycap, R.string.theme_name_mech, R.string.theme_name_retro,
        R.string.theme_name_material, R.string.layout_graphite, R.string.layout_photo,
        R.string.layout_material_black, R.string.layout_ics, R.string.layout_gingerbread,
        R.string.layout_stone_bold,
    };

    @Override
    protected Fragment createFragment() {
        return new Picker();
    }

    /** "Google · follows system theme", "Keycap · Dark", "Graphite": the setting's summary. */
    static CharSequence summary(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        KeyboardSwitcher.migrateThemePrefs(prefs);
        int id = Integer.parseInt(prefs.getString(KeyboardSwitcher.PREF_KEYBOARD_LAYOUT,
                KeyboardSwitcher.DEFAULT_LAYOUT_ID));
        String name = null;
        for (int i = 0; i < THEME_IDS.length; i++) {
            if (THEME_IDS[i] == id) name = context.getString(THEME_NAMES[i]);
        }
        if (name == null) return null;
        if (!KeyboardSwitcher.hasLightAndDark(id)) return name;
        String variant = KeyboardSwitcher.variant(prefs, id);
        if (KeyboardSwitcher.VARIANT_AUTO.equals(variant)) {
            return context.getString(R.string.theme_summary_auto, name);
        }
        return context.getString(R.string.theme_summary_variant, name, context.getString(
                KeyboardSwitcher.VARIANT_DARK.equals(variant) ? R.string.theme_variant_dark
                        : R.string.theme_variant_light));
    }

    public static class Picker extends Fragment {
        private SharedPreferences mPrefs;
        private final List<MaterialCardView> mCards = new ArrayList<>();
        private final List<ThemePreviewView> mPreviews = new ArrayList<>();
        private final List<MaterialButtonToggleGroup> mModes = new ArrayList<>();
        // Over the mode buttons of a theme not in use: its first tap only makes it the one
        private final List<View> mModeCovers = new ArrayList<>();
        private int mPrimary, mOutline;
        private boolean mRefreshing;

        @Override
        public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                                 @Nullable Bundle savedInstanceState) {
            Context ctx = requireContext();
            float d = getResources().getDisplayMetrics().density;
            mPrefs = PreferenceManager.getDefaultSharedPreferences(ctx);
            KeyboardSwitcher.migrateThemePrefs(mPrefs);
            mPrimary = color(ctx, androidx.appcompat.R.attr.colorPrimary);
            mOutline = color(ctx, com.google.android.material.R.attr.colorOutlineVariant);

            NestedScrollView scroll = new NestedScrollView(ctx);
            scroll.setClipToPadding(false);
            LinearLayout column = new LinearLayout(ctx);
            column.setOrientation(LinearLayout.VERTICAL);
            int pad = (int) (10 * d);
            column.setPadding(pad, 0, pad, pad);
            scroll.addView(column);

            GridLayout paired = section(ctx, column, R.string.theme_section_paired, d);
            GridLayout single = section(ctx, column, R.string.theme_section_single, d);
            for (int i = 0; i < THEME_IDS.length; i++) {
                boolean both = KeyboardSwitcher.hasLightAndDark(THEME_IDS[i]);
                addCard(ctx, both ? paired : single, i, both, d);
            }

            ViewCompat.setOnApplyWindowInsetsListener(scroll, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                        | WindowInsetsCompat.Type.displayCutout());
                v.setPadding(bars.left, 0, bars.right, bars.bottom);
                return insets;
            });
            refresh();
            return scroll;
        }

        private static int color(Context ctx, int attr) {
            TypedValue tv = new TypedValue();
            ctx.getTheme().resolveAttribute(attr, tv, true);
            return tv.data;
        }

        /** A heading like a settings category, and the grid of its cards, two to a row. */
        private GridLayout section(Context ctx, LinearLayout column, int title, float d) {
            TextView heading = new TextView(ctx);
            heading.setText(title);
            heading.setTextSize(14);
            heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            heading.setTextColor(mPrimary);
            heading.setPadding((int) (8 * d), (int) (16 * d), 0, (int) (4 * d));
            column.addView(heading);
            GridLayout grid = new GridLayout(ctx);
            grid.setColumnCount(2);
            column.addView(grid, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return grid;
        }

        private void addCard(Context ctx, GridLayout grid, int index, boolean both, float d) {
            final int id = THEME_IDS[index];
            int gap = (int) (6 * d);
            MaterialCardView card = new MaterialCardView(ctx);
            card.setRadius(16 * d);
            card.setCardElevation(0);
            card.setCheckable(true);
            card.setCheckedIcon(null);  // the outline marks the theme in use
            LinearLayout inner = new LinearLayout(ctx);
            inner.setOrientation(LinearLayout.VERTICAL);
            inner.setPadding(gap, gap, gap, gap);
            ThemePreviewView preview = new ThemePreviewView(ctx);
            inner.addView(preview, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) (86 * d)));
            TextView name = new TextView(ctx);
            name.setText(THEME_NAMES[index]);
            name.setTextSize(14);
            name.setGravity(Gravity.CENTER);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setPadding(0, gap, 0, 0);
            inner.addView(name);
            MaterialButtonToggleGroup mode = null;
            View cover = null;
            if (both) {
                // Auto, light, dark: on every card, so each theme keeps its own choice
                // and the cards stay the same size
                mode = new MaterialButtonToggleGroup(ctx);
                mode.setSingleSelection(true);
                mode.setSelectionRequired(true);
                mode.addView(modeButton(ctx, R.string.theme_variant_auto_short, 0,
                        R.string.theme_variant_auto, d), modeParams(1.4f));
                mode.addView(modeButton(ctx, 0, R.drawable.ic_light_mode,
                        R.string.theme_variant_light, d), modeParams(1f));
                mode.addView(modeButton(ctx, 0, R.drawable.ic_dark_mode,
                        R.string.theme_variant_dark, d), modeParams(1f));
                final MaterialButtonToggleGroup group = mode;
                mode.addOnButtonCheckedListener((g, buttonId, checked) -> {
                    if (!checked || mRefreshing) return;
                    int which = g.indexOfChild(g.findViewById(buttonId));
                    String v = which == 1 ? KeyboardSwitcher.VARIANT_LIGHT
                            : which == 2 ? KeyboardSwitcher.VARIANT_DARK : KeyboardSwitcher.VARIANT_AUTO;
                    mPrefs.edit().putString(KeyboardSwitcher.variantKey(id), v).apply();
                    refresh();
                });
                // The buttons with a cover: on a card not in use they look off, and a tap
                // on them chooses the theme, as a tap anywhere else on the card does
                FrameLayout box = new FrameLayout(ctx);
                box.addView(group, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                cover = new View(ctx);
                cover.setOnClickListener(v -> choose(id));
                box.addView(cover, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = gap;
                inner.addView(box, lp);
            }
            card.addView(inner);
            card.setOnClickListener(v -> choose(id));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED, GridLayout.TOP),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.setMargins(gap, gap, gap, gap);
            grid.addView(card, lp);
            mCards.add(card);
            mPreviews.add(preview);
            mModes.add(mode);
            mModeCovers.add(cover);
        }

        private void choose(int id) {
            mPrefs.edit().putString(KeyboardSwitcher.PREF_KEYBOARD_LAYOUT,
                    String.valueOf(id)).apply();
            refresh();
        }

        private static LinearLayout.LayoutParams modeParams(float weight) {
            return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        }

        private static MaterialButton modeButton(Context ctx, int text, int icon, int description, float d) {
            MaterialButton b = new MaterialButton(ctx, null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            b.setId(View.generateViewId());
            if (text != 0) b.setText(text);
            if (icon != 0) {
                b.setIconResource(icon);
                b.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
                b.setIconPadding(0);
                b.setIconSize((int) (18 * d));
            }
            b.setContentDescription(ctx.getString(description));
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setMinHeight((int) (36 * d));
            b.setMinimumHeight((int) (36 * d));
            b.setInsetTop(0);
            b.setInsetBottom(0);
            b.setPadding(0, 0, 0, 0);
            b.setTextSize(13);
            return b;
        }

        /** The cards as the settings now are: the one in use outlined, with its choice. */
        private void refresh() {
            Context ctx = requireContext();
            float d = getResources().getDisplayMetrics().density;
            int chosen = Integer.parseInt(mPrefs.getString(KeyboardSwitcher.PREF_KEYBOARD_LAYOUT,
                    KeyboardSwitcher.DEFAULT_LAYOUT_ID));
            mRefreshing = true;
            for (int i = 0; i < mCards.size(); i++) {
                int id = THEME_IDS[i];
                boolean selected = id == chosen;
                MaterialCardView card = mCards.get(i);
                card.setChecked(selected);
                card.setStrokeWidth(selected ? (int) (2 * d) : (int) d);
                card.setStrokeColor(selected ? mPrimary : mOutline);
                MaterialButtonToggleGroup mode = mModes.get(i);
                if (mode == null) {
                    mPreviews.get(i).setTheme(KeyboardSwitcher.themeLayout(id, false));
                    continue;
                }
                String v = KeyboardSwitcher.variant(mPrefs, id);
                int light = KeyboardSwitcher.themeLayout(id, false);
                int dark = KeyboardSwitcher.themeLayout(id, true);
                // Auto shows both halves; a fixed choice shows that one
                if (KeyboardSwitcher.VARIANT_LIGHT.equals(v)) {
                    mPreviews.get(i).setTheme(light);
                } else if (KeyboardSwitcher.VARIANT_DARK.equals(v)) {
                    mPreviews.get(i).setTheme(dark);
                } else {
                    mPreviews.get(i).setThemes(light, dark);
                }
                // the theme in use takes the choice; the others show theirs, dimmed
                mode.setAlpha(selected ? 1f : 0.38f);
                mModeCovers.get(i).setVisibility(selected ? View.GONE : View.VISIBLE);
                int which = KeyboardSwitcher.VARIANT_LIGHT.equals(v) ? 1
                        : KeyboardSwitcher.VARIANT_DARK.equals(v) ? 2 : 0;
                mode.check(mode.getChildAt(which).getId());
            }
            mRefreshing = false;
        }
    }
}
