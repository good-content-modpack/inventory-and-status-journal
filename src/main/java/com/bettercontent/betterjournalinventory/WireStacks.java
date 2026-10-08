package com.bettercontent.betterjournalinventory;

import net.minecraft.world.item.ItemStack;

/** Byte-count vanilla packets carry identity safely; descriptor count packets carry bag quantity. */
public final class WireStacks {
    private WireStacks() {}
    public static ItemStack normalized(ItemStack stack) {
        if (stack.isEmpty() || stack.getCount()<=stack.getMaxStackSize())return stack;
        ItemStack copy=stack.copy();copy.setCount(stack.getMaxStackSize());return copy;
    }
}
