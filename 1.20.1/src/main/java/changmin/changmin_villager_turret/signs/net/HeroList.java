package changmin.changmin_villager_turret.signs.net;

import changmin.changmin_villager_turret.api.Ultimate;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.screens.client.HeroHud;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 가까이 있는 영웅들의 궁극기가 얼마나 찼는지 */
public record HeroList(List<Row> rows) {

    /**
     * @param entity  엔티티 번호
     * @param type    엔티티 종류의 등록 번호
     * @param learned 궁극기를 배웠는지
     */
    public record Row(int entity, int type, boolean learned, Ultimate ultimate) {

        public static Row of(AbstractTurretEntity hero, Ultimate ultimate) {
            return new Row(hero.getId(), BuiltInRegistries.ENTITY_TYPE.getId(hero.getType()), hero.getTurretLevel() >= ultimate.level(), ultimate);
        }
    }

    public static void write(HeroList message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.rows.size());
        for (Row row : message.rows) {
            buf.writeVarInt(row.entity);
            buf.writeVarInt(row.type);
            buf.writeBoolean(row.learned);
            buf.writeVarInt(row.ultimate.left());
            buf.writeVarInt(row.ultimate.total());
            buf.writeVarInt(row.ultimate.level());
            buf.writeUtf(row.ultimate.name());
        }
    }

    public static HeroList read(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            rows.add(new Row(buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), new Ultimate(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf())));
        }
        return new HeroList(rows);
    }

    public static boolean handle(HeroList message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HeroHud.receive(message)));
        return true;
    }
}
