package changmin.changmin_villager_turret.roulette.scene;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** 장면에서 나는 소리 */
enum SoundPick {
    SMOKE(SoundEvents.FIRECHARGE_USE, 0.6F, 0.7F),
    PAPER(SoundEvents.BOOK_PAGE_TURN, 1.2F, 0.7F),
    STAMP(SoundEvents.ANVIL_LAND, 0.55F, 1.3F),
    STAMP_LIGHT(SoundEvents.WOOD_PLACE, 0.9F, 0.8F),
    SNAP(SoundEvents.FLINTANDSTEEL_USE, 1.0F, 1.5F),
    LAUGH(SoundEvents.WITCH_CELEBRATE, 0.9F, 1.35F),
    OOPS(SoundEvents.VILLAGER_NO, 0.7F, 1.6F),
    RISE(SoundEvents.BEACON_ACTIVATE, 0.7F, 0.6F),
    TICK(SoundEvents.NOTE_BLOCK_HAT.value(), 0.8F, 1.6F),
    STOP(SoundEvents.NOTE_BLOCK_BELL.value(), 1.0F, 1.0F),
    GOOD(SoundEvents.PLAYER_LEVELUP, 0.5F, 1.5F),
    FLIP(SoundEvents.WOODEN_TRAPDOOR_OPEN, 0.9F, 0.7F),
    COFFER(SoundEvents.CHEST_OPEN, 0.8F, 0.8F),
    GULP(SoundEvents.PLAYER_BURP, 0.9F, 0.7F);

    final SoundEvent sound;
    final float volume;
    final float pitch;

    SoundPick(SoundEvent sound, float volume, float pitch) {
        this.sound = sound;
        this.volume = volume;
        this.pitch = pitch;
    }
}
