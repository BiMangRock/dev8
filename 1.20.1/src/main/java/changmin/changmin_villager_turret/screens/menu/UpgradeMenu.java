package changmin.changmin_villager_turret.screens.menu;

import java.util.UUID;
import changmin.changmin_villager_turret.screens.net.FriendState;
import changmin.changmin_villager_turret.feature.turret.common.TurretFriends;
import changmin.changmin_villager_turret.combat.carry.CarryMode;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.screens.ScreensModule;
import changmin.changmin_villager_turret.screens.net.ScreensNetwork;
import changmin.changmin_villager_turret.screens.net.UpgradeState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 터렛 업그레이드 창. 살 수 있는 것과 값은 터렛의 거래 목록(getOffers)을 그대로 쓰고,
 * 창은 고른 거래의 이름만 보냅니다. 재료와 조건은 여기(서버)에서 다시 확인합니다.
 */
public class UpgradeMenu extends WindowMenu {

    private static final double MAX_DISTANCE = 8.0D;
    private static final int STATE_INTERVAL = 20;
    /** 한 번 눌러 살 수 있는 가장 많은 횟수 */
    public static final int MAX_TIMES = 64;

    @Nullable
    private final AbstractTurretEntity turret;
    @Nullable
    private UpgradeState sent;
    @Nullable
    private FriendState sentFriends;
    private int ticks;

    public UpgradeMenu(int id, Inventory inventory, @Nullable AbstractTurretEntity turret) {
        super(ScreensModule.UPGRADE_MENU.get(), id, inventory);
        this.turret = turret;
    }

    /** 화면 쪽 */
    public static UpgradeMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf data) {
        return new UpgradeMenu(id, inventory, inventory.player.level().getEntity(data.readVarInt()) instanceof AbstractTurretEntity t ? t : null);
    }

    /** 터렛을 우클릭했을 때. 이미 같은 터렛의 창이 열려 있으면 그대로 둡니다. */
    public static void open(ServerPlayer player, AbstractTurretEntity turret) {
        if (player.containerMenu instanceof UpgradeMenu open && open.turret == turret) return;
        NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inventory, p) -> new UpgradeMenu(id, inventory, turret),
                turret.getType().getDescription()), buf -> buf.writeVarInt(turret.getId()));
        turret.setTradingPlayer(player); // 다른 창을 닫으면서 비워졌을 수 있습니다.
    }

    @Nullable
    public AbstractTurretEntity turret() {
        return this.turret;
    }

    /** 이 업그레이드를 지금 살 수 있는 거래들. 토큰으로 내는 것이 앞, 재료로 내는 것이 뒤입니다. */
    public static List<MerchantOffer> matching(List<MerchantOffer> offers, String type) {
        return offers.stream().filter(offer -> !offer.isOutOfStock() && type.equals(TurretTradeUtil.upgradeType(offer.getResult()))).toList();
    }

    private boolean canChange() {
        return this.turret != null && this.stillValid(this.player);
    }

    /** 고정(false)과 이동(true)을 바꿉니다. */
    public void switchCarry(boolean on) {
        if (!this.canChange()) return;
        CarryMode.setOn(this.turret, on);
        this.sendState();
    }

    /** 재료가 모자라거나 더 올릴 수 없으면 거기서 멈춥니다. 값은 한 번마다 다시 봅니다. */
    public void buy(String type, int pay, int times) {
        if (!this.canChange()) return;
        boolean silent = this.turret.isSilent();
        int bought = 0;
        while (bought < Math.min(times, MAX_TIMES) && this.buyOne(type, pay)) {
            bought++;
            this.turret.setSilent(true); // 소리는 한 번만
        }
        this.turret.setSilent(silent);
        if (bought == 0) return;
        this.turret.getAnimator().playIfFree(UnitAnimationSet.CHEER);
        this.broadcastChanges();
    }

    private boolean buyOne(String type, int pay) {
        List<MerchantOffer> offers = matching(this.turret.previewOffers(), type);
        if (pay < 0 || pay >= offers.size()) return false;
        MerchantOffer offer = offers.get(pay);
        if (!Payment.pay(this.player, Payment.costOf(offer), 1)) return false;
        this.turret.notifyTrade(offer);
        return true;
    }

    /** 친구를 넣거나 뺍니다. 넣을 때는 지금 가까이 있는 사람만 됩니다. */
    public void changeFriend(UUID friend, boolean add) {
        if (!this.canChange() || !(this.player instanceof ServerPlayer viewer)) return;
        UUID owner = TurretOwnership.getOwner(this.turret);
        FriendState state = FriendState.of(this.containerId, viewer, this.turret);
        if (owner == null || !state.canEdit()) return;
        TurretFriends friends = TurretFriends.get(viewer.server);
        if (add) state.near().stream().filter(person -> person.id().equals(friend)).findFirst().ifPresent(person -> friends.add(owner, person));
        else friends.remove(owner, friend);
        this.sendState();
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (this.ticks++ % STATE_INTERVAL == 0) this.sendState();
    }

    private void sendState() {
        if (this.turret == null || this.player.level().isClientSide) return;
        FriendState friends = FriendState.of(this.containerId, (ServerPlayer) this.player, this.turret);
        if (!friends.equals(this.sentFriends)) {
            this.sentFriends = friends;
            ScreensNetwork.send((ServerPlayer) this.player, friends);
        }
        UpgradeState state = UpgradeState.of(this.containerId, this.turret);
        if (state.equals(this.sent)) return;
        this.sent = state;
        ScreensNetwork.send((ServerPlayer) this.player, state);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.turret != null && this.turret.isAlive() && this.turret.getTradingPlayer() == player && TurretOwnership.canManage(player, this.turret)
                && this.turret.distanceToSqr(player) <= MAX_DISTANCE * MAX_DISTANCE;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide && this.turret != null && this.turret.getTradingPlayer() == player) this.turret.setTradingPlayer(null);
    }
}
