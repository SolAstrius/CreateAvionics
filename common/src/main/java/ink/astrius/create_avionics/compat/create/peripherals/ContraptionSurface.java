package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;

import java.util.Map;

/**
 * Shared contraption surface for peripherals that drive one — gantry shaft,
 * mechanical piston, mechanical bearing, rope pulley, elevator pulley.
 * Brings a read-only inventory/fluid inspection contract and a descriptive
 * table to all of them without duplicating the {@code @LuaFunction}
 * declarations. Implementors only supply the currently assembled entity, or
 * nil when the block isn't running one right now, via
 * {@link #contraptionEntity()}.
 *
 * <p>Deliberately read-only, unlike a normal CC inventory/fluid peripheral:
 * vanilla Create only ever exposes a moving contraption's storage for actual
 * transfer through a docked Portable Storage/Fluid Interface (see
 * {@code PortableStorageInterfaceMovement}) — a stationary interface block,
 * aligned and connected to a matching one riding the contraption. That
 * stationary block is a normal world block with a real item/fluid handler
 * capability, so once docked it's already a plain CC inventory/fluid_storage
 * peripheral on its own; this surface has no business reimplementing
 * {@code pushItems}/{@code pullItems}/{@code pushFluid}/{@code pullFluid} —
 * doing so would let scripts reach into any moving contraption's storage from
 * anywhere, without the alignment or redstone gating vanilla requires.</p>
 *
 * <p>{@link #size}, {@link #list} and {@link #tanks} report empty/zero when
 * unassembled rather than erroring — a script polling in a loop shouldn't
 * need to special-case "not moving right now". Calls that imply a specific
 * slot throw instead, since there's nothing there to inspect.</p>
 */
public interface ContraptionSurface {

    AbstractContraptionEntity contraptionEntity();

    /**
     * A snapshot of the assembled contraption, or {@code nil} and a reason if unassembled.
     * Positions and the bounding box are local offsets from the contraption's anchor:
     * <ul>
     *   <li>{@code stalled}: {@code true} if stuck on an obstacle</li>
     *   <li>{@code velocity}: world-space velocity, in blocks per tick</li>
     *   <li>{@code hasBlockBreakers}: {@code true} if it carries tools like drills or saws that
     *       break blocks in its path</li>
     *   <li>{@code actors}: active tools (drills, saws, harvesters, deployers, arms, mixers), each
     *       with {@code disabled} and {@code stalled}</li>
     *   <li>{@code disabledActorTypes}: tool types turned off via Contraption Controls</li>
     *   <li>{@code seats} and {@code riders}: seated and unseated passengers, each with
     *       {@code isPlayer} and entity type (never names or UUIDs)</li>
     *   <li>{@code interactors}: blocks that can be right-clicked while riding</li>
     *   <li>block list (local offset and block ID), block count, seat count, local bounding box,
     *       and mounted storage counts</li>
     * </ul>
     */
    @LuaFunction(mainThread = true)
    default Object[] getContraption() {
        return ContraptionReadback.describe(contraptionEntity());
    }

    /**
     * Total slots across all chests, barrels, and other storage mounted on the cabin, or 0 when
     * unassembled.
     */
    @LuaFunction(mainThread = true)
    default int size() {
        return ContraptionReadback.size(contraptionEntity());
    }

    /**
     * Every non-empty slot in the cabin's combined storage, keyed by slot number. Empty when
     * unassembled.
     */
    @LuaFunction(mainThread = true)
    default Map<Integer, Map<String, ?>> list() {
        return ContraptionReadback.list(contraptionEntity());
    }

    /**
     * Details of the item in {@code slot} of the cabin's combined storage, or {@code nil} if the
     * slot is empty.
     *
     * @param slot
     */
    @LuaFunction(mainThread = true)
    default Map<String, ?> getItemDetail(final int slot) throws LuaException {
        return ContraptionReadback.getItemDetail(contraptionEntity(), slot);
    }

    /**
     * How many items {@code slot} in the cabin's combined storage can hold.
     *
     * @param slot
     */
    @LuaFunction(mainThread = true)
    default long getItemLimit(final int slot) throws LuaException {
        return ContraptionReadback.getItemLimit(contraptionEntity(), slot);
    }

    /**
     * Every fluid tank mounted on the cabin, keyed by tank number. Empty when unassembled.
     */
    @LuaFunction(mainThread = true)
    default Map<Integer, Map<String, ?>> tanks() {
        return ContraptionReadback.tanks(contraptionEntity());
    }
}
