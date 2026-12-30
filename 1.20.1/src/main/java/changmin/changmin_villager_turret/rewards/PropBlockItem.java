package changmin.changmin_villager_turret.rewards;

import net.minecraftforge.registries.ForgeRegistries;
import changmin.changmin_villager_turret.rewards.client.PropItemRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** 인벤토리에서도 입체 모델로 보이는 블록 아이템 */
public class PropBlockItem extends BlockItem {

    public PropBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(PropItemRenderer.properties());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        String key = ForgeRegistries.ITEMS.getKey(this).getPath().startsWith("mini_statue_") ? "block.changmin_villager_turret.mini_statue.desc"
                : this.getDescriptionId() + ".desc";
        lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }
}
