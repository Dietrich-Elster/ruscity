package ru.ruscity.entity;

import net.minecraft.entity.AgeableEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.merchant.villager.AbstractVillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.MerchantOffer;
import net.minecraft.item.MerchantOffers;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import ru.ruscity.CityData;
import ru.ruscity.ModItems;

/** Бабушка из ларька. */
public class TraderEntity extends AbstractVillagerEntity implements CityNpc {
    private long city;

    public TraderEntity(EntityType<? extends TraderEntity> type, World world) {
        super(type, world);
        setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new SwimGoal(this));
        goalSelector.addGoal(1, new LookAtGoal(this, PlayerEntity.class, 8F));
    }

    @Override
    public ActionResultType mobInteract(PlayerEntity player, Hand hand) {
        if (!isAlive() || isTrading()) return ActionResultType.PASS;
        if (!level.isClientSide) {
            if (CityData.get((ServerWorld) level).isBanned(player.getUUID(), city, level.getGameTime())) {
                player.displayClientMessage(new StringTextComponent("Бабушка: «Иди отсюда, хулиган! Тебе не продам!»"), false);
            } else if (!getOffers().isEmpty()) {
                setTradingPlayer(player);
                openTradingScreen(player, getDisplayName(), 1);
            }
        }
        return ActionResultType.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void updateTrades() {
        MerchantOffers list = getOffers();
        sell(list, ModItems.BORODINSKY.get(), 15);
        sell(list, ModItems.DOSHIRAK.get(), 25);
        sell(list, ModItems.PLOMBIR.get(), 30);
        sell(list, ModItems.KVASS.get(), 35);
        sell(list, ModItems.CHIPS.get(), 40);
        sell(list, ModItems.SGUSHCHENKA.get(), 60);
        sell(list, ModItems.BEER.get(), 70);
        sell(list, ModItems.PELMENI.get(), 80);
        sell(list, ModItems.TUSHENKA.get(), 90);
        sell(list, ModItems.KOLBASA.get(), 120);
        sell(list, ModItems.VODKA.get(), 200);
        exchange(list, ModItems.RUB1.get(), 10, ModItems.RUB10.get(), 1);
        exchange(list, ModItems.RUB10.get(), 1, ModItems.RUB1.get(), 10);
        exchange(list, ModItems.RUB10.get(), 10, ModItems.RUB100.get(), 1);
        exchange(list, ModItems.RUB100.get(), 1, ModItems.RUB10.get(), 10);
    }

    private static void sell(MerchantOffers list, Item item, int price) {
        ItemStack tens = new ItemStack(ModItems.RUB10.get(), price / 10);
        ItemStack ones = new ItemStack(ModItems.RUB1.get(), price % 10);
        if (price < 10) { tens = ones; ones = ItemStack.EMPTY; }
        list.add(new MerchantOffer(tens, price % 10 == 0 ? ItemStack.EMPTY : ones, new ItemStack(item), 100000, 0, 0F));
    }

    private static void exchange(MerchantOffers list, Item from, int n, Item to, int m) {
        list.add(new MerchantOffer(new ItemStack(from, n), new ItemStack(to, m), 100000, 0, 0F));
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) { }

    @Override
    public boolean showProgressBar() { return false; }

    @Override
    public AgeableEntity getBreedOffspring(ServerWorld world, AgeableEntity mate) { return null; }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public void settle(BlockPos pos, long key) { city = key; }

    @Override
    public long cityKey() { return city; }

    @Override
    public void addAdditionalSaveData(CompoundNBT tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("City", city);
    }

    @Override
    public void readAdditionalSaveData(CompoundNBT tag) {
        super.readAdditionalSaveData(tag);
        city = tag.getLong("City");
    }
}
