package ink.astrius.create_avionics.content.radar;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Radar Mk.1 sends a single narrow beam straight out of its face twice a second. It detects the
 * first thing in its path and nothing to either side.
 *
 * @cc.module radar
 */
public class RadarPeripheral implements IPeripheral {

    private final RadarBlockEntity blockEntity;

    public RadarPeripheral(final RadarBlockEntity blockEntity) {
        this.blockEntity = blockEntity;
    }

    @Override
    public String getType() {
        return "radar";
    }

    @Override
    public boolean equals(@Nullable final IPeripheral other) {
        return other instanceof final RadarPeripheral o && o.blockEntity == this.blockEntity;
    }

    /**
     * What the beam hits, or {@code nil} if nothing is in range:
     * <ul>
     *   <li>{@code kind}: {@code "ship"}, {@code "terrain"}, or {@code "obstructed"} if the radar's
     *       own ship blocks its face</li>
     *   <li>{@code distance}: distance in blocks</li>
     *   <li>{@code closingSpeed}: blocks per second, positive when getting closer. Reads 0 until
     *       the beam hits the same target two sweeps in a row.</li>
     *   <li>{@code name}: the ship's name, if it's a ship with its transponder on</li>
     * </ul>
     */
    @LuaFunction
    public final @Nullable Map<String, Object> getContact() {
        final RadarBlockEntity.Contact c = this.blockEntity.contact();
        if (c == null) {
            return null;
        }
        final Map<String, Object> out = new HashMap<>();
        out.put("kind", c.kind().name().toLowerCase(Locale.ROOT));
        out.put("distance", c.distance());
        out.put("closingSpeed", c.closingSpeed());
        c.name().ifPresent(name -> out.put("name", name));
        return out;
    }

    /**
     * The beam's range, in blocks.
     */
    @LuaFunction
    public final double getRange() {
        return RadarBlockEntity.RANGE;
    }
}
