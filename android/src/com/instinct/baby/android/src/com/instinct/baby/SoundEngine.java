package com.instinct.baby;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/* بيولّد الأصوات جوه التطبيق نفسه: دوشة بيضا، نبض قلب، وهمس.
   مفيش أي ملفات صوت ولا إنترنت. */
public class SoundEngine {

    public static final int NONE = -1;
    public static final int WHITE = 0;
    public static final int HEART = 1;
    public static final int SHUSH = 2;

    private static final int RATE = 44100;
    private static final int FRAMES = 2048;
    /* سقف الصوت: أقل بكتير من آخر التليفون، لأن الجهاز بيبقى جانب ودن البيبي. */
    private static final float CEILING = 0.20f;

    private Thread thread;
    private volatile boolean running = false;
    private volatile int kind = NONE;
    private volatile float fade = 1f;      /* التلاشي في آخر المؤقت */
    private volatile float level = 1f;     /* كتم / تشغيل من اللمس */

    public int kind() {
        return kind;
    }

    public boolean isPlaying() {
        return running;
    }

    public void setFade(float value) {
        fade = Math.max(0f, Math.min(1f, value));
    }

    public void setLevel(float value) {
        level = Math.max(0f, Math.min(1f, value));
    }

    public void start(final int which) {
        kind = which;
        if (running) return;
        running = true;
        thread = new Thread(new Runnable() {
            @Override public void run() {
                writeLoop();
            }
        }, "baby-sound");
        thread.start();
    }

    public void stop() {
        running = false;
        Thread t = thread;
        thread = null;
        if (t != null) {
            try { t.join(400); } catch (InterruptedException ignored) { }
        }
        kind = NONE;
    }

    private void writeLoop() {
        AudioTrack track = null;
        try {
            int minBuf = AudioTrack.getMinBufferSize(RATE,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            int bufSize = Math.max(minBuf, RATE / 2);
            track = new AudioTrack(AudioManager.STREAM_MUSIC, RATE,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    bufSize, AudioTrack.MODE_STREAM);
            if (track.getState() != AudioTrack.STATE_INITIALIZED) return;
            track.play();

            short[] buffer = new short[FRAMES];
            float lowPass = 0f;
            float slowAverage = 0f;
            double phase = 0;              /* لعدّ الزمن في النبض والهمس */
            int heartFrame = 0;

            while (running) {
                int current = kind;
                for (int i = 0; i < FRAMES; i++) {
                    float noise = (float) (Math.random() * 2.0 - 1.0);
                    float sample;
                    if (current == WHITE) {
                        /* دوشة بيضا م smoothened: مرشّح بسيط بيشيل الحدة. */
                        lowPass = lowPass * 0.72f + noise * 0.28f;
                        sample = lowPass * 1.8f;
                    } else if (current == HEART) {
                        /* دقة قلب: نبضتين كل ١.١٥ ثانية. */
                        double cycle = 1.15;
                        double t = (heartFrame % (int) (RATE * cycle)) / (double) RATE;
                        float lub = thump(t, 0.0);
                        float dub = thump(t, 0.30) * 0.72f;
                        sample = (lub + dub) * 0.85f + noise * 0.006f;
                    } else if (current == SHUSH) {
                        /* همس: ضوضاء بحجاب صوتي بيتنفّس ببطء. */
                        double t = phase / RATE;
                        float swell = 0.45f + 0.55f * (float) (0.5 + 0.5 * Math.sin(2 * Math.PI * 0.42 * t - Math.PI / 2));
                        lowPass = lowPass * 0.55f + noise * 0.45f;
                        slowAverage = slowAverage * 0.995f + lowPass * 0.005f;
                        sample = (lowPass - slowAverage * 0.6f) * swell * 1.4f;
                    } else {
                        sample = 0f;
                    }
                    float value = sample * CEILING * fade * level;
                    if (value > 1f) value = 1f;
                    if (value < -1f) value = -1f;
                    buffer[i] = (short) (value * 32767);
                    heartFrame++;
                    phase += 1;
                }
                track.write(buffer, 0, FRAMES);
            }
        } catch (Exception ignored) {
            /* لو الصوت مشتغلش، التطبيق بيفضل شغال بالصورة */
        } finally {
            if (track != null) {
                try { track.stop(); } catch (Exception ignored) { }
                try { track.release(); } catch (Exception ignored) { }
            }
        }
    }

    /* نبضة واحدة: نغمة واطية بتنتهي بسرعة. */
    private static float thump(double t, double at) {
        double dt = t - at;
        if (dt < 0 || dt > 0.22) return 0f;
        double env = Math.exp(-dt * 26.0);
        double tone = Math.sin(2 * Math.PI * 62.0 * dt);
        return (float) (tone * env);
    }
}
