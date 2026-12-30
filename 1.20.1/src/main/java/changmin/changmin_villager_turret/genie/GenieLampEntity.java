package changmin.changmin_villager_turret.genie;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.genie.net.GenieNetwork;
import changmin.changmin_villager_turret.genie.net.OfferWishes;
import changmin.changmin_villager_turret.genie.wish.Wish;
import changmin.changmin_villager_turret.genie.wish.WishGranter;
import changmin.changmin_villager_turret.genie.wish.WishPool;
import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 땅에 놓인 지니 램프. 문지르면 지니가 나와 소원 셋을 보여 주고, 하나를 들어준 뒤 돌아갑니다.
 *
 * 소원은 서버의 이 엔티티가 정하고 기억합니다. 고를 차례(WAIT)에만 고를 수 있고 고르는 순간 차례가 넘어가므로
 * 같은 램프에서 두 번 받을 수 없습니다. 다시 접속하거나 램프를 주웠다 놓아도 나온 소원은 바뀌지 않습니다.
 */
public class GenieLampEntity extends ClipEntity {

    static final String USED = "Used";
    private static final String WISHES = "Wishes";

    /** 도안의 때(틱) */
    private static final int RUB_TICKS = 48;
    private static final int EMERGE_TICKS = 64;
    private static final int OFFER_TICKS = 28;
    private static final int GRANT_SNAP = 19;
    private static final int GRANT_TICKS = 40;
    private static final int PRANK_SNAP = 27;
    private static final int PRANK_TICKS = 64;
    private static final int LEAVE_SUCK = 14;
    private static final int LEAVE_CLOSE = 20;
    private static final int LEAVE_GONE = 39;
    private static final int LEAVE_END = 52;
    private static final int BORED_EVERY = 400;
    private static final int BORED_TICKS = 80;
    /** 주인이 이만큼 자리를 비우면 지니가 돌아갑니다. 소원은 그대로 남습니다. */
    private static final int LONELY_TICKS = 1200;
    private static final double REACH = 16.0D;
    /** 지니의 원점은 램프보다 이만큼 뒤 */
    private static final double GENIE_BACK = 6.0D / 32.0D;
    private static final double SNAP_HEIGHT = 2.2D;
    /** 도안에서 구슬이 떠 있는 자리 (1/16칸, 앞이 -Z) */
    private static final Vec3[] ORB_SPOTS = {new Vec3(12.5D, 32.0D, -5.0D), new Vec3(0.0D, 22.0D, -8.5D), new Vec3(-12.5D, 32.0D, -5.0D)};

    private enum Phase { REST, RUB, EMERGE, OFFER, WAIT, GRANT, LEAVE }

    private Phase phase = Phase.REST;
    private int phaseTicks;
    @Nullable
    private UUID owner;
    private float yaw;
    private int used;
    private List<Wish> wishes = new ArrayList<>();
    /** 들어주는 중인 소원 */
    @Nullable
    private Wish wish;
    private boolean granted;
    private boolean loaded;
    private int lonely;
    @Nullable
    private GenieEntity genie;

    public GenieLampEntity(EntityType<? extends GenieLampEntity> type, Level level) {
        super(type, level);
    }

    @Override protected String firstClip() { return "idle"; }
    @Override protected Set<String> loops() { return Set.of("idle", "shake", "out"); }

    // ── 놓고 줍기 ──

    void place(Player player, float yaw, @Nullable CompoundTag memory) {
        this.owner = player.getUUID();
        this.yaw = yaw;
        this.face(yaw);
        if (memory != null) this.recall(memory);
    }

    void hint(Player player) {
        player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.genie.rub").withStyle(ChatFormatting.GOLD), true);
    }

    /** 아이템으로 돌아가도 잊지 않는 것: 쓴 횟수와 이미 나온 소원 */
    CompoundTag memory() {
        CompoundTag tag = new CompoundTag();
        if (this.used > 0) tag.putInt(USED, this.used);
        if (!this.wishes.isEmpty()) {
            ListTag list = new ListTag();
            for (Wish wish : this.wishes) list.add(StringTag.valueOf(wish.id));
            tag.put(WISHES, list);
        }
        return tag;
    }

    private void recall(CompoundTag tag) {
        this.used = tag.getInt(USED);
        this.wishes = new ArrayList<>();
        ListTag list = tag.getList(WISHES, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            Wish wish = Wish.byId(list.getString(i));
            if (wish != null) this.wishes.add(wish);
        }
    }

    @Override public boolean isPickable() { return !this.isRemoved(); }
    @Override public ItemStack getPickResult() { return new ItemStack(GenieModule.LAMP_ITEM.get()); }

    /** 지니가 나와 있지 않을 때 주인이 때리면 아이템으로 돌아옵니다. 적의 공격에는 부서지지 않습니다. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved() || !(source.getDirectEntity() instanceof Player player)) return false;
        if (this.phase != Phase.REST || !this.isOwner(player) && !player.getAbilities().instabuild) return false;
        this.playSound(SoundEvents.ARMOR_EQUIP_GOLD, 1.0F, 1.0F);
        if (!player.getAbilities().instabuild || !this.isOwner(player)) this.spawnAtLocation(GenieLampItem.of(this));
        this.discard();
        return true;
    }

    private boolean isOwner(Player player) {
        return this.owner == null || this.owner.equals(player.getUUID());
    }

    // ── 문지르고 고르기 ──

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        if (!this.isOwner(player)) {
            player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.genie.not_yours").withStyle(ChatFormatting.YELLOW), true);
        } else if (this.phase == Phase.REST) {
            this.owner = player.getUUID();
            this.enter(Phase.RUB);
        } else if (this.phase == Phase.WAIT) {
            this.offer(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }

    private void offer(ServerPlayer player) {
        GenieNetwork.send(player, new OfferWishes(this.getId(), List.copyOf(this.wishes)));
    }

    /** 플레이어가 카드를 골랐을 때. 고를 차례가 아니거나 주인이 아니면 아무 일도 없습니다. */
    public void pick(ServerPlayer player, int index) {
        if (this.phase != Phase.WAIT || this.owner == null || !this.owner.equals(player.getUUID()) || !player.isAlive()) return;
        if (index < 0 || index >= this.wishes.size() || this.distanceToSqr(player) > REACH * REACH) return;
        this.wish = this.wishes.get(index);
        this.enter(Phase.GRANT);
    }

    // ── 진행 ──

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            if (this.loaded) this.resume();
            this.fall();
            this.phaseTicks++;
            this.advance((ServerLevel) this.level());
        }
    }

    /** 밑의 블록이 사라지면 떨어집니다. */
    private void fall() {
        if (this.phase != Phase.REST) return;
        this.setDeltaMovement(this.onGround() ? Vec3.ZERO : this.getDeltaMovement().add(0.0D, -0.04D, 0.0D));
        this.move(MoverType.SELF, this.getDeltaMovement());
    }

    /** 저장했다가 다시 불러온 램프: 고른 소원은 마저 들어주고, 다 쓴 램프는 사라집니다. */
    private void resume() {
        this.loaded = false;
        this.face(this.yaw);
        if (this.wish != null) this.enter(Phase.GRANT);
        else if (this.used >= GenieConfig.WISHES_PER_LAMP.get()) this.enter(Phase.LEAVE);
    }

    private void enter(Phase next) {
        this.phase = next;
        this.phaseTicks = 0;
        ServerLevel level = (ServerLevel) this.level();
        switch (next) {
            case REST -> this.play("idle");
            case RUB -> {
                this.play("shake");
                GeniePropEntity.spawn(level, "genie_wisp", "wisp", RUB_TICKS, this.genieSpot(), this.yaw, 1.0F);
            }
            case EMERGE -> {
                this.play("open");
                this.sound(SoundEvents.ENDER_CHEST_OPEN, 1.4F);
                this.sound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.3F);
                GeniePropEntity.spawn(level, "genie_smoke", "burst", 48, this.genieSpot(), this.yaw, 1.0F);
                this.summon("emerge");
            }
            case OFFER -> {
                if (this.wishes.isEmpty()) this.wishes = WishPool.draw(level, this.position(), this.random);
                this.summon("offer").setOrbs(this.wishes, -1);
                this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F);
            }
            case WAIT -> {
                this.play("out");
                this.summon("present").setOrbs(this.wishes, -1);
                this.lonely = 0;
                ServerPlayer player = this.findOwner();
                if (player != null) this.offer(player);
            }
            case GRANT -> {
                this.granted = false;
                int chosen = this.wishes.indexOf(this.wish);
                this.summon(this.wish.isPrank() ? "prank" : "grant").setOrbs(this.wishes, chosen);
                this.popOtherOrbs(level, chosen);
            }
            case LEAVE -> {
                this.summon("leave");
                this.sound(SoundEvents.FOX_AMBIENT, 1.4F);
            }
        }
    }

    private void advance(ServerLevel level) {
        int t = this.phaseTicks;
        switch (this.phase) {
            case REST -> {}
            case RUB -> {
                if (t % 6 == 1) this.sound(SoundEvents.ARMOR_EQUIP_GOLD, 1.3F + t * 0.01F);
                if (t >= RUB_TICKS) this.enter(Phase.EMERGE);
            }
            case EMERGE -> {
                if (t == 12) this.play("out");
                if (t == 24) this.sound(SoundEvents.FOX_SCREECH, 1.6F);
                if (t >= EMERGE_TICKS) this.enter(Phase.OFFER);
            }
            case OFFER -> {
                if (t >= OFFER_TICKS) this.enter(Phase.WAIT);
            }
            case WAIT -> this.waitForChoice(t);
            case GRANT -> {
                boolean prank = this.wish.isPrank();
                if (t >= (prank ? PRANK_SNAP : GRANT_SNAP) && !this.granted) this.grant(level);
                if (t >= (prank ? PRANK_TICKS : GRANT_TICKS)) this.enter(Phase.LEAVE);
            }
            case LEAVE -> this.leave(level, t);
        }
    }

    private void waitForChoice(int t) {
        int bored = t % (BORED_EVERY + BORED_TICKS);
        if (bored == BORED_EVERY) this.summon("bored");
        if (bored == 0) this.summon("present");
        this.lonely = this.findOwner() == null ? this.lonely + 1 : 0;
        if (this.lonely >= LONELY_TICKS) this.enter(Phase.LEAVE);
    }

    private void grant(ServerLevel level) {
        this.granted = true;
        this.used++;
        this.wishes = new ArrayList<>();
        Vec3 snap = this.genieSpot().add(0.0D, SNAP_HEIGHT, 0.0D);
        GeniePropEntity.poof(level, snap, 0.5F);
        this.sound(SoundEvents.NOTE_BLOCK_SNARE.value(), 1.8F);
        this.sound(this.wish.isPrank() ? SoundEvents.FOX_SCREECH : SoundEvents.PLAYER_LEVELUP, 1.4F);
        WishGranter.grant(level, this.genieSpot(), this.yaw, this.findOwner(), this.wish);
    }

    private void leave(ServerLevel level, int t) {
        if (t == LEAVE_SUCK) GeniePropEntity.spawn(level, "genie_smoke", "suck", 32, this.genieSpot(), this.yaw, 1.0F);
        if (t == LEAVE_CLOSE) this.play("close");
        if (t == LEAVE_CLOSE + 17) this.sound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.4F);
        if (t == LEAVE_GONE && this.genie != null) {
            this.genie.discard();
            this.genie = null;
        }
        if (t < LEAVE_END) return;
        if (this.used >= GenieConfig.WISHES_PER_LAMP.get()) {
            GeniePropEntity.poof(level, this.position().add(0.0D, 0.25D, 0.0D), 0.9F);
            this.sound(SoundEvents.FIRE_EXTINGUISH, 1.4F);
            this.discard();
        } else {
            this.enter(Phase.REST);
        }
    }

    private void popOtherOrbs(ServerLevel level, int chosen) {
        float angle = (180.0F - this.yaw) * Mth.DEG_TO_RAD;
        for (int i = 0; i < this.wishes.size(); i++) {
            if (i == chosen) continue;
            GeniePropEntity.poof(level, this.genieSpot().add(ORB_SPOTS[i].scale(1.0D / 16.0D).yRot(angle)), 0.5F);
        }
    }

    @Nullable
    private ServerPlayer findOwner() {
        return this.owner != null && this.level().getPlayerByUUID(this.owner) instanceof ServerPlayer player
                && player.isAlive() && this.distanceToSqr(player) <= REACH * REACH ? player : null;
    }

    private Vec3 genieSpot() {
        return this.position().subtract(Vec3.directionFromRotation(0.0F, this.yaw).scale(GENIE_BACK));
    }

    /** 지니가 없으면 부르고, 동작을 시킵니다. */
    private GenieEntity summon(String clip) {
        if (this.genie == null || this.genie.isRemoved()) {
            this.genie = new GenieEntity(GenieModule.GENIE.get(), this.level());
            this.genie.bind(this);
            this.genie.setPos(this.genieSpot());
            this.genie.face(this.yaw);
            this.genie.show(clip);
            this.level().addFreshEntity(this.genie);
        } else {
            this.genie.show(clip);
        }
        return this.genie;
    }

    private void sound(SoundEvent sound, float pitch) {
        this.level().playSound(null, this.getX(), this.getY() + 1.0D, this.getZ(), sound, this.getSoundSource(), 1.0F, pitch);
    }

    // ── 저장 ──

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.merge(this.memory());
        tag.putFloat("Facing", this.yaw);
        if (this.owner != null) tag.putUUID("Owner", this.owner);
        if (this.phase == Phase.GRANT && !this.granted) tag.putString("Granting", this.wish.id);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.recall(tag);
        this.yaw = tag.getFloat("Facing");
        if (tag.hasUUID("Owner")) this.owner = tag.getUUID("Owner");
        this.wish = Wish.byId(tag.getString("Granting"));
        this.loaded = true;
    }
}
