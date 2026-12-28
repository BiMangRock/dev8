package changmin.changmin_villager_turret.traps.client;

import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.traps.MysteryEggEntity;
import changmin.changmin_villager_turret.traps.RepairKitEntity;
import changmin.changmin_villager_turret.traps.ToolProp;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.Map;
import java.util.WeakHashMap;

/** 도안의 use 동작을 한 번 하고 작아지며 사라지는 것: 수리 키트, 수수께끼 알 */
final class ToolPropRenderer<T extends ToolProp> extends EntityRenderer<T> {

    private static final double GROW = 5.0D;
    private static final double SHRINK = 5.0D;

    private final Map<T, Piece> pieces = new WeakHashMap<>();
    private final String name;
    /** 동작을 시작하는 틱, 사라지는 틱 */
    private final double start;
    private final double life;

    private ToolPropRenderer(EntityRendererProvider.Context context, String name, double start, double life) {
        super(context);
        this.name = name;
        this.start = start;
        this.life = life;
    }

    static ToolPropRenderer<RepairKitEntity> repairKit(EntityRendererProvider.Context context) {
        return new ToolPropRenderer<>(context, "repair_kit", RepairKitEntity.OPEN, RepairKitEntity.LIFE);
    }

    static ToolPropRenderer<MysteryEggEntity> mysteryEgg(EntityRendererProvider.Context context) {
        return new ToolPropRenderer<>(context, "mystery_egg", 0.0D, MysteryEggEntity.LIFE);
    }

    @Override
    public void render(T prop, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        double age = prop.age() - 1 + partialTick;
        float size = (float) Math.min(Mth.clamp(age / GROW, 0.05D, 1.0D), Mth.clamp((this.life - age) / SHRINK, 0.05D, 1.0D));
        this.shadowRadius = 0.4F * size;
        pose.pushPose();
        Shown.face(pose, prop.getYRot());
        pose.scale(size, size, size);
        Shown.once(this.pieces.computeIfAbsent(prop, key -> Shown.once(this.name)), age - this.start, pose, buffer, light);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(T prop) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
