/*
 * Portions of this file are derived from Create
 * (com.simibubi.create.compat.computercraft.implementation.peripherals.SequencedGearshiftPeripheral),
 * licensed under the MIT License.
 *
 * MIT License
 *
 * Copyright (c) The Create Team / The Creators of Create
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.kinetics.transmission.sequencer.Instruction;
import com.simibubi.create.content.kinetics.transmission.sequencer.InstructionSpeedModifiers;
import com.simibubi.create.content.kinetics.transmission.sequencer.SequencedGearshiftBlockEntity;
import com.simibubi.create.content.kinetics.transmission.sequencer.SequencerInstructions;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.api.create.SequencedGearshiftExt;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.mixin.create.SequencedInstructionAccessor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Vector;

/**
 * Create's sequenced gearshift ({@code Create_SequencedGearshift}), extended with sequence editing,
 * progress readback, and the kinetic methods ({@code getKind} returns {@code "split_shaft"}).
 * Create's own {@code rotate}, {@code move}, and {@code isRunning} still work as usual.
 *
 * @cc.module Create_SequencedGearshift
 */
public class SequencedGearshiftPeripheral extends com.simibubi.create.compat.computercraft.implementation.peripherals.SequencedGearshiftPeripheral {

    private static final int MAX_INSTRUCTIONS = 5;

    public SequencedGearshiftPeripheral(final SequencedGearshiftBlockEntity blockEntity) {
        super(blockEntity);
    }

    // --- Avionics: queue programming ---

    /**
     * The instruction queue, up to 5 entries ending with {@code "end"}. Each entry is a table:
     * <ul>
     *   <li>{@code type}: {@code "turn_angle"}, {@code "turn_distance"}, {@code "delay"},
     *       {@code "await"}, or {@code "end"}.</li>
     *   <li>{@code value}: target degrees, blocks, or ticks depending on {@code type}, or 1 for
     *       {@code "await"} and {@code "end"}.</li>
     *   <li>{@code speed_modifier}: -2 to 2 for turning instructions, or 1 otherwise.</li>
     * </ul>
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getInstructions() {
        final Vector<Instruction> v = this.blockEntity.getInstructions();
        final List<Map<String, Object>> out = new ArrayList<>(v.size());
        for (final Instruction i : v) {
            out.add(toLuaTable(i));
        }
        return out;
    }

    /**
     * Stop any running sequence and replace the instruction queue. An {@code "end"} entry is added
     * at the end if you leave it off. Call {@link #start} to run the new queue.
     * <p>
     * Each entry is a table with:
     * <ul>
     *   <li>{@code type}: {@code "turn_angle"}, {@code "turn_distance"}, {@code "delay"},
     *       {@code "await"}, or {@code "end"}.</li>
     *   <li>{@code value}: 1..360 degrees for {@code "turn_angle"}, 1..128 blocks for
     *       {@code "turn_distance"}, or 1..600 ticks for {@code "delay"}.</li>
     *   <li>{@code speed_modifier}: -2 to 2 for turning instructions (optional, defaults to
     *       1).</li>
     * </ul>
     *
     * @param instructions 1-indexed list of up to 5 instruction tables.
     */
    @LuaFunction(mainThread = true)
    public final void setInstructions(final Map<?, ?> instructions) throws LuaException {
        final List<Instruction> parsed = new ArrayList<>(MAX_INSTRUCTIONS);
        for (int i = 1; i <= MAX_INSTRUCTIONS + 1; i++) {
            final Object entry = instructions.get((double) i);
            if (entry == null) break;
            if (!(entry instanceof final Map<?, ?> m)) {
                throw new LuaException("instructions[" + i + "] must be a table");
            }
            parsed.add(parseInstruction(m, i));
        }
        if (parsed.isEmpty()) throw new LuaException("must provide at least 1 instruction");
        if (parsed.size() > MAX_INSTRUCTIONS) {
            throw new LuaException("at most " + MAX_INSTRUCTIONS + " instructions allowed");
        }

        // Ensure trailing END
        final Instruction last = parsed.get(parsed.size() - 1);
        final SequencerInstructions lastType = ((SequencedInstructionAccessor) (Object) last).createAvionics$instruction();
        if (lastType != SequencerInstructions.END) {
            if (parsed.size() == MAX_INSTRUCTIONS) {
                throw new LuaException("queue is full and last instruction is not 'end'");
            }
            parsed.add(new Instruction(SequencerInstructions.END));
        }

        this.blockEntity.run(-1);
        final Vector<Instruction> v = this.blockEntity.getInstructions();
        v.clear();
        v.addAll(parsed);
        this.blockEntity.notifyUpdate();
    }

    /**
     * Run the instruction queue from the beginning. Does nothing if the input shaft isn't turning.
     */
    @LuaFunction(mainThread = true)
    public final void start() {
        this.blockEntity.run(0);
    }

    /**
     * Stop the running sequence and return to idle.
     */
    @LuaFunction(mainThread = true)
    public final void stop() {
        this.blockEntity.run(-1);
    }

    // --- Avionics: SCADA readback ---

    private SequencedGearshiftExt ext() {
        return (SequencedGearshiftExt) this.blockEntity;
    }

    /**
     * The output-to-input speed ratio of the running instruction, from -2 to 2, or 0 when idle.
     */
    @LuaFunction
    public final int getRotationModifier() {
        return this.blockEntity.getModifier();
    }

    /**
     * How far through the active instruction the gearshift is, from 0 to 1, or 0 when idle or
     * waiting on {@code "await"}. Can briefly read slightly over 1 just before advancing.
     */
    @LuaFunction
    public final double getProgress() {
        return TickFrame.read(this.blockEntity, "getProgress", () -> {
            if (!this.ext().createAvionics$hasActiveInstruction()) return 0.0;
            final int target = this.ext().createAvionics$getCurrentInstructionValue();
            if (target <= 0) return 0.0;
            return this.ext().createAvionics$getInstructionProgress() / (double) target;
        });
    }

    /**
     * Ticks left on the active instruction at the current input speed, 0 when idle, or -1 while
     * waiting for a redstone pulse on {@code "await"}.
     */
    @LuaFunction
    public final int getRemainingTicks() {
        return TickFrame.read(this.blockEntity, "getRemainingTicks", () -> {
            if (!this.ext().createAvionics$hasActiveInstruction()) return 0;
            final int duration = this.ext().createAvionics$getInstructionDuration();
            if (duration < 0) return -1;
            return Math.max(0, duration - this.ext().createAvionics$getInstructionTimer());
        });
    }

    /**
     * The active instruction table ({@code type}, {@code value}, {@code speed_modifier} as in
     * {@link #getInstructions}), or {@code nil} when idle.
     */
    @LuaFunction
    public final Map<String, Object> getCurrentInstruction() {
        return TickFrame.read(this.blockEntity, "getCurrentInstruction", () -> {
            if (!this.ext().createAvionics$hasActiveInstruction()) return null;
            final Map<String, Object> out = new HashMap<>();
            out.put("type", this.ext().createAvionics$getCurrentInstructionType());
            out.put("value", this.ext().createAvionics$getCurrentInstructionValue());
            out.put("speed_modifier", this.ext().createAvionics$getCurrentInstructionSpeedModifier());
            return out;
        });
    }

    // --- Helpers ---

    private static Map<String, Object> toLuaTable(final Instruction i) {
        final SequencedInstructionAccessor acc = (SequencedInstructionAccessor) (Object) i;
        final Map<String, Object> out = new HashMap<>();
        out.put("type", acc.createAvionics$instruction().name().toLowerCase(Locale.ROOT));
        out.put("value", acc.createAvionics$value());
        out.put("speed_modifier", modifierToInt(acc.createAvionics$speedModifier()));
        return out;
    }

    private static int modifierToInt(final InstructionSpeedModifiers m) {
        return switch (m) {
            case FORWARD_FAST -> 2;
            case FORWARD -> 1;
            case BACK -> -1;
            case BACK_FAST -> -2;
        };
    }

    private static Instruction parseInstruction(final Map<?, ?> m, final int idx) throws LuaException {
        final Object typeObj = m.get("type");
        if (!(typeObj instanceof final String typeStr)) {
            throw new LuaException("instructions[" + idx + "].type must be a string");
        }
        final SequencerInstructions type;
        try {
            type = SequencerInstructions.valueOf(typeStr.toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException ex) {
            throw new LuaException("instructions[" + idx + "].type: unknown type '" + typeStr + "'");
        }

        int value = type.hasValueParameter ? type.defaultValue : 1;
        if (type.hasValueParameter) {
            final Object valueObj = m.get("value");
            if (valueObj == null) {
                throw new LuaException("instructions[" + idx + "].value is required for type '" + typeStr + "'");
            }
            if (!(valueObj instanceof final Number n)) {
                throw new LuaException("instructions[" + idx + "].value must be a number");
            }
            value = n.intValue();
            if (value < 1 || value > type.maxValue) {
                throw new LuaException("instructions[" + idx + "].value must be in [1, " + type.maxValue + "] for '" + typeStr + "'");
            }
        }

        InstructionSpeedModifiers mod = InstructionSpeedModifiers.FORWARD;
        if (type.hasSpeedParameter) {
            final Object modObj = m.get("speed_modifier");
            if (modObj != null) {
                if (!(modObj instanceof final Number n)) {
                    throw new LuaException("instructions[" + idx + "].speed_modifier must be a number");
                }
                final int mi = n.intValue();
                if (mi != -2 && mi != -1 && mi != 1 && mi != 2) {
                    throw new LuaException("instructions[" + idx + "].speed_modifier must be -2, -1, 1, or 2");
                }
                mod = InstructionSpeedModifiers.getByModifier(mi);
            }
        }

        return new Instruction(type, mod, value);
    }
}
