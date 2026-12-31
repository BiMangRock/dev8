package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.TurretInteractionHandler;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.screens.wave.WaveDirector;
import changmin.changmin_villager_turret.dare.abyss.AbyssRun;
import changmin.changmin_villager_turret.roulette.Fx;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.UUID;

/** 쓰러진 터렛을 기억해 두었다가 부활의 종이 되살립니다. 차원마다 따로 저장합니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class FallenTurrets extends SavedData {

    private static final int MAX = 32;
    private static final String POS = "Pos";
    private static final String TURRET = "Turret";
    private static final String OWNER = "Owner";
    private static final String LOCKED = "Locked";

    /** 마지막에 쓰러진 것이 맨 앞 */
    private final Deque<CompoundTag> fallen = new ArrayDeque<>();

    private static FallenTurrets get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FallenTurrets::load, FallenTurrets::new, changmin_villager_turret.MODID + "_fallen");
    }

    /** 다이아 심장이 살려 내지 못한 것만 기억합니다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity turret = event.getEntityLiving();
        if (!(turret.level instanceof ServerLevel level) || !TurretOwnership.isOwnable(turret)) return;
        // 되살아난 자원 주민이 끝난 웨이브를 이어 가지 않도록, 웨이브를 먼저 끝내고 기억합니다
        if (turret instanceof AbstractResourceVillagerEntity villager) WaveDirector.fail(villager);
        ItemStack packed = TurretInteractionHandler.packTurret(turret);
        CompoundTag data = packed == null ? null : packed.getTagElement("EntityTag");
        if (data == null) return;
        data.remove("ActiveEffects");
        CompoundTag entry = new CompoundTag();
        entry.put(TURRET, data);
        entry.put(POS, NbtUtils.writeBlockPos(turret.blockPosition()));
        // 인생은 실전이야: 이 심연이 끝날 때까지 종이 듣지 않습니다
        level.getEntitiesOfClass(AbstractResourceVillagerEntity.class, turret.getBoundingBox().inflate(WaveDirector.RANGE), one -> AbyssRun.has(one, Fx.REAL_LIFE))
                .stream().findFirst().ifPresent(one -> entry.putUUID(LOCKED, one.getUUID()));
        UUID owner = TurretOwnership.getOwner(turret);
        if (owner != null) entry.putUUID(OWNER, owner);
        get(level).push(entry);
    }

    private void push(CompoundTag entry) {
        this.fallen.addFirst(entry);
        while (this.fallen.size() > MAX) this.fallen.removeLast();
        this.setDirty();
    }

    /** 이 플레이어의 터렛 가운데 마지막에 쓰러진 것을 꺼냅니다. 없으면 null */
    @Nullable
    static CompoundTag take(ServerLevel level, UUID player) {
        FallenTurrets data = get(level);
        for (Iterator<CompoundTag> it = data.fallen.iterator(); it.hasNext(); ) {
            CompoundTag entry = it.next();
            if (entry.hasUUID(OWNER) && !entry.getUUID(OWNER).equals(player)) continue;
            if (entry.hasUUID(LOCKED) && AbyssRun.isLocked(level, entry.getUUID(LOCKED))) continue;
            it.remove();
            data.setDirty();
            return entry;
        }
        return null;
    }

    /** 마지막에 쓰러진 것을 바로 되살립니다. 없거나 자리가 없으면 null */
    @Nullable
    public static Entity reviveLast(ServerLevel level, @Nullable UUID player, BlockPos spare) {
        CompoundTag entry = take(level, player == null ? Util.NIL_UUID : player);
        if (entry == null) return null;
        Entity turret = raise(level, entry, spare);
        if (turret == null) putBack(level, entry);
        return turret;
    }

    static void putBack(ServerLevel level, CompoundTag entry) {
        get(level).push(entry);
    }

    /** 쓰러진 자리에 체력을 가득 채워 되살립니다. 자리가 막혔으면 종이 있던 자리에 세웁니다. */
    static boolean revive(ServerLevel level, CompoundTag entry, BlockPos bell) {
        return raise(level, entry, bell) != null;
    }

    @Nullable
    private static Entity raise(ServerLevel level, CompoundTag entry, BlockPos bell) {
        BlockPos pos = NbtUtils.readBlockPos(entry.getCompound(POS));
        Entity turret = EntityType.loadEntityRecursive(entry.getCompound(TURRET).copy(), level, entity -> {
            entity.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, entity.getYRot(), 0.0F);
            return entity;
        });
        if (turret == null) return null;
        if (!level.isLoaded(pos) || !level.noCollision(turret)) {
            turret.moveTo(bell.getX() + 0.5D, bell.getY(), bell.getZ() + 0.5D, turret.getYRot(), 0.0F);
        }
        if (turret instanceof LivingEntity living) living.setHealth(living.getMaxHealth());
        return level.addFreshEntity(turret) ? turret : null;
    }

    private static FallenTurrets load(CompoundTag tag) {
        FallenTurrets data = new FallenTurrets();
        ListTag list = tag.getList("Fallen", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) data.fallen.addLast(list.getCompound(i));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        list.addAll(this.fallen);
        tag.put("Fallen", list);
        return tag;
    }
}
