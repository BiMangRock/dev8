package changmin.changmin_villager_turret.roulette.scene;

import changmin.changmin_villager_turret.roulette.RouletteConfig;
import changmin.changmin_villager_turret.roulette.scene.RouletteProp.Role;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** 웨이브를 깬 뒤의 장면: 악마의 궤짝이 떨어져 열리고 보상이 떠오릅니다. 하드에서는 받을지 맡길지 고릅니다. */
public final class CofferShow extends Stage {

    public enum Choice {
        TAKE, KEEP,
        /** 고르기 전에 떠났습니다. */
        GONE
    }

    /** @param model null이면 물건을 그대로 보여 줍니다. */
    public record Shown(@Nullable String model, ItemStack item, Component label) {}

    private static final int IN_ROW = 4;
    private static final double STEP = 42.0D;
    private static final double LOW = 74.0D;
    private static final double HIGH = 100.0D;

    private final ServerPlayer owner;
    private final Consumer<Choice> done;
    private final double multiplier;
    /** 하드 도장을 끝까지 깬 사람에게는 악마가 절을 합니다. */
    private final boolean equal;
    private final RouletteProp devil;
    private RouletteProp coffer;
    private final List<RouletteProp> gifts = new ArrayList<>();
    private boolean choosing;
    private boolean decided;

    /** @param multiplier 맡기면 커지는 배수. 맡길 수 없으면 0 */
    public CofferShow(ServerPlayer owner, List<Shown> shown, int more, boolean equal, double multiplier, Consumer<Choice> done) {
        super(owner);
        this.owner = owner;
        this.done = done;
        this.multiplier = multiplier;
        this.equal = equal;
        this.smoke(this.pos(-58, 0, -4), 1.0D);
        this.devil = this.put(Role.DEVIL, "devil", "appear", "idle", this.pos(-58, 0, -4), 0.0D, 1.0D);
        this.at(0.1D, this.devil::join);
        this.at(1.0D, () -> {
            this.coffer = this.put(Role.COFFER, "devil_coffer", "drop", "idle", this.pos(0, 0, 0), 0.0D, 1.0D);
            this.coffer.join();
        });
        this.at(1.5D, () -> {
            this.sound(SoundEvents.ANVIL_LAND, this.coffer.position(), 0.4F, 0.7F);
            this.burst(this.coffer.position().add(0.0D, 0.2D, 0.0D), 20, 0.9D);
        });
        this.at(2.3D, () -> {
            this.coffer.play("open", "opened");
            this.sound(SoundPick.COFFER, this.coffer.position());
            this.devil.play("offer", "present");
        });
        for (int i = 0; i < shown.size(); i++) {
            int index = i;
            this.at(2.9D + 0.22D * i, () -> this.rise(shown, index));
        }
        double ready = 3.9D + 0.22D * shown.size();
        this.at(ready, () -> this.ask(more));
    }

    private static MutableComponent tr(String key, Object... args) {
        return new TranslatableComponent("changmin_villager_turret.roulette.pay." + key, args);
    }

    private void rise(List<Shown> shown, int index) {
        Shown gift = shown.get(index);
        int rows = (shown.size() + IN_ROW - 1) / IN_ROW;
        int row = index / IN_ROW;
        int inRow = Math.min(IN_ROW, shown.size() - row * IN_ROW);
        Vec3 from = this.pos(0, 24, 0);
        Vec3 to = this.pos(((inRow - 1) / 2.0D - index % IN_ROW) * STEP, rows > 1 && row == 0 ? HIGH : LOW, 0);
        RouletteProp prop = this.put(Role.GIFT, gift.model == null ? "candy" : gift.model, "idle", null, from, 0.0D, 0.1D).item(gift.item);
        prop.join();
        prop.glide(to, rows > 1 ? 0.7F : 0.85F, 0.7D, 0.35D);
        this.gifts.add(prop);
        this.sound(SoundEvents.NOTE_BLOCK_CHIME, from, 0.8F, 0.8F + 0.09F * index);
        this.at(0.7D, () -> {
            prop.label(gift.label);
            this.sparks(to.add(0.0D, 0.3D, 0.0D), 5);
        });
    }

    private void ask(int more) {
        if (more > 0) this.say(tr("more", more).withStyle(ChatFormatting.GOLD));
        if (this.multiplier == 0.0D) {
            this.at(this.equal ? 3.0D : 1.8D, () -> this.decide(Choice.TAKE));
            return;
        }
        this.choosing = true;
        this.coffer.label(tr("take").withStyle(ChatFormatting.GREEN));
        this.devil.label(tr("keep", new DecimalFormat("0.##").format(this.multiplier)).withStyle(ChatFormatting.LIGHT_PURPLE));
        if (more <= 0) this.say(tr("choose"));
        this.at(RouletteConfig.KEEP_SECONDS.get(), () -> this.decide(Choice.TAKE));
    }

    @Override
    protected void use(RouletteProp prop, ServerPlayer player, boolean hit) {
        if (!this.choosing || player != this.owner) return;
        this.decide(prop == this.devil ? Choice.KEEP : Choice.TAKE);
    }

    private void decide(Choice choice) {
        if (this.decided) return;
        this.decided = true;
        this.choosing = false;
        this.clearCues();
        this.coffer.label(TextComponent.EMPTY);
        this.devil.label(TextComponent.EMPTY);
        this.gifts.forEach(gift -> gift.label(TextComponent.EMPTY));
        double last = 0.12D * this.gifts.size() + 0.5D;
        for (int i = 0; i < this.gifts.size(); i++) {
            RouletteProp gift = this.gifts.get(i);
            this.at(0.12D * i, () -> gift.glide(choice == Choice.TAKE ? this.owner.position().add(0.0D, 0.9D, 0.0D) : this.pos(0, 24, 0), 0.15F, 0.45D, choice == Choice.TAKE ? 0.2D : 0.5D));
            this.at(0.12D * i + 0.45D, () -> {
                this.sound(SoundEvents.ITEM_PICKUP, gift.position(), 0.6F, 1.0F);
                gift.discard();
            });
        }
        this.at(last, () -> {
            this.done.accept(choice);
            if (choice == Choice.KEEP) {
                this.coffer.play("gulp", "idle");
                this.sound(SoundPick.GULP, this.coffer.position());
                this.devil.play("laugh", "idle");
                this.sound(SoundPick.LAUGH, this.devil.position());
            } else {
                this.sound(SoundPick.GOOD, this.owner.position());
                this.coffer.play("idle", null);
                this.devil.play("bow", "idle");
                if (this.equal) this.say(tr("equal").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        });
        double bye = last + (choice == Choice.KEEP ? 2.4D : 3.8D);
        this.at(bye - 0.6D, () -> this.coffer.play("gone", null));
        this.at(bye, () -> {
            this.poof(this.coffer.position().add(0.0D, 0.4D, 0.0D), 1.0D);
            this.coffer.discard();
            this.devil.play("leave", null);
        });
        this.at(bye + 1.45D, () -> this.smoke(this.devil.position().add(0.0D, 0.7D, 0.0D), 0.7D));
        this.at(bye + 1.8D, this.devil::discard);
        this.at(bye + 3.5D, this::end);
    }

    /** 받을 사람이 떠나면 장면을 걷습니다. 보상은 기록에 남아 있어 돌아오면 받습니다. */
    @Override
    public void tick() {
        super.tick();
        if (!this.isOver() && !this.isWatching(this.owner)) this.end();
    }

    @Override
    public void end() {
        if (!this.decided) {
            this.decided = true;
            this.done.accept(Choice.GONE);
        }
        super.end();
    }
}
