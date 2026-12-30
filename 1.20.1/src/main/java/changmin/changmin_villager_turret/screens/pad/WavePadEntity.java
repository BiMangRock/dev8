package changmin.changmin_villager_turret.screens.pad;

import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import changmin.changmin_villager_turret.screens.ScreensModule;
import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import changmin.changmin_villager_turret.screens.wave.HudSync;
import changmin.changmin_villager_turret.screens.wave.WaveDirector;
import net.minecraft.ChatFormatting;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** 웨이브 시작 발판. 쉬는 시간에 정해진 시간 동안 서 있으면 다음 웨이브를 바로 시작합니다. 방금 웨이브를 못 막았으면 RE 표지판이 뜨고, 같은 단계를 다시 합니다. */
public class WavePadEntity extends ClipEntity {

    private static final EntityDataAccessor<Boolean> RETRY = SynchedEntityData.defineId(WavePadEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int PRESS_TICKS = 10;
    private static final float CHARGE_SECONDS = 5.0F;
    private static final float BACK_SPEED = 4.0F;
    private static final Set<String> LOOPS = Set.of("idle", "locked");
    /** 한 번짜리 동작이 끝나는 때와 그다음 동작 */
    private static final Map<String, Next> NEXT = Map.of(
            "back", new Next(25, "release"), "release", new Next(10, "idle"), "lock", new Next(24, "locked"),
            "deny", new Next(10, "locked"), "unlock", new Next(24, "idle"));

    private record Next(int ticks, String clip) {}

    /** 발판에 서 있는 플레이어와 서 있던 시간 (현황판에 보입니다) */
    private static final Map<Player, WavePadEntity> STANDING = new WeakHashMap<>();

    private int stood = -1;
    private int backTicks;

    public WavePadEntity(EntityType<? extends WavePadEntity> type, Level level) {
        super(type, level);
    }

    @Override protected String firstClip() { return "idle"; }
    @Override protected Set<String> loops() { return LOOPS; }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(RETRY, false);
    }

    /** 밟으면 못 막은 단계를 다시 하는지. RE 표지판이 뜹니다. */
    public boolean isRetry() {
        return this.entityData.get(RETRY);
    }

    public static int requiredTicks() {
        return (int) Math.round(ScreensConfig.PAD_SECONDS.get() * 20.0D);
    }

    /** 플레이어가 발판에 서 있던 시간. 서 있지 않으면 -1 */
    public static int standingTicks(Player player) {
        WavePadEntity pad = STANDING.get(player);
        return pad == null || pad.isRemoved() ? -1 : pad.stood;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;
        List<ServerPlayer> players = this.playersOnTop();
        AbstractResourceVillagerEntity villager = HudSync.nearestVillager(this, ScreensConfig.PAD_RANGE.get());
        boolean fighting = villager != null && villager.isCombatPhase();
        this.entityData.set(RETRY, villager != null && !fighting && WaveDirector.isRetry(villager));
        String clip = this.clip();

        switch (clip) {
            case "press", "charge" -> {
                if (players.isEmpty() || villager == null || fighting) this.stepOff(clip);
                else this.charge(players, villager);
            }
            case "fire" -> {
                if (players.isEmpty() && this.clipTicks() >= 56) this.play("lock");
            }
            case "locked" -> {
                if (!fighting) this.play("unlock");
                else if (!players.isEmpty() && this.stood < 0) this.deny(players);
                this.stood = players.isEmpty() ? -1 : 0;
            }
            default -> {
                Next next = NEXT.get(clip);
                if (next != null && this.clipTicks() >= (clip.equals("back") ? this.backTicks : next.ticks)) this.play(next.clip);
                else if (clip.equals("idle")) this.idle(players, villager, fighting);
            }
        }
    }

    private void idle(List<ServerPlayer> players, AbstractResourceVillagerEntity villager, boolean fighting) {
        if (fighting) {
            this.play("lock");
        } else if (!players.isEmpty()) {
            if (villager != null) {
                this.stood = 0;
                this.play("press");
                players.forEach(player -> STANDING.put(player, this));
                players.forEach(HudSync::update);
            } else if (this.tickCount % 40 == 0) {
                tell(players, "no_villager", ChatFormatting.YELLOW);
            }
        }
    }

    private void charge(List<ServerPlayer> players, AbstractResourceVillagerEntity villager) {
        this.stood++;
        STANDING.values().removeIf(pad -> pad == this);
        players.forEach(player -> STANDING.put(player, this));
        int required = requiredTicks();
        if (this.stood == Math.min(PRESS_TICKS, required - 1)) {
            // 밟는 동작 0.5초를 뺀 나머지 시간에 기둥 다섯 개가 모두 올라오도록 빠르기를 맞춥니다.
            this.play("charge", 0.0F, CHARGE_SECONDS * 20.0F / (required - this.stood));
        }
        if (this.stood < required) return;
        this.clearStanding();
        boolean retry = WaveDirector.isRetry(villager);
        if (WaveDirector.startEarly(villager)) {
            this.play("fire");
            tell(players, retry ? "retried" : "started", ChatFormatting.GOLD);
        } else {
            this.play("lock");
        }
        players.forEach(HudSync::update);
    }

    /** 내려오면 처음부터 다시 셉니다. */
    private void stepOff(String clip) {
        float raised = Math.max(0.0F, Math.min(1.0F, (this.stood - PRESS_TICKS) / (float) Math.max(1, requiredTicks() - PRESS_TICKS)));
        List<Player> left = STANDING.entrySet().stream().filter(entry -> entry.getValue() == this).map(Map.Entry::getKey).toList();
        this.clearStanding();
        if (clip.equals("press")) {
            this.play("release");
        } else {
            this.backTicks = Math.max(1, Math.round(raised * CHARGE_SECONDS / BACK_SPEED * 20.0F));
            this.play("back", (1.0F - raised) * CHARGE_SECONDS / BACK_SPEED, 1.0F);
        }
        left.forEach(player -> HudSync.update((ServerPlayer) player));
    }

    private void clearStanding() {
        this.stood = -1;
        STANDING.values().removeIf(pad -> pad == this);
    }

    private void deny(List<ServerPlayer> players) {
        this.play("deny");
        tell(players, "locked", ChatFormatting.YELLOW);
    }

    private static void tell(List<ServerPlayer> players, String key, ChatFormatting color) {
        for (ServerPlayer player : players) {
            player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.pad." + key).withStyle(color), true);
        }
    }

    private List<ServerPlayer> playersOnTop() {
        AABB box = this.getBoundingBox();
        AABB above = new AABB(box.minX, box.minY, box.minZ, box.maxX, box.maxY + 0.6D, box.maxZ);
        return this.level().getEntitiesOfClass(ServerPlayer.class, above,
                player -> player.isAlive() && !player.isSpectator() && box.inflate(0.0D, 1.0D, 0.0D).contains(player.position()));
    }

    // ── 놓고 치우기 ──

    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean isPickable() { return !this.isRemoved(); }
    @Override public ItemStack getPickResult() { return new ItemStack(ScreensModule.WAVE_START_PAD.get()); }

    /** 플레이어가 때리면 아이템으로 돌아옵니다. 몬스터나 화살에는 부서지지 않습니다. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved() || !(source.getDirectEntity() instanceof Player player)) return false;
        this.clearStanding();
        this.playSound(SoundEvents.STONE_BREAK, 1.0F, 0.8F);
        if (!player.getAbilities().instabuild) this.spawnAtLocation(ScreensModule.WAVE_START_PAD.get());
        this.discard();
        return true;
    }
}
