package net.picklejar.epos.compat.sodium;

import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPointForge;
import net.caffeinemc.mods.sodium.api.config.option.OptionFlag;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.BooleanOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionGroupBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.picklejar.epos.Epos;
import net.picklejar.epos.client.ClientSettings;
import net.picklejar.epos.client.EposSettingsScreen;
import net.picklejar.epos.client.LeavesLook;
import net.picklejar.epos.client.LookToggle;
import net.picklejar.epos.client.LushLook;

@ConfigEntryPointForge(Epos.MODID)
public final class SodiumPage implements ConfigEntryPoint {
    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        try {
            register(builder);
        } catch (LinkageError | RuntimeException error) {
            Epos.LOGGER.warn("This Sodium version doesn't take our settings page, the mod's own screen still has them", error);
        }
    }

    private static void register(ConfigBuilder builder) {
        ClientSettings.load();
        OptionGroupBuilder looks = builder.createOptionGroup().addOption(builder.createEnumOption(id("leaves"), LeavesLook.class)
                .setName(Component.translatable("settings.epos.leaves"))
                .setTooltip(Component.translatable("settings.epos.leaves.hint"))
                .setElementNameProvider(look -> Component.literal(look.label()))
                .setImpact(OptionImpact.HIGH)
                .setDefaultValue(LeavesLook.STANDARD)
                .setStorageHandler(SodiumPage::store)
                .setBinding(look -> ClientSettings.leaves = look, () -> ClientSettings.leaves));
        for (LookToggle toggle : LookToggle.values()) {
            looks.addOption(option(builder, toggle));
        }
        builder.registerOwnModOptions()
                .addPage(builder.createOptionPage().setName(Component.translatable("settings.epos.section.look")).addOptionGroup(looks))
                .addPage(builder.createExternalPage().setName(Component.translatable("settings.epos.all"))
                        .setScreenConsumer(parent -> Minecraft.getInstance().setScreen(new EposSettingsScreen(parent))));
    }

    private static BooleanOptionBuilder option(ConfigBuilder builder, LookToggle toggle) {
        BooleanOptionBuilder option = builder.createBooleanOption(id(toggle.id()))
                .setName(Component.translatable(toggle.key()))
                .setTooltip(Component.translatable(toggle.key() + ".hint"))
                .setImpact(toggle == LookToggle.LUSH_GRASS ? OptionImpact.MEDIUM : OptionImpact.LOW)
                .setDefaultValue(toggle.byDefault)
                .setStorageHandler(SodiumPage::store)
                .setBinding(toggle::set, toggle::on);
        return toggle.rebuildsChunks ? option.setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD) : option;
    }

    private static void store() {
        ClientSettings.save();
        LushLook.refresh();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Epos.MODID, path);
    }
}
