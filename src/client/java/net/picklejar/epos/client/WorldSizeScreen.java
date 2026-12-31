package net.picklejar.epos.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.neoforged.neoforge.client.event.RegisterPresetEditorsEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.common.map.MapDescriptor;
import net.picklejar.epos.map.MapDescriptorLoader;
import net.picklejar.epos.worldgen.MapDrivenBiomeSource;
import net.picklejar.epos.worldgen.MappedLand;

public final class WorldSizeScreen extends Screen {
    private static final ResourceKey<WorldPreset> PRESET =
            ResourceKey.create(Registries.WORLD_PRESET, Identifier.fromNamespaceAndPath(Epos.MODID, "terrumbra"));
    private static final int BUTTON_WIDTH = 210;
    private static final int TEXT_WIDTH = 310;
    private static final int PNG_SIZE_AT = 16;

    private final CreateWorldScreen parent;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
    private final List<Size> sizes;
    private final Measure measure;
    private Size chosen;
    private boolean roads;

    private record Size(int times, Component name, WorldDimensions world) {
    }

    private record Measure(double width, double height, double metresPerBlock) {
    }

    public WorldSizeScreen(CreateWorldScreen parent, WorldCreationContext settings) {
        super(source(settings.selectedDimensions()).filter(source -> !source.map().equals(MapDrivenBiomeSource.TERRAL)).isPresent()
                ? parent.getUiState().getWorldType().describePreset() : Component.translatable("createWorld.epos.title"));
        this.parent = parent;
        Identifier map = source(settings.selectedDimensions()).map(MapDrivenBiomeSource::map).orElse(MapDrivenBiomeSource.TERRAL);
        sizes = settings.worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).listElements()
                .filter(preset -> source(preset.value().createWorldDimensions()).filter(source -> source.map().equals(map)).isPresent())
                .map(preset -> new Size(times(preset.value().createWorldDimensions()),
                        name(preset.key().identifier()), preset.value().createWorldDimensions()))
                .sorted(Comparator.comparingInt(Size::times)).toList();
        int now = times(settings.selectedDimensions());
        chosen = sizes.stream().filter(size -> size.times() == now).findFirst().orElse(sizes.getFirst());
        measure = measure(map);
        roads = ((NewWorld) parent).epos$choice().isRoads();
    }

    public static void register(RegisterPresetEditorsEvent event) {
        event.register(PRESET, WorldSizeScreen::new);
    }

    private static Component name(Identifier preset) {
        return Component.translatableWithFallback(preset.toLanguageKey("world_size"),
                Component.translatable(preset.toLanguageKey("generator")).getString());
    }

    private static int times(WorldDimensions world) {
        return source(world).map(MapDrivenBiomeSource::mapSize).orElse(0);
    }

    private static Optional<MapDrivenBiomeSource> source(WorldDimensions world) {
        return MappedLand.in(world.dimensions().entrySet()).map(MappedLand::source);
    }

    private static Measure measure(Identifier id) {
        var resources = Minecraft.getInstance().getResourceManager();
        try {
            MapDescriptor map = MapDescriptorLoader.load(resources, id);
            Identifier picture = Identifier.parse(map.map());
            var found = resources.getResource(picture);
            try (DataInputStream input = new DataInputStream(found.isPresent() ? found.get().open()
                    : WorldSizeScreen.class.getResourceAsStream("/data/" + picture.getNamespace() + "/" + picture.getPath()))) {
                input.readNBytes(PNG_SIZE_AT);
                return new Measure(input.readInt() * map.blocksPerPixel() / 1000.0,
                        input.readInt() * map.blocksPerPixel() / 1000.0, map.metresPerBlock());
            }
        } catch (IOException | RuntimeException exception) {
            Epos.LOGGER.warn("Couldnt measure the map: " + exception);
            return null;
        }
    }

    private Component extent() {
        return measure == null ? Component.empty() : Component.translatable("createWorld.epos.extent",
                Math.round(measure.width() * chosen.times()), Math.round(measure.height() * chosen.times()));
    }

    private Component projection() {
        return measure == null || measure.metresPerBlock() == 0 ? Component.empty() : Component.translatable("createWorld.epos.projection",
                Math.max(1, Math.round(measure.metresPerBlock() / chosen.times())));
    }

    @Override
    protected void init() {
        layout.addTitleHeader(getTitle(), font);
        LinearLayout content = layout.addToContents(LinearLayout.vertical().spacing(8));
        content.defaultCellSetting().alignHorizontallyCenter();
        StringWidget extent = new StringWidget(TEXT_WIDTH, font.lineHeight, extent(), font);
        StringWidget projection = new StringWidget(TEXT_WIDTH, font.lineHeight, projection(), font);
        content.addChild(CycleButton.builder(Size::name, chosen).withValues(sizes)
                .create(0, 0, BUTTON_WIDTH, Button.DEFAULT_HEIGHT, Component.translatable("createWorld.epos.size"), (button, size) -> {
                    chosen = size;
                    extent.setMessage(extent());
                    projection.setMessage(projection());
                }));
        content.addChild(extent);
        content.addChild(projection);
        content.addChild(CycleButton.onOffBuilder(roads)
                .withTooltip(laid -> Tooltip.create(Component.translatable("createWorld.epos.roads.info")))
                .create(0, 0, BUTTON_WIDTH, Button.DEFAULT_HEIGHT, Component.translatable("createWorld.epos.roads"), (button, laid) -> roads = laid));
        LinearLayout footer = layout.addToFooter(LinearLayout.horizontal().spacing(8));
        footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> {
            ((NewWorld) parent).epos$choice().setRoads(roads);
            parent.getUiState().updateDimensions((registries, world) -> chosen.world());
            onClose();
        }).build());
        footer.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).build());
        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
