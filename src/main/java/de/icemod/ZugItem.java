package de.icemod;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

public class ZugItem extends Item {
    private final ZugTyp typ;

    ZugItem(ZugTyp typ, Item.Properties properties) {
        super(properties);
        this.typ = typ;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (Gleis.form(context.getLevel(), context.getClickedPos()) == null) return InteractionResult.PASS;
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer player) {
            int wagen = player.isShiftKeyDown() ? typ.wagen * 2 : typ.wagen;
            Zug zug = Zug.bauen(typ, level, context.getClickedPos(), context.getHorizontalDirection(), wagen);
            if (zug == null) {
                player.sendSystemMessage(Component.literal(
                    "Zu wenig Gleis hinter dir: nötig sind etwa " + (int) (wagen * typ.abstand) + " Blöcke."));
            } else {
                IceMod.ZUEGE.add(zug);
                player.sendSystemMessage(Component.literal("Zug aufgegleist. Losfahren: /ice start 100"));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
