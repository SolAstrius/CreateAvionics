package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.compat.TickFrame;

/**
 * Shared SCADA surface for kinetic peripherals. Brings the topology / speed /
 * stress pack to both
 * {@link KineticPeripheral} (Create-side, atop {@code SyncedPeripheral}) and
 * {@code SimKineticPeripheral} (Avionics-side, atop {@code SimPeripheral})
 * without duplicating the @LuaFunction declarations. Implementors only supply
 * the wrapped block entity via {@link #scadaBlockEntity()}.
 *
 * <p>The bare-block-entity case (kinetic blocks with no Avionics or Create
 * peripheral, e.g. encased shafts) is covered separately by
 * {@link ink.astrius.create_avionics.compat.simulated.peripherals.generic.KineticSource},
 * a {@code GenericSource} that CC instantiates as a fallback peripheral.</p>
 */
public interface KineticScadaSurface {

    KineticBlockEntity scadaBlockEntity();

    /**
     * Get this block's id. Other peripherals' {@link #getSourceId} or
     * {@link #getSubnetworkAnchorId} return this same id when they refer to
     * this block.
     *
     * @return The block's id.
     */
    @LuaFunction
    default String getSelfId() {
        return KineticReadback.selfId(scadaBlockEntity());
    }

    /**
     * Get the id of the block immediately driving this one, or nil if this
     * block has no source.
     *
     * @return The parent's id, or nil.
     */
    @LuaFunction
    default String getSourceId() {
        return KineticReadback.sourceId(scadaBlockEntity());
    }

    /**
     * Get the id of this block's speed-zone anchor — the gearshift / clutch /
     * speed controller / generator that defines the start of this speed zone.
     * Two blocks share an anchor iff they're in the same speed zone. A
     * generator or split-shaft returns its own {@link #getSelfId}.
     *
     * @return The anchor block's id, or nil.
     */
    @LuaFunction(mainThread = true)
    default String getSubnetworkAnchorId() {
        return KineticReadback.subnetworkAnchorId(scadaBlockEntity());
    }

    /**
     * Get the id of this block's kinetic network. Same value for every block
     * on the same network regardless of how many speed zones lie between
     * them. Nil if this block isn't on a network.
     *
     * @return The network id, or nil.
     */
    @LuaFunction
    default String getNetworkId() {
        return KineticReadback.networkId(scadaBlockEntity());
    }

    /**
     * Get this block's role on the kinetic graph: one of {@code "generator"},
     * {@code "split_shaft"}, {@code "consumer"}, or {@code "passthrough"}.
     *
     * @return The role string.
     */
    @LuaFunction
    default String getKind() {
        return KineticReadback.kindOf(scadaBlockEntity());
    }

    /**
     * Get the local rotational speed at this block.
     * Signed; same value across a speed zone, changes across a split-shaft.
     * This is the network's speed, which takes effect instantly; blocks with
     * inertia of their own (such as a propeller bearing) may lag behind it.
     *
     * @return The local speed in RPM; the sign is the direction of rotation.
     * Bounded by Create's {@code maxRotationSpeed} config (256 by default).
     */
    @LuaFunction
    default double getSpeed() {
        return TickFrame.read(scadaBlockEntity(), "getSpeed", () -> KineticReadback.speed(scadaBlockEntity()));
    }

    /**
     * Check whether this block is connected to a kinetic source.
     *
     * @return True if a source is connected.
     */
    @LuaFunction
    default boolean hasSource() {
        return KineticReadback.hasSource(scadaBlockEntity());
    }

    /**
     * Check whether the block's network is overstressed.
     *
     * @return True if overstressed.
     */
    @LuaFunction
    default boolean isOverstressed() {
        return TickFrame.read(scadaBlockEntity(), "isOverstressed", () -> KineticReadback.isOverstressed(scadaBlockEntity()));
    }

    /**
     * Get the stress impact of this block per RPM. What it draws from its
     * network, and what goggles show, is this times the absolute
     * {@link #getSpeed}, so nothing while it stands still. Zero for sources and pure
     * conduit blocks.
     *
     * @return The stress impact per RPM.
     */
    @LuaFunction
    default double getStressImpact() {
        return TickFrame.read(scadaBlockEntity(), "getStressImpact", () -> KineticReadback.stressImpact(scadaBlockEntity()));
    }

    /**
     * Get this block's contribution to its network's stress capacity, per RPM: it
     * adds this times the absolute {@link #getSpeed}. Non-zero for sources only, also
     * while they stand still. Parallel to {@link #getStressImpact} (per-block draw)
     * and distinct from {@code Create_Stressometer#getStressCapacity}, which
     * reports the network total.
     *
     * @return The per-block stress contribution per RPM.
     */
    @LuaFunction
    default double getStressContribution() {
        return TickFrame.read(scadaBlockEntity(), "getStressContribution", () -> KineticReadback.stressContribution(scadaBlockEntity()));
    }
}
