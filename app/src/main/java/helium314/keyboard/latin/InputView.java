/*
 * Copyright (C) 2011 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package helium314.keyboard.latin;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import androidx.core.view.ViewKt;

import helium314.keyboard.accessibility.AccessibilityUtils;
import helium314.keyboard.keyboard.Keyboard;
import helium314.keyboard.keyboard.MainKeyboardView;
import helium314.keyboard.keyboard.PointerTracker;
import helium314.keyboard.latin.common.ColorType;
import helium314.keyboard.latin.settings.Settings;
import helium314.keyboard.latin.settings.SettingsValues;
import helium314.keyboard.latin.suggestions.MoreSuggestionsView;
import helium314.keyboard.latin.suggestions.SuggestionStripView;
import helium314.keyboard.latin.utils.FloatingKeyboardUtils;
import kotlin.Unit;


public final class InputView extends FrameLayout {
    private final Rect mInputViewRect = new Rect();
    private final Rect mChildRect = new Rect();
    private SuggestionStripView mSuggestionStripView;
    private MainKeyboardView mMainKeyboardView;
    private MoreSuggestionsViewCanceler mMoreSuggestionsViewCanceler;
    private MotionEventForwarder<?, ?> mActiveForwarder;
    private final int mTouchSlop;
    private boolean mTrackingStripDown;
    private boolean mHandingOffStripToKeyboard;
    private float mStripDownX;
    private float mStripDownY;
    private long mStripDownTime;
    private int mStripDownPointerId = MotionEvent.INVALID_POINTER_ID;

    public InputView(final Context context, final AttributeSet attrs) {
        super(context, attrs, 0);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mSuggestionStripView = findViewById(R.id.suggestion_strip_view);
        mMainKeyboardView = findViewById(R.id.keyboard_view);
        mMoreSuggestionsViewCanceler = new MoreSuggestionsViewCanceler(
                mMainKeyboardView, mSuggestionStripView);
        ViewKt.doOnNextLayout(this, this::onNextLayout);
    }

    public void setKeyboardTopPadding(final int keyboardTopPadding) {
        // Top padding inside MainKeyboardView belongs to the top-row keys so slightly high
        // touchdowns above the top row start swipes/taps instead of being stolen by the strip.
    }

    @Override
    protected boolean dispatchHoverEvent(final MotionEvent event) {
        if (AccessibilityUtils.Companion.getInstance().isTouchExplorationEnabled()
                && mMainKeyboardView.isShowingPopupKeysPanel()) {
            // With accessibility mode on, discard hover events while a popup keys keyboard is shown.
            // The {@link PopupKeysKeyboard} receives hover events directly from the platform.
            return true;
        }
        return super.dispatchHoverEvent(event);
    }

    @Override
    public boolean onInterceptTouchEvent(final MotionEvent me) {
        final Rect rect = mInputViewRect;
        getGlobalVisibleRect(rect);
        final int index = me.getActionIndex();
        final int x = (int)me.getX(index) + rect.left;
        final int y = (int)me.getY(index) + rect.top;

        // To cancel {@link MoreSuggestionsView}, we should intercept a touch event to
        // {@link MainKeyboardView} and dismiss the {@link MoreSuggestionsView}.
        if (mMoreSuggestionsViewCanceler.onInterceptTouchEvent(x, y, me)) {
            resetStripHandoff();
            mActiveForwarder = mMoreSuggestionsViewCanceler;
            return true;
        }

        final int action = me.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            mActiveForwarder = null;
            resetStripHandoff();
            if (canTrackStripSwipeHandoff(me)) {
                final float localX = me.getX(0);
                final float localY = me.getY(0);
                if (isPointInDescendant(mSuggestionStripView, localX, localY)) {
                    mTrackingStripDown = true;
                    mStripDownX = localX;
                    mStripDownY = localY;
                    mStripDownTime = me.getDownTime();
                    mStripDownPointerId = me.getPointerId(0);
                }
            }
            return false;
        }

        if (action == MotionEvent.ACTION_MOVE && mTrackingStripDown) {
            if (me.getPointerCount() != 1 || !canContinueStripSwipeHandoff()) {
                mTrackingStripDown = false;
                return false;
            }
            final int pointerIndex = me.findPointerIndex(mStripDownPointerId);
            if (pointerIndex < 0) {
                mTrackingStripDown = false;
                return false;
            }
            final float curX = me.getX(pointerIndex);
            final float curY = me.getY(pointerIndex);
            getDescendantRectInSelf(mMainKeyboardView, mChildRect);
            final int mkvLeft = mChildRect.left;
            final int mkvTop = mChildRect.top;
            final int mkvWidth = mChildRect.width();
            final int mkvHeight = mChildRect.height();
            if (mkvWidth <= 0 || mkvHeight <= 0) {
                mTrackingStripDown = false;
                return false;
            }
            final float dx = curX - mStripDownX;
            final float dy = curY - mStripDownY;
            if (curY >= mkvTop && dy > 0 && (dx * dx + dy * dy) >= (float) mTouchSlop * mTouchSlop) {
                mTrackingStripDown = false;
                mHandingOffStripToKeyboard = true;
                mActiveForwarder = null;
                // A fast swipe starting on the top row occasionally lands slightly high on the
                // suggestion strip; hand it off to MainKeyboardView anchored at the top-row key
                // beneath the initial touchdown X while ViewGroup cancels the strip's touch.
                final float localDownX = Math.max(0f, Math.min(mStripDownX - mkvLeft, mkvWidth - 1));
                dispatchSyntheticDownToKeyboard(mStripDownTime, mStripDownPointerId, localDownX, 0f);
                // ViewGroup does not invoke our onTouchEvent for the intercepting ACTION_MOVE,
                // so forward this event (preserving historical samples) to MainKeyboardView now.
                dispatchTranslatedToKeyboard(me, -mkvLeft, -mkvTop);
                return true;
            }
            return false;
        }

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                || action == MotionEvent.ACTION_POINTER_DOWN) {
            mTrackingStripDown = false;
        }

        mActiveForwarder = null;
        return false;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(final MotionEvent me) {
        if (mHandingOffStripToKeyboard) {
            getDescendantRectInSelf(mMainKeyboardView, mChildRect);
            final float offsetX = -mChildRect.left;
            final float offsetY = -mChildRect.top;
            final int action = me.getActionMasked();
            if (action == MotionEvent.ACTION_UP) {
                mHandingOffStripToKeyboard = false;
                if (PointerTracker.isInGesture()) {
                    dispatchTranslatedToKeyboard(me, offsetX, offsetY);
                } else {
                    // User dragged off the suggestion strip onto the keyboard without swiping
                    // (e.g. canceling a suggestion tap): cancel instead of typing a stray letter.
                    final MotionEvent cancel = MotionEvent.obtain(me);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    cancel.offsetLocation(offsetX, offsetY);
                    try {
                        mMainKeyboardView.dispatchTouchEvent(cancel);
                    } finally {
                        cancel.recycle();
                    }
                }
                return true;
            }
            if (action == MotionEvent.ACTION_CANCEL) {
                mHandingOffStripToKeyboard = false;
            }
            dispatchTranslatedToKeyboard(me, offsetX, offsetY);
            return true;
        }

        if (mActiveForwarder == null) {
            return super.onTouchEvent(me);
        }

        final Rect rect = mInputViewRect;
        getGlobalVisibleRect(rect);
        final int index = me.getActionIndex();
        final int x = (int)me.getX(index) + rect.left;
        final int y = (int)me.getY(index) + rect.top;
        final boolean handled = mActiveForwarder.onTouchEvent(x, y, me);
        final int action = me.getActionMasked();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            mActiveForwarder = null;
        }
        return handled;
    }

    private void resetStripHandoff() {
        mTrackingStripDown = false;
        mHandingOffStripToKeyboard = false;
        mStripDownPointerId = MotionEvent.INVALID_POINTER_ID;
    }

    private boolean canTrackStripSwipeHandoff(final MotionEvent me) {
        return me.getPointerCount() == 1 && canContinueStripSwipeHandoff();
    }

    private boolean canContinueStripSwipeHandoff() {
        if (mMainKeyboardView == null || mSuggestionStripView == null) {
            return false;
        }
        if (mSuggestionStripView.getVisibility() != View.VISIBLE
                || mMainKeyboardView.getVisibility() != View.VISIBLE) {
            return false;
        }
        final View parent = (View) mMainKeyboardView.getParent();
        if (parent == null || parent.getVisibility() != View.VISIBLE) {
            return false;
        }
        final SettingsValues sv = Settings.getValues();
        if (sv == null || sv.mToolbarSwipeDownToHide || !PointerTracker.shouldHandleGesture()) {
            return false;
        }
        final Keyboard keyboard = mMainKeyboardView.getKeyboard();
        if (keyboard == null || !keyboard.mId.getElement().isAlphabet() || keyboard.mId.isPasswordInput()) {
            return false;
        }
        return !mSuggestionStripView.isShowingMoreSuggestionPanel()
                && !mSuggestionStripView.isInlineAutofillVisible()
                && !mSuggestionStripView.isConfirmingDelete();
    }

    private void getDescendantRectInSelf(final View descendant, final Rect outRect) {
        outRect.set(0, 0, descendant.getWidth(), descendant.getHeight());
        offsetDescendantRectToMyCoords(descendant, outRect);
    }

    private boolean isPointInDescendant(final View descendant, final float x, final float y) {
        getDescendantRectInSelf(descendant, mChildRect);
        return x >= mChildRect.left && x < mChildRect.right
                && y >= mChildRect.top && y < mChildRect.bottom;
    }

    private void dispatchSyntheticDownToKeyboard(final long downTime, final int pointerId,
            final float localX, final float localY) {
        final MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[1];
        props[0] = new MotionEvent.PointerProperties();
        props[0].id = pointerId;
        props[0].toolType = MotionEvent.TOOL_TYPE_FINGER;
        final MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[1];
        coords[0] = new MotionEvent.PointerCoords();
        coords[0].x = localX;
        coords[0].y = localY;
        coords[0].pressure = 1.0f;
        coords[0].size = 1.0f;
        final MotionEvent down = MotionEvent.obtain(
                downTime, downTime, MotionEvent.ACTION_DOWN,
                1, props, coords, 0, 0, 1.0f, 1.0f, 0, 0, 0, 0);
        try {
            mMainKeyboardView.dispatchTouchEvent(down);
        } finally {
            down.recycle();
        }
    }

    private void dispatchTranslatedToKeyboard(final MotionEvent me, final float offsetX, final float offsetY) {
        final MotionEvent translated = MotionEvent.obtain(me);
        translated.offsetLocation(offsetX, offsetY);
        try {
            mMainKeyboardView.dispatchTouchEvent(translated);
        } finally {
            translated.recycle();
        }
    }

    private Unit onNextLayout(View v) {
        Settings.getValues().mColors.setBackground(findViewById(R.id.main_keyboard_frame), ColorType.MAIN_BACKGROUND);

        // Work around inset application being unreliable
        requestApplyInsets();

        // need to update the floating keyboard position after applying insets
        if (Settings.getValues().mIsFloatingKeyboard)
            FloatingKeyboardUtils.setFloating(this);
        return null;
    }

    /**
     * This class forwards series of {@link MotionEvent}s from <code>SenderView</code> to
     * <code>ReceiverView</code>.
     *
     * @param <SenderView> a {@link View} that may send a {@link MotionEvent} to <ReceiverView>.
     * @param <ReceiverView> a {@link View} that receives forwarded {@link MotionEvent} from
     *     <SenderView>.
     */
    private static abstract class
            MotionEventForwarder<SenderView extends View, ReceiverView extends View> {
        protected final SenderView mSenderView;
        protected final ReceiverView mReceiverView;

        protected final Rect mEventSendingRect = new Rect();
        protected final Rect mEventReceivingRect = new Rect();

        public MotionEventForwarder(final SenderView senderView, final ReceiverView receiverView) {
            mSenderView = senderView;
            mReceiverView = receiverView;
        }

        // Return true if a touch event of global coordinate x, y needs to be forwarded.
        protected abstract boolean needsToForward(final int x, final int y);

        // Translate global x-coordinate to <code>ReceiverView</code> local coordinate.
        protected int translateX(final int x) {
            return x - mEventReceivingRect.left;
        }

        // Translate global y-coordinate to <code>ReceiverView</code> local coordinate.
        protected int translateY(final int y) {
            return y - mEventReceivingRect.top;
        }

        /**
         * Callback when a {@link MotionEvent} is forwarded.
         * @param me the motion event to be forwarded.
         */
        protected void onForwardingEvent(final MotionEvent me) {}

        // Returns true if a {@link MotionEvent} is needed to be forwarded to
        // <code>ReceiverView</code>. Otherwise returns false.
        public boolean onInterceptTouchEvent(final int x, final int y, final MotionEvent me) {
            // Forwards a {link MotionEvent} only if both <code>SenderView</code> and
            // <code>ReceiverView</code> are visible.
            if (mSenderView.getVisibility() != View.VISIBLE ||
                    mReceiverView.getVisibility() != View.VISIBLE) {
                return false;
            }
            mSenderView.getGlobalVisibleRect(mEventSendingRect);
            if (!mEventSendingRect.contains(x, y)) {
                return false;
            }

            if (me.getActionMasked() == MotionEvent.ACTION_DOWN) {
                // If the down event happens in the forwarding area, successive
                // {@link MotionEvent}s should be forwarded to <code>ReceiverView</code>.
                return needsToForward(x, y);
            }

            return false;
        }

        // Returns true if a {@link MotionEvent} is forwarded to <code>ReceiverView</code>.
        // Otherwise returns false.
        public boolean onTouchEvent(final int x, final int y, final MotionEvent me) {
            mReceiverView.getGlobalVisibleRect(mEventReceivingRect);
            // Translate global coordinates to <code>ReceiverView</code> local coordinates.
            me.setLocation(translateX(x), translateY(y));
            mReceiverView.dispatchTouchEvent(me);
            onForwardingEvent(me);
            return true;
        }
    }

    /**
     * This class forwards {@link MotionEvent}s happened in the {@link MainKeyboardView} to
     * {@link SuggestionStripView} when the {@link MoreSuggestionsView} is showing.
     * {@link SuggestionStripView} dismisses {@link MoreSuggestionsView} when it receives any event
     * outside of it.
     */
    private static class MoreSuggestionsViewCanceler
            extends MotionEventForwarder<MainKeyboardView, SuggestionStripView> {
        public MoreSuggestionsViewCanceler(final MainKeyboardView mainKeyboardView,
                final SuggestionStripView suggestionStripView) {
            super(mainKeyboardView, suggestionStripView);
        }

        @Override
        protected boolean needsToForward(final int x, final int y) {
            return mReceiverView.isShowingMoreSuggestionPanel() && mEventSendingRect.contains(x, y);
        }

        @Override
        protected void onForwardingEvent(final MotionEvent me) {
            if (me.getActionMasked() == MotionEvent.ACTION_DOWN) {
                mReceiverView.dismissMoreSuggestionsPanel();
            }
        }
    }
}
