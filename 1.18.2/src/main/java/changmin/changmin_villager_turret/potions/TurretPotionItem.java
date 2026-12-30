package changmin.changmin_villager_turret.potions;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/** 터렛에게 우클릭으로 먹이는 물약. 먹이는 일은 {@link PotionEvents}가 업그레이드 창보다 먼저 처리합니다. */
public final class TurretPotionItem extends Item {

    public final PotionKind kind;

    public TurretPotionItem(PotionKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        // 월드에 들어가기 전(검색 목록을 만들 때)에는 설정을 아직 읽을 수 없습니다
        if (PotionsConfig.SPEC.isLoaded()) {
            lines.add(TurretTradeUtil.tr("changmin_villager_turret.potion." + this.kind.id, power()).withStyle(ChatFormatting.GRAY));
            lines.add(TurretTradeUtil.tr("changmin_villager_turret.potion.seconds", PotionsConfig.seconds(this.kind)).withStyle(ChatFormatting.BLUE));
        }
        lines.add(TurretTradeUtil.tr(this.kind.suitsHarvester() ? "changmin_villager_turret.potion.how_all" : "changmin_villager_turret.potion.how")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    private String power() {
        return switch (this.kind) {
            case POWER -> times(PotionsConfig.POWER_DAMAGE.get());
            case RELOAD -> times(PotionsConfig.RELOAD_SPEED.get());
            case RANGE -> times(PotionsConfig.RANGE_REACH.get());
            case DEFENSE -> percent(PotionsConfig.DEFENSE_BLOCK.get());
            case REGEN -> percent(PotionsConfig.REGEN_HEAL.get());
            case WISDOM -> times(PotionsConfig.WISDOM_XP.get());
        };
    }

    private static String times(double value) {
        return String.format(Locale.ROOT, value == Math.rint(value) ? "%.0f" : "%.2f", value).replaceAll("(\\.\\d)0$", "$1");
    }

    private static String percent(double share) {
        return Math.round(share * 100.0D) + "%";
    }
}
