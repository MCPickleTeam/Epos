package net.picklejar.ignemadferrum.common.config;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public final class WorldChoice {
    private String ores = ModConfigs.getOres().getMode();
    private boolean oresPicked;
    private double deposits = ModConfigs.getOres().getDepositMultiplier();
    private double veins = ModConfigs.getOres().getVeinMultiplier();
    private double strays = ModConfigs.getOres().getStrayMultiplier();
    private boolean roads = ModConfigs.getGameplay().isRoads();

    public void pickOres(String mode) {
        ores = mode;
        oresPicked = true;
    }

    public void worldType(boolean terrumbra) {
        if (!oresPicked) {
            ores = ModConfigs.getOres().startMode(terrumbra);
        }
    }
}
