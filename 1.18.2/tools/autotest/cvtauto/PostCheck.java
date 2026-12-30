package cvtauto;

import changmin.changmin_villager_turret.combat.carry.HeroPost;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/** 영웅이 지킬 자리 시험. "call cvtauto.PostCheck"로 시작하고 게임 시간으로 1500틱 뒤 끝납니다. */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public final class PostCheck {
    private static final List<String> HEROES = List.of("cloud_crane", "rock_kid", "tide_anchor", "blood_moon", "golden_queen", "moth_witch", "prism_mage", "night_swallow", "dawn_mage", "seolya");
    private static final int GROUND = -60;
    private static ServerLevel level; private static ServerPlayer player; private static int time = -1;
    private static final class Watch { AbstractTurretEntity hero; String name; Vec3 from, last; double far, walked; }
    private static final List<Watch> free = new ArrayList<>(), pinned = new ArrayList<>();
    private static Watch distant, high, flag; private static final List<LivingEntity> foes = new ArrayList<>();

    private static void check(String what, boolean ok, Object got) { System.out.println("SHOT " + (ok ? "ok " : "BAD ") + what + ": " + got); }
    private static Watch spawn(String id, double x, double z) {
        Watch w = new Watch(); w.name = id; w.hero = (AbstractTurretEntity) EntityType.byString("changmin_villager_turret:" + id).orElseThrow().create(level);
        w.hero.moveTo(x + 0.5, GROUND, z + 0.5, 0, 0); level.addFreshEntity(w.hero); w.from = w.last = w.hero.position(); return w;
    }
    private static HeroPost post(Watch w) { return ((HeroPost.Holder) w.hero).heroPost(); }
    /** 임명장에 자리를 적고 영웅에게 씁니다. 진짜 우클릭과 같은 길로 부릅니다. */
    private static int letter(Watch w, BlockPos block, boolean sneak) {
        ItemStack stack = new ItemStack(ModItems.GUARD_LINKER.get()); player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        if (block != null) stack.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(block), Direction.UP, block, false)));
        player.setShiftKeyDown(sneak); player.interactOn(w.hero, InteractionHand.MAIN_HAND); player.setShiftKeyDown(false); return player.getMainHandItem().getCount();
    }
    public static void run(MinecraftServer server) {
        level = server.overworld(); player = server.getPlayerList().getPlayers().get(0); player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); player.setInvulnerable(true);
        for (int i = 0; i < HEROES.size(); i++) {
            free.add(spawn(HEROES.get(i), -45 + i * 10, 0));
            Watch w = spawn(HEROES.get(i), -45 + i * 10, 40); pinned.add(w);
            check("임명장을 다 씀 " + w.name, letter(w, new BlockPos(-45 + i * 10, GROUND - 1, 45), false) == 0 && !post(w).isFree(), post(w).center()); w.from = post(w).center();
        }
        distant = spawn("cloud_crane", 0, -30); letter(distant, new BlockPos(0, GROUND - 1, 20), false);
        for (int y = 0; y < 8; y++) level.setBlockAndUpdate(new BlockPos(-30, GROUND + y, -30), Blocks.STONE.defaultBlockState());
        high = spawn("dawn_mage", -28, -30); letter(high, new BlockPos(-30, GROUND + 7, -30), false);
        flag = spawn("rock_kid", 30, -30); flag.hero.rallyTo(new BlockPos(30, GROUND, -42)); check("깃발이 부르면 자유가 아님", !post(flag).isFree(), "");
        Watch far = spawn("seolya", 40, -40); check("너무 먼 자리는 안 됨", letter(far, new BlockPos(40, GROUND - 1, 60), false) == 1 && post(far).isFree(), "");
        check("적지 않은 임명장은 안 됨", letter(far, null, false) == 1 && post(far).isFree(), "");
        letter(far, new BlockPos(40, GROUND - 1, -38), false);
        CompoundTag saved = far.hero.saveWithoutId(new CompoundTag());
        check("다시 들어와도 자리가 남음", !post(copy(saved)).isFree(), "");
        CompoundTag egg = saved.copy(); egg.putUUID("UUID", UUID.randomUUID()); check("알에서 다시 놓으면 자유", post(copy(egg)).isFree(), "");
        CompoundTag old = saved.copy(); old.remove("Post"); old.remove("PostOwner"); old.put("Home", NbtUtils.writeBlockPos(BlockPos.ZERO)); old.putUUID("HomeOwner", far.hero.getUUID()); check("예전 저장은 자유", post(copy(old)).isFree(), "");
        check("웅크리고 쓰면 풀리고 임명장은 남음", letter(far, null, true) == 1 && post(far).isFree(), ""); far.hero.discard();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); time = 0;
    }
    private static Watch copy(CompoundTag tag) { Watch w = new Watch(); w.hero = (AbstractTurretEntity) EntityType.byString("changmin_villager_turret:seolya").orElseThrow().create(level); w.hero.load(tag); return w; }
    private static double flat(Vec3 a, Vec3 b) { return a.subtract(b).horizontalDistance(); }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if (time < 0 || e.phase != TickEvent.Phase.END) return; time++;
        for (Watch w : free) { w.walked += flat(w.hero.position(), w.last); w.last = w.hero.position(); w.far = Math.max(w.far, flat(w.last, w.from)); }
        for (Watch w : pinned) { w.walked += flat(w.hero.position(), w.last); w.last = w.hero.position(); if (time > 200) w.far = Math.max(w.far, flat(w.last, w.from)); }
        if (time == 500) {
            check("깃발 곁에 모임", flat(flag.hero.position(), new Vec3(30.5, 0, -41.5)) < 4.5, flag.hero.position()); flag.hero.stopRally(); check("깃발을 거두면 자유", post(flag).isFree(), "");
            check("먼 자리로 옮김", flat(distant.hero.position(), new Vec3(0.5, 0, 20.5)) < 7, distant.hero.position());
        }
        if (time == 700) check("오를 수 없는 자리로 옮김", high.hero.getY() > GROUND + 7, high.hero.position());
        if (time == 1000) {
            for (Watch w : free) { check("자유롭게 다님 " + w.name, w.walked > 8, String.format("걸음 %.1f, 가장 멀리 %.1f", w.walked, w.far)); }
            for (Watch w : pinned) { double reach = post(w).reach(); check("범위 안에서 거닒 " + w.name, w.walked > 8 && w.far <= reach + 1.5, String.format("걸음 %.1f, 가장 멀리 %.1f / %.0f", w.walked, w.far, reach)); }
            for (Watch w : free) { var z = EntityType.ZOMBIE.create(level); z.setNoAi(true); z.setSilent(true); z.moveTo(w.hero.getX(), GROUND, w.hero.getZ() + 9, 0, 0); z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.IRON_HELMET)); level.addFreshEntity(z); foes.add(z); w.last = w.hero.position(); }
        }
        if (time == 1450) {
            check("적을 모두 처치", foes.stream().noneMatch(LivingEntity::isAlive), foes.stream().filter(LivingEntity::isAlive).map(f -> f.position() + " " + f.getHealth()).toList());
            for (Watch w : pinned) check("싸운 뒤에도 범위 " + w.name, w.far <= post(w).reach() + 8, String.format("%.1f", w.far));
            System.out.println("SHOT done"); time = -1;
        }
    }
}
