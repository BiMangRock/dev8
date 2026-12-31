package changmin.changmin_villager_turret.roulette.scene;

import changmin.changmin_villager_turret.roulette.RouletteModule;
import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.Set;

/**
 * 룰렛 장면에 서는 모든 것 (악마, 계약서, 도장, 바퀴, 카드, 궤짝, 보상). 저장하지 않습니다.
 * 서버의 장면이 동작과 자리를 정하고 화면은 그대로 보여 줍니다.
 */
public class RouletteProp extends ClipEntity {

    public enum Role {
        DECOR(0.5F, 0.5F), DEVIL(1.0F, 2.0F), PAPER(1.6F, 1.9F), STAMP(0.7F, 1.0F), WHEEL(2.4F, 4.3F), CARD(0.9F, 1.2F), COFFER(1.5F, 1.3F), GIFT(0.9F, 0.9F),
        /** 효과 그림 하나 */
        ICON(0.5F, 0.5F),
        /** 때리거나 눌러야 하는 큰 물건 (악마 본체의 주사위, 카드, 계약서) */
        TARGET(1.7F, 1.9F);

        private final float width;
        private final float height;

        Role(float width, float height) {
            this.width = width;
            this.height = height;
        }
    }

    private static final EntityDataAccessor<String> MODEL = SynchedEntityData.defineId(RouletteProp.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(RouletteProp.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(RouletteProp.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Component> LABEL = SynchedEntityData.defineId(RouletteProp.class, EntityDataSerializers.COMPONENT);
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(RouletteProp.class, EntityDataSerializers.ITEM_STACK);
    /** 바퀴의 칸과 도는 정도, 카드의 내용처럼 모델마다 다른 것 */
    private static final EntityDataAccessor<CompoundTag> EXTRA = SynchedEntityData.defineId(RouletteProp.class, EntityDataSerializers.COMPOUND_TAG);

    private static final Set<String> LOOPS = Set.of("idle", "present", "watch", "opened", "idle_good", "planted");
    /** 한 번짜리 동작의 길이(틱). 모델과 같습니다. */
    private static final Map<String, Integer> LENGTHS = Map.ofEntries(Map.entry("appear", 44), Map.entry("offer", 20), Map.entry("snap", 30), Map.entry("laugh", 48),
            Map.entry("oops", 60), Map.entry("shrug", 32), Map.entry("bow", 76), Map.entry("leave", 38), Map.entry("hit", 12), Map.entry("close", 16), Map.entry("rise", 22),
            Map.entry("flip", 22), Map.entry("pop", 28), Map.entry("drop", 20), Map.entry("open", 22), Map.entry("gulp", 28), Map.entry("gone", 12), Map.entry("get", 18),
            Map.entry("stamp", 6), Map.entry("burst", 38), Map.entry("poof", 20), Map.entry("plant", 32));

    @Nullable
    private Stage stage;
    /** 한 번짜리 동작이 끝나면 이어질 동작 */
    @Nullable
    private String then;
    private int life = Integer.MAX_VALUE;

    @Nullable
    private Vec3 from;
    private Vec3 to = Vec3.ZERO;
    private float sizeFrom;
    private float sizeTo;
    private double arc;
    private int glideTicks;
    private int glideAt;

    // 화면 쪽
    private int extraSince;
    private float shownSize = -1.0F;
    private float lastSize;

    public RouletteProp(EntityType<? extends RouletteProp> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static RouletteProp create(Stage stage, Role role, String model, String clip, @Nullable String then, Vec3 pos, float yaw, float size) {
        RouletteProp prop = new RouletteProp(RouletteModule.PROP.get(), stage.level);
        prop.stage = stage;
        prop.entityData.set(ROLE, role.ordinal());
        prop.entityData.set(MODEL, model);
        prop.entityData.set(SIZE, size);
        prop.sizeTo = size;
        prop.refreshDimensions();
        prop.setPos(pos);
        prop.xo = pos.x;
        prop.yo = pos.y;
        prop.zo = pos.z;
        prop.face(yaw);
        prop.play(clip, then);
        return prop;
    }

    void join() {
        this.level.addFreshEntity(this);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(MODEL, "");
        this.entityData.define(SIZE, 1.0F);
        this.entityData.define(ROLE, 0);
        this.entityData.define(LABEL, TextComponent.EMPTY);
        this.entityData.define(ITEM, ItemStack.EMPTY);
        this.entityData.define(EXTRA, new CompoundTag());
    }

    @Override protected String firstClip() { return "idle"; }
    @Override protected Set<String> loops() { return LOOPS; }

    public Role role() { return Role.values()[this.entityData.get(ROLE)]; }
    public String model() { return this.entityData.get(MODEL); }
    public Component label() { return this.entityData.get(LABEL); }
    public ItemStack item() { return this.entityData.get(ITEM); }
    public CompoundTag extra() { return this.entityData.get(EXTRA); }

    /** 내용이 바뀐 뒤로 지난 시간(초) */
    public float extraSeconds(float partialTick) {
        return Math.max(0.0F, this.tickCount - this.extraSince + partialTick) / 20.0F;
    }

    public float size(float partialTick) {
        return this.shownSize < 0.0F ? this.entityData.get(SIZE) : Mth.lerp(partialTick, this.lastSize, this.shownSize);
    }

    RouletteProp label(Component label) {
        this.entityData.set(LABEL, label);
        return this;
    }

    RouletteProp item(ItemStack stack) {
        this.entityData.set(ITEM, stack);
        return this;
    }

    RouletteProp extra(CompoundTag extra) {
        this.entityData.set(EXTRA, extra);
        this.extraSince = this.tickCount;
        return this;
    }

    RouletteProp life(int ticks) {
        this.life = this.tickCount + ticks;
        return this;
    }

    void play(String clip, @Nullable String then) {
        this.then = then;
        this.play(clip);
    }

    /** 다른 자리로 날아갑니다. arc는 가운데에서 솟는 높이 */
    void glide(Vec3 to, float size, double seconds, double arc) {
        this.from = this.position();
        this.to = to;
        this.sizeFrom = this.entityData.get(SIZE);
        this.sizeTo = size;
        this.arc = arc;
        this.glideTicks = Math.max(1, (int) Math.round(seconds * 20.0D));
        this.glideAt = 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level.isClientSide) {
            this.lastSize = this.shownSize < 0.0F ? this.entityData.get(SIZE) : this.shownSize;
            this.shownSize = this.entityData.get(SIZE);
            return;
        }
        if (this.stage == null || this.stage.isOver() || this.tickCount >= this.life) {
            this.discard();
            return;
        }
        Integer length = LENGTHS.get(this.clip());
        if (this.then != null && length != null && this.clipTicks() >= length) this.play(this.then, null);
        if (this.from == null) return;
        double u = Mth.clamp((double) ++this.glideAt / this.glideTicks, 0.0D, 1.0D);
        double eased = u * u * (3.0D - 2.0D * u);
        this.setPos(this.from.lerp(this.to, eased).add(0.0D, Math.sin(eased * Math.PI) * this.arc, 0.0D));
        this.entityData.set(SIZE, (float) Mth.lerp(eased, this.sizeFrom, this.sizeTo));
        if (u >= 1.0D) this.from = null;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ROLE.equals(key)) this.refreshDimensions();
        if (EXTRA.equals(key) && this.level.isClientSide) this.extraSince = this.tickCount;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        Role role = this.role();
        return EntityDimensions.fixed(role.width, role.height);
    }

    // ── 누르기 ──

    @Override
    public boolean isPickable() {
        Role role = this.role();
        return role != Role.DECOR && role != Role.CARD && role != Role.ICON;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server && this.stage != null) this.stage.use(this, server, false);
        return InteractionResult.sidedSuccess(this.level.isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer player && (source.getDirectEntity() == player || this.role() == Role.TARGET) && this.stage != null) this.stage.use(this, player, true);
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(this.role() == Role.WHEEL ? 5.0D : 2.5D);
    }
}
