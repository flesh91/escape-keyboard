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

import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Keeps the content of the app's screens centred in landscape. The camera cutout (or a side
 * navigation bar) is on one side only, and the CoordinatorLayout under the toolbar already
 * keeps its children clear of it; padding by the insets again pushed the cards twice as far
 * from that side and left the other edge bare. Here both sides end up with the larger of the
 * two insets in all, whatever the parents already kept clear.
 */
final class CenteredInsets {
    private CenteredInsets() {}

    /** Pads v: the sides as above, the bottom by the navigation bar plus bottomExtra. */
    static void pad(View v, int bottomExtra) {
        final int[] insets = new int[3]; // left, right, bottom
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, w) -> {
            read(w, insets);
            update(view, view, insets, bottomExtra, -1);
            return w;
        });
        // After every layout: a parent may have moved the view in the window (the list of a
        // settings fragment keeps its own bounds when the container around it shifts)
        v.getViewTreeObserver().addOnGlobalLayoutListener(
                () -> update(v, v, insets, bottomExtra, -1));
    }

    /**
     * Gives v (in a LinearLayout or FrameLayout) side margins of baseMargin plus what centring
     * needs, measured at its parent.
     */
    static void margins(View v, int baseMargin) {
        final int[] insets = new int[3];
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, w) -> {
            read(w, insets);
            View parent = (View) view.getParent();
            if (parent != null) update(view, parent, insets, 0, baseMargin);
            return w;
        });
        v.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            View parent = (View) v.getParent();
            if (parent != null) update(v, parent, insets, 0, baseMargin);
        });
    }

    /**
     * The large title and the toolbar (back arrow, small title) get the same extra space as the
     * content below, so the title starts on the line of the cards.
     */
    static void titleBar(com.google.android.material.appbar.CollapsingToolbarLayout bar,
            View toolbar) {
        final int baseStart = bar.getExpandedTitleMarginStart();
        final int baseEnd = bar.getExpandedTitleMarginEnd();
        final int padLeft = toolbar.getPaddingLeft(), padRight = toolbar.getPaddingRight();
        final int[] insets = new int[3];
        final Runnable apply = () -> {
            int[] extra = extraSides(bar, insets);
            if (bar.getExpandedTitleMarginStart() != baseStart + extra[0]
                    || bar.getExpandedTitleMarginEnd() != baseEnd + extra[1]) {
                bar.setExpandedTitleMarginStart(baseStart + extra[0]);
                bar.setExpandedTitleMarginEnd(baseEnd + extra[1]);
            }
            if (toolbar.getPaddingLeft() != padLeft + extra[0]
                    || toolbar.getPaddingRight() != padRight + extra[1]) {
                toolbar.setPadding(padLeft + extra[0], toolbar.getPaddingTop(),
                        padRight + extra[1], toolbar.getPaddingBottom());
            }
        };
        // Read from the window: the bar keeps its own insets listener, which collapsing the
        // title under the status bar needs
        bar.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            WindowInsetsCompat w = ViewCompat.getRootWindowInsets(bar);
            if (w == null) return;
            read(w, insets);
            apply.run();
        });
    }

    /** What v needs on its left and right on top of what its parents keep clear. */
    private static int[] extraSides(View v, int[] insets) {
        View root = v.getRootView();
        int appliedLeft = 0, appliedRight = 0;
        if (root.getWidth() > 0 && v.getWidth() > 0) {
            int[] loc = new int[2];
            v.getLocationInWindow(loc);
            appliedLeft = Math.max(0, loc[0]);
            appliedRight = Math.max(0, root.getWidth() - loc[0] - v.getWidth());
        }
        int side = Math.max(insets[0], insets[1]);
        return new int[] { Math.max(0, side - appliedLeft), Math.max(0, side - appliedRight) };
    }

    private static void read(WindowInsetsCompat w, int[] insets) {
        Insets bars = w.getInsets(WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout());
        insets[0] = bars.left;
        insets[1] = bars.right;
        // The keyboard too (adjustResize): what is below stays reachable by scrolling
        insets[2] = Math.max(bars.bottom, w.getInsets(WindowInsetsCompat.Type.ime()).bottom);
    }

    /** baseMargin < 0: padding of v; else margins of v. measured: where the parents stop. */
    private static void update(View v, View measured, int[] insets, int bottomExtra, int baseMargin) {
        int[] extra = extraSides(measured, insets);
        int left = extra[0], right = extra[1];
        if (baseMargin < 0) {
            int bottom = insets[2] + bottomExtra;
            if (left != v.getPaddingLeft() || right != v.getPaddingRight()
                    || bottom != v.getPaddingBottom()) {
                v.setPadding(left, v.getPaddingTop(), right, bottom);
            }
        } else if (v.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            if (p.leftMargin != baseMargin + left || p.rightMargin != baseMargin + right) {
                p.leftMargin = baseMargin + left;
                p.rightMargin = baseMargin + right;
                v.setLayoutParams(p);
            }
        }
    }
}
