package changmin.changmin_villager_turret.roulette.scene;

import changmin.changmin_villager_turret.dare.devil.TrueDevilEntity;
import changmin.changmin_villager_turret.roulette.Deal;
import changmin.changmin_villager_turret.roulette.Deal.Pick;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Records;
import changmin.changmin_villager_turret.roulette.Roller;
import changmin.changmin_villager_turret.roulette.RouletteConfig;
import changmin.changmin_villager_turret.roulette.RouletteModule;
import changmin.changmin_villager_turret.roulette.net.OpenContract;
import changmin.changmin_villager_turret.roulette.net.RouletteNetwork;
import changmin.changmin_villager_turret.roulette.scene.RouletteProp.Role;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 웨이브가 시작될 때의 장면: 악마가 나타나 계약서를 펼치고, 도장을 찍으면 룰렛이 돕니다.
 * 끝날 때까지 그 웨이브의 시간은 멈춰 있습니다.
 */
public final class Show extends Stage {

    private static final int HUB = 60;
    private static final int CELLS = 12;
    private static final double PAPER_SIZE = 0.86D;
    private static final double SEAL_HEIGHT = 17.0D * PAPER_SIZE;
    /** 펼친 카드의 두 줄 */
    private static final int TOP_ROW = 52;
    private static final int LOW_ROW = 5;
    private static final double REACH_SQR = 10.0D * 10.0D;
    private static final ChatFormatting[] COLORS = {ChatFormatting.LIGHT_PURPLE, ChatFormatting.YELLOW, ChatFormatting.GOLD, ChatFormatting.RED};

    private final Function<Boolean, Roller> rollers;
    /** 도장을 찍은 사람과 계약. 안 찍었으면 계약이 null */
    private final Consumer<Result> done;
    private final Random random;

    /** @param deal 아무것도 걸리지 않았으면 null */
    public record Result(@Nullable ServerPlayer signer, @Nullable Deal deal, boolean duel) {}

    private final RouletteProp devil;
    private RouletteProp paper;
    private RouletteProp easy;
    private RouletteProp hard;
    private RouletteProp wheel;
    private RouletteProp specialCard;
    private final List<RouletteProp> badCards = new ArrayList<>();
    private final List<RouletteProp> goodCards = new ArrayList<>();
    private boolean inviting;
    private boolean choosing;
    private ServerPlayer signer;
    private Deal deal;
    private Roller roller;
    private int[] badCells;
    private int[] goodCells;
    private double angle;

    public Show(ServerPlayer viewer, Function<Boolean, Roller> rollers, Consumer<Result> done) {
        super(viewer);
        this.rollers = rollers;
        this.done = done;
        this.random = viewer.getRandom();
        this.smoke(this.pos(-44, 0, 0), 1.0D);
        this.devil = this.put(Role.DEVIL, "devil", "appear", "idle", this.pos(-44, 0, 0), 0.0D, 1.0D);
        this.at(0.1D, this.devil::join);
        this.say(tr("come"));
        this.at(2.4D, () -> this.devil.play("offer", "present"));
        this.at(2.8D, () -> {
            this.paper = this.put(Role.PAPER, "contract", "open", "idle", this.pos(10, 10, 0), 0.0D, PAPER_SIZE);
            this.paper.join();
            this.sound(SoundPick.PAPER, this.paper.position());
        });
        this.at(3.8D, this::invite);
    }

    private static MutableComponent tr(String key, Object... args) {
        return new TranslatableComponent("changmin_villager_turret.roulette.say." + key, args);
    }

    // ── 고르기 ──

    private void invite() {
        this.inviting = true;
        this.easy = this.stamp("stamp_easy", 38, tr("easy").withStyle(ChatFormatting.RED));
        this.hard = this.stamp("stamp_hard", -18, tr("hard").withStyle(ChatFormatting.LIGHT_PURPLE));
        this.devil.label(tr("refuse"));
        this.say(tr("pick"));
        this.at(RouletteConfig.WAIT_SECONDS.get(), () -> {
            if (this.inviting && !this.choosing) this.refuse(tr("late"));
        });
        this.at(8.0D, () -> {
            if (this.inviting) this.devil.play("laugh", "present");
        });
    }

    private RouletteProp stamp(String model, double x, MutableComponent label) {
        RouletteProp stamp = this.put(Role.STAMP, model, "idle", null, this.pos(x, 3, -26), 0.0D, 0.05D).label(label);
        stamp.glide(this.pos(x, 13, -26), 1.0F, 0.5D, 0.0D);
        stamp.join();
        return stamp;
    }

    @Override
    protected void use(RouletteProp prop, ServerPlayer player, boolean hit) {
        if (this.wheel != null && this.deal != null) {
            if (prop == this.wheel && player == this.signer) this.skip();
            return;
        }
        if (!this.inviting || player.isSpectator()) return;
        if (prop == this.devil) {
            if (TrueDevilEntity.canCall(player)) {
                this.duel(player);
                return;
            }
            if (!this.choosing || player == this.signer) this.refuse(tr("no"));
            return;
        }
        if (prop.role() != Role.STAMP && prop.role() != Role.PAPER) return;
        if (this.choosing && player != this.signer && this.isWatching(this.signer)) {
            player.displayClientMessage(tr("busy", this.signer.getDisplayName()), true);
            return;
        }
        this.open(player, prop == this.hard);
    }

    private void open(ServerPlayer player, boolean hardMode) {
        if (!this.choosing) {
            this.choosing = true;
            this.at(RouletteConfig.CHOOSE_SECONDS.get(), () -> {
                if (this.inviting) this.refuse(tr("late"));
            });
        }
        this.signer = player;
        RouletteNetwork.send(player, OpenContract.of(Records.get(this.level), player.getUUID(), this.devil.getId(), hardMode));
    }

    /** 창에서 도장 찍기를 눌렀습니다. 찍어도 되는지는 여기서 다시 확인합니다. */
    public void sign(ServerPlayer player, int devilId, boolean hardMode, int stamps) {
        if (!this.inviting || devilId != this.devil.getId() || player.isSpectator() || !player.isAlive() || player.distanceToSqr(this.origin) > REACH_SQR) return;
        if (this.choosing && player != this.signer) return;
        int best = Records.get(this.level).best(player.getUUID(), hardMode);
        if (stamps < 1 || stamps > Math.min(best + 1, Roller.most(hardMode))) return;
        this.inviting = false;
        this.signer = player;
        this.roller = this.rollers.apply(hardMode);
        this.deal = this.roller.roll(stamps, RouletteConfig.SPECIAL_CHANCE.get());
        this.deal();
    }

    /** 시험용: 무엇이 나올지 정해서 찍습니다. */
    public boolean force(ServerPlayer player, Deal forced) {
        if (!this.inviting) return false;
        this.inviting = false;
        this.signer = player;
        this.roller = this.rollers.apply(forced.hard());
        this.deal = forced;
        this.deal();
        return true;
    }

    private void refuse(MutableComponent text) {
        this.inviting = false;
        this.clearCues();
        this.say(text);
        for (RouletteProp stamp : List.of(this.easy, this.hard)) {
            this.poof(stamp.position().add(0.0D, 0.4D, 0.0D), 0.6D);
            stamp.discard();
        }
        this.devil.label(TextComponent.EMPTY);
        this.paper.play("close", null);
        this.devil.play("shrug", null);
        this.at(0.7D, this.paper::discard);
        this.done.accept(new Result(null, null, false));
        this.leave(1.6D);
    }

    /** 증표를 든 사람이 악마를 눌렀습니다. 악마가 모자를 벗고 본모습으로 싸웁니다. */
    private void duel(ServerPlayer player) {
        this.inviting = false;
        this.clearCues();
        for (RouletteProp stamp : List.of(this.easy, this.hard)) {
            this.poof(stamp.position().add(0.0D, 0.4D, 0.0D), 0.6D);
            stamp.discard();
        }
        this.devil.label(new TextComponent(""));
        this.paper.play("close", null);
        this.at(0.7D, this.paper::discard);
        this.say(new TranslatableComponent("changmin_villager_turret.dare.duel.say.accept").withStyle(ChatFormatting.RED));
        this.devil.play("laugh", "idle");
        this.sound(SoundPick.LAUGH, this.devil.position());
        this.at(2.0D, () -> this.smoke(this.devil.position().add(0.0D, 0.7D, 0.0D), 1.6D));
        this.at(2.4D, () -> {
            this.devil.discard();
            this.done.accept(new Result(player, null, true));
        });
        this.at(3.4D, this::end);
    }

    private void leave(double after) {
        this.at(after, () -> this.devil.play("leave", null));
        this.at(after + 1.45D, () -> this.smoke(this.devil.position().add(0.0D, 0.7D, 0.0D), 0.7D));
        this.at(after + 1.8D, this.devil::discard);
        this.at(after + 3.5D, this::end);
    }

    // ── 도장 찍기 ──

    private void deal() {
        this.clearCues();
        int stamps = this.deal.stamps();
        RouletteProp mine = this.deal.hard() ? this.hard : this.easy;
        RouletteProp other = this.deal.hard() ? this.easy : this.hard;
        this.poof(other.position().add(0.0D, 0.4D, 0.0D), 0.6D);
        other.discard();
        mine.label(TextComponent.EMPTY);
        this.devil.label(TextComponent.EMPTY);
        Vec3 seal = this.paper.position().add(0.0D, SEAL_HEIGHT / 32.0D, 0.0D);
        Vec3 way = seal.subtract(mine.position());
        CompoundTag extra = new CompoundTag();
        extra.putInt("Press", stamps);
        extra.putDouble("X", way.x);
        extra.putDouble("Y", way.y);
        extra.putDouble("Z", way.z);
        mine.extra(extra);

        // 화면의 도장도 같은 셈으로 움직입니다 (client/PropRenderer)
        int more = StampMove.more(stamps);
        double step = StampMove.step(stamps);
        double last = StampMove.end(stamps);
        this.at(StampMove.FIRST, () -> {
            this.paper.play("hit", "idle");
            RouletteProp wax = this.put(Role.DECOR, this.deal.hard() ? "seal_hard" : "seal_easy", "stamp", "idle",
                    seal.add(this.pos(0, 0, -3).subtract(this.pos(0, 0, 0))), 0.0D, 0.9D);
            wax.join();
            this.burst(wax.position(), 26, 0.6D);
            this.sound(SoundPick.STAMP, wax.position());
            this.say(tr("stamp", 1).withStyle(this.deal.hard() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED));
            this.devil.play("laugh", "idle");
            this.sound(SoundPick.LAUGH, this.devil.position());
            this.at(last - StampMove.FIRST + 1.8D, wax::discard);
            for (int k = 1; k <= more; k++) {
                int count = k == more ? stamps : 1 + Math.round((stamps - 1.0F) * k / more);
                boolean end = k == more;
                this.at(0.26D + k * step, () -> {
                    this.paper.play("hit", "idle");
                    wax.play("stamp", "idle");
                    this.burst(wax.position(), end ? 22 : 6, 0.5D);
                    this.sound(end ? SoundPick.STAMP : SoundPick.STAMP_LIGHT, wax.position());
                    this.say(tr("stamp", count).withStyle(this.deal.hard() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED));
                });
            }
        });
        this.at(last + 0.8D, mine::discard);
        this.at(last + 1.4D, () -> {
            this.paper.play("close", null);
            this.devil.glide(this.pos(-54, 0, -34), 1.0F, 0.8D, 0.2D);
        });
        this.at(last + 2.1D, () -> {
            this.paper.discard();
            this.raiseWheel();
        });
    }

    // ── 바퀴 ──

    private void raiseWheel() {
        this.badCells = this.roller.cells(false, this.deal.bad(), this.deal.special());
        this.goodCells = this.roller.cells(true, this.deal.good(), null);
        this.smoke(this.pos(0, 0, 26), 1.5D);
        this.sound(SoundPick.RISE, this.pos(0, 30, 26));
        this.wheel = this.put(Role.WHEEL, this.deal.hard() ? "roulette_hard" : "roulette_easy", "rise", "idle", this.pos(0, 0, 30), 0.0D, 1.0D);
        this.wheel.extra(this.wheelState(false, 0.0D, 0.0D));
        this.at(0.2D, this.wheel::join);
        this.at(1.6D, () -> {
            if (this.deal.special() != null) this.spinSpecial();
            else this.spinAll();
        });
    }

    /** @param seconds 0이면 멈춰 있고, 0보다 작으면 쉬지 않고 돕니다. */
    private CompoundTag wheelState(boolean good, double to, double seconds) {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("Bad", this.badCells);
        tag.putIntArray("Good", this.goodCells);
        tag.putBoolean("Side", good);
        tag.putDouble("From", this.angle);
        tag.putDouble("To", to);
        tag.putDouble("Seconds", seconds);
        return tag;
    }

    /** 정한 칸에서 멈추도록 돌립니다. */
    private void turn(int cell, boolean good, double seconds, Runnable end) {
        int way = good ? 1 : -1;
        double goal = way * 30.0D * cell + (this.random.nextDouble() - 0.5D) * 15.0D;
        while ((goal - this.angle) * way < 360.0D * (seconds > 2.0D ? 4 : 2)) goal += 360.0D * way;
        this.wheel.extra(this.wheelState(good, goal, seconds));
        double from = this.angle;
        double to = goal;
        // 칸이 바늘을 지날 때마다 딸깍 소리
        int last = 0;
        for (int tick = 1; tick <= seconds * 20.0D; tick++) {
            double u = 1.0D - Math.pow(1.0D - tick / (seconds * 20.0D), 3.0D);
            int passed = (int) (Math.abs(to - from) * u / 30.0D);
            if (passed > last && (tick % 2 == 0 || seconds * 20.0D - tick < 20.0D)) this.at(tick / 20.0D, () -> this.sound(SoundPick.TICK, this.wheel.position().add(0.0D, 3.4D, 0.0D)));
            last = passed;
        }
        this.angle = goal % 360.0D;
        this.at(seconds, () -> {
            this.sound(SoundPick.STOP, this.wheel.position().add(0.0D, 2.0D, 0.0D));
            end.run();
        });
    }

    private void snap() {
        this.devil.play("snap", "watch");
        this.at(0.55D, () -> this.sound(SoundPick.SNAP, this.devil.position()));
    }

    // ── 특별 칸 ──

    private void spinSpecial() {
        Fx special = this.deal.special();
        this.say(tr("red"));
        this.snap();
        this.at(0.6D, () -> this.turn(CELLS - 1, false, 3.0D, () -> {
            this.specialCard = this.card(new Pick(special, 0), true, false, this.pos(0, HUB, 4), 1.15D);
            this.burst(this.pos(0, HUB + 30, 6), 26, 0.7D);
            this.say(tr("special", special.title(), special.text(0)).withStyle(ChatFormatting.LIGHT_PURPLE));
            boolean shy = special == Fx.BLANK || special == Fx.DEVIL_MISTAKE;
            if (!shy) this.devil.play("laugh", "watch");
            this.sound(shy ? SoundPick.OOPS : SoundPick.LAUGH, this.devil.position());
            this.at(2.4D, () -> {
                switch (special) {
                    case SPIN_AGAIN -> this.again();
                    case BLANK -> this.candy();
                    default -> {
                        this.specialCard.glide(this.pos(0, 118, 12), 1.15F, 0.8D, 0.3D);
                        this.at(0.9D, this::spinAll);
                    }
                }
            });
        }));
    }

    /** 다시 돌리기: 칸을 새로 뽑고 처음부터 */
    private void again() {
        this.say(tr("again"));
        this.burst(this.specialCard.position().add(0.0D, 0.6D, 0.0D), 12, 0.5D);
        this.specialCard.discard();
        this.specialCard = null;
        this.deal = this.roller.roll(this.deal.stamps(), 0.0D);
        this.badCells = this.roller.cells(false, this.deal.bad(), null);
        this.goodCells = this.roller.cells(true, this.deal.good(), null);
        this.wheel.extra(this.wheelState(false, this.angle, 0.0D));
        this.at(1.2D, this::spinAll);
    }

    /** 꽝: 악마가 민망해하며 사탕 하나를 내밉니다. */
    private void candy() {
        this.say(tr("blank"));
        this.specialCard.glide(this.pos(60, 56, 14), 1.05F, 0.7D, 0.3D);
        this.devil.play("oops", "idle");
        this.at(1.5D, () -> {
            Vec3 hand = this.pos(-54, 34, -50);
            RouletteProp candy = this.put(Role.DECOR, "candy", "idle", null, hand, 0.0D, 0.9D);
            candy.join();
            this.at(1.4D, () -> {
                candy.discard();
                if (this.isWatching(this.signer)) {
                    ItemEntity drop = new ItemEntity(this.level, hand.x, hand.y, hand.z, new ItemStack(RouletteModule.CANDY.get()));
                    drop.setDeltaMovement(this.signer.position().subtract(hand).normalize().scale(0.2D).add(0.0D, 0.15D, 0.0D));
                    this.level.addFreshEntity(drop);
                }
            });
        });
        this.at(4.2D, () -> this.close(1.0D));
    }

    // ── 하나씩 보여 주기 ──

    private void spinAll() {
        if (this.deal.isMany()) {
            this.pourAll();
            return;
        }
        this.say(this.deal.bad().isEmpty() ? tr("mistake") : tr("red_count", this.deal.bad().size()));
        this.snap();
        this.at(0.7D, () -> this.next(false, 0));
    }

    private void next(boolean good, int i) {
        List<Pick> picks = good ? this.deal.good() : this.deal.bad();
        if (i >= picks.size()) {
            if (good) this.fan();
            else this.flip();
            return;
        }
        Pick pick = picks.get(i);
        int cell = 0;
        int[] cells = good ? this.goodCells : this.badCells;
        for (int k = 0; k < cells.length; k++) if (cells[k] == pick.fx().ordinal()) cell = k;
        this.turn(cell, good, i == 0 ? 2.6D : 1.5D, () -> {
            RouletteProp card = this.card(pick, good, true, this.pos(0, HUB, 4), 1.05D);
            (good ? this.goodCards : this.badCards).add(card);
            this.burst(this.pos(0, HUB + 30, 6), 14, 0.6D);
            this.say(this.deal.hidden() ? tr("hidden") : this.line(pick));
            if (!good && pick.grade() == Fx.STRONG) {
                this.devil.play("laugh", "watch");
                this.sound(SoundPick.LAUGH, this.devil.position());
            } else if (good) {
                this.sound(SoundPick.GOOD, card.position());
            }
            this.at(1.3D, () -> card.glide(this.pos((good ? -1 : 1) * (i % 2 == 1 ? 116 : 88), i < 2 ? 56 : 14, 14), 1.05F, 0.6D, 0.3D));
            this.at(1.6D, () -> this.next(good, i + 1));
        });
    }

    private MutableComponent line(Pick pick) {
        MutableComponent grade = grade(pick.grade());
        return new TextComponent("").append(pick.fx().title().withStyle(COLORS[pick.grade()])).append(new TextComponent(" (").append(grade).append("): ")
                .withStyle(ChatFormatting.GRAY)).append(pick.fx().text(pick.grade()).withStyle(ChatFormatting.WHITE));
    }

    public static MutableComponent grade(int grade) {
        return new TranslatableComponent("changmin_villager_turret.roulette.grade." + grade);
    }

    private RouletteProp card(Pick pick, boolean good, boolean graded, Vec3 at, double size) {
        RouletteProp card = this.put(Role.CARD, "card_" + (good ? "good" : "bad") + (this.deal.hard() ? "_hard" : "_easy"), "pop", "idle", at, 0.0D, size);
        CompoundTag extra = new CompoundTag();
        boolean hide = this.deal.hidden() && graded;
        extra.putInt("Fx", hide ? Fx.QUESTION.ordinal() : pick.fx().ordinal());
        extra.putInt("Grade", hide ? 0 : pick.grade());
        extra.putBoolean("Hide", hide);
        extra.putBoolean("Hard", this.deal.hard());
        extra.putBoolean("Double", graded && this.deal.special() == Fx.DOUBLE_UP);
        card.extra(extra);
        card.join();
        return card;
    }

    private void flip() {
        if (this.deal.good().isEmpty()) {
            this.fan();
            return;
        }
        this.say(this.deal.special() == Fx.DEVIL_MISTAKE ? tr("mistake") : this.deal.hidden() ? tr("flip") : tr("flip_points", this.deal.points()));
        this.devil.play(this.deal.special() == Fx.DEVIL_MISTAKE ? "oops" : "snap", "watch");
        this.at(0.55D, () -> {
            this.sound(SoundPick.SNAP, this.devil.position());
            this.sound(SoundPick.FLIP, this.wheel.position());
            this.angle = 0.0D;
            this.wheel.play("flip", "idle_good");
            this.wheel.extra(this.wheelState(true, 0.0D, 0.0D));
        });
        this.at(1.8D, () -> {
            this.say(this.deal.hard() ? tr("gold_hard") : tr("gold_easy"));
            if (this.deal.isMany()) this.pour(true);
            else this.next(true, 0);
        });
    }

    /** 카드를 두 줄로 펼칩니다. 위는 나쁜 것, 아래는 좋은 것 */
    private void fan() {
        this.devil.play("idle", null);
        int most = Math.max(this.badCards.size(), this.goodCards.size());
        double half = Math.max(54.0D, most * 17.5D + 30.0D);
        this.devil.glide(this.pos(-half, 0, -34), 1.0F, 0.7D, 0.1D);
        this.row(this.badCards, TOP_ROW);
        this.row(this.goodCards, LOW_ROW);
        if (this.specialCard != null) this.specialCard.glide(this.pos(half + 8, TOP_ROW + 7, -38), 0.8F, 0.7D, 0.2D);
        if (!this.deal.hidden()) this.say(this.deal.special() == Fx.HELL_GATE ? tr("hell") : tr("score", this.deal.points(), this.deal.rewarded()));
        this.at(1.0D, this::twist);
    }

    private void row(List<RouletteProp> cards, double y) {
        for (int i = 0; i < cards.size(); i++) cards.get(i).glide(this.pos(((cards.size() - 1) / 2.0D - i) * 35.0D, y, -34), 1.2F, 0.7D, 0.3D);
    }

    /** 결과가 펼쳐진 뒤에 일이 더 벌어지는 특별 칸 */
    private void twist() {
        Fx special = this.deal.special();
        if (special == Fx.ANGEL_MEDDLES) {
            int index = 0;
            for (int i = 1; i < this.deal.bad().size(); i++) if (this.deal.bad().get(i).grade() > this.deal.bad().get(index).grade()) index = i;
            Pick gone = this.deal.bad().get(index);
            RouletteProp card = this.badCards.remove(index);
            Vec3 above = card.position().add(0.0D, 1.3D, 0.0D);
            CompoundTag extra = new CompoundTag();
            extra.putInt("Fx", Fx.ANGEL_MEDDLES.ordinal());
            RouletteProp angel = this.put(Role.ICON, "candy", "idle", null, above.add(0.0D, 3.0D, 0.0D), 0.0D, 1.0D).extra(extra);
            angel.join();
            angel.glide(above, 1.0F, 1.4D, 0.0D);
            this.devil.play("oops", "idle");
            this.say(tr("angel"));
            this.at(1.9D, () -> {
                this.deal = this.deal.withoutBad(gone);
                this.say(tr("angel_took", gone.fx().title()));
                this.burst(card.position().add(0.0D, 0.6D, 0.0D), 20, 0.6D);
                this.sound(SoundPick.GOOD, above);
                card.glide(card.position().add(0.0D, 3.5D, 0.0D), 0.05F, 1.4D, 0.0D);
                angel.glide(above.add(0.0D, 3.8D, 0.0D), 1.0F, 1.5D, 0.0D);
            });
            this.at(3.4D, () -> {
                card.discard();
                angel.discard();
                this.row(this.badCards, TOP_ROW);
            });
            this.at(4.6D, () -> this.close(0.6D));
        } else if (special == Fx.UPSIDE_DOWN) {
            this.devil.play("oops", "idle");
            this.say(tr("upside_down"));
            for (int i = 0; i < this.badCards.size(); i++) {
                RouletteProp old = this.badCards.get(i);
                Pick pick = this.deal.bad().get(i);
                this.at(0.5D + 0.4D * i, () -> {
                    this.burst(old.position().add(0.0D, 0.6D, 0.0D), 16, 0.5D);
                    this.card(pick, true, true, old.position(), 1.2D);
                    old.discard();
                });
            }
            this.at(3.6D, () -> this.close(0.6D));
        } else {
            this.at(special == Fx.HELL_GATE || special == Fx.DEVIL_BET ? 3.0D : 1.8D, () -> this.close(0.6D));
            if (special == Fx.HELL_GATE) this.devil.play("laugh", "idle");
        }
    }

    /** 채팅에 걸린 것을 모두 적어 줍니다. 짧게 끝난 뒤에도 다시 볼 수 있습니다. */
    private void tellAll() {
        if (this.deal.special() == Fx.BLANK) return;
        List<MutableComponent> lines = new ArrayList<>();
        lines.add(tr("signed", this.signer.getDisplayName(), tr(this.deal.hard() ? "hard" : "easy"), this.deal.stamps()).withStyle(ChatFormatting.GOLD));
        if (this.deal.hidden()) {
            lines.add(tr("hidden").withStyle(ChatFormatting.GRAY));
        } else if (this.deal.isMany()) {
            lines.add(tr("many", this.deal.bad().size(), this.deal.points(), this.deal.rewarded()).withStyle(ChatFormatting.GRAY));
        } else {
            this.deal.bad().forEach(pick -> lines.add(new TextComponent("- ").withStyle(ChatFormatting.RED).append(this.line(pick))));
            this.deal.good().forEach(pick -> lines.add(new TextComponent("+ ").withStyle(ChatFormatting.GREEN).append(this.line(pick))));
        }
        this.watchers().forEach(player -> lines.forEach(line -> player.sendMessage(line, Util.NIL_UUID)));
    }

    // ── 한꺼번에 쏟기 ──

    private void pourAll() {
        this.say(tr("red_many", this.deal.bad().size()));
        this.snap();
        this.at(0.8D, () -> this.pour(false));
    }

    /** 바퀴가 쉬지 않고 돌며 걸린 것을 쏟아 냅니다. 그림이 날아가 줄을 서는 것은 화면이 합니다. */
    private void pour(boolean good) {
        List<Pick> picks = good ? this.deal.good() : this.deal.bad();
        int count = Math.min(84, picks.size());
        double step = Pour.step(count);
        CompoundTag state = this.wheelState(good, 0.0D, -1.0D);
        state.putIntArray("Pour", picks.stream().limit(count).mapToInt(pick -> pick.fx().ordinal()).toArray());
        this.wheel.extra(state);
        for (int i = 0; i < count; i++) {
            Pick pick = picks.get(i);
            int number = i + 1;
            this.at(Pour.START + i * step, () -> {
                this.say(tr(good ? "pour_good" : "pour_bad", number, picks.size(), pick.fx().title().withStyle(COLORS[pick.grade()])));
                if (number % 2 == 0) this.sound(SoundPick.TICK, this.wheel.position().add(0.0D, 3.0D, 0.0D));
                if (!good && pick.grade() == Fx.STRONG && !this.devil.clip().equals("laugh")) this.devil.play("laugh", "watch");
            });
        }
        this.at(Pour.START + count * step + 1.6D, () -> {
            this.sound(good ? SoundPick.GOOD : SoundPick.LAUGH, this.wheel.position());
            this.wheel.extra(this.wheelState(good, this.angle, 0.0D));
            if (good) {
                this.say(tr("poured", this.deal.rewarded()));
                this.close(0.6D);
            } else {
                this.flip();
            }
        });
    }

    // ── 끝 ──

    /** 룰렛을 끝까지 보지 않고 넘깁니다. */
    private void skip() {
        if (this.deal.special() == Fx.BLANK || this.deal.special() == Fx.SPIN_AGAIN || this.goodCards.size() == this.deal.good().size() && !this.deal.isMany()) return;
        this.clearCues();
        if (this.deal.special() == Fx.ANGEL_MEDDLES) {
            Pick worst = this.deal.bad().stream().max(Comparator.comparingInt(Pick::grade)).orElseThrow();
            this.deal = this.deal.withoutBad(worst);
        }
        this.close(0.1D);
    }

    /** 웨이브가 다시 흐르고, 악마는 인사하고 떠납니다. */
    private void close(double after) {
        this.at(after, () -> {
            this.tellAll();
            Deal result = this.deal;
            this.deal = null;
            this.done.accept(new Result(this.signer, result.special() == Fx.BLANK ? null : result, false));
            for (RouletteProp card : this.badCards) this.vanish(card);
            for (RouletteProp card : this.goodCards) this.vanish(card);
            if (this.specialCard != null) this.vanish(this.specialCard);
            this.smoke(this.pos(0, 0, 26), 1.5D);
            this.wheel.discard();
            this.wheel = null;
            this.devil.play("bow", null);
            this.leave(3.4D);
        });
    }

    private void vanish(RouletteProp card) {
        if (card.isRemoved()) return;
        this.burst(card.position().add(0.0D, 0.5D, 0.0D), 7, 0.4D);
        card.discard();
    }
}
