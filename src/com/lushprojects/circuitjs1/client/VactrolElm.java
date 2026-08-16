/*
 * Copyright (C) 2026 Nerding and Hoarding
 *
 * This file is part of CircuitJS1.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.lushprojects.circuitjs1.client;

import com.google.gwt.xml.client.Document;
import com.google.gwt.xml.client.Element;
import com.lushprojects.circuitjs1.client.util.Locale;

/**
 * Four-terminal resistive optoisolator (LED + light-dependent resistor).
 *
 * This is a native CircuitJS element, not a modified resistor, photoresistor,
 * optocoupler, or composite element.  Pins 0/1 are the LED anode/cathode and
 * pins 2/3 are the electrically isolated resistor terminals.
 */
public class VactrolElm extends CircuitElm {
    // Unused private-range dump id chosen away from CircuitJS's current sequence.
    static final int DUMP_TYPE = 391;

    // All four connection posts must remain on CircuitJS's normal 16-pixel
    // snap grid.  A 32-pixel offset is also valid when the 8-pixel small grid
    // option is enabled.
    static final int POST_OFFSET = 32;

    // VTL5C3-like defaults.  The LED model is fitted to 1.65 V at 20 mA and
    // includes the data-sheet 3 V reverse breakdown voltage.
    static final DiodeModel INPUT_LED_MODEL =
            new DiodeModel(3.203535273232067e-9, 0, 4.077, 3.0, "vactrol LED");

    double darkResistance;
    double resistanceAt1mA;
    double responseExponent;
    double minimumResistance;
    double turnOnTime;
    double turnOffTime;

    double cellConductance;
    double resistance;
    double ledCurrent;
    double resistorCurrent;
    double ledCurCount;
    double resistorCurCount;

    Diode inputDiode;

    Point posts[];
    Point bodyCorners[];
    Point ledTop, ledBottom, ldrTop, ldrBottom;
    Point diodeBase1, diodeBase2, diodeTip;
    Point cathode1, cathode2;
    Point resistorPoints[];
    Point lightArrowStart[], lightArrowEnd[];

    public VactrolElm(int xx, int yy) {
        super(xx, yy);
        setDefaults();
        setupModel();
        noDiagonal = true;
    }

    public VactrolElm(int xa, int ya, int xb, int yb, int f, StringTokenizer st) {
        super(xa, ya, xb, yb, f);
        setDefaults();
        try {
            darkResistance = Double.parseDouble(st.nextToken());
            resistanceAt1mA = Double.parseDouble(st.nextToken());
            responseExponent = Double.parseDouble(st.nextToken());
            minimumResistance = Double.parseDouble(st.nextToken());
            turnOnTime = Double.parseDouble(st.nextToken());
            turnOffTime = Double.parseDouble(st.nextToken());
            cellConductance = Double.parseDouble(st.nextToken());
        } catch (Exception e) {
            // Missing trailing fields retain defaults for forward compatibility.
        }
        sanitizeState();
        setupModel();
        noDiagonal = true;
    }

    void setDefaults() {
        darkResistance = 10e6;
        resistanceAt1mA = 30e3;
        responseExponent = 0.8;
        minimumResistance = 1.5e3;
        turnOnTime = 2.5e-3;

        // The data sheet specifies 35 ms from 40 mA drive to 100 kohm,
        // rather than a time constant.  8.4 ms produces that decay in the
        // conductance-domain first-order model used here.
        turnOffTime = 8.403422185645153e-3;
        cellConductance = 1 / darkResistance;
        resistance = darkResistance;
    }

    void setupModel() {
        inputDiode = new Diode(sim);
        inputDiode.setup(INPUT_LED_MODEL);
        resistance = 1 / cellConductance;
    }

    void sanitizeState() {
        if (!(darkResistance > 0))
            darkResistance = 10e6;
        if (!(minimumResistance > 0) || minimumResistance > darkResistance)
            minimumResistance = Math.min(1.5e3, darkResistance);
        if (!(resistanceAt1mA > 0))
            resistanceAt1mA = 30e3;
        if (!(responseExponent > 0))
            responseExponent = 0.8;
        if (!(turnOnTime > 0))
            turnOnTime = 2.5e-3;
        if (!(turnOffTime > 0))
            turnOffTime = 8.403422185645153e-3;

        double darkConductance = 1 / darkResistance;
        double maximumConductance = 1 / minimumResistance;
        if (Double.isNaN(cellConductance) || Double.isInfinite(cellConductance) ||
                cellConductance < darkConductance)
            cellConductance = darkConductance;
        if (cellConductance > maximumConductance)
            cellConductance = maximumConductance;
        resistance = 1 / cellConductance;
    }

    int getDumpType() { return DUMP_TYPE; }
    int getPostCount() { return 4; }
    int getDragLength() { return 112; }
    boolean nonLinear() { return true; }
    boolean canViewInScope() { return false; }

    String dump() {
        return super.dump() + " " + darkResistance + " " + resistanceAt1mA +
                " " + responseExponent + " " + minimumResistance + " " +
                turnOnTime + " " + turnOffTime + " " + cellConductance;
    }

    void dumpXml(Document doc, Element elem) {
        super.dumpXml(doc, elem);
        XMLSerializer.dumpAttr(elem, "dr", darkResistance);
        XMLSerializer.dumpAttr(elem, "r1", resistanceAt1mA);
        XMLSerializer.dumpAttr(elem, "ex", responseExponent);
        XMLSerializer.dumpAttr(elem, "mr", minimumResistance);
        XMLSerializer.dumpAttr(elem, "tn", turnOnTime);
        XMLSerializer.dumpAttr(elem, "tf", turnOffTime);
    }

    void dumpXmlState(Document doc, Element elem) {
        XMLSerializer.dumpAttr(elem, "cg", cellConductance);
    }

    void undumpXml(XMLDeserializer xml) {
        super.undumpXml(xml);
        darkResistance = xml.parseDoubleAttr("dr", darkResistance);
        resistanceAt1mA = xml.parseDoubleAttr("r1", resistanceAt1mA);
        responseExponent = xml.parseDoubleAttr("ex", responseExponent);
        minimumResistance = xml.parseDoubleAttr("mr", minimumResistance);
        turnOnTime = xml.parseDoubleAttr("tn", turnOnTime);
        turnOffTime = xml.parseDoubleAttr("tf", turnOffTime);
        cellConductance = xml.parseDoubleAttr("cg", cellConductance);
        sanitizeState();
        setupModel();
    }

    Point getPost(int n) {
        if (posts == null)
            return super.getPost(n);
        return posts[n];
    }

    void setPoints() {
        super.setPoints();
        if (dn == 0)
            return;

        posts = newPointArray(4);
        interpPoint2(point1, point2, posts[0], posts[1], 0, POST_OFFSET);
        interpPoint2(point1, point2, posts[2], posts[3], 1, POST_OFFSET);

        bodyCorners = newPointArray(4);
        bodyCorners[0] = interpPoint(point1, point2, .18, 20);
        bodyCorners[1] = interpPoint(point1, point2, .82, 20);
        bodyCorners[2] = interpPoint(point1, point2, .82, -20);
        bodyCorners[3] = interpPoint(point1, point2, .18, -20);

        ledTop = interpPoint(point1, point2, .36, 11);
        ledBottom = interpPoint(point1, point2, .36, -11);
        ldrTop = interpPoint(point1, point2, .65, 13);
        ldrBottom = interpPoint(point1, point2, .65, -13);

        diodeBase1 = new Point();
        diodeBase2 = new Point();
        interpPoint2(ledTop, ledBottom, diodeBase1, diodeBase2, .40, 6);
        diodeTip = interpPoint(ledTop, ledBottom, .63);
        cathode1 = new Point();
        cathode2 = new Point();
        interpPoint2(ledTop, ledBottom, cathode1, cathode2, .70, 7);

        int segments = 8;
        resistorPoints = newPointArray(segments + 1);
        for (int i = 0; i <= segments; i++) {
            double side = (i == 0 || i == segments) ? 0 : ((i & 1) == 0 ? -4 : 4);
            resistorPoints[i] = interpPoint(ldrTop, ldrBottom,
                    ((double) i) / segments, side);
        }

        lightArrowStart = newPointArray(2);
        lightArrowEnd = newPointArray(2);
        lightArrowStart[0] = interpPoint(point1, point2, .45, 5);
        lightArrowEnd[0] = interpPoint(point1, point2, .56, 5);
        lightArrowStart[1] = interpPoint(point1, point2, .45, -5);
        lightArrowEnd[1] = interpPoint(point1, point2, .56, -5);
    }

    void draw(Graphics g) {
        if (posts == null)
            return;

        setBbox(point1, point2, POST_OFFSET + 4);

        // Four isolated terminal leads.
        setVoltageColor(g, volts[0]);
        drawThickLine(g, posts[0], ledTop);
        setVoltageColor(g, volts[1]);
        drawThickLine(g, posts[1], ledBottom);
        setVoltageColor(g, volts[2]);
        drawThickLine(g, posts[2], ldrTop);
        setVoltageColor(g, volts[3]);
        drawThickLine(g, posts[3], ldrBottom);

        // LED input symbol.
        setVoltageColor(g, (volts[0] + volts[1]) * .5);
        Polygon diodeBody = createPolygon(diodeBase1, diodeBase2, diodeTip);
        g.fillPolygon(diodeBody);
        drawThickLine(g, cathode1, cathode2);

        // Symmetrical LDR output symbol.
        for (int i = 0; i < resistorPoints.length - 1; i++) {
            double v = volts[2] + (volts[3] - volts[2]) * i /
                    (resistorPoints.length - 1);
            setVoltageColor(g, v);
            drawThickLine(g, resistorPoints[i], resistorPoints[i + 1]);
        }

        // Optical coupling arrows brighten with forward LED current.
        double brightness = Math.max(0, Math.min(1, ledCurrent / .04));
        g.setColor(new Color(150 + (int) (105 * brightness),
                80 + (int) (80 * brightness), 20));
        for (int i = 0; i != 2; i++) {
            drawThickLine(g, lightArrowStart[i], lightArrowEnd[i], 2);
            g.fillPolygon(calcArrow(lightArrowStart[i], lightArrowEnd[i], 5, 3));
        }

        g.setColor(needsHighlight() ? selectColor : lightGrayColor);
        Polygon body = createPolygon(bodyCorners);
        drawThickPolygon(g, body);

        ledCurCount = updateDotCount(ledCurrent, ledCurCount);
        resistorCurCount = updateDotCount(resistorCurrent, resistorCurCount);
        if (!isCreating()) {
            drawDots(g, posts[0], ledTop, ledCurCount);
            drawDots(g, ledBottom, posts[1], ledCurCount);
            drawDots(g, posts[2], ldrTop, resistorCurCount);
            drawDots(g, ldrBottom, posts[3], resistorCurCount);
        }

        if (showValues())
            drawValues(g, getShortUnitText(resistance, Locale.ohmString), 32);
        drawPosts(g);
    }

    void reset() {
        super.reset();
        inputDiode.reset();
        ledCurrent = resistorCurrent = ledCurCount = resistorCurCount = 0;
        cellConductance = 1 / darkResistance;
        resistance = darkResistance;
    }

    void stamp() {
        inputDiode.stamp(nodes[0], nodes[1]);
        sim.stampNonLinear(nodes[2]);
        sim.stampNonLinear(nodes[3]);
    }

    void startIteration() {
        double targetConductance = VactrolModel.targetConductance(
                Math.max(0, ledCurrent), darkResistance, resistanceAt1mA,
                responseExponent, minimumResistance);
        cellConductance = VactrolModel.advanceConductance(cellConductance,
                targetConductance, sim.timeStep, turnOnTime, turnOffTime);
        resistance = 1 / cellConductance;
    }

    void doStep() {
        inputDiode.doStep(volts[0] - volts[1]);
        sim.stampConductance(nodes[2], nodes[3], cellConductance);
    }

    void calculateCurrent() {
        if (inputDiode != null)
            ledCurrent = inputDiode.calculateCurrent(volts[0] - volts[1]);
        resistorCurrent = (volts[2] - volts[3]) * cellConductance;
        current = resistorCurrent;
    }

    double getVoltageDiff() { return volts[2] - volts[3]; }
    double getPower() {
        return (volts[0] - volts[1]) * ledCurrent +
                (volts[2] - volts[3]) * resistorCurrent;
    }

    double getCurrentIntoNode(int n) {
        if (n == 0)
            return -ledCurrent;
        if (n == 1)
            return ledCurrent;
        if (n == 2)
            return -resistorCurrent;
        return resistorCurrent;
    }

    boolean getConnection(int n1, int n2) {
        return (n1 < 2 && n2 < 2) || (n1 >= 2 && n2 >= 2);
    }

    String getElmType() { return "vactrol"; }

    void getInfo(String arr[]) {
        arr[0] = "vactrol (resistive optoisolator)";
        arr[1] = "LED I = " + getCurrentText(ledCurrent);
        arr[2] = "LED V = " + getVoltageText(volts[0] - volts[1]);
        arr[3] = "LDR R = " + getUnitText(resistance, Locale.ohmString);
        arr[4] = "LDR I = " + getCurrentText(resistorCurrent);
        arr[5] = "LDR V = " + getVoltageText(volts[2] - volts[3]);
        arr[6] = "P = " + getUnitText(getPower(), "W");
    }

    public EditInfo getEditInfo(int n) {
        if (n == 0)
            return new EditInfo("Dark Resistance (ohms)", darkResistance).setPositive();
        if (n == 1)
            return new EditInfo("Resistance at 1 mA (ohms)", resistanceAt1mA).setPositive();
        if (n == 2)
            return new EditInfo("Current/Resistance Exponent", responseExponent)
                    .setDimensionless().setPositive();
        if (n == 3)
            return new EditInfo("Minimum Resistance (ohms)", minimumResistance).setPositive();
        if (n == 4)
            return new EditInfo("Turn-On Time Constant (s)", turnOnTime).setPositive();
        if (n == 5)
            return new EditInfo("Turn-Off Time Constant (s)", turnOffTime).setPositive();
        return null;
    }

    public void setEditValue(int n, EditInfo ei) {
        if (!(ei.value > 0))
            return;
        if (n == 0 && ei.value >= minimumResistance)
            darkResistance = ei.value;
        if (n == 1)
            resistanceAt1mA = ei.value;
        if (n == 2)
            responseExponent = ei.value;
        if (n == 3 && ei.value <= darkResistance)
            minimumResistance = ei.value;
        if (n == 4)
            turnOnTime = ei.value;
        if (n == 5)
            turnOffTime = ei.value;
        sanitizeState();
        app.analyzeFlag = true;
    }
}
