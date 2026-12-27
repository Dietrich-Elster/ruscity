package ru.ruscity;

import net.minecraft.item.Food;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.UseAction;
import net.minecraft.potion.Effect;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, RusCity.ID);

    public static final RegistryObject<Item> RUB1 = plain("rub1"), RUB10 = plain("rub10"), RUB100 = plain("rub100");

    public static final RegistryObject<Item> BORODINSKY = food("borodinsky", new Food.Builder().nutrition(5).saturationMod(0.6F));
    public static final RegistryObject<Item> DOSHIRAK = food("doshirak", new Food.Builder().nutrition(7).saturationMod(0.5F));
    public static final RegistryObject<Item> PELMENI = food("pelmeni", new Food.Builder().nutrition(10).saturationMod(0.7F).meat());
    public static final RegistryObject<Item> TUSHENKA = food("tushenka", new Food.Builder().nutrition(9).saturationMod(0.8F).meat());
    public static final RegistryObject<Item> KOLBASA = food("kolbasa", new Food.Builder().nutrition(12).saturationMod(0.8F).meat());
    public static final RegistryObject<Item> SGUSHCHENKA = food("sgushchenka", new Food.Builder().nutrition(4).saturationMod(0.3F).alwaysEat()
            .effect(() -> effect(Effects.MOVEMENT_SPEED, 30, 0), 1F));
    public static final RegistryObject<Item> CHIPS = food("chips", new Food.Builder().nutrition(4).saturationMod(0.2F).fast());
    public static final RegistryObject<Item> PLOMBIR = food("plombir", new Food.Builder().nutrition(3).saturationMod(0.3F).alwaysEat()
            .effect(() -> effect(Effects.FIRE_RESISTANCE, 15, 0), 1F));

    public static final RegistryObject<Item> KVASS = drink("kvass", new Food.Builder().nutrition(3).saturationMod(0.4F).alwaysEat()
            .effect(() -> effect(Effects.MOVEMENT_SPEED, 45, 0), 1F));
    public static final RegistryObject<Item> BEER = drink("beer_abakan", new Food.Builder().nutrition(3).saturationMod(0.3F).alwaysEat()
            .effect(() -> effect(Effects.REGENERATION, 10, 0), 1F)
            .effect(() -> effect(Effects.DAMAGE_RESISTANCE, 40, 0), 1F)
            .effect(() -> effect(Effects.CONFUSION, 12, 0), 0.5F));
    public static final RegistryObject<Item> VODKA = drink("vodka", new Food.Builder().nutrition(1).saturationMod(0.1F).alwaysEat()
            .effect(() -> effect(Effects.DAMAGE_BOOST, 45, 1), 1F)
            .effect(() -> effect(Effects.DAMAGE_RESISTANCE, 45, 0), 1F)
            .effect(() -> effect(Effects.CONFUSION, 20, 0), 1F)
            .effect(() -> effect(Effects.MOVEMENT_SLOWDOWN, 45, 0), 1F));

    private static EffectInstance effect(Effect e, int seconds, int level) { return new EffectInstance(e, seconds * 20, level); }

    private static Item.Properties props() { return new Item.Properties().tab(RusCity.TAB); }

    private static RegistryObject<Item> plain(String name) { return ITEMS.register(name, () -> new Item(props())); }

    private static RegistryObject<Item> food(String name, Food.Builder food) {
        return ITEMS.register(name, () -> new Item(props().food(food.build())));
    }

    private static RegistryObject<Item> drink(String name, Food.Builder food) {
        return ITEMS.register(name, () -> new Item(props().food(food.build())) {
            @Override
            public UseAction getUseAnimation(ItemStack stack) { return UseAction.DRINK; }
        });
    }
}
