package com.akmmod.registry;

import com.akmmod.AkmMod;
import com.akmmod.item.AkmItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, AkmMod.MODID);

    public static final RegistryObject<Item> AKM = ITEMS.register("akm",
            () -> new AkmItem(new Item.Properties().stacksTo(1)));

    /** 7.62x39mm round. One item = one round. */
    public static final RegistryObject<Item> CARTRIDGE = ITEMS.register("cartridge",
            () -> new Item(new Item.Properties()));
}
