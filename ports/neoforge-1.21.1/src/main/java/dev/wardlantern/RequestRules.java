package dev.wardlantern;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-side policy. Stored per running server, never in item or world data. */
final class RequestRules {
    static boolean editable(boolean current, boolean dedicated, boolean published, boolean owner) {
        return current && !dedicated && !published && owner;
    }

    /** Creative authority comes only from the actual current server player, not item data. */
    static boolean mayUseInfinite(boolean currentPlayer, boolean eligiblePlayer, boolean creativeMode) {
        return currentPlayer && eligiblePlayer && creativeMode;
    }

    static boolean useBlock(boolean activePlayer, boolean sameWorld, boolean inReach, boolean allowed) {
        return activePlayer && sameWorld && inReach && allowed;
    }

    // The value is a selected slot for a toggle, or a proposed boolean for
    // an owner setting. It never tells the server which item to use.
    record Action(long session, long sequence, int value) {
        private static final Action INVALID = new Action(0,0,-1);
        static StreamCodec<ByteBuf, Action> codec(int max) {
            return StreamCodec.of((buf, a) -> buf.writeLong(a.session).writeLong(a.sequence).writeByte(a.value), buf -> {
                if (buf.readableBytes() != 17) {
                    buf.skipBytes(buf.readableBytes());
                    return INVALID;
                }
                var action = new Action(buf.readLong(), buf.readLong(), buf.readUnsignedByte());
                return action.value <= max ? action : INVALID;
            });
        }
    }

    static boolean empty(ByteBuf buffer) {
        if (!buffer.isReadable()) return true;
        buffer.skipBytes(buffer.readableBytes());
        return false;
    }

    // One ordered stream of mutations per play connection, shared by all
    // three commands. Consume even an unsuccessful attempt before gameplay.
    static final class Session {
        final long id;
        private long last;
        Session(long id) { this.id = id; }
        boolean accept(Action a, int expected) {
            if (a.session != id || a.sequence <= last || a.value < 0) return false;
            last = a.sequence;
            return a.value == expected;
        }
    }

    static final class Limit {
        private final Map<UUID, Integer> last = new HashMap<>();
        private final int ticks;
        Limit(int ticks) { this.ticks = ticks; }
        boolean allow(UUID user, int now) {
            Integer prior = last.get(user);
            if (prior != null && now - prior < ticks) return false;
            last.put(user, now);
            return true;
        }
        void expire(int now) { last.values().removeIf(t -> now - t >= ticks); }
        void clear() { last.clear(); }
    }
}
