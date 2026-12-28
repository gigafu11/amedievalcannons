package ru.cannons;

/** Настройки пушек: можно менять числа под себя. */
public enum CannonType {
    //        макс. дальность, множитель взрыва, перезарядка (тики, 20 = 1 сек), длина дула, размер, стволов
    FALCONET(250, 0.7F, 30, 13, 2.0F, 1),
    BOMBARD(700, 1.4F, 160, 11, 2.0F, 1),
    CULVERIN(2000, 1.0F, 80, 17, 2.0F, 1),
    TRIPLE_CANNON(3000, 2.0F, 400, 23, 6.0F, 3);

    public final int maxRange;
    public final float power;
    public final int reload;
    public final int muzzle;
    public final float scale;
    public final int barrels;

    /** Мортира не стреляет слишком близко, чтобы не взорвать саму себя. */
    public int minRange() {
        return barrels > 1 ? 50 : 10;
    }

    /** Зона вокруг пушки, по которой можно кликать: половина ширины и высота в блоках. */
    public double hitRadius() {
        return barrels > 1 ? 4.0 : 1.4;
    }

    public double hitHeight() {
        return barrels > 1 ? 3.5 : 2.0;
    }

    /** Сила тряски камеры в градусах. */
    public float shake() {
        return 3.0F + power * 2.5F;
    }

    CannonType(int maxRange, float power, int reload, int muzzle, float scale, int barrels) {
        this.maxRange = maxRange;
        this.power = power;
        this.reload = reload;
        this.muzzle = muzzle;
        this.scale = scale;
        this.barrels = barrels;
    }
}
