package changmin.changmin_villager_turret.roulette;

import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 지금 걸려 있는 계약. 자원 수확 주민 하나에 하나씩이고, 그 둘레의 터렛과 적에게 듣습니다.
 * 서버의 것은 주민에게 저장되고, 화면의 것은 서버가 알려 준 대로 적어 둡니다.
 */
public final class Live {

    public static final double RANGE = 64.0D;

    private static final String TAG = "cvt_roulette";
    /** 싱글플레이에서는 서버와 화면이 다른 스레드라 바깥 표만 잠급니다. 안쪽 목록은 그 월드의 스레드만 씁니다. */
    private static final Map<Level, List<Live>> ALL = Collections.synchronizedMap(new WeakHashMap<>());

    /** 화면 쪽에서는 null */
    @Nullable
    public final AbstractResourceVillagerEntity villager;
    public final int villagerId;
    public final Vec3 pos;
    private Deal deal;
    /** 싸우면서 세는 것들. 다시 접속해도 이어집니다. */
    public final CompoundTag notes;
    @Nullable
    private final UUID signer;

    private Live(@Nullable AbstractResourceVillagerEntity villager, int villagerId, Vec3 pos, Deal deal, CompoundTag notes, @Nullable UUID signer) {
        this.villager = villager;
        this.villagerId = villagerId;
        this.pos = pos;
        this.deal = deal;
        this.notes = notes;
        this.signer = signer;
    }

    // ── 찾기 ──

    public static List<Live> in(Level level) {
        return ALL.getOrDefault(level, List.of());
    }

    /** 이 엔티티가 있는 자리에 걸린 계약. 없으면 null */
    @Nullable
    public static Live near(Entity entity) {
        return near(entity.level(), entity.position());
    }

    @Nullable
    public static Live near(Level level, Vec3 at) {
        List<Live> list = in(level);
        Live best = null;
        double least = RANGE * RANGE;
        for (Live live : list) {
            double distance = live.pos.distanceToSqr(at);
            if (distance <= least) {
                least = distance;
                best = live;
            }
        }
        return best;
    }

    /** 이 주민에게 걸린 계약 */
    @Nullable
    public static Live of(AbstractResourceVillagerEntity villager) {
        for (Live live : in(villager.level())) if (live.villagerId == villager.getId()) return live;
        return null;
    }

    public static boolean has(Entity near, Fx fx) {
        Live live = near(near);
        return live != null && live.deal.has(fx);
    }

    /** 걸린 세기에 맞는 값. 걸리지 않았으면 0 */
    public static double sum(Entity near, Fx fx, double weak, double normal, double strong) {
        Live live = near(near);
        return live == null ? 0.0D : live.deal.sum(fx, weak, normal, strong);
    }

    // ── 상태 ──

    public Deal deal() {
        return this.deal;
    }

    public boolean has(Fx fx) {
        return this.deal.has(fx);
    }

    @Nullable
    public UUID signerId() {
        return this.signer;
    }

    @Nullable
    public ServerPlayer signer() {
        return this.signer == null || this.villager == null ? null : this.villager.level().getServer().getPlayerList().getPlayer(this.signer);
    }

    /** 싸움이 시작된 뒤로 지난 틱 */
    public int age() {
        return this.notes.getInt("Age");
    }

    public int count(String note) {
        return this.notes.getInt(note);
    }

    public void add(String note, int amount) {
        this.notes.putInt(note, this.notes.getInt(note) + amount);
    }

    /** 싸우는 도중에 걸린 것을 바꿉니다. */
    public void change(Deal deal) {
        this.deal = deal;
        this.save();
    }

    // ── 저장 (서버) ──

    static Live start(AbstractResourceVillagerEntity villager, Deal deal, UUID signer) {
        Live live = new Live(villager, villager.getId(), villager.position(), deal, new CompoundTag(), signer);
        live.save();
        put(villager.level(), live);
        return live;
    }

    void save() {
        CompoundTag tag = this.deal.save();
        tag.put("Notes", this.notes.copy());
        if (this.signer != null) tag.putUUID("Signer", this.signer);
        this.villager.getPersistentData().put(TAG, tag);
    }

    public void saveNotes() {
        this.save();
    }

    /** 다시 불러온 주민의 계약을 되살립니다. */
    static void restore(AbstractResourceVillagerEntity villager) {
        CompoundTag tag = villager.getPersistentData().getCompound(TAG);
        Deal deal = Deal.load(tag);
        if (deal != null) put(villager.level(), new Live(villager, villager.getId(), villager.position(), deal, tag.getCompound("Notes"), tag.hasUUID("Signer") ? tag.getUUID("Signer") : null));
    }

    private static void put(Level level, Live live) {
        List<Live> list = ALL.computeIfAbsent(level, key -> new ArrayList<>());
        list.removeIf(other -> other.villagerId == live.villagerId);
        list.add(live);
    }

    /** 계약을 끝냅니다. */
    void finish() {
        this.villager.getPersistentData().remove(TAG);
        this.forget();
    }

    /** 주민이 사라졌을 때. 저장된 것은 남겨 둡니다. */
    void forget() {
        List<Live> list = ALL.get(this.villager.level());
        if (list != null) list.remove(this);
    }

    // ── 화면 쪽 ──

    public static void see(Level level, List<Live> lives) {
        ALL.put(level, new ArrayList<>(lives));
    }

    public static Live seen(int villagerId, Vec3 pos, Deal deal, CompoundTag notes) {
        return new Live(null, villagerId, pos, deal, notes, null);
    }
}
