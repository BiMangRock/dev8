package changmin.changmin_villager_turret.signs.client;

import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.signs.net.HarvestCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 자원 수확 주민이 자원을 내놓을 때 옆에 뜨는 "+3" 글자와 반짝임 */
public final class HarvestArt {

    private static final float SECONDS = 2.4F;
    private static final double LINE = 0.42D;
    private static final int GREEN = 0x7DFFA0;

    private record Harvest(int entity, List<ItemStack> items, long from) {}

    private static final List<Harvest> HARVESTS = new ArrayList<>();

    private HarvestArt() {}

    public static void receive(HarvestCue message) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity villager = level == null ? null : level.getEntity(message.entity());
        if (villager == null) return;
        HARVESTS.removeIf(one -> one.entity == message.entity());
        HARVESTS.add(new Harvest(message.entity(), message.items(), level.getGameTime()));
        for (int i = 0; i < 14; i++) {
            double angle = level.random.nextDouble() * Mth.TWO_PI, out = 0.05D + level.random.nextDouble() * 0.09D;
            level.addParticle(ModParticles.LEVELUP_STAR.get(), villager.getX(), villager.getY(0.75D), villager.getZ(), Math.cos(angle) * out, 0.16D + level.random.nextDouble() * 0.14D, Math.sin(angle) * out);
        }
    }

    static void clear() {
        HARVESTS.clear();
    }

    static void draw(WorldPaint paint, ClientLevel level, float partialTick) {
        if (HARVESTS.isEmpty()) return;
        HARVESTS.removeIf(one -> level.getGameTime() - one.from > SECONDS * 20.0F);
        for (Harvest one : HARVESTS) {
            Entity villager = level.getEntity(one.entity);
            if (villager == null) continue;
            float age = (level.getGameTime() - one.from + partialTick) / 20.0F;
            Vec3 at = villager.getPosition(partialTick);
            if (age < 0.8F) paint.ring(at.x, at.z, at.y + 0.04D, 0.5D + age * 1.6D, 0.08D, GREEN, 1.0F - age / 0.8F);
            double side = villager.getBbWidth() * 0.5D + 1.1D;
            float out = Mth.clamp((SECONDS - age) * 3.0F, 0.0F, 1.0F);
            for (int i = 0; i < one.items.size(); i++) {
                float since = age - 0.1F - i * 0.15F;
                if (since <= 0.0F) continue;
                float pop = DamageNumbers.overshoot(since * 6.0F) * out;
                ItemStack stack = one.items.get(i);
                double up = villager.getBbHeight() * 0.7D + ((one.items.size() - 1) / 2.0D - i) * LINE + Math.min(0.2D, since * 0.25D);
                paint.item(stack, at.add(0.0D, up, 0.0D), side, 0.38F * pop);
                paint.text("+" + stack.getCount(), at.add(0.0D, up, 0.0D), side + 0.5D, 1.8F * pop, stack.is(Items.EMERALD) ? 0xA9FFBF : 0xFFFFFF, 0x1C2A1A, out);
            }
        }
    }
}
