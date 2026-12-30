package changmin.changmin_villager_turret.signs;

import changmin.changmin_villager_turret.api.Ultimate;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.registry.ModEffects;
import changmin.changmin_villager_turret.signs.net.DamageCue;
import changmin.changmin_villager_turret.signs.net.HeroList;
import changmin.changmin_villager_turret.signs.net.SignsNetwork;
import changmin.changmin_villager_turret.signs.net.StatusCue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.PotionColorCalculationEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 서버에서 피해와 궁극기, 기절과 느려짐을 모아 가까운 플레이어에게 알립니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class SignsEvents {

    private static final double DAMAGE_VIEW = 40.0D;
    /** 이만큼 아프거나, 최대 체력의 절반 가까이 깎으면 큰 피해 */
    private static final float BIG = 10.0F;
    private static final float BIG_SHARE = 0.4F;
    private static final float BIG_LEAST = 6.0F;

    private static final int HERO_TICKS = 10;
    private static final double HERO_VIEW = 48.0D;

    /** 이번 틱에 입은 피해. 한 번에 모아 보냅니다. */
    private static final Map<Level, List<Hit>> HITS = new HashMap<>();
    private static final int STATUS_TICKS = 5;
    private static final String MARKED = "changmin_turret_status_marked";
    private static final String LISTED = "changmin_turret_heroes_listed";

    private static final class Hit {
        private final LivingEntity foe;
        private final boolean poison;
        private float amount;
        private boolean big;

        private Hit(LivingEntity foe, boolean poison) {
            this.foe = foe;
            this.poison = poison;
        }
    }

    private SignsEvents() {}

    // ── 피해 ──

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        LivingEntity foe = event.getEntityLiving();
        float amount = event.getAmount();
        if (foe.level.isClientSide || amount <= 0.0F || !Foes.isEnemy(foe)) return;
        // 햇볕에 타거나 떨어진 피해처럼 우리 편이 준 것이 아니면 띄우지 않습니다
        boolean magic = event.getSource().getMsgId().equals("magic");
        if (event.getSource().getEntity() == null && !magic) return;
        boolean poison = magic && event.getSource().getEntity() == null && foe.hasEffect(MobEffects.POISON);
        List<Hit> hits = HITS.computeIfAbsent(foe.level, level -> new ArrayList<>());
        Hit hit = hits.stream().filter(other -> other.foe == foe && other.poison == poison).findFirst().orElse(null);
        if (hit == null) hits.add(hit = new Hit(foe, poison));
        hit.amount += amount;
        hit.big |= !poison && (amount >= BIG || amount >= BIG_LEAST && amount >= foe.getMaxHealth() * BIG_SHARE);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof ServerLevel level)) return;
        List<Hit> hits = HITS.remove(level);
        if (hits == null) return;
        for (ServerPlayer player : level.players()) {
            List<DamageCue.Hit> seen = new ArrayList<>();
            for (Hit hit : hits) {
                if (hit.foe.distanceToSqr(player) > DAMAGE_VIEW * DAMAGE_VIEW) continue;
                seen.add(new DamageCue.Hit(hit.foe.getId(), hit.amount, hit.poison ? DamageCue.Kind.POISON : hit.big ? DamageCue.Kind.BIG : DamageCue.Kind.NORMAL));
            }
            if (!seen.isEmpty()) SignsNetwork.send(player, new DamageCue(seen));
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        HITS.clear();
    }

    // ── 기절, 느려짐 ──

    private static boolean isMarked(LivingEntity body) {
        return Foes.isEnemy(body) || body instanceof AbstractTurretEntity;
    }

    /** 일부러 숨긴 느려짐은 저마다 다른 그림이 있어서 뺍니다. */
    private static boolean isDrawn(MobEffectInstance effect) {
        return effect.getEffect() == ModEffects.STUN.get() || effect.getEffect() == MobEffects.MOVEMENT_SLOWDOWN && effect.isVisible();
    }

    private static int left(LivingEntity body, MobEffect kind) {
        MobEffectInstance effect = body.getEffect(kind);
        return effect == null || !isDrawn(effect) ? 0 : effect.getDuration();
    }

    /** 별과 서리로 보여 주니 효과의 거품은 띄우지 않습니다. */
    @SubscribeEvent
    public static void onBubbles(PotionColorCalculationEvent event) {
        if (!(event.getEntity() instanceof LivingEntity body) || !isMarked(body) || event.getEffects().stream().noneMatch(SignsEvents::isDrawn)) return;
        List<MobEffectInstance> rest = event.getEffects().stream().filter(effect -> !isDrawn(effect) && effect.isVisible()).toList();
        event.setColor(rest.isEmpty() ? 0 : PotionUtils.getColor(rest));
    }

    private static void sendStatus(ServerPlayer player) {
        List<StatusCue.Row> rows = new ArrayList<>();
        for (LivingEntity body : player.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(DAMAGE_VIEW), body -> !body.getActiveEffects().isEmpty() && isMarked(body))) {
            int stun = left(body, ModEffects.STUN.get()), slow = left(body, MobEffects.MOVEMENT_SLOWDOWN);
            if (stun > 0 || slow > 0) rows.add(new StatusCue.Row(body.getId(), stun, slow));
        }
        boolean marked = player.getPersistentData().getBoolean(MARKED);
        if (rows.isEmpty() && !marked) return;
        player.getPersistentData().putBoolean(MARKED, !rows.isEmpty());
        SignsNetwork.send(player, new StatusCue(rows));
    }

    // ── 영웅 궁극기 ──

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (player.tickCount % STATUS_TICKS == 0) sendStatus(player);
        if (player.tickCount % HERO_TICKS != 0) return;
        List<HeroList.Row> rows = new ArrayList<>();
        for (AbstractTurretEntity hero : player.level.getEntitiesOfClass(AbstractTurretEntity.class, player.getBoundingBox().inflate(HERO_VIEW), LivingEntity::isAlive)) {
            Ultimate ultimate = hero.ultimate();
            if (ultimate != null) rows.add(HeroList.Row.of(hero, ultimate));
        }
        // 목록이 비면 한 번만 알립니다
        boolean listed = player.getPersistentData().getBoolean(LISTED);
        if (rows.isEmpty() && !listed && player.tickCount > HERO_TICKS * 2) return;
        player.getPersistentData().putBoolean(LISTED, !rows.isEmpty());
        rows.sort(Comparator.comparingInt(HeroList.Row::entity));
        SignsNetwork.send(player, new HeroList(rows));
    }
}
