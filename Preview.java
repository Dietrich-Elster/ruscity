import ru.ruscity.gen.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** Карта города без Minecraft: вид сверху и изометрия. */
public class Preview {
    static final Map<String, Integer> COUNT = new HashMap<>();
    public static void main(String[] args) throws Exception {
        for (double abandoned : new double[]{0, 1}) {
            CityGen gen = new CityGen(1234, (x, z) -> 68, House.loadAll(), abandoned);
            int reg = abandoned > 0 ? 1 : 0;
            City c = gen.city(reg, reg);
            Map<Long, String> map = new HashMap<>();
            Set<String> states = new TreeSet<>();
            Map<String, Integer> spawns = new TreeMap<>();
            Out out = new Out() {
                public void set(int x, int y, int z, String s) {
                    states.add(s);
                    long k = ((long) (x - c.x0 + 100) << 32) | ((long) (z - c.z0 + 100) << 12) | y;
                    if (s.equals("minecraft:air")) map.remove(k); else map.put(k, s);
                }
                public void sign(int x, int y, int z, String f, boolean w, String col, String... l) { set(x, y, z, "sign"); }
                public void spawn(String t, int x, int y, int z, int v, long city) { spawns.merge(t, 1, Integer::sum); }
            };
            long start = System.currentTimeMillis();
            int n = 0;
            for (int cx = (c.x0 - 32) >> 4; cx <= (c.x0 + CityGen.W + 32) >> 4; cx++)
                for (int cz = (c.z0 - 32) >> 4; cz <= (c.z0 + CityGen.D + 32) >> 4; cz++, n++) gen.generate(cx, cz, out);
            System.out.println(c.name + " chunks=" + n + " ms/chunk=" + (System.currentTimeMillis() - start) / (double) n + " spawns=" + spawns);
            draw(map, abandoned > 0 ? "preview_abandoned" : "preview_city");
            try (java.io.PrintWriter w = new java.io.PrintWriter("states" + reg + ".txt")) { states.forEach(w::println); }
        }
    }
    static Color color(String s) {
        String n = s.replace("minecraft:", "").split("\\[")[0];
        if (n.equals("water")) return new Color(50, 100, 210);
        if (n.contains("leaves")) return new Color(50, 120, 40);
        if (n.startsWith("grass") || n.equals("tall_grass") || n.equals("vine")) return new Color(105, 160, 70);
        if (n.equals("gray_concrete")) return new Color(65, 68, 72);
        if (n.equals("white_concrete")) return new Color(225, 228, 230);
        if (n.contains("yellow")) return new Color(225, 180, 30);
        if (n.contains("red")) return new Color(170, 50, 45);
        if (n.contains("blue")) return new Color(60, 110, 190);
        if (n.contains("sand")) return new Color(220, 205, 150);
        if (n.contains("dirt") || n.contains("brown") || n.contains("orange")) return new Color(130, 90, 60);
        if (n.contains("green")) return new Color(70, 100, 60);
        if (n.contains("spruce") || n.contains("oak")) return new Color(150, 115, 70);
        if (n.contains("glass")) return new Color(160, 210, 235);
        if (n.contains("quartz") || n.contains("diorite")) return new Color(205, 205, 205);
        if (n.contains("blackstone") || n.contains("coal")) return new Color(40, 35, 40);
        if (n.contains("glowstone") || n.contains("lantern")) return new Color(255, 220, 120);
        return new Color(140, 142, 140);
    }
    static void draw(Map<Long, String> map, String name) throws Exception {
        BufferedImage top = new BufferedImage(520, 620, BufferedImage.TYPE_INT_RGB), iso = new BufferedImage(1500, 900, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = iso.createGraphics();
        g.setColor(new Color(170, 200, 230)); g.fillRect(0, 0, 1500, 900);
        java.util.List<long[]> v = new ArrayList<>();
        Map<Long, Integer> h = new HashMap<>();
        for (long k : map.keySet()) {
            int x = (int) (k >> 32), z = (int) ((k >> 12) & 0xfffff), y = (int) (k & 4095);
            v.add(new long[]{x, y, z, k});
            h.merge((long) x << 32 | z, y, Math::max);
        }
        for (Map.Entry<Long, Integer> e : h.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey(), y = e.getValue();
            if (x < 20 || z < 20 || x >= 540 || z >= 640) continue;
            Color col = color(map.get(((long) x << 32) | ((long) z << 12) | y));
            float shade = Math.min(1.25f, .85f + (y - 64) * .008f);
            top.setRGB(x - 20, z - 20, new Color(Math.min(255, (int) (col.getRed() * shade)), Math.min(255, (int) (col.getGreen() * shade)), Math.min(255, (int) (col.getBlue() * shade))).getRGB());
        }
        v.sort(Comparator.<long[]>comparingLong(a -> a[0] + a[2]).thenComparingLong(a -> a[1]));
        for (long[] a : v) {
            int x = (int) a[0] - 100, z = (int) a[2] - 100, y = (int) a[1] - 67;
            if (y < -3) continue;
            int px = 800 + (int) ((x - z) * 1.9), py = 130 + (int) ((x + z) * .95 - y * 2.1);
            Color col = color(map.get(a[3]));
            g.setColor(col); g.fillRect(px, py, 4, 2);
            g.setColor(col.darker()); g.fillRect(px, py + 2, 4, 2);
        }
        ImageIO.write(top, "png", new File(name + "_top.png"));
        ImageIO.write(iso, "png", new File(name + "_iso.png"));
    }
}
