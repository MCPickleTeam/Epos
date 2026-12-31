package net.picklejar.ignemadferrum.map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.network.MapMarksS2C;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public final class MapMarks {
    public static final int TEXT = 80;
    public static final int SHAPES = 3;
    public static final int COLOURS = 8;
    private static final int MOST = 256;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<Sheet>> SHEET = ATTACHMENT_TYPES.register("map_marks",
            () -> AttachmentType.builder(Sheet::new).serialize(Sheet.CODEC).copyOnDeath().build());

    private MapMarks() {
    }

    public record Mark(int x, int z, int shape, int colour, String text, boolean hidden) {
        private static final Codec<Mark> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("x").forGetter(Mark::x),
                Codec.INT.fieldOf("z").forGetter(Mark::z),
                Codec.INT.optionalFieldOf("shape", 0).forGetter(Mark::shape),
                Codec.INT.optionalFieldOf("colour", 0).forGetter(Mark::colour),
                Codec.STRING.optionalFieldOf("text", "").forGetter(Mark::text),
                Codec.BOOL.optionalFieldOf("hidden", false).forGetter(Mark::hidden)
        ).apply(instance, Mark::new));

        public Mark {
            shape = Mth.clamp(shape, 0, SHAPES - 1);
            colour = Mth.clamp(colour, 0, COLOURS - 1);
            text = plain(text);
        }

        public Mark at(int newX, int newZ) {
            return new Mark(newX, newZ, shape, colour, text, hidden);
        }

        public Mark looking(int newShape, int newColour) {
            return new Mark(x, z, newShape, newColour, text, hidden);
        }

        public Mark saying(String newText) {
            return new Mark(x, z, shape, colour, newText, hidden);
        }

        public Mark hiding(boolean newHidden) {
            return new Mark(x, z, shape, colour, text, newHidden);
        }
    }

    public record Note(int x, int z, String text, Optional<Identifier> sign) {
        private static final Codec<Note> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("x").forGetter(Note::x),
                Codec.INT.fieldOf("z").forGetter(Note::z),
                Codec.STRING.optionalFieldOf("text", "").forGetter(Note::text),
                Identifier.CODEC.optionalFieldOf("sign").forGetter(Note::sign)
        ).apply(instance, Note::new));

        public Note {
            text = plain(text);
        }

        private boolean blank() {
            return text.isEmpty() && sign.isEmpty();
        }
    }

    public enum Change {
        PLACE, ALTER, REMOVE
    }

    private static final class Sheet {
        private static final MapCodec<Sheet> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Mark.CODEC.listOf().optionalFieldOf("marks", List.of()).forGetter(sheet -> List.copyOf(sheet.marks)),
                Note.CODEC.listOf().optionalFieldOf("notes", List.of()).forGetter(sheet -> List.copyOf(sheet.notes))
        ).apply(instance, (marks, notes) -> {
            Sheet sheet = new Sheet();
            sheet.marks.addAll(marks);
            sheet.notes.addAll(notes);
            return sheet;
        }));

        private final List<Mark> marks = new ArrayList<>();
        private final List<Note> notes = new ArrayList<>();
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                show(player, player.getData(SHEET.get()));
            }
        });
    }

    public static void mark(ServerPlayer player, Change change, Mark asked) {
        Sheet sheet = player.getData(SHEET.get());
        BlockPos here = player.blockPosition();
        Mark mark = change == Change.PLACE ? asked.at(here.getX(), here.getZ()) : asked;
        if (change == Change.PLACE && !IgnemAdFerrum.isTerrumbra(player.level().dimension())) {
            return;
        }
        boolean there = sheet.marks.removeIf(old -> old.x() == mark.x() && old.z() == mark.z());
        if (change == Change.PLACE && !there && sheet.marks.size() >= MOST) {
            player.sendSystemMessage(Component.translatable("map.epos.mark.full", MOST), true);
            return;
        }
        if (change == Change.PLACE || change == Change.ALTER && there) {
            sheet.marks.add(mark);
        }
        keep(player, sheet);
    }

    public static void note(ServerPlayer player, Note note) {
        Sheet sheet = player.getData(SHEET.get());
        boolean there = sheet.notes.removeIf(old -> old.x() == note.x() && old.z() == note.z());
        if (!note.blank() && (there || sheet.notes.size() < MOST)) {
            sheet.notes.add(note);
        }
        keep(player, sheet);
    }

    private static void keep(ServerPlayer player, Sheet sheet) {
        player.setData(SHEET.get(), sheet);
        show(player, sheet);
    }

    private static void show(ServerPlayer player, Sheet sheet) {
        PacketDistributor.sendToPlayer(player, new MapMarksS2C(List.copyOf(sheet.marks), List.copyOf(sheet.notes)));
    }

    private static String plain(String text) {
        return StringUtil.filterText(text.length() > TEXT ? text.substring(0, TEXT) : text).trim();
    }
}
