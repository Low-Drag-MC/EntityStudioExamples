package com.lowdragmc.esexamples.ai_playground.band.client;

import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.box;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.say;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.show;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.toggle;

import com.lowdragmc.esexamples.ai_playground.band.BandAct;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase;
import com.lowdragmc.esexamples.ai_playground.band.rules.Note;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * What one has before the stage from choosing a song to the applause: a screen, so that the keys of the strings mean
 * nothing else meanwhile. It is the menu, the show, or how the show went, whichever the stage is at.
 */
final class StageScreen extends ModularUIScreen {

    enum Mode {
        MENU,
        SHOW,
        RESULTS
    }

    /** How long the bows and the tomatoes are looked at before the paper comes, in ticks. */
    private static final int BOWS = 56;
    private static final int BOOS = 66;
    /** The show is left when that is asked twice within so many ticks. */
    private static final int SURE = 60;
    /** A window lower or narrower than this has smaller posters and shorter bars. */
    private static final int LOW = 265;
    private static final int NARROW = 440;

    private final BandStage stage;
    private final UIElement root;
    private final MenuCard menu;
    private final ShowHud hud;
    private final ResultCard results;
    private Mode mode = Mode.MENU;
    private int sure;

    private StageScreen(BandStage stage, UIElement root) {
        super(ModularUI.of(UI.of(root, Stylesheet.parse(Parts.LSS + MenuCard.LSS + ShowHud.LSS + ResultCard.LSS))), say("title"));
        this.stage = stage;
        this.root = root;
        menu = new MenuCard(stage, this::onClose);
        hud = new ShowHud(stage);
        results = new ResultCard(stage, this::onClose);
        // the interface is as large as its root says before any style is read
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        root.addChildren(hud.root, menu.root, results.root);
        root.addEventListener(UIEvents.TICK, event -> refresh());
        refresh();
    }

    static void open(BandStage stage) {
        if (!isOpenAt(stage)) {
            Minecraft.getInstance().setScreen(new StageScreen(stage, box("stage")));
        }
    }

    static void close(BandStage stage) {
        if (isOpenAt(stage)) {
            Minecraft.getInstance().setScreen(null);
        }
    }

    static boolean isOpenAt(BandStage stage) {
        return Minecraft.getInstance().screen instanceof StageScreen screen && screen.stage == stage;
    }

    /** Whether one chooses at {@code stage}, and looks at the snail meanwhile. */
    static boolean choosesAt(BandStage stage) {
        return Minecraft.getInstance().screen instanceof StageScreen screen && screen.stage == stage && screen.mode == Mode.MENU;
    }

    private void refresh() {
        if (stage.isClosed()) {
            onClose();
            return;
        }
        toggle(root, "tight", height < LOW);
        toggle(root, "narrow", width < NARROW);
        Phase phase = stage.stage().phase();
        sure = Math.max(0, sure - 1);
        boolean early = phase == Phase.BOWS && stage.stage().elapsed() < BOWS || phase == Phase.BOOED && stage.stage().elapsed() < BOOS;
        mode = stage.run() != null || stage.me() != null && phase == Phase.OPENING || stage.done() != null && early
                ? Mode.SHOW : stage.done() != null ? Mode.RESULTS : Mode.MENU;
        hud.refresh(show(hud.root, mode == Mode.SHOW), sure > 0);
        menu.refresh(show(menu.root, mode == Mode.MENU));
        results.refresh(show(results.root, mode == Mode.RESULTS));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (mode == Mode.SHOW) {
            if (key == GLFW.GLFW_KEY_ESCAPE && sure == 0 && stage.run() != null) {
                sure = SURE;
                return true;
            }
            int lane = BandKeys.lane(key, scan);
            if (lane >= 0) {
                stage.press(lane);
                return true;
            }
            if (BandKeys.CROAK.matches(key, scan)) {
                stage.croak();
                return true;
            }
        } else if (mode == Mode.MENU && menu.key(key)) {
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        int lane = BandKeys.lane(key, scan);
        if (lane >= 0) {
            stage.release(lane);
        }
        return super.keyReleased(key, scan, modifiers);
    }

    @Override
    public void removed() {
        super.removed();
        for (int lane = 0; lane < Note.LANES; lane++) {
            stage.release(lane);
        }
        stage.preview(-1);
        stage.forget();
        if (stage.me() != null) {
            stage.ask(BandAct.Action.LEAVE);
        }
    }
}
