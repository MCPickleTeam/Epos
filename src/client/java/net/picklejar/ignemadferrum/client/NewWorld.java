package net.picklejar.ignemadferrum.client;

import java.math.BigDecimal;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.OreConfig;
import net.picklejar.ignemadferrum.common.config.WorldChoice;

public interface NewWorld {
    int WIDTH = 308;
    int SPACE = 7;
    int THIRD = (WIDTH - 2 * SPACE) / 3;
    double STEP = 0.25;

    WorldChoice iaf$choice();

    static void ores(GridLayout.RowHelper rows, WorldChoice choice, WorldCreationUiState world) {
        choice.worldType(terrumbra(world));
        Multiplier deposits = new Multiplier("deposits", 4.0, choice.getDeposits(), choice::setDeposits);
        Multiplier veins = new Multiplier("veins", 2.0, choice.getVeins(), choice::setVeins);
        Multiplier strays = new Multiplier("strays", 4.0, choice.getStrays(), choice::setStrays);
        deposits.visible = strays.visible = veins.visible = choice.getOres().equals("custom");
        CycleButton<String> modes = rows.addChild(CycleButton.<String>builder(mode -> Component.translatable("createWorld.epos.ores." + mode), choice.getOres())
                .withValues(OreConfig.MODES)
                .withTooltip(mode -> Tooltip.create(Component.translatable("createWorld.epos.ores." + mode + ".info")))
                .create(0, 0, WIDTH, Button.DEFAULT_HEIGHT, Component.translatable("createWorld.epos.ores"), (button, mode) -> {
                    choice.pickOres(mode);
                    deposits.visible = strays.visible = veins.visible = mode.equals("custom");
                }), 2);
        LinearLayout sliders = rows.addChild(LinearLayout.horizontal().spacing(SPACE), 2);
        sliders.addChild(deposits);
        sliders.addChild(strays);
        sliders.addChild(veins);
        world.addListener(state -> {
            choice.worldType(terrumbra(state));
            modes.setValue(choice.getOres());
            deposits.visible = strays.visible = veins.visible = choice.getOres().equals("custom");
        });
    }

    private static boolean terrumbra(WorldCreationUiState world) {
        return world.getSettings().selectedDimensions().get(IgnemAdFerrum.TERRUMBRA_STEM).isPresent();
    }

    final class Multiplier extends AbstractSliderButton {
        private final String key;
        private final double most;
        private final DoubleConsumer chosen;

        private Multiplier(String key, double most, double now, DoubleConsumer chosen) {
            super(0, 0, THIRD, Button.DEFAULT_HEIGHT, Component.empty(), now / most);
            this.key = "createWorld.epos.ores." + key;
            this.most = most;
            this.chosen = chosen;
            setTooltip(Tooltip.create(Component.translatable(this.key + ".info")));
            updateMessage();
        }

        private double times() {
            return Math.round(value * most / STEP) * STEP;
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable(key, BigDecimal.valueOf(times()).stripTrailingZeros().toPlainString()));
        }

        @Override
        protected void applyValue() {
            chosen.accept(times());
        }
    }
}
