package changmin.changmin_villager_turret.rewards.client;

import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.registries.ForgeRegistries;
import com.mojang.math.Axis;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.rewards.PropItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;

/** 보상 아이템을 도안 그대로 그립니다. 도안마다 크기가 달라서 손, 땅, 칸에 맞는 크기로 줄입니다. */
public final class PropItemRenderer extends BlockEntityWithoutLevelRenderer {

    @Nullable
    private static PropItemRenderer instance;

    private PropItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static IClientItemExtensions properties() {
        return new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (instance == null) instance = new PropItemRenderer();
                return instance;
            }
        };
    }

    /** 이 아이템의 도안. 없으면 null */
    @Nullable
    static PropModel modelOf(ItemStack stack) {
        if (stack.is(Items.EMERALD)) return PropModel.get("emerald");
        if (stack.getItem() instanceof PropItem item) return PropModel.get(item.model());
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && id.getNamespace().equals(changmin_villager_turret.MODID) ? PropModel.get(id.getPath()) : null;
    }

    /** 공중에 띄운 물건. (0,0,0)이 가운데이고 가장 긴 쪽이 size 블록입니다. */
    static void drawFloating(ItemStack stack, PoseStack pose, MultiBufferSource buffers, float size, int light) {
        PropModel model = modelOf(stack);
        pose.pushPose();
        if (model == null) {
            pose.scale(size, size, size);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, Minecraft.getInstance().level, 0);
        } else {
            model.fit(pose, size);
            model.render(pose, buffers, null, 0.0F, false, light, OverlayTexture.NO_OVERLAY, true);
        }
        pose.popPose();
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext type, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        PropModel model = modelOf(stack);
        if (model == null) return;
        pose.pushPose();
        pose.translate(0.5D, 0.5D, 0.5D);
        switch (type) {
            case GUI -> {
                pose.mulPose(Axis.XP.rotationDegrees(18.0F));
                pose.mulPose(Axis.YP.rotationDegrees(155.0F));
                model.fit(pose, 0.92F);
            }
            case FIXED -> model.fit(pose, 0.85F);
            case GROUND -> {
                pose.translate(0.0D, 0.05D, 0.0D);
                model.fit(pose, 0.6F);
            }
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> {
                pose.translate(0.0D, 0.15D, 0.0D);
                pose.mulPose(Axis.YP.rotationDegrees(type == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND ? 200.0F : 160.0F));
                model.fit(pose, 0.55F);
            }
            default -> {
                pose.translate(0.0D, 0.2D, 0.06D);
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
                model.fit(pose, 0.55F);
            }
        }
        model.render(pose, buffers, null, 0.0F, false, light, overlay, type != ItemDisplayContext.GUI);
        pose.popPose();
    }
}
