/*
 * Copyright (C) 2026 Nerding and Hoarding
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.lushprojects.circuitjs1.client;

/** Dependency-free reverse-junction avalanche curve used by TransistorElm. */
final class BjtAvalancheModel {
    static final double LOG_TWO = Math.log(2);

    private BjtAvalancheModel() {}

    /**
     * Smooth soft-knee current.  It equals currentAtBreakdown when the reverse
     * voltage equals breakdownVoltage, then approaches a stable linear slope.
     */
    static double current(double reverseVoltage, double breakdownVoltage,
            double currentAtBreakdown, double kneeVoltage) {
        if (!(breakdownVoltage > 0) || !(currentAtBreakdown > 0) ||
                !(kneeVoltage > 0))
            return 0;
        double x = (reverseVoltage - breakdownVoltage) / kneeVoltage;
        return currentAtBreakdown * softplus(x) / LOG_TWO;
    }

    /** Differential conductance dI/dV for Newton linearization. */
    static double conductance(double reverseVoltage, double breakdownVoltage,
            double currentAtBreakdown, double kneeVoltage) {
        if (!(breakdownVoltage > 0) || !(currentAtBreakdown > 0) ||
                !(kneeVoltage > 0))
            return 0;
        double x = (reverseVoltage - breakdownVoltage) / kneeVoltage;
        return currentAtBreakdown * sigmoid(x) / (kneeVoltage * LOG_TWO);
    }

    /**
     * Low-current side of a transistor snapback curve.  Unlike an ordinary
     * zener knee, the current approaches a small plateau so an RC circuit can
     * continue charging toward the higher strike voltage instead of finding a
     * stable load-line intersection first.  The current still equals the data
     * sheet test current at breakdownVoltage.
     */
    static double preSnapbackCurrent(double reverseVoltage, double breakdownVoltage,
            double currentAtBreakdown, double kneeVoltage) {
        if (!(breakdownVoltage > 0) || !(currentAtBreakdown > 0) ||
                !(kneeVoltage > 0))
            return 0;
        double x = (reverseVoltage - breakdownVoltage) / kneeVoltage;
        return 2 * currentAtBreakdown * sigmoid(x);
    }

    /** Differential conductance of the low-current pre-snapback branch. */
    static double preSnapbackConductance(double reverseVoltage, double breakdownVoltage,
            double currentAtBreakdown, double kneeVoltage) {
        if (!(breakdownVoltage > 0) || !(currentAtBreakdown > 0) ||
                !(kneeVoltage > 0))
            return 0;
        double x = (reverseVoltage - breakdownVoltage) / kneeVoltage;
        double s = sigmoid(x);
        return 2 * currentAtBreakdown * s * (1 - s) / kneeVoltage;
    }

    /**
     * Conducting side of the hysteretic snapback model.  It is a smooth
     * voltage-offset resistance; the state machine supplies the negative-
     * resistance jump between strike and sustain voltages.
     */
    static double snapbackCurrent(double reverseVoltage, double sustainVoltage,
            double onResistance, double kneeVoltage) {
        if (!(sustainVoltage > 0) || !(onResistance > 0) || !(kneeVoltage > 0))
            return 0;
        double x = (reverseVoltage - sustainVoltage) / kneeVoltage;
        return kneeVoltage * softplus(x) / onResistance;
    }

    /** Differential conductance of the conducting snapback branch. */
    static double snapbackConductance(double reverseVoltage, double sustainVoltage,
            double onResistance, double kneeVoltage) {
        if (!(sustainVoltage > 0) || !(onResistance > 0) || !(kneeVoltage > 0))
            return 0;
        double x = (reverseVoltage - sustainVoltage) / kneeVoltage;
        return sigmoid(x) / onResistance;
    }

    /** Norton noise current giving approximately noiseVoltage across the knee. */
    static double noiseCurrent(double reverseVoltage, double breakdownVoltage,
            double conductance, double noiseVoltage) {
        if (reverseVoltage < breakdownVoltage || !(conductance > 0))
            return 0;
        return conductance * noiseVoltage;
    }

    static double softplus(double x) {
        if (x > 40)
            return x;
        // Below -20, log(1+exp(x)) loses precision because 1+exp(x)
        // rounds toward one.  exp(x) is the accurate asymptote there.
        if (x < -20)
            return Math.exp(x);
        return Math.log(1 + Math.exp(x));
    }

    static double sigmoid(double x) {
        if (x >= 0) {
            double e = Math.exp(-x);
            return 1 / (1 + e);
        }
        double e = Math.exp(x);
        return e / (1 + e);
    }
}
