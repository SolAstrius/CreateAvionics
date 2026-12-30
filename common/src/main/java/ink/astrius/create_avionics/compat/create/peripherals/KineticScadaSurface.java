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
     * This block's drivetrain id. Matches the {@link #getSourceId} or
     * {@link #getSubnetworkAnchorId} of blocks downstream.
     */
    @LuaFunction
    default String getSelfId() {
        return KineticReadback.selfId(scadaBlockEntity());
    }

    /**
     * The id of the block directly driving this one, or {@code nil} if nothing drives it.
     */
    @LuaFunction
    default String getSourceId() {
        return KineticReadback.sourceId(scadaBlockEntity());
    }

    /**
     * The id of the block that starts this speed zone (a generator, speed controller, gearshift, or
     * clutch), or {@code nil} if disconnected. Generators and split-shaft blocks return their own
     * {@link #getSelfId}.
     */
    @LuaFunction(mainThread = true)
    default String getSubnetworkAnchorId() {
        return KineticReadback.subnetworkAnchorId(scadaBlockEntity());
    }

    /**
     * The id of this block's kinetic network, shared across all speed zones on the network, or
     * {@code nil} if disconnected.
     */
    @LuaFunction
    default String getNetworkId() {
        return KineticReadback.networkId(scadaBlockEntity());
    }

    /**
     * This block's role in the drivetrain: {@code "generator"}, {@code "split_shaft"},
     * {@code "consumer"}, or {@code "passthrough"}.
     */
    @LuaFunction
    default String getKind() {
        return KineticReadback.kindOf(scadaBlockEntity());
    }

    /**
     * Rotational speed at this block in RPM, signed by direction and capped by Create's
     * {@code maxRotationSpeed} config (256 by default). Changes take effect right away on the
     * network, though blocks with inertia like propeller bearings may lag behind.
     */
    @LuaFunction
    default double getSpeed() {
        return TickFrame.read(scadaBlockEntity(), "getSpeed", () -> KineticReadback.speed(scadaBlockEntity()));
    }

    /**
     * True if a kinetic source is driving this block.
     */
    @LuaFunction
    default boolean hasSource() {
        return KineticReadback.hasSource(scadaBlockEntity());
    }

    /**
     * True if this block's kinetic network is overstressed.
     */
    @LuaFunction
    default boolean isOverstressed() {
        return TickFrame.read(scadaBlockEntity(), "isOverstressed", () -> KineticReadback.isOverstressed(scadaBlockEntity()));
    }

    /**
     * Stress this block draws per RPM. Multiply by the absolute {@link #getSpeed} for the total
     * draw shown by goggles. Zero for sources and blocks that only pass rotation on.
     */
    @LuaFunction
    default double getStressImpact() {
        return TickFrame.read(scadaBlockEntity(), "getStressImpact", () -> KineticReadback.stressImpact(scadaBlockEntity()));
    }

    /**
     * Stress capacity this block adds to its network per RPM. Multiply by the absolute
     * {@link #getSpeed} for its total capacity. Non-zero for sources only, even while stopped.
     */
    @LuaFunction
    default double getStressContribution() {
        return TickFrame.read(scadaBlockEntity(), "getStressContribution", () -> KineticReadback.stressContribution(scadaBlockEntity()));
    }
}
