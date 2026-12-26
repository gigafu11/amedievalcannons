package ru.cannons;

import net.minecraft.world.item.Item;

public class ShellItem extends Item {
    public final float power;
    public final boolean fire;

    public ShellItem(float power, boolean fire) {
        super(new Item.Properties().stacksTo(16));
        this.power = power;
        this.fire = fire;
    }
}
