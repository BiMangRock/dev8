package changmin.changmin_villager_turret.roulette.client;

import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.scene.Pour;
import changmin.changmin_villager_turret.roulette.scene.RouletteProp;
import changmin.changmin_villager_turret.roulette.scene.RouletteProp.Role;
import changmin.changmin_villager_turret.roulette.scene.StampMove;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.Arrays;
import java.util.List;

/**
 * 룰렛 장면의 물건들. 바퀴의 칸과 카드의 그림은 모델에 굽지 않았으므로 뼈의 자리에 맞춰 얹습니다.
 * 숫자의 단위는 모델과 같은 16칸 = 1블록입니다.
 */
public class PropRenderer extends FlyingGeoRenderer<RouletteProp> {

    private static long sceneSeen;

    /** 밤에도 카드와 글씨가 읽히도록 스스로 내는 빛 */
    private static final int MIN_LIGHT = 12;
    private static final int CELLS = 12;
    private static final float CELL_RADIUS = 13.7F;
    private static final float CELL_DEPTH = 2.05F;
    private static final float CELL_SIZE = 0.4F;
    private static final float HUB = 30.0F;
    private static final float CARD_ICON_Y = 12.05F;
    private static final float CARD_ICON_SIZE = 0.41F;
    private static final float CARD_TEXT_Y = 5.75F;
    private static final float CARD_TEXT_WIDTH = 9.4F;
    private static final int EASY_INK = 0xFF4A1420;
    private static final int HARD_INK = 0xFFFFE3A6;

    /** 그림을 얹을 뼈의 자리 */
    private PoseStack.Pose holder;
    private String holderName = "";

    PropRenderer(EntityRendererProvider.Context context) {
        super(context, RouletteProp::model, 1.0F);
    }

    @Override public float getWidthScale(RouletteProp prop) { return Math.max(0.01F, prop.size(Minecraft.getInstance().getFrameTime())); }
    @Override public float getHeightScale(RouletteProp prop) { return this.getWidthScale(prop); }

    @Override
    public void render(RouletteProp prop, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int worldLight) {
        // 막 나타나 아직 무엇인지 전해지지 않은 순간
        if (prop.model().isEmpty()) return;
        int light = LightTexture.pack(Math.max(MIN_LIGHT, LightTexture.block(worldLight)), LightTexture.sky(worldLight));
        Role role = prop.role();
        pose.pushPose();
        if (role == Role.GIFT && !prop.item().isEmpty()) {
            this.item(prop, partialTick, pose, buffers, light);
        } else if (role == Role.ICON) {
            this.icon(prop, partialTick, pose, buffers, light);
        } else {
            if (role == Role.STAMP) this.press(prop, partialTick, pose);
            this.holder = null;
            this.holderName = role == Role.WHEEL ? "spin" : role == Role.CARD ? "card" : "";
            super.render(prop, yaw, partialTick, pose, buffers, light);
            if (this.holder != null) {
                pose.pushPose();
                pose.last().pose().load(this.holder.pose());
                pose.last().normal().load(this.holder.normal());
                if (role == Role.WHEEL) this.cells(prop, pose, buffers, light);
                else this.card(prop, pose, buffers, light);
                pose.popPose();
            }
        }
        pose.popPose();
        if (role == Role.COFFER || role == Role.WHEEL && !prop.extra().getBoolean("Duel")) sceneSeen = Util.getMillis();
        if (role == Role.WHEEL) this.pour(prop, partialTick, pose, buffers);
        if (!prop.label().getString().isEmpty() && prop.size(partialTick) > 0.5F) this.label(prop, partialTick, pose, buffers);
    }

    @Override
    public void render(GeoModel model, RouletteProp prop, float partialTick, RenderType type, PoseStack pose, MultiBufferSource buffer,
                       VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
        if (prop.role() == Role.WHEEL) this.turn(model, prop, partialTick);
        if (prop.role() == Role.CARD) {
            int grade = prop.extra().getInt("Grade");
            for (int i = 0; i < 3; i++) {
                boolean hidden = i >= grade;
                model.getBone("pip" + i).ifPresent(pip -> pip.setHidden(hidden, hidden));
            }
        }
        super.render(model, prop, partialTick, type, pose, buffer, consumer, light, overlay, red, green, blue, alpha);
    }

    @Override
    public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
        if (this.holder == null && bone.getName().equals(this.holderName)) {
            pose.pushPose();
            RenderUtils.prepMatrixForBone(pose, bone);
            this.holder = pose.last();
            pose.popPose();
        }
        super.renderRecursively(bone, pose, consumer, light, overlay, red, green, blue, alpha);
    }

    // ── 도장 ──

    /** 날아올라 눕고, 쾅쾅 찍고, 물러나며 사라집니다. 때는 서버의 소리와 같습니다. */
    private void press(RouletteProp prop, float partialTick, PoseStack pose) {
        CompoundTag extra = prop.extra();
        int stamps = extra.getInt("Press");
        if (stamps == 0) return;
        float t = prop.extraSeconds(partialTick);
        float end = (float) StampMove.end(stamps);
        float step = (float) StampMove.step(stamps);
        float up = ease(0.0F, 0.5F, t);
        float far;
        if (t < StampMove.FIRST) far = 34.0F + 26.0F * ease(0.5F, 0.92F, t) - 57.0F * Mth.square(Mth.clamp((t - 0.95F) / 0.15F, 0.0F, 1.0F));
        else if (t < end) far = 3.0F + (t < StampMove.FIRST + 0.28D ? 12.0F * Mth.sin(Mth.PI * (float) (t - StampMove.FIRST) / 0.28F)
                : 13.0F * Mth.abs(Mth.sin(Mth.PI * (float) (t - StampMove.FIRST - 0.28D) / step)));
        else far = 3.0F + 40.0F * ease(end + 0.25F, end + 0.7F, t);
        // far는 보는 사람 쪽으로 떨어진 거리 (도안의 32칸 = 1블록)
        float yaw = 270.0F - prop.getYRot();
        float back = far / 32.0F;
        pose.translate((extra.getDouble("X") - Mth.sin(yaw * Mth.DEG_TO_RAD) * back) * up,
                extra.getDouble("Y") * up + Mth.sin(up * Mth.PI) * 0.375D, (extra.getDouble("Z") + Mth.cos(yaw * Mth.DEG_TO_RAD) * back) * up);
        float gone = Math.max(0.01F, 1.0F - ease(end + 0.55F, end + 0.8F, t));
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - yaw));
        pose.mulPose(Vector3f.XP.rotationDegrees(-90.0F * up));
        pose.mulPose(Vector3f.YP.rotationDegrees(yaw - 180.0F));
        pose.scale(gone, gone, gone);
    }

    private static float ease(float from, float to, float t) {
        float u = Mth.clamp((t - from) / (to - from), 0.0F, 1.0F);
        return u * u * (3.0F - 2.0F * u);
    }

    // ── 바퀴 ──

    /** 지금 각도(도). 서버가 정한 칸에서 멈춥니다. */
    private static float angle(RouletteProp prop, float t) {
        CompoundTag extra = prop.extra();
        double seconds = extra.getDouble("Seconds");
        double from = extra.getDouble("From");
        if (seconds < 0.0D) return (float) (from + (extra.getBoolean("Side") ? 1 : -1) * 420.0D * t);
        if (seconds == 0.0D) return (float) from;
        double u = Mth.clamp(t / seconds, 0.0D, 1.0D);
        return (float) (from + (extra.getDouble("To") - from) * (1.0D - Math.pow(1.0D - u, 3.0D)));
    }

    private void turn(GeoModel model, RouletteProp prop, float partialTick) {
        float t = prop.extraSeconds(partialTick);
        float angle = angle(prop, t);
        float speed = Math.abs(angle(prop, t + 0.02F) - angle) / 0.02F;
        model.getBone("spin").ifPresent(spin -> spin.setRotationZ(angle * Mth.DEG_TO_RAD));
        model.getBone("pointer").ifPresent(pointer -> pointer.setRotationZ(
                Math.min(0.2F, speed / 1400.0F) * (0.5F + 0.5F * Mth.abs(Mth.sin(angle * Mth.DEG_TO_RAD * CELLS)))));
    }

    /** 두 면의 칸 열두 개씩. 칸은 맨 위부터 시계 방향입니다. */
    private void cells(RouletteProp prop, PoseStack pose, MultiBufferSource buffers, int light) {
        for (int side = 0; side < 2; side++) {
            boolean good = side == 1;
            int[] cells = prop.extra().getIntArray(good ? "Good" : "Bad");
            for (int i = 0; i < cells.length; i++) {
                float a = i * Mth.TWO_PI / CELLS;
                pose.pushPose();
                pose.translate((good ? 1 : -1) * Mth.sin(a) * CELL_RADIUS / 16.0F, (HUB + Mth.cos(a) * CELL_RADIUS) / 16.0F, (good ? CELL_DEPTH : -CELL_DEPTH) / 16.0F);
                pose.mulPose(Vector3f.ZP.rotation(good ? -a : a));
                if (!good) pose.mulPose(Vector3f.YP.rotationDegrees(180.0F));
                pose.scale(CELL_SIZE, CELL_SIZE, CELL_SIZE);
                FxModels.draw(Fx.byId(cells[i]), pose, buffers, light);
                pose.popPose();
            }
        }
    }

    /** 걸린 것이 많을 때 바퀴에서 하나씩 날아와 앞에 줄을 섭니다. */
    private void pour(RouletteProp prop, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        int[] icons = prop.extra().getIntArray("Pour");
        if (icons.length == 0) return;
        float t = prop.extraSeconds(partialTick);
        double step = Pour.step(icons.length);
        double cell = Pour.cell(icons.length);
        pose.pushPose();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - (270.0F - prop.getYRot())));
        for (int i = 0; i < icons.length; i++) {
            float own = (float) (t - Pour.START - i * step);
            if (own < 0.0F) break;
            float u = ease(0.0F, 0.45F, own);
            double x = Pour.x(icons.length, i) * u;
            double y = Mth.lerp(u, 102.0D, Pour.y(icons.length, i));
            double z = Mth.lerp(u, -22.0D, -64.0D) - Mth.sin(u * Mth.PI) * 26.0D;
            float size = (float) (cell / 32.0D * 0.86D) * (0.5F + 0.5F * u + 0.35F * Mth.sin(u * Mth.PI));
            pose.pushPose();
            pose.translate(x / 32.0D, y / 32.0D, z / 32.0D);
            pose.mulPose(Vector3f.YP.rotation(Mth.PI + (1.0F - u) * 5.0F + 0.12F * Mth.sin(t * 2.0F + i)));
            pose.scale(size, size, size);
            FxModels.draw(Fx.byId(icons[i]), pose, buffers, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        pose.popPose();
    }

    // ── 카드 ──

    private void card(RouletteProp prop, PoseStack pose, MultiBufferSource buffers, int light) {
        CompoundTag extra = prop.extra();
        Fx fx = Fx.byId(extra.getInt("Fx"));
        pose.pushPose();
        pose.translate(0.0D, CARD_ICON_Y / 16.0D, -0.95D / 16.0D);
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F));
        pose.scale(CARD_ICON_SIZE, CARD_ICON_SIZE, CARD_ICON_SIZE);
        FxModels.draw(fx, pose, buffers, light);
        pose.popPose();
        if (extra.getBoolean("Double")) {
            pose.pushPose();
            pose.translate(-4.5D / 16.0D, 16.0D / 16.0D, -1.7D / 16.0D);
            pose.mulPose(Vector3f.YP.rotationDegrees(180.0F));
            pose.mulPose(Vector3f.ZP.rotation(-0.2F));
            pose.scale(0.31F, 0.31F, 0.31F);
            FxModels.draw(Fx.DOUBLE_UP, pose, buffers, light);
            pose.popPose();
        }
        Component name = extra.getBoolean("Hide") ? new TextComponent("???") : fx.title();
        this.cardName(name, extra.getBoolean("Hard") ? HARD_INK : EASY_INK, pose, buffers, light);
    }

    /** 이름은 카드 너비에 맞춰 한두 줄로 */
    private void cardName(Component name, int color, PoseStack pose, MultiBufferSource buffers, int light) {
        Font font = Minecraft.getInstance().font;
        int width = font.width(name);
        List<FormattedCharSequence> lines = width > 52 ? font.split(name, Math.max(longest(font, name), width / 2 + 12)) : List.of(name.getVisualOrderText());
        int widest = lines.stream().mapToInt(font::width).max().orElse(1);
        float scale = Math.min(0.19F, CARD_TEXT_WIDTH / widest) / 16.0F;
        if (lines.size() > 1) scale = Math.min(scale, 0.175F / 16.0F);
        pose.pushPose();
        pose.translate(0.0D, CARD_TEXT_Y / 16.0D, -0.72D / 16.0D);
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F));
        pose.scale(scale, -scale, scale);
        float y = -lines.size() * 4.5F;
        for (FormattedCharSequence line : lines) {
            font.drawInBatch(line, -font.width(line) / 2.0F, y, color, false, pose.last().pose(), buffers, false, 0, light);
            y += 9.5F;
        }
        pose.popPose();
    }

    /** 가장 긴 낱말의 너비. 낱말이 가운데에서 끊기지 않게 합니다. */
    private static int longest(Font font, Component name) {
        return Arrays.stream(name.getString().split(" ")).mapToInt(font::width).max().orElse(0) + 2;
    }

    // ── 보상과 그림 ──

    private void item(RouletteProp prop, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = prop.tickCount + partialTick;
        float size = prop.size(partialTick);
        pose.translate(0.0D, 0.35D * size + Mth.sin(t * 0.08F) * 0.04D, 0.0D);
        pose.mulPose(Vector3f.YP.rotationDegrees(t * 3.0F));
        pose.scale(size * 1.1F, size * 1.1F, size * 1.1F);
        Minecraft.getInstance().getItemRenderer().renderStatic(prop.item(), ItemTransforms.TransformType.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, prop.getId());
    }

    private void icon(RouletteProp prop, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.mulPose(Vector3f.YP.rotationDegrees(-(270.0F - prop.getYRot())));
        float size = prop.size(partialTick) * 0.75F;
        pose.translate(0.0D, Mth.sin((prop.tickCount + partialTick) * 0.15F) * 0.05D, 0.0D);
        pose.scale(size, size, size);
        FxModels.draw(Fx.byId(prop.extra().getInt("Fx")), pose, buffers, LightTexture.FULL_BRIGHT);
    }

    /** 룰렛이나 악마의 궤짝을 보고 있는지. 카드와 보상을 가리지 않도록 위쪽 판이 비켜 줍니다. */
    public static boolean isSceneSeen() {
        return Util.getMillis() - sceneSeen < 300L;
    }

    // ── 이름표 ──

    private void label(RouletteProp prop, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        Font font = Minecraft.getInstance().font;
        double up = switch (prop.role()) {
            case DEVIL -> 1.95D;
            case STAMP -> 1.25D;
            case COFFER -> 1.75D;
            case GIFT -> -0.12D;
            default -> prop.getBbHeight() + 0.3D;
        };
        pose.pushPose();
        pose.translate(0.0D, up, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        float scale = prop.role() == Role.GIFT ? 0.0165F : 0.018F;
        if (prop.role() == Role.GIFT) pose.translate(0.0D, 0.0D, 0.25D);
        pose.scale(-scale, -scale, scale);
        String[] lines = prop.label().getString().split("\n");
        for (int i = 0; i < lines.length; i++) {
            float x = -font.width(lines[i]) / 2.0F;
            int color = prop.label().getStyle().getColor() == null || i > 0 ? 0xFFFFFFFF : 0xFF000000 | prop.label().getStyle().getColor().getValue();
            font.drawInBatch(lines[i], x, i * 10.0F, color, false, pose.last().pose(), buffers, false, 0x90180C12, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }
}
