package ru.ruscity.gen;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;

/**
 * Весь мир делится на регионы, в каждом один город; соседние соединены трассами.
 * Любой чанк строится независимо: результат зависит только от зерна и координат.
 */
public final class CityGen {
    public static final int REGION = 1280, W = 320, D = 416, MARGIN = 24;
    private static final String[] NAMES = {"Красногорск-7", "Верхнеуральск", "Новосоветск", "Заречный", "Октябрьск",
            "Усть-Илимка", "Железнодольск", "Светлогорье", "Прокопьевка", "Дальнегорск", "Рудный Яр", "Химмаш",
            "Берёзовск-Южный", "Лесозаводск", "Шахтинск", "Первомайка", "Абаканово", "Тайшет-2", "Снежногорск", "Энергетик"};
    private static final String[] KIOSKS = {"МЕЧТА", "СОЮЗ", "РАДУГА", "УЮТ", "БЕРЁЗКА", "У ДОМА"};

    private final long seed;
    private final IntBinaryOperator land;   // высота естественной поверхности
    private final List<House> houses;
    private final double abandonedChance;
    private final Map<Long, City> cities = new ConcurrentHashMap<>();
    private final Map<Long, List<Obj>> objects = new ConcurrentHashMap<>();
    private final Map<Long, Integer> heights = new ConcurrentHashMap<>();

    public CityGen(long seed, IntBinaryOperator land, List<House> houses, double abandonedChance) {
        this.seed = seed; this.land = land; this.houses = houses; this.abandonedChance = abandonedChance;
    }

    private static long pack(int a, int b) { return (long) a << 32 | (b & 0xffffffffL); }

    private int height(int x, int z) {
        // расчёт высоты в Minecraft дорогой: берём одну точку на квадрат 4×4
        int qx = x & ~3, qz = z & ~3;
        if (heights.size() > 200_000) heights.clear();
        return heights.computeIfAbsent(pack(qx, qz), k -> land.applyAsInt(qx, qz));
    }

    public City city(int rx, int rz) {
        City c = cities.get(pack(rx, rz));
        if (c != null) return c;
        Random r = new Random(seed ^ (rx * 341873128712L + rz * 132897987541L + 9001));
        boolean spawn = rx == 0 && rz == 0;
        int x0 = rx * REGION + 96 + (spawn ? 0 : r.nextInt(REGION - W - 192));
        int z0 = rz * REGION + 96 + (spawn ? 0 : r.nextInt(REGION - D - 192));
        int g = Math.max(64, Math.min(90, height(x0 + W / 2, z0 + D / 2) - 1));
        boolean abandoned = !spawn && r.nextDouble() < abandonedChance;
        String name = NAMES[Math.floorMod(rx * 7 + rz * 13 + (int) seed, NAMES.length)];
        c = new City(x0, z0, g, abandoned, name, pack(rx, rz));
        cities.putIfAbsent(pack(rx, rz), c);
        return c;
    }

    public City cityAt(int x, int z) {
        City c = city(Math.floorDiv(x, REGION), Math.floorDiv(z, REGION));
        int u = x - c.x0, v = z - c.z0;
        return u >= 0 && u < W && v >= 0 && v < D ? c : null;
    }

    public void generate(int cx, int cz, Out out) {
        Painter p = new Painter(out, cx, cz);
        int rx = Math.floorDiv(p.minX, REGION), rz = Math.floorDiv(p.minZ, REGION);
        City c = city(rx, rz);
        Route[] routes = {route(rx, rz, true), route(rx - 1, rz, true), route(rx, rz, false), route(rx, rz - 1, false)};
        for (int x = p.minX; x < p.minX + 16; x++)
            for (int z = p.minZ; z < p.minZ + 16; z++) {
                int u = x - c.x0, v = z - c.z0;
                if (u >= 0 && u < W && v >= 0 && v < D) cityColumn(p, c, x, z, u, v);
                else if (!highwayColumn(p, routes, x, z)) {
                    int dist = Math.max(Math.max(-u, u - W + 1), Math.max(-v, v - D + 1));
                    if (dist < MARGIN) slope(p, c, x, z, dist);
                }
            }
        for (Route r : routes) r.objects(p);
        if (p.touches(c.x0 - 8, c.z0 - 8, c.x0 + W + 8, c.z0 + D + 8))
            for (Obj o : objects.computeIfAbsent(c.key, k -> build(c)))
                if (p.touches(o.x1, o.z1, o.x2, o.z2)) o.draw.accept(p);
    }

    /** Плавный переход от площадки города к природному рельефу. */
    private void slope(Painter p, City c, int x, int z, int dist) {
        int nat = height(x, z) - 1;
        int y = c.g + (nat - c.g) * dist / MARGIN;
        for (int i = y + 1; i <= nat + 12; i++) p.set(x, i, z, "air");
        for (int i = Math.min(nat, y - 3); i < y; i++) p.set(x, i, z, "dirt");
        p.set(x, y, z, "grass_block");
    }

    private void prepare(Painter p, int x, int z, int g) {
        int nat = height(x, z);
        for (int y = g + 1; y <= Math.max(g + 56, nat + 16); y++) p.set(x, y, z, "air");
        for (int y = Math.max(5, Math.min(nat - 2, g - 4)); y < g; y++) p.set(x, y, z, "dirt");
    }

    // ---------------------------------------------------------------- дороги и вода в городе

    private static int[] roadAlong(int t) {          // смещение, полуширина, тротуар
        if (t >= 0 && t <= 16) return new int[]{t - 8, 3, 2};
        if (t >= 150 && t <= 170) return new int[]{t - 160, 7, 3};
        if (t >= 303 && t <= 319) return new int[]{t - 311, 3, 2};
        return null;
    }

    private void cityColumn(Painter p, City c, int x, int z, int u, int v) {
        int g = c.g, h = Deco.hash(x, 1, z) % 100;
        prepare(p, x, z, g);
        int[] ns = roadAlong(u), ew = v < 320 ? roadAlong(v) : null;
        if (ns != null && v >= 320 && ns[1] != 7) ns = null;
        // река с закруглёнными концами
        int ex = Math.max(0, Math.max(40 - u, u - 280)), ev = Math.abs(v - 336);
        double river = Math.sqrt(ex * ex + ev * ev) + Math.sin(u / 17.0) * 1.5;
        // озеро в лесопарке
        double lake = Math.pow((u - 80) / 42.0, 2) + Math.pow((v - 383) / 24.0, 2);
        double pond = Math.pow((u - 245) / 24.0, 2) + Math.pow((v - 390) / 16.0, 2);
        boolean water = river < 9 || lake < 1 || pond < 1;

        boolean roadNS = ns != null && Math.abs(ns[0]) <= ns[1], roadEW = ew != null && Math.abs(ew[0]) <= ew[1];
        boolean walk = !roadNS && !roadEW && ((ns != null && Math.abs(ns[0]) <= ns[1] + ns[2]) || (ew != null && Math.abs(ew[0]) <= ew[1] + ew[2]));
        boolean road = roadNS || roadEW;

        if (water) {
            p.set(x, g - 4, z, "gravel");
            p.box(x, g - 3, z, x, g - 1, z, "water");
            p.set(x, g, z, "air");
            if (!road && !walk) return;
        } else if (river < 11 && !road && !walk) {
            p.set(x, g, z, "stone_bricks");
            if (river < 10) p.set(x, g + 1, z, "andesite_wall");
            return;
        }

        String surface = "grass_block";
        if (road) {
            surface = c.abandoned && h < 30 ? (h < 12 ? "grass_block" : h < 22 ? "gravel" : "cobblestone") : "gray_concrete";
            boolean paintOk = !(roadNS && roadEW) && !(c.abandoned && h > 55);
            if (paintOk) {
                int[] r = roadNS ? ns : ew;
                int along = roadNS ? v : u, d = Math.abs(r[0]);
                int[] cross = roadNS ? (v < 320 ? roadAlong(v) : null) : roadAlong(u);
                boolean zebra = cross != null && Math.abs(cross[0]) > cross[1] && Math.abs(cross[0]) <= cross[1] + cross[2];
                if (zebra) { if (Math.floorMod(r[0], 2) == 0) surface = "white_concrete"; }
                else if (r[1] == 7 && d == 0) surface = "yellow_concrete";
                else if (((r[1] == 7 && (d == 3 || d == 5)) || (r[1] == 3 && d == 0)) && along % 6 < 3) surface = "white_concrete";
            }
        } else if (walk) {
            surface = c.abandoned && h < 35 ? (h < 18 ? "grass_block" : "mossy_cobblestone") : "polished_andesite";
        } else if (c.abandoned && h < 12) surface = "coarse_dirt";
        p.set(x, g, z, surface);

        // перила моста
        if (water && walk && ns != null && Math.abs(ns[0]) == ns[1] + ns[2]) p.set(x, g + 1, z, "andesite_wall");
        // растительность
        if (surface.equals("grass_block")) {
            if (c.abandoned) {
                if (h < 30) p.set(x, g + 1, z, "grass");
                else if (h < 38) { p.set(x, g + 1, z, "tall_grass[half=lower]"); p.set(x, g + 2, z, "tall_grass[half=upper]"); }
                else if (h < 41) p.set(x, g + 1, z, "oak_leaves[persistent=true]");
            } else if (!road && !walk) {
                if (h < 5) p.set(x, g + 1, z, "grass");
                else if (h == 5) p.set(x, g + 1, z, "dandelion");
                else if (h == 6) p.set(x, g + 1, z, "oxeye_daisy");
            }
        }
    }

    // ---------------------------------------------------------------- объекты города

    private static final class Obj {
        final int x1, z1, x2, z2;
        final Consumer<Painter> draw;
        Obj(int x1, int z1, int x2, int z2, Consumer<Painter> draw) { this.x1 = x1; this.z1 = z1; this.x2 = x2; this.z2 = z2; this.draw = draw; }
    }

    private List<Obj> build(City c) {
        List<Obj> l = new ArrayList<>();
        Random r = new Random(seed ^ c.key * 31);
        int g = c.g, y = g + 1;
        boolean old = c.abandoned;
        House a = houses.get(0), b = houses.get(houses.size() > 1 ? 1 : 0);
        // уличные фонари
        for (int road : new int[]{8, 160, 311}) {
            int off = road == 160 ? 8 : 4;
            for (int t = 24; t < 300; t += 20) {
                if (Math.abs(t - 160) < 14) continue;
                for (int side : new int[]{-1, 1}) {
                    int px = c.x0 + road + side * off, pz = c.z0 + t, qx = c.x0 + t, qz = c.z0 + road + side * off;
                    boolean broken = old && r.nextInt(4) > 0;
                    l.add(new Obj(px - 2, pz, px + 2, pz, p -> Deco.lamp(p, px, y, pz, -side, 0, broken)));
                    l.add(new Obj(qx, qz - 2, qx, qz + 2, p -> Deco.lamp(p, qx, y, qz, 0, -side, broken)));
                }
            }
        }
        // кварталы: левый верхний угол (u, v)
        quarter(l, c, r, 18, 18, new House[]{a}, new House[]{a});
        quarter(l, c, r, 172, 18, new House[]{b, b}, new House[]{b, b});
        quarter(l, c, r, 18, 172, new House[]{a}, new House[]{b, b});
        // торговый квартал со сквером
        int sx = c.x0 + 174, sz = c.z0 + 172;
        String k1 = KIOSKS[r.nextInt(KIOSKS.length)], k2 = KIOSKS[r.nextInt(KIOSKS.length)];
        l.add(new Obj(sx + 8, sz + 1, sx + 16, sz + 10, p -> Deco.kiosk(p, sx + 9, y, sz + 4, k1, old, c.key)));
        l.add(new Obj(sx + 28, sz + 1, sx + 36, sz + 10, p -> Deco.kiosk(p, sx + 29, y, sz + 4, k2, old, c.key)));
        l.add(new Obj(sx + 88, sz + 2, sx + 106, sz + 18, p -> Deco.scrapYard(p, sx + 92, y, sz + 8, old, c.key)));
        for (int i = 20; i <= 110; i += 30) for (int j = 40; j <= 100; j += 30) {
            int bx = sx + i, bz = sz + j;
            l.add(new Obj(bx - 2, bz - 2, bx + 4, bz + 2, p -> Deco.bench(p, bx, y, bz, "south")));
        }
        l.add(new Obj(sx + 2, sz + 24, sx + 128, sz + 26, p -> p.box(sx + 2, g, sz + 24, sx + 128, g, sz + 26, old ? "gravel" : "polished_andesite")));
        trees(l, c, r, 174, 200, 302, 302, 11);
        // лесопарк
        trees(l, c, r, 4, 353, 148, 412, old ? 6 : 8);
        trees(l, c, r, 174, 353, 316, 412, old ? 6 : 8);
        for (int v = 356; v <= 404; v += 16) {
            int bx = c.x0 + 148 - 1, bz = c.z0 + v;
            l.add(new Obj(bx - 4, bz, bx + 3, bz, p -> Deco.bench(p, bx - 2, y, bz, "south")));
        }
        // припаркованные и брошенные машины на улицах
        for (int i = 0; i < 8; i++) {
            int u = 30 + r.nextInt(250), side = r.nextBoolean() ? 4 : -7, type = r.nextInt(3);
            if (Math.abs(u - 155) < 22) continue;
            int cx = c.x0 + u, cz = c.z0 + 160 + side;
            l.add(new Obj(cx - 1, cz - 1, cx + 10, cz + 4, p -> Deco.car(p, cx, y, cz, type, old)));
        }
        // въездные знаки
        int[][] entries = {{2, 169, 'w'}, {317, 151, 'e'}, {169, 2, 'n'}, {151, 413, 's'}};
        for (int[] e : entries) {
            int ex = c.x0 + e[0], ez = c.z0 + e[1];
            String face = e[2] == 'w' ? "west" : e[2] == 'e' ? "east" : e[2] == 'n' ? "north" : "south";
            l.add(new Obj(ex, ez, ex, ez, p -> {
                p.box(ex, y, ez, ex, y + 1, ez, "andesite_wall");
                p.set(ex, y + 2, ez, "white_concrete");
                p.sign(ex, y + 3, ez, face, false, "black", "", c.name, old ? "(заброшен)" : "", "");
            }));
        }
        extras(l, c);
        return l;
    }

    /** Мелочи, заполняющие пустоты: аллеи, гаражи, площадь, дорожки. */
    private void extras(List<Obj> l, City c) {
        int g = c.g, y = g + 1;
        boolean old = c.abandoned;
        // ряды деревьев вдоль проспектов
        for (int t = 26; t < 296; t += 10) {
            if (Math.abs(t - 160) < 18) continue;
            for (int off : new int[]{-13, 13}) {
                int[][] at = {{160 + off, t}, {t, 160 + off}};
                for (int[] a : at) {
                    int x = c.x0 + a[0], z = c.z0 + a[1];
                    l.add(new Obj(x - 3, z - 3, x + 3, z + 3, p -> Deco.tree(p, x, y, z)));
                }
            }
        }
        // площадь перед ларьками и дорожки лесопарка
        path(l, c, 180, 171, 214, 176, old);
        path(l, c, 176, 186, 300, 189, old);
        path(l, c, 4, 358, 148, 359, old);
        path(l, c, 30, 409, 146, 410, old);
        path(l, c, 174, 363, 316, 364, old);
        path(l, c, 140, 353, 142, 410, old);
        // гаражи-ракушки и мусорки вдоль краёв дворов
        for (int[] q : new int[][]{{18, 18}, {172, 18}, {18, 172}})
            for (int i = 0; i < 6; i++) {
                int gx = c.x0 + q[0] + 1 + i * 6, gz = c.z0 + q[1] + 120 + 9;
                if (i == 5) l.add(new Obj(gx, gz, gx + 4, gz + 1, p -> {
                    for (int k = 0; k < 3; k++) p.set(gx + k * 2, y, gz, "cauldron[level=0]");
                    p.box(gx, y, gz + 1, gx + 4, y + 1, gz + 1, "iron_bars[east=true,west=true]");
                }));
                else l.add(new Obj(gx, gz - 5, gx + 4, gz, p -> {
                    String wall = old ? "brown_terracotta" : "light_gray_terracotta";
                    p.box(gx, y, gz - 4, gx + 4, y + 2, gz, wall);
                    p.box(gx + 1, y, gz - 4, gx + 3, y + 2, gz - 1, "air");
                    p.box(gx + 1, y, gz - 4, gx + 3, y + 1, gz - 4, old ? "air" : "iron_bars[east=true,west=true]");
                    p.box(gx, y + 3, gz - 4, gx + 4, y + 3, gz, "stone_slab");
                }));
            }
        // клумбы и лавочки вдоль боковых дорожек
        for (int[] q : new int[][]{{18, 18}, {172, 18}, {18, 172}}) {
            path(l, c, q[0] + 41, q[1] + 36, q[0] + 43, q[1] + 90, old);
            path(l, c, q[0] + 88, q[1] + 36, q[0] + 90, q[1] + 90, old);
            for (int v = 46; v <= 82; v += 12) {
                int x = c.x0 + q[0] + 45, z = c.z0 + q[1] + v;
                l.add(new Obj(x, z - 1, x + 2, z + 1, p -> {
                    p.box(x, y, z - 1, x + 2, y, z + 1, "oak_leaves[persistent=true]");
                    p.set(x + 1, y, z, old ? "grass" : "rose_bush[half=lower]");
                    if (!old) p.set(x + 1, y + 1, z, "rose_bush[half=upper]");
                }));
                int bx = c.x0 + q[0] + 84;
                l.add(new Obj(bx - 1, z, bx + 2, z, p -> Deco.bench(p, bx, y, z, "east")));
            }
        }
    }

    private void path(List<Obj> l, City c, int u1, int v1, int u2, int v2, boolean old) {
        int x1 = c.x0 + u1, z1 = c.z0 + v1, x2 = c.x0 + u2, z2 = c.z0 + v2;
        l.add(0, new Obj(x1, z1, x2, z2, p -> {
            for (int x = Math.max(x1, p.minX); x <= Math.min(x2, p.minX + 15); x++)
                for (int z = Math.max(z1, p.minZ); z <= Math.min(z2, p.minZ + 15); z++) {
                    p.set(x, c.g, z, old && Deco.hash(x, 4, z) % 3 == 0 ? "grass_block" : "polished_andesite");
                    p.set(x, c.g + 1, z, "air");
                }
        }));
    }

    private void trees(List<Obj> l, City c, Random r, int u1, int v1, int u2, int v2, int step) {
        for (int u = u1; u <= u2; u += step)
            for (int v = v1; v <= v2; v += step) {
                int tu = u + r.nextInt(step / 2), tv = v + r.nextInt(step / 2);
                double lake = Math.pow((tu - 80) / 46.0, 2) + Math.pow((tv - 383) / 27.0, 2);
                double pond = Math.pow((tu - 245) / 28.0, 2) + Math.pow((tv - 390) / 19.0, 2);
                if (lake < 1 || pond < 1 || (tu > 146 && tu < 174)) continue;
                int x = c.x0 + tu, z = c.z0 + tv;
                l.add(new Obj(x - 3, z - 3, x + 3, z + 3, p -> Deco.tree(p, x, c.g + 1, z)));
            }
    }

    /** Двор 130×130: дома сверху и снизу, проезды, машины, площадка, лавочки, деревья. */
    private void quarter(List<Obj> l, City c, Random r, int u, int v, House[] top, House[] bottom) {
        int x = c.x0 + u, z = c.z0 + v, g = c.g, y = g + 1;
        boolean old = c.abandoned;
        int topDepth = top[0].d, bottomZ = 126 - bottom[0].d;
        for (int drive : new int[]{topDepth + 3, bottomZ - 7}) {
            int dz = z + drive;
            l.add(new Obj(x, dz, x + 129, dz + 3, p -> {
                for (int i = Math.max(x, p.minX); i <= Math.min(x + 129, p.minX + 15); i++)
                    for (int j = dz; j <= dz + 3; j++)
                        p.set(i, g, j, old && Deco.hash(i, 2, j) % 3 == 0 ? "grass_block" : "light_gray_concrete");
            }));
            for (int i = 4; i < 120; i += 22) {
                if (r.nextInt(3) == 0) continue;
                int cx = x + i + r.nextInt(6), type = r.nextInt(3);
                l.add(new Obj(cx - 1, dz - 1, cx + 10, dz + 4, p -> Deco.car(p, cx, y, dz, type, old)));
            }
        }
        row(l, c, x, z, top, true);
        row(l, c, x, z + bottomZ, bottom, false);
        int mid = z + (topDepth + 8 + bottomZ - 8) / 2;
        l.add(new Obj(x + 50, mid - 6, x + 68, mid + 6, p -> Deco.playground(p, x + 50, y, mid - 6, old)));
        l.add(new Obj(x + 80, mid, x + 85, mid, p -> Deco.carpetRack(p, x + 80, y, mid)));
        for (int i : new int[]{40, 74}) {
            l.add(new Obj(x + i - 1, mid - 8, x + i + 2, mid - 8, p -> Deco.bench(p, x + i, y, mid - 8, "north")));
            l.add(new Obj(x + i - 1, mid + 8, x + i + 2, mid + 8, p -> Deco.bench(p, x + i, y, mid + 8, "south")));
        }
        for (int i = 56; i <= 62; i += 6) {
            int fx = x + i;
            l.add(new Obj(fx, mid - 10, fx + 3, mid - 9, p -> {
                if (old) return;
                String[] flowers = {"poppy", "allium", "cornflower", "azure_bluet"};
                for (int a = 0; a < 4; a++) for (int b = 0; b < 2; b++) p.set(fx + a, y, mid - 10 + b, flowers[(a + b) % 4]);
            }));
        }
        trees(l, c, r, u + 3, v + (mid - z) - 10, u + 34, v + (mid - z) + 8, 9);
        trees(l, c, r, u + 94, v + (mid - z) - 10, u + 124, v + (mid - z) + 8, 9);
    }

    private void row(List<Obj> l, City c, int x, int z, House[] row, boolean flip) {
        int total = -10;
        for (House h : row) total += h.w + 10;
        int cursor = x + (130 - total) / 2;
        for (House h : row) {
            int hx = cursor;
            cursor += h.w + 10;
            l.add(new Obj(hx - 1, z - 1, hx + h.w, z + h.d, p -> house(p, c, h, hx, c.g, z, flip)));
        }
    }

    // ---------------------------------------------------------------- дома

    private static String flip180(String s) {
        return s.replace("facing=north", "facing=#").replace("facing=south", "facing=north").replace("facing=#", "facing=south")
                .replace("facing=east", "facing=#").replace("facing=west", "facing=east").replace("facing=#", "facing=west")
                .replace("north=", "n#=").replace("south=", "north=").replace("n#=", "south=")
                .replace("east=", "e#=").replace("west=", "east=").replace("e#=", "west=");
    }

    private void house(Painter p, City c, House h, int ox, int oy, int oz, boolean flip) {
        String[] pal = h.palette.clone();
        if (flip) for (int i = 0; i < pal.length; i++) pal[i] = flip180(pal[i]);
        for (int[] b : h.blocks) {
            int x = ox + (flip ? h.w - 1 - b[0] : b[0]), z = oz + (flip ? h.d - 1 - b[2] : b[2]), y = oy + b[1];
            if (!p.has(x, z)) continue;
            String s = pal[b[3]];
            if (c.abandoned) s = ruin(s, x, y, z);
            p.set(x, y, z, s);
        }
        if (c.abandoned) {
            for (int[] a : h.interior) {
                int x = ox + (flip ? h.w - 1 - a[0] : a[0]), z = oz + (flip ? h.d - 1 - a[2] : a[2]), y = oy + a[1];
                if (!p.has(x, z) || h.occupied.contains(House.key(a[0], a[1], a[2]))) continue;
                int k = Deco.hash(x, y, z) % 100;
                if (k < 3) p.set(x, y, z, "cobweb");
                else if (k < 14) p.set(x, y, z, "brown_carpet");
            }
            overgrow(p, h, ox, oy, oz, flip);
        } else {
            for (int i = 0; i < Math.min(5, h.spots.size()); i++) {
                int[] a = h.spots.get(i);
                int x = ox + (flip ? h.w - 1 - a[0] : a[0]), z = oz + (flip ? h.d - 1 - a[2] : a[2]);
                p.spawn("resident", x, oy + a[1], z, Deco.hash(x, a[1], z) % 4, c.key);
            }
        }
    }

    /** Лианы на стенах и кусты на крыше. */
    private void overgrow(Painter p, House h, int ox, int oy, int oz, boolean flip) {
        String[] side = {"south", "north", "east", "west"};
        int[][] off = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        for (int[] b : h.blocks) {
            int x = ox + (flip ? h.w - 1 - b[0] : b[0]), z = oz + (flip ? h.d - 1 - b[2] : b[2]), y = oy + b[1];
            if (x < p.minX - 1 || x > p.minX + 16 || z < p.minZ - 1 || z > p.minZ + 16) continue;
            if (b[1] > 20 && !h.occupied.contains(House.key(b[0], b[1] + 1, b[2])) && !h.inside.contains(House.key(b[0], b[1] + 1, b[2]))
                    && Deco.hash(x, y, z) % 23 == 0) p.set(x, y + 1, z, "oak_leaves[persistent=true]");
            String base = h.palette[b[3]];
            if (base.contains("glass") || base.contains("door") || base.contains("slab") || base.contains("stairs")) continue;
            for (int i = 0; i < 4; i++) {
                int hx = b[0] + (flip ? -off[i][0] : off[i][0]), hz = b[2] + (flip ? -off[i][1] : off[i][1]);
                if (hx >= 0 && hx < h.w && hz >= 0 && hz < h.d) continue;     // только наружный периметр
                if (Deco.hash(x + i, y / 4, z) % 9 != 0) continue;
                p.set(x + off[i][0], y, z + off[i][1], "vine[" + side[i] + "=true]");
            }
        }
    }

    private static String ruin(String s, int x, int y, int z) {
        int k = Deco.hash(x, y, z) % 100;
        if (s.contains("glass")) return k < 40 ? "minecraft:air" : s;
        if (s.contains("_door")) return Deco.hash(x, s.contains("half=upper") ? y - 1 : y, z) % 100 < 45 ? "minecraft:air" : s;
        if (s.contains("lantern")) return "minecraft:air";
        if (s.endsWith(":white_concrete")) return k < 12 ? "minecraft:light_gray_terracotta" : k < 18 ? "minecraft:cobblestone" : s;
        if (s.endsWith(":smooth_sandstone")) return k < 15 ? "minecraft:sandstone" : k < 20 ? "minecraft:mossy_cobblestone" : s;
        if (s.endsWith(":andesite") || s.endsWith(":diorite") || s.endsWith(":polished_diorite")) return k < 14 ? "minecraft:mossy_cobblestone" : s;
        if (s.endsWith(":bricks")) return k < 25 ? "minecraft:mossy_stone_bricks" : s;
        return s;
    }

    // ---------------------------------------------------------------- трассы

    private Route route(int rx, int rz, boolean east) {
        City a = city(rx, rz), b = east ? city(rx + 1, rz) : city(rx, rz + 1);
        return new Route(a, b, east);
    }

    /** Ломаная из трёх отрезков между соседними городами. */
    private final class Route {
        final int[][] pt;
        final int ga, gb;
        final boolean old;
        Route(City a, City b, boolean east) {
            ga = a.g; gb = b.g; old = a.abandoned && b.abandoned;
            if (east) {
                int m = (a.x0 + W + b.x0) / 2;
                pt = new int[][]{{a.x0 + W, a.z0 + 160}, {m, a.z0 + 160}, {m, b.z0 + 160}, {b.x0 - 1, b.z0 + 160}};
            } else {
                int m = (a.z0 + D + b.z0) / 2;
                pt = new int[][]{{a.x0 + 160, a.z0 + D}, {a.x0 + 160, m}, {b.x0 + 160, m}, {b.x0 + 160, b.z0 - 1}};
            }
        }
        int length(int i) { return Math.abs(pt[i + 1][0] - pt[i][0]) + Math.abs(pt[i + 1][1] - pt[i][1]); }
        int total() { return length(0) + length(1) + length(2); }
        int[] at(int s) {
            for (int i = 0; i < 3; i++) {
                int n = length(i);
                if (s <= n || i == 2) {
                    int dx = Integer.signum(pt[i + 1][0] - pt[i][0]), dz = Integer.signum(pt[i + 1][1] - pt[i][1]);
                    return new int[]{pt[i][0] + dx * s, pt[i][1] + dz * s, dx, dz};
                }
                s -= n;
            }
            throw new IllegalStateException();
        }
        private int sample(int s) {
            if (s <= 0) return ga;
            if (s >= total()) return gb;
            int[] q = at(s);
            return Math.max(64, Math.min(110, height(q[0], q[1]) - 1));
        }
        int y(int s) {
            int a = s / 48 * 48, b = Math.min(total(), a + 48);
            return b == a ? gb : sample(a) + Math.round((sample(b) - sample(a)) * (s - a) / (float) (b - a));
        }
        /** {расстояние от оси, путь вдоль, отрезок} или null. */
        int[] locate(int x, int z) {
            int[] best = null;
            int before = 0;
            for (int i = 0; i < 3; i++) {
                int n = length(i);
                int dx = Integer.signum(pt[i + 1][0] - pt[i][0]), dz = Integer.signum(pt[i + 1][1] - pt[i][1]);
                if (n > 0) {
                    int s = (x - pt[i][0]) * dx + (z - pt[i][1]) * dz;
                    int d = dx != 0 ? z - pt[i][1] : x - pt[i][0];
                    int lo = i == 0 ? 0 : -7, hi = i == 2 ? n : n + 7;
                    if (s >= lo && s <= hi && Math.abs(d) <= 7 && (best == null || Math.abs(d) < Math.abs(best[0])))
                        best = new int[]{d, Math.max(0, Math.min(total(), before + s)), i};
                }
                before += n;
            }
            return best;
        }
        void objects(Painter p) {
            for (int s = 200; s < total() - 40; s += 310) {
                int[] q = at(s);
                if (q[2] == 0 || !p.touches(q[0] - 12, q[1] - 12, q[0] + 12, q[1] + 12)) continue;
                int x = q[0], z = q[1], y = y(s) + 1;
                // автобусная остановка
                p.box(x - 3, y - 1, z + 7, x + 3, y - 1, z + 10, "smooth_stone");
                p.box(x - 3, y, z + 10, x + 3, y + 2, z + 10, "light_blue_terracotta");
                p.box(x - 3, y, z + 9, x - 3, y + 2, z + 9, "iron_bars[south=true]");
                p.box(x + 3, y, z + 9, x + 3, y + 2, z + 9, "iron_bars[south=true]");
                p.box(x - 3, y + 3, z + 8, x + 3, y + 3, z + 10, "stone_slab");
                Deco.bench(p, x - 1, y, z + 9, "south");
                p.sign(x + 2, y + 1, z + 9, "north", true, "black", "", "ОСТАНОВКА", "", "");
                if (Deco.hash(x, 5, z) % 2 == 0) Deco.car(p, x + 16, y, z + 5, Deco.hash(x, 6, z) % 3, old);
            }
        }
    }

    private boolean highwayColumn(Painter p, Route[] routes, int x, int z) {
        for (Route r : routes) {
            int[] f = r.locate(x, z);
            if (f == null) continue;
            int d = Math.abs(f[0]), s = f[1], y = r.y(s), nat = height(x, z), h = Deco.hash(x, 3, z) % 100;
            for (int i = y + 1; i <= Math.max(y + 7, nat + 8); i++) p.set(x, i, z, "air");
            boolean bridge = y - nat > 4;
            if (bridge) {
                p.set(x, y - 1, z, "stone_bricks");
                if (s % 16 < 2 && d < 3) p.box(x, Math.max(5, nat - 12), z, x, y - 2, z, "stone_bricks");
            } else for (int i = Math.max(5, Math.min(nat - 3, y - 3)); i < y; i++) p.set(x, i, z, "dirt");
            String top = d <= 4 ? "gray_concrete" : "gravel";
            if (d == 4 || (d == 0 && s % 8 < 4)) top = "white_concrete";
            if (r.old && d <= 4 && h < 15) top = h < 7 ? "gravel" : "cobblestone";
            p.set(x, y, z, top);
            if (d == 7) {
                if (s % 40 == 0) {
                    p.box(x, y + 1, z, x, y + 5, z, "andesite_wall");
                    if (!r.old) p.set(x, y + 6, z, "lantern");
                } else if (bridge) p.set(x, y + 1, z, "andesite_wall");
                else if (s % 100 == 50 && f[0] > 0) {
                    p.set(x, y + 1, z, "quartz_block");
                    p.sign(x, y + 2, z, "north", false, "black", "", "КМ " + s / 100, "", "");
                } else if (s % 240 == 120 && f[0] > 0) {
                    p.box(x, y + 1, z, x, y + 2, z, "iron_bars");
                    p.sign(x, y + 3, z, "west", false, "red", "", (s / 240 % 2 == 0 ? "⛔ 60" : "⚠ РЕМОНТ"), "", "");
                } else if (s % 4 == 0 && !r.old) p.set(x, y + 1, z, "diorite_wall");
            }
            return true;
        }
        return false;
    }
}
