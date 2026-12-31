package changmin.changmin_villager_turret.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.screens.client.PlatePainter;
import changmin.changmin_villager_turret.signs.client.LandingArt;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * 터렛 머리 위의 나무 명패. 평소에는 얇은 체력 막대만 보이고, 십자선으로 쳐다보거나 방금 놓은 터렛만 이름과 레벨이 적힌 명패를 겁니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class TurretPlate {

    private static final String TAG = "changmin_villager_turret.plate.skill.";
    private static final double SHOWN = 64.0D, GAZE = 32.0D;
    /** 머리와 명패 사이(블록) */
    private static final float GAP = 0.24F;
    private static final int GOLD = 0xFFC53A, WOOD_INK = 0x3B2412, CREAM = 0xFFF2CF, EXPERIENCE = 0x33CCFF;

    /** 다시 쓸 때까지 기다리는 기술: 옆에 적을 말, 찬 정도(0~1), 색 */
    public record Skill(String text, float filled, int color) {

        public static Skill ready(int color) {
            return new Skill(I18n.get(TAG + "ready"), 1.0F, color);
        }

        public static Skill storm(float filled, int color) {
            return new Skill(I18n.get(TAG + "storm"), filled, color);
        }

        /** left는 남은 틱 */
        public static Skill waiting(int left, float filled, int color) {
            return new Skill(I18n.get(TAG + "seconds", Mth.ceil(left / 20.0F)), filled, color);
        }
    }

    private static int gazed = -1, gazedFor;

    private TurretPlate() {}

    // ───────────────────── 쳐다보는 터렛 ─────────────────────

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        int now = find(Minecraft.getInstance());
        gazedFor = now == gazed ? gazedFor + 1 : 0;
        gazed = now;
    }

    private static int find(Minecraft minecraft) {
        Entity viewer = minecraft.getCameraEntity();
        if (viewer == null || minecraft.level == null) return -1;
        Vec3 from = viewer.getEyePosition(), to = from.add(viewer.getViewVector(1.0F).scale(GAZE));
        HitResult wall = minecraft.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
        double nearest = wall.getType() == HitResult.Type.MISS ? GAZE * GAZE : from.distanceToSqr(wall.getLocation());
        int found = -1;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (!(entity instanceof AbstractTurretEntity) || !entity.isAlive()) continue;
            // 모자와 막대까지 쳐다본 것으로 칩니다
            AABB body = entity.getBoundingBox().inflate(0.12D).expandTowards(0.0D, 0.5D, 0.0D);
            Vec3 hit = body.contains(from) ? from : body.clip(from, to).orElse(null);
            if (hit == null || from.distanceToSqr(hit) >= nearest) continue;
            nearest = from.distanceToSqr(hit);
            found = entity.getId();
        }
        return found;
    }

    // ───────────────────── 그리기 ─────────────────────

    private static int healthColor(float health) {
        return health < 0.25F ? 0xE0483D : health < 0.5F ? 0xE9B72E : 0x46C552;
    }

    public static void draw(AbstractTurretEntity turret, float height, EntityRenderDispatcher dispatcher, Font font, PoseStack pose, MultiBufferSource buffers) {
        draw(turret, height, dispatcher, font, pose, buffers, null, false);
    }

    /** shielded면 도발하는 동안의 금빛 체력 */
    public static void draw(AbstractTurretEntity turret, float height, EntityRenderDispatcher dispatcher, Font font, PoseStack pose, MultiBufferSource buffers,
                            @Nullable Skill skill, boolean shielded) {
        if (dispatcher.distanceToSqr(turret) > SHOWN * SHOWN || changmin.changmin_villager_turret.roulette.Live.has(net.minecraft.client.Minecraft.getInstance().player, changmin.changmin_villager_turret.roulette.Fx.ALL_A_DREAM)) return;
        float health = Mth.clamp(turret.getHealth() / turret.getMaxHealth(), 0.0F, 1.0F);
        int color = shielded ? 0xFFBB00 : healthColor(health);
        pose.pushPose();
        pose.translate(0.0D, height + GAP, 0.0D);
        pose.mulPose(dispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        int top = -4;
        boolean fresh = LandingArt.isFresh(turret);
        if (fresh || turret.getId() == gazed) {
            float grow = fresh ? 1.0F : Mth.clamp((gazedFor + Minecraft.getInstance().getFrameTime()) / 3.0F, 0.0F, 1.0F);
            float size = 0.55F + 0.45F * grow * (2.0F - grow);
            pose.scale(size, size, 1.0F);
            // 이웃한 터렛의 막대에 가리지 않게 앞으로 당깁니다
            pose.translate(0.0D, -2.0D, -14.0D);
            top = board(new PlatePainter(pose, buffers, font), font, turret, health, color, skill);
        } else new PlatePainter(pose, buffers, font).bar(-15, -4, 30, health, color);
        if (TurretUpgradeHint.canUpgrade(turret)) {
            String star = TurretUpgradeHint.STAR.getString();
            new PlatePainter(pose, buffers, font).text(star, -font.width(star) / 2.0F, top - 10, TurretUpgradeHint.STAR_COLOR & 0xFFFFFF);
        }
        pose.popPose();
    }

    /** 명패를 그리고 맨 위의 자리를 돌려줍니다. */
    private static int board(PlatePainter plate, Font font, AbstractTurretEntity turret, float health, int color, @Nullable Skill skill) {
        String name = turret.getType().getDescription().getString(), level = "Lv." + turret.getTurretLevel();
        String life = String.format(Locale.ROOT, "%d/%d", Mth.ceil(turret.getHealth()), (int) turret.getMaxHealth());
        int chip = font.width(level) + 6, width = Math.max(108, font.width(name) + 20), tall = skill == null ? 39 : 50, left = -width / 2, top = -tall;
        plate.board(left, top, width, tall);
        plate.text(name, left + (width - font.width(name)) / 2.0F, top + 6, CREAM);

        plate.fill(left + 6, top + 18, chip, 15, 1, WOOD_INK);
        plate.fill(left + 7, top + 19, chip - 2, 13, 2, GOLD);
        plate.print(level, left + 9, top + 22, 3, WOOD_INK);

        int x = left + chip + 9, wide = width - chip - 15;
        plate.fill(x, top + 18, wide, 11, 1, WOOD_INK);
        plate.fill(x + 1, top + 19, (wide - 2) * health, 9, 2, color);
        plate.fill(x + 1, top + 19, (wide - 2) * health, 2, 3, lighter(color));
        float at = x + (wide - font.width(life)) / 2.0F;
        plate.print(life, at + 1, top + 21, 4, WOOD_INK);
        plate.print(life, at, top + 20, 5, 0xFFFFFF);
        plate.bar(x, top + 29, wide, Mth.clamp(turret.getXp() / (float) Math.max(1, turret.getNeededXp()), 0.0F, 1.0F), EXPERIENCE);

        if (skill != null) {
            int words = font.width(skill.text());
            plate.bar(left + 6, top + 38, width - words - 16, Mth.clamp(skill.filled(), 0.0F, 1.0F), skill.color());
            plate.text(skill.text(), left + width - 6 - words, top + 36, skill.color());
        }
        return top;
    }

    private static int lighter(int color) {
        return Math.min(255, (color >> 16 & 255) + 45) << 16 | Math.min(255, (color >> 8 & 255) + 45) << 8 | Math.min(255, (color & 255) + 45);
    }
}
