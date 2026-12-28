package changmin.changmin_villager_turret.screens.client.window;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.api.TurretLook;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.screens.menu.Payment;
import changmin.changmin_villager_turret.screens.menu.WindowMenu;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib3.geo.render.built.GeoBone;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * 상점 창과 업그레이드 창의 공통 부분.
 *
 * 매번 창 전체를 다시 그리면서 누를 수 있는 자리({@link Area})도 함께 다시 만듭니다.
 * 좌표는 도안과 같은 창 안 좌표(왼쪽 위가 0, 0)입니다.
 */
public abstract class TurretWindow<M extends WindowMenu> extends AbstractContainerScreen<M> {

    static final int INK = 0x3A2617;
    static final int SOFT = 0x73532F;
    static final int RED = 0xA3302B;
    static final int GREEN = 0x2F6B2D;
    static final int CREAM = 0xFDF3D4;
    static final int DIM = 0xA9C4BA;
    static final int GOLD = 0xFFE08A;
    static final int WHITE = 0xFFFFFF;
    static final int SHUT = 0x5F8D84;
    static final int BROWN_SHADOW = 0x3D2110;
    static final int BUY_SHADOW = 0x1C2A1A;
    static final int PLAIN_SHADOW = 0x4A2A15;
    static final int NONE = -1;

    private static final int WINDOW_WIDTH = 312;
    private static final int WINDOW_HEIGHT = 228;
    private static final int TEXTURE_WIDTH = 512;
    private static final int TEXTURE_HEIGHT = 256;
    private static final long FLASH_MS = 1300L;
    /** 아이템보다 앞에 그릴 글자와 꼬리표의 깊이 */
    private static final float FRONT = 300.0F;

    private record Area(int x, int y, int width, int height, @Nullable Runnable action, @Nullable List<String> tip) {
        private boolean contains(double px, double py) {
            return px >= this.x && px < this.x + this.width && py >= this.y && py < this.y + this.height;
        }
    }

    /** 엔티티를 창 안에 그리는 중인지. 이때는 머리 위 이름표를 그리지 않습니다. */
    private static boolean drawingModel;

    protected PoseStack pose;
    private List<Area> areas = new ArrayList<>();
    private double mouseX = NONE;
    private double mouseY = NONE;
    @Nullable
    private String flashKey;
    private long flashAt;
    private float spin;
    private boolean spinning;

    protected TurretWindow(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = WINDOW_WIDTH;
        this.imageHeight = WINDOW_HEIGHT;
    }

    public static boolean isDrawingModel() {
        return drawingModel;
    }

    /** 창 내용 전체를 그립니다. */
    protected abstract void draw();

    // ── 화면 틀 ──

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(pose);
        this.pose = pose;
        this.mouseX = mouseX - this.leftPos;
        this.mouseY = mouseY - this.topPos;
        this.areas = new ArrayList<>();
        pose.pushPose();
        pose.translate(this.leftPos, this.topPos, 0.0D);
        this.draw();
        this.drawTip();
        pose.popPose();
        RenderSystem.enableDepthTest();
    }

    @Override protected void renderBg(PoseStack pose, float partialTick, int mouseX, int mouseY) {}

    private void drawTip() {
        if (this.spinning) return;
        Area area = this.hovered(false);
        if (area == null) return;
        List<String> lines = area.tip;
        int width = lines.stream().mapToInt(this::width).max().orElse(0) + 11;
        int height = 7 + lines.size() * 10;
        int x = Mth.clamp(area.x + (area.width - width) / 2, 2, Math.max(2, WINDOW_WIDTH - 2 - width));
        int y = area.y > height + 7 ? area.y - height - 2 : area.y + area.height + 2;
        this.pose.pushPose();
        this.pose.translate(0.0D, 0.0D, FRONT + 100.0F);
        WindowArt.TIP.stretch(this.pose, x, y, width, height, 3);
        for (int i = 0; i < lines.size(); i++) text(lines.get(i), x + 6, y + 5 + i * 10, CREAM);
        this.pose.popPose();
    }

    @Nullable
    private Area hovered(boolean clickable) {
        for (int i = this.areas.size() - 1; i >= 0; i--) {
            Area area = this.areas.get(i);
            if ((clickable ? area.action != null : area.tip != null) && area.contains(this.mouseX, this.mouseY)) return area;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        this.mouseX = mouseX - this.leftPos;
        this.mouseY = mouseY - this.topPos;
        Area area = button == 0 ? this.hovered(true) : null;
        if (area != null) area.action.run();
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.spinning) this.spin += (float) dragX * 1.6F;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.spinning = false;
        return true;
    }

    // ── 누르는 자리 ──

    protected boolean over(int x, int y, int width, int height) {
        return this.mouseX >= x && this.mouseX < x + width && this.mouseY >= y && this.mouseY < y + height;
    }

    /** @return 마우스가 올라와 있는지 */
    protected boolean area(int x, int y, int width, int height, @Nullable Runnable action, String... tip) {
        this.areas.add(new Area(x, y, width, height, action, tip.length == 0 ? null : List.of(tip)));
        return over(x, y, width, height);
    }

    protected Runnable click(Runnable action) {
        return () -> {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            action.run();
        };
    }

    /**
     * 단추 바탕. 글자는 부르는 쪽에서 씁니다.
     *
     * @param action null이면 눌리지 않는 단추
     * @return 글자색
     */
    protected int button(WindowArt normal, WindowArt hover, int x, int y, int width, int height, @Nullable Runnable action) {
        boolean over = action != null && area(x, y, width, height, action);
        (action == null ? WindowArt.BUTTON_OFF : over ? hover : normal).stretch(this.pose, x, y, width, height, 4);
        return action == null ? 0xD5D9D5 : WHITE;
    }

    /** 살 수 없을 때 누르면 안 된다는 소리가 납니다. */
    protected int buyButton(int x, int y, int width, int height, @Nullable Runnable action) {
        if (action == null) area(x, y, width, height, this::refuse);
        return button(WindowArt.BUY, WindowArt.BUY_HOVER, x, y, width, height, action);
    }

    protected void refuse() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.SHOP_DENY.get(), 1.0F));
    }

    protected int plainButton(int x, int y, int width, int height, @Nullable Runnable action) {
        return button(WindowArt.PLAIN, WindowArt.PLAIN_HOVER, x, y, width, height, action == null ? null : click(action));
    }

    protected int warnButton(int x, int y, int width, int height, @Nullable Runnable action) {
        return button(WindowArt.WARN, WindowArt.WARN_HOVER, x, y, width, height, action);
    }

    protected int tab(int x, int y, int width, String label, boolean on, Runnable select) {
        boolean over = area(x, y, width, 17, on ? null : click(select));
        (on ? WindowArt.TAB_ON : over ? WindowArt.TAB_HOVER : WindowArt.TAB).stretch(this.pose, x, y, width, 17, 3);
        center(label, x, width, y + 5, on ? INK : CREAM, on ? NONE : PLAIN_SHADOW);
        return x + width + 2;
    }

    /** 방금 산 것을 잠시 표시합니다. */
    protected void flash(String key) {
        this.flashKey = key;
        this.flashAt = Util.getMillis();
    }

    protected boolean flashing(String key) {
        return key.equals(this.flashKey) && flashLeft() > 0.0F;
    }

    protected boolean flashing() {
        return this.flashKey != null && flashLeft() > 0.0F;
    }

    protected float flashLeft() {
        return 1.0F - (Util.getMillis() - this.flashAt) / (float) FLASH_MS;
    }

    // ── 글자 ──

    protected static String tr(String key, Object... args) {
        return args.length == 0 ? plain("changmin_villager_turret.window." + key) : I18n.get("changmin_villager_turret.window." + key, args);
    }

    /** 채울 자리가 없는 글. 글 안의 % 기호가 그대로 보입니다. */
    protected static String plain(String key) {
        return Language.getInstance().getOrDefault(key);
    }

    /** 12.50 → 12.5, 3.00 → 3 */
    protected static String number(double value) {
        double rounded = Math.round(value * 100.0D) / 100.0D;
        return rounded == Math.rint(rounded) ? String.valueOf((long) rounded) : String.valueOf(rounded);
    }

    protected int width(String text) {
        return this.font.width(text) - 1;
    }

    protected void text(String text, int x, int y, int color) {
        this.font.draw(this.pose, text, x, y, color);
    }

    protected void text(String text, int x, int y, int color, int shadow) {
        if (shadow != NONE) this.font.draw(this.pose, text, x + 1, y + 1, shadow);
        this.font.draw(this.pose, text, x, y, color);
    }

    protected void center(String text, int x, int width, int y, int color) {
        center(text, x, width, y, color, NONE);
    }

    protected void center(String text, int x, int width, int y, int color, int shadow) {
        text(text, Math.round(x + (width - width(text)) / 2.0F), y, color, shadow);
    }

    protected List<String> wrap(String text, int width) {
        return this.font.getSplitter().splitLines(text, width + 1, Style.EMPTY).stream().map(FormattedText::getString).toList();
    }

    /** 자리에 다 들어가지 않으면 끝을 줄입니다. */
    protected String fit(String text, int width) {
        return width(text) <= width ? text : this.font.plainSubstrByWidth(text, width - width("..")) + "..";
    }

    protected void paragraph(String text, int x, int y, int width, int color, int maxLines) {
        List<String> lines = wrap(text, width);
        for (int i = 0; i < Math.min(maxLines, lines.size()); i++) text(lines.get(i), x, y + i * 10, color);
    }

    /** 밝은 바탕에서도 읽히는 테두리 글자. 아이템 위에 겹쳐 씁니다. */
    protected void outlined(String text, int x, int y, int color) {
        this.pose.pushPose();
        this.pose.translate(0.0D, 0.0D, FRONT);
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                if (i != 0 || j != 0) text(text, x + i, y + j, 0x2B1A12);
            }
        }
        this.pose.translate(0.0D, 0.0D, 1.0D);
        text(text, x, y, color);
        this.pose.popPose();
    }

    protected void tag(WindowArt kind, String text, int right, int y) {
        int width = width(text) + 8;
        this.pose.pushPose();
        this.pose.translate(0.0D, 0.0D, FRONT + 10.0F);
        kind.stretch(this.pose, right - width, y, width, 13, 3);
        text(text, right - width + 4, y + 3, WHITE, kind == WindowArt.TAG ? 0x5E1A17 : 0x11302E);
        this.pose.popPose();
    }

    protected void arrow(int x, int y, int color) {
        rect(x, y + 3, 7, 1, color);
        for (int i = 0; i < 4; i++) rect(x + 5 + i, y + i, 1, 7 - i * 2, color);
    }

    // ── 그림 ──

    protected void rect(int x, int y, int width, int height, int color) {
        GuiComponent.fill(this.pose, x, y, x + width, y + height, (color >>> 24) == 0 ? 0xFF000000 | color : color);
        RenderSystem.enableBlend();
    }

    protected void background(String name) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        WindowArt.bind(WindowArt.gui(name));
        GuiComponent.blit(this.pose, 0, 0, 0, 0, WINDOW_WIDTH, WINDOW_HEIGHT, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    /** 이 칸 밖은 그리지 않습니다. RenderSystem.disableScissor()로 끝냅니다. */
    protected void clip(int x, int y, int width, int height) {
        double scale = this.minecraft.getWindow().getGuiScale();
        int bottom = this.minecraft.getWindow().getHeight();
        RenderSystem.enableScissor((int) ((this.leftPos + x) * scale), (int) (bottom - (this.topPos + y + height) * scale), (int) (width * scale), (int) (height * scale));
    }

    /** 업그레이드 아이콘 (textures/gui/upgrade) */
    protected void icon(String name, int x, int y, int size, float alpha) {
        ResourceLocation texture = WindowArt.gui("upgrade/" + name);
        WindowArt.bind(texture);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
        GuiComponent.blit(this.pose, x, y, size, size, 0.0F, 0.0F, 16, 16, 16, 16);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    protected void item(ItemStack stack, int x, int y) {
        item(stack, x, y, 16);
    }

    protected void item(ItemStack stack, int x, int y, int size) {
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.translate(this.leftPos + x, this.topPos + y, 0.0D);
        view.scale(size / 16.0F, size / 16.0F, 1.0F);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableDepthTest();
        this.itemRenderer.renderAndDecorateItem(stack, 0, 0);
        view.popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
    }

    /** 아이템과 개수. 마크처럼 오른쪽 아래에 겹쳐 씁니다. */
    protected void stack(ItemStack stack, int count, int x, int y, boolean lacking, boolean tip) {
        item(stack, x, y);
        if (count != 1 && count != 0 || lacking) outlined(String.valueOf(count), x + 16 - width(String.valueOf(count)), y + 9, lacking ? 0xFF9D8C : WHITE);
        if (tip) area(x, y, 16, 16, null, name(stack));
    }

    /** 흐리게 만들기: 아이템 위에 바탕색을 덮습니다. */
    protected void veil(int x, int y, int width, int height, int argb) {
        this.pose.pushPose();
        this.pose.translate(0.0D, 0.0D, FRONT - 20.0F);
        rect(x, y, width, height, argb);
        this.pose.popPose();
    }

    protected static String name(ItemStack stack) {
        return stack.getHoverName().getString();
    }

    protected int have(Item item) {
        return Payment.count(this.minecraft.player, item);
    }

    protected boolean enough(List<ItemStack> cost, int times) {
        return Payment.canPay(this.minecraft.player, cost, times);
    }

    protected static float seconds() {
        return Util.getMillis() / 1000.0F;
    }

    // ── 터렛 모델 ──

    protected void resetSpin() {
        this.spin = 0.0F;
    }

    /** 창에서만 보이는 기뻐하는 동작 */
    protected static void cheer(LivingEntity entity) {
        if (entity instanceof AnimatedUnit unit) unit.getAnimator().play(UnitAnimationSet.CHEER);
    }

    /** 인벤토리의 플레이어 그림처럼 엔티티를 그립니다. 끌면 돌아갑니다. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    protected void model(LivingEntity entity, int x, int y, int width, int height) {
        area(x, y, width, height, () -> this.spinning = true);
        float tall = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity) instanceof UnitGeoRenderer renderer
                ? renderer.modelHeight(entity) : entity.getBbHeight();
        float wide = entity.getBbWidth() * TurretLook.scale(entity);
        float size = Math.min((height - 20) / (tall * 1.2F), (width - 6) / (wide * 2.2F));
        float body = entity.yBodyRot;
        float bodyOld = entity.yBodyRotO;
        float yaw = entity.getYRot();
        float pitch = entity.getXRot();
        float pitchOld = entity.xRotO;
        float head = entity.yHeadRot;
        float headOld = entity.yHeadRotO;
        float facing = 155.0F - this.spin;
        entity.yBodyRot = entity.yBodyRotO = facing;
        entity.yHeadRot = entity.yHeadRotO = facing;
        entity.setYRot(facing);
        entity.setXRot(0.0F);
        entity.xRotO = 0.0F;

        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        drawingModel = true;
        try {
            stage(x, y, width, height, size, (model, buffer) -> dispatcher.render(entity, 0.0D, 0.0D, 0.0D, 0.0F,
                    Minecraft.getInstance().getFrameTime(), model, buffer, LightTexture.FULL_BRIGHT));
        } finally {
            drawingModel = false;
            dispatcher.setRenderShadow(true);
            entity.yBodyRot = body;
            entity.yBodyRotO = bodyOld;
            entity.setYRot(yaw);
            entity.setXRot(pitch);
            entity.xRotO = pitchOld;
            entity.yHeadRot = head;
            entity.yHeadRotO = headOld;
        }
    }

    /**
     * 엔티티가 아닌 도안 모델을 그립니다. 끌면 돌아갑니다.
     *
     * @param boulder 경사 도안일 때 위에 얹을 바위. 아니면 null
     * @param shown   그릴 뼈
     * @param turn    처음에 돌려 둘 각도
     * @param wide    도안의 너비(블록)
     * @param tall    도안의 높이(블록)
     */
    protected void piece(Piece piece, @Nullable Piece boulder, float ticks, Predicate<GeoBone> shown, float turn, float wide, float tall, int x, int y, int width, int height) {
        area(x, y, width, height, () -> this.spinning = true);
        float size = Math.min((height - 22) / (tall * 1.1F), (width - 14) / (wide * 1.2F));
        clip(x, y, width, height);
        stage(x, y, width, height, size, (model, buffer) -> {
            model.mulPose(Vector3f.XP.rotationDegrees(-12.0F));
            model.mulPose(Vector3f.YP.rotationDegrees(turn + this.spin));
            draw(piece, ticks, shown, model, buffer);
            if (boulder == null) return;
            model.translate(0.0D, 1.45D, 0.0D);
            draw(boulder, 0.0F, bone -> true, model, buffer);
        });
        RenderSystem.disableScissor();
    }

    private static void draw(Piece piece, float ticks, Predicate<GeoBone> shown, PoseStack pose, MultiBufferSource buffer) {
        piece.pose(ticks);
        piece.draw(pose, buffer, LightTexture.FULL_BRIGHT, shown, null);
        piece.drawGlow(pose, buffer, shown);
    }

    /** 창 안의 이 자리에 입체 모델을 그릴 준비를 하고 그린 뒤 되돌립니다. */
    private void stage(int x, int y, int width, int height, float size, BiConsumer<PoseStack, MultiBufferSource> drawing) {
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.translate(this.leftPos + x + width / 2.0F, this.topPos + y + height - 8.0F, 1050.0D);
        view.scale(1.0F, 1.0F, -1.0F);
        RenderSystem.applyModelViewMatrix();
        PoseStack model = new PoseStack();
        model.translate(0.0D, 0.0D, 1000.0D);
        model.scale(size, size, size);
        model.mulPose(Vector3f.ZP.rotationDegrees(180.0F));
        model.mulPose(Vector3f.XP.rotationDegrees(9.0F));
        Lighting.setupForEntityInInventory();
        RenderSystem.enableDepthTest();
        MultiBufferSource.BufferSource buffer = Minecraft.getInstance().renderBuffers().bufferSource();
        try {
            RenderSystem.runAsFancy(() -> drawing.accept(model, buffer));
            buffer.endBatch();
        } finally {
            view.popPose();
            RenderSystem.applyModelViewMatrix();
            Lighting.setupFor3DItems();
            RenderSystem.disableDepthTest();
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    // ── 업그레이드 칸 ──

    enum NodeState { LOCK, OPEN, OWN, MAX, SHUT }

    protected void node(NodeState state, String icon, int x, int y, boolean selected, String badge, String tip, boolean affordable,
                        boolean flashing, Runnable select) {
        boolean over = area(x, y, 22, 22, click(select), tip);
        (switch (state) {
            case LOCK -> WindowArt.NODE_LOCK;
            case OPEN -> over ? WindowArt.NODE_OPEN_HOVER : WindowArt.NODE_OPEN;
            case OWN -> WindowArt.NODE_OWN;
            case MAX -> WindowArt.NODE_MAX;
            case SHUT -> WindowArt.NODE_SHUT;
        }).draw(this.pose, x, y);
        icon(icon, x + 3, y + 3, 16, state == NodeState.LOCK ? 0.5F : state == NodeState.SHUT ? 0.28F : 1.0F);
        if (flashing) rect(x + 1, y + 1, 20, 20, (int) (Mth.clamp(flashLeft(), 0.05F, 1.0F) * 255.0F) << 24 | 0xFFF6D2);
        if (!badge.isEmpty()) outlined(badge, x + 22 - width(badge), y + 15, WHITE);
        if (selected) WindowArt.SELECT.draw(this.pose, x - 2, y - 2);
        if (state == NodeState.LOCK) WindowArt.LOCK.draw(this.pose, x + 14, y - 2);
        else if (affordable) WindowArt.UP.draw(this.pose, x + 16, y - 3);
    }
}
