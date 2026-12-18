package com.instinct.baby;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.Locale;

/* تطبيق تهدئة البيبي: أصوات هادية وصور بتتحرك ببطء، شاشة مقفولة، ومؤقت. */
public class MainActivity extends Activity {

    private static final int[] TIMER_MINUTES = {5, 10, 15, 30};
    private static final int TIMER_OFF = -1;
    private static final int FADE_MS = 15000;
    private static final int EXIT_HOLD_MS = 2000;

    private SoundEngine sound;
    private DriftView drift;
    private LinearLayout home;
    private FrameLayout stage;
    private TextView stageLabel;
    private TextView exitHint;
    private ProgressBar exitBar;
    private TextView timerLabel;
    private final Button[] timerChips = new Button[TIMER_MINUTES.length + 1];

    private final Handler ui = new Handler(Looper.getMainLooper());

    private int soundKind = SoundEngine.WHITE;
    private int timerMinutes = TIMER_OFF;
    private long deadline = 0;
    private boolean fading = false;
    private boolean muted = false;
    private int exitProgress = 0;
    private boolean onStage = false;

    private static final String[] NAMES = {"دوشة بيضا", "نبض قلب", "همس"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sound = new SoundEngine();
        buildUi();
        hideSystemUi();
    }

    /* ---------- الشاشة ---------- */

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        home = new LinearLayout(this);
        home.setOrientation(LinearLayout.VERTICAL);
        home.setGravity(Gravity.CENTER);
        home.setPadding(dp(22), dp(28), dp(22), dp(24));

        TextView title = new TextView(this);
        title.setText("تهدئة البيبي");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22f);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        home.addView(title, wrap());

        TextView sub = new TextView(this);
        sub.setText("أصوات هادية وصور بتتحرك ببطء");
        sub.setTextColor(0xFFBDBDBD);
        sub.setTextSize(13f);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = wrap();
        slp.topMargin = dp(4);
        slp.bottomMargin = dp(20);
        home.addView(sub, slp);

        addTile("دوشة بيضا", "صوت ثابت بيملأ الهدوء", SoundEngine.WHITE);
        addTile("نبض قلب", "زي اللي البيبي سمعه في البطن", SoundEngine.HEART);
        addTile("همس", "همس بطيء بيريح", SoundEngine.SHUSH);

        timerLabel = new TextView(this);
        timerLabel.setTextColor(0xFF9E9E9E);
        timerLabel.setTextSize(12f);
        timerLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tllp = wrap();
        tllp.topMargin = dp(18);
        tllp.bottomMargin = dp(8);
        home.addView(timerLabel, tllp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < TIMER_MINUTES.length; i++) {
            final int minutes = TIMER_MINUTES[i];
            Button chip = chip(String.valueOf(minutes) + " د");
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    timerMinutes = minutes;
                    updateTimerChips();
                }
            });
            timerChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
            lp.setMargins(dp(3), 0, dp(3), 0);
            row.addView(chip, lp);
        }
        Button off = chip("بدون");
        off.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                timerMinutes = TIMER_OFF;
                updateTimerChips();
            }
        });
        timerChips[TIMER_MINUTES.length] = off;
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        olp.setMargins(dp(3), 0, dp(3), 0);
        row.addView(off, olp);
        home.addView(row, wrap());

        TextView hint = new TextView(this);
        hint.setText("اقفل الشاشة من الزر الجانبي — الصوت بيكمل");
        hint.setTextColor(0xFF757575);
        hint.setTextSize(11f);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hlp = wrap();
        hlp.topMargin = dp(14);
        home.addView(hint, hlp);

        root.addView(home, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        /* شاشة التشغيل */
        stage = new FrameLayout(this);
        stage.setVisibility(View.GONE);
        drift = new DriftView(this);
        stage.addView(drift, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        stageLabel = new TextView(this);
        stageLabel.setTextColor(0xFFCFCFCF);
        stageLabel.setTextSize(12f);
        stageLabel.setGravity(Gravity.CENTER);
        stageLabel.setBackground(pill(0x55000000));
        stageLabel.setPadding(dp(14), dp(6), dp(14), dp(6));
        FrameLayout.LayoutParams stlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        stlp.topMargin = dp(26);
        stage.addView(stageLabel, stlp);

        /* ركن الخروج: ضغط مستمر ثانيتين */
        FrameLayout exitCorner = new FrameLayout(this);
        FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(dp(130), dp(130));
        elp.gravity = Gravity.TOP | Gravity.START;
        stage.addView(exitCorner, elp);

        exitHint = new TextView(this);
        exitHint.setText("استمر بالضغط للخروج");
        exitHint.setTextColor(0xFF9E9E9E);
        exitHint.setTextSize(10f);
        exitHint.setGravity(Gravity.CENTER);
        exitHint.setVisibility(View.GONE);
        FrameLayout.LayoutParams ehlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ehlp.gravity = Gravity.CENTER;
        exitCorner.addView(exitHint, ehlp);

        exitBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        exitBar.setMax(100);
        exitBar.setProgress(0);
        exitBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams eblp = new FrameLayout.LayoutParams(dp(96), dp(6));
        eblp.gravity = Gravity.CENTER;
        eblp.topMargin = dp(26);
        exitCorner.addView(exitBar, eblp);

        exitCorner.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    startExitHold();
                } else if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    cancelExitHold();
                }
                return true;
            }
        });

        drift.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_UP) toggleMute();
                return true;
            }
        });

        root.addView(stage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        updateTimerChips();
    }

    private void addTile(String title, String subtitle, final int kind) {
        Button tile = new Button(this);
        tile.setAllCaps(false);
        tile.setText(title + "\n" + subtitle);
        tile.setTextColor(Color.WHITE);
        tile.setTextSize(16f);
        tile.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(26));
        bg.setColor(0xFF1B1B1B);
        tile.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(104));
        lp.bottomMargin = dp(12);
        tile.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { begin(kind); }
        });
        home.addView(tile, lp);
    }

    private Button chip(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12f);
        b.setTextColor(Color.WHITE);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(20));
        bg.setColor(0xFF262626);
        b.setBackground(bg);
        return b;
    }

    private GradientDrawable pill(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(18));
        d.setColor(color);
        return d;
    }

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    /* ---------- التشغيل ---------- */

    private void begin(int kind) {
        soundKind = kind;
        muted = false;
        fading = false;
        sound.setFade(1f);
        sound.setLevel(1f);
        sound.start(kind);
        deadline = timerMinutes > 0
                ? System.currentTimeMillis() + timerMinutes * 60000L
                : 0;
        onStage = true;
        home.setVisibility(View.GONE);
        stage.setVisibility(View.VISIBLE);
        drift.setDim(1f);
        updateStageLabel();
        ui.removeCallbacks(tick);
        ui.post(tick);
    }

    private void backHome() {
        ui.removeCallbacks(tick);
        sound.stop();
        onStage = false;
        stage.setVisibility(View.GONE);
        home.setVisibility(View.VISIBLE);
        fading = false;
        muted = false;
    }

    private void toggleMute() {
        muted = !muted;
        sound.setLevel(muted ? 0f : 1f);
        updateStageLabel();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!onStage) return;
            long now = System.currentTimeMillis();
            if (deadline > 0) {
                long left = deadline - now;
                if (left <= FADE_MS && !fading) {
                    fading = true;
                    sound.setFade(left / (float) FADE_MS);
                } else if (fading) {
                    sound.setFade(Math.max(0f, left / (float) FADE_MS));
                }
                if (left <= 0) {
                    backHome();
                    return;
                }
            }
            updateStageLabel();
            ui.postDelayed(this, 500);
        }
    };

    private void updateStageLabel() {
        StringBuilder sb = new StringBuilder(NAMES[Math.max(0, Math.min(NAMES.length - 1, soundKind))]);
        if (deadline > 0) {
            long left = Math.max(0, deadline - System.currentTimeMillis());
            long total = left / 1000;
            sb.append(" · ").append(String.format(Locale.US, "%d:%02d", total / 60, total % 60));
        } else {
            sb.append(" · بدون مؤقت");
        }
        if (muted) sb.append(" · متوقف — دوس عشان يكمل");
        stageLabel.setText(sb.toString());
    }

    private void updateTimerChips() {
        if (timerLabel != null) {
            timerLabel.setText(timerMinutes > 0
                    ? "المؤقت: " + timerMinutes + " دقيقة"
                    : "المؤقت: بدون — بيفضل شغال لحد ما تقفله");
        }
        for (int i = 0; i < TIMER_MINUTES.length; i++) {
            style(timerChips[i], timerMinutes == TIMER_MINUTES[i]);
        }
        style(timerChips[TIMER_MINUTES.length], timerMinutes == TIMER_OFF);
    }

    private void style(Button b, boolean active) {
        if (b == null) return;
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(20));
        bg.setColor(active ? 0xFFC9A227 : 0xFF262626);
        b.setBackground(bg);
        b.setTextColor(active ? 0xFF1A1A1A : Color.WHITE);
    }

    /* ---------- الخروج ---------- */

    private final Runnable exitTick = new Runnable() {
        @Override public void run() {
            exitProgress += 2;
            exitBar.setProgress(exitProgress);
            if (exitProgress >= 100) {
                leave();
                return;
            }
            ui.postDelayed(this, 40);
        }
    };

    private void startExitHold() {
        exitProgress = 0;
        exitBar.setProgress(0);
        exitBar.setVisibility(View.VISIBLE);
        exitHint.setVisibility(View.VISIBLE);
        ui.removeCallbacks(exitTick);
        ui.postDelayed(exitTick, 40);
    }

    private void cancelExitHold() {
        ui.removeCallbacks(exitTick);
        exitProgress = 0;
        exitBar.setProgress(0);
        exitBar.setVisibility(View.GONE);
        exitHint.setVisibility(View.GONE);
    }

    private void leave() {
        ui.removeCallbacks(exitTick);
        backHome();
        finish();
    }

    /* ---------- دورة الحياة ---------- */

    @Override
    public void onBackPressed() {
        /* الرجوع متعطّل: البيبي مش هيقفل التطبيق بالغلط. */
    }

    @Override
    protected void onPause() {
        super.onPause();
        /* الصوت بيكمل عمدًا لو الشاشة اتقفلت. */
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacks(tick);
        ui.removeCallbacks(exitTick);
        if (sound != null) sound.stop();
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUi();
    }

    private void hideSystemUi() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }
}
