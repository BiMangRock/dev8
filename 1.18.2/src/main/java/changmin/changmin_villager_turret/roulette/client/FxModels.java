package changmin.changmin_villager_turret.roulette.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.roulette.Fx;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** 효과 그림. 바퀴와 카드에서는 아이템처럼 두께 있는 조각으로, 창에서는 한 장으로 모은 그림에서 잘라 씁니다. */
public final class FxModels {

    public static final ResourceLocation SHEET = new ResourceLocation(changmin_villager_turret.MODID, "textures/gui/roulette_icons.png");
    public static final int SHEET_SIZE = 256;
    public static final int ICON = 16;
    /** 모델을 그릴 때 광택 같은 아이템의 성질이 붙지 않게 하는 빈 종이 */
    private static final ItemStack BLANK = new ItemStack(Items.PAPER);

    private FxModels() {}

    static ResourceLocation model(Fx fx) {
        return new ResourceLocation(changmin_villager_turret.MODID, "item/roulette/" + fx.id());
    }

    public static int u(Fx fx) {
        return fx.ordinal() % (SHEET_SIZE / ICON) * ICON;
    }

    public static int v(Fx fx) {
        return fx.ordinal() / (SHEET_SIZE / ICON) * ICON;
    }

    /** 가운데가 지금 자리에 오고 앞면이 +z를 봅니다. 크기 1이면 1블록 */
    static void draw(Fx fx, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().render(BLANK, ItemTransforms.TransformType.NONE, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, mc.getModelManager().getModel(model(fx)));
    }
}
