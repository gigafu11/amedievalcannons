package ru.cannons;

/** Настройки пушек: можно менять числа под себя. */
public enum CannonType {
    //        макс. дальность, множитель взрыва, перезарядка (тики, 20 = 1 сек), длина дула, размер, стволов
    FALCONET(250, 0.7F, 30, 13, 2.0F, 1),
    BOMBARD(700, 1.4F, 160, 11, 2.0F, 1),
    CULVERIN(2000, 1.0F, 80, 17, 2.0F, 1),
    TRIPLE_CANNON(3000, 2.0F, 400, 23, 6.0F, 3),
    // окопные орудия Первой мировой
    TRENCH_MORTAR(200, 1.0F, 40, 10, 1.3F, 1),
    TRENCH_GUN(300, 1.0F, 20, 16, 1.3F, 1),
    // распылитель газа: стреляет не снарядом, а облаком
    GAS_SPRAYER(450, 0.0F, 200, 10, 2.0F, 1);

    public final int maxRange;
    public final float power;
    public final int reload;
    public final int muzzle;
    public final float scale;
    public final int barrels;

    public boolean trench() {
        return this == TRENCH_MORTAR || this == TRENCH_GUN;
    }

    /** Эффекты как у гаубицы: огонь из дула, гром, дым. */
    public boolean bigEffects() {
        return barrels > 1 || trench();
    }

    /** Угол дула: на минимальной и на максимальной дальности. Миномёт бьёт навесом. */
    public float lowPitch() {
        return this == TRENCH_MORTAR ? 75 : 10;
    }

    public float highPitch() {
        return this == TRENCH_MORTAR ? 50 : this == GAS_SPRAYER ? 10 : 45;
    }

    /** Мортира не стреляет слишком близко, чтобы не взорвать саму себя. */
    public int minRange() {
        return barrels > 1 ? 50 : 10;
    }

    /** Зона вокруг пушки, по которой можно кликать: половина ширины и высота в блоках. */
    public double hitRadius() {
        return barrels > 1 ? 4.0 : trench() ? 1.0 : 1.4;
    }

    public double hitHeight() {
        return barrels > 1 ? 3.5 : trench() ? 1.4 : 2.0;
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
