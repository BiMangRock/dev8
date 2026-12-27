package cvtauto;

import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.potions.PotionKind;
import changmin.changmin_villager_turret.potions.TurretPotions;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;

import java.util.Locale;

/** 대본의 potion 명령. potion 이름: 있는 터렛이 모두 마시기, potion stats: 사거리와 체력과 경험치 적기, potion xp N: 경험치 주기 */
final class PotionCheck {

    private PotionCheck() {}

    static void run(Minecraft mc, String[] a) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            for (var entity : server.overworld().getAllEntities()) {
                if (!(entity instanceof LivingEntity turret) || !turret.isAlive()) continue;
                if (a[1].equals("stats") || a[1].equals("xp")) {
                    if (!(turret instanceof AbstractTurretEntity t)) continue;
                    if (a[1].equals("xp")) t.addXp(Integer.parseInt(a[2]));
                    var target = t.getTarget();
                    System.out.printf(Locale.ROOT, "SHOT %s hp=%.2f/%.0f lv=%d xp=%d/%d target=%s dose=%s%n", t.getType().getRegistryName().getPath(), t.getHealth(), t.getMaxHealth(),
                            t.getTurretLevel(), t.getXp(), t.getNeededXp(), target == null ? "-" : String.format(Locale.ROOT, "%.1f", t.distanceTo(target)), TurretPotions.dose(t));
                    continue;
                }
                PotionKind kind = PotionKind.valueOf(a[1].toUpperCase(Locale.ROOT));
                if (TurretPotions.canDrink(turret, kind)) TurretPotions.drink(turret, kind);
            }
        });
    }
}
