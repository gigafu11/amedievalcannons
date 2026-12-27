package ru.cannons;

/** Настройки пушек: можно менять числа под себя. */
public enum CannonType {
    //        макс. дальность, множитель взрыва, перезарядка (тики, 20 = 1 сек), длина дула
    FALCONET(250, 0.7F, 30, 13),
    BOMBARD(700, 1.4F, 160, 11),
    CULVERIN(2000, 1.0F, 80, 17);

    public final int maxRange;
    public final float power;
    public final int reload;
    public final int muzzle;

    /** Сила тряски камеры в градусах. */
    public float shake() {
        return 3.0F + power * 2.5F;
    }

    CannonType(int maxRange, float power, int reload, int muzzle) {
        this.maxRange = maxRange;
        this.power = power;
        this.reload = reload;
        this.muzzle = muzzle;
    }
}
