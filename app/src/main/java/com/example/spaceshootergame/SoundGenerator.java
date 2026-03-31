package com.example.spaceshootergame;

import android.content.Context;
import android.media.SoundPool;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

public class SoundGenerator {

    /**
     * Generates a WAV file in cache and loads it into SoundPool.
     */
    public static int loadSyntheticSound(Context context, SoundPool pool, String type) {
        File file = new File(context.getCacheDir(), type + ".wav");
        try {
            byte[] data;
            switch (type) {
                case "shoot": data = generateShoot(); break;
                case "explode": data = generateExplode(); break;
                case "pickup": data = generatePickup(); break;
                case "special": data = generateSpecial(); break;
                case "hit": data = generateHit(); break;
                default: return 0;
            }
            writeWavFile(file, data);
            return pool.load(file.getAbsolutePath(), 1);
        } catch (IOException e) {
            return 0;
        }
    }

    /**
     * Generates a longer background music loop.
     */
    public static String getMusicFilePath(Context context) {
        File file = new File(context.getCacheDir(), "bgm_loop.wav");
        if (!file.exists()) {
            try {
                writeWavFile(file, generateSpaceMusic());
            } catch (IOException ignored) {}
        }
        return file.getAbsolutePath();
    }

    private static byte[] generateShoot() {
        int samples = 8000;
        byte[] pcm = new byte[samples];
        for (int i = 0; i < samples; i++) {
            double freq = 1200 - (i * 0.1);
            pcm[i] = (byte) (Math.sin(2 * Math.PI * i * freq / 44100.0) * 127 * (1.0 - (double)i/samples));
        }
        return pcm;
    }

    private static byte[] generateExplode() {
        int samples = 15000;
        byte[] pcm = new byte[samples];
        Random r = new Random();
        for (int i = 0; i < samples; i++) {
            double volume = 1.0 - (double) i / samples;
            pcm[i] = (byte) ((r.nextInt(255) - 127) * volume);
        }
        return pcm;
    }

    private static byte[] generatePickup() {
        int samples = 6000;
        byte[] pcm = new byte[samples];
        for (int i = 0; i < samples; i++) {
            double freq = 400 + (i * 0.2);
            pcm[i] = (byte) (Math.sin(2 * Math.PI * i * freq / 44100.0) * 127);
        }
        return pcm;
    }

    private static byte[] generateHit() {
        int samples = 2000;
        byte[] pcm = new byte[samples];
        Random r = new Random();
        for (int i = 0; i < samples; i++) {
            pcm[i] = (byte) ((r.nextInt(255) - 127) * 0.5);
        }
        return pcm;
    }

    private static byte[] generateSpecial() {
        int samples = 12000;
        byte[] pcm = new byte[samples];
        for (int i = 0; i < samples; i++) {
            double freq = 800 + Math.sin(i * 0.01) * 200;
            pcm[i] = (byte) (Math.sin(2 * Math.PI * i * freq / 44100.0) * 127);
        }
        return pcm;
    }

    private static byte[] generateSpaceMusic() {
        // Generate 8 seconds of low-fi space ambient
        int samples = 44100 * 8;
        byte[] pcm = new byte[samples];
        for (int i = 0; i < samples; i++) {
            // Bass drone
            double drone = Math.sin(2 * Math.PI * i * 55.0 / 44100.0);
            // Pulsing synth
            double pulse = Math.sin(2 * Math.PI * i * (110.0 + Math.sin(i * 0.0001) * 5) / 44100.0);
            pcm[i] = (byte) ((drone * 40) + (pulse * 30));
        }
        return pcm;
    }

    private static void writeWavFile(File file, byte[] pcm) throws IOException {
        FileOutputStream out = new FileOutputStream(file);
        ByteBuffer header = ByteBuffer.allocate(44);
        header.order(ByteOrder.LITTLE_ENDIAN);
        header.put("RIFF".getBytes());
        header.putInt(36 + pcm.length);
        header.put("WAVE".getBytes());
        header.put("fmt ".getBytes());
        header.putInt(16);
        header.putShort((short) 1);
        header.putShort((short) 1);
        header.putInt(44100);
        header.putInt(44100);
        header.putShort((short) 1);
        header.putShort((short) 8);
        header.put("data".getBytes());
        header.putInt(pcm.length);
        out.write(header.array());
        out.write(pcm);
        out.close();
    }
}
