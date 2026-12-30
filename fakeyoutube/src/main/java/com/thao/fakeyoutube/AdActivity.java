package com.thao.fakeyoutube;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Fake ad screen. The whole ad is clickable (opens the advertiser); the skip button counts down first.
 * Extra "mode": "button" = clickable frame with an id, "text" = plain label that only reacts to touch,
 * "none" = a normal video without a skip button.
 */
public class AdActivity extends Activity {
    private static final String TAG = "FakeYT";
    private int left = 4;
    private TextView label;
    private View skip;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "button";
        Log.i(TAG, "MODE " + mode);

        FrameLayout ad = new FrameLayout(this);
        ad.setClickable(true);
        ad.setOnClickListener(v -> Log.i(TAG, "AD_CLICKED"));
        setContentView(ad);
        if (mode.equals("none")) return;

        label = new TextView(this);
        label.setTextSize(20);
        label.setPadding(24, 16, 24, 16);
        if (mode.equals("button")) {
            FrameLayout frame = new FrameLayout(this);
            frame.setId(R.id.skip_ad_button);
            frame.setOnClickListener(v -> skipped());
            frame.addView(label);
            skip = frame;
        } else {
            label.setOnTouchListener((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_UP) skipped();
                return true;
            });
            skip = label;
        }
        ad.addView(skip, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END));
        countDown();
    }

    private void countDown() {
        label.setText(left > 0 ? "Bỏ qua sau " + left : "Bỏ qua");
        if (left > 0) new Handler(Looper.getMainLooper()).postDelayed(() -> { left--; countDown(); }, 1000);
    }

    private void skipped() {
        Log.i(TAG, left > 0 ? "SKIP_TOO_EARLY" : "SKIP_CLICKED");
        if (left <= 0) skip.setVisibility(View.GONE);
    }
}
