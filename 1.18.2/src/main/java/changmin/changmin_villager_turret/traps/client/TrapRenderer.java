package changmin.changmin_villager_turret.traps.client;

import changmin.changmin_villager_turret.queen.client.BoneMesh;
import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.traps.BoulderRamp;
import changmin.changmin_villager_turret.traps.Trap;
import changmin.changmin_villager_turret.traps.TrapBoulderEntity;
import changmin.changmin_villager_turret.traps.TrapKind;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/** 바닥에 놓인 함정. 가만히 있다가 걸린 적이 있으면 도안의 use 동작을 한 번 합니다. */
class TrapRenderer extends EntityRenderer<Trap> {

    /** use 동작의 길이(틱) */
    private static final Map<TrapKind, Integer> LENGTH = Map.of(TrapKind.SPIKE, 32, TrapKind.STICKY, 48, TrapKind.BARREL, 36,
            TrapKind.SPRING, 28, TrapKind.BOULDER, 24, TrapKind.PLANT, 68);

    private final Map<Trap, State> states = new WeakHashMap<>();

    TrapRenderer(EntityRendererProvider.Context context) {
        super(context);
        BoneMesh.clear();
    }

    @Override
    public void render(Trap trap, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        Shown.face(pose, trap.getYRot());
        float squash = trap.squash(partialTick);
        pose.scale(1.0F + squash * 0.1F, 1.0F - squash * 0.16F, 1.0F + squash * 0.1F);
        State state = this.states.computeIfAbsent(trap, State::new);
        if (trap instanceof BoulderRamp ramp) {
            waiting(ramp, state, partialTick, pose, buffer, light);
            Shown.ramp(pose);
        }
        double since = trap.sinceUse(partialTick);
        if (since < LENGTH.get(trap.kind())) Shown.once(state.moving(trap), since, pose, buffer, light);
        else Shown.still(state.idle, trap.tickCount + partialTick, pose, buffer, light);
        pose.popPose();
    }

    /** 경사 위에서 차례를 기다리는 바위 */
    private static void waiting(BoulderRamp ramp, State state, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        double low = ramp.loaded(partialTick);
        if (Double.isNaN(low)) return;
        pose.pushPose();
        pose.translate(0.0D, TrapBoulderEntity.height(TrapBoulderEntity.START) + low, -TrapBoulderEntity.START);
        Shown.still(state.boulder, ramp.tickCount + partialTick, pose, buffer, light);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(Trap trap) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    private static final class State {

        final Piece idle;
        final Piece boulder = new Piece("boulder", "idle", true);
        @Nullable
        private Piece moving;
        private int moved = -1;

        State(Trap trap) {
            this.idle = new Piece(trap.kind().id, "idle", true);
        }

        Piece moving(Trap trap) {
            if (this.moving == null || this.moved != trap.useId()) {
                this.moving = Shown.once(trap.kind().id);
                this.moved = trap.useId();
            }
            return this.moving;
        }
    }
}
