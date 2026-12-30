package changmin.changmin_villager_turret.feature.turret.resource_villager1;

import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.resource_easy.ResourceVillagerEasyEntity;
import changmin.changmin_villager_turret.screens.client.PlatePainter;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * 자원 수확 주민(일반·쉬움) 공용 렌더러.
 * 두 주민은 같은 부모 클래스({@link AbstractResourceVillagerEntity})를 쓰므로 렌더러도 하나로 합쳤습니다.
 */
public class ResourceVillagerRenderer<T extends AbstractResourceVillagerEntity> extends UnitGeoRenderer<T> {

    private static final String TAG = "changmin_villager_turret.plate.";
    private static final float REST_TICKS = 4800.0F;

    public ResourceVillagerRenderer(EntityRendererProvider.Context context, String name) {
        super(context, name, 0.5F);
    }

    @Override
    public boolean shouldShowName(T entity) {
        return entity.isAlive();
    }

    /** 머리 위의 나무 판: 이름과 단계, 전투 중인지와 남은 시간, 체력 막대, 다음 자원(쉬는 시간에는 다음 전투)까지의 막대 */
    @Override
    protected void renderNameTag(T entity, Component displayName, PoseStack pose, MultiBufferSource buffers, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(entity) > 4096.0D) return;
        Font font = this.getFont();
        boolean combat = entity.isCombatPhase();
        int stage = entity.getTurretLevel();
        String name = entity.hasCustomName() ? displayName.getString() : I18n.get(entity instanceof ResourceVillagerEasyEntity ? TAG + "easy" : TAG + "name");
        String phase = I18n.get(combat ? TAG + "combat" : TAG + "rest");
        int seconds = Mth.ceil(entity.getPhaseTimer() / 20.0F);
        String clock = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
        int width = Math.max(104, Math.max(font.width(name) + 44, font.width(phase) + font.width(clock) + 20));
        int left = -width / 2;
        int right = left + width;

        pose.pushPose();
        pose.translate(0.0D, nameTagHeight(entity), 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        PlatePainter plate = new PlatePainter(pose, buffers, font);
        plate.board(left, -30, width, 38);
        plate.text(name, left + 6, -25, 0xFFFFFF);
        for (int i = 1; i <= 5; i++) plate.pip(right - 31 + (i - 1) * 5, -24, i - stage);
        plate.text(phase, left + 6, -13, combat ? 0xFFB7A6 : 0xBFE3EA);
        plate.text(clock, right - 5 - font.width(clock), -13, 0xFFFFFF);

        float health = Mth.clamp(entity.getHealth() / entity.getMaxHealth(), 0.0F, 1.0F);
        plate.bar(left + 6, -3, width - 12, health, health < 0.25F ? 0xE0483D : health < 0.5F ? 0xE9C949 : 0x6FD05A);
        float progress = combat ? (float) entity.getXp() / entity.getNeededXp() : 1.0F - entity.getPhaseTimer() / REST_TICKS;
        plate.bar(left + 6, 2, width - 12, Mth.clamp(progress, 0.0F, 1.0F), combat ? 0xE9B949 : 0x4A93A3);
        pose.popPose();
    }
}
