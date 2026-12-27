package changmin.changmin_villager_turret.potions.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** 효과를 이루는 조각. 물건 하나이거나, 함께 움직이는 조각의 묶음입니다. 길이는 1/32블록, 각도는 라디안 */
final class Part {

    float x, y, z;
    /** x, y, z축 차례로 돌립니다. */
    float turnX, turnY, turnZ;
    /** 다 돌린 뒤에 앞뒤로 기울이는 각도 */
    float tilt;
    float size = 1.0F;
    boolean visible = true;
    @Nullable
    VoxelShape.Heat heat;
    boolean glows;

    @Nullable
    private final String shape;
    private final List<Part> parts = new ArrayList<>();
    @Nullable
    private Part parent;

    private Part(@Nullable String shape) {
        this.shape = shape;
    }

    static Part of(String shape) {
        return new Part(shape);
    }

    static Part group(Part... parts) {
        Part group = new Part(null);
        for (Part part : parts) group.add(part);
        return group;
    }

    Part add(Part part) {
        part.parent = this;
        this.parts.add(part);
        return part;
    }

    void move(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    void turn(float x, float y, float z) {
        this.turnX = x;
        this.turnY = y;
        this.turnZ = z;
    }

    /** 0에 가까우면 아예 그리지 않습니다. */
    void grow(float size) {
        this.size = size;
        this.visible = size > 0.01F;
    }

    private void enter(PoseStack stack) {
        stack.translate(this.x, this.y, this.z);
        if (this.turnX != 0.0F) stack.mulPose(Vector3f.XP.rotation(this.turnX));
        if (this.turnY != 0.0F) stack.mulPose(Vector3f.YP.rotation(this.turnY));
        if (this.turnZ != 0.0F) stack.mulPose(Vector3f.ZP.rotation(this.turnZ));
        if (this.tilt != 0.0F) stack.mulPose(Vector3f.XP.rotation(this.tilt));
        if (this.size != 1.0F) stack.scale(this.size, this.size, this.size);
    }

    /** @return 그린 면의 수 */
    int draw(PoseStack stack, VertexConsumer out, int light) {
        if (!this.visible) return 0;
        stack.pushPose();
        this.enter(stack);
        int faces = 0;
        VoxelShape voxels = this.shape == null ? null : VoxelShape.get(this.shape);
        if (voxels != null) {
            voxels.draw(stack.last(), out, light, this.heat, this.glows);
            faces = voxels.faces();
        }
        for (Part part : this.parts) faces += part.draw(stack, out, light);
        stack.popPose();
        return faces;
    }

    /** 이 조각 위의 한 점이 맨 바깥에서 어디인지 */
    Vector3f spot(float x, float y, float z) {
        List<Part> chain = new ArrayList<>();
        for (Part part = this; part != null; part = part.parent) chain.add(0, part);
        PoseStack stack = new PoseStack();
        for (Part part : chain) part.enter(stack);
        Vector4f p = new Vector4f(x, y, z, 1.0F);
        p.transform(stack.last().pose());
        return new Vector3f(p.x(), p.y(), p.z());
    }
}
