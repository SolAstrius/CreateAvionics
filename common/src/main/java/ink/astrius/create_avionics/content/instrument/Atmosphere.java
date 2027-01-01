package ink.astrius.create_avionics.content.instrument;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.physics.config.dimension_physics.BezierResourceFunction;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysics;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.Optional;

/**
 * What the instruments measure. Every reading is taken at the block's world position, projected out
 * of any Sable sub-level, so an instrument on an airship reads the air the airship is flying through.
 * <p>
 * Instruments never talk to a climate mod directly: temperature, humidity, precipitation and the
 * weather's effect on pressure come from the registered {@link AtmosphereSources}, in priority
 * order, and fall back to an estimate from vanilla data. Pressure itself always follows Sable's
 * dimension physics (the same value airship buoyancy uses); a source only shifts it for weather.
 */
public final class Atmosphere {

    /** Sea-level pressure that Sable's pressure fraction of 1.0 corresponds to. */
    public static final double SEA_LEVEL_HPA = 1013.25;
    /** Pressure drop under rain and thunder, on top of Sable's altitude curve. */
    private static final double RAIN_HPA = -8;
    private static final double THUNDER_HPA = -22;
    /** How far Sable's pressure may stray from its own curve before it counts as shaped by another mod. */
    private static final double SHAPED_TOLERANCE = 1.0e-6;
    /** How far up the rain gauge looks for a roof at least, in blocks. */
    private static final double SKY_RAY_MIN = 384;

    private Atmosphere() {
    }

    public record Reading(double value, String source) {
    }

    public enum Precipitation {
        NONE, RAIN, SNOW
    }

    /** The block's position in the world, outside any Sable sub-level. */
    public static BlockPos worldPos(final Level level, final BlockPos pos) {
        final Vector3d world = Sable.HELPER.projectOutOfSubLevel(level, JOMLConversion.atCenterOf(pos));
        return BlockPos.containing(world.x, world.y, world.z);
    }

    /** Air temperature in degrees Celsius. */
    public static Reading temperature(final Level level, final BlockPos world) {
        final Optional<Reading> sourced = AtmosphereSources.first(s -> s.temperature(level, world));
        if (sourced.isPresent()) {
            return sourced.get();
        }
        // Vanilla biome temperature, cooled above y = 80 the way vanilla does (minus its noise).
        // Roughly 0 at the snow line (0.15), 13 in plains (0.8), 37 in deserts (2.0), plus a few
        // degrees of day/night swing.
        final float biome = level.getBiome(world).value().getBaseTemperature()
                - Math.max(0, world.getY() - 80) * 0.05f / 40f;
        final double day = Math.cos(2 * Math.PI * ((level.getDayTime() % 24000) - 8000) / 24000.0);
        final double sky = level.canSeeSky(world) ? 1 : 0.3;
        return new Reading(20 * biome - 3 + 3 * day * sky, "vanilla");
    }

    /** Relative humidity, 0..1. */
    public static Reading humidity(final Level level, final BlockPos world) {
        final Optional<Reading> sourced = AtmosphereSources.first(s -> s.humidity(level, world));
        if (sourced.isPresent()) {
            return new Reading(Mth.clamp(sourced.get().value(), 0, 1), sourced.get().source());
        }
        final Holder<Biome> biome = level.getBiome(world);
        double rh = Mth.clamp(InstrumentSources.downfall.applyAsDouble(biome.value()), 0, 1) * 0.8 + 0.1;
        if (level.isRainingAt(world.above()) || level.isRainingAt(world)) {
            rh = Math.max(rh, 0.95);
        }
        return new Reading(rh, "vanilla");
    }

    /**
     * Static pressure in hectopascals: the pressure Sable's physics uses at this point, shifted by
     * the weather unless something else already shifts it.
     * <p>
     * Other mods change Sable's pressure itself (FlyHigher lowers it in rain and thunder, a climate
     * simulation can replace it outright), and lift, propellers and floating blocks all feel that
     * value. When Sable's answer differs from its own altitude curve, the barometer shows it as is,
     * so it reads what the ship actually flies in and never counts the weather twice. Otherwise it
     * adds a source's offset when one answers (the reading then names that source), or a drop that
     * follows the dimension's rain and thunder, under a roof or in a dry biome too.
     */
    public static Reading pressure(final Level level, final BlockPos world) {
        final Vector3d centre = JOMLConversion.atCenterOf(world);
        final double fraction = DimensionPhysicsData.getAirPressure(level, centre);
        final double hpa = fraction * SEA_LEVEL_HPA;
        final double ownCurve = sablesOwnCurve(level, centre.y);
        if (Math.abs(fraction - ownCurve) > SHAPED_TOLERANCE * Math.max(1, Math.abs(ownCurve))) {
            return new Reading(hpa, "sable");
        }
        final Optional<Reading> offset = AtmosphereSources.first(s -> s.pressureOffset(level, world));
        if (offset.isPresent()) {
            return new Reading(hpa + offset.get().value(), offset.get().source());
        }
        // Pressure is a property of the air mass, not of what lands on the block: a barometer
        // indoors or in a desert still feels the storm. The rain and thunder levels ramp in and
        // out with the weather, so the needle moves smoothly instead of jumping.
        final double rain = level.getRainLevel(1.0f);
        final double thunder = level.getThunderLevel(1.0f);
        return new Reading(hpa + rain * RAIN_HPA + thunder * (THUNDER_HPA - RAIN_HPA), "sable");
    }

    /**
     * Sable's pressure from its dimension data alone, the way {@link DimensionPhysicsData#getAirPressure}
     * computes it before any other mod has a say: base pressure times the altitude curve.
     */
    private static double sablesOwnCurve(final Level level, final double y) {
        final DimensionPhysics physics = DimensionPhysicsData.of(level);
        final DimensionPhysics fallback = DimensionPhysicsData.getDefault(level);
        final double base = physics.basePressure().orElseGet(fallback.basePressure()::orElseThrow);
        final BezierResourceFunction curve = physics.pressureFunction().orElseGet(fallback.pressureFunction()::orElseThrow);
        return base * curve.evaluateFunction(y);
    }

    /**
     * The velocity of the air at a point of the world, in metres per second; zero without a mod that
     * has wind. Server thread only.
     */
    public static Vec3 wind(final Level level, final Vec3 world) {
        return AtmosphereSources.wind(level, world).orElse(Vec3.ZERO);
    }

    /**
     * Whether rain falling straight down would reach the block. A ray goes straight up from it in
     * world space, and anything solid or liquid on the way is a roof: the block's own ship at any
     * attitude (its cabin, its envelope, the deck above when it flies upside down), another ship
     * overhead, or terrain.
     * <p>
     * The ray is cast in world coordinates on purpose. Sable's clip projects a start or end that
     * lies in a plot out to the world, but it decides that by the X/Z column alone, so an end
     * point cast along a tilted ship's local "up" could land in a neighbouring plot (another
     * ship's) or in none, and the ray would go somewhere meaningless. From the world, Sable tests
     * every ship whose bounds the ray crosses, its own included.
     *
     * @param local the block's own position: plot coordinates on a ship, world coordinates
     *              otherwise
     */
    public static boolean underOpenSky(final Level level, final BlockPos local) {
        final Vec3 centre = Vec3.atCenterOf(local);
        final SubLevel ship = Sable.HELPER.getContaining(level, centre);
        double size = 1;
        Vec3 world = centre;
        if (ship != null) {
            final Vector3d w = ship.logicalPose().transformPosition(JOMLConversion.toJOML(centre), new Vector3d());
            world = new Vec3(w.x, w.y, w.z);
            final Vector3dc scale = ship.logicalPose().scale();
            size = Math.max(1, Math.max(scale.x(), Math.max(scale.y(), scale.z())));
        }
        // 0.9 block clears the block itself at any tilt (its corner is sqrt(3)/2 from the
        // centre); a roof touching it is still found, since the ray checks the cell it starts in.
        final Vec3 start = world.add(0, 0.9 * size, 0);
        // To the build limit, and always a good way up: a ship can fly above the limit and
        // still have another ship over it.
        final double top = Math.max(level.getMaxBuildHeight() + 1, start.y + SKY_RAY_MIN);
        final HitResult hit = level.clip(new ClipContext(start, new Vec3(start.x, top, start.z),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS;
    }

    /** What is falling on the block: nothing under a roof; otherwise a source's answer, or vanilla's. */
    public static Precipitation precipitation(final Level level, final BlockPos local, final BlockPos world) {
        if (!underOpenSky(level, local)) {
            return Precipitation.NONE;
        }
        return AtmosphereSources.precipitation(level, world).orElseGet(() -> vanillaPrecipitation(level, world));
    }

    /**
     * What vanilla weather drops on the block: rain or snow by the biome, nothing under a roof or in
     * clear weather. For sources that only grade vanilla's rain or snow.
     */
    public static Precipitation vanillaPrecipitation(final Level level, final BlockPos world) {
        final BlockPos sky = world.above();
        if (!level.isRaining() || !level.canSeeSky(sky)) {
            return Precipitation.NONE;
        }
        return switch (level.getBiome(sky).value().getPrecipitationAt(sky)) {
            case RAIN -> Precipitation.RAIN;
            case SNOW -> Precipitation.SNOW;
            case NONE -> Precipitation.NONE;
        };
    }

    /** Precipitation rate in millimetres per hour (as liquid water for snow). */
    public static Reading precipitationRate(final Level level, final BlockPos local, final BlockPos world) {
        if (!underOpenSky(level, local)) {
            return new Reading(0, "vanilla");
        }
        final Optional<Reading> sourced = AtmosphereSources.first(s -> s.precipitationRate(level, world));
        if (sourced.isPresent()) {
            return new Reading(Math.max(0, sourced.get().value()), sourced.get().source());
        }
        final Precipitation type = vanillaPrecipitation(level, world);
        if (type == Precipitation.NONE) {
            return new Reading(0, "vanilla");
        }
        final double rate = level.isThundering() ? 8 : 2.5;
        return new Reading(type == Precipitation.SNOW ? rate * 0.5 : rate, "vanilla");
    }
}
