package de.icemod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;

/** Ein Schritt entlang der Schienen: Position und Fahrtrichtung beim Verlassen. */
record Gleis(BlockPos pos, Direction aus) {
    static RailShape form(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BaseRailBlock rail)) return null;
        return state.getValue(rail.getShapeProperty());
    }

    static Direction[] enden(RailShape form) {
        return switch (form) {
            case NORTH_SOUTH, ASCENDING_NORTH, ASCENDING_SOUTH -> new Direction[] {Direction.NORTH, Direction.SOUTH};
            case EAST_WEST, ASCENDING_EAST, ASCENDING_WEST -> new Direction[] {Direction.WEST, Direction.EAST};
            case SOUTH_EAST -> new Direction[] {Direction.SOUTH, Direction.EAST};
            case SOUTH_WEST -> new Direction[] {Direction.SOUTH, Direction.WEST};
            case NORTH_WEST -> new Direction[] {Direction.NORTH, Direction.WEST};
            case NORTH_EAST -> new Direction[] {Direction.NORTH, Direction.EAST};
        };
    }

    private static Direction bergauf(RailShape form) {
        return switch (form) {
            case ASCENDING_NORTH -> Direction.NORTH;
            case ASCENDING_SOUTH -> Direction.SOUTH;
            case ASCENDING_EAST -> Direction.EAST;
            case ASCENDING_WEST -> Direction.WEST;
            default -> null;
        };
    }

    Vec3 punkt(Level level) {
        RailShape form = form(level, pos);
        double hoehe = form != null && bergauf(form) != null ? 0.6 : 0.1;
        return new Vec3(pos.getX() + 0.5, pos.getY() + hoehe, pos.getZ() + 0.5);
    }

    /** Nächste Schiene, oder null am Gleisende bzw. in nicht geladenen Chunks. */
    Gleis weiter(Level level) {
        RailShape form = form(level, pos);
        if (form == null) return null;
        BlockPos ziel = pos.relative(aus);
        if (aus == bergauf(form)) ziel = ziel.above();
        if (!level.isLoaded(ziel)) return null;
        if (form(level, ziel) == null) ziel = ziel.below();
        RailShape neu = form(level, ziel);
        if (neu == null) return null;
        Direction[] e = enden(neu);
        if (e[0] == aus.getOpposite()) return new Gleis(ziel, e[1]);
        if (e[1] == aus.getOpposite()) return new Gleis(ziel, e[0]);
        return null;
    }
}
