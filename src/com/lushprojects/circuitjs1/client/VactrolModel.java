/*
 * Copyright (C) 2026 Nerding and Hoarding
 *
 * This file is part of CircuitJS1.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.lushprojects.circuitjs1.client;

/**
 * Electrical-to-optical transfer model shared by {@link VactrolElm} and its
 * model tests.  Keeping this free of GWT dependencies makes the behavior easy
 * to verify without running the user interface.
 */
final class VactrolModel {
    private VactrolModel() {}

    static double targetResistance(double ledCurrent, double darkResistance,
            double resistanceAt1mA, double exponent, double minimumResistance) {
        if (!(ledCurrent > 0))
            return darkResistance;

        double currentInMilliAmps = ledCurrent * 1000;
        double resistance = resistanceAt1mA * Math.pow(currentInMilliAmps, -exponent);
        if (Double.isNaN(resistance) || Double.isInfinite(resistance) ||
                resistance > darkResistance)
            return darkResistance;
        if (resistance < minimumResistance)
            return minimumResistance;
        return resistance;
    }

    static double targetConductance(double ledCurrent, double darkResistance,
            double resistanceAt1mA, double exponent, double minimumResistance) {
        return 1 / targetResistance(ledCurrent, darkResistance,
                resistanceAt1mA, exponent, minimumResistance);
    }

    /** Advance a first-order conductance state by one simulation time step. */
    static double advanceConductance(double conductance, double targetConductance,
            double timeStep, double turnOnTime, double turnOffTime) {
        double timeConstant = targetConductance > conductance ? turnOnTime : turnOffTime;
        if (!(timeConstant > 0) || !(timeStep > 0))
            return targetConductance;

        // Exact solution of dG/dt = (Gtarget-G)/tau.  Unlike Euler integration,
        // this remains stable when CircuitJS temporarily increases its timestep.
        double amount = 1 - Math.exp(-timeStep / timeConstant);
        return conductance + (targetConductance - conductance) * amount;
    }
}
