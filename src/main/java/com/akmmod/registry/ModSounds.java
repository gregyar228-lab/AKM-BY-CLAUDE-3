package com.akmmod.registry;

import com.akmmod.AkmMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, AkmMod.MODID);

    /** A rifle shot carries far: audible up to 80 blocks. */
    public static final RegistryObject<SoundEvent> AKM_SHOT = register("akm_shot", 80.0F);
    public static final RegistryObject<SoundEvent> AKM_RELOAD = register("akm_reload", 24.0F);
    public static final RegistryObject<SoundEvent> AKM_EMPTY = register("akm_empty", 16.0F);

    private static RegistryObject<SoundEvent> register(String name, float range) {
        return SOUNDS.register(name,
                () -> SoundEvent.createFixedRangeEvent(new ResourceLocation(AkmMod.MODID, name), range));
    }
}
