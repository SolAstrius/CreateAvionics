package ink.astrius.create_avionics.compat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TickFrameTest {

    private final Object block = new Object();
    private final AtomicInteger real = new AtomicInteger(1);

    private int read() {
        return TickFrame.read(this.block, "value", this.real::get);
    }

    @AfterEach
    void forget() {
        TickFrame.clear();
    }

    @Test
    void staysTheSameUntilTheTickTurns() {
        assertEquals(1, this.read());
        this.real.set(2);
        assertEquals(1, this.read());
        TickFrame.turn();
        this.real.set(3);
        assertEquals(2, this.read());
    }

    @Test
    void isDroppedWhenNobodyReadsItAndLiveAgainAfter() {
        this.read();
        for (int i = 0; i < 150; i++) {
            TickFrame.turn();
        }
        assertEquals(0, TickFrame.size());
        this.real.set(9);
        assertEquals(9, this.read());
    }

    @Test
    void keptIsNothingUntilReadAndKeepsItTaken() {
        assertNull(TickFrame.kept(this.block, "value"));
        assertEquals(0, TickFrame.size());
        this.read();
        for (int i = 0; i < 150; i++) {
            this.real.set(i);
            TickFrame.turn();
            assertEquals(i, TickFrame.kept(this.block, "value"));
        }
    }

    @Test
    void blocksAndNamesAreApart() {
        this.read();
        this.real.set(2);
        assertEquals(2, (int) TickFrame.read(new Object(), "value", this.real::get));
        assertEquals(2, (int) TickFrame.read(this.block, "other", this.real::get));
    }

    @Test
    void aValueMayBeNullAndMayFail() {
        assertNull(TickFrame.read(this.block, "null", () -> null));
        assertNull(TickFrame.read(this.block, "null", () -> 5));
        final boolean[] broken = {false};
        final TickFrame.Live<Integer, IllegalStateException> live = () -> {
            if (broken[0]) {
                throw new IllegalStateException();
            }
            return 1;
        };
        assertEquals(1, (int) TickFrame.read(this.block, "fails", live));
        broken[0] = true;
        TickFrame.turn();
        assertThrows(IllegalStateException.class, () -> TickFrame.read(this.block, "fails", live));
    }
}
