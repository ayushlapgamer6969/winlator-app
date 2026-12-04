package com.winlator;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.winlator.core.AppUtils;

public class BootActivity extends AppCompatActivity {
    private static final long BOOT_DURATION_MS = 2000L;
    private final Handler handler = new Handler();
    private boolean finished;
    private ProgressBar progressBar;
    private TextView ticker;
    private int tickerIndex;
    private final long startedAt = System.currentTimeMillis();
    private final String[] tickerItems = {
        "Initializing ALP Console Environment...",
        "Verifying Snapdragon 870 / Adreno 650 Profile...",
        "Loading Mesa Turnip & DXVK Async Pipeline...",
        "Ready."
    };

    private final Runnable bootProgress = new Runnable() {
        @Override
        public void run() {
            long elapsed = System.currentTimeMillis() - startedAt;
            int progress = (int)((elapsed * 100L) / BOOT_DURATION_MS);
            progressBar.setProgress(Math.min(progress, 100));
            if (elapsed >= BOOT_DURATION_MS) finishBoot();
            else handler.postDelayed(this, 50L);
        }
    };

    private final Runnable tickerProgress = new Runnable() {
        @Override
        public void run() {
            if (finished) return;
            tickerIndex = Math.min(tickerIndex + 1, tickerItems.length - 1);
            ticker.setText(tickerItems[tickerIndex]);
            if (tickerIndex < tickerItems.length - 1) handler.postDelayed(this, 500L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_boot);
        AppUtils.hideSystemUI(this);

        progressBar = findViewById(R.id.BootProgress);
        ticker = findViewById(R.id.BootTicker);

        View content = findViewById(R.id.BootContent);
        AlphaAnimation fadeIn = new AlphaAnimation(0.0f, 1.0f);
        fadeIn.setDuration(700L);
        content.startAnimation(fadeIn);

        findViewById(R.id.BootRoot).setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_UP) finishBoot();
            return true;
        });

        handler.postDelayed(tickerProgress, 500L);
        handler.post(bootProgress);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int keyCode = event.getKeyCode();
            if (keyCode == KeyEvent.KEYCODE_ENTER ||
                keyCode == KeyEvent.KEYCODE_SPACE ||
                keyCode == KeyEvent.KEYCODE_BUTTON_A ||
                keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                finishBoot();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void finishBoot() {
        if (finished) return;
        finished = true;
        handler.removeCallbacksAndMessages(null);
        startActivity(new Intent(this, ConsoleHomeActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
