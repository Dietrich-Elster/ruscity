package ru.ruscity.gen;

/** Деревья, лавочки, площадки, машины, ларьки и приёмка металла. */
final class Deco {
    static int hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return (h ^ (h >>> 16)) & 0x7fffffff;
    }

    static void tree(Painter p, int x, int y, int z) {
        int h = hash(x, 0, z);
        String kind = h % 3 == 0 ? "oak" : h % 3 == 1 ? "birch" : "spruce";
        int height = 5 + h / 3 % 3;
        String leaves = kind + "_leaves[persistent=true]";
        for (int dy = 2; dy <= height + 1; dy++) {
            int r = kind.equals("spruce") ? (dy > height ? 0 : 1 + (height - dy) % 2) : (dy < height - 2 ? -1 : dy > height - 1 ? 1 : 2);
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (r >= 0 && Math.abs(dx) + Math.abs(dz) <= r + (r > 1 ? 1 : 0)) p.set(x + dx, y + dy, z + dz, leaves);
        }
        for (int dy = 0; dy < height; dy++) p.set(x, y + dy, z, kind + "_log");
    }

    static void bench(Painter p, int x, int y, int z, String facing) {
        p.set(x - 1, y, z, "spruce_trapdoor[facing=west,open=true,half=bottom]");
        p.set(x, y, z, "spruce_stairs[facing=" + facing + "]");
        p.set(x + 1, y, z, "spruce_stairs[facing=" + facing + "]");
        p.set(x + 2, y, z, "spruce_trapdoor[facing=east,open=true,half=bottom]");
    }

    static void lamp(Painter p, int x, int y, int z, int dx, int dz, boolean broken) {
        p.box(x, y, z, x, y + 4, z, "andesite_wall");
        p.set(x, y + 5, z, "smooth_stone_slab");
        p.set(x + dx, y + 5, z + dz, "smooth_stone_slab[type=top]");
        if (!broken) p.set(x + dx, y + 4, z + dz, "lantern[hanging=true]");
    }

    static void playground(Painter p, int x, int y, int z, boolean old) {
        p.box(x, y - 1, z, x + 17, y - 1, z + 11, old ? "coarse_dirt" : "sand");
        // качели
        String post = old ? "spruce_fence" : "crimson_fence";
        for (int i : new int[]{1, 7}) p.box(x + i, y, z + 2, x + i, y + 3, z + 2, post);
        p.box(x + 1, y + 4, z + 2, x + 7, y + 4, z + 2, post);
        for (int i : new int[]{3, 5}) {
            p.box(x + i, y + 2, z + 2, x + i, y + 3, z + 2, "chain");
            p.set(x + i, y + 1, z + 2, "spruce_slab[type=top]");
        }
        // горка
        p.box(x + 11, y, z + 2, x + 11, y + 2, z + 2, "blue_concrete");
        p.box(x + 10, y, z + 2, x + 10, y + 2, z + 2, "ladder[facing=west]");
        p.set(x + 12, y + 2, z + 2, "quartz_stairs[facing=west]");
        p.set(x + 13, y + 1, z + 2, "quartz_stairs[facing=west]");
        p.set(x + 14, y, z + 2, "quartz_stairs[facing=west]");
        // песочница и лесенка-паук
        for (int i = 2; i <= 6; i++) for (int j = 6; j <= 10; j++)
            p.set(x + i, y, z + j, (i == 2 || i == 6 || j == 6 || j == 10) ? "oak_slab" : "air");
        for (int i = 10; i <= 14; i += 2) p.box(x + i, y, z + 8, x + i, y + 1, z + 8, "iron_bars[east=true,west=true]");
        p.box(x + 10, y + 2, z + 8, x + 14, y + 2, z + 8, "iron_bars[east=true,west=true]");
    }

    /** «Выбивалка» для ковров — обязательная деталь двора. */
    static void carpetRack(Painter p, int x, int y, int z) {
        p.box(x, y, z, x, y + 1, z, "iron_bars[east=true]");
        p.box(x + 4, y, z, x + 4, y + 1, z, "iron_bars[west=true]");
        p.box(x, y + 2, z, x + 4, y + 2, z, "iron_bars[east=true,west=true]");
    }

    /** type: 0 «семёрка», 1 УАЗ «буханка», 2 «ГАЗель». Машина стоит вдоль оси X, 3 блока в ширину. */
    static void car(Painter p, int x, int y, int z, int type, boolean wreck) {
        int h = hash(x, y, z);
        String[] paint = {"red", "white", "blue", "green", "yellow", "light_blue"};
        String body = wreck ? (h % 2 == 0 ? "brown_terracotta" : "orange_terracotta")
                : type == 1 ? "green_terracotta" : paint[h % paint.length] + "_concrete";
        int len = type == 0 ? 7 : type == 1 ? 7 : 9;
        String glass = wreck && h % 3 > 0 ? "air" : "gray_stained_glass";
        p.box(x, y + 1, z, x + len - 1, y + 1, z + 2, body);
        for (int wx : new int[]{1, len - 2}) for (int wz : new int[]{0, 2}) {
            p.set(x + wx, y, z + wz, wreck && hash(x + wx, y, z + wz) % 4 == 0 ? "cobblestone_slab" : "coal_block");
            p.set(x + wx, y + 1, z + wz, body);
        }
        if (type == 0) {                       // седан: капот, салон, багажник
            p.box(x + 2, y + 2, z, x + 4, y + 2, z + 2, glass);
            p.box(x + 2, y + 3, z, x + 4, y + 3, z + 2, body);
        } else if (type == 1) {                // буханка
            p.box(x, y + 2, z, x + len - 1, y + 2, z + 2, body);
            for (int i = 1; i < len; i += 2) { p.set(x + i, y + 2, z, glass); p.set(x + i, y + 2, z + 2, glass); }
            p.set(x, y + 2, z + 1, glass);
            p.box(x, y + 3, z, x + len - 1, y + 3, z + 2, wreck ? body : "white_terracotta");
        } else {                               // ГАЗель с фургоном
            p.box(x, y + 2, z, x + 1, y + 2, z + 2, glass);
            p.box(x, y + 3, z, x + 1, y + 3, z + 2, body);
            p.box(x + 3, y + 2, z, x + len - 1, y + 4, z + 2, wreck ? "light_gray_terracotta" : "white_concrete");
        }
        p.set(x, y + 1, z, wreck ? body : "glowstone");
        p.set(x, y + 1, z + 2, wreck ? body : "glowstone");
        p.set(x, y + 1, z + 1, "polished_blackstone");
        if (wreck) { p.set(x + len / 2, y, z - 1, "grass"); p.set(x + 2, y + 4, z + 1, "oak_leaves[persistent=true]"); }
    }

    /** Ларёк по фото «МЕЧТА»: серое железо, решётки, открытые ставни, окошко выдачи. Фасад на -Z. */
    static void kiosk(Painter p, int x, int y, int z, String name, boolean closed, long city) {
        String wall = closed ? "cobblestone" : "light_gray_concrete";
        p.box(x, y - 1, z, x + 6, y - 1, z + 3, "smooth_stone");
        p.box(x, y, z, x + 6, y + 3, z + 3, wall);
        p.box(x + 1, y, z + 1, x + 5, y + 2, z + 2, "air");
        p.box(x + 1, y + 1, z, x + 5, y + 2, z, closed ? "cobweb" : "iron_bars[east=true,west=true]");
        p.box(x + 1, y, z, x + 5, y, z, wall);
        p.set(x + 3, y + 1, z, "air");                                    // окошко
        p.set(x + 3, y, z, "smooth_stone");
        p.box(x + 3, y, z + 3, x + 3, y + 1, z + 3, "air");               // задняя дверь
        p.box(x + 1, y + 1, z + 2, x + 2, y + 1, z + 2, "bookshelf");
        p.box(x + 4, y + 1, z + 2, x + 5, y + 1, z + 2, "barrel");
        p.box(x + 1, y + 2, z + 2, x + 5, y + 2, z + 2, "bookshelf");
        p.set(x + 3, y + 2, z + 2, "air");
        p.set(x + 2, y + 2, z + 1, "lantern[hanging=true]");
        for (int sx : new int[]{x - 1, x + 7})
            p.box(sx, y + 1, z - 1, sx, y + 2, z - 1, "iron_trapdoor[facing=north,open=true]");
        p.box(x - 1, y + 4, z - 1, x + 7, y + 4, z + 4, "smooth_stone_slab");
        p.box(x + 1, y + 3, z, x + 5, y + 3, z, "white_concrete");
        p.sign(x + 3, y + 3, z - 1, "north", true, "cyan", "", closed ? "ЗАКРЫТО" : "«" + name + "»", closed ? "" : "ПРОДУКТЫ", "");
        if (!closed) p.spawn("trader", x + 3, y, z + 1, 0, city);
    }

    /** Приёмка металла по фото: жёлтый контейнер, красные щиты, вывеска на крыше. Фасад на -Z. */
    static void scrapYard(Painter p, int x, int y, int z, boolean closed, long city) {
        p.box(x - 4, y - 1, z - 4, x + 12, y - 1, z + 8, "coarse_dirt");
        p.box(x, y, z, x + 8, y + 4, z + 5, "yellow_terracotta");
        p.box(x + 1, y + 1, z, x + 7, y + 3, z + 4, "air");
        p.box(x + 1, y, z, x + 7, y, z + 4, "spruce_planks");
        p.set(x + 2, y + 1, z + 1, "heavy_weighted_pressure_plate");       // весы
        p.box(x + 6, y + 1, z + 4, x + 7, y + 1, z + 4, "barrel");
        p.set(x + 4, y + 3, z + 3, "lantern[hanging=true]");
        p.box(x - 3, y, z, x - 1, y + 4, z, "red_concrete");               // открытые створки
        p.box(x + 9, y, z, x + 11, y + 4, z, "yellow_terracotta");
        p.sign(x - 2, y + 3, z - 1, "north", true, "white", "ПРИЕМ", "ЛОМА", "ЦВЕТНОГО", "ЧЕРНОГО");
        p.sign(x - 2, y + 2, z - 1, "north", true, "white", "МЕТАЛЛА", "", "", "");
        p.sign(x + 10, y + 3, z - 1, "north", true, "red", "МЕДЬ", "АЛЮМИНИЙ", "НЕРЖАВЕЙКА", "");
        for (int sx : new int[]{x + 1, x + 7}) p.box(sx, y + 5, z, sx, y + 5, z, "iron_bars");
        p.box(x + 1, y + 6, z, x + 7, y + 8, z, "yellow_concrete");
        p.sign(x + 4, y + 7, z - 1, "north", true, "red", "", "ПРИЕМ", "МЕТАЛЛА", "");
        p.set(x, y, z - 2, "stone_bricks");
        p.set(x + 8, y, z - 2, "stone_bricks");
        if (!closed) p.spawn("buyer", x + 5, y + 1, z + 2, 0, city);
    }
}
