package changmin.changmin_villager_turret.potions.client;

import net.minecraft.util.Mth;

/** 경험치: 머리 위 책이 구슬을 모아 별을 키웁니다. 별의 크기는 다음 레벨까지 찬 정도이고, 레벨이 오르면 터집니다. */
final class WisdomFx extends PotionFx {

    private final Part left = Part.of("cover_left");
    private final Part right = Part.of("cover_right");
    private final Part page = Part.of("page");
    private final Part book = this.still.add(Part.group(this.left, this.right, this.page));
    private final Part star = this.still.add(Part.of("star"));
    private final Orb[] orbs = new Orb[14];
    private float time;
    private float size = 0.5F;
    private float flash;
    private float flip;
    private float wait;
    private int next;

    private final class Orb {
        final Part part = WisdomFx.this.still.add(Part.of("orb"));
        float x, y, z, time = 2.0F, seconds = 1.0F, phase;
    }

    WisdomFx() {
        for (int i = 0; i < this.orbs.length; i++) this.orbs[i] = new Orb();
        this.page.y = 3.2F;
    }

    private float bookY() {
        return 82.0F + ABOVE_NAME + this.lift + Mth.sin(this.time * 1.5F) * 1.3F;
    }

    /** 구슬 하나를 이 자리에서 책으로 날려 보냅니다. */
    private void send(float x, float y, float z, float seconds, float late) {
        Orb orb = this.orbs[this.next++ % this.orbs.length];
        orb.x = x;
        orb.y = y;
        orb.z = z;
        orb.seconds = seconds;
        orb.time = -late;
        orb.phase = between(0.0F, TURN);
    }

    @Override
    void step(float e, float q, float dt) {
        this.time += dt;
        this.flash = Math.max(0.0F, this.flash - dt * 1.4F);
        float y = this.bookY();
        float open = ease(0.25F, 0.75F, e) * (1.0F - leaving(0.25F, 0.7F, q)), lean = Mth.lerp(open, 1.5F, 0.2F);
        this.book.grow(pop(0.0F, 0.35F, e) * (1.0F - leaving(0.55F, 1.0F, q)));
        this.book.move(0.0F, y - 1.0F, 0.0F);
        this.book.turn(0.16F, Mth.sin(this.time * 0.5F) * 0.22F, 0.0F);
        this.left.turnZ = -lean;
        this.right.turnZ = lean;
        this.flip += dt * (this.fighting ? 1.0F : 0.7F);
        float leaf = this.flip % 2.2F / 0.6F;
        this.page.visible = open > 0.98F && leaf < 1.0F;
        this.page.turnZ = 0.25F + 2.6F * ease(0.0F, 1.0F, leaf);

        if (q < 0.0F && e > 0.5F && (this.wait -= dt) <= 0.0F) {
            this.wait = e < 1.6F ? 0.11F : this.fighting ? 1.5F : 0.62F;
            float a = between(0.0F, TURN), r = between(62.0F, 92.0F);
            this.send(Mth.cos(a) * r, 5.0F, Mth.sin(a) * r, 1.4F, 0.0F);
        }
        for (Orb orb : this.orbs) this.fly(orb, y, q, dt);

        this.size += (0.52F + 0.5F * this.growth - this.size) * (1.0F - (float) Math.exp(-dt * 7.0F));
        float shown = ease(0.7F, 1.1F, e) * (1.0F - leaving(0.0F, 0.55F, q));
        this.star.grow(shown * (this.size + 0.16F * bump(0.0F, 1.0F, this.flash)));
        this.star.move(0.0F, y + 9.0F + 15.0F * this.size + 3.0F * shown, 0.0F);
        this.star.turnY = this.time * 1.1F;
        if (passed(0.3F, q, dt)) {
            for (int i = 0; i < 18; i++) {
                this.sparks.add(wide(14.0F), y + 14.0F + wide(10.0F), wide(14.0F), any(0xA8E34A, 0x7CC832, 0x549F20), between(2.4F, 4.4F), between(0.7F, 1.0F))
                        .speed(wide(26.0F), -between(8.0F, 28.0F), wide(26.0F)).fall(40.0F);
            }
        }
    }

    private void fly(Orb orb, float bookY, float q, float dt) {
        float before = orb.time;
        if (before > orb.seconds) {
            orb.part.visible = false;
            return;
        }
        orb.time += dt;
        float k = Mth.clamp(orb.time / orb.seconds, 0.0F, 1.0F), left = 1.0F - k, r = 1.0F - k * k, a = k * 2.6F;
        float x = orb.x * r, z = orb.z * r;
        orb.part.move(x * Mth.cos(a) - z * Mth.sin(a),
                Mth.lerp(k * k * (3.0F - 2.0F * k), orb.y, bookY + 6.0F) + Math.abs(Mth.sin(Math.min(1.0F, k * 2.2F) * Mth.PI)) * 7.0F * left,
                x * Mth.sin(a) + z * Mth.cos(a));
        orb.part.turn(this.time * 2.0F, this.time * 2.6F, 0.0F);
        orb.part.grow((0.75F + 0.25F * Mth.sin(this.time * 7.0F + orb.phase)) * Math.min(1.0F, Math.min(k * 8.0F, 0.35F + left * 3.0F)));
        if (orb.time <= 0.0F || q >= 0.5F) orb.part.visible = false;
        if (orb.time > orb.seconds) {
            orb.part.visible = false;
            if (q < 0.0F) this.flash = Math.max(this.flash, 0.35F);
        }
    }

    @Override
    void levelUp() {
        this.flash = 1.0F;
        float y = this.bookY();
        for (int i = 0; i < 34; i++) {
            float a = i / 34.0F * TURN, v = between(34.0F, 74.0F);
            this.sparks.add(0.0F, y + 20.0F, 0.0F, any(0xFFD348, 0xFFF0A0, 0xA8E34A, 0x7CC832), between(3.0F, 6.4F), between(0.8F, 1.3F))
                    .speed(Mth.cos(a) * v, between(20.0F, 70.0F), Mth.sin(a) * v).fall(100.0F);
        }
    }

    @Override
    void kill(float x, float y, float z) {
        for (int i = 0; i < 4; i++) {
            this.send(x + wide(16.0F), y + between(8.0F, 22.0F), z + wide(16.0F), between(1.1F, 1.4F), i * 0.07F);
        }
    }
}
