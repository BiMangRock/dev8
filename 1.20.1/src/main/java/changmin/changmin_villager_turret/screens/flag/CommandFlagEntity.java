package changmin.changmin_villager_turret.screens.flag;

import changmin.changmin_villager_turret.api.Rallyable;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 땅에 꽂은 지휘 깃발. 주인의 이동 모드 터렛을 이 자리로 모읍니다. */
public class CommandFlagEntity extends ClipEntity {

    private static final int REPEAT_ORDER = 40;
    private static final Set<String> LOOPS = Set.of("planted", "point");

    @Nullable
    private UUID owner;
    private int attackTicks;

    public CommandFlagEntity(EntityType<? extends CommandFlagEntity> type, Level level) {
        super(type, level);
    }

    @Override protected String firstClip() { return "plant"; }
    @Override protected Set<String> loops() { return LOOPS; }

    public void setOwner(UUID owner) { this.owner = owner; }

    @Nullable
    public UUID getOwner() { return this.owner; }

    /** 모으기 명령. 따르는 터렛 수를 돌려줍니다. */
    public int rally() {
        int following = 0;
        for (Rallyable turret : this.turrets()) {
            if (turret.rallyTo(this.blockPosition())) following++;
        }
        return following;
    }

    private List<Rallyable> turrets() {
        if (this.owner == null) return List.of();
        return FocusOrders.turretsOf(this.owner, this, ScreensConfig.FLAG_RANGE.get()).stream()
                .filter(Rallyable.class::isInstance).map(Rallyable.class::cast).toList();
    }

    /** 집중 공격을 명령하면 깃발이 잠시 붉어집니다. */
    public void showAttack(int ticks) {
        if (this.attackTicks == 0) this.play("to_attack");
        this.attackTicks = ticks;
    }

    public void recall() {
        if (this.clip().equals("pull")) return;
        this.turrets().forEach(Rallyable::stopRally);
        this.play("pull");
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;
        if (this.owner == null) {
            this.discard();
            return;
        }
        switch (this.clip()) {
            case "plant" -> { if (this.clipTicks() >= 32) this.play("planted"); }
            case "to_attack" -> { if (this.clipTicks() >= 16) this.play("point"); }
            case "to_rally" -> { if (this.clipTicks() >= 16) this.play("planted"); }
            case "pull" -> { if (this.clipTicks() >= 32) this.discard(); }
            default -> {}
        }
        if (this.clip().equals("pull")) return;
        if (this.attackTicks > 0 && --this.attackTicks == 0) this.play("to_rally");
        if (this.tickCount % REPEAT_ORDER == 0) this.rally(); // 뒤늦게 이동 모드로 바꾼 터렛도 따라오도록
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) this.owner = tag.getUUID("Owner");
        this.play("planted");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.owner != null) tag.putUUID("Owner", this.owner);
    }
}
