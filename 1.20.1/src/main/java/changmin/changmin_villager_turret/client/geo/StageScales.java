package changmin.changmin_villager_turret.client.geo;

import changmin.changmin_villager_turret.api.TurretLook;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.core.animation.AnimationProcessor;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;

import java.util.List;
import java.util.Map;

/** 레벨 단계마다 커지는 몸집과 무기. 도안이 정한 배율이며, 동작이 바꾼 크기 위에 곱합니다. */
final class StageScales {

    /** 2, 3, 4단계의 값. 1단계는 도안 그대로라 적지 않습니다. */
    private record Bone(String name, float second, float third, float fourth) {
        float at(int stage) {
            return stage == 2 ? this.second : stage == 3 ? this.third : this.fourth;
        }
    }

    private static final Map<String, List<Bone>> BONES = Map.ofEntries(
            Map.entry("villager_turret", List.of(
                    new Bone("bow", 1.15F, 1.32F, 1.5F))),
            Map.entry("trident_turret", List.of(
                    new Bone("t3sh", 1.0F, 1.2F, 1.0F))),
            Map.entry("tanker_turret", List.of(
                    new Bone("shield", 1.12F, 1.28F, 1.3F),
                    new Bone("pad1", 1.08F, 1.2F, 1.3F),
                    new Bone("pad-1", 1.08F, 1.2F, 1.3F),
                    new Bone("horn1", 1.0F, 1.2F, 1.5F),
                    new Bone("horn-1", 1.0F, 1.2F, 1.5F))),
            Map.entry("healer_turret", List.of(
                    new Bone("orb", 1.1F, 1.2F, 1.3F))),
            Map.entry("lightning_wizard", List.of(
                    new Bone("hat", 1.06F, 1.14F, 1.24F))),
            Map.entry("plasma_wizard", List.of(
                    new Bone("orb", 1.1F, 1.2F, 1.3F))),
            Map.entry("bee_summoner_turret", List.of(
                    new Bone("hive", 1.1F, 1.22F, 1.3F),
                    new Bone("item", 1.0F, 1.06F, 1.1F))),
            Map.entry("iron_golem_turret", List.of(
                    new Bone("item", 1.05F, 1.1F, 1.14F),
                    new Bone("mini", 1.1F, 1.2F, 1.32F),
                    new Bone("forge", 1.0F, 1.28F, 1.3F),
                    new Bone("right_fore", 1.0F, 1.1F, 1.2F))),
            Map.entry("snow_golem_turret", List.of(
                    new Bone("mini", 1.15F, 1.35F, 1.5F),
                    new Bone("ball", 1.1F, 1.25F, 1.4F),
                    new Bone("item", 1.0F, 1.08F, 1.14F))),
            Map.entry("resource_villager", List.of(
                    new Bone("item", 1.14F, 1.32F, 1.45F),
                    new Bone("pack", 1.0F, 1.14F, 1.25F))),
            Map.entry("resource_villager_easy", List.of(
                    new Bone("hat", 1.12F, 1.24F, 1.24F),
                    new Bone("blade", 1.12F, 1.25F, 1.4F),
                    new Bone("bask", 1.08F, 1.2F, 1.34F))));

    /** 뿔, 높은 모자처럼 머리 위로 솟은 장식만큼 키에 더하는 높이(블록). 이름표와 창이 씁니다. */
    private static final Map<String, Bone> HEADGEAR = Map.of(
            "villager_turret", new Bone("head", 0.0F, 0.0F, 0.45F),
            "tanker_turret", new Bone("head", 0.0F, 0.0F, 0.25F),
            "healer_turret", new Bone("head", 0.0F, 0.0F, 0.15F),
            "lightning_wizard", new Bone("hat", 0.3F, 0.5F, 0.75F),
            "resource_villager_easy", new Bone("hat", 0.0F, 0.1F, 0.2F));

    private StageScales() {}

    static float headgear(String model, LivingEntity entity) {
        int stage = TurretLook.stage(entity);
        Bone lift = HEADGEAR.get(model);
        return stage == 1 || lift == null ? 0.0F : lift.at(stage);
    }

    static void apply(String model, LivingEntity entity, AnimationProcessor<?> bones) {
        int stage = TurretLook.stage(entity);
        if (stage == 1) return;
        grow(bones.getBone("root"), TurretLook.scale(entity));
        for (Bone bone : BONES.getOrDefault(model, List.of())) grow(bones.getBone(bone.name()), bone.at(stage));
    }

    private static void grow(CoreGeoBone bone, float by) {
        if (bone == null) return;
        bone.setScaleX(bone.getScaleX() * by);
        bone.setScaleY(bone.getScaleY() * by);
        bone.setScaleZ(bone.getScaleZ() * by);
    }
}
