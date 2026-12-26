package ru.cannons;

/** Настройки пушек: можно менять числа под себя. */
public enum CannonType {
    //        макс. дальность, множитель взрыва, перезарядка (тики, 20 = 1 сек), длина дула
    FALCONET(80, 0.7F, 30, 13),
    BOMBARD(70, 1.4F, 160, 11),
    CULVERIN(150, 1.0F, 80, 17);

    public final int maxRange;
    public final float power;
    public final int reload;
    public final int muzzle;

    CannonType(int maxRange, float power, int reload, int muzzle) {
        this.maxRange = maxRange;
        this.power = power;
        this.reload = reload;
        this.muzzle = muzzle;
    }
}
