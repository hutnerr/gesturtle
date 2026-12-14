package com.gesturtle.ui.common;

import com.gesturtle.model.Segment;

/**
 * Wording helpers for numbers shown to people, so every screen says "1 min
 * each" the same way instead of each one inventing its own "60s/image".
 * Short unit suffixes like "s" and "m" are fine for the setup form's
 * dropdowns, but in sentences they read as code, and someone who just wants
 * to draw shouldn't have to decode them.
 */
public final class PlainText {
    private PlainText() {
    }

    /** "45 sec", "1 min", "1 min 30 sec", "10 min". */
    public static String duration(int seconds) {
        if (seconds < 60) return seconds + " sec";
        int minutes = seconds / 60;
        int rest = seconds % 60;
        return minutes + " min" + (rest == 0 ? "" : " " + rest + " sec");
    }

    /** "1 image", "20 images". */
    public static String count(long n, String noun) {
        return n + " " + noun + (n == 1 ? "" : "s");
    }

    /** The image count and timing half of a segment's one-line summary, e.g. "20 images, 1 min each". */
    public static String countAndTiming(Segment segment) {
        String count = segment.itemCount() == null ? "all matching images" : count(segment.itemCount(), "image");
        String timing;
        if (segment.isMemoryMode()) {
            timing = "from memory (look " + duration(segment.memoryShowSeconds())
                    + ", draw " + duration(segment.memoryHideSeconds()) + ")";
        } else if (segment.isRamped()) {
            timing = duration(segment.secondsPerImage()) + " each, changing to " + duration(segment.rampToSeconds());
        } else {
            timing = segment.isTimed() ? duration(segment.secondsPerImage()) + " each" : "no timer";
        }
        return count + ", " + timing;
    }
}
