package changmin.changmin_villager_turret.api;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/** 영웅이 싸우면서 내는 기합과 외침. 목소리가 겹치거나 쉴 새 없이 나오지 않게 사이를 둡니다. */
public final class Shouter {

    /** 한 번 소리친 뒤 다음 기합까지의 틱 */
    private static final int SHOUT_GAP = 30;
    /** 외침은 기합보다 길어서 조금 더 쉽니다. */
    private static final int CRY_GAP = 50;
    private static final float SHOUT_CHANCE = 0.5F;

    private final LivingEntity unit;
    private final UnitVoice voice;
    private int readyAt;

    public Shouter(LivingEntity unit, UnitVoice voice) {
        this.unit = unit;
        this.voice = voice;
    }

    /** 공격 기합. 공격마다 내면 시끄러워서 절반만 냅니다. */
    public void shout() {
        if (this.unit.tickCount < this.readyAt || this.unit.getRandom().nextFloat() > SHOUT_CHANCE) return;
        play(this.voice.attack(), 1.0F, SHOUT_GAP);
    }

    /** 궁극기 외침. 언제나 내고 멀리까지 들립니다. */
    public void cry() {
        play(this.voice.ultimate(), 1.8F, CRY_GAP);
    }

    private void play(@Nullable SoundEvent sound, float volume, int gap) {
        if (sound == null) return;
        this.unit.playSound(sound, volume, 0.96F + this.unit.getRandom().nextFloat() * 0.08F);
        this.readyAt = this.unit.tickCount + gap;
    }
}
