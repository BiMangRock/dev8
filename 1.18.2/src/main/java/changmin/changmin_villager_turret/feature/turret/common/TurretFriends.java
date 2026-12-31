package changmin.changmin_villager_turret.feature.turret.common;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 터렛 주인마다의 친구 목록. 친구는 주인의 모든 터렛을 업그레이드할 수 있지만 거둘 수는 없습니다. 서버 전체에 하나만 있습니다. */
public final class TurretFriends extends SavedData {

    public static final int MAX = 8;

    private static final String OWNERS = "Owners";
    private static final String OWNER = "Owner";
    private static final String FRIENDS = "Friends";
    private static final String ID = "Id";
    private static final String NAME = "Name";

    public record Person(UUID id, String name) {}

    private final Map<UUID, List<Person>> friends = new HashMap<>();

    public static TurretFriends get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TurretFriends::load, TurretFriends::new, changmin_villager_turret.MODID + "_friends");
    }

    public List<Person> of(@Nullable UUID owner) {
        return List.copyOf(this.friends.getOrDefault(owner, List.of()));
    }

    public boolean has(@Nullable UUID owner, UUID player) {
        return this.friends.getOrDefault(owner, List.of()).stream().anyMatch(friend -> friend.id().equals(player));
    }

    /** @return 새로 넣었으면 true. 자기 자신이거나 이미 있거나 가득 찼으면 false */
    public boolean add(UUID owner, Person person) {
        if (owner.equals(person.id()) || this.has(owner, person.id())) return false;
        List<Person> list = this.friends.computeIfAbsent(owner, key -> new ArrayList<>());
        if (list.size() >= MAX) return false;
        list.add(person);
        this.setDirty();
        return true;
    }

    public boolean remove(UUID owner, UUID friend) {
        List<Person> list = this.friends.get(owner);
        if (list == null || !list.removeIf(person -> person.id().equals(friend))) return false;
        if (list.isEmpty()) this.friends.remove(owner);
        this.setDirty();
        return true;
    }

    static TurretFriends load(CompoundTag tag) {
        TurretFriends data = new TurretFriends();
        for (Tag each : tag.getList(OWNERS, Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) each;
            List<Person> list = new ArrayList<>();
            for (Tag friend : entry.getList(FRIENDS, Tag.TAG_COMPOUND)) list.add(new Person(((CompoundTag) friend).getUUID(ID), ((CompoundTag) friend).getString(NAME)));
            data.friends.put(entry.getUUID(OWNER), list);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag owners = new ListTag();
        this.friends.forEach((owner, list) -> {
            ListTag names = new ListTag();
            for (Person person : list) {
                CompoundTag friend = new CompoundTag();
                friend.putUUID(ID, person.id());
                friend.putString(NAME, person.name());
                names.add(friend);
            }
            CompoundTag entry = new CompoundTag();
            entry.putUUID(OWNER, owner);
            entry.put(FRIENDS, names);
            owners.add(entry);
        });
        tag.put(OWNERS, owners);
        return tag;
    }
}
