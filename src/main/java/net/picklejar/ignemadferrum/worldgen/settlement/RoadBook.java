package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

public final class RoadBook extends SavedData {
    private static final int START = Integer.BYTES * 3;
    private static final Map<RandomState, RoadBook> BOOKS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Codec<RoadBook> CODEC = Codec.unboundedMap(Codec.STRING, Entry.CODEC).xmap(RoadBook::new, book -> Map.copyOf(book.entries));
    private static final SavedDataType<RoadBook> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "roads"), RoadBook::new, CODEC);

    private final Map<String, Entry> entries;

    record Entry(ByteBuffer points, ByteBuffer bridged, Optional<BlockPos> to, boolean main) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BYTE_BUFFER.fieldOf("points").forGetter(entry -> entry.points().duplicate()),
                Codec.BYTE_BUFFER.fieldOf("bridged").forGetter(entry -> entry.bridged().duplicate()),
                BlockPos.CODEC.optionalFieldOf("to").forGetter(Entry::to),
                Codec.BOOL.optionalFieldOf("main", false).forGetter(Entry::main)
        ).apply(instance, Entry::new));

        boolean empty() {
            return points.remaining() < START;
        }

        Trail trail(RoadStyle style) {
            ByteBuffer from = points.duplicate();
            int x = from.getInt();
            int y = from.getInt();
            int z = from.getInt();
            List<Router.Point> line = new ArrayList<>(from.remaining() / 3 + 1);
            line.add(new Router.Point(x, y, z));
            while (from.remaining() >= 3) {
                x += from.get();
                y += from.get();
                z += from.get();
                line.add(new Router.Point(x, y, z));
            }
            return Trail.laid(line, BitSet.valueOf(bridged.duplicate()), style);
        }
    }

    private RoadBook() {
        this(Map.of());
    }

    private RoadBook(Map<String, Entry> entries) {
        this.entries = new ConcurrentHashMap<>(entries);
    }

    public static void onLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && IgnemAdFerrum.isTerrumbra(level.dimension())) {
            BOOKS.put(level.getChunkSource().randomState(), level.getDataStorage().computeIfAbsent(TYPE));
        }
    }

    static RoadBook of(RandomState state) {
        return BOOKS.computeIfAbsent(state, any -> new RoadBook());
    }

    Optional<Entry> read(String name) {
        return Optional.ofNullable(entries.get(name));
    }

    void write(String name, Optional<Settlements.Road> road) {
        ByteBuffer points = ByteBuffer.allocate(0);
        ByteBuffer bridged = ByteBuffer.allocate(0);
        if (road.isPresent()) {
            List<Router.Point> line = road.get().trail().points();
            points = ByteBuffer.allocate(START + (line.size() - 1) * 3);
            Router.Point last = line.getFirst();
            points.putInt(last.x()).putInt(last.y()).putInt(last.z());
            for (Router.Point point : line.subList(1, line.size())) {
                int dx = point.x() - last.x();
                int dy = point.y() - last.y();
                int dz = point.z() - last.z();
                if (dx != (byte) dx || dy != (byte) dy || dz != (byte) dz) {
                    return;
                }
                points.put((byte) dx).put((byte) dy).put((byte) dz);
                last = point;
            }
            points.flip();
            bridged = ByteBuffer.wrap(road.get().trail().bridged().toByteArray());
        }
        entries.put(name, new Entry(points, bridged, road.flatMap(Settlements.Road::to).map(Settlements.Site::centre),
                road.filter(Settlements.Road::main).isPresent()));
        setDirty();
    }
}
