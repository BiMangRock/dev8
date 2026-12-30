package changmin.changmin_villager_turret.genie.wish;

import changmin.changmin_villager_turret.genie.net.GenieNetwork;
import changmin.changmin_villager_turret.genie.net.MarkSync;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.Locale;

/**
 * 소원이 걸린 터렛과 적. 끝나는 시각을 엔티티에 저장하므로 다시 접속해도 이어지고, 시간이 지나면 저절로 풀립니다.
 */
public enum Mark {
    /** 불끈 소원: 칼날이 돈다 */
    POWER,
    /** 후다닥 소원: 깃털이 돈다 */
    SPEED,
    /** 든든 소원: 방패가 돈다 */
    SHIELD,
    /** 말끔 소원: 하트가 피어오른다 (그림만) */
    HEARTS,
    /** 꽁꽁 소원: 움직이지 못한다 */
    ICE,
    /** 여우 가면을 쓴 적. 쓰러질 때까지 */
    MASK;

    private static final int FOREVER = Integer.MAX_VALUE;

    private final String key = "cvt_genie_" + this.name().toLowerCase(Locale.ROOT);

    public void put(LivingEntity entity, int ticks) {
        entity.getPersistentData().putLong(this.key, entity.level().getGameTime() + ticks);
        GenieNetwork.sendToWatchers(entity, new MarkSync(entity.getId(), this, ticks));
    }

    public void putForever(LivingEntity entity) {
        entity.getPersistentData().putLong(this.key, Long.MAX_VALUE);
        GenieNetwork.sendToWatchers(entity, new MarkSync(entity.getId(), this, FOREVER));
    }

    /** 다른 몹에게 물려줄 데이터에서 지웁니다. */
    void forget(CompoundTag data) {
        data.remove(this.key);
    }

    /** 서버에서만 부릅니다. */
    public boolean isOn(LivingEntity entity) {
        return entity.getPersistentData().getLong(this.key) > entity.level().getGameTime();
    }

    /** 늦게 본 플레이어에게 남은 시간을 알립니다. */
    void tell(LivingEntity entity, ServerPlayer player) {
        if (!this.isOn(entity)) return;
        long left = entity.getPersistentData().getLong(this.key) - entity.level().getGameTime();
        GenieNetwork.send(player, new MarkSync(entity.getId(), this, (int) Math.min(FOREVER, left)));
    }
}
