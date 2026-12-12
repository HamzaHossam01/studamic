package com.studamic.app.sound;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.Random;

/**
 * Focus sounds, synthesised on the device: no audio files, no network, nothing licensed.
 * Each bed is generated once into a looping buffer and played through one AudioTrack.
 */
public final class FocusSoundEngine {

    public static final String OFF = "off";
    public static final String RAIN = "rain";
    public static final String CAFE = "cafe";
    public static final String BROWN = "brown";
    public static final String FAN = "fan";

    private static final int RATE = 44100;
    private static final int SECONDS = 4;

    private static FocusSoundEngine sInstance;

    private AudioTrack track;
    private String type = OFF;
    private float volume = 0.6f;

    public static synchronized FocusSoundEngine get(Context ctx) {
        if (sInstance == null) {
            sInstance = new FocusSoundEngine();
        }
        return sInstance;
    }

    private FocusSoundEngine() {
    }

    public boolean isPlaying() {
        return track != null;
    }

    public String type() {
        return type;
    }

    public void start(String newType, float newVolume) {
        type = newType == null ? OFF : newType;
        volume = newVolume;
        stop();
        if (OFF.equals(type)) {
            return;
        }
        short[] samples = generate(type);
        if (samples == null) {
            return;
        }
        int bytes = samples.length * 2;
        try {
            AudioTrack t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(bytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            t.write(samples, 0, samples.length);
            t.setLoopPoints(0, samples.length, -1);
            t.setVolume(volume);
            t.play();
            track = t;
        } catch (Exception ignored) {
            stop();
        }
    }

    public void setVolume(float newVolume) {
        volume = newVolume;
        if (track != null) {
            try {
                track.setVolume(volume);
            } catch (Exception ignored) {
                // a released track just keeps the stored volume for the next start
            }
        }
    }

    public void stop() {
        if (track != null) {
            try {
                track.stop();
            } catch (Exception ignored) {
                // already stopped
            }
            try {
                track.release();
            } catch (Exception ignored) {
                // nothing to release
            }
            track = null;
        }
    }

    // ------------------------------------------------------------- synthesis

    private short[] generate(String kind) {
        int n = RATE * SECONDS;
        short[] out = new short[n];
        Random random = new Random(20260507L);
        float brown = 0f;
        float low = 0f;
        float prevWhite = 0f;
        float pinkA = 0f;
        float pinkB = 0f;

        // café gets a handful of cup clinks placed through the loop
        int[] clinks = new int[6];
        float[] clinkFreq = new float[6];
        for (int i = 0; i < clinks.length; i++) {
            clinks[i] = random.nextInt(n - RATE / 2);
            clinkFreq[i] = 1500f + random.nextFloat() * 1800f;
        }

        for (int i = 0; i < n; i++) {
            float white = random.nextFloat() * 2f - 1f;
            float sample;
            switch (kind) {
                case RAIN: {
                    // bright hiss with a slow swell, plus soft drops
                    float hiss = white - prevWhite * 0.92f;
                    prevWhite = white;
                    float swell = 0.75f + 0.25f * (float) Math.sin(2 * Math.PI * 0.11 * i / RATE);
                    sample = hiss * 0.16f * swell;
                    if (random.nextFloat() < 0.00022f) {
                        sample += (random.nextFloat() - 0.5f) * 0.5f;
                    }
                    break;
                }
                case CAFE: {
                    brown = brown + 0.015f * (white - brown);
                    pinkA = pinkA + 0.10f * (brown - pinkA);
                    float murmur = pinkA * 3.2f;
                    sample = murmur * 0.5f;
                    for (int c = 0; c < clinks.length; c++) {
                        int at = clinks[c];
                        if (i >= at && i < at + RATE / 4) {
                            float k = (i - at) / (float) (RATE / 4);
                            sample += (float) Math.sin(2 * Math.PI * clinkFreq[c] * (i - at) / RATE)
                                    * 0.06f * (1f - k) * (1f - k);
                        }
                    }
                    break;
                }
                case FAN: {
                    brown = brown + 0.02f * (white - brown);
                    low = low + 0.06f * (brown - low);
                    float hum = (float) Math.sin(2 * Math.PI * 96 * i / RATE) * 0.02f;
                    float wobble = 0.9f + 0.1f * (float) Math.sin(2 * Math.PI * 0.27 * i / RATE);
                    sample = (low * 3.4f + hum) * wobble * 0.55f;
                    break;
                }
                case BROWN:
                default: {
                    brown = brown + 0.02f * (white - brown);
                    pinkB = pinkB + 0.08f * (brown - pinkB);
                    sample = pinkB * 3.6f * 0.55f;
                    break;
                }
            }
            if (sample > 1f) {
                sample = 1f;
            } else if (sample < -1f) {
                sample = -1f;
            }
            out[i] = (short) (sample * 32767f);
        }

        // short fade at the loop seam so the repeat is inaudible
        int fade = RATE / 50;
        for (int i = 0; i < fade; i++) {
            float k = i / (float) fade;
            out[i] = (short) (out[i] * k);
            out[n - 1 - i] = (short) (out[n - 1 - i] * k);
        }
        return out;
    }
}
