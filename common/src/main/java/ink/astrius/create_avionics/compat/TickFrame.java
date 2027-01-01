package ink.astrius.create_avionics.compat;

import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What instruments read, as of the start of the tick. Computers run beside the server, which updates
 * its blocks somewhere in the middle of a tick, so a script that reads once a tick would find a value
 * sometimes before its update and sometimes after: the same twice, then two ticks' worth of change.
 *
 * <p>The server thread takes every value here at once with {@link #turn}, before ComputerCraft wakes
 * any computer, and reads give that until the next tick. Only what scripts have read lately is taken;
 * the first read of a value is live. For measurements only: a setting has to read back at once.</p>
 */
public final class TickFrame {

    /** Ticks a value is still taken after the last read of it. */
    private static final long KEPT = 100;

    private static final Map<Key, Reading> READINGS = new ConcurrentHashMap<>();

    private static volatile long frame;

    private TickFrame() {
    }

    /** How a value is read from its block. */
    @FunctionalInterface
    public interface Live<T, E extends Exception> {
        T get() throws E;
    }

    /** One value of one block; the block by identity. */
    private record Key(Object owner, String name) {
        @Override
        public boolean equals(final Object o) {
            return o instanceof final Key k && k.owner == this.owner && k.name.equals(this.name);
        }

        @Override
        public int hashCode() {
            return 31 * System.identityHashCode(this.owner) + this.name.hashCode();
        }
    }

    private static final class Reading {
        private final Live<?, ?> live;
        private volatile Object value;
        private volatile long readAt;

        private Reading(final Live<?, ?> live, final Object value, final long readAt) {
            this.live = live;
            this.value = value;
            this.readAt = readAt;
        }
    }

    /**
     * A value as of the start of this tick. Any thread.
     *
     * @param owner The block it is of.
     * @param name  Which of its values; {@code live} must mean the same for the same owner and name.
     */
    @SuppressWarnings("unchecked")
    public static <T, E extends Exception> T read(final Object owner, final String name, final Live<T, E> live) throws E {
        final Key key = new Key(owner, name);
        final Reading known = READINGS.get(key);
        final long now = frame;
        if (known != null) {
            known.readAt = now;
            return (T) known.value;
        }
        final T value = first(live);
        final Reading first = READINGS.putIfAbsent(key, new Reading(live, value, now));
        if (first != null) {
            return (T) first.value;
        }
        if (frame != now) {
            READINGS.remove(key); // the frame turned meanwhile, perhaps without it
        }
        return value;
    }

    /**
     * A value as of the start of this tick if it is being taken, else null. For values that only the
     * server thread may read: when this has none, {@link #read} it there. Any thread.
     */
    public static @Nullable Object kept(final Object owner, final String name) {
        final Reading known = READINGS.get(new Key(owner, name));
        if (known == null) {
            return null;
        }
        known.readAt = frame;
        return known.value;
    }

    /** The first read runs beside the server, which may be changing the very list it goes through. */
    private static <T, E extends Exception> T first(final Live<T, E> live) throws E {
        for (int i = 0; i < 2; i++) {
            try {
                return live.get();
            } catch (final RuntimeException e) {
                Thread.onSpinWait();
            }
        }
        return live.get();
    }

    /** Take every value anew. Server thread, at the start of the tick, before computers wake. */
    public static void turn() {
        final long now = frame + 1;
        frame = now;
        READINGS.forEach((key, reading) -> {
            if (now - reading.readAt > KEPT) {
                READINGS.remove(key, reading);
                return;
            }
            try {
                reading.value = reading.live.get();
            } catch (final Exception e) {
                READINGS.remove(key, reading); // the next read meets it itself
            }
        });
    }

    /** Forget everything, as the server stops. */
    public static void clear() {
        READINGS.clear();
    }

    static int size() {
        return READINGS.size();
    }
}
