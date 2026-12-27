package ru.ruscity.gen;

/** Куда генератор «рисует»: мир Minecraft или картинка предпросмотра. */
public interface Out {
    void set(int x, int y, int z, String state);
    void sign(int x, int y, int z, String facing, boolean wall, String color, String... lines);
    void spawn(String type, int x, int y, int z, int variant, long city);
}
