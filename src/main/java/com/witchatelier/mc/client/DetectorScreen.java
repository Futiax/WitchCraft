package com.witchatelier.mc.client;

import com.witchatelier.core.magic.spell.DetectorCondition;
import com.witchatelier.core.magic.spell.DetectorCondition.Choice;
import com.witchatelier.mc.block.SpellDetectorBlock;
import com.witchatelier.mc.block.entity.SpellDetectorBlockEntity;
import com.witchatelier.mc.magic.InkNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/** Sets what a spell detector waits for: one line for each thing that must hold, with choices side by side. Changes apply at once. */
public final class DetectorScreen extends Screen {
    private static final String TEXT = "gui.witch_atelier.detector.";
    private static final int WIDEST = 420;
    private static final int TOP = 32;
    private static final int LINE = 22;
    private static final int BUTTON = 20;
    /** Room for "and" before a line, and for "or" between two choices. */
    private static final int AND = 26;
    private static final int OR = 16;
    private static final int GRAY = 0xFFA0A0A0;
    private static final int WHITE = 0xFFFFFFFF;

    private final SpellDetectorBlockEntity detector;
    private final List<List<Choice>> lines = new ArrayList<>();
    private int memory;
    private boolean open;
    private final List<ChoiceButton> choices = new ArrayList<>();

    private DetectorScreen(SpellDetectorBlockEntity detector) {
        super(Component.translatable("block.witch_atelier.spell_detector"));
        this.detector = detector;
        detector.condition().lines().forEach(line -> this.lines.add(new ArrayList<>(line)));
        this.memory = SpellDetectorBlockEntity.MEMORIES.contains(detector.memory()) ? detector.memory() : SpellDetectorBlockEntity.MEMORIES.getFirst();
        this.open = detector.getBlockState().getValue(SpellDetectorBlock.OPEN);
    }

    public static void open(SpellDetectorBlockEntity detector) {
        Minecraft.getInstance().gui.setScreen(new DetectorScreen(detector));
    }

    private static MutableComponent signalName(String signal) {
        return DetectorCondition.EFFECTS.contains(signal) ? Component.translatable("spell.witch_atelier.effect." + signal)
                : Component.translatable(signal.equals(DetectorCondition.ANY) ? TEXT + "any" : "spell.witch_atelier.element." + signal);
    }

    private int wide() {
        return Math.min(WIDEST, this.width - 12);
    }

    private int left() {
        return (this.width - wide()) / 2;
    }

    @Override
    protected void init() {
        this.choices.clear();
        int choiceWidth = (wide() - AND - DetectorCondition.MOST_CHOICES * OR - BUTTON) / DetectorCondition.MOST_CHOICES;
        for (int i = 0; i < this.lines.size(); i++) {
            List<Choice> line = this.lines.get(i);
            int y = TOP + i * LINE;
            int x = left() + AND;
            for (int k = 0; k < line.size(); k++) {
                ChoiceButton button = new ChoiceButton(x, y, choiceWidth, line, k);
                this.choices.add(button);
                addRenderableWidget(button);
                x += choiceWidth + OR;
            }
            if (line.size() < DetectorCondition.MOST_CHOICES) {
                addRenderableWidget(Button.builder(Component.literal("+"), b -> pick(null, signal -> line.add(new Choice(signal, false))))
                        .bounds(x, y, BUTTON, BUTTON).tooltip(Component.translatable(TEXT + "add_choice")).build());
            }
        }
        if (this.lines.size() < DetectorCondition.MOST_LINES) {
            addRenderableWidget(Button.builder(Component.translatable(TEXT + "add_line"), b -> pick(null, signal -> this.lines.add(new ArrayList<>(List.of(new Choice(signal, false))))))
                    .bounds(left() + AND, TOP + this.lines.size() * LINE, 110, BUTTON).tooltip(Component.translatable(TEXT + "add_line.tooltip")).build());
        }
        int third = (wide() - 8) / 3;
        int y = this.height - 48;
        addRenderableWidget(CycleButton.<Integer>builder(ticks -> Component.translatable(TEXT + "memory." + ticks), this.memory).withValues(SpellDetectorBlockEntity.MEMORIES)
                .withTooltip(ticks -> Tooltip.create(Component.translatable(TEXT + "memory.tooltip")))
                .create(left(), y, third, BUTTON, Component.translatable(TEXT + "memory"), (button, value) -> {
                    this.memory = value;
                    send(false);
                }));
        addRenderableWidget(CycleButton.booleanBuilder(Component.translatable(TEXT + "passes"), Component.translatable(TEXT + "stops"), this.open).displayOnlyValue()
                .create(left() + third + 4, y, third, BUTTON, Component.translatable(TEXT + "matter"), (button, value) -> {
                    this.open = value;
                    send(false);
                }));
        addRenderableWidget(Button.builder(Component.translatable(TEXT + "forget"), b -> send(true)).bounds(left() + 2 * (third + 4), y, third, BUTTON)
                .tooltip(Component.translatable(TEXT + "forget.tooltip")).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(this.width / 2 - 75, this.height - 24, 150, BUTTON).build());
        color();
    }

    private void pick(@Nullable String current, Consumer<String> then) {
        this.minecraft.gui.setScreen(new Picker(current, then));
    }

    private void changed() {
        this.lines.removeIf(List::isEmpty);
        send(false);
        rebuildWidgets();
    }

    private void send(boolean forget) {
        ClientPacketDistributor.sendToServer(new InkNetwork.SetDetectorPayload(this.detector.getBlockPos(), new DetectorCondition(List.copyOf(this.lines)).toString(),
                this.memory, this.open, forget));
    }

    /** What holds right now is green. */
    private void color() {
        for (ChoiceButton button : this.choices) {
            Choice choice = button.choice();
            MutableComponent name = signalName(choice.signal());
            button.setMessage((choice.not() ? Component.translatable(TEXT + "not", name) : name)
                    .withStyle(choice.holds(this.detector.now()::contains) ? ChatFormatting.GREEN : ChatFormatting.WHITE));
        }
    }

    @Override
    public void tick() {
        if (this.detector.isRemoved()) {
            onClose();
            return;
        }
        color();
    }

    private Component list(String key, List<String> signals) {
        MutableComponent names = Component.empty();
        for (String signal : signals) {
            if (!signal.equals(DetectorCondition.ANY)) {
                names.append(names.getSiblings().isEmpty() ? "" : ", ").append(signalName(signal));
            }
        }
        return names.getSiblings().isEmpty() ? Component.translatable(TEXT + key, Component.translatable(TEXT + "nothing")) : Component.translatable(TEXT + key, names);
    }

    private void line(GuiGraphicsExtractor graphics, Component text, int y, int color) {
        String all = text.getString();
        String fits = this.font.width(all) <= wide() ? all : this.font.plainSubstrByWidth(all, wide() - this.font.width("…")) + "…";
        graphics.text(this.font, fits, left(), y, color);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.centeredText(this.font, this.title, this.width / 2, 6, WHITE);
        boolean holds = new DetectorCondition(List.copyOf(this.lines)).holds(this.detector.now()::contains);
        graphics.centeredText(this.font, Component.translatable(TEXT + (this.lines.isEmpty() ? "none" : holds ? "holds" : "waits")), this.width / 2, 18,
                holds ? 0xFF55FF55 : GRAY);
        for (int i = 1; i < this.lines.size(); i++) {
            graphics.text(this.font, Component.translatable(TEXT + "and"), left(), TOP + i * LINE + 6, GRAY);
        }
        for (ChoiceButton button : this.choices) {
            if (button.place > 0) {
                graphics.centeredText(this.font, Component.translatable(TEXT + "or"), button.getX() - OR / 2, button.getY() + 6, GRAY);
            }
        }
        line(graphics, list("now", this.detector.now()), this.height - 72, WHITE);
        line(graphics, list("before", this.detector.before()), this.height - 61, GRAY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    /** Left click to change it, right click to ask for the contrary, middle click to take it away. */
    private final class ChoiceButton extends Button.Plain {
        private final List<Choice> line;
        private final int place;

        private ChoiceButton(int x, int y, int width, List<Choice> line, int place) {
            super(x, y, width, BUTTON, Component.empty(), b -> {
            }, DEFAULT_NARRATION);
            this.line = line;
            this.place = place;
            setTooltip(Tooltip.create(signalName(choice().signal()).append("\n").append(Component.translatable(TEXT + "choice.tooltip").withStyle(ChatFormatting.GRAY))));
        }

        private Choice choice() {
            return this.line.get(this.place);
        }

        @Override
        protected boolean isValidClickButton(MouseButtonInfo button) {
            return button.button() <= 2;
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            switch (event.button()) {
                case 1 -> {
                    this.line.set(this.place, new Choice(choice().signal(), !choice().not()));
                    changed();
                }
                case 2 -> {
                    this.line.remove(this.place);
                    changed();
                }
                default -> change();
            }
        }

        @Override
        public void onPress(net.minecraft.client.input.InputWithModifiers input) {
            change();
        }

        private void change() {
            pick(choice().signal(), signal -> {
                if (signal.isEmpty()) {
                    this.line.remove(this.place);
                } else {
                    this.line.set(this.place, new Choice(signal, choice().not()));
                }
            });
        }
    }

    /** Every element and effect to choose from. */
    private final class Picker extends Screen {
        private static final int CELL = 13;
        private final @Nullable String current;
        private final Consumer<String> then;

        private Picker(@Nullable String current, Consumer<String> then) {
            super(Component.translatable(TEXT + "pick"));
            this.current = current;
            this.then = then;
        }

        private int columns() {
            return Math.clamp((this.width - 12) / 76, 1, 7);
        }

        private int rows(List<String> signals) {
            return (signals.size() + columns() - 1) / columns();
        }

        private int effectsTop() {
            return 16 + rows(DetectorCondition.ELEMENTS) * CELL + 5;
        }

        @Override
        protected void init() {
            grid(DetectorCondition.ELEMENTS, 16);
            grid(DetectorCondition.EFFECTS, effectsTop());
            int y = Math.min(this.height - 18, effectsTop() + rows(DetectorCondition.EFFECTS) * CELL + 6);
            if (this.current != null) {
                addRenderableWidget(Button.builder(Component.translatable(TEXT + "remove"), b -> choose("")).bounds(this.width / 2 - 104, y, 100, 16).build());
            }
            addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(this.current == null ? this.width / 2 - 50 : this.width / 2 + 4, y, 100, 16).build());
        }

        private void grid(List<String> signals, int top) {
            int cell = Math.min(110, (this.width - 12) / columns());
            int left = (this.width - cell * columns()) / 2;
            for (int i = 0; i < signals.size(); i++) {
                String signal = signals.get(i);
                Component name = signalName(signal).withStyle(signal.equals(this.current) ? ChatFormatting.YELLOW : ChatFormatting.WHITE);
                Button button = Button.builder(name, b -> choose(signal)).bounds(left + i % columns() * cell, top + i / columns() * CELL, cell - 1, CELL - 1).build();
                if (DetectorCondition.EFFECTS.contains(signal)) {
                    button.setTooltip(Tooltip.create(Component.translatable("spell.witch_atelier.effect." + signal + ".tooltip")));
                }
                addRenderableWidget(button);
            }
        }

        private void choose(String signal) {
            this.then.accept(signal);
            onClose();
            changed();
        }

        @Override
        public void onClose() {
            this.minecraft.gui.setScreen(DetectorScreen.this);
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics) {
            super.extractRenderState(graphics);
            graphics.centeredText(this.font, this.title, this.width / 2, 4, WHITE);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        public boolean isInGameUi() {
            return true;
        }
    }
}
