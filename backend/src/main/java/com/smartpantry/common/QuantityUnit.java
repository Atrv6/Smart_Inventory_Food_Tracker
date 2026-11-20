package com.smartpantry.common;

/**
 * Units a quantity can be expressed in. Mass and volume units know how to convert to a base
 * unit (grams / millilitres) so analytics can sum mixed units meaningfully.
 */
public enum QuantityUnit {
    UNITS(Kind.COUNT, 1), PACK(Kind.COUNT, 1), BOTTLE(Kind.COUNT, 1), CAN(Kind.COUNT, 1), BOX(Kind.COUNT, 1),
    G(Kind.MASS, 1), KG(Kind.MASS, 1000), OZ(Kind.MASS, 28.3495), LB(Kind.MASS, 453.592),
    ML(Kind.VOLUME, 1), L(Kind.VOLUME, 1000), CUPS(Kind.VOLUME, 240), TBSP(Kind.VOLUME, 15), TSP(Kind.VOLUME, 5);

    public enum Kind { COUNT, MASS, VOLUME }

    private final Kind kind;
    private final double toBase;

    QuantityUnit(Kind kind, double toBase) {
        this.kind = kind;
        this.toBase = toBase;
    }

    public Kind kind() {
        return kind;
    }

    /** Quantity in grams (mass), millilitres (volume) or pieces (count). */
    public double toBase(double quantity) {
        return quantity * toBase;
    }
}
