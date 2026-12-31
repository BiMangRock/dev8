package changmin.changmin_villager_turret.dare.devil;

import changmin.changmin_villager_turret.dare.DareRecords;
import changmin.changmin_villager_turret.dare.abyss.AbyssRun;
import changmin.changmin_villager_turret.dare.abyss.AbyssGateEntity;
import changmin.changmin_villager_turret.dare.backroom.Backroom;
import changmin.changmin_villager_turret.dare.vow.Vows;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/** 어려운 놀이 묶음을 화면으로 확인할 때 부르는 것들. 대본에서 call ...DareTest$이름 으로 부릅니다. */
public final class DareTest {

    private static int next;

    private static ServerPlayer player(MinecraftServer server) { return server.getPlayerList().getPlayers().get(0); }

    private static <T extends Entity> List<T> all(MinecraftServer server, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Entity entity : ((ServerLevel) player(server).level).getAllEntities()) if (type.isInstance(entity)) found.add(type.cast(entity));
        return found;
    }

    private static TrueDevilEntity devil(MinecraftServer server) {
        return all(server, TrueDevilEntity.class).stream().filter(one -> !one.isFake()).findFirst().orElseThrow();
    }

    private static DevilAttacks attacks(TrueDevilEntity devil) throws Exception {
        var field = TrueDevilEntity.class.getDeclaredField("attacks");
        field.setAccessible(true);
        return (DevilAttacks) field.get(devil);
    }

    public static final class Backroom_ { public static void run(MinecraftServer server) { Backroom.open(player(server)); } }

    public static final class Vow_ { public static void run(MinecraftServer server) { Vows.open(player(server)); } }

    /** 첫 번째 저주를 고릅니다. */
    public static final class Pick { public static void run(MinecraftServer server) { all(server, AbstractResourceVillagerEntity.class).forEach(one -> AbyssRun.choose(player(server), one.getId(), 0)); } }

    public static final class Enter { public static void run(MinecraftServer server) { all(server, AbyssGateEntity.class).forEach(one -> AbyssGateEntity.enter(player(server), one.getId())); } }

    public static final class Deeper { public static void run(MinecraftServer server) { all(server, AbstractResourceVillagerEntity.class).forEach(one -> AbyssRun.fork(player(server), one.getId(), true)); } }

    public static final class Leave { public static void run(MinecraftServer server) { all(server, AbstractResourceVillagerEntity.class).forEach(one -> AbyssRun.fork(player(server), one.getId(), false)); } }

    public static final class Duel { public static void run(MinecraftServer server) { TrueDevilEntity.start(all(server, AbstractResourceVillagerEntity.class).get(0), player(server)); } }

    /** 공격을 순서대로 하나씩 */
    public static final class Next {
        public static void run(MinecraftServer server) throws Exception {
            Attack attack = Attack.values()[next++ % Attack.values().length];
            System.out.println("SHOT attack " + attack);
            var cast = DevilAttacks.class.getDeclaredMethod("cast", Attack.class);
            cast.setAccessible(true);
            cast.invoke(attacks(devil(server)), attack);
        }
    }

    public static final class Weak { public static void run(MinecraftServer server) { TrueDevilEntity devil = devil(server); devil.setHealth(devil.getMaxHealth() * 0.32F); } }

    public static final class Last { public static void run(MinecraftServer server) { TrueDevilEntity devil = devil(server); devil.setHealth(101.0F); devil.hurt(net.minecraft.world.damagesource.DamageSource.playerAttack(player(server)), 500.0F); } }

    public static final class State {
        public static void run(MinecraftServer server) {
            all(server, TrueDevilEntity.class).forEach(one -> System.out.println("SHOT devil hp=" + one.getHealth() + " phase=" + one.phase() + " fake=" + one.isFake() + " clip=" + one.clip()));
            all(server, AbstractResourceVillagerEntity.class).forEach(one -> System.out.println("SHOT villager hp=" + one.getHealth() + " dueling=" + TrueDevilEntity.isDueling(one) + " abyss=" + AbyssRun.isOn(one) + " foes=" + one.countWaveZombies() + " data=" + one.getPersistentData()));
            System.out.println("SHOT records " + DareRecords.get((ServerLevel) player(server).level).save(new net.minecraft.nbt.CompoundTag()));
            System.out.println("SHOT bag " + player(server).getInventory().items.stream().filter(stack -> !stack.isEmpty()).toList());
        }
    }

    /** 심연의 저주를 여러 개 걸고 층의 남은 시간을 줄입니다. 부를 때마다 다음 묶음 */
    public static final class Curses {
        private static int set;
        private static final changmin.changmin_villager_turret.dare.abyss.Curse[] ALL = changmin.changmin_villager_turret.dare.abyss.Curse.values();

        public static void run(MinecraftServer server) {
            int from = set++ * 14;
            int[] curses = java.util.stream.IntStream.range(from, Math.min(ALL.length, from + 14)).toArray();
            all(server, AbstractResourceVillagerEntity.class).forEach(one -> {
                net.minecraft.nbt.CompoundTag run = one.getPersistentData().getCompound("cvt_abyss");
                run.putIntArray("Curses", curses);
                run.remove("Offer");
                run.putInt("Floor", 11);
                run.putInt("Left", 1);
            });
            System.out.println("SHOT curses " + java.util.Arrays.stream(curses).mapToObj(i -> ALL[i].name()).toList());
        }
    }

    /** 남은 좀비를 없애고 층을 끝냅니다. */
    public static final class EndFloor {
        public static void run(MinecraftServer server) {
            all(server, AbstractResourceVillagerEntity.class).forEach(one -> {
                one.allFoes().forEach(Entity::discard);
                one.getPersistentData().getCompound("cvt_abyss").putInt("Left", 1);
            });
        }
    }

    public static final class Fork5 { public static void run(MinecraftServer server) { all(server, AbstractResourceVillagerEntity.class).forEach(one -> one.getPersistentData().getCompound("cvt_abyss").putInt("Floor", 15)); } }
}
