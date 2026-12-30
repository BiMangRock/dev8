package changmin.changmin_villager_turret.traps.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.traps.StoneGolemEntity;
import changmin.changmin_villager_turret.traps.Trap;
import changmin.changmin_villager_turret.traps.TrapKind;
import changmin.changmin_villager_turret.traps.TrapsEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 화면 쪽 등록. 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TrapsClient {

    private TrapsClient() {}

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (TrapKind kind : TrapKind.values()) {
            if (kind != TrapKind.DUMMY) event.registerEntityRenderer((EntityType<Trap>) TrapsEntities.TRAPS.get(kind).get(), TrapRenderer::new);
        }
        event.registerEntityRenderer(TrapsEntities.DUMMY.get(), context -> new UnitGeoRenderer<>(context, TrapKind.DUMMY.id, 0.35F));
        event.registerEntityRenderer(TrapsEntities.TRAP_TURRET.get(), TrapTurretRenderer::new);
        event.registerEntityRenderer(TrapsEntities.BOULDER.get(), TrapBoulderRenderer::new);
        event.registerEntityRenderer(TrapsEntities.THROWN.get(), ThrownTrapRenderer::new);
        event.registerEntityRenderer(TrapsEntities.FLARE.get(), FlareRenderer::new);
        event.registerEntityRenderer(TrapsEntities.ARROW_RAIN.get(), ArrowRainRenderer::new);
        event.registerEntityRenderer(TrapsEntities.REPAIR_KIT.get(), ToolPropRenderer::repairKit);
        event.registerEntityRenderer(TrapsEntities.MYSTERY_EGG.get(), ToolPropRenderer::mysteryEgg);
        for (int i = 0; i < StoneGolemEntity.TIERS; i++) {
            int tier = i + 1;
            event.registerEntityRenderer(TrapsEntities.GOLEMS.get(i).get(), context -> new Golem(context, tier));
        }
        Trap.picking = TrapsClient::isPicking;
    }

    private static boolean isPicking() {
        var player = Minecraft.getInstance().player;
        return player != null && player.isShiftKeyDown() && player.getMainHandItem().isEmpty();
    }

    /** 돌골렘. 등급이 오를수록 큽니다. */
    private static final class Golem extends UnitGeoRenderer<StoneGolemEntity> {

        private final float size;

        Golem(EntityRendererProvider.Context context, int tier) {
            super(context, "stone_golem_" + tier, 0.9F * TrapsEntities.GOLEM_SIZE[tier - 1]);
            this.size = TrapsEntities.GOLEM_SIZE[tier - 1];
        }

        @Override
        public void render(StoneGolemEntity golem, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            pose.scale(this.size, this.size, this.size);
            super.render(golem, yaw, partialTick, pose, buffers, light);
            pose.popPose();
        }
    }
}
