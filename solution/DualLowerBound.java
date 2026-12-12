/**
 * Provable Max-Box-Volume Dual (MBVD) lower-bound calculator.
 *
 * Computes in linear time O(V):
 *   LB_MBVD = ceil( sum_{v in V} 1 / (e_x(v) * e_y(v) * e_z(v)) ) <= OPT
 *
 * Guarantees a valid lower bound using 64-bit fixed-point arithmetic. When any
 * candidate achieves regions.size() <= LB_MBVD, the tournament stops early.
 */
public final class DualLowerBound {

    public static final long FP_SHIFT = 32;
    public static final long FP_ONE = 1L << FP_SHIFT; // 4,294,967,296L

    private static int[] ex = new int[0];
    private static int[] ey = new int[0];
    private static int[] ez = new int[0];

    public static void clearBuffers() {
        ex = new int[0];
        ey = new int[0];
        ez = new int[0];
    }

    public static int compute(short[] block, int px, int py, int pz) {
        int vol = px * py * pz;
        if (ex.length < vol) {
            ex = new int[vol];
            ey = new int[vol];
            ez = new int[vol];
        }

        // 1. Directional extent along X: O(V)
        for (int z = 0; z < pz; z++) {
            for (int y = 0; y < py; y++) {
                int base = (z * py + y) * px;
                int x = 0;
                while (x < px) {
                    short c = block[base + x];
                    int start = x;
                    while (x < px && block[base + x] == c) {
                        x++;
                    }
                    int span = x - start;
                    for (int k = start; k < x; k++) {
                        ex[base + k] = span;
                    }
                }
            }
        }

        // 2. Directional extent along Y: O(V)
        for (int z = 0; z < pz; z++) {
            for (int x = 0; x < px; x++) {
                int y = 0;
                while (y < py) {
                    int idx = (z * py + y) * px + x;
                    short c = block[idx];
                    int start = y;
                    while (y < py && block[(z * py + y) * px + x] == c) {
                        y++;
                    }
                    int span = y - start;
                    for (int k = start; k < y; k++) {
                        ey[(z * py + k) * px + x] = span;
                    }
                }
            }
        }

        // 3. Directional extent along Z: O(V)
        if (pz == 1) {
            for (int i = 0; i < vol; i++) ez[i] = 1;
        } else {
            for (int y = 0; y < py; y++) {
                for (int x = 0; x < px; x++) {
                    int z = 0;
                    while (z < pz) {
                        int idx = (z * py + y) * px + x;
                        short c = block[idx];
                        int start = z;
                        while (z < pz && block[(z * py + y) * px + x] == c) {
                            z++;
                        }
                        int span = z - start;
                        for (int k = start; k < z; k++) {
                            ez[(k * py + y) * px + x] = span;
                        }
                    }
                }
            }
        }

        // 4. Sum reciprocal upper-bound volumes using 64-bit Fixed-Point Rational Math: O(V)
        // Eliminates IEEE 754 precision drift entirely.
        // Integer division (FP_ONE / maxVol) strictly truncates downward,
        // guaranteeing mathematical lower-bound conservatism on all CPU architectures.
        long scaledSum = 0L;
        for (int i = 0; i < vol; i++) {
            long maxVol = (long) ex[i] * ey[i] * ez[i];
            scaledSum += (FP_ONE / maxVol);
        }

        long lb = (scaledSum >> FP_SHIFT);
        if ((scaledSum & (FP_ONE - 1L)) != 0) {
            lb++;
        }
        if (vol > 262_144) {
            clearBuffers();
        }
        return (int) lb;
    }
}
