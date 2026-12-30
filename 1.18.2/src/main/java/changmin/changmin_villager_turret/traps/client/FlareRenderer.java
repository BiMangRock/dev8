package changmin.changmin_villager_turret.traps.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.crane.client.CraneShape;
import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.traps.FlareEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** 하늘로 오르는 신호탄과, 터진 자리에 네모로 그려지는 그림(등급별 골렘 얼굴이나 화살) */
class FlareRenderer extends EntityRenderer<FlareEntity> {

    private static final ResourceLocation DOT = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/swallow/dot.png");
    private static final CraneShape CUBE = cube();
    /** 종류마다 밝은 색, 그늘 색, 눈 색, 꼬리 색 */
    private static final int[][] TONE = {{0xF4E2B0, 0xC9A56A, 0xEE5A4A, 0xFFD25C}, {0xD6D8D4, 0x9FA4A6, 0x98C65A, 0xFFD25C},
            {0xE2E3DA, 0xADB0AA, 0xD68652, 0xFFD9AE}, {0x6B717B, 0x50555F, 0xFF9C2C, 0xFFCF50}, {0x9384C4, 0x675797, 0xFFE388, 0xD8B6FF}};
    /** w 밝은 칸, W 그늘 칸, r 눈 칸 */
    private static final String[][] PICTURE = {
            {"...ww.ww...", "...wwwww...", "....www....", ".....w.....", ".....w.....", ".....w.....", ".r...w...r.", ".rrr.w.rrr.", "..rrrrrrr..", "....rrr....", ".....r....."},
            {"....r.r....", "..wwwwwww..", ".wwwwwwwww.", ".wWWwwwWWw.", ".wrWwwwrWw.", ".wWWwwwWWw.", ".wwwwwwwww.", "..wWwWwWw..", "...wwwww..."},
            {"ww.ww.ww.ww", "wwwwwwwwwww", "wWWWWWWWWWw", "wrrWWwWWrrw", "wWWWWwWWWWw", "wwwwwwwwwww", "wWwWwWwWwWw", "wWwWwWwWwWw", ".wwwwwwwww."},
            {"r.........r", "w.........w", "ww.wwwww.ww", ".wwwwwwwww.", ".wrrWWWrrw.", ".wWrWWWrWw.", ".wwwwwwwww.", ".rwrwrwrwr.", "..wwwwwww.."},
            {"r....r....r", "rr..rrr..rr", "rrrrrrrrrrr", ".wwwwwwwww.", ".wrrWWWrrw.", ".wWWWrWWWw.", ".wwwwrwwww.", ".wrwrwrwrw.", "..wwwwwww.."}};
    private static final double CELL = 0.36D;
    private static final int SPARKS = 60;
    private static final int TRAIL = 46;

    private final Piece star = new Piece("flare_star", "idle", true);

    FlareRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    private static CraneShape cube() {
        CraneShape.Cells cells = new CraneShape.Cells();
        cells.put(0, 0, 0, 0xFFFFFF);
        return cells.build(1.0D);
    }

    @Override
    public void render(FlareEntity flare, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        double now = flare.age() - 1 + partialTick;
        int[] tone = TONE[flare.kind()];
        Vec3 origin = flare.getPosition(partialTick);
        pose.pushPose();
        if (now < FlareEntity.BURST) {
            pose.pushPose();
            Vec3 at = flare.at(now).subtract(origin);
            pose.translate(at.x, at.y, at.z);
            Shown.face(pose, flare.getYRot());
            pose.mulPose(Vector3f.ZP.rotation((float) now * 0.5F));
            float size = (float) Math.min(1.6D, 0.5D + now * 0.2D);
            pose.scale(size, size, size);
            Shown.still(this.star, now, pose, buffer, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(DOT));
        trail(flare, now, tone, origin, pose, out);
        Vec3 burst = flare.at(FlareEntity.BURST).subtract(origin);
        pose.translate(burst.x, burst.y, burst.z);
        Shown.face(pose, flare.getYRot());
        double since = (now - FlareEntity.BURST) / 20.0D;
        if (since > 0.0D) {
            sparks(since, tone, pose, out);
            picture(PICTURE[flare.kind()], since, tone, pose, out);
        }
        pose.popPose();
    }

    /** 올라온 길에 남는 불티 */
    private static void trail(FlareEntity flare, double now, int[] tone, Vec3 origin, PoseStack pose, VertexConsumer out) {
        for (int i = 0; i < TRAIL; i++) {
            double from = i * (double) FlareEntity.BURST / TRAIL, age = (now - from) / 20.0D;
            if (age < 0.0D || age > 1.3D) continue;
            Vec3 at = flare.at(from).subtract(origin).add(0.3D * Math.sin(i * 3.0D) * age, 0.3D * age, 0.25D * Math.cos(i * 2.0D) * age);
            bit(at.x, at.y, at.z, (i % 3 == 0 ? 0.36D : 0.25D) * Math.min(1.0D, (i + 2) / 14.0D) * (1.0D - age / 1.3D), age < 0.25D ? 0xFFF2A8 : tone[i % 2 * 3], pose, out);
        }
    }

    private static void sparks(double since, int[] tone, PoseStack pose, VertexConsumer out) {
        if (since > 1.0D) return;
        for (int i = 0; i < SPARKS; i++) {
            double y = 1.0D - 2.0D * (i + 0.5D) / SPARKS, turn = i * 2.39996D, ring = Math.sqrt(1.0D - y * y), far = (3.5D + 2.5D * noise(i, 1)) * (1.0D - Math.pow(1.0D - since, 2.5D));
            bit(Math.cos(turn) * ring * far, y * far - 1.6D * since * since, Math.sin(turn) * ring * far * 0.6D, 0.4D * (1.0D - since), tone[i % 4], pose, out);
        }
    }

    private static void picture(String[] rows, double since, int[] tone, PoseStack pose, VertexConsumer out) {
        double grown = spring(Mth.clamp(since / 0.4D, 0.0D, 1.0D)), left = 1.0D - ease((since - 1.9D) / 0.8D), fall = ease((since - 1.6D) / 1.1D);
        for (int row = 0; row < rows.length; row++) {
            for (int column = 0; column < rows[row].length(); column++) {
                char cell = rows[row].charAt(column);
                if (cell == '.') continue;
                double chance = noise(column, row);
                bit((column - 5) * CELL * grown, (rows.length * 0.5D - row) * CELL * grown - fall * chance, 0.0D, CELL * 0.92D * left * (0.85D + 0.2D * chance), tone[cell == 'r' ? 2 : cell == 'W' ? 1 : 0], pose, out);
            }
        }
    }

    private static void bit(double x, double y, double z, double size, int colour, PoseStack pose, VertexConsumer out) {
        if (size < 0.01D) return;
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale((float) size, (float) size, (float) size);
        CUBE.draw(pose, out, true, (colour >> 16 & 255) / 255.0F, (colour >> 8 & 255) / 255.0F, (colour & 255) / 255.0F, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** 늘 같은 값이 나오는 0~1의 어림수 */
    private static double noise(double a, double b) {
        return Mth.frac(Math.sin(a * 127.1D + b * 311.7D) * 43758.5453D);
    }

    private static double ease(double k) {
        k = Mth.clamp(k, 0.0D, 1.0D);
        return k * k * (3.0D - 2.0D * k);
    }

    /** 살짝 넘쳤다가 제자리로 */
    private static double spring(double k) {
        double back = k - 1.0D;
        return 1.0D + 2.4D * back * back * back + 1.4D * back * back;
    }

    @Override
    public ResourceLocation getTextureLocation(FlareEntity flare) {
        return DOT;
    }
}
