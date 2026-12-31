package changmin.changmin_villager_turret.dare;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.rewards.RewardLoot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 사람마다 남는 것: 심연의 가장 깊은 층, 자리에 없어서 못 받은 보상, 영웅 뽑기를 한 횟수. 세상에 하나입니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class DareRecords extends SavedData {

    private static final String OWED = "Owed";

    private final Map<UUID, CompoundTag> players = new HashMap<>();

    public static DareRecords get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(DareRecords::load, DareRecords::new, changmin_villager_turret.MODID + "_dare");
    }

    private CompoundTag of(UUID player) {
        return this.players.computeIfAbsent(player, id -> new CompoundTag());
    }

    public int depth(UUID player) {
        return this.of(player).getInt("Depth");
    }

    public void depth(UUID player, int floor) {
        if (floor <= this.depth(player)) return;
        this.of(player).putInt("Depth", floor);
        this.setDirty();
    }

    /** 영웅 알 없이 뽑은 횟수 */
    public int dry(UUID player) {
        return this.of(player).getInt("Dry");
    }

    public void dry(UUID player, int pulls) {
        this.of(player).putInt("Dry", pulls);
        this.setDirty();
    }

    /** 악마 본체를 이긴 횟수 */
    public int duels(UUID player) {
        return this.of(player).getInt("Duels");
    }

    public void won(UUID player) {
        this.of(player).putInt("Duels", this.duels(player) + 1);
        this.setDirty();
    }

    // ── 웨이브 내기 ──

    /** 걸어 둔 내기. 없으면 빈 것 */
    public CompoundTag bet(UUID player) {
        return this.of(player).getCompound("Bet");
    }

    public void bet(UUID player, @Nullable CompoundTag bet) {
        if (bet == null) this.of(player).remove("Bet");
        else this.of(player).put("Bet", bet);
        this.setDirty();
    }

    /** 이 주민의 웨이브에 건 사람들 */
    public List<UUID> betters(UUID villager) {
        return this.players.entrySet().stream().filter(entry -> entry.getValue().contains("Bet") && entry.getValue().getCompound("Bet").getUUID("Villager").equals(villager))
                .map(Map.Entry::getKey).toList();
    }

    // ── 보상 ──

    /** 적어 두면 곧 받습니다. 나가 있어도 다시 들어왔을 때 받습니다. */
    public void give(UUID player, List<ItemStack> gifts) {
        ListTag list = this.of(player).getList(OWED, Tag.TAG_COMPOUND);
        for (ItemStack gift : gifts) if (!gift.isEmpty()) list.add(gift.save(new CompoundTag()));
        this.of(player).put(OWED, list);
        this.setDirty();
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER || event.player.tickCount % 10 != 0 || !event.player.isAlive()) return;
        ServerPlayer player = (ServerPlayer) event.player;
        DareRecords records = get(player.serverLevel());
        CompoundTag tag = records.players.get(player.getUUID());
        if (tag == null || !tag.contains(OWED)) return;
        ListTag list = tag.getList(OWED, Tag.TAG_COMPOUND);
        tag.remove(OWED);
        records.setDirty();
        for (int i = 0; i < list.size(); i++) RewardLoot.give(player, ItemStack.of(list.getCompound(i)));
    }

    // ── 저장 ──

    private static DareRecords load(CompoundTag tag) {
        DareRecords records = new DareRecords();
        for (String key : tag.getAllKeys()) records.players.put(UUID.fromString(key), tag.getCompound(key));
        return records;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        this.players.forEach((id, values) -> tag.put(id.toString(), values.copy()));
        return tag;
    }
}
