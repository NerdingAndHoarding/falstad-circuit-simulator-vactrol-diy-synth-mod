package com.lushprojects.circuitjs1.client;

/** Dependency-free checks for the BJT reverse-avalanche knee. */
public final class BjtAvalancheModelTest {
    static final double BV = 6;
    static final double IBV = 10e-6;
    static final double KNEE = 0.05;

    static void near(String name, double actual, double expected, double tolerance) {
        if (Math.abs(actual - expected) > tolerance)
            throw new AssertionError(name + ": got " + actual + ", expected " + expected);
    }

    static void testDataSheetAnchor() {
        near("current at breakdown", BjtAvalancheModel.current(BV, BV, IBV, KNEE),
                IBV, 1e-18);
        if (BjtAvalancheModel.current(5, BV, IBV, KNEE) > 1e-12)
            throw new AssertionError("significant avalanche current below breakdown");
    }

    static void testMonotonicAndStable() {
        double previous = 0;
        for (int millivolts = 0; millivolts <= 8000; millivolts++) {
            double current = BjtAvalancheModel.current(millivolts / 1000.0,
                    BV, IBV, KNEE);
            if (current < previous)
                throw new AssertionError("avalanche curve is not monotonic");
            previous = current;
        }
        double highSlope = BjtAvalancheModel.conductance(20, BV, IBV, KNEE);
        near("bounded high-voltage slope", highSlope,
                IBV / (KNEE * Math.log(2)), 1e-15);
    }

    static void testSyntheticNoiseGate() {
        double conductance = BjtAvalancheModel.conductance(BV, BV, IBV, KNEE);
        near("noise disabled below breakdown",
                BjtAvalancheModel.noiseCurrent(BV - 1e-6, BV, conductance, 0.02),
                0, 0);
        near("equivalent noise voltage at breakdown",
                BjtAvalancheModel.noiseCurrent(BV, BV, conductance, 0.02) / conductance,
                0.02, 1e-15);
    }

    static void testSnapbackBranches() {
        near("pre-snapback data-sheet anchor",
                BjtAvalancheModel.preSnapbackCurrent(BV, BV, IBV, KNEE),
                IBV, 1e-18);
        near("pre-snapback plateau",
                BjtAvalancheModel.preSnapbackCurrent(7.6, BV, IBV, KNEE),
                2 * IBV, 1e-16);

        double sustain = 6.4;
        double onResistance = 50;
        double current = BjtAvalancheModel.snapbackCurrent(6.5, sustain,
                onResistance, KNEE);
        double conductance = BjtAvalancheModel.snapbackConductance(6.5,
                sustain, onResistance, KNEE);
        if (!(current > 1.9e-3 && current < 2.2e-3))
            throw new AssertionError("unexpected snapback on-current: " + current);
        if (!(conductance > 0 && conductance <= 1 / onResistance))
            throw new AssertionError("invalid snapback conductance: " + conductance);
        if (!(BjtAvalancheModel.snapbackCurrent(6.0, sustain,
                onResistance, KNEE) < 1e-6))
            throw new AssertionError("snapback branch did not release below sustain voltage");
    }

    public static void main(String[] args) {
        testDataSheetAnchor();
        testMonotonicAndStable();
        testSyntheticNoiseGate();
        testSnapbackBranches();
        System.out.println("BJT avalanche model tests passed");
        System.out.printf("At %.3f V: %.3f uA, dynamic resistance %.1f ohm%n",
                BV,
                BjtAvalancheModel.current(BV, BV, IBV, KNEE) * 1e6,
                1 / BjtAvalancheModel.conductance(BV, BV, IBV, KNEE));
    }
}
