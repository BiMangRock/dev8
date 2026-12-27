package changmin.changmin_villager_turret.moth.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.moth.MothCocoonEntity;
import changmin.changmin_villager_turret.moth.MothDreamEntity;
import changmin.changmin_villager_turret.moth.MothDust;
import changmin.changmin_villager_turret.moth.MothEntities;
import changmin.changmin_villager_turret.moth.MothLanternEntity;
import changmin.changmin_villager_turret.moth.MothMoonEntity;
import changmin.changmin_villager_turret.moth.MothPowderEntity;
import changmin.changmin_villager_turret.moth.MothShotEntity;
import changmin.changmin_villager_turret.moth.client.MothLight.Sheet;
import changmin.changmin_villager_turret.queen.client.Piece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ParticleFactoryRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/** 화면 쪽 등록과 스킬 물체의 그림. 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MothClient {

    private MothClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MothEntities.MOTH_WITCH.get(), MothWitchRenderer::new);
        event.registerEntityRenderer(MothEntities.SHOT.get(), Shot::new);
        event.registerEntityRenderer(MothEntities.LANTERN.get(), Lantern::new);
        event.registerEntityRenderer(MothEntities.COCOON.get(), Cocoon::new);
        event.registerEntityRenderer(MothEntities.MOON.get(), Moon::new);
        event.registerEntityRenderer(MothEntities.CHAIN.get(), ChainRenderer::new);
        event.registerEntityRenderer(MothEntities.POWDER.get(), Powder::new);
        event.registerEntityRenderer(MothEntities.DREAM.get(), Dream::new);
    }

    @SubscribeEvent
    public static void registerParticles(ParticleFactoryRegisterEvent event) {
        ParticleEngine engine = Minecraft.getInstance().particleEngine;
        engine.register(MothDust.GOLD.get(), sprites -> MothDustParticle.of(sprites, 0xFFE8A0, 0.10F));
        engine.register(MothDust.LILAC.get(), sprites -> MothDustParticle.of(sprites, 0xC79CFF, 0.10F));
    }

    private abstract static class Prop<T extends Entity> extends EntityRenderer<T> {

        private final String model;
        private final Map<T, Piece> pieces = new WeakHashMap<>();

        Prop(EntityRendererProvider.Context context, String model) {
            super(context);
            this.model = model;
        }

        Piece piece(T entity, String first) {
            return this.pieces.computeIfAbsent(entity, key -> new Piece(this.model, first, false));
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) {
            return new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/" + this.model + ".png");
        }
    }

    private static final class Shot extends Prop<MothShotEntity> {

        Shot(EntityRendererProvider.Context context) {
            super(context, "moth_light");
        }

        @Override
        public void render(MothShotEntity moth, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            Vec3 way = new Vec3(moth.getX() - moth.xOld, moth.getY() - moth.yOld, moth.getZ() - moth.zOld);
            if (moth.tickCount < 1) return;
            float age = moth.tickCount + partialTick, size = moth.size() * Math.min(1.0F, 0.35F + age * 0.2F);
            LightMoth.ready(moth.level.getGameTime() % 240000L + partialTick);
            LightMoth.draw(pose, buffer, way.x, way.y, way.z, size, age * (moth.size() > 2.0F ? 0.75D : 1.3D) + moth.getId());
            MothLight.add(pose, moth.getPosition(partialTick), 0.0F, 1.0F, sheet ->
                    sheet.board(Sheet.HALO, 0.0D, 0.0D, 0.0D, size * 13.0D, age * 0.05D, MothLight.LILAC, 0.45D, size * 2.0D));
        }
    }

    private static final class Lantern extends Prop<MothLanternEntity> {

        Lantern(EntityRendererProvider.Context context) {
            super(context, "moth_lantern");
            this.shadowRadius = 0.3F;
        }

        @Override
        public void render(MothLanternEntity lantern, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float ticks = lantern.tickCount + partialTick;
            double burst = (ticks - MothLanternEntity.BURST_TICKS) / 20.0D;
            Piece piece = piece(lantern, "rise");
            if (burst >= 0.0D) piece.play("vanish", false);
            else if (ticks >= 18.0F) piece.play("burn", true);
            piece.pose(ticks);
            if (burst < 0.4D) {
                pose.pushPose();
                pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - lantern.getYRot()));
                piece.draw(pose, buffer, light, bone -> true, null);
                piece.drawGlow(pose, buffer, bone -> true);
                pose.popPose();
            }
            MothLight.add(pose, lantern.getPosition(partialTick), 0.0F, 1.0F, sheet -> paint(sheet, ticks / 20.0D, burst));
            super.render(lantern, yaw, partialTick, pose, buffer, light);
        }

        private static void paint(MothLight sheet, double t, double burst) {
            double on = MothLight.ease((t - 0.3D) / 0.6D) * (1.0D - MothLight.clamp(burst * 6.0D));
            // 터지기 직전에는 점점 빠르게 두근거립니다
            double hurry = MothLight.clamp((t - 4.0D) / 1.0D), beat = 0.5D + 0.5D * Math.sin(t * 5.0D + hurry * hurry * 14.0D);
            sheet.flat(Sheet.DIAL, 76.0D * on, 0.0D, 0.4D, 0.0D, t * 0.3D, MothLight.ALL, MothLight.WHITE, 0.75D * on);
            sheet.board(Sheet.HALO, 0.0D, 24.0D, 0.0D, (42.0D + 8.0D * beat + 26.0D * hurry * beat) * on, t * 0.5D, MothLight.GOLD, 0.8D * on, 6.0D);
            for (int i = 0; i < 2; i++) {
                double k = (t * 0.7D + i * 0.5D) % 1.0D;
                sheet.flat(Sheet.RING, 20.0D + 150.0D * k, 0.0D, 0.7D + i * 0.1D, 0.0D, i, MothLight.ALL, MothLight.GOLD, 0.45D * on * Math.sin(Math.PI * k));
            }
            for (int i = 0; i < 3 && burst >= 0.0D; i++) {
                double k = (burst - i * 0.1D) / 0.6D;
                if (k > 0.0D && k < 1.0D) sheet.flat(Sheet.RING, 20.0D + 130.0D * MothLight.out(k), 0.0D, 1.0D + i * 3.0D, 0.0D, i, MothLight.ALL, i == 1 ? MothLight.LILAC : MothLight.WHITE, 1.0D - k);
            }
            double flash = MothLight.clamp(1.0D - burst / 0.5D);
            if (burst >= 0.0D && flash > 0.0D) {
                sheet.board(Sheet.HALO, 0.0D, 22.0D, 0.0D, 60.0D + 110.0D * MothLight.out(burst / 0.3D), burst * 2.0D, MothLight.GOLD, flash, 0.0D);
                sheet.board(Sheet.HALO, 0.0D, 22.0D, 0.0D, 30.0D + 60.0D * MothLight.out(burst / 0.3D), -burst * 3.0D, MothLight.WHITE, flash, 0.0D);
            }
        }
    }

    private static final class Cocoon extends Prop<MothCocoonEntity> {

        /** 도안의 고치: 안쪽 폭과 높이(블록) */
        private static final float WIDE = 0.85F;
        private static final float TALL = 1.55F;

        Cocoon(EntityRendererProvider.Context context) {
            super(context, "moth_cocoon");
        }

        @Override
        public void render(MothCocoonEntity cocoon, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            Entity host = cocoon.host();
            float ticks = cocoon.tickCount + partialTick, end = ticks - cocoon.endAt(), knock = ticks - cocoon.knockedAt();
            Piece piece = piece(cocoon, "rise");
            if (end >= 0.0F) piece.play("burst", false);
            else if (ticks < MothCocoonEntity.RISE_TICKS) piece.play("rise", false);
            else if (knock < 6.0F) piece.play("knock", false);
            else piece.play("hold", true);
            piece.pose(ticks);
            float wide = host == null ? 0.7F : host.getBbWidth(), tall = host == null ? 1.95F : host.getBbHeight();
            float side = Math.max(1.0F, (wide + 0.35F) / WIDE), up = Math.max(1.0F, (tall + 0.35F) / TALL);
            pose.pushPose();
            // 감싼 몸을 끊김 없이 따라갑니다
            Vec3 here = cocoon.getPosition(partialTick), there = host == null ? here : host.getPosition(partialTick);
            pose.translate(there.x - here.x, there.y - here.y, there.z - here.z);
            pose.pushPose();
            pose.scale(Math.max(side, up * 0.8F), up, Math.max(side, up * 0.8F));
            piece.draw(pose, buffer, light, bone -> true, null);
            piece.drawGlow(pose, buffer, bone -> true);
            pose.popPose();
            double t = ticks / 20.0D, burst = end / 20.0D, on = MothLight.ease(t / 0.5D) * (1.0D - MothLight.clamp(burst * 5.0D));
            float middle = tall * 8.0F;
            MothLight.add(pose, there, 0.0F, 1.0F, sheet -> {
                sheet.flat(Sheet.DIAL, 46.0D * on, 0.0D, 0.4D, 0.0D, -t * 0.4D, MothLight.ALL, MothLight.WHITE, 0.7D * on);
                sheet.board(Sheet.HALO, 0.0D, middle, 0.0D, (44.0D + (knock < 6.0F ? 14.0D : 0.0D)) * on, t * 0.4D, MothLight.LILAC, 0.4D * on, 12.0D);
                for (int i = 0; i < 2 && burst >= 0.0D; i++) {
                    double k = (burst - i * 0.1D) / 0.55D;
                    if (k > 0.0D && k < 1.0D) sheet.flat(Sheet.RING, 16.0D + 100.0D * MothLight.out(k), 0.0D, 1.0D + i, 0.0D, i, MothLight.ALL, i == 0 ? MothLight.WHITE : MothLight.LILAC, 1.0D - k);
                }
            });
            if (burst >= 0.0D) {
                LightMoth.ready(cocoon.level.getGameTime() % 240000L + partialTick);
                for (int i = 0; i < 12; i++) {
                    double k = burst / 0.7D, w = i * 2.4D + k * 2.0D, r = 0.3D + 1.8D * k * (0.5D + MothLight.hash(i));
                    pose.pushPose();
                    pose.translate(Math.cos(w) * r, 0.5D + i % 4 * 0.35D + 1.6D * k * k, Math.sin(w) * r);
                    LightMoth.draw(pose, buffer, Math.cos(w + 0.9D), 0.8D, Math.sin(w + 0.9D), (float) (1.1D * MothLight.clamp((1.0D - k) * 3.0D)), ticks * 1.3D + i);
                    pose.popPose();
                }
            }
            pose.popPose();
        }
    }

    private static final class Moon extends Prop<MothMoonEntity> {

        private static final float MOON_SIZE = 2.1F;
        /** 제단은 도안의 두 배 크기로 놓고, 다 가라앉으면 그리지 않습니다. */
        private static final float ALTAR_SIZE = 2.0F;
        private static final double ALTAR_GONE = 5.75D;

        private final Map<MothMoonEntity, Piece> altars = new WeakHashMap<>();

        Moon(EntityRendererProvider.Context context) {
            super(context, "moth_moon");
        }

        @Override
        public void render(MothMoonEntity moon, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float ticks = moon.tickCount + partialTick;
            double a = ticks / 20.0D;
            float turn = 180.0F - moon.getYRot();
            Piece piece = piece(moon, "rise");
            if (a >= MoonShow.GONE) piece.play("scatter", false);
            else if (a >= 0.8D) piece.play("hang", true);
            piece.pose(ticks);
            pose.pushPose();
            pose.mulPose(Vector3f.YP.rotationDegrees(turn));
            if (a < ALTAR_GONE) {
                Piece altar = this.altars.computeIfAbsent(moon, key -> new Piece("moth_altar", "show", false));
                altar.pose(ticks);
                pose.pushPose();
                pose.scale(ALTAR_SIZE, ALTAR_SIZE, ALTAR_SIZE);
                altar.draw(pose, buffer, LightTexture.pack(Math.max(9, LightTexture.block(light)), LightTexture.sky(light)), bone -> true, null);
                altar.drawGlow(pose, buffer, bone -> true);
                pose.popPose();
            }
            if (a < MoonShow.GONE + 0.6D) {
                pose.pushPose();
                pose.translate(0.0D, (MoonShow.HIGH - 12.0D * MOON_SIZE) / 16.0D, 0.0D);
                pose.scale(MOON_SIZE, MOON_SIZE, MOON_SIZE);
                piece.draw(pose, buffer, LightTexture.FULL_BRIGHT, bone -> true, null);
                piece.drawGlow(pose, buffer, bone -> true);
                pose.popPose();
            }
            LightMoth.ready(moon.level.getGameTime() % 240000L + partialTick);
            for (int i = 0; i < MoonShow.MOTHS; i++) {
                double[] at = MoonShow.moth(i, a);
                if (at == null) continue;
                double[] next = MoonShow.moth(i, a + 0.03D);
                if (next == null) next = at;
                pose.pushPose();
                pose.translate(at[0] / 16.0D, at[1] / 16.0D, at[2] / 16.0D);
                LightMoth.draw(pose, buffer, next[0] - at[0], next[1] - at[1], next[2] - at[2], (float) at[3], a * 26.0D + i);
                pose.popPose();
            }
            pose.popPose();
            MothLight.add(pose, moon.getPosition(partialTick), turn, 1.0F, sheet -> MoonShow.paint(sheet, a));
        }
    }

    private static final class Powder extends Prop<MothPowderEntity> {

        Powder(EntityRendererProvider.Context context) {
            super(context, "moth_witch");
        }

        @Override
        public void render(MothPowderEntity powder, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            double t = (powder.tickCount + partialTick) / 20.0D;
            MothLight.add(pose, powder.getPosition(partialTick), 180.0F - powder.getYRot(), 1.0F, sheet -> PowderShow.paint(sheet, t));
        }
    }

    private static final class Dream extends Prop<MothDreamEntity> {

        Dream(EntityRendererProvider.Context context) {
            super(context, "moth_witch");
        }

        @Override
        public void render(MothDreamEntity dream, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            Entity host = dream.host();
            if (host == null) return;
            float ticks = dream.tickCount + partialTick;
            double on = MothLight.clamp(ticks / 12.0D) * (1.0D - MothLight.ease((ticks - dream.endAt()) / MothDreamEntity.FADE_TICKS));
            // 잠든 몸을 끊김 없이 따라갑니다
            Vec3 here = dream.getPosition(partialTick), there = host.getPosition(partialTick);
            pose.pushPose();
            pose.translate(there.x - here.x, there.y - here.y, there.z - here.z);
            double head = host.getBbHeight() * 16.0D - 4.0D, wide = Math.max(1.0D, host.getBbWidth() / 0.9D);
            MothLight.add(pose, there, 0.0F, 1.0F, sheet -> PowderShow.dream(sheet, ticks / 20.0D, on, head, wide, dream.getId()));
            pose.popPose();
        }
    }
}
