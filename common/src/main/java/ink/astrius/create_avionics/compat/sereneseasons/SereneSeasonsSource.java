package ink.astrius.create_avionics.compat.sereneseasons;

import ink.astrius.create_avionics.content.instrument.AtmosphereSource;
import ink.astrius.create_avionics.content.instrument.Calendar;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.Optional;

/** Serene Seasons' calendar, for the almanac. */
public final class SereneSeasonsSource implements AtmosphereSource {

    @Override
    public String id() {
        return "sereneseasons";
    }

    @Override
    public int priority() {
        return 100;
    }

    @Override
    public Optional<Calendar.Date> date(final Level level, final BlockPos world) {
        return SeasonsCalendar.at(level, world);
    }
}
