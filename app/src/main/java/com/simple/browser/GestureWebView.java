package com.simple.browser;

import android.content.Context;
import android.view.MotionEvent;
import android.webkit.WebView;

/** 带手势的 WebView：左滑返回、下拉刷新。 */
public class GestureWebView extends WebView {

    public interface Listener {
        void onSwipeBack();

        void onPullRefresh();
    }

    private Listener listener;
    private float downX;
    private float downY;
    private boolean tracking;
    private int startScrollY;

    public GestureWebView(Context context) {
        super(context);
    }

    public void setGestureListener(Listener l) {
        this.listener = l;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                startScrollY = getScrollY();
                tracking = true;
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (tracking) {
                    tracking = false;
                    float dx = event.getX() - downX;
                    float dy = event.getY() - downY;
                    if (dx < -dp(70) && Math.abs(dx) > Math.abs(dy) * 1.8f
                            && downX < getWidth() * 0.22f && listener != null) {
                        listener.onSwipeBack();
                    } else if (startScrollY <= 0 && dy > dp(110)
                            && Math.abs(dy) > Math.abs(dx) * 1.8f && listener != null) {
                        listener.onPullRefresh();
                    }
                }
                break;
            default:
                break;
        }
        return super.onTouchEvent(event);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
