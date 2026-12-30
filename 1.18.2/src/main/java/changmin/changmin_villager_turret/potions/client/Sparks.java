package changmin.changmin_villager_turret.potions.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;

import java.util.ArrayDeque;
import java.util.Deque;

/** 튀고 떨어지는 작은 네모 조각들. 흐려지지 않고 작아지며 사라집니다. 자리는 터렛에서 본 것이고 길이는 1/32블록 */
final class Sparks {

    private static final int MOST = 180;

    static final class Spark {
        float x, y, z, vx, vy, vz, fall, size, life, all, turn;
        int color, end;
        boolean hot;

        Spark speed(float x, float y, float z) {
            this.vx = x;
            this.vy = y;
            this.vz = z;
            return this;
        }

        /** 아래로 당기는 힘. 음수면 떠오릅니다. */
        Spark fall(float fall) {
            this.fall = fall;
            return this;
        }

        /** 스스로 빛나고, 식으면서 이 색이 됩니다. */
        Spark hot(int end) {
            this.hot = true;
            this.end = end;
            return this;
        }
    }

    private final Deque<Spark> list = new ArrayDeque<>();

    Spark add(float x, float y, float z, int color, float size, float life) {
        if (this.list.size() >= MOST) this.list.removeFirst();
        Spark s = new Spark();
        s.x = x;
        s.y = y;
        s.z = z;
        s.color = s.end = color;
        s.size = size;
        s.life = s.all = life;
        s.turn = (float) (Math.random() * Math.PI);
        this.list.add(s);
        return s;
    }

    boolean isEmpty() {
        return this.list.isEmpty();
    }

    void step(float dt) {
        this.list.removeIf(s -> (s.life -= dt) <= 0.0F);
        for (Spark s : this.list) {
            s.vy -= s.fall * dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.z += s.vz * dt;
            if (s.fall > 0.0F && s.y < s.size * 0.5F) {
                s.y = s.size * 0.5F;
                s.vy = -s.vy * 0.25F;
                s.vx *= 0.5F;
                s.vz *= 0.5F;
            }
        }
    }

    int draw(PoseStack stack, VertexConsumer out, int light) {
        VoxelShape cube = VoxelShape.get("cube");
        for (Spark s : this.list) {
            float k = s.life / s.all;
            stack.pushPose();
            stack.translate(s.x, s.y, s.z);
            if (!s.hot) stack.mulPose(Vector3f.YP.rotation(s.turn));
            float size = s.size * Mth.clamp(k * 2.0F, 0.0F, 1.0F);
            stack.scale(size, size, size);
            cube.drawPlain(stack.last(), out, s.hot ? LightTexture.FULL_BRIGHT : light, VoxelShape.mix(s.end, s.color, k));
            stack.popPose();
        }
        return this.list.size() * cube.faces();
    }
}
