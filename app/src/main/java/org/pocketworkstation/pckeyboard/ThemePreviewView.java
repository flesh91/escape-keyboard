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
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.Xml;
import android.view.View;

import org.xmlpull.v1.XmlPullParser;

/**
 * A small keyboard drawn with a theme's own case, keycaps and text colours (read from its
 * input_*.xml layout), for the theme picker. With two layouts, the left half shows the
 * first (light) and the right half the second (dark).
 */
final class ThemePreviewView extends View {
    private static final String[][] ROWS = {
        {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
        {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
        {"⇧", "z", "x", "c", "v", "b", "n", "m", "⌫"},
        {"?123", " ", "↵"},
    };
    private static final int[] STATE_LETTER = {};
    private static final int[] STATE_SHIFT = {android.R.attr.state_checkable};
    private static final int[] STATE_FUNCTION = {android.R.attr.state_single};

    /** What a theme's keyboard is drawn with. */
    private static final class Look {
        Drawable background, key, enter, space;
        int text = 0xFF000000, functionText, accentText, spaceText;
    }

    private int mLayout, mSecondLayout;
    private Look mLook, mSecond;
    // the look being drawn
    private Drawable mBackground, mKey, mEnter, mSpace;
    private int mText, mFunctionText, mAccentText, mSpaceText;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mClip = new Path();
    private final RectF mRect = new RectF();

    ThemePreviewView(Context context) {
        super(context);
        mPaint.setTextAlign(Paint.Align.CENTER);
    }

    /** Shows the theme of this layout (an input_*.xml). */
    void setTheme(int layout) {
        setThemes(layout, 0);
    }

    /** The light layout on the left half and the dark one on the right; 0: only the first. */
    void setThemes(int layout, int second) {
        if (layout == mLayout && second == mSecondLayout) return;
        mLayout = layout;
        mSecondLayout = second;
        mLook = load(layout);
        mSecond = second != 0 ? load(second) : null;
        invalidate();
    }

    private Look load(int layout) {
        Look look = new Look();
        try (XmlResourceParser parser = getResources().getLayout(layout)) {
            int type;
            do {
                type = parser.next();
            } while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT);
            AttributeSet attrs = Xml.asAttributeSet(parser);
            TypedArray a = getContext().obtainStyledAttributes(attrs, R.styleable.LatinKeyboardBaseView);
            look.key = a.getDrawable(R.styleable.LatinKeyboardBaseView_keyBackground);
            look.enter = a.getDrawable(R.styleable.LatinKeyboardBaseView_keyEnterBackground);
            look.space = a.getDrawable(R.styleable.LatinKeyboardBaseView_keySpaceBackground);
            look.text = a.getColor(R.styleable.LatinKeyboardBaseView_keyTextColor, 0xFF000000);
            look.functionText = a.getColor(R.styleable.LatinKeyboardBaseView_keyFunctionTextColor, 0);
            look.accentText = a.getColor(R.styleable.LatinKeyboardBaseView_keyAccentTextColor, 0);
            look.spaceText = a.getColor(R.styleable.LatinKeyboardBaseView_keySpaceTextColor, 0);
            a.recycle();
            TypedArray b = getContext().obtainStyledAttributes(attrs, new int[] {android.R.attr.background});
            look.background = b.getDrawable(0);
            b.recycle();
        } catch (Exception e) {
            // a theme that can't be read shows as an empty card
        }
        return look;
    }

    private void use(Look look) {
        mBackground = look.background;
        mKey = look.key;
        mEnter = look.enter;
        mSpace = look.space;
        mText = look.text;
        mFunctionText = look.functionText;
        mAccentText = look.accentText;
        mSpaceText = look.spaceText;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0 || mLook == null) return;
        if (mSecond == null) {
            drawLook(canvas, mLook, w, h);
            return;
        }
        canvas.save();
        canvas.clipRect(0, 0, w / 2f, h);
        drawLook(canvas, mLook, w, h);
        canvas.restore();
        canvas.save();
        canvas.clipRect(w / 2f, 0, w, h);
        drawLook(canvas, mSecond, w, h);
        canvas.restore();
    }

    private void drawLook(Canvas canvas, Look look, int w, int h) {
        use(look);
        float d = getResources().getDisplayMetrics().density;
        mClip.reset();
        mRect.set(0, 0, w, h);
        mClip.addRoundRect(mRect, 10 * d, 10 * d, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(mClip);
        if (mBackground != null) {
            mBackground.setBounds(0, 0, w, h);
            mBackground.draw(canvas);
        }
        float pad = 4 * d, gap = 2.5f * d;
        float keyW = (w - 2 * pad - 9 * gap) / 10f;
        float rowH = (h - 2 * pad - 3 * gap) / 4f;
        mPaint.setTextSize(rowH * 0.42f);
        for (int r = 0; r < ROWS.length; r++) {
            float top = pad + r * (rowH + gap);
            String[] row = ROWS[r];
            if (r == 3) {
                float side = keyW * 1.5f + gap * 0.5f;
                drawKey(canvas, row[0], pad, top, side, rowH);
                drawKey(canvas, row[1], pad + side + gap, top, w - 2 * pad - 2 * (side + gap), rowH);
                drawKey(canvas, row[2], w - pad - side, top, side, rowH);
                continue;
            }
            float x = pad + (r == 1 ? (keyW + gap) / 2 : 0);
            for (int i = 0; i < row.length; i++) {
                float kw = keyW;
                if (r == 2 && (i == 0 || i == row.length - 1)) kw = keyW * 1.5f + gap * 0.5f;
                drawKey(canvas, row[i], x, top, kw, rowH);
                x += kw + gap;
            }
        }
        canvas.restore();
    }

    private void drawKey(Canvas canvas, String label, float x, float y, float w, float h) {
        boolean space = label.equals(" ");
        boolean enter = label.equals("↵");
        boolean letter = label.length() == 1 && Character.isLetter(label.charAt(0));
        Drawable bg = space && mSpace != null ? mSpace : enter && mEnter != null ? mEnter : mKey;
        int text = mText;
        if (space && mSpace != null && mSpaceText != 0) {
            text = mSpaceText;
        } else if (enter && mEnter != null && mAccentText != 0) {
            text = mAccentText;
        } else if (!letter && !space && mFunctionText != 0) {
            text = mFunctionText;
        }
        if (bg != null) {
            bg.setState(letter || space ? STATE_LETTER : label.equals("⇧") ? STATE_SHIFT : STATE_FUNCTION);
            bg.setBounds(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h));
            bg.draw(canvas);
        }
        if (space) return;
        mPaint.setColor(text);
        float size = mPaint.getTextSize();
        if (label.length() > 1) mPaint.setTextSize(size * 0.75f);
        Paint.FontMetrics fm = mPaint.getFontMetrics();
        canvas.drawText(label, x + w / 2, y + h / 2 - (fm.ascent + fm.descent) / 2, mPaint);
        mPaint.setTextSize(size);
    }
}
