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

import org.pocketworkstation.pckeyboard.gesture.GesturePath;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/**
 * The trail a gesture leaves over the keys: the last few hundred milliseconds of the path as
 * one smooth stroke in the theme's accent, full width at the finger and narrowing to a point
 * at its oldest end, shrinking away after the finger lifts. It is drawn as a single filled,
 * anti-aliased shape (the points smoothed, the sides offset along the path), so it has no
 * joins or overlaps to show. It lives in the overlay of the keyboard's parent, so redrawing it
 * does not redraw the keys (the keyboard view is a software layer by default). Points are in
 * key coordinates; setOffset moves them to where the keys are drawn.
 */
final class GestureTrailDrawable extends Drawable {
    private static final int MAX_POINTS = 64;
    private static final long FADE_MS = 350;
    private static final long FRAME_MS = 16;
    // The trail over the keys, a little see-through so the letters under it still show
    private static final int OPACITY = 0xE6;

    private final float[] mX = new float[MAX_POINTS];
    private final float[] mY = new float[MAX_POINTS];
    private final long[] mT = new long[MAX_POINTS];
    private int mFirst;
    private int mCount;
    // Points of the path already taken in
    private int mSeen;
    private boolean mActive;
    private float mOffsetX;
    private float mOffsetY;
    private final float mMaxWidth;
    private final float mMinWidth;
    private int mAlpha = 0xFF;
    private int mColor = 0xFF33B5E5;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final RectF mCap = new RectF();
    // Working arrays: the fresh points, then smoothed (twice as many)
    private final float[] mPx = new float[MAX_POINTS], mPy = new float[MAX_POINTS], mPw = new float[MAX_POINTS];
    private final float[] mSx = new float[2 * MAX_POINTS], mSy = new float[2 * MAX_POINTS], mSw = new float[2 * MAX_POINTS];
    private final float[] mLx = new float[2 * MAX_POINTS], mLy = new float[2 * MAX_POINTS];
    private final float[] mRx = new float[2 * MAX_POINTS], mRy = new float[2 * MAX_POINTS];

    private final Runnable mNextFrame = new Runnable() {
        public void run() {
            invalidateSelf();
        }
    };

    GestureTrailDrawable(float density) {
        mMaxWidth = 7.2f * density;  // 30% over the first 5.5 dp (the user found it thin)
        mMinWidth = 0.5f * density;
        mPaint.setStyle(Paint.Style.FILL);
    }

    /** The theme's trail colours: the trail is drawn in the first, its accent. */
    void setColors(int[] colors) {
        mColor = (colors.length > 0 ? colors[0] : 0xFF33B5E5) | 0xFF000000;
    }

    void setOffset(float x, float y) {
        mOffsetX = x;
        mOffsetY = y;
    }

    void start() {
        mFirst = 0;
        mCount = 0;
        mSeen = 0;
        mActive = true;
        invalidateSelf();
    }

    /** Takes in the points added to the path since the last call. */
    void update(GesturePath path) {
        if (!mActive) return;
        // The path drops every other point when it gets long: start again from its end
        if (path.size() < mSeen) mSeen = Math.max(0, path.size() - 1);
        for (int i = mSeen; i < path.size(); i++) {
            final int slot = (mFirst + mCount) % MAX_POINTS;
            mX[slot] = path.getX(i);
            mY[slot] = path.getY(i);
            mT[slot] = path.getTime(i);
            if (mCount < MAX_POINTS) {
                mCount++;
            } else {
                mFirst = (mFirst + 1) % MAX_POINTS;
            }
        }
        mSeen = path.size();
        invalidateSelf();
    }

    /** The finger lifted: the trail fades out on its own. */
    void finish() {
        mActive = false;
        invalidateSelf();
    }

    void clear() {
        mActive = false;
        mCount = 0;
        unscheduleSelf(mNextFrame);
        invalidateSelf();
    }

    @Override
    public void draw(Canvas canvas) {
        if (mCount < 2) return;
        // Point times are MotionEvent times, on the uptime clock
        final long now = SystemClock.uptimeMillis();
        // The points still fresh, oldest first, each as wide as it is fresh
        int n = 0;
        for (int k = 0; k < mCount; k++) {
            final int i = (mFirst + k) % MAX_POINTS;
            final long age = now - mT[i];
            if (age >= FADE_MS) continue;
            final float fresh = 1f - Math.max(0, age) / (float) FADE_MS;
            mPx[n] = mX[i] + mOffsetX;
            mPy[n] = mY[i] + mOffsetY;
            mPw[n] = fresh;
            n++;
        }
        if (n < 2) {
            if (!mActive) mCount = 0;
            return;
        }
        // Smoothed once (corner cutting): a polyline of sparse points becomes a curve
        int m = 0;
        mSx[m] = mPx[0]; mSy[m] = mPy[0]; mSw[m] = mPw[0]; m++;
        for (int i = 0; i + 1 < n; i++) {
            mSx[m] = 0.75f * mPx[i] + 0.25f * mPx[i + 1];
            mSy[m] = 0.75f * mPy[i] + 0.25f * mPy[i + 1];
            mSw[m] = 0.75f * mPw[i] + 0.25f * mPw[i + 1];
            m++;
            mSx[m] = 0.25f * mPx[i] + 0.75f * mPx[i + 1];
            mSy[m] = 0.25f * mPy[i] + 0.75f * mPy[i + 1];
            mSw[m] = 0.25f * mPw[i] + 0.75f * mPw[i + 1];
            m++;
        }
        mSx[m] = mPx[n - 1]; mSy[m] = mPy[n - 1]; mSw[m] = mPw[n - 1]; m++;
        // The sides: each point moved half its width along the normal of the path there;
        // the width also narrows from the finger (last point) to the tail (first)
        float nx = 0, ny = 0;
        for (int i = 0; i < m; i++) {
            final int a = Math.max(0, i - 1), b = Math.min(m - 1, i + 1);
            float dx = mSx[b] - mSx[a], dy = mSy[b] - mSy[a];
            final float len = (float) Math.hypot(dx, dy);
            if (len > 0.01f) {
                nx = -dy / len;
                ny = dx / len;
            }
            final float along = m > 1 ? i / (float) (m - 1) : 1f;
            final float half = 0.5f * (mMinWidth + (mMaxWidth - mMinWidth) * mSw[i] * along);
            mLx[i] = mSx[i] + nx * half;
            mLy[i] = mSy[i] + ny * half;
            mRx[i] = mSx[i] - nx * half;
            mRy[i] = mSy[i] - ny * half;
        }
        mPath.rewind();
        mPath.moveTo(mLx[0], mLy[0]);
        for (int i = 1; i < m; i++) mPath.lineTo(mLx[i], mLy[i]);
        // A round end at the finger, from the left side over the front to the right side
        final float headHalf = (float) Math.hypot(mLx[m - 1] - mSx[m - 1], mLy[m - 1] - mSy[m - 1]);
        if (headHalf > 0.01f) {
            mCap.set(mSx[m - 1] - headHalf, mSy[m - 1] - headHalf,
                    mSx[m - 1] + headHalf, mSy[m - 1] + headHalf);
            final float start = (float) Math.toDegrees(Math.atan2(ny, nx));
            mPath.arcTo(mCap, start, -180f, false);
        }
        for (int i = m - 1; i >= 0; i--) mPath.lineTo(mRx[i], mRy[i]);
        mPath.close();
        mPaint.setColor(mColor);
        mPaint.setAlpha(Math.round(mAlpha * OPACITY / 255f));
        canvas.drawPath(mPath, mPaint);
        unscheduleSelf(mNextFrame);
        scheduleSelf(mNextFrame, now + FRAME_MS);
    }

    @Override
    public void setAlpha(int alpha) {
        mAlpha = alpha;
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        mPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
