package net.shattergui.test;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.shattergui.ShatterGuiClient;
import net.shattergui.config.ShatterConfig;
import net.shattergui.config.screen.ShatterConfigScreen;
import net.shattergui.editor.FxEditor;
import net.shattergui.editor.FxEditorScreen;
import net.shattergui.fx.FxDef;
import net.shattergui.platform.impl.Mc26;
import net.shattergui.ui.Card;
import net.shattergui.ui.ConfirmDialog;
import net.shattergui.ui.Dropdown;
import net.shattergui.ui.ScrollView;
import net.shattergui.ui.TextField;
import net.shattergui.ui.UiScreen;
import net.shattergui.ui.Widget;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

final class DoubleClickScenario {
    private static final long SLOW_MS = 450;

    private DoubleClickScenario() {
    }

    static void run(ClientGameTestContext context, BiConsumer<Boolean, String> check, Consumer<String> shot, String name) {
        ShatterConfig live = ShatterConfig.get();
        String effect = live.effect;
        String open = live.openEffect;
        List<String> favorites = new ArrayList<>(live.favorites);
        try {
            effectGrid(context, check, shot, name);
            favoriteStar(context, check, name);
            screenPicker(context, check, shot, name);
            layerRename(context, check, shot, name);
        } finally {
            context.runOnClient(mc -> Mc26.setScreen(null));
            context.waitTicks(3);
            live.effect = effect;
            live.openEffect = open;
            live.favorites.clear();
            live.favorites.addAll(favorites);
        }
    }

    private static void effectGrid(ClientGameTestContext context, BiConsumer<Boolean, String> check, Consumer<String> shot, String name) {
        openSettings(context, ShatterConfigScreen.Tab.EFFECTS);
        List<String> names = context.computeOnClient(mc -> effectCards().stream().map(c -> c.tooltipTitle().getString()).toList());
        check.accept(names.size() >= 3, name + ": the effect grid has cards, got " + names);
        String first = names.get(0);
        String second = names.get(1);
        String third = names.get(2);

        long fast = fastDouble(context, card(third), card(third));
        boolean asked = context.computeOnClient(mc -> topOverlay() instanceof ConfirmDialog);
        shot.accept(name + "_grid_fast");
        check.accept(asked, name + ": two quick clicks on “" + third + "” ask to use it (" + fast + " ms apart)");
        check.accept(third.equals(selectedName(context)), name + ": two quick clicks select “" + third + "”, got " + selectedName(context));
        if (asked) {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
            check.accept(context.computeOnClient(mc -> topOverlay() == null), name + ": Esc closes the question");
        }

        slowDouble(context, card(second));
        check.accept(context.computeOnClient(mc -> topOverlay() == null),
                name + ": two slow clicks (" + SLOW_MS + " ms) on “" + second + "” do not ask");
        check.accept(second.equals(selectedName(context)), name + ": two slow clicks select “" + second + "”, got " + selectedName(context));

        long apart = fastDouble(context, card(first), card(second));
        boolean askedApart = context.computeOnClient(mc -> topOverlay() instanceof ConfirmDialog);
        shot.accept(name + "_grid_two_cards");
        check.accept(!askedApart, name + ": quick clicks on “" + first + "” then “" + second + "” are two single clicks ("
                + apart + " ms apart)");
        check.accept(second.equals(selectedName(context)), name + ": the second card is selected, got " + selectedName(context));
        closeOverlays(context);
    }

    private static void favoriteStar(ClientGameTestContext context, BiConsumer<Boolean, String> check, String name) {
        Function<UiScreen, Widget> star = s -> ChooseScenario.find(Mc26.screen(),
                w -> w.getClass().getSimpleName().equals("FavoriteStar")).getFirst();
        List<String> before = new ArrayList<>(work(context).favorites);
        long fast = fastDouble(context, star, star);
        check.accept(work(context).favorites.equals(before),
                name + ": two quick clicks on the star toggle it twice (" + fast + " ms apart), got " + work(context).favorites);
        slowDouble(context, star);
        check.accept(work(context).favorites.equals(before), name + ": two slow clicks on the star toggle it twice");
        fastDouble(context, star, null);
        check.accept(work(context).favorites.size() == before.size() + 1, name + ": one click marks a favourite");
        fastDouble(context, star, null);
        check.accept(work(context).favorites.equals(before), name + ": one more click removes it");
    }

    private static void screenPicker(ClientGameTestContext context, BiConsumer<Boolean, String> check, Consumer<String> shot, String name) {
        openSettings(context, ShatterConfigScreen.Tab.SCREENS);
        String onClose = context.computeOnClient(mc -> net.minecraft.network.chat.Component
                .translatable("ui.shatter_gui.screens.on_close").getString());
        Function<UiScreen, Widget> picker = s -> ChooseScenario.find(Mc26.screen(), w -> w instanceof Dropdown<?>
                && w.tooltipTitle() != null && w.tooltipTitle().getString().equals(onClose)).getFirst();
        Map<String, String> overrides = new HashMap<>(work(context).overrides);
        Set<String> disabled = new HashSet<>(work(context).disabledScreens);
        fastDouble(context, picker, null);
        context.waitTicks(10);
        boolean popup = context.computeOnClient(mc -> topOverlay() != null);
        check.accept(popup, name + ": a click on a screen's “On close” opens the list");
        if (!popup) {
            return;
        }
        Function<UiScreen, Widget> option = s -> {
            UiScreen.Overlay o = s.topOverlay();
            Dropdown<?> d = (Dropdown<?>) picker.apply(s);
            int visible = Math.min(9, d.optionCount());
            int itemH = (o.h - 4) / visible;
            return spot(o.x + 10, o.y + 2 + itemH * (visible - 1), o.w - 20, itemH);
        };
        long fast = fastDouble(context, option, option);
        context.waitTicks(15);
        shot.accept(name + "_screen_picker");
        Set<String> changed = new HashSet<>();
        Map<String, String> now = work(context).overrides;
        for (String key : union(overrides.keySet(), now.keySet())) {
            if (!Objects.equals(overrides.get(key), now.get(key))) {
                changed.add(key);
            }
        }
        for (String key : union(disabled, new HashSet<>(work(context).disabledScreens))) {
            if (disabled.contains(key) != work(context).disabledScreens.contains(key)) {
                changed.add(key);
            }
        }
        String selected = context.computeOnClient(mc -> field(Mc26.screen(), "selectedScreen"));
        boolean noOverlay = context.computeOnClient(mc -> topOverlay() == null);
        ShatterGuiClient.LOGGER.info("[ShatterTest] {}: screen picker double click {} ms apart: changed {}, selected {}, overlay {}",
                name, fast, changed, selected, !noOverlay);
        check.accept(changed.size() == 1, name + ": a double click in the list sets one screen's effect, changed " + changed);
        check.accept(noOverlay, name + ": the second click does not open another list");
        check.accept(changed.size() == 1 && changed.contains(selected),
                name + ": the second click does not land on the card below, selected " + selected);
        closeOverlays(context);
    }

    private static void layerRename(ClientGameTestContext context, BiConsumer<Boolean, String> check, Consumer<String> shot, String name) {
        int scale = context.computeOnClient(mc -> mc.options.guiScale().get());
        EditorScenario.setScale(context, 2);
        try {
            layerRenameAtScale2(context, check, shot, name);
        } finally {
            context.runOnClient(mc -> Mc26.setScreen(null));
            context.waitTicks(3);
            EditorScenario.setScale(context, scale);
        }
    }

    private static void layerRenameAtScale2(ClientGameTestContext context, BiConsumer<Boolean, String> check, Consumer<String> shot,
                                            String name) {
        openSettings(context, ShatterConfigScreen.Tab.CUSTOM);
        context.runOnClient(mc -> {
            ((ShatterConfigScreen) Mc26.screen()).effectEditor();
            ((ShatterConfigScreen) Mc26.screen()).openEditorFullscreen();
        });
        context.waitFor(mc -> Mc26.screen() instanceof FxEditorScreen, 100);
        context.waitTicks(5);
        context.runOnClient(mc -> {
            FxEditor editor = ((FxEditorScreen) Mc26.screen()).editor();
            editor.newEffect("empty");
            editor.addLayer(FxDef.Module.SPIN);
            editor.addLayer(FxDef.Module.SCALE);
        });
        context.waitTicks(15);
        Function<UiScreen, Widget> row = s -> {
            Widget r = ChooseScenario.find(Mc26.screen(), w -> w.getClass().getSimpleName().equals("ItemRow")).getFirst();
            return spot(r.x + 4, r.y, 30, r.h);
        };
        shot.accept(name + "_layers");
        boolean hasRow = context.computeOnClient(mc -> !ChooseScenario.find(Mc26.screen(),
                w -> w.getClass().getSimpleName().equals("ItemRow")).isEmpty());
        if (!hasRow) {
            String kinds = context.computeOnClient(mc -> ChooseScenario.find(Mc26.screen(), w -> true).stream()
                    .map(w -> w.getClass().getSimpleName()).distinct().toList().toString());
            ShatterGuiClient.LOGGER.info("[ShatterTest] {}: widgets on the editor page: {}", name, kinds);
        }
        check.accept(hasRow, name + ": the editor lists the layers");
        if (!hasRow) {
            return;
        }
        slowDouble(context, row);
        check.accept(!renaming(context), name + ": two slow clicks on a layer do not rename it");
        long fast = fastDouble(context, row, row);
        boolean renaming = renaming(context);
        shot.accept(name + "_layer_rename");
        check.accept(renaming, name + ": two quick clicks on a layer rename it (" + fast + " ms apart)");
        if (renaming) {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
        }
    }

    private static boolean renaming(ClientGameTestContext context) {
        return context.computeOnClient(mc -> Mc26.screen() instanceof UiScreen s && s.focused() instanceof TextField t
                && t.parent() != null && t.parent().getClass().getSimpleName().equals("ItemRow"));
    }

    private static Set<String> union(Set<String> a, Set<String> b) {
        Set<String> out = new HashSet<>(a);
        out.addAll(b);
        return out;
    }

    private static void openSettings(ClientGameTestContext context, ShatterConfigScreen.Tab tab) {
        context.setScreen(() -> new ShatterConfigScreen(null));
        context.waitTicks(3);
        context.runOnClient(mc -> ((ShatterConfigScreen) Mc26.screen()).selectTab(tab));
        context.waitTicks(15);
    }

    private static List<Card> effectCards() {
        List<Card> out = new ArrayList<>();
        for (Widget w : ChooseScenario.find(Mc26.screen(), w -> w instanceof Card && w.tooltipTitle() != null
                && !findIn(w, x -> x.getClass().getSimpleName().equals("FavoriteStar")).isEmpty())) {
            out.add((Card) w);
        }
        return out;
    }

    private static Function<UiScreen, Widget> card(String title) {
        return s -> {
            for (Card c : effectCards()) {
                if (c.tooltipTitle().getString().equals(title)) {
                    return c;
                }
            }
            throw new IllegalStateException("no card " + title);
        };
    }

    private static Widget spot(int x, int y, int w, int h) {
        Widget spot = new Widget() {
            @Override
            protected void draw(net.shattergui.ui.Ui ui) {
            }
        };
        spot.x = x;
        spot.y = y;
        spot.w = w;
        spot.h = h;
        return spot;
    }

    private static List<Widget> findIn(Widget root, java.util.function.Predicate<Widget> test) {
        List<Widget> out = new ArrayList<>();
        walk(root, test, out);
        return out;
    }

    private static void walk(Widget w, java.util.function.Predicate<Widget> test, List<Widget> out) {
        if (!w.visible) {
            return;
        }
        if (test.test(w)) {
            out.add(w);
        }
        if (w instanceof net.shattergui.ui.Container c) {
            for (Widget child : c.children()) {
                walk(child, test, out);
            }
        } else if (w instanceof ScrollView view) {
            walk(view.content(), test, out);
        }
    }

    private static UiScreen.Overlay topOverlay() {
        return Mc26.screen() instanceof UiScreen s ? s.topOverlay() : null;
    }

    private static void closeOverlays(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            if (Mc26.screen() instanceof UiScreen s) {
                for (UiScreen.Overlay o : new ArrayList<>(s.overlays())) {
                    s.closeOverlay(o);
                }
            }
        });
        context.waitTicks(3);
    }

    private static String selectedName(ClientGameTestContext context) {
        return context.computeOnClient(mc -> {
            String id = field(Mc26.screen(), "selectedEffect");
            for (Card c : effectCards()) {
                try {
                    var f = c.getClass().getDeclaredField("selected");
                    f.setAccessible(true);
                    if (((java.util.function.BooleanSupplier) f.get(c)).getAsBoolean()) {
                        return c.tooltipTitle().getString();
                    }
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
            return "none (" + id + ")";
        });
    }

    private static String field(Object screen, String name) {
        try {
            var f = ShatterConfigScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            return String.valueOf(f.get(screen));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ShatterConfig work(ClientGameTestContext context) {
        return context.computeOnClient(mc -> {
            try {
                var f = ShatterConfigScreen.class.getDeclaredField("work");
                f.setAccessible(true);
                return (ShatterConfig) f.get(Mc26.screen());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static double[] point(ClientGameTestContext context, Function<UiScreen, Widget> target) {
        context.runOnClient(mc -> {
            Widget w = target.apply((UiScreen) Mc26.screen());
            for (Widget p = w.parent(); p != null; p = p.parent()) {
                if (p instanceof ScrollView view) {
                    view.reveal(w);
                }
            }
        });
        context.waitTicks(12);
        return context.computeOnClient(mc -> {
            Widget w = target.apply((UiScreen) Mc26.screen());
            double scale = mc.getWindow().getGuiScale();
            return new double[]{(w.x + w.w / 2.0) * scale, (w.y + w.h / 2.0) * scale};
        });
    }

    private static void press(ClientGameTestContext context) {
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static long fastDouble(ClientGameTestContext context, Function<UiScreen, Widget> first, Function<UiScreen, Widget> second) {
        double[] a = point(context, first);
        double[] b = second == null ? null : first == second ? a : point(context, second);
        context.getInput().setCursorPos(a[0], a[1]);
        context.waitTick();
        long start = System.nanoTime();
        press(context);
        if (b != null) {
            layoutNow(context);
            if (b != a) {
                context.getInput().setCursorPos(b[0], b[1]);
            }
            press(context);
        }
        long ms = (System.nanoTime() - start) / 1_000_000L;
        context.waitTicks(5);
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(3);
        return ms;
    }

    private static void layoutNow(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            if (!(Mc26.screen() instanceof UiScreen screen)) {
                return;
            }
            try {
                var layout = UiScreen.class.getDeclaredMethod("layoutRoot", int.class, int.class);
                layout.setAccessible(true);
                var root = UiScreen.class.getDeclaredField("root");
                root.setAccessible(true);
                int w = mc.getWindow().getGuiScaledWidth();
                int h = mc.getWindow().getGuiScaledHeight();
                ((Widget) root.get(screen)).setBounds(0, 0, w, h);
                layout.invoke(screen, w, h);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static void slowDouble(ClientGameTestContext context, Function<UiScreen, Widget> target) {
        double[] a = point(context, target);
        context.getInput().setCursorPos(a[0], a[1]);
        context.waitTick();
        press(context);
        context.waitTick();
        try {
            Thread.sleep(SLOW_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        press(context);
        context.waitTicks(5);
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(3);
    }
}
