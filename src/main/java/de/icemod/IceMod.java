package de.icemod;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class IceMod implements ModInitializer {
    static final List<Zug> ZUEGE = new ArrayList<>();
    static Block SCHIENE, HALTEPUNKT, SIGNAL;

    private static Block block(String name) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key,
            new Block(BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.STONE).setId(key)));
        ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, id(name));
        Registry.register(BuiltInRegistries.ITEM, item,
            new BlockItem(block, new Item.Properties().setId(item).useBlockDescriptionPrefix()));
        return block;
    }

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath("ice", name); }

    @Override
    public void onInitialize() {
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id("schnellfahr_schiene"));
        SCHIENE = Registry.register(BuiltInRegistries.BLOCK, blockKey, new SchnellSchiene(
            BlockBehaviour.Properties.of().noCollision().strength(0.7f).sound(SoundType.METAL).setId(blockKey)));

        ResourceKey<Item> railKey = ResourceKey.create(Registries.ITEM, id("schnellfahr_schiene"));
        Registry.register(BuiltInRegistries.ITEM, railKey,
            new BlockItem(SCHIENE, new Item.Properties().setId(railKey).useBlockDescriptionPrefix()));

        for (ZugTyp typ : ZugTyp.values()) {
            ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(typ.id));
            Registry.register(BuiltInRegistries.ITEM, key, new ZugItem(typ, new Item.Properties().setId(key).stacksTo(1)));
        }
        block("schotter");
        block("bahnsteig");
        block("bahnsteigkante");
        block("oberleitungsmast");
        block("prellbock");
        HALTEPUNKT = block("haltepunkt");
        SIGNAL = block("signalblock");

        ServerTickEvents.END_SERVER_TICK.register(server -> ZUEGE.forEach(Zug::tick));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ZUEGE.clear());

        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> dispatcher.register(
            Commands.literal("ice")
                .then(Commands.literal("start")
                    .then(Commands.argument("kmh", IntegerArgumentType.integer(1, 300))
                        .executes(c -> mitZug(c.getSource(), z -> z.zielKmh = IntegerArgumentType.getInteger(c, "kmh")))))
                .then(Commands.literal("stopp").executes(c -> mitZug(c.getSource(), z -> z.zielKmh = 0)))
                .then(Commands.literal("hupe").executes(c -> mitZug(c.getSource(), Zug::hupen)))
                .then(Commands.literal("mitfahren").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayer();
                    return mitZug(c.getSource(), z -> z.einsteigen(p));
                }))
                .then(Commands.literal("entfernen").executes(c -> mitZug(c.getSource(), z -> {
                    z.entfernen();
                    ZUEGE.remove(z);
                })))));
    }

    /** Wendet die Aktion auf den nächsten Zug des Spielers an. */
    private static int mitZug(CommandSourceStack source, java.util.function.Consumer<Zug> aktion) {
        ServerPlayer p = source.getPlayer();
        if (p == null) return 0;
        Zug bester = null;
        for (Zug z : ZUEGE) {
            if (z.level == p.level() && (bester == null
                    || p.position().distanceToSqr(z.spitze()) < p.position().distanceToSqr(bester.spitze()))) bester = z;
        }
        if (bester == null) {
            p.sendSystemMessage(Component.literal("Kein ICE gefunden."));
            return 0;
        }
        aktion.accept(bester);
        return 1;
    }
}
