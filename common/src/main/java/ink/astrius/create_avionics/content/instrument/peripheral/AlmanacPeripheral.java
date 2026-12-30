package ink.astrius.create_avionics.content.instrument.peripheral;

import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.content.instrument.InstrumentBlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Tracks the season calendar when a seasons mod is active in this dimension and biome. Without
 * seasons, the season methods return {@code nil} and {@link #getValue} tracks the eight-day lunar
 * cycle instead.
 *
 * @cc.module almanac
 */
public class AlmanacPeripheral extends InstrumentPeripheral {

    public AlmanacPeripheral(final InstrumentBlockEntity blockEntity) {
        super(blockEntity);
    }

    /**
     * The season: {@code "spring"}, {@code "summer"}, {@code "autumn"} or {@code "winter"}, or
     * {@code nil} without seasons.
     */
    @LuaFunction
    public final @Nullable String getSeason() {
        return this.blockEntity.date().season().orElse(null);
    }

    /**
     * The part of the season, such as {@code "early_spring"}, {@code "mid_summer"} or
     * {@code "late_winter"}, or {@code nil} without seasons.
     */
    @LuaFunction
    public final @Nullable String getSubSeason() {
        return this.blockEntity.date().subSeason().orElse(null);
    }

    /**
     * One of the 24 solar terms from Ecliptic Seasons, such as {@code "beginning_of_spring"},
     * {@code "grain_rain"} or {@code "winter_solstice"}, or {@code nil} without Ecliptic Seasons.
     */
    @LuaFunction
    public final @Nullable String getSolarTerm() {
        return this.blockEntity.date().solarTerm().orElse(null);
    }

    /**
     * Day of the year, starting at 1 on the first day of spring, or {@code nil} without seasons.
     */
    @LuaFunction
    public final @Nullable Integer getDay() {
        return this.blockEntity.date().day().orElse(null);
    }

    /**
     * The moon phase from 0 (full moon) to 7.
     */
    @LuaFunction
    public final int getMoonPhase() {
        return this.blockEntity.date().moonPhase();
    }
}
