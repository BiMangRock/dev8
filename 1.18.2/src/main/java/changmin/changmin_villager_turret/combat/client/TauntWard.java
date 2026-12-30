package changmin.changmin_villager_turret.combat.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix3f;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

/**
 * 탱커의 도발 보호막. 종이 울리면 사슬로 이은 방패 조각 여덟이 땅에서 솟아 둘레를 돌고,
 * 맞으면 그쪽 조각이 막았다가 되받아치고, 도발이 끝나면 하나씩 부서집니다. 도발에 걸린 적 위에는 붉은 방패가 뜹니다.
 * 화면에만 있는 것이라 서버의 값은 도발 중인지와 맞은 순간만 씁니다. 길이 단위는 1/32블록입니다.
 */
public final class TauntWard {

    private static final ResourceLocation TEXTURE = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/taunt_ward.png");
    private static final int COUNT = 8;
    private static final float GAP = Mth.TWO_PI / COUNT;
    private static final float OUT = 45.0F;
    private static final float LOW = 5.0F;
    /** 도발을 시작하고 첫 종이 울리는 때, 방패로 땅을 치는 때(초) */
    private static final float BELL = 1.5F;
    private static final float SLAM = 0.62F;

    // 텍스처 한 줄에 놓인 색의 순서
    private static final int RIM = 0, IRON = 1, RED = 2, GOLD = 3, CHAIN = 4, DARK = 5, MARK = 6, EYE = 7;

    /** 크기, 색, 가운데 자리, z축 기울기 */
    private record Box(float w, float h, float d, int color, float x, float y, float z, float roll) {}

    private static final List<Box> PLATE = plate();
    private static final List<Box> LINK = link();
    private static final List<Box> SIGN = sign();

    private static final Map<TankerTurretEntity, TauntWard> WARDS = new WeakHashMap<>();

    private final Random random = new Random();
    private final Plate[] plates = new Plate[COUNT];
    private final boolean[] links = new boolean[COUNT];
    private final List<Shard> shards = new ArrayList<>();
    private List<LivingEntity> lured = List.of();
    private double last = Double.NaN;
    /** 도발이 시작된 뒤의 시간. 음수면 꺼져 있음 */
    private float taunt = -1.0F;
    private boolean on;
    private float time;
    private float falling;
    private float spin;
    private float turn;
    private int seenHurt;
    private float bash;
    private float bashAt;
    private float marks;

    private static final class Plate {
        float out, speed, flash, y;
        boolean alive = true;
    }

    private static final class Shard {
        Box box;
        float x, y, z, vx, vy, vz, rx, ry, rz, wx, wy, wz, life;
    }

    private TauntWard() {}

    // ───────────────────── 모양 ─────────────────────

    private static List<Box> plate() {
        List<Box> list = new ArrayList<>();
        list.add(box(17, 17, 2.4F, IRON, 0, 16.5F, 0));
        list.add(box(13, 4, 2.4F, IRON, 0, 6, 0));
        list.add(box(7, 4, 2.4F, IRON, 0, 2, 0));
        list.add(box(19, 2.6F, 4, RIM, 0, 26, 0.3F));
        for (int x = -1; x <= 1; x += 2) {
            list.add(box(2.4F, 17, 3.8F, RIM, x * 8.4F, 16.4F, 0.3F));
            list.add(box(2.4F, 4.6F, 3.8F, RIM, x * 6.2F, 5.8F, 0.3F));
            list.add(box(3.4F, 3, 3.8F, RIM, x * 3.4F, 2.2F, 0.3F));
            list.add(box(3, 3, 5, GOLD, x * 8.2F, 26, 0.4F));
        }
        list.add(box(4, 2.6F, 3.8F, RIM, 0, -0.2F, 0.3F));
        list.add(box(12.4F, 15, 1.4F, RED, 0, 16.6F, 1.7F));
        list.add(box(8, 4, 1.4F, RED, 0, 7, 1.7F));
        list.add(box(2.6F, 19, 1.4F, RIM, 0, 15.4F, 2.5F));
        list.add(box(12.4F, 2.6F, 1.4F, RIM, 0, 18, 2.5F));
        list.add(box(6, 6, 2.6F, GOLD, 0, 18, 3.4F));
        list.add(box(2.8F, 2.8F, 2.4F, RIM, 0, 18, 5.2F));
        list.add(box(3, 15, 2, RIM, 0, 16, -2));
        return list;
    }

    private static List<Box> link() {
        List<Box> list = new ArrayList<>();
        for (int i = -2; i <= 2; i++) {
            boolean flat = i % 2 != 0;
            float half = i / 2.0F;
            list.add(new Box(4.6F, flat ? 1.4F : 3.2F, flat ? 3.2F : 1.4F, CHAIN, i * 3.7F, 21.0F - 2.6F * (1.0F - half * half), 0.0F, i * 0.12F));
        }
        return list;
    }

    private static List<Box> sign() {
        List<Box> list = new ArrayList<>();
        float[][] rows = {{19, 11, 4}, {15, 4, -3}, {10, 4, -6.5F}, {4.6F, 3, -9.5F}};
        for (float[] r : rows) {
            boolean top = r[2] == 4.0F;
            list.add(box(r[0], r[1], 3.6F, DARK, 0, r[2], 0));
            list.add(box(r[0] - 3.4F, r[1] - (top ? 2.6F : 0.2F), 5.4F, MARK, 0, r[2] + (top ? 0 : 1), 0));
        }
        for (int s = -1; s <= 1; s += 2) {
            list.add(box(4, 6, 3.8F, DARK, s * 7.6F, 11, 0));
            list.add(new Box(6, 2.8F, 7.4F, EYE, s * 4, 3, 0, s * 0.5F));
            list.add(new Box(7.6F, 2, 7, DARK, s * 4.2F, 6, 0, s * 0.5F));
        }
        list.add(box(6, 1.8F, 7, DARK, 0, -3.4F, 0));
        return list;
    }

    private static Box box(float w, float h, float d, int color, float x, float y, float z) {
        return new Box(w, h, d, color, x, y, z, 0.0F);
    }

    // ───────────────────── 움직임 ─────────────────────

    public static void render(TankerTurretEntity tanker, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        TauntWard ward = WARDS.get(tanker);
        if (ward == null) {
            if (!tanker.getIsTaunting()) return;
            WARDS.put(tanker, ward = new TauntWard());
        }
        double now = (tanker.tickCount + partialTick) / 20.0D;
        float dt = Double.isNaN(ward.last) ? 0.0F : (float) Mth.clamp(now - ward.last, 0.0D, 0.1D);
        ward.last = now;
        ward.step(tanker, dt);
        if (!ward.on && ward.shards.isEmpty() && ward.taunt < 0.0F && ward.marks <= 0.0F) {
            WARDS.remove(tanker);
            return;
        }
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        stack.pushPose();
        stack.scale(1.0F / 32.0F, 1.0F / 32.0F, 1.0F / 32.0F);
        ward.draw(stack, out, light);
        ward.drawSigns(tanker, partialTick, stack, out);
        stack.popPose();
    }

    private void step(TankerTurretEntity tanker, float dt) {
        boolean taunting = tanker.getIsTaunting() && tanker.isAlive();
        float before = this.taunt;
        this.taunt = taunting ? Math.max(0.0F, this.taunt) + dt : -1.0F;
        if (before < SLAM && this.taunt >= SLAM) this.quake(tanker, 2.4D);
        for (float bell : new float[]{BELL, 1.86F, 2.22F}) if (before < bell && this.taunt >= bell) this.quake(tanker, 4.0D);
        if (taunting && !this.on && this.taunt >= BELL) this.rise();
        if (this.on) this.move(tanker, dt, taunting);
        this.marks = Mth.clamp(this.marks + (taunting && this.taunt >= BELL ? dt : -dt) * 4.0F, 0.0F, 1.0F);
        if (taunting && tanker.tickCount % 10 == 0 || this.lured.isEmpty() && this.marks > 0.0F) {
            this.lured = Foes.around(tanker.level, tanker.position(), changmin.changmin_villager_turret.potions.TurretPotions.range(tanker, 10.0D), 6.0D, true);
        }
        for (Iterator<Shard> it = this.shards.iterator(); it.hasNext(); ) {
            Shard s = it.next();
            s.life -= dt;
            s.vy -= 230.0F * dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.z += s.vz * dt;
            if (s.y < 1.4F) {
                s.y = 1.4F;
                s.vy = Math.abs(s.vy) * 0.28F;
                s.vx *= 0.6F;
                s.vz *= 0.6F;
                s.wx *= 0.5F;
                s.wy *= 0.5F;
                s.wz *= 0.5F;
            }
            s.rx += s.wx * dt;
            s.ry += s.wy * dt;
            s.rz += s.wz * dt;
            if (s.life <= 0.0F) it.remove();
        }
    }

    private void rise() {
        this.on = true;
        this.time = this.falling = this.spin = this.turn = this.bash = 0.0F;
        for (int i = 0; i < COUNT; i++) {
            this.plates[i] = new Plate();
            this.links[i] = true;
        }
    }

    private void move(TankerTurretEntity tanker, float dt, boolean taunting) {
        this.time += dt;
        float step = this.turn * Math.min(1.0F, dt * 14.0F);
        this.turn -= step;
        this.spin += step + (Math.abs(this.turn) > 0.02F ? 0.0F : 0.5F * dt);

        // 맞은 순간: 가장 가까운 적 쪽 조각이 돌아와 막고, 0.4초 뒤에 되받아칩니다
        if (tanker.hurtTime > this.seenHurt && this.falling == 0.0F) {
            LivingEntity attacker = null;
            for (LivingEntity foe : this.lured) if (foe.isAlive() && (attacker == null || foe.distanceToSqr(tanker) < attacker.distanceToSqr(tanker))) attacker = foe;
            if (attacker != null) {
                this.bashAt = (float) Math.atan2(attacker.getX() - tanker.getX(), tanker.getZ() - attacker.getZ());
                this.hit(this.bashAt, 215.0F);
                this.bash = 0.4F;
                double reach = (OUT + 5.0F) / 32.0F;
                for (int i = 0; i < 5; i++) {
                    tanker.level.addParticle(ParticleTypes.CRIT, tanker.getX() + Math.sin(this.bashAt) * reach, tanker.getY() + 0.75D,
                            tanker.getZ() - Math.cos(this.bashAt) * reach, this.random.nextGaussian() * 0.2D, 0.2D, this.random.nextGaussian() * 0.2D);
                }
            }
        }
        this.seenHurt = tanker.hurtTime;
        if (this.bash > 0.0F && (this.bash -= dt) <= 0.0F) this.hit(this.bashAt, -330.0F);

        for (int i = 0; i < COUNT; i++) {
            Plate p = this.plates[i];
            // 용수철은 잘게 나눠 풀어야 프레임이 낮아도 튀지 않습니다
            for (float left = dt; left > 0.0F; left -= 0.01F) {
                float h = Math.min(left, 0.01F);
                p.speed += (-230.0F * p.out - 13.0F * p.speed) * h;
                p.out += p.speed * h;
            }
            p.flash = Math.max(0.0F, p.flash - dt * 2.6F);
            p.y = LOW + (overshoot((this.time - wait(i)) / 0.42F) - 1.0F) * 36.0F + 1.3F * Mth.sin(this.time * 2.2F + i * 2.4F) * Math.min(1.0F, this.time);
        }
        if (!taunting) {
            float before = this.falling;
            this.falling += dt;
            boolean any = false;
            for (int i = 0; i < COUNT; i++) {
                float at = 0.12F + i * 0.13F;
                if (before < at && this.falling >= at) this.snap(i * 3 % COUNT);
                any |= this.plates[i].alive;
            }
            if (!any) this.on = false;
        }
    }

    private static float wait(int i) {
        return (i * 3 % COUNT) * 0.05F;
    }

    /** 살짝 넘쳤다 돌아오는 0~1 */
    private static float overshoot(float k) {
        k = Mth.clamp(k, 0.0F, 1.0F) - 1.0F;
        return 1.0F + 2.4F * k * k * k + 1.4F * k * k;
    }

    private static float wrap(float a) {
        a %= Mth.TWO_PI;
        return a > Mth.PI ? a - Mth.TWO_PI : a < -Mth.PI ? a + Mth.TWO_PI : a;
    }

    private void hit(float angle, float power) {
        if (this.falling > 0.0F) return;
        int near = 0;
        for (int i = 1; i < COUNT; i++) {
            if (Math.abs(wrap(angle - i * GAP - this.spin)) < Math.abs(wrap(angle - near * GAP - this.spin))) near = i;
        }
        this.turn = wrap(angle - near * GAP - this.spin);
        this.plates[near].speed -= power;
        this.plates[near].flash = 1.0F;
        for (int side : new int[]{(near + 1) % COUNT, (near + COUNT - 1) % COUNT}) {
            this.plates[side].speed -= power * 0.3F;
            this.plates[side].flash = Math.max(this.plates[side].flash, 0.25F);
        }
    }

    /** 조각 하나가 부서지고 이어진 사슬도 떨어집니다. */
    private void snap(int i) {
        Plate p = this.plates[i];
        if (!p.alive) return;
        p.alive = false;
        this.crumble(PLATE, i * GAP + this.spin, OUT + p.out, p.y, 38.0F);
        for (int k : new int[]{i, (i + COUNT - 1) % COUNT}) {
            if (!this.links[k]) continue;
            this.links[k] = false;
            this.crumble(LINK, (k + 0.5F) * GAP + this.spin, OUT * Mth.cos(GAP / 2.0F), p.y, 14.0F);
        }
    }

    private void crumble(List<Box> boxes, float angle, float radius, float y, float force) {
        float cos = Mth.cos(Mth.PI - angle), sin = Mth.sin(Mth.PI - angle);
        for (Box box : boxes) {
            Shard s = new Shard();
            s.box = new Box(box.w, box.h, box.d, box.color, 0.0F, 0.0F, 0.0F, box.roll);
            s.x = Mth.sin(angle) * radius + box.x * cos + box.z * sin;
            s.y = y + box.y;
            s.z = -Mth.cos(angle) * radius - box.x * sin + box.z * cos;
            s.ry = Mth.PI - angle;
            float w = force * (0.4F + this.random.nextFloat()), b = angle + (this.random.nextFloat() - 0.5F) * 1.4F;
            s.vx = Mth.sin(b) * w;
            s.vz = -Mth.cos(b) * w;
            s.vy = 30.0F + this.random.nextFloat() * 50.0F;
            s.wx = (this.random.nextFloat() - 0.5F) * 12.0F;
            s.wy = (this.random.nextFloat() - 0.5F) * 12.0F;
            s.wz = (this.random.nextFloat() - 0.5F) * 12.0F;
            s.life = 1.0F + this.random.nextFloat() * 0.5F;
            this.shards.add(s);
        }
    }

    /** 방패와 종소리에 땅이 들썩입니다. */
    private void quake(TankerTurretEntity tanker, double reach) {
        for (double r = 1.0D; r <= reach; r += 0.6D) {
            int count = (int) (r * 8.0D);
            for (int i = 0; i < count; i++) {
                double a = (i + this.random.nextDouble()) / count * Mth.TWO_PI;
                Vec3 at = tanker.position().add(Math.sin(a) * r, 0.0D, Math.cos(a) * r);
                BlockPos below = new BlockPos(at).below();
                BlockState ground = tanker.level.getBlockState(below);
                if (!ground.isAir()) tanker.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground).setPos(below), at.x, at.y + 0.05D, at.z, 0.0D, 0.22D, 0.0D);
            }
        }
    }

    // ───────────────────── 그리기 ─────────────────────

    private void draw(PoseStack stack, VertexConsumer out, int light) {
        if (this.on) {
            for (int i = 0; i < COUNT; i++) {
                Plate p = this.plates[i];
                if (!p.alive || this.time <= wait(i)) continue;
                float a = i * GAP + this.spin, r = OUT + p.out;
                float crack = this.falling > 0.0F ? Mth.sin(this.time * 70.0F + i) * 0.05F : 0.0F;
                stack.pushPose();
                stack.translate(Mth.sin(a) * r, p.y, -Mth.cos(a) * r);
                stack.mulPose(Vector3f.YP.rotation(Mth.PI - a));
                stack.mulPose(Vector3f.XP.rotation(0.12F - p.out * 0.018F));
                stack.mulPose(Vector3f.ZP.rotation(crack + 0.03F * Mth.sin(this.time * 1.7F + i)));
                int glow = Math.max(LightTexture.block(light), (int) (p.flash * 15.0F));
                boxes(PLATE, stack, out, LightTexture.pack(glow, LightTexture.sky(light)));
                stack.popPose();
            }
            float grown = Mth.clamp((this.time - 0.75F) * 6.0F, 0.0F, 1.0F);
            for (int i = 0; i < COUNT && grown > 0.0F; i++) {
                if (!this.links[i]) continue;
                Plate p = this.plates[i], n = this.plates[(i + 1) % COUNT];
                float a = (i + 0.5F) * GAP + this.spin, r = (OUT + (p.out + n.out) / 2.0F) * Mth.cos(GAP / 2.0F) + 0.6F;
                stack.pushPose();
                stack.translate(Mth.sin(a) * r, (p.y + n.y) / 2.0F, -Mth.cos(a) * r);
                stack.mulPose(Vector3f.YP.rotation(Mth.PI - a));
                stack.scale(grown, grown, grown);
                boxes(LINK, stack, out, light);
                stack.popPose();
            }
        }
        for (Shard s : this.shards) {
            float size = Math.min(1.0F, s.life * 3.0F);
            stack.pushPose();
            stack.translate(s.x, s.y, s.z);
            stack.mulPose(Vector3f.YP.rotation(s.ry));
            stack.mulPose(Vector3f.XP.rotation(s.rx));
            stack.mulPose(Vector3f.ZP.rotation(s.rz));
            stack.scale(size, size, size);
            box(s.box, stack.last().pose(), stack.last().normal(), out, light);
            stack.popPose();
        }
    }

    /** 도발에 걸린 적 위의 붉은 방패 */
    private void drawSigns(TankerTurretEntity tanker, float partialTick, PoseStack stack, VertexConsumer out) {
        if (this.marks <= 0.0F) return;
        Vec3 from = tanker.getPosition(partialTick);
        var camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for (LivingEntity foe : this.lured) {
            if (!foe.isAlive()) continue;
            Vec3 at = foe.getPosition(partialTick).subtract(from).add(0.0D, foe.getBbHeight() + 0.55D, 0.0D);
            Vec3 world = at.add(from);
            stack.pushPose();
            stack.translate(at.x * 32.0D, at.y * 32.0D + 1.5D * Math.sin(this.last * 4.0D + foe.getId()), at.z * 32.0D);
            stack.mulPose(Vector3f.YP.rotation((float) Math.atan2(camera.x - world.x, camera.z - world.z)));
            float size = 0.7F * overshoot(this.marks);
            stack.scale(size, size, size);
            boxes(SIGN, stack, out, LightTexture.FULL_BRIGHT);
            stack.popPose();
        }
    }

    private static void boxes(List<Box> boxes, PoseStack stack, VertexConsumer out, int light) {
        for (Box box : boxes) {
            if (box.roll == 0.0F) {
                box(box, stack.last().pose(), stack.last().normal(), out, light);
                continue;
            }
            stack.pushPose();
            stack.translate(box.x, box.y, box.z);
            stack.mulPose(Vector3f.ZP.rotation(box.roll));
            stack.translate(-box.x, -box.y, -box.z);
            box(box, stack.last().pose(), stack.last().normal(), out, light);
            stack.popPose();
        }
    }

    private static void box(Box b, Matrix4f pose, Matrix3f normal, VertexConsumer out, int light) {
        float x0 = b.x - b.w / 2, x1 = b.x + b.w / 2, y0 = b.y - b.h / 2, y1 = b.y + b.h / 2, z0 = b.z - b.d / 2, z1 = b.z + b.d / 2;
        face(pose, normal, out, light, b.color, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(pose, normal, out, light, b.color, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        face(pose, normal, out, light, b.color, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(pose, normal, out, light, b.color, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(pose, normal, out, light, b.color, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        face(pose, normal, out, light, b.color, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    }

    private static void face(Matrix4f pose, Matrix3f normal, VertexConsumer out, int light, int color, float nx, float ny, float nz, float... p) {
        for (int i = 0; i < 4; i++) {
            float u = (color + (i == 1 || i == 2 ? 0.99F : 0.01F)) / 8.0F, v = i < 2 ? 0.99F : 0.01F;
            out.vertex(pose, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).color(255, 255, 255, 255).uv(u, v)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(normal, nx, ny, nz).endVertex();
        }
    }
}
