package ru.cannons;

/** Настройки пушек: можно менять числа под себя. */
public enum CannonType {
    //        макс. дальность, множитель взрыва, перезарядка (тики, 20 = 1 сек), толщина, длина ствола
    FALCONET(80, 0.7F, 30, 0.25F, 1.2F),
    BOMBARD(70, 1.4F, 160, 0.60F, 1.2F),
    CULVERIN(150, 1.0F, 80, 0.30F, 1.8F);

    public final int maxRange;
    public final float power;
    public final int reload;
    public final float width;
    public final float length;

    CannonType(int maxRange, float power, int reload, float width, float length) {
        this.maxRange = maxRange;
        this.power = power;
        this.reload = reload;
        this.width = width;
        this.length = length;
    }
}
