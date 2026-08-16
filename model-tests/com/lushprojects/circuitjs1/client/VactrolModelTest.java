package com.lushprojects.circuitjs1.client;

/** Dependency-free behavioral checks for the vactrol transfer model. */
public final class VactrolModelTest {
    static final double DARK_R = 10e6;
    static final double R_AT_1_MA = 30e3;
    static final double EXPONENT = 0.8;
    static final double MIN_R = 1.5e3;
    static final double TURN_ON = 2.5e-3;
    static final double TURN_OFF = 8.403422185645153e-3;

    static void near(String name, double actual, double expected, double relativeTolerance) {
        double error = Math.abs(actual - expected);
        double tolerance = Math.abs(expected) * relativeTolerance;
        if (error > tolerance)
            throw new AssertionError(name + ": got " + actual + ", expected " + expected +
                    " +/- " + tolerance);
    }

    static double resistance(double current) {
        return VactrolModel.targetResistance(current, DARK_R, R_AT_1_MA,
                EXPONENT, MIN_R);
    }

    static void testTransferCurve() {
        near("dark", resistance(0), 10e6, 1e-12);
        near("1 mA", resistance(.001), 30e3, 1e-12);
        near("10 mA data-sheet anchor", resistance(.010), 5e3, .06);
        near("40 mA data-sheet anchor", resistance(.040), 1.5e3, .06);

        double previous = resistance(0);
        for (int microAmps = 1; microAmps <= 40000; microAmps += 13) {
            double currentResistance = resistance(microAmps * 1e-6);
            if (currentResistance > previous)
                throw new AssertionError("transfer curve is not monotonic at " + microAmps + " uA");
            previous = currentResistance;
        }
    }

    static void testTurnOnDefinition() {
        double darkG = 1 / DARK_R;
        double targetG = 1 / resistance(.040);
        double actual = VactrolModel.advanceConductance(darkG, targetG,
                TURN_ON, TURN_ON, TURN_OFF);
        double expected = darkG + (targetG - darkG) * (1 - 1 / Math.E);
        near("63% conductance turn-on", actual, expected, 1e-12);
    }

    static void testDataSheetDecay() {
        double darkG = 1 / DARK_R;
        double onG = 1 / resistance(.040);
        double after35ms = VactrolModel.advanceConductance(onG, darkG,
                .035, TURN_ON, TURN_OFF);
        near("35 ms decay to 100 kohm", 1 / after35ms, 100e3, 1e-12);
    }

    static void testLargeTimeStepStability() {
        double darkG = 1 / DARK_R;
        double onG = 1 / resistance(.040);
        double result = VactrolModel.advanceConductance(darkG, onG,
                1, TURN_ON, TURN_OFF);
        if (result < darkG || result > onG)
            throw new AssertionError("exact integration overshot with a coarse timestep");
    }

    public static void main(String[] args) {
        testTransferCurve();
        testTurnOnDefinition();
        testDataSheetDecay();
        testLargeTimeStepStability();

        System.out.println("Vactrol model tests passed");
        System.out.println("LED current     Static LDR resistance");
        double currents[] = { 0, .000001, .00001, .0001, .001, .005, .010, .020, .040 };
        for (double current : currents)
            System.out.printf("%10.3f mA  %14.3f ohm%n", current * 1000, resistance(current));
    }
}
