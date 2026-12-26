package com.radaeli.aeronauticsflybyinstruments.io;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * How far off the centre of its face an I/O Port sits, so it still touches low blocks (a lever's base, a redstone
 * link). Named in the model's own frame (authored mounted on a floor), so the blockstate's rotation carries it: the
 * world direction is {@link #toWorld}.
 */
public enum IoShift implements StringRepresentable {
    NONE(null),
    NORTH(Direction.NORTH),
    SOUTH(Direction.SOUTH),
    WEST(Direction.WEST),
    EAST(Direction.EAST);

    /** Pixels a shifted port moves within its face: its 8x8 base then covers one half of the face. */
    public static final int PIXELS = 4;

    private final Direction model;

    IoShift(Direction model) {
        this.model = model;
    }

    /** The shift in the model's frame, or null for a centred port. */
    public Direction model() {
        return model;
    }

    /** Where the shift points in the world for a port facing {@code facing}; null for a centred port. */
    public Direction toWorld(Direction facing) {
        return model == null ? null : rotate(facing, model);
    }

    /**
     * The shift that points {@code world} on a port facing {@code facing}. A direction along the facing itself is not a
     * shift within the face: {@link #NONE}.
     */
    public static IoShift towards(Direction facing, Direction world) {
        if (world != null) {
            for (IoShift shift : values()) {
                if (shift.toWorld(facing) == world) return shift;
            }
        }
        return NONE;
    }

    /**
     * A model direction after the blockstate's turns for {@code facing} (down x180; north x90; south x90 y180; west
     * x90 y270; east x90 y90), the same as {@code SystemProbeBlock.toFacing}.
     */
    static Direction rotate(Direction facing, Direction model) {
        return switch (facing) {
            case UP -> model;
            case DOWN -> model.getAxis() == Direction.Axis.X ? model : model.getOpposite();
            default -> {
                // The model's floor turns to the wall: its north goes down, its south up, and the sides follow the yaw.
                if (model.getAxis() == Direction.Axis.Z) yield model == Direction.SOUTH ? Direction.UP : Direction.DOWN;
                Direction east = switch (facing) {
                    case NORTH -> Direction.EAST;
                    case SOUTH -> Direction.WEST;
                    case EAST -> Direction.SOUTH;
                    default -> Direction.NORTH;
                };
                yield model == Direction.EAST ? east : east.getOpposite();
            }
        };
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
