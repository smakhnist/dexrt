package com.aa.ira.common;

public class DecimalUtils {
    public static final double DEFAULT_EPS = 1.0E-9; // (suppose 9 is a good precision ) 1 / 1000.000.0000 (0.1 satoshi)

    public static boolean eq(double a, double b){
        return a == b || Math.abs(a - b) <= DEFAULT_EPS; // yes a == b cause we want to support say Double.POSITIVE_INFINITE values
    }
}
