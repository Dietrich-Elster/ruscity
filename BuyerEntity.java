package ru.ruscity.entity;

import net.minecraft.entity.CreatureEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.items.ItemHandlerHelper;
import ru.ruscity.CityData;
import ru.ruscity.Config;
import ru.ruscity.ModItems;
import ru.ruscity.Prices;

/** Металлоприёмщик: правый клик с железом в руке сдаёт всю стопку. */
public class BuyerEntity extends CreatureEntity implements CityNpc {
    private long city;

    public BuyerEntity(EntityType<? extends BuyerEntity> type, World world) {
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
        if (hand != Hand.MAIN_HAND) return ActionResultType.PASS;
        if (!level.isClientSide) deal(player, player.getItemInHand(hand));
        return ActionResultType.sidedSuccess(level.isClientSide);
    }

    private void deal(PlayerEntity player, ItemStack stack) {
        CityData data = CityData.get((ServerWorld) level);
        if (data.isBanned(player.getUUID(), city, level.getGameTime())) {
            say(player, "Вали отсюда, пока цел. Ничего не приму.");
            return;
        }
        int each = Prices.of(stack);
        if (each <= 0) {
            say(player, "Принимаю железо. Бери в руку и подходи: слиток 10 ₽, блок 90 ₽, наковальня 279 ₽.");
            return;
        }
        long day = level.getGameTime() / 24000;
        int left = Config.DAILY_LIMIT.get() - data.earned(player.getUUID(), day);
        int count = Math.min(stack.getCount(), left / each);
        if (count <= 0) {
            say(player, "Касса на сегодня пустая, приходи завтра.");
            return;
        }
        int total = count * each;
        stack.shrink(count);
        data.addEarned(player.getUUID(), day, total);
        pay(player, ModItems.RUB100.get(), total / 100);
        pay(player, ModItems.RUB10.get(), total / 10 % 10);
        pay(player, ModItems.RUB1.get(), total % 10);
        say(player, "Принял, с меня " + total + " ₽.");
    }

    private static void pay(PlayerEntity player, net.minecraft.item.Item note, int count) {
        while (count > 0) {
            int part = Math.min(64, count);
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(note, part));
            count -= part;
        }
    }

    private static void say(PlayerEntity player, String text) {
        player.displayClientMessage(new StringTextComponent("Приёмщик: «" + text + "»"), false);
    }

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
