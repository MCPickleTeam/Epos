package net.picklejar.epos.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.item.LeadItem;
import net.picklejar.epos.client.smithing.StationView;
import net.picklejar.epos.combat.CombatData;
import net.picklejar.epos.entity.Captivity;
import net.picklejar.epos.entity.Downed;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.entity.Quarrel;

public final class AimActions {
    private static final int ASIDE = 9;
    private static final int LINE = 11;
    private static final int KEY = 0xFFE8D5B0;
    private static final int TEXT = 0xFFF2EEE4;

    private record Line(Component key, Component what) {
    }

    private AimActions() {
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.screen != null || minecraft.options.hideGui || !minecraft.options.getCameraType().isFirstPerson()
                || player.isSpectator() || player.isScoping() || player.isUsingItem() || Downed.is(player) || Captivity.bound(player)
                || TalkView.talking() || StationView.working()) {
            return;
        }
        List<Line> lines = lines(minecraft, player);
        int x = graphics.guiWidth() / 2 + ASIDE;
        int y = (graphics.guiHeight() - LINE * lines.size()) / 2 + 1;
        for (Line line : lines) {
            graphics.text(minecraft.font, line.key, x, y, KEY, true);
            graphics.text(minecraft.font, line.what, x + minecraft.font.width(line.key) + 4, y, TEXT, true);
            y += LINE;
        }
    }

    private static List<Line> lines(Minecraft minecraft, LocalPlayer player) {
        List<Line> lines = new ArrayList<>();
        Component use = key(minecraft.options.keyUse);
        if (GroundItems.aimed(minecraft) instanceof ItemEntity item) {
            Component what = Actions.take(item.getItem());
            lines.add(new Line(use, item.getItem().getCount() > 1 ? what.copy().append(" x" + item.getItem().getCount()) : what));
            return lines;
        }
        if (minecraft.hitResult instanceof EntityHitResult hit) {
            Entity aimed = hit.getEntity();
            if (aimed instanceof Person person && (person.getLeashHolder() == player || Downed.is(person) && !person.isLeashed() && player.getMainHandItem().getItem() instanceof LeadItem)) {
                lines.add(new Line(use, Actions.say(person.isLeashed() ? "untie" : "tie")));
            } else if (aimed instanceof LivingEntity one && Downed.is(one)) {
                if (aimed instanceof Person || aimed instanceof net.minecraft.world.entity.player.Player) {
                    lines.add(new Line(use, aimed instanceof Person person && person.faction() != null && !person.outlaw()
                            ? Actions.crime(Actions.say("rob")) : Actions.say("search")));
                }
                if (CombatData.isWeapon(player.getMainHandItem()) && !Quarrel.gentle(player)) {
                    lines.add(new Line(key(minecraft.options.keyAttack), Actions.say("finish")));
                }
            } else if (CombatRose.inFight()) {
                return lines;
            } else if (aimed instanceof Person person) {
                if (!Captivity.helpless(person) && person.faction() != null && !person.isAggressive()) {
                    lines.add(new Line(use, Actions.say(person.isSleeping() ? "wake" : "talk")));
                }
            } else if (aimed instanceof AbstractHorse horse && horse.isTamed() && !horse.isBaby() && !horse.isVehicle() || aimed instanceof AbstractBoat) {
                lines.add(new Line(use, Actions.say("ride")));
            }
        } else if (!CombatRose.inFight() && minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == BlockHitResult.Type.BLOCK) {
            Component sneaking = Actions.sneaking(player, hit.getBlockPos());
            if (player.isSecondaryUseActive() && (sneaking != null || !player.getMainHandItem().isEmpty())) {
                if (sneaking != null) {
                    lines.add(new Line(use, sneaking));
                }
                return lines;
            }
            Component what = Actions.of(player, hit.getBlockPos(), hit);
            if (what != null) {
                lines.add(new Line(use, what));
            }
            if (sneaking != null) {
                lines.add(new Line(key(minecraft.options.keyShift).copy().append(" + ").append(use), sneaking));
            }
        }
        return lines;
    }

    private static Component key(KeyMapping mapping) {
        InputConstants.Key key = mapping.getKey();
        if (key.getType() == InputConstants.Type.MOUSE && key.getValue() <= InputConstants.MOUSE_BUTTON_RIGHT) {
            return Component.translatable(key.getValue() == InputConstants.MOUSE_BUTTON_LEFT ? "action.epos.key.left" : "action.epos.key.right");
        }
        return mapping.getTranslatedKeyMessage();
    }
}
