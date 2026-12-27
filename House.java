package ru.ruscity.gen;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Дом, подготовленный tools/convert.py. */
public final class House {
    public final int w, h, d;
    public final String[] palette;
    public final int[][] blocks;          // x, y, z, палитра
    public final List<int[]> interior, spots;
    public final Set<Integer> occupied = new HashSet<>(), inside = new HashSet<>();

    private House(DataInputStream in) throws IOException {
        w = in.readUnsignedShort(); h = in.readUnsignedShort(); d = in.readUnsignedShort();
        palette = new String[in.readUnsignedShort()];
        for (int i = 0; i < palette.length; i++) palette[i] = in.readUTF();
        blocks = new int[in.readInt()][];
        for (int i = 0; i < blocks.length; i++) {
            blocks[i] = new int[]{in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedShort()};
            occupied.add(key(blocks[i][0], blocks[i][1], blocks[i][2]));
        }
        interior = list(in); spots = list(in);
        for (int[] c : interior) inside.add(key(c[0], c[1], c[2]));
    }

    private static List<int[]> list(DataInputStream in) throws IOException {
        List<int[]> l = new ArrayList<>();
        for (int i = in.readInt(); i > 0; i--)
            l.add(new int[]{in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedByte()});
        return l;
    }

    public static int key(int x, int y, int z) { return (x + 1) << 18 | (y + 1) << 9 | (z + 1); }

    public static List<House> loadAll() {
        List<House> out = new ArrayList<>();
        for (int i = 0; ; i++) {
            try (InputStream s = House.class.getResourceAsStream("/assets/ruscity/houses/" + i + ".bin")) {
                if (s == null) break;
                out.add(new House(new DataInputStream(new GZIPInputStream(s))));
            } catch (IOException e) { throw new UncheckedIOException(e); }
        }
        if (out.isEmpty()) throw new IllegalStateException("No houses in mod resources");
        return out;
    }
}
