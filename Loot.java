package ru.ruscity;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.tileentity.ChestTileEntity;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class Loot {
    private static List<Item> modItems;

    private static synchronized List<Item> modItems() {
        if (modItems == null) {
            modItems = new ArrayList<>();
            for (Item item : ForgeRegistries.ITEMS.getValues()) {
                if (item.getRegistryName() != null && Config.LOOT_MODS.get().contains(item.getRegistryName().getNamespace()))
                    modItems.add(item);
            }
        }
        return modItems;
    }

    public static void fill(ChestTileEntity chest, Random r) {
        for (int i = 2 + r.nextInt(4); i > 0; i--) chest.setItem(r.nextInt(27), roll(r));
        List<Item> extra = modItems();
        if (!extra.isEmpty() && r.nextInt(100) < 15) {
            Item item = extra.get(r.nextInt(extra.size()));
            String path = item.getRegistryName().getPath();
            int count = path.contains("ammo") || path.contains("round") ? 8 + r.nextInt(17) : 1;
            chest.setItem(r.nextInt(27), new ItemStack(item, Math.min(count, item.getMaxStackSize())));
        }
    }

    private static ItemStack roll(Random r) {
        switch (r.nextInt(14)) {
            case 0: return new ItemStack(ModItems.RUB1.get(), 1 + r.nextInt(9));
            case 1: return new ItemStack(ModItems.RUB10.get(), 1 + r.nextInt(3));
            case 2: return new ItemStack(ModItems.DOSHIRAK.get(), 1 + r.nextInt(2));
            case 3: return new ItemStack(ModItems.TUSHENKA.get());
            case 4: return new ItemStack(ModItems.SGUSHCHENKA.get());
            case 5: return new ItemStack(r.nextBoolean() ? ModItems.BEER.get() : ModItems.VODKA.get());
            case 6: return new ItemStack(Items.IRON_NUGGET, 2 + r.nextInt(8));
            case 7: return new ItemStack(r.nextInt(4) == 0 ? Items.IRON_INGOT : Items.STRING, 1 + r.nextInt(3));
            case 8: return new ItemStack(Items.PAPER, 1 + r.nextInt(5));
            case 9: return new ItemStack(Items.BOOK);
            case 10: return new ItemStack(Items.BREAD, 1 + r.nextInt(3));
            case 11: return new ItemStack(Items.COAL, 1 + r.nextInt(5));
            case 12: return new ItemStack(Items.GLASS_BOTTLE, 1 + r.nextInt(3));
            default: return new ItemStack(Items.LEATHER_BOOTS);
        }
    }
}
