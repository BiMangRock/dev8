package changmin.changmin_villager_turret.roulette;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 플레이어마다 남는 기록: 몇 번 찍기까지 깼는지, 맡긴 보상, 아직 못 받은 보상, 다음 쉬는 시간의 혜택 */
public final class Records extends SavedData {

    /** 다음 쉬는 시간 동안의 혜택 */
    public enum Perk { SALE, FREE, RARE, THRONE }

    private final Map<UUID, CompoundTag> players = new HashMap<>();

    public static Records get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Records::load, Records::new, changmin_villager_turret.MODID + "_roulette");
    }

    private CompoundTag of(UUID player) {
        return this.players.computeIfAbsent(player, id -> new CompoundTag());
    }

    private static String mode(boolean hard) {
        return hard ? "Hard" : "Easy";
    }

    // ── 도장 횟수 기록 ──

    /** 이 도장으로 몇 번 찍기까지 깼는지 */
    public int best(UUID player, boolean hard) {
        return this.of(player).getInt("Best" + mode(hard));
    }

    /** 앞 번호를 모두 깬 바로 다음 번호를 깼을 때만 기록이 오릅니다. */
    boolean cleared(UUID player, boolean hard, int stamps) {
        CompoundTag tag = this.of(player);
        tag.putInt("Clears" + mode(hard), tag.getInt("Clears" + mode(hard)) + 1);
        this.setDirty();
        if (stamps != this.best(player, hard) + 1) return false;
        tag.putInt("Best" + mode(hard), stamps);
        tag.putInt("Fresh" + mode(hard), stamps);
        return true;
    }

    public void setBest(UUID player, boolean hard, int stamps) {
        this.of(player).putInt("Best" + mode(hard), stamps);
        this.setDirty();
    }

    /** 새로 깬 번호. 창에서 자물쇠가 풀리는 것을 한 번 보여 주고 나면 0 */
    public int takeFresh(UUID player, boolean hard) {
        CompoundTag tag = this.of(player);
        int fresh = tag.getInt("Fresh" + mode(hard));
        tag.remove("Fresh" + mode(hard));
        this.setDirty();
        return fresh;
    }

    // ── 앞 웨이브에 나온 것 ──

    public Set<Fx> before(UUID player) {
        Set<Fx> before = EnumSet.noneOf(Fx.class);
        for (int id : this.of(player).getIntArray("Last")) before.add(Fx.byId(id));
        return before;
    }

    void setLast(UUID player, int[] ids) {
        this.of(player).putIntArray("Last", ids);
        this.setDirty();
    }

    // ── 맡긴 보상 ──

    /** 맡긴 보상 묶음들. 묶음마다 배수가 다릅니다. */
    ListTag kept(UUID player) {
        return this.of(player).getList("Kept", Tag.TAG_COMPOUND).copy();
    }

    int keptTimes(UUID player) {
        return this.of(player).getInt("KeptTimes");
    }

    void keep(UUID player, ListTag kept, int times) {
        CompoundTag tag = this.of(player);
        tag.put("Kept", kept);
        tag.putInt("KeptTimes", times);
        this.setDirty();
    }

    // ── 자리에 없어서 못 받은 보상 ──

    void owe(UUID player, CompoundTag gifts) {
        CompoundTag tag = this.of(player);
        ListTag list = tag.getList("Owed", Tag.TAG_COMPOUND);
        list.add(gifts);
        tag.put("Owed", list);
        this.setDirty();
    }

    ListTag takeOwed(UUID player) {
        CompoundTag tag = this.of(player);
        ListTag list = tag.getList("Owed", Tag.TAG_COMPOUND).copy();
        if (!list.isEmpty()) {
            tag.remove("Owed");
            this.setDirty();
        }
        return list;
    }

    // ── 혜택 ──

    public void grant(UUID player, Perk perk, long until, int amount) {
        CompoundTag tag = this.of(player);
        tag.putLong("Perk" + perk, until);
        tag.putInt("Left" + perk, amount);
        this.setDirty();
    }

    /** 지금 쓸 수 있는 횟수 (할인은 겹친 수) */
    public int left(UUID player, Perk perk, long now) {
        CompoundTag tag = this.of(player);
        return tag.getLong("Perk" + perk) > now ? tag.getInt("Left" + perk) : 0;
    }

    public boolean use(UUID player, Perk perk, long now) {
        int left = this.left(player, perk, now);
        if (left <= 0) return false;
        this.of(player).putInt("Left" + perk, left - 1);
        this.setDirty();
        return true;
    }

    // ── 받은 적 있는 마법부여 책 ──

    boolean hasBook(UUID player, String enchantment) {
        return this.of(player).getCompound("Books").contains(enchantment);
    }

    void addBook(UUID player, String enchantment) {
        CompoundTag tag = this.of(player);
        CompoundTag books = tag.getCompound("Books");
        books.putBoolean(enchantment, true);
        tag.put("Books", books);
        this.setDirty();
    }

    // ── 저장 ──

    private static Records load(CompoundTag tag) {
        Records records = new Records();
        for (String key : tag.getAllKeys()) records.players.put(UUID.fromString(key), tag.getCompound(key));
        return records;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        this.players.forEach((id, values) -> tag.put(id.toString(), values));
        return tag;
    }
}
