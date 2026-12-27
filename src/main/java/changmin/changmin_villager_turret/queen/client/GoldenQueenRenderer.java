package changmin.changmin_villager_turret.queen.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.queen.CoinRain;
import changmin.changmin_villager_turret.queen.GoldenQueenEntity;
import changmin.changmin_villager_turret.screens.client.window.TurretWindow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.core.IAnimatableModel;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.geo.render.built.GeoBone;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/** 황금 여왕과 여왕이 탄 탈것, 떨어지는 금화 */
class GoldenQueenRenderer extends EntityRenderer<GoldenQueenEntity> {

    private static final float BAR_WIDTH = 50.0F;
    /** 앉는 자리: 탈것의 frame 뼈 자리에서 아래로 11칸(32칸 = 1블록) */
    private static final double SEAT = -11.0D / 16.0D;
    /** 도안의 발이나 바퀴가 미끄러지지 않는 속도(칸/틱). 걷기, 돌진 */
    private static final double[] CARRIAGE_PACE = {38.0D / 32.0D / 20.0D, 180.0D / 32.0D / 20.0D};
    private static final double[] PALANQUIN_PACE = {34.0D / 32.0D / 20.0D, 130.0D / 32.0D / 20.0D};
    /** 마차는 이만큼 부푼 뒤에 여왕을 태웁니다. */
    private static final float BOARD_TICKS = 20.0F;
    /** 쓰러진 뒤 금화가 쏟아지기 시작하는 때(틱) */
    private static final float SPILL_TICKS = 14.0F;

    /** 여왕 한 명마다 화면에서 기억하는 것 */
    private static final class Show {
        @Nullable Piece mount;
        int mountKind;
        double clock;
        double last = -1.0D;
        float steer;
        float yaw;
        @Nullable Piece spill;
    }

    private final Map<GoldenQueenEntity, Show> shows = new WeakHashMap<>();
    private final Body body;
    private final Piece coin = new Piece("queen_coin", "idle", true);

    GoldenQueenRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.body = new Body(context);
        // 이 렌더러는 GeckoLib 렌더러가 아니어서, 동작을 찾을 모델을 직접 알려 줍니다.
        AnimationController.addModelFetcher(animatable -> animatable instanceof GoldenQueenEntity ? (IAnimatableModel) this.body.getGeoModelProvider() : null);
        BoneMesh.clear();
    }

    @Override
    public ResourceLocation getTextureLocation(GoldenQueenEntity queen) {
        return this.body.getTextureLocation(queen);
    }

    @Override
    public void render(GoldenQueenEntity queen, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        boolean inWindow = TurretWindow.isDrawingModel();
        Show show = this.shows.computeIfAbsent(queen, key -> new Show());
        this.shadowRadius = queen.isRiding() ? 1.4F : new float[]{0.55F, 0.75F, 1.3F, 1.45F}[queen.tier()] * (queen.isAwake() ? 0.6F : 1.0F);
        pose.pushPose();
        if (inWindow && queen.isRiding()) pose.scale(0.65F, 0.65F, 0.65F);
        else if (inWindow && (queen.isAwake() || queen.tier() == 3)) pose.scale(0.72F, 0.72F, 0.72F);
        if (queen.isRiding() && !queen.isDeadOrDying()) {
            drawRiding(queen, show, yaw, partialTick, pose, buffer, light);
        } else {
            show.mount = null;
            this.body.seated = false;
            this.body.render(queen, yaw, partialTick, pose, buffer, light);
        }
        pose.popPose();
        if (!inWindow) {
            drawSpill(queen, show, partialTick, pose, buffer, light);
            drawRain(queen, partialTick, pose, buffer);
        }
        super.render(queen, yaw, partialTick, pose, buffer, light);
    }

    // ── 탈것 ──

    private void drawRiding(GoldenQueenEntity queen, Show show, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        boolean carriage = queen.mount() == GoldenQueenEntity.CARRIAGE;
        if (show.mount == null || show.mountKind != queen.mount()) {
            show.mount = new Piece(carriage ? "queen_carriage" : "queen_palanquin", "idle", true);
            show.mountKind = queen.mount();
        }
        float bodyYaw = Mth.rotLerp(partialTick, queen.yBodyRotO, queen.yBodyRot);
        float pace = queen.pace(partialTick);
        double speed = 1.0D;
        switch (queen.ride()) {
            case APPEAR -> show.mount.play("appear", false);
            case RAM -> show.mount.play("ram", false);
            case CHARGE -> {
                show.mount.play("charge", true);
                speed = Mth.clamp(pace / (carriage ? CARRIAGE_PACE : PALANQUIN_PACE)[1], 0.6D, 1.8D);
            }
            default -> {
                boolean moving = pace > 0.02F;
                show.mount.play(moving ? "walk" : "idle", true);
                if (moving) speed = Mth.clamp(pace / (carriage ? CARRIAGE_PACE : PALANQUIN_PACE)[0], 0.5D, 2.6D);
            }
        }
        advance(queen, show, partialTick, speed, bodyYaw);
        show.mount.pose(show.clock);
        // 앞바퀴와 말을 도는 쪽으로 틉니다
        GeoBone team = carriage ? show.mount.bone("team") : null;
        if (team != null) team.setRotationY(team.getRotationY() + show.steer * Mth.DEG_TO_RAD);

        pose.pushPose();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - bodyYaw));
        int tier = queen.tier();
        PoseStack seat = new PoseStack();
        show.mount.draw(pose, buffer, light, bone -> Wardrobe.mount(bone, tier), (bone, at) -> {
            if (!bone.name.equals("frame")) return;
            seat.last().pose().load(at.last().pose());
            seat.last().normal().load(at.last().normal());
            seat.translate(bone.rotationPointX / 16.0D, bone.rotationPointY / 16.0D + SEAT, bone.rotationPointZ / 16.0D);
        });
        if (carriage) show.mount.drawGlow(pose, buffer, bone -> bone.name.equals("fig") || bone.name.equals("frame") || bone.name.equals("shell") || bone.name.startsWith("lamp"));
        pose.popPose();

        if (carriage && queen.ride() == GoldenQueenEntity.Ride.APPEAR && queen.rideTicks(partialTick) < BOARD_TICKS) return;
        seat.scale(1.0F / Piece.MODEL_SCALE, 1.0F / Piece.MODEL_SCALE, 1.0F / Piece.MODEL_SCALE);
        this.body.seated = true;
        this.body.render(queen, yaw, partialTick, seat, buffer, light);
        this.body.seated = false;
    }

    /** 화면이 흐른 만큼 탈것의 시간을 보냅니다. 속도가 바뀌어도 발걸음이 튀지 않습니다. */
    private static void advance(GoldenQueenEntity queen, Show show, float partialTick, double speed, float bodyYaw) {
        double now = queen.tickCount + partialTick;
        double passed = show.last < 0.0D ? 0.0D : Mth.clamp(now - show.last, 0.0D, 5.0D);
        if (passed > 0.0D) {
            float turned = Mth.wrapDegrees(bodyYaw - show.yaw) / (float) passed;
            show.steer += (Mth.clamp(-turned * 4.0F, -32.0F, 32.0F) - show.steer) * Math.min(1.0F, (float) passed * 0.2F);
        }
        show.yaw = bodyYaw;
        show.clock += passed * speed;
        show.last = now;
    }

    // ── 금화 ──

    private void drawSpill(GoldenQueenEntity queen, Show show, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float ticks = queen.deathTime + partialTick - SPILL_TICKS;
        if (!queen.isDeadOrDying() || ticks < 0.0F) return;
        if (show.spill == null) show.spill = new Piece("queen_spill", "spill", false);
        show.spill.pose(ticks);
        pose.pushPose();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - queen.yBodyRot));
        show.spill.draw(pose, buffer, light, bone -> true, null);
        pose.popPose();
    }

    private void drawRain(GoldenQueenEntity queen, float partialTick, PoseStack pose, MultiBufferSource buffer) {
        if (queen.rain().coins().isEmpty()) return;
        Vec3 here = queen.getPosition(partialTick);
        this.coin.pose(0.0D);
        for (CoinRain.Coin coin : queen.rain().coins()) {
            double x = Mth.lerp(partialTick, coin.xo, coin.x), y = Mth.lerp(partialTick, coin.yo, coin.y), z = Mth.lerp(partialTick, coin.zo, coin.z);
            float size = coin.size(partialTick);
            if (size <= 0.0F) continue;
            pose.pushPose();
            pose.translate(x - here.x, y - here.y + (coin.isResting() ? 0.04D : 0.0D), z - here.z);
            pose.mulPose(Vector3f.YP.rotationDegrees(coin.yaw));
            pose.mulPose(Vector3f.XP.rotationDegrees(coin.roll(partialTick)));
            pose.scale(size, size, size);
            pose.translate(0.0D, -2.5D / 16.0D, 0.0D); // 금화의 한가운데를 축으로
            this.coin.draw(pose, buffer, LevelRenderer.getLightColor(queen.level, new BlockPos(x, y + 0.2D, z)), bone -> true, null);
            pose.popPose();
        }
    }

    // ── 이름표 ──

    @Override
    protected boolean shouldShowName(GoldenQueenEntity queen) {
        return queen.isAlive();
    }

    @Override
    protected void renderNameTag(GoldenQueenEntity queen, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(queen) > 4096.0D) return;
        pose.pushPose();
        double top = queen.isRiding() ? 4.5D : queen.getBbHeight() + (queen.isAwake() ? 0.9D : 1.15D);
        pose.translate(0.0D, top, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        if (TurretUpgradeHint.canUpgrade(queen)) line(TurretUpgradeHint.STAR, -42.0F, TurretUpgradeHint.STAR_COLOR, pose, buffer, light);
        line(queen.getType().getDescription(), -32.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("Lv. %d (%d/%d)", queen.getTurretLevel(), (int) queen.getHealth(), (int) queen.getMaxHealth())), -22.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("XP: %d/%d", queen.getXp(), queen.getNeededXp())), -12.0F, -1, pose, buffer, light);
        float health = queen.getHealth() / queen.getMaxHealth();
        bar(2.0F, health, health < 0.25F ? 0xFF0000 : health < 0.5F ? 0xFFFF00 : 0x00FF00, pose, buffer);
        bar(7.0F, queen.getXp() / (float) queen.getNeededXp(), 0xFFC02E, pose, buffer);
        pose.popPose();
    }

    private void line(Component text, float y, int color, PoseStack pose, MultiBufferSource buffer, int light) {
        Font font = this.getFont();
        font.drawInBatch(text, -font.width(text) / 2.0F, y, color, false, pose.last().pose(), buffer, false, 0, light);
    }

    private static void bar(float y, float filled, int color, PoseStack pose, MultiBufferSource buffer) {
        quad(y, BAR_WIDTH, 0x80505050, pose, buffer);
        quad(y, BAR_WIDTH * Mth.clamp(filled, 0.0F, 1.0F), 0xFF000000 | color, pose, buffer);
    }

    private static void quad(float y, float width, int color, PoseStack pose, MultiBufferSource buffer) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.lightning());
        Matrix4f matrix = pose.last().pose();
        float x = -BAR_WIDTH / 2.0F;
        consumer.vertex(matrix, x, y + 3.0F, 0.0F).color(color).endVertex();
        consumer.vertex(matrix, x + width, y + 3.0F, 0.0F).color(color).endVertex();
        consumer.vertex(matrix, x + width, y, 0.0F).color(color).endVertex();
        consumer.vertex(matrix, x, y, 0.0F).color(color).endVertex();
    }

    /** 여왕의 몸 */
    private static final class Body extends UnitGeoRenderer<GoldenQueenEntity> {

        private static final ResourceLocation[] DRESSES = new ResourceLocation[4];

        static {
            for (int i = 0; i < DRESSES.length; i++) {
                DRESSES[i] = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/golden_queen" + (i == 0 ? "" : "_" + i) + ".png");
            }
        }

        /** 탈것에 앉아 있어, 이미 탈것의 자리에 맞춰 둔 자세로 그리는지 */
        boolean seated;

        Body(EntityRendererProvider.Context context) {
            super(context, "golden_queen", 0.0F);
            this.layerRenderers.clear(); // 빛나는 픽셀이 없습니다
        }

        @Override
        public ResourceLocation getTextureLocation(GoldenQueenEntity queen) {
            return DRESSES[queen.tier()];
        }

        @Override
        public boolean shouldShowName(GoldenQueenEntity queen) {
            return false;
        }

        @Override
        protected void applyRotations(GoldenQueenEntity queen, PoseStack pose, float age, float bodyYaw, float partialTick) {
            if (this.seated) return;
            super.applyRotations(queen, pose, age, bodyYaw, partialTick);
            if (!queen.isFlying() || queen.isDeadOrDying()) return;
            // 솟구치거나 내려갈 때 몸을 기울이고, 도는 쪽으로 눕습니다
            float pace = queen.pace(partialTick);
            float rise = pace < 0.03F ? 0.0F : (float) Mth.clamp((queen.getY() - queen.yo) / Math.max(0.12F, pace), -0.7D, 0.7D);
            float turn = Mth.clamp(Mth.wrapDegrees(queen.yBodyRot - queen.yBodyRotO), -12.0F, 12.0F);
            float tilt = Mth.clamp(pace / 0.3F, 0.0F, 1.0F);
            pose.translate(0.0D, 2.2D, 0.0D);
            pose.mulPose(Vector3f.XP.rotationDegrees(rise * 26.0F * tilt));
            pose.mulPose(Vector3f.ZP.rotationDegrees(turn * 1.6F * tilt));
            pose.translate(0.0D, -2.2D, 0.0D);
        }

        @Override
        public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
            GoldenQueenEntity queen = this.animatable;
            Piece.walk(bone, pose, out, light, overlay, each -> Wardrobe.queen(each, queen), null);
        }
    }
}
