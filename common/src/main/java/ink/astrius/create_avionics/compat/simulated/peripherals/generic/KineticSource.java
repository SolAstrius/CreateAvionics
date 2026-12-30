package ink.astrius.create_avionics.compat.simulated.peripherals.generic;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dan200.computercraft.api.lua.GenericSource;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.compat.create.peripherals.KineticReadback;

/**
 * Methods shared by kinetic blocks for reading speed, stress, and drivetrain connections. Ids are
 * opaque strings for comparing across peripherals. For whole-network stress totals, use a
 * Stressometer.
 *
 * @cc.module kinetic_provider
 */
public class KineticSource implements GenericSource {
    @Override
    public String id() {
        return "kinetic";
    }

    /**
     * This block's drivetrain id. Matches the {@link #getSourceId} or
     * {@link #getSubnetworkAnchorId} of blocks downstream.
     */
    @LuaFunction
    public final String getSelfId(KineticBlockEntity be) {
        return KineticReadback.selfId(be);
    }

    /**
     * The id of the block directly driving this one, or {@code nil} if nothing drives it.
     */
    @LuaFunction
    public final String getSourceId(KineticBlockEntity be) {
        return KineticReadback.sourceId(be);
    }

    /**
     * The id of the block that starts this speed zone (a generator, speed controller, gearshift, or
     * clutch), or {@code nil} if disconnected. Generators and split-shaft blocks return their own
     * {@link #getSelfId}.
     */
    @LuaFunction(mainThread = true)
    public final String getSubnetworkAnchorId(KineticBlockEntity be) {
        return KineticReadback.subnetworkAnchorId(be);
    }

    /**
     * The id of this block's kinetic network, shared across all speed zones on the network, or
     * {@code nil} if disconnected.
     */
    @LuaFunction
    public final String getNetworkId(KineticBlockEntity be) {
        return KineticReadback.networkId(be);
    }

    /**
     * This block's role in the drivetrain: {@code "generator"}, {@code "split_shaft"},
     * {@code "consumer"}, or {@code "passthrough"}.
     */
    @LuaFunction
    public final String getKind(KineticBlockEntity be) {
        return KineticReadback.kindOf(be);
    }

    /**
     * Rotational speed at this block in RPM, signed by direction and capped by Create's
     * {@code maxRotationSpeed} config (256 by default). Changes take effect right away on the
     * network, though blocks with inertia like propeller bearings may lag behind.
     */
    @LuaFunction
    public final double getSpeed(KineticBlockEntity be) {
        return TickFrame.read(be, "getSpeed", () -> KineticReadback.speed(be));
    }

    /**
     * True if a kinetic source is driving this block.
     */
    @LuaFunction
    public final boolean hasSource(KineticBlockEntity be) {
        return KineticReadback.hasSource(be);
    }

    /**
     * True if this block's kinetic network is overstressed.
     */
    @LuaFunction
    public final boolean isOverstressed(KineticBlockEntity be) {
        return TickFrame.read(be, "isOverstressed", () -> KineticReadback.isOverstressed(be));
    }

    /**
     * Stress this block draws per RPM. Multiply by the absolute {@link #getSpeed} for the total
     * draw shown by goggles. Zero for sources and blocks that only pass rotation on.
     */
    @LuaFunction
    public final double getStressImpact(KineticBlockEntity be) {
        return TickFrame.read(be, "getStressImpact", () -> KineticReadback.stressImpact(be));
    }

    /**
     * Stress capacity this block adds to its network per RPM. Multiply by the absolute
     * {@link #getSpeed} for its total capacity. Non-zero for sources only, even while stopped.
     */
    @LuaFunction
    public final double getStressContribution(KineticBlockEntity be) {
        return TickFrame.read(be, "getStressContribution", () -> KineticReadback.stressContribution(be));
    }
}
