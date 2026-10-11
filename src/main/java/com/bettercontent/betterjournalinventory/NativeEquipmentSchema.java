package com.bettercontent.betterjournalinventory;

import java.util.List;

/** Existing Curios capability schema used only to recognize readiness; never creates slots. */
public final class NativeEquipmentSchema {
    public static final List<String> TYPES = List.of("head", "necklace", "body", "hands", "belt", "feet", "ring", "charm", "back", "hook", "water", "better_backpack");
    private NativeEquipmentSchema() { }
}
