package changmin.changmin_villager_turret.feature.turret.store;

import changmin.changmin_villager_turret.rewards.StatueEffects;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import changmin.changmin_villager_turret.screens.menu.ShopMenu;
import changmin.changmin_villager_turret.screens.shop.ShopStock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;


/** 상점 주민. 우클릭하면 상점 창이 열립니다. */
public class TurretStoreEntity extends PathfinderMob {
    private static final String STOCK = "ShopStock";

    private ShopStock stock = new ShopStock();

    private static final String NAME_KEY = "changmin_villager_turret.store.name";
    /** 예전 버전이 저장한 고정 이름. 불러올 때 번역 이름으로 바꿔 줍니다. */
    private static final String LEGACY_NAME = "상점";

    public TurretStoreEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        // 이름은 언어 파일을 따릅니다 (한국어: 상점 / 영어: Shop)
        this.setCustomName(new TranslatableComponent(NAME_KEY));
        this.setCustomNameVisible(true);
        this.setPersistenceRequired(); // 디스폰 방지
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D) // 체력 30 설정
                .add(Attributes.MOVEMENT_SPEED, 0.0D); // 이동 속도 제로화
    }

    @Override
    public void travel(Vec3 travelVector) {
        super.travel(Vec3.ZERO);
    }

    @Override
    public boolean isPushable() {
        return false; // 밀쳐짐 방지
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.isAlive()) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer serverPlayer) {
            this.refreshStock();
            ShopMenu.open(serverPlayer, this);
        }
        return InteractionResult.sidedSuccess(this.level.isClientSide);
    }

    /** 특가와 희귀 장터 물건 */
    public ShopStock stock() {
        return this.stock;
    }

    /** 때가 되었으면 새 물건을 들입니다. */
    public void refreshStock() {
        double bonus = this.level instanceof ServerLevel server ? StatueEffects.rareShopBonus(server, this.blockPosition()) : 0.0D;
        this.stock.refresh(this.level.getGameTime(), ScreensConfig.RARE_CHANCE.get() + bonus, this.random);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put(STOCK, this.stock.save());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(STOCK)) this.stock = ShopStock.load(tag.getCompound(STOCK));
        // 예전 세이브의 한국어 고정 이름("상점")을 번역 이름으로 교체 (영어 클라이언트에서도 올바르게 표시)
        Component name = this.getCustomName();
        if (name != null && LEGACY_NAME.equals(name.getString())) {
            this.setCustomName(new TranslatableComponent(NAME_KEY));
        }
    }
}
