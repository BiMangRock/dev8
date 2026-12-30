package changmin.changmin_villager_turret.genie.wish;

import net.minecraft.util.RandomSource;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.genie.GenieConfig;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/** 어떤 소원이 나올 수 있는지, 소원이 누구에게 닿는지 */
public final class WishPool {

    /** 닭이 되지 않는 몹 (보스 등). data/.../tags/entity_types/chicken_immune.json */
    private static final TagKey<EntityType<?>> CHICKEN_IMMUNE = TagKey.create(Registries.ENTITY_TYPE,
            new ResourceLocation(changmin_villager_turret.MODID, "chicken_immune"));
    private static final ResourceLocation TOKEN = new ResourceLocation(changmin_villager_turret.MODID, "universal_token_mid");
    private static final int CARDS = 3;

    private WishPool() {}

    /** 서로 다른 소원 셋. 장난은 많아야 하나이고, 지금 쓸모없는 소원은 나오지 않습니다. */
    public static List<Wish> draw(ServerLevel level, Vec3 center, RandomSource random) {
        List<Wish> pool = usable(level, center);
        List<Wish> drawn = new ArrayList<>();
        while (drawn.size() < CARDS) {
            boolean pranked = drawn.stream().anyMatch(Wish::isPrank);
            Wish wish = pick(pool.stream().filter(w -> !drawn.contains(w) && !(pranked && w.isPrank())).toList(), random);
            if (wish == null) break;
            drawn.add(wish);
        }
        if (drawn.isEmpty()) drawn.add(Wish.EMERALD);
        return drawn;
    }

    /** "지니 마음대로"가 고르는 소원 */
    static Wish surprise(ServerLevel level, Vec3 center, RandomSource random) {
        Wish wish = pick(usable(level, center).stream().filter(w -> w != Wish.SECRET).toList(), random);
        return wish == null ? Wish.EMERALD : wish;
    }

    private static List<Wish> usable(ServerLevel level, Vec3 center) {
        List<Wish> list = new ArrayList<>();
        for (Wish wish : Wish.values()) if (GenieConfig.WEIGHTS.get(wish).get() > 0 && works(wish, level, center)) list.add(wish);
        return list;
    }

    private static Wish pick(List<Wish> pool, RandomSource random) {
        int total = pool.stream().mapToInt(w -> GenieConfig.WEIGHTS.get(w).get()).sum();
        if (total <= 0) return null;
        int roll = random.nextInt(total);
        for (Wish wish : pool) {
            roll -= GenieConfig.WEIGHTS.get(wish).get();
            if (roll < 0) return wish;
        }
        return null;
    }

    /** 지금 이 자리에서 들어줄 수 있는지 */
    static boolean works(Wish wish, ServerLevel level, Vec3 center) {
        return switch (wish.needs) {
            case NOTHING -> true;
            case TURRETS -> !turrets(level, center).isEmpty();
            case ENEMIES -> !enemies(level, center).isEmpty();
            case CHICKENS -> !futureChickens(level, center).isEmpty();
            case TOKEN -> !token().isEmpty();
        };
    }

    static List<AbstractTurretEntity> turrets(ServerLevel level, Vec3 center) {
        return level.getEntitiesOfClass(AbstractTurretEntity.class, area(center), LivingEntity::isAlive);
    }

    /** 터렛과 자원 수확 주민 */
    static List<LivingEntity> defended(ServerLevel level, Vec3 center) {
        return level.getEntitiesOfClass(LivingEntity.class, area(center), e -> e.isAlive() && TurretOwnership.isOwnable(e));
    }

    static List<Mob> enemies(ServerLevel level, Vec3 center) {
        return level.getEntitiesOfClass(Mob.class, area(center),
                e -> e.isAlive() && IZombieTribe.isZombieTribe(e) && !IAlly.isAllyEntity(e));
    }

    static List<Mob> futureChickens(ServerLevel level, Vec3 center) {
        return enemies(level, center).stream().filter(e -> !e.getType().is(CHICKEN_IMMUNE) && !(e instanceof WishChickenEntity)).toList();
    }

    /** 중급 만능 토큰 1개. 보상 묶음에 없으면 빈 칸 */
    static ItemStack token() {
        return ForgeRegistries.ITEMS.containsKey(TOKEN) ? new ItemStack(ForgeRegistries.ITEMS.getValue(TOKEN)) : ItemStack.EMPTY;
    }

    private static AABB area(Vec3 center) {
        return new AABB(center, center).inflate(GenieConfig.RANGE.get());
    }
}
