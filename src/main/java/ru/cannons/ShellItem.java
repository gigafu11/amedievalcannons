package ru.cannons;

import net.minecraft.world.item.Item;

public class ShellItem extends Item {
    public final float power;
    public final boolean fire;

    public final int count; // сколько взрывов сразу
    private boolean bigSmoke = false;

    public ShellItem bigSmoke() {
        bigSmoke = true;
        return this;
    }

    public boolean hasBigSmoke() {
        return bigSmoke;
    }

    public ShellItem(float power, boolean fire) {
        this(power, fire, 1, 16);
    }

    public ShellItem(float power, boolean fire, int count, int stack) {
        super(new Item.Properties().stacksTo(stack));
        this.power = power;
        this.fire = fire;
        this.count = count;
    }
}
