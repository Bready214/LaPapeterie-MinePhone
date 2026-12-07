package com.minephone;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** Sonneries jouées avec les sons des blocs musicaux (partagées client/serveur). Une case = 2 ticks. */
public final class Ringtones {
    public static final String[] NAMES = {"Ouverture", "Carillon", "Marimba", "Cristal", "Basse groove", "Harpe", "Rétro 8-bit", "Flûte"};
    public static final String[] TONES = {"Note", "Bulle", "Tri-ton", "Accord", "Aucun"};

    private static final int R = -1;
    private static final int[][] PATTERNS = {
            {12, 16, 19, 24, R, 19, 24, R, R, R, 12, 16, 19, 24, R, R, R, R, R, R, R, R, R, R},
            {24, R, 19, R, 21, R, 14, R, R, R, 14, R, 21, R, 24, R, 19, R, R, R, R, R, R, R},
            {12, 15, 19, 15, 12, 15, 19, 22, 19, R, R, R, 12, 15, 19, 15, 12, 15, 19, 22, 24, R, R, R},
            {19, 24, 19, 24, 19, 24, R, R, 21, 23, 21, 23, R, R, R, R, R, R, R, R, R, R, R, R},
            {6, R, 6, 13, R, 6, R, 11, 13, R, 6, R, 6, 13, R, 18, R, 16, R, R, R, R, R, R},
            {12, 16, 19, 23, 24, 23, 19, 16, 12, R, R, R, 14, 17, 21, 24, R, R, R, R, R, R, R, R},
            {18, 18, R, 18, R, 14, 18, R, 21, R, R, R, 9, R, R, R, R, R, R, R, R, R, R, R},
            {12, R, 14, R, 16, R, 19, R, 16, R, 14, R, 12, R, R, R, R, R, R, R, R, R, R, R},
    };
    private static final int[][] TONE_PATTERNS = {{19, 24}, {14, 21, R, 21}, {12, 16, 19}, {12, 19, 24, 28}, {}};

    public static SoundEvent instrument(int i) {
        return switch (i % NAMES.length) {
            case 0 -> SoundEvents.NOTE_BLOCK_PLING.value();
            case 1 -> SoundEvents.NOTE_BLOCK_CHIME.value();
            case 2 -> SoundEvents.NOTE_BLOCK_XYLOPHONE.value();
            case 3 -> SoundEvents.NOTE_BLOCK_BELL.value();
            case 4 -> SoundEvents.NOTE_BLOCK_BASS.value();
            case 5 -> SoundEvents.NOTE_BLOCK_HARP.value();
            case 6 -> SoundEvents.NOTE_BLOCK_BIT.value();
            default -> SoundEvents.NOTE_BLOCK_FLUTE.value();
        };
    }

    public static SoundEvent toneInstrument(int i) {
        return switch (i) {
            case 1 -> SoundEvents.NOTE_BLOCK_CHIME.value();
            case 2 -> SoundEvents.NOTE_BLOCK_BELL.value();
            case 3 -> SoundEvents.NOTE_BLOCK_XYLOPHONE.value();
            default -> SoundEvents.NOTE_BLOCK_PLING.value();
        };
    }

    public static int length(int i) {
        return PATTERNS[i % PATTERNS.length].length;
    }

    /** Note à jouer à la case donnée, ou -1. */
    public static int note(int i, int step) {
        int[] p = PATTERNS[i % PATTERNS.length];
        return p[step % p.length];
    }

    public static int[] tone(int i) {
        return TONE_PATTERNS[Math.max(0, Math.min(TONE_PATTERNS.length - 1, i))];
    }

    public static float pitch(int note) {
        return (float) Math.pow(2, (note - 12) / 12.0);
    }

    private Ringtones() {}
}
