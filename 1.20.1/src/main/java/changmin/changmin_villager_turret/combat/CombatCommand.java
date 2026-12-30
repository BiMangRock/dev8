package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.api.ShotUpgrades;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.combat.ground.GroundSpread;
import changmin.changmin_villager_turret.combat.carry.CarryMode;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 운영자가 시험하는 명령.
 * /turretfx field 이름 [단계]: 효과를 바로 봅니다. ground 종류: 땅을 바꿉니다.
 * upgrade 투사체 단계: 상점에서 산 것으로 칩니다. own 대상: 터렛의 주인이 됩니다.
 * carry 대상 true|false: 캐리 모드를 켜고 끕니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class CombatCommand {

    private CombatCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        List<String> kinds = Arrays.stream(ShotKind.values()).map(kind -> kind.name().toLowerCase(Locale.ROOT)).toList();
        event.getDispatcher().register(Commands.literal("turretfx").requires(source -> source.hasPermission(2))
                .then(Commands.literal("field").then(Commands.argument("kind", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(kinds, builder))
                        .executes(context -> field(context.getSource(), StringArgumentType.getString(context, "kind"), 1))
                        .then(Commands.argument("stage", IntegerArgumentType.integer(1, 3))
                                .executes(context -> field(context.getSource(), StringArgumentType.getString(context, "kind"),
                                        IntegerArgumentType.getInteger(context, "stage"))))))
                .then(Commands.literal("combo").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(Combo.values()).map(combo -> combo.key), builder))
                        .executes(context -> combo(context.getSource(), StringArgumentType.getString(context, "name")))))
                .then(Commands.literal("touch").then(Commands.argument("targets", EntityArgument.entities())
                        .then(Commands.argument("kind", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(Combo.Touch.values()).map(touch -> touch.name().toLowerCase(Locale.ROOT)), builder))
                                .executes(context -> {
                                    Combo.Touch touch = Combo.Touch.valueOf(StringArgumentType.getString(context, "kind").toUpperCase(Locale.ROOT));
                                    int opened = 0;
                                    for (Entity target : EntityArgument.getEntities(context, "targets")) {
                                        if (target instanceof LivingEntity body && Combos.onTouch(context.getSource().getLevel(), touch, body, Vec3.ZERO, null)) opened++;
                                    }
                                    return opened;
                                }))))
                .then(Commands.literal("ground").then(Commands.argument("kind", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("frost", "poison"), builder))
                        .executes(context -> {
                            GroundSpread.Kind kind = StringArgumentType.getString(context, "kind").equals("poison") ? GroundSpread.Kind.POISON : GroundSpread.Kind.FROST;
                            GroundSpread.spread(context.getSource().getLevel(), BlockPos.containing(context.getSource().getPosition()), kind, 1.0D, 1.0D);
                            return 1;
                        })))
                .then(Commands.literal("carry").then(Commands.argument("turrets", EntityArgument.entities())
                        .then(Commands.argument("on", BoolArgumentType.bool()).executes(context -> {
                            int changed = 0;
                            for (Entity turret : EntityArgument.getEntities(context, "turrets")) {
                                if (CarryMode.setOn(turret, BoolArgumentType.getBool(context, "on"))) changed++;
                            }
                            return changed;
                        }))))
                .then(Commands.literal("upgrade").then(Commands.argument("shot", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(ShotUpgrades.ALL, builder))
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, 3)).executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            ShotUpgrades.setLevel(player.serverLevel(), player.getUUID(), StringArgumentType.getString(context, "shot"),
                                    IntegerArgumentType.getInteger(context, "level"));
                            return 1;
                        }))))
                .then(Commands.literal("own").then(Commands.argument("turrets", EntityArgument.entities()).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    Collection<? extends Entity> turrets = EntityArgument.getEntities(context, "turrets");
                    turrets.forEach(turret -> TurretOwnership.setOwner(turret, player.getUUID(), player.getGameProfile().getName()));
                    return turrets.size();
                }))));
    }

    private static int combo(CommandSourceStack source, String name) {
        ServerLevel level = source.getLevel();
        Vec3 at = source.getPosition();
        for (Combo combo : Combo.values()) {
            if (!combo.key.equals(name)) continue;
            LivingEntity victim = combo.heals() ? null : Foes.around(level, at, 1.5D, 3.0D, true).stream()
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(at))).orElse(null);
            Combos.open(level, combo, at, new Vec3(1.0D, 0.0D, 0.0D), victim, null);
            return 1;
        }
        return 0;
    }

    private static int field(CommandSourceStack source, String name, int stage) {
        ServerLevel level = source.getLevel();
        Vec3 at = source.getPosition();
        for (ShotKind kind : ShotKind.values()) {
            if (!kind.name().equalsIgnoreCase(name)) continue;
            if (kind == ShotKind.GHOUL) {
                Fields.openRift(level, at, new Vec3(1.0D, 0.0D, 0.0D), null);
            } else {
                LivingEntity victim = Foes.around(level, at, 1.5D, 3.0D, !kind.isEnemy() && kind != ShotKind.HEART).stream()
                        .min(Comparator.comparingDouble(e -> e.distanceToSqr(at))).orElse(null);
                Fields.open(level, kind, stage, at, victim, Vec3.ZERO, null);
            }
            return 1;
        }
        return 0;
    }
}
