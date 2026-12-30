package cvtauto;

import changmin.changmin_villager_turret.allies.gold.*;
import changmin.changmin_villager_turret.allies.hero.AllySummons;
import changmin.changmin_villager_turret.api.WaveEvent;
import com.mojang.brigadier.arguments.*;
import net.minecraft.commands.*;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 자동 시험에서만 쓰는 명령어: 황금 땅, 굳은 몹, 잠깐 부른 영웅 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class AlliesCommands {
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cvt_gild").then(Commands.argument("who", EntityArgument.entities()).executes(c -> { int n = 0; for (var x : EntityArgument.getEntities(c, "who")) if (x instanceof LivingEntity l && GoldRules.gild(c.getSource().getLevel(), l, 0)) n++; System.out.println("SHOT gilded " + n); return n; })));
        e.getDispatcher().register(Commands.literal("cvt_ground").then(Commands.argument("pos", BlockPosArgument.blockPos()).then(Commands.argument("r", DoubleArgumentType.doubleArg()).then(Commands.argument("ticks", IntegerArgumentType.integer()).executes(c -> { GoldenGround.spread(c.getSource().getLevel(), BlockPosArgument.getLoadedBlockPos(c, "pos"), DoubleArgumentType.getDouble(c, "r"), IntegerArgumentType.getInteger(c, "ticks")); return 1; })))));
        e.getDispatcher().register(Commands.literal("cvt_hero").then(Commands.argument("which", IntegerArgumentType.integer()).then(Commands.argument("pos", Vec3Argument.vec3()).executes(c -> { Vec3 p = Vec3Argument.getVec3(c, "pos"); var h = IntegerArgumentType.getInteger(c, "which") == 0 ? AllySummons.healerHero(c.getSource().getLevel(), p, 0) : AllySummons.goddessOfFlame(c.getSource().getLevel(), p, 0); System.out.println("SHOT hero " + h); return 1; }))));
        e.getDispatcher().register(Commands.literal("cvt_cast").executes(c -> { var p = c.getSource().getServer().getPlayerList().getPlayers().get(0); p.getCooldowns().removeCooldown(p.getMainHandItem().getItem()); p.gameMode.useItem(p, p.level(), p.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND); System.out.println("SHOT cast, damage " + p.getMainHandItem().getDamageValue()); return 1; }));
        e.getDispatcher().register(Commands.literal("cvt_wave_end").then(Commands.argument("who", EntityArgument.entity()).executes(c -> { net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new WaveEvent.Ended((changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity) EntityArgument.getEntity(c, "who"), 1, 1, false, true, true, 1, false)); return 1; })));
        // 박쥐를 알로 거뒀다가 옆자리에 다시 놓기
        e.getDispatcher().register(Commands.literal("cvt_bat_move").then(Commands.argument("to", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c -> { var level = c.getSource().getLevel(); for (var x : com.google.common.collect.Lists.newArrayList(level.getAllEntities())) if (x instanceof changmin.changmin_villager_turret.allies.bat.GoldenBatEntity b) { var egg = changmin.changmin_villager_turret.feature.turret.common.TurretInteractionHandler.packTurret(b); System.out.println("SHOT egg " + egg.getItem()); b.discard(); b.getType().spawn(level, egg, null, net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(c, "to"), net.minecraft.world.entity.MobSpawnType.SPAWN_EGG, false, false); } return 1; })));
        e.getDispatcher().register(Commands.literal("cvt_bat_rally").then(Commands.argument("to", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c -> { for (var x : c.getSource().getLevel().getAllEntities()) if (x instanceof changmin.changmin_villager_turret.allies.bat.GoldenBatEntity b) System.out.println("SHOT rally " + changmin.changmin_villager_turret.combat.carry.CarryMode.setOn(b, true) + " " + b.rallyTo(net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(c, "to"))); return 1; })));
        e.getDispatcher().register(Commands.literal("cvt_bat_xp").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { for (var x : c.getSource().getLevel().getAllEntities()) if (x instanceof changmin.changmin_villager_turret.allies.bat.GoldenBatEntity b) b.addXp(IntegerArgumentType.getInteger(c, "n")); return 1; })));
        e.getDispatcher().register(Commands.literal("cvt_hud").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { net.minecraft.client.Minecraft.getInstance().options.hideGui = IntegerArgumentType.getInteger(c, "n") == 0; return 1; })));
        e.getDispatcher().register(Commands.literal("cvt_view").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { net.minecraft.client.Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.values()[IntegerArgumentType.getInteger(c, "n")]); return 1; })));
    }
    /** 세계를 저장하고 나갔다가 다시 들어온다 */
    static void relog(net.minecraft.client.Minecraft mc) {
        String id = mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString();
        mc.level.disconnect(); mc.clearLevel(new net.minecraft.client.gui.screens.TitleScreen()); mc.createWorldOpenFlows().loadLevel(new net.minecraft.client.gui.screens.TitleScreen(), id);
    }
}
