package changmin.changmin_villager_turret.potions.net;

import changmin.changmin_villager_turret.potions.client.PotionScenes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 물약 효과의 그림이 맞장구칠 순간. 화면 쪽이 스스로 알 수 없는 것만 보냅니다. at은 터렛에서 본 자리(블록) */
public record PotionCue(int entityId, Type type, int shotId, float x, float y, float z) {

    public enum Type {
        /** 쏘았다. shotId는 투사체 */
        SHOT,
        /** 불붙은 공격이 적에게 맞았다 */
        HIT,
        /** 방패가 막았다. at은 때린 쪽 */
        BLOCK,
        /** 적을 쓰러뜨렸다 */
        KILL
    }

    public static PotionCue shot(Entity turret, Entity shot) {
        return new PotionCue(turret.getId(), Type.SHOT, shot.getId(), 0.0F, 0.0F, 0.0F);
    }

    public static PotionCue at(Entity turret, Type type, Vec3 spot) {
        Vec3 away = spot.subtract(turret.position());
        return new PotionCue(turret.getId(), type, 0, (float) away.x, (float) away.y, (float) away.z);
    }

    public static void write(PotionCue message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entityId);
        buf.writeEnum(message.type);
        buf.writeVarInt(message.shotId);
        buf.writeFloat(message.x);
        buf.writeFloat(message.y);
        buf.writeFloat(message.z);
    }

    public static PotionCue read(FriendlyByteBuf buf) {
        return new PotionCue(buf.readVarInt(), buf.readEnum(Type.class), buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public static boolean handle(PotionCue message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PotionScenes.receive(message)));
        return true;
    }
}
