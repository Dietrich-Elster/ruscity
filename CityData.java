package ru.ruscity;

import net.minecraft.nbt.CompoundNBT;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.world.storage.WorldSavedData;

import java.util.UUID;

/** Кто кого обидел и сколько сегодня сдал металла. */
public class CityData extends WorldSavedData {
    private static final String NAME = "ruscity";
    private CompoundNBT data = new CompoundNBT();

    public CityData() { super(NAME); }

    public static CityData get(ServerWorld world) {
        return world.getServer().overworld().getDataStorage().computeIfAbsent(CityData::new, NAME);
    }

    public void ban(UUID player, long city, long time) {
        data.putLong("ban_" + player + "_" + city, time);
        setDirty();
    }

    public boolean isBanned(UUID player, long city, long time) {
        String key = "ban_" + player + "_" + city;
        if (!data.contains(key)) return false;
        int days = Config.BAN_DAYS.get();
        return days == 0 || time - data.getLong(key) < days * 24000L;
    }

    public int earned(UUID player, long day) {
        return data.getLong("day_" + player) == day ? data.getInt("sum_" + player) : 0;
    }

    public void addEarned(UUID player, long day, int sum) {
        int total = earned(player, day) + sum;
        data.putLong("day_" + player, day);
        data.putInt("sum_" + player, total);
        setDirty();
    }

    @Override
    public void load(CompoundNBT tag) { data = tag.getCompound("Data"); }

    @Override
    public CompoundNBT save(CompoundNBT tag) {
        tag.put("Data", data);
        return tag;
    }
}
