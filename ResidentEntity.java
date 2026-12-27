package ru.ruscity.entity;

import net.minecraft.entity.CreatureEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.monster.CreeperEntity;
import net.minecraft.entity.monster.MonsterEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.GroundPathNavigator;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import ru.ruscity.ModItems;

import java.util.EnumSet;

public class ResidentEntity extends CreatureEntity implements CityNpc {
    private static final DataParameter<Integer> VARIANT = EntityDataManager.defineId(ResidentEntity.class, DataSerializers.INT);
    private BlockPos home = BlockPos.ZERO;
    private long city;

    public ResidentEntity(EntityType<? extends ResidentEntity> type, World world) {
        super(type, world);
        ((GroundPathNavigator) getNavigation()).setCanOpenDoors(true);
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(VARIANT, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new SwimGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 0.8, true));
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        goalSelector.addGoal(3, new SleepAtHomeGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomWalkingGoal(this, 0.55));
        goalSelector.addGoal(6, new LookAtGoal(this, PlayerEntity.class, 8F));
        goalSelector.addGoal(7, new LookRandomlyGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, MonsterEntity.class, 10, true, false,
                e -> !(e instanceof CreeperEntity)));
    }

    /** Ночью идём домой и стоим там до утра. */
    private class SleepAtHomeGoal extends Goal {
        private int away;

        SleepAtHomeGoal() { setFlags(EnumSet.of(Goal.Flag.MOVE)); }

        @Override
        public boolean canUse() { return !level.isDay() && getTarget() == null; }

        @Override
        public void tick() {
            if (blockPosition().distSqr(home) <= 4) {
                getNavigation().stop();
                away = 0;
                return;
            }
            if (tickCount % 20 == 0) getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.65);
            // если путь домой не находится дольше минуты — переносим, когда никто не видит
            if (++away > 1200 && level.getNearestPlayer(ResidentEntity.this, 24) == null) {
                teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
                away = 0;
            }
        }
    }

    @Override
    public void settle(BlockPos pos, long key) {
        home = pos;
        city = key;
        restrictTo(pos, 48);
    }

    @Override
    public long cityKey() { return city; }

    public int getVariant() { return entityData.get(VARIANT); }

    public void setVariant(int v) { entityData.set(VARIANT, v); }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hitByPlayer) {
        super.dropCustomDeathLoot(source, looting, hitByPlayer);
        if (!(source.getEntity() instanceof PlayerEntity)) return;
        spawnAtLocation(new ItemStack(ModItems.RUB10.get(), 1 + random.nextInt(6)));
        spawnAtLocation(new ItemStack(ModItems.RUB1.get(), 1 + random.nextInt(9)));
    }

    @Override
    public void addAdditionalSaveData(CompoundNBT tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("Home", home.asLong());
        tag.putLong("City", city);
        tag.putInt("Variant", getVariant());
    }

    @Override
    public void readAdditionalSaveData(CompoundNBT tag) {
        super.readAdditionalSaveData(tag);
        settle(BlockPos.of(tag.getLong("Home")), tag.getLong("City"));
        setVariant(tag.getInt("Variant"));
    }
}
