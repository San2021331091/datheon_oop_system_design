package com.parking.domain.valueobject;


import java.math.BigDecimal;
import java.math.RoundingMode;
public final class Money {
    private Money() {}
    public static BigDecimal scale(BigDecimal v) { return v.setScale(2, RoundingMode.HALF_UP); }
}
