import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Main entry point for the Spatial Block Compressor.
 * Reads one map from standard input (System.in),
 * runs the spatial block compression engine,
 * and writes region records to standard output (System.out).
 */
public class Main {

    public static void main(String[] args) throws Exception {
        Compressor.startClock();
        BufferedReader scanner = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8), 65536);
        FastWriter writer = new FastWriter(System.out);

        // Read header line: x_count,y_count,z_count,parent_x,parent_y,parent_z
        String headerLine = scanner.readLine();
        if (headerLine != null && !headerLine.isEmpty() && headerLine.charAt(0) == '\uFEFF') {
            headerLine = headerLine.substring(1);
        }
        if (headerLine == null || headerLine.trim().isEmpty()) {
            writer.flush();
            return;
        }

        String[] headerParts = headerLine.trim().split(",");
        int X = Integer.parseInt(headerParts[0].trim());
        int Y = Integer.parseInt(headerParts[1].trim());
        int Z = Integer.parseInt(headerParts[2].trim());
        int px = Integer.parseInt(headerParts[3].trim());
        int py = Integer.parseInt(headerParts[4].trim());
        int pz = Integer.parseInt(headerParts[5].trim());

        Compressor.Model model = new Compressor.Model();
        model.X = X;
        model.Y = Y;
        model.Z = Z;
        model.px = px;
        model.py = py;
        model.pz = pz;

        // Read tag,label pairs until blank line
        Map<Integer, Short> tagIds = new HashMap<>();
        List<String> labels = new ArrayList<>();
        while (true) {
            String line = scanner.readLine();
            if (line == null || line.trim().isEmpty()) {
                break;
            }
            int commaIdx = line.indexOf(',');
            if (commaIdx < 0) throw new IOException("Missing comma in tag mapping");
            String tag = line.substring(0, commaIdx).trim();
            String label = line.substring(commaIdx + 1).trim();
            if (tag.codePointCount(0, tag.length()) != 1 || label.isEmpty() || label.indexOf(',') >= 0) {
                throw new IOException("Invalid tag mapping: " + line);
            }
            int id = labels.indexOf(label);
            if (id < 0) {
                id = labels.size();
                labels.add(label);
            }
            if (id > Short.MAX_VALUE) throw new IOException("Too many distinct labels: " + labels.size());
            tagIds.put(tag.codePointAt(0), (short) id);
        }
        byte[][] labelBytes = new byte[labels.size()][];
        for (int id = 0; id < labels.size(); id++) {
            labelBytes[id] = labels.get(id).getBytes(StandardCharsets.UTF_8);
        }

        // Read grid cells
        int totalCells = X * Y * Z;
        model.grid = new short[totalCells];

        for (int z = 0; z < Z; z++) {
            // Slices in 3D might be separated by blank lines
            for (int y = 0; y < Y; y++) {
                String row = scanner.readLine();
                if (row != null) row = row.trim();
                while (row != null && row.trim().isEmpty()) {
                    row = scanner.readLine();
                    if (row != null) row = row.trim();
                }
                if (row == null) throw new IOException("Missing grid row");
                int baseOffset = (z * Y + y) * X;
                int x = 0;
                for (int offset = 0; offset < row.length();) {
                    int tag = row.codePointAt(offset);
                    Short id = tagIds.get(tag);
                    if (id == null) throw new IOException("Unknown grid tag U+" + Integer.toHexString(tag));
                    if (x == X) throw new IOException("Grid row too long");
                    model.grid[baseOffset + x++] = id;
                    offset += Character.charCount(tag);
                }
                if (x != X) throw new IOException("Grid row too short");
            }
        }

        // Run compressor
        List<Compressor.Region> regions = Compressor.compress(model);

        // Output regions
        boolean is2D = (Z == 1);
        for (Compressor.Region r : regions) {
            byte[] label = labelBytes[r.label];
            if (is2D) {
                writer.writeInt(r.x);
                writer.writeChar(',');
                writer.writeInt(r.y);
                writer.writeChar(',');
                writer.writeInt(r.w);
                writer.writeChar(',');
                writer.writeInt(r.h);
                writer.writeChar(',');
                writer.writeLabel(label);
                writer.writeChar('\n');
            } else {
                writer.writeInt(r.x);
                writer.writeChar(',');
                writer.writeInt(r.y);
                writer.writeChar(',');
                writer.writeInt(r.z);
                writer.writeChar(',');
                writer.writeInt(r.w);
                writer.writeChar(',');
                writer.writeInt(r.h);
                writer.writeChar(',');
                writer.writeInt(r.d);
                writer.writeChar(',');
                writer.writeLabel(label);
                writer.writeChar('\n');
            }
        }

        writer.flush();
    }

    public static class FastWriter {
        private final OutputStream out;
        private final byte[] buffer = new byte[65536];
        private final byte[] digits = new byte[12];
        private int ptr = 0;

        public FastWriter(OutputStream out) {
            this.out = out;
        }

        public void writeChar(char c) throws IOException {
            if (ptr >= buffer.length) flush();
            buffer[ptr++] = (byte) c;
        }

        public void writeLabel(byte[] label) throws IOException {
            for (byte b : label) {
                if (ptr >= buffer.length) flush();
                buffer[ptr++] = b;
            }
        }

        public void writeInt(int v) throws IOException {
            if (v == 0) {
                writeChar('0');
                return;
            }
            if (v < 0) {
                writeChar('-');
                v = -v;
            }
            int pos = 0;
            while (v > 0) {
                digits[pos++] = (byte) ('0' + (v % 10));
                v /= 10;
            }
            for (int i = pos - 1; i >= 0; i--) {
                if (ptr >= buffer.length) flush();
                buffer[ptr++] = digits[i];
            }
        }

        public void flush() throws IOException {
            if (ptr > 0) {
                out.write(buffer, 0, ptr);
                ptr = 0;
            }
            out.flush();
        }
    }
}
