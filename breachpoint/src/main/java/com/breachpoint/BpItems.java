package com.breachpoint;

import com.breachpoint.bomb.BreachChargeItem;
import com.breachpoint.bomb.ChargeBlock;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Our blocks and items. */
public final class BpItems {
    private BpItems() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Breachpoint.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Breachpoint.MOD_ID);

    public static final DeferredBlock<ChargeBlock> CHARGE_BLOCK = BLOCKS.register("charge_block", () -> new ChargeBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(-1.0F, 3600000.0F).noLootTable()
                    .sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(s -> 4)));

    public static final DeferredItem<BreachChargeItem> BREACH_CHARGE = ITEMS.register("breach_charge",
            () -> new BreachChargeItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    /** A plain item: carrying one halves the defuse time. */
    public static final DeferredItem<Item> DEFUSE_KIT = ITEMS.registerSimpleItem("defuse_kit", new Item.Properties().stacksTo(1));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }
}
