package changmin.changmin_villager_turret.seolya.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.seolya.SeolyaShow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

import static changmin.changmin_villager_turret.swallow.client.SwallowInk.ease;
import static changmin.changmin_villager_turret.swallow.client.SwallowInk.out;

/** 빙판에서 넘어진 적의 몸을 눕히고 빙글 돌립니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class SeolyaTumble {

    /** 지금 눕혀 그리는 중인 몹. 그리고 나서 꼭 되돌립니다. */
    private static final Set<LivingEntity> TILTED = new HashSet<>();

    private SeolyaTumble() {}

    /** 몹을 그리기 전에 눕힙니다. GeckoLib 몹은 UnitGeoRenderer가 부릅니다. */
    public static boolean tilt(LivingEntity foe, float partialTick, PoseStack pose) {
        Long since = SeolyaShow.LYING.get(foe.getId());
        if (since == null) return false;
        double t = (foe.level.getGameTime() + partialTick - since) / 20.0D;
        if (t < 0.0D || t > 2.6D) return false;
        double down = Math.min(1.0D, Math.pow(Math.min(1.0D, t / 0.36D), 1.6D) + 0.06D * Math.sin(Math.PI * Mth.clamp((t - 0.36D) / 0.2D, 0.0D, 1.0D))) * (1.0D - ease((t - 1.85D) / 0.42D));
        float yaw = Mth.rotLerp(partialTick, foe.yBodyRotO, foe.yBodyRot), turn = (float) (170.0D * out(t / 1.7D) * (foe.getId() % 2 == 0 ? 1.0D : -1.0D) * (1.0D - ease((t - 1.85D) / 0.42D)));
        pose.translate(0.0D, down * foe.getBbWidth() * 0.3D + 0.35D * Math.sin(Math.PI * Mth.clamp(t / 0.36D, 0.0D, 1.0D)), 0.0D);
        // 몸이 보는 쪽을 앞에 두고 뒤로 넘어갑니다
        pose.mulPose(Vector3f.YP.rotationDegrees(turn - yaw));
        pose.translate(0.0D, 0.0D, foe.getBbHeight() * 0.45D * down);
        pose.mulPose(Vector3f.XP.rotationDegrees((float) (-88.0D * down)));
        pose.mulPose(Vector3f.YP.rotationDegrees(yaw));
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderLivingEvent.Pre<?, ?> event) {
        if (SeolyaShow.LYING.isEmpty() || event.isCanceled()) return;
        event.getPoseStack().pushPose();
        if (tilt(event.getEntity(), event.getPartialTick(), event.getPoseStack())) TILTED.add(event.getEntity());
        else event.getPoseStack().popPose();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void after(RenderLivingEvent.Post<?, ?> event) {
        if (TILTED.remove(event.getEntity())) event.getPoseStack().popPose();
    }
}
