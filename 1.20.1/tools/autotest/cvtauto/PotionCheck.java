package cvtauto;

import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.potions.PotionKind;
import changmin.changmin_villager_turret.potions.TurretPotions;
import net.minecraft.client.Minecraft;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;

import java.util.Comparator;
import java.util.Locale;

/** 대본의 potion 명령. potion 이름 [x]: 있는(또는 그 x에 있는) 터렛이 마시기, potion stats: 터렛과 좀비의 상태 적기, potion xp N: 경험치 주기, potion hit N: 가장 가까운 좀비가 때리기, potion shop: 희귀 장터를 여섯 번 뽑아 보기 */
final class PotionCheck {

    private PotionCheck() {}

    static void run(Minecraft mc, String[] a) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            if (a[1].equals("shop")) {
                for (int i = 0; i < 6; i++) {
                    var stock = new changmin.changmin_villager_turret.screens.shop.ShopStock();
                    stock.refresh(0L, 1.0D, net.minecraft.util.RandomSource.create());
                    stock.rare().forEach(deal -> System.out.println("SHOT rare " + deal.name() + " " + deal.result() + " <- " + deal.cost()));
                }
                return;
            }
            for (var entity : server.overworld().getAllEntities()) {
                if (!(entity instanceof LivingEntity turret) || !turret.isAlive()) continue;
                if (a[1].equals("stats") && turret instanceof Zombie) System.out.printf(Locale.ROOT, "SHOT zombie x=%.0f lost=%.2f%n", turret.getX(), turret.getMaxHealth() - turret.getHealth());
                if (a[1].equals("stats") || a[1].equals("xp") || a[1].equals("hit")) {
                    if (!(turret instanceof AbstractTurretEntity t)) continue;
                    if (a[1].equals("xp")) t.addXp(Integer.parseInt(a[2]));
                    if (a[1].equals("hit")) {
                        var foe = server.overworld().getEntitiesOfClass(Zombie.class, t.getBoundingBox().inflate(30)).stream().min(Comparator.comparingDouble(t::distanceToSqr)).orElse(null);
                        if (foe == null) continue;
                        t.invulnerableTime = 0;
                        t.hurt(foe.damageSources().mobAttack(foe), Float.parseFloat(a[2]));
                    }
                    var target = t.getTarget();
                    System.out.printf(Locale.ROOT, "SHOT x=%.0f %s hp=%.2f/%.0f lv=%d xp=%d/%d target=%s dose=%s%n", t.getX(), net.minecraft.world.entity.EntityType.getKey(t.getType()).getPath(), t.getHealth(), t.getMaxHealth(),
                            t.getTurretLevel(), t.getXp(), t.getNeededXp(), target == null ? "-" : String.format(Locale.ROOT, "%.1f", t.distanceTo(target)), TurretPotions.dose(t));
                    continue;
                }
                if (a.length > 2 && Math.abs(turret.getX() - Double.parseDouble(a[2])) > 2.0D) continue;
                PotionKind kind = PotionKind.valueOf(a[1].toUpperCase(Locale.ROOT));
                if (TurretPotions.canDrink(turret, kind)) TurretPotions.drink(turret, kind);
            }
        });
    }
}
