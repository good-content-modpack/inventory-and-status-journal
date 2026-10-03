package com.bettercontent.betterjournalinventory;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class JournalSounds {
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, JournalUi.ID);
    static final RegistryObject<SoundEvent> BACKPACK_RUSTLE = SOUNDS.register("backpack_rustle",
        () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(JournalUi.ID, "backpack_rustle")));

    private JournalSounds() {}
}
