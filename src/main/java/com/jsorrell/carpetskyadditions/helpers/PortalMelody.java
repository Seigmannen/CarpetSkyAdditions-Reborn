package com.jsorrell.carpetskyadditions.helpers;

import java.util.Arrays;
import java.util.List;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

/**
 * A melody played on Note Blocks, with accompanying tones that must sound together with a certain melody tone.
 *
 * @param melody the tones which must be played in order
 * @param accompaniment the tones which must be played together with a melody tone, before or after it
 * @param chordWindow the max number of ticks between a melody tone and its accompaniment
 * @param timeLimit the max number of ticks from the first to the last tone
 */
public record PortalMelody(List<Tone> melody, List<Accompaniment> accompaniment, int chordWindow, int timeLimit) {
    /** The tune which makes the Ancient City portal malfunction. Change it here. */
    public static final PortalMelody ANCIENT_CITY = new PortalMelody(
            List.of(
                    new Tone(NoteBlockInstrument.HARP, 0), // F#3
                    new Tone(NoteBlockInstrument.HARP, 3), // A3
                    new Tone(NoteBlockInstrument.HARP, 7), // C#4
                    new Tone(NoteBlockInstrument.HARP, 5), // B3
                    new Tone(NoteBlockInstrument.HARP, 3), // A3
                    new Tone(NoteBlockInstrument.HARP, 12)), // F#4
            List.of(
                    new Accompaniment(0, new Tone(NoteBlockInstrument.BASS, 12)), // F#2
                    new Accompaniment(5, new Tone(NoteBlockInstrument.BASS, 19))), // C#3
            4,
            10 * 20);

    /** @param note the Note Block's note value, 0-24 */
    public record Tone(NoteBlockInstrument instrument, int note) {}

    /** @param melodyIndex the index of the melody tone this tone is played together with */
    public record Accompaniment(int melodyIndex, Tone tone) {}

    /** Follows one performance of the melody. */
    public static class Progress {
        private static final long NOT_PLAYED = -1;

        private final PortalMelody tune;
        private final long[] melodyTimes;
        private final long[] accompanimentTimes;
        private int nextMelodyIndex;
        private long startTime;
        private Tone lastTone;
        private long lastToneTime;

        public Progress(PortalMelody tune) {
            this.tune = tune;
            melodyTimes = new long[tune.melody.size()];
            accompanimentTimes = new long[tune.accompaniment.size()];
            reset();
        }

        private void reset() {
            Arrays.fill(melodyTimes, NOT_PLAYED);
            Arrays.fill(accompanimentTimes, NOT_PLAYED);
            nextMelodyIndex = 0;
            startTime = NOT_PLAYED;
        }

        /**
         * Registers a tone.
         *
         * @return whether this tone completed the melody. The progress is then reset.
         */
        public boolean play(Tone tone, long time) {
            // Several Note Blocks playing the same tone at once sound as one
            if (tone.equals(lastTone) && time == lastToneTime) return false;
            lastTone = tone;
            lastToneTime = time;

            if (isExpired(time)) reset();
            if (!accept(tone, time)) {
                // A wrong tone can still be the beginning of a new attempt
                reset();
                accept(tone, time);
            }

            if (!isComplete()) return false;
            reset();
            return true;
        }

        private boolean accept(Tone tone, long time) {
            if (nextMelodyIndex < melodyTimes.length
                    && tone.equals(tune.melody.get(nextMelodyIndex))) {
                melodyTimes[nextMelodyIndex++] = time;
            } else {
                int index = findAccompaniment(tone);
                if (index < 0) return false;
                accompanimentTimes[index] = time;
            }
            if (startTime == NOT_PLAYED) startTime = time;
            return true;
        }

        /** Finds an unplayed accompaniment for either an already played melody tone or the upcoming one. */
        private int findAccompaniment(Tone tone) {
            for (int i = 0; i < accompanimentTimes.length; ++i) {
                Accompaniment accompaniment = tune.accompaniment.get(i);
                if (accompanimentTimes[i] == NOT_PLAYED
                        && accompaniment.melodyIndex <= nextMelodyIndex
                        && tone.equals(accompaniment.tone)) {
                    return i;
                }
            }
            return -1;
        }

        /** Whether the time limit has passed, or one half of a chord has been left without the other for too long. */
        private boolean isExpired(long time) {
            if (startTime == NOT_PLAYED) return false;
            if (time - startTime > tune.timeLimit) return true;
            for (int i = 0; i < accompanimentTimes.length; ++i) {
                long melodyTime = melodyTimes[tune.accompaniment.get(i).melodyIndex];
                long accompanimentTime = accompanimentTimes[i];
                if ((melodyTime == NOT_PLAYED) != (accompanimentTime == NOT_PLAYED)
                        && time - Math.max(melodyTime, accompanimentTime) > tune.chordWindow) {
                    return true;
                }
            }
            return false;
        }

        private boolean isComplete() {
            if (nextMelodyIndex < melodyTimes.length) return false;
            for (long time : accompanimentTimes) {
                if (time == NOT_PLAYED) return false;
            }
            return true;
        }
    }
}
