package ru.ruscity;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.Arrays;
import java.util.List;

public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue ABANDONED;
    public static final ForgeConfigSpec.IntValue DAILY_LIMIT, BAN_DAYS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> LOOT_MODS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        ABANDONED = b.comment("Доля заброшенных городов (не меняйте в уже созданном мире)").defineInRange("abandonedChance", 0.3, 0, 1);
        DAILY_LIMIT = b.comment("Сколько рублей приёмка платит игроку за игровой день").defineInRange("dailyScrapLimit", 3000, 1, 1000000);
        BAN_DAYS = b.comment("На сколько игровых дней торговцы отказывают обидчику, 0 = навсегда").defineInRange("banDays", 0, 0, 10000);
        LOOT_MODS = b.comment("Моды, чьи предметы изредка попадаются в сундуках").defineList("lootMods",
                Arrays.asList("tac", "tacz", "superbwarfare"), o -> o instanceof String);
        SPEC = b.build();
    }
}
