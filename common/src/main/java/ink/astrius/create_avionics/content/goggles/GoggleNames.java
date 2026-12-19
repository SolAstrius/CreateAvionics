package ink.astrius.create_avionics.content.goggles;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import ink.astrius.create_avionics.CreateAvionics;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * The names goggles show for the hovered block, asked of the server: the client asks about the
 * block it looks at, at most every {@link #ASK_EVERY_MS} while it keeps looking, and keeps the
 * answer for a moment. The loader sends {@link Query} and hands {@link Names} back here.
 */
public final class GoggleNames {

    private static final long ASK_EVERY_MS = 500;
    private static final long KEEP_MS = 2000;

    /** Sends a query to the server; set by the loader (common can't call the network). */
    public static Consumer<Query> sender = q -> {
    };

    private record Answer(List<Component> lines, long at) {
    }

    private static final Map<BlockPos, Answer> ANSWERS = new ConcurrentHashMap<>();
    private static volatile BlockPos asked;
    private static volatile long askedAt;

    private GoggleNames() {
    }

    /** What to show for a hovered position (client side): the last answer, asking again when due. */
    public static List<Component> lines(final BlockPos pos) {
        final long now = System.currentTimeMillis();
        final Answer answer = ANSWERS.get(pos);
        if ((answer == null || now - answer.at() > ASK_EVERY_MS) && (!pos.equals(asked) || now - askedAt > ASK_EVERY_MS)) {
            asked = pos.immutable();
            askedAt = now;
            sender.accept(new Query(asked));
        }
        return answer == null || now - answer.at() > KEEP_MS ? List.of() : answer.lines();
    }

    /** The server's answer (client side). */
    public static void receive(final Names names) {
        if (ANSWERS.size() > 256) {
            ANSWERS.clear();
        }
        ANSWERS.put(names.pos(), new Answer(List.copyOf(names.lines()), System.currentTimeMillis()));
    }

    /** Client to server: which names has the block at this position? */
    public record Query(BlockPos pos) implements CustomPacketPayload {
        public static final Type<Query> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateAvionics.MOD_ID, "goggle_query"));
        public static final StreamCodec<ByteBuf, Query> STREAM_CODEC = BlockPos.STREAM_CODEC.map(Query::new, Query::pos);

        @Override
        public Type<Query> type() {
            return TYPE;
        }
    }

    /** Server to client: the goggle lines for the block, styled, possibly none. */
    public record Names(BlockPos pos, List<Component> lines) implements CustomPacketPayload {
        public static final Type<Names> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateAvionics.MOD_ID, "goggle_names"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Names> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Names::pos,
                ComponentSerialization.TRUSTED_STREAM_CODEC.apply(ByteBufCodecs.list(48)), Names::lines,
                Names::new);

        @Override
        public Type<Names> type() {
            return TYPE;
        }
    }
}
