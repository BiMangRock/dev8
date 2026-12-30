package changmin.changmin_villager_turret.queen;

import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** 각성한 여왕이 지나간 자리에 떨어지는 금화. 화면에만 있는 그림이고, 피해는 서버에서 따로 줍니다. */
public final class CoinRain {

    /** 날아갈 때 초마다 떨어지는 수 (단계별). 멈춰 있을 때는 그 40% */
    private static final double[] PER_SECOND = {3.0D, 5.0D, 8.0D, 13.0D};
    private static final int[] RING = {10, 14, 20, 28};
    private static final int REST_TICKS = 40;
    private static final int LIFE_TICKS = 160;
    private static final double GRAVITY = 300.0D / 32.0D / 400.0D;

    public static final class Coin {
        public double x, y, z, xo, yo, zo;
        private double vx, vy, vz;
        private int age;
        private int rested = -1;
        public final float yaw;
        public final float spin;

        private Coin(double x, double y, double z, double vx, double vy, double vz, RandomSource random) {
            this.x = this.xo = x;
            this.y = this.yo = y;
            this.z = this.zo = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.yaw = random.nextFloat() * 360.0F;
            this.spin = 20.0F + random.nextFloat() * 25.0F;
        }

        public boolean isResting() { return this.rested >= 0; }

        /** 공중에서 구른 각도 */
        public float roll(float partialTick) { return isResting() ? 90.0F : (this.age + partialTick) * this.spin; }

        /** 사라지기 직전에 작아집니다. */
        public float size(float partialTick) {
            return isResting() ? Mth.clamp((REST_TICKS - this.rested - partialTick) / 6.0F, 0.0F, 1.0F) : 1.0F;
        }
    }

    private final List<Coin> coins = new ArrayList<>();
    private double drip;

    public List<Coin> coins() { return this.coins; }

    void tick(GoldenQueenEntity queen, boolean raining, boolean moving) {
        RandomSource random = queen.getRandom();
        if (raining) {
            this.drip += PER_SECOND[queen.tier()] / 20.0D * (moving ? 1.0D : 0.4D);
            for (; this.drip >= 1.0D; this.drip--) {
                double angle = random.nextDouble() * Math.PI * 2.0D;
                double out = 0.2D + random.nextDouble() * 0.7D;
                this.coins.add(new Coin(queen.getX() + Math.cos(angle) * out, queen.getY() + 1.5D + random.nextDouble() * 0.8D,
                        queen.getZ() + Math.sin(angle) * out, Math.cos(angle) * 0.02D, 0.03D, Math.sin(angle) * 0.02D, random));
            }
        }
        for (Coin coin : this.coins) step(queen, coin);
        this.coins.removeIf(coin -> coin.rested >= REST_TICKS || coin.age > LIFE_TICKS);
    }

    /** 공중에서 두 바퀴 돌며 금화를 둥글게 흩뿌립니다. */
    void ring(GoldenQueenEntity queen) {
        int count = RING[queen.tier()];
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 2.0D / count;
            this.coins.add(new Coin(queen.getX() + Math.cos(angle) * 0.8D, queen.getY() + 2.1D, queen.getZ() + Math.sin(angle) * 0.8D,
                    Math.cos(angle) * 0.2D, 0.12D, Math.sin(angle) * 0.2D, queen.getRandom()));
        }
    }

    private static void step(GoldenQueenEntity queen, Coin coin) {
        coin.xo = coin.x;
        coin.yo = coin.y;
        coin.zo = coin.z;
        coin.age++;
        if (coin.isResting()) {
            coin.rested++;
            return;
        }
        coin.vy -= GRAVITY;
        coin.x += coin.vx;
        coin.y += coin.vy;
        coin.z += coin.vz;
        BlockPos pos = BlockPos.containing(coin.x, coin.y, coin.z);
        VoxelShape shape = queen.level().getBlockState(pos).getCollisionShape(queen.level(), pos);
        if (shape.isEmpty()) return;
        double top = pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
        if (coin.y > top || coin.yo < top - 0.6D) return;
        coin.y = top;
        if (coin.vy < -0.18D) {
            coin.vy *= -0.3D;
            coin.vx *= 0.5D;
            coin.vz *= 0.5D;
        } else {
            coin.rested = 0;
        }
    }
}
