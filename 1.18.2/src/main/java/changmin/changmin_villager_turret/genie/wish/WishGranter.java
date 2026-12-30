package changmin.changmin_villager_turret.genie.wish;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.genie.GenieConfig;
import changmin.changmin_villager_turret.genie.GeniePropEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/** 소원을 이루어 줍니다. */
public final class WishGranter {

    private static final UUID MASK_HEALTH = UUID.nameUUIDFromBytes("cvt_genie_mask_health".getBytes());
    private static final int HEART_TICKS = 80;
    private static final double GIFT_HEIGHT = 2.8D;
    private static final double GIFT_FRONT = 0.8D;
    private static final double CLOUD_HEIGHT = 6.5D;

    private WishGranter() {}

    /**
     * @param center 지니의 자리
     * @param yaw    지니가 보는 쪽
     * @param player 소원을 빈 사람. 그새 나갔으면 null
     */
    public static void grant(ServerLevel level, Vec3 center, float yaw, @Nullable ServerPlayer player, Wish picked) {
        Wish wish = picked;
        if (picked == Wish.SECRET) {
            wish = WishPool.surprise(level, center, level.random);
            tell(player, "secret", TurretTradeUtil.tr(wish.nameKey()));
        } else if (!WishPool.works(picked, level, center)) {
            // 고르는 사이에 적이나 터렛이 사라졌으면 헛소원이 되지 않게 에메랄드로 바꿔 줍니다.
            wish = Wish.EMERALD;
            tell(player, "nobody", GenieConfig.EMERALDS.get());
        }
        if (player != null) {
            player.sendMessage(TurretTradeUtil.tr(wish.nameKey()).withStyle(ChatFormatting.GOLD)
                    .append(new TextComponent(": ").withStyle(ChatFormatting.GRAY))
                    .append(TurretTradeUtil.tr(wish.textKey(), wish.textNumbers()).withStyle(ChatFormatting.GRAY)), Util.NIL_UUID);
        }
        Vec3 gift = center.add(Vec3.directionFromRotation(0.0F, yaw).scale(GIFT_FRONT)).add(0.0D, GIFT_HEIGHT, 0.0D);
        switch (wish) {
            case POWER -> cheer(level, center, Mark.POWER, GenieConfig.POWER_SECONDS.get());
            case SPEED -> cheer(level, center, Mark.SPEED, GenieConfig.SPEED_SECONDS.get());
            case SHIELD -> cheer(level, center, Mark.SHIELD, GenieConfig.SHIELD_SECONDS.get());
            case HEAL -> heal(level, center);
            case EMERALD -> {
                GeniePropEntity.poof(level, gift, 1.0F);
                for (int i = 0; i < GenieConfig.EMERALDS.get(); i++) TreasureEntity.toss(level, gift, new ItemStack(Items.EMERALD), player);
            }
            case TOKEN -> {
                GeniePropEntity.poof(level, gift, 1.0F);
                TreasureEntity.floatDown(level, gift, WishPool.token(), player);
            }
            case RAIN -> TreasureCloudEntity.summon(level, center.add(0.0D, CLOUD_HEIGHT, 0.0D), player);
            case ICE -> freeze(level, center);
            case GREED -> WishPool.enemies(level, center).forEach(enemy -> mask(level, enemy));
            case CHICKEN -> chickens(level, center);
            case SECRET -> throw new IllegalStateException("지니 마음대로는 위에서 다른 소원으로 바뀝니다");
        }
    }

    private static void tell(@Nullable ServerPlayer player, String key, Object value) {
        if (player != null) player.sendMessage(TurretTradeUtil.tr("changmin_villager_turret.genie." + key, value).withStyle(ChatFormatting.LIGHT_PURPLE), Util.NIL_UUID);
    }

    private static void cheer(ServerLevel level, Vec3 center, Mark mark, int seconds) {
        for (LivingEntity turret : mark == Mark.SHIELD ? WishPool.defended(level, center) : WishPool.turrets(level, center)) {
            mark.put(turret, seconds * 20);
            GeniePropEntity.poof(level, middle(turret), 0.9F);
            sound(level, turret, SoundEvents.BEACON_POWER_SELECT, 1.5F);
        }
    }

    private static void heal(ServerLevel level, Vec3 center) {
        for (LivingEntity turret : WishPool.defended(level, center)) {
            turret.setHealth(turret.getMaxHealth());
            Mark.HEARTS.put(turret, HEART_TICKS);
            sound(level, turret, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F);
        }
    }

    private static void freeze(ServerLevel level, Vec3 center) {
        int ticks = GenieConfig.ICE_SECONDS.get() * 20;
        for (Mob enemy : WishPool.enemies(level, center)) {
            enemy.setDeltaMovement(Vec3.ZERO);
            Mark.ICE.put(enemy, ticks);
            GeniePropEntity.ice(level, enemy, ticks);
            sound(level, enemy, SoundEvents.GLASS_PLACE, 0.8F);
        }
    }

    private static void mask(ServerLevel level, Mob enemy) {
        if (Mark.MASK.isOn(enemy)) return;
        AttributeInstance health = enemy.getAttribute(Attributes.MAX_HEALTH);
        double more = GenieConfig.MASK_PERCENT.get() / 100.0D;
        if (health != null) {
            health.addPermanentModifier(new AttributeModifier(MASK_HEALTH, "cvt_genie_mask", more, AttributeModifier.Operation.MULTIPLY_TOTAL));
            enemy.setHealth((float) (enemy.getHealth() * (1.0D + more)));
        }
        Mark.MASK.putForever(enemy);
        GeniePropEntity.poof(level, enemy.getEyePosition(), 0.9F);
        sound(level, enemy, SoundEvents.FOX_SNIFF, 0.8F);
    }

    /** 보스가 아닌 적이 모두 닭이 되고, 그중 하나는 거대 닭이 됩니다. */
    private static void chickens(ServerLevel level, Vec3 center) {
        List<Mob> victims = WishPool.futureChickens(level, center);
        int giant = level.random.nextInt(victims.size());
        for (int i = 0; i < victims.size(); i++) {
            GeniePropEntity.poof(level, middle(victims.get(i)), i == giant ? 1.9F : 1.1F);
            WishChickenEntity chicken = WishChickenEntity.replace(level, victims.get(i), i == giant);
            sound(level, chicken, SoundEvents.CHICKEN_HURT, i == giant ? 0.5F : 1.2F);
        }
    }

    private static Vec3 middle(LivingEntity entity) {
        return entity.position().add(0.0D, entity.getBbHeight() * 0.4D, 0.0D);
    }

    private static void sound(ServerLevel level, LivingEntity at, SoundEvent sound, float pitch) {
        level.playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.NEUTRAL, 0.8F, pitch);
    }
}
