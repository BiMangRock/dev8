package cvtauto;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** 모드 소리가 실제로 재생되는지 적는 도구. 대본에 sounds 라고 쓰면 그때까지 난 소리와 횟수를 찍는다. (ALSOFT_DRIVERS=null 로 실행) */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", value = Dist.CLIENT)
public class SoundLog {
    static final Map<String, Integer> ASKED = new TreeMap<>(), PLAYED = new TreeMap<>();

    @SubscribeEvent public static void asked(PlaySoundEvent e) {
        var id = e.getOriginalSound() == null ? null : e.getOriginalSound().getLocation();
        if (id != null) ASKED.merge(id.getNamespace().equals("minecraft") ? "~" + id.getPath() : id.getPath(), 1, Integer::sum);
    }

    @SubscribeEvent public static void played(PlaySoundSourceEvent e) {
        var id = e.getSound().getLocation();
        if (id.getNamespace().equals("changmin_villager_turret")) PLAYED.merge(id.getPath(), 1, Integer::sum);
    }

    static void print() {
        System.out.println("SHOT asked " + ASKED.size() + " " + ASKED);
        System.out.println("SHOT played " + PLAYED.size() + " " + PLAYED);
        // 등록했는데 파일이 없는 소리와, 파일은 있는데 등록하지 않은 소리
        var sounds = net.minecraft.client.Minecraft.getInstance().getSoundManager();
        Set<String> made = new TreeSet<>(), listed = new TreeSet<>();
        changmin.changmin_villager_turret.api.ModSounds.SOUNDS.getEntries().forEach(s -> made.add(s.getId().getPath()));
        for (var id : sounds.getAvailableSounds()) if (id.getNamespace().equals("changmin_villager_turret")) listed.add(id.getPath());
        Set<String> silent = new TreeSet<>(made), unknown = new TreeSet<>(listed), rest = new TreeSet<>(made);
        silent.removeAll(listed); unknown.removeAll(made); rest.removeAll(PLAYED.keySet());
        System.out.println("SHOT registered " + made.size() + " no file " + silent + " not registered " + unknown);
        System.out.println("SHOT never played " + rest.size() + " " + rest);
    }
}
