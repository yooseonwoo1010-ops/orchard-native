// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;

/** UI-thread only. No coordinates, phone IDs, text or persistent logs. */
final class PhoneStats {
    // MotionEvent generation to the end of host input enqueue, NOT touch-to-photon.
    // Fixed-size histogram: deadline misses do not allocate or cause a sort on touch.
    private final int[] input = new int[252];
    private int n;
    void note(long at, long enqueued) {
        if (at <= 0 || at > enqueued || n >= 8192) return;
        long duration = enqueued - at;
        int bin = (int) Math.min(251, duration / 1_000_000L + (duration % 1_000_000L == 0 ? 0 : 1));
        ++input[bin];
        ++n;
    }
    int takeP95() {
        if (n == 0) return -1;
        int rank = (n * 95 + 99) / 100;
        int result = 0;
        while (result < input.length - 1 && (rank -= input[result]) > 0) ++result;
        java.util.Arrays.fill(input, 0);
        n = 0;
        return result;
    }

    static final class Average {
        private final long[] frames = new long[10], elapsed = new long[10];
        private long totalCount, totalTime;
        private int next, size;
        void clear() {
            size = next = 0;
            totalCount = totalTime = 0;
        }
        int push(long delta, long nanos, boolean valid) {
            if (!valid || delta <= 0 || nanos < 750_000_000L || nanos > 1_750_000_000L) {
                clear(); // no fake zeros for missing timestamps or unobserved app pauses
                return -1;
            }
            if (size == frames.length) {
                totalCount -= frames[next];
                totalTime -= elapsed[next];
            } else ++size;
            frames[next] = delta; elapsed[next] = nanos;
            totalCount += delta; totalTime += nanos;
            next = (next + 1) % frames.length;
            return size == frames.length ? (int)Math.round(totalCount * 1e9 / totalTime) : -1;
        }
    }
}
