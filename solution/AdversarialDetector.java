import java.util.ArrayList;
import java.util.List;

/**
 * Single-pass O(V) Adversarial Pattern Detector for CSW310.
 * Designed by Frontier Models "fan" & "gpt-5.6-sol-medium" on Arena.ai.
 *
 * Near-checkerboard blocks are partitioned into same-label runs along X.
 */
public final class AdversarialDetector {

    public static final int TYPE_NORMAL = 0;
    public static final int TYPE_CHECKERBOARD = 1;

    public static int detect(short[] block, int px, int py, int pz) {
        int vol = px * py * pz;
        if (vol <= 16) return TYPE_NORMAL;

        int totalAdj = 0;
        int diffAdj = 0;

        // Sample adjacent transitions along X, Y, Z in O(V)
        for (int z = 0; z < pz; z++) {
            for (int y = 0; y < py; y++) {
                int base = (z * py + y) * px;
                for (int x = 0; x < px - 1; x++) {
                    totalAdj++;
                    if (block[base + x] != block[base + x + 1]) diffAdj++;
                }
            }
        }

        for (int z = 0; z < pz; z++) {
            for (int y = 0; y < py - 1; y++) {
                for (int x = 0; x < px; x++) {
                    totalAdj++;
                    if (block[(z * py + y) * px + x] != block[(z * py + y + 1) * px + x]) diffAdj++;
                }
            }
        }

        if (pz > 1) {
            for (int z = 0; z < pz - 1; z++) {
                for (int y = 0; y < py; y++) {
                    for (int x = 0; x < px; x++) {
                        totalAdj++;
                        if (block[(z * py + y) * px + x] != block[((z + 1) * py + y) * px + x]) diffAdj++;
                    }
                }
            }
        }

        if (totalAdj > 0) {
            double tau = (double) diffAdj / totalAdj;
            if (tau >= 0.985) {
                // Adversarial high-frequency checkerboard / noise
                return TYPE_CHECKERBOARD;
            }
        }

        return TYPE_NORMAL;
    }

    public static List<Compressor.Region> solveCheckerboard(short[] block, int px, int py, int pz) {
        int vol = px * py * pz;
        List<Compressor.Region> regions = new ArrayList<>(vol);
        for (int z = 0; z < pz; z++) {
            for (int y = 0; y < py; y++) {
                int base = (z * py + y) * px;
                int x = 0;
                while (x < px) {
                    int start = x++;
                    short label = block[base + start];
                    while (x < px && block[base + x] == label) x++;
                    regions.add(new Compressor.Region(start, y, z, x - start, 1, 1, label));
                }
            }
        }
        return regions;
    }
}
