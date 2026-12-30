package changmin.changmin_villager_turret.screens.sound;

import net.minecraftforge.registries.ForgeRegistries;
import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.zombie.creaking.CreakingEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import changmin.changmin_villager_turret.registry.ModEffects;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/** 여러 곳에서 생기는 일을 한곳에서 듣고 내는 소리: 투사체 발사, 효과 걸림, 토큰 줍기 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class SpawnSounds {

    private static final String TOKEN = "point_token";

    /** 보스는 처음 나타날 때와 체력이 절반 아래로 처음 내려갈 때 한 번씩 울부짖습니다. */
    private static final String ROARED = "SpawnRoar", RAGED = "HalfHealthRoar";

    /** @param gap 같은 주인이 이 틱 안에 또 쏘면 소리를 내지 않습니다. (한꺼번에 여러 발) */
    private record Shot(Supplier<SoundEvent> sound, float volume, int gap) {}

    /** 주인이 마지막으로 소리를 낸 게임 시각 */
    private static final Map<Entity, Long> LAST = new WeakHashMap<>();

    private SpawnSounds() {}

    @Nullable
    private static Shot shot(Entity entity, @Nullable Entity owner) {
        EntityType<?> type = entity.getType();
        if (type == ModEntityTypes.ZOMBIE_BOSS_ARROW.get()) return new Shot(ModSounds.ZOMBIE_BOSS_SHOOT, 1.2F, 10);
        if (type == ModEntityTypes.SHOCKWAVE.get()) return new Shot(ModSounds.ZOMBIE_ANGEL_SHOCKWAVE, 1.0F, 5);
        if (type == ModEntityTypes.RAGED_SHOCKWAVE.get()) return new Shot(ModSounds.ZOMBIE_RAGED_ANGEL_SHOCKWAVE, 1.0F, 40);
        if (type == ModEntityTypes.SWORD_GHOUL.get()) return new Shot(ModSounds.ZOMBIE_ASSASSIN_SWORD, 1.0F, 3);
        if (type == ModEntityTypes.COMMANDER_PROJECTILE.get()) return new Shot(ModSounds.ZOMBIE_COMMANDER_SPIT, 1.0F, 3);
        if (type == ModEntityTypes.DEMON1_BAT.get()) return new Shot(ModSounds.ZOMBIE_DEMON_BATS, 1.0F, 10);
        if (type == ModEntityTypes.LOVE_PROJECTILE.get()) return new Shot(ModSounds.HERO_HEALER_SHOOT, 0.8F, 5);
        if (type == ModEntityTypes.GODDESS_FIREBALL.get()) return new Shot(ModSounds.HERO_GODDESS_SHOOT, 0.8F, 3);
        if (entity instanceof AbstractArrow && owner instanceof CreakingEntity) return new Shot(ModSounds.ZOMBIE_CREAKING_SHOOT, 1.0F, 8);
        return null;
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide) return;
        if (event.getEntity() instanceof ZombieBossEntity boss && !boss.getPersistentData().getBoolean(ROARED)) {
            boss.getPersistentData().putBoolean(ROARED, true);
            boss.playSound(ModSounds.ZOMBIE_BOSS_SPAWN.get(), 3.0F, 1.0F);
            return;
        }
        if (!(event.getEntity() instanceof Projectile projectile) || projectile.tickCount > 0) return;
        Entity owner = projectile.getOwner();
        Shot shot = shot(projectile, owner);
        if (shot == null || owner == null) return;
        long now = event.getLevel().getGameTime();
        Long last = LAST.get(owner);
        if (last != null && now >= last && now - last < shot.gap) return;
        LAST.put(owner, now);
        owner.playSound(shot.sound.get(), shot.volume, 0.95F + event.getLevel().random.nextFloat() * 0.1F);
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ZombieBossEntity boss) || boss.level().isClientSide || boss.getPersistentData().getBoolean(RAGED)) return;
        float left = boss.getHealth() - event.getAmount();
        if (left <= 0.0F || left > boss.getMaxHealth() / 2.0F) return;
        boss.getPersistentData().putBoolean(RAGED, true);
        boss.playSound(ModSounds.ZOMBIE_BOSS_RAGE.get(), 3.0F, 1.0F);
    }

    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Added event) {
        if (event.getEntity().level().isClientSide || event.getOldEffectInstance() != null) return;
        MobEffect effect = event.getEffectInstance().getEffect();
        if (effect == ModEffects.STUN.get()) event.getEntity().playSound(ModSounds.EFFECT_STUN.get(), 0.6F, 1.0F);
        else if (effect == ModEffects.RAGE.get()) event.getEntity().playSound(ModSounds.EFFECT_RAGE.get(), 0.7F, 1.0F);
    }

    @SubscribeEvent
    public static void onPickup(PlayerEvent.ItemPickupEvent event) {
        if (event.getEntity().level().isClientSide || !ForgeRegistries.ITEMS.getKey(event.getStack().getItem()).getPath().contains(TOKEN)) return;
        event.getEntity().level().playSound(null, event.getEntity().blockPosition(), ModSounds.ITEM_TOKEN_PICKUP.get(), event.getEntity().getSoundSource(), 0.5F, 1.0F);
    }
}
