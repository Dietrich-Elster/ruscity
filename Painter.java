package ru.ruscity.gen;

/** Обрезает всё рисование границами одного чанка. */
final class Painter {
    final int minX, minZ;
    private final Out out;
    Painter(Out out, int cx, int cz) { this.out = out; minX = cx << 4; minZ = cz << 4; }

    boolean has(int x, int z) { return x >= minX && x < minX + 16 && z >= minZ && z < minZ + 16; }
    boolean touches(int x1, int z1, int x2, int z2) { return x2 >= minX && x1 < minX + 16 && z2 >= minZ && z1 < minZ + 16; }
    void set(int x, int y, int z, String s) { if (y > 0 && y < 256 && has(x, z)) out.set(x, y, z, s.indexOf(':') < 0 ? "minecraft:" + s : s); }
    void box(int x1, int y1, int z1, int x2, int y2, int z2, String s) {
        for (int x = Math.max(x1, minX); x <= Math.min(x2, minX + 15); x++)
            for (int z = Math.max(z1, minZ); z <= Math.min(z2, minZ + 15); z++)
                for (int y = y1; y <= y2; y++) set(x, y, z, s);
    }
    void sign(int x, int y, int z, String facing, boolean wall, String color, String... lines) {
        if (has(x, z)) out.sign(x, y, z, facing, wall, color, lines);
    }
    void spawn(String type, int x, int y, int z, int variant, long city) {
        if (has(x, z)) out.spawn(type, x, y, z, variant, city);
    }
}
