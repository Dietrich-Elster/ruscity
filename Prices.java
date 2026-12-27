package ru.ruscity;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** Цены в рублях. Каждая не выше стоимости железа, ушедшего на крафт (слиток = 10 ₽). */
public final class Prices {
    private static final Map<String, Integer> P = new HashMap<>();

    private static void add(int price, String... names) {
        for (String n : names) P.put("minecraft:" + n, price);
    }

    static {
        add(1, "iron_nugget");
        add(3, "iron_bars", "rail");
        add(4, "tripwire_hook");
        add(7, "lantern");
        add(8, "iron_ore");
        add(9, "iron_shovel", "flint_and_steel", "shield", "piston", "stonecutter", "activator_rail", "detector_rail", "crossbow");
        add(10, "iron_ingot", "chain");
        add(18, "iron_sword", "iron_hoe", "iron_door", "shears", "heavy_weighted_pressure_plate", "smithing_table");
        add(27, "iron_pickaxe", "iron_axe", "bucket");
        add(36, "iron_boots", "iron_trapdoor", "compass");
        add(45, "iron_helmet", "hopper", "minecart", "blast_furnace");
        add(50, "iron_horse_armor", "chainmail_helmet", "chainmail_chestplate", "chainmail_leggings", "chainmail_boots");
        add(63, "iron_leggings", "cauldron");
        add(72, "iron_chestplate");
        add(90, "iron_block");
        add(120, "damaged_anvil");
        add(200, "chipped_anvil");
        add(279, "anvil");
    }

    public static int of(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Item item = stack.getItem();
        Integer price = P.get(String.valueOf(item.getRegistryName()));
        if (price == null) {                    // железо из других модов по тегам Forge
            for (ResourceLocation tag : item.getTags()) {
                String t = tag.toString();
                if (t.equals("forge:ingots/iron") || t.equals("forge:ingots/steel")) price = 10;
                else if (t.equals("forge:nuggets/iron")) price = 1;
                else if (t.equals("forge:storage_blocks/iron")) price = 90;
            }
        }
        if (price == null) return 0;
        if (stack.isDamageableItem())
            price = Math.max(1, price * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage());
        return price;
    }
}
