package changmin.changmin_villager_turret.roulette.reward;

import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.rewards.ChestTier;
import changmin.changmin_villager_turret.rewards.RewardChestEntity;
import changmin.changmin_villager_turret.roulette.Deal;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.Records;
import changmin.changmin_villager_turret.roulette.Roller;
import changmin.changmin_villager_turret.roulette.Roulette;
import changmin.changmin_villager_turret.roulette.RouletteConfig;
import changmin.changmin_villager_turret.roulette.RouletteModule;
import changmin.changmin_villager_turret.roulette.effect.Battle;
import changmin.changmin_villager_turret.roulette.effect.Rules;
import changmin.changmin_villager_turret.roulette.scene.CofferShow;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 웨이브가 끝났을 때의 셈. 받을 것은 먼저 기록에 적어 두고, 장면이 끝나면 꺼내 줍니다.
 * 그래서 도중에 나가거나 멀리 있어도 잃지 않고, 두 번 받을 수도 없습니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class Payday {

    private static final int SHOWN = 8;
    private static final int LATE_CHECK = 40;
    private static final String GIFTS = "Gifts";
    private static final String TOKEN = "Token";
    /** 지금 궤짝 앞에 있는 사람들 */
    private static final Set<UUID> CHOOSING = new HashSet<>();

    private Payday() {}

    static MutableComponent text(String key, Object... args) {
        return new TranslatableComponent("changmin_villager_turret.roulette.pay." + key, args);
    }

    static void tell(ServerPlayer player, ItemStack stack) {
        tell(player, text("got", new TextComponent("").append(stack.getHoverName()).append(stack.getCount() > 1 ? " \u00d7" + stack.getCount() : "")), ChatFormatting.GOLD);
    }

    private static void tell(ServerPlayer player, MutableComponent text, ChatFormatting color) {
        player.sendMessage(text.withStyle(color), Util.NIL_UUID);
    }

    // ── 무엇을 받는지 ──

    /** 깨진 항아리와 하나뿐인 목숨까지 셈한, 이번에 받을 것 */
    private static List<Gift> gifts(Live live) {
        Deal deal = live.deal();
        if (deal.has(Fx.ONE_LIFE) && live.notes.getBoolean("Fell")) return List.of();
        int power = deal.special() == Fx.DOUBLE_UP ? 2 : 1;
        List<Gift> gifts = new ArrayList<>();
        for (Deal.Pick pick : deal.good()) {
            if (!pick.fx().isReward(deal.hard()) || pick.fx() == Fx.BOSS_RELIC && !live.notes.getBoolean("BossDown")) continue;
            int tally = switch (pick.fx()) {
                case KILL_COUNT -> live.count("Kills");
                case STAR_PRICE -> live.count("StarsTaken");
                case PRICEY_MEAT -> live.count("Meat");
                default -> 0;
            };
            gifts.add(new Gift(pick.fx(), pick.grade(), pick.times() * power, tally));
        }
        if (live.notes.getBoolean("JarBroken") && !gifts.isEmpty()) gifts.remove(live.age() % gifts.size());
        return gifts;
    }

    /** 방금 떨어진 보상 상자에 듣는 것 */
    public static void bless(AbstractResourceVillagerEntity villager, RewardChestEntity chest) {
        Live live = Live.of(villager);
        if (live == null) return;
        int tiers = live.deal().special() == Fx.HELL_GATE ? ChestTier.values().length : 0;
        int redraws = 0;
        int picks = 0;
        boolean wider = false;
        for (Gift gift : gifts(live)) {
            int times = (int) gift.amount();
            switch (gift.fx()) {
                case BETTER_CHEST -> tiers += times;
                case REDRAW -> redraws += times;
                case PICK_ANOTHER -> picks += times;
                case ONE_OF_FOUR -> wider = true;
                default -> {}
            }
        }
        chest.bless(tiers, wider, redraws, picks, Rules.emeralds(live));
    }

    // ── 셈 ──

    public static void settle(Battle battle, WaveEvent.Ended event) {
        Live live = battle.live;
        UUID id = live.signerId();
        if (id == null) return;
        boolean hard = live.deal().hard();
        Records records = Records.get(event.level());
        ServerPlayer player = live.signer();
        if (!event.cleared()) {
            if (!hard || records.kept(id).isEmpty()) return;
            records.keep(id, new ListTag(), 0);
            if (player != null) tell(player, text("lost"), ChatFormatting.RED);
            return;
        }
        int stamps = live.deal().stamps();
        if (records.cleared(id, hard, stamps) && player != null) {
            boolean last = stamps >= Roller.most(hard);
            tell(player, last ? text("record_last", stamps) : text("record", stamps, stamps + 1), ChatFormatting.LIGHT_PURPLE);
        }
        List<Gift> gifts = new ArrayList<>(gifts(live));
        if (hard) {
            gifts.addAll(Gift.load(records.kept(id)));
            records.keep(id, new ListTag(), records.keptTimes(id));
        }
        boolean equal = hard && stamps >= Roller.most(true);
        if (gifts.isEmpty() && !equal) return;
        CompoundTag owed = new CompoundTag();
        owed.put(GIFTS, Gift.save(gifts));
        owed.putBoolean(TOKEN, equal);
        records.owe(id, owed);
        if (battle.signer() != null) show(battle.signer(), gifts, equal, hard);
    }

    private static void show(ServerPlayer player, List<Gift> gifts, boolean equal, boolean hard) {
        List<CofferShow.Shown> shown = new ArrayList<>();
        if (equal) shown.add(new CofferShow.Shown("equal_token", ItemStack.EMPTY, new ItemStack(RouletteModule.EQUAL_TOKEN.get()).getHoverName()));
        for (Gift gift : gifts) {
            if (shown.size() == SHOWN) break;
            MutableComponent label = gift.fx().title();
            if (gift.amount() != 1.0D) label.append(" \u00d7" + new java.text.DecimalFormat("0.#").format(gift.amount()));
            shown.add(new CofferShow.Shown(gift.model(), gift.model() == null ? Gifts.icon(gift) : ItemStack.EMPTY, label));
        }
        int more = gifts.size() + (equal ? 1 : 0) - shown.size();
        boolean keepable = hard && gifts.stream().anyMatch(gift -> !gift.isInChest()) && Records.get(player.getLevel()).keptTimes(player.getUUID()) < RouletteConfig.KEEP_TIMES.get();
        CHOOSING.add(player.getUUID());
        Roulette.open(new CofferShow(player, shown, more, equal, keepable ? RouletteConfig.KEEP_MULTIPLIER.get() : 0.0D, choice -> {
            CHOOSING.remove(player.getUUID());
            switch (choice) {
                case TAKE -> take(player);
                case KEEP -> keep(player);
                case GONE -> {}
            }
        }));
    }

    /** 적어 둔 것을 모두 꺼내 줍니다. */
    private static void take(ServerPlayer player) {
        Records records = Records.get(player.getLevel());
        Gifts giver = new Gifts(player);
        for (Tag tag : records.takeOwed(player.getUUID())) {
            CompoundTag owed = (CompoundTag) tag;
            if (owed.getBoolean(TOKEN)) giver.give(new ItemStack(RouletteModule.EQUAL_TOKEN.get()));
            giver.grantAll(Gift.load(owed.getList(GIFTS, Tag.TAG_COMPOUND)));
        }
        giver.tell();
        records.keep(player.getUUID(), records.kept(player.getUUID()), 0);
    }

    /** 다음 하드 도장까지 악마에게 맡깁니다. */
    private static void keep(ServerPlayer player) {
        Records records = Records.get(player.getLevel());
        double multiplier = RouletteConfig.KEEP_MULTIPLIER.get();
        List<Gift> kept = new ArrayList<>();
        Gifts giver = new Gifts(player);
        for (Tag tag : records.takeOwed(player.getUUID())) {
            CompoundTag owed = (CompoundTag) tag;
            if (owed.getBoolean(TOKEN)) giver.give(new ItemStack(RouletteModule.EQUAL_TOKEN.get()));
            Gift.load(owed.getList(GIFTS, Tag.TAG_COMPOUND)).stream().filter(gift -> !gift.isInChest()).map(gift -> gift.times(multiplier)).forEach(kept::add);
        }
        giver.tell();
        int times = records.keptTimes(player.getUUID()) + 1;
        records.keep(player.getUUID(), Gift.save(kept), times);
        tell(player, text("kept", kept.size(), times, RouletteConfig.KEEP_TIMES.get()), ChatFormatting.LIGHT_PURPLE);
    }

    /** 자리를 비웠던 사람은 돌아왔을 때 받습니다. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER || event.player.tickCount < 100 || event.player.tickCount % LATE_CHECK != 0) return;
        if (!(event.player instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator() || CHOOSING.contains(player.getUUID())) return;
        if (Records.get(player.getLevel()).isOwed(player.getUUID())) take(player);
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        CHOOSING.clear();
    }
}
