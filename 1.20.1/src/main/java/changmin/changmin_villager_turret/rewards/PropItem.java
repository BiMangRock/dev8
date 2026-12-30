package changmin.changmin_villager_turret.rewards;

import net.minecraftforge.registries.ForgeRegistries;
import changmin.changmin_villager_turret.rewards.client.PropItemRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** 손과 땅에서 입체 모델로 보이는 보상 아이템. 설명 한 줄은 언어 파일의 "아이템 키.desc" 입니다. */
public class PropItem extends Item {

    public PropItem(Properties properties) {
        super(properties);
    }

    /** 도안의 이름 */
    public String model() {
        return ForgeRegistries.ITEMS.getKey(this).getPath();
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(PropItemRenderer.properties());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(this.getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}
