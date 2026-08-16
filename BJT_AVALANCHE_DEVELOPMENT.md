# NPN BJT reverse avalanche and noise

CircuitJS's transistor model now includes reverse B-E and B-C junction
avalanche.  The transistor itself generates synthetic noise while its B-E
junction is reverse-avalanched; no separate `NoiseElm` is inserted into the
circuit.

## Selectable presets

Select an NPN transistor, choose **Edit**, and use the **Model** list:

| Preset | V(BR)EBO | V(BR)CBO | V(BR)CEO rating | Suggested beta |
| --- | ---: | ---: | ---: | ---: |
| 2N3904 | 6 V at 10 uA | 60 V at 10 uA | 40 V at 1 mA | 200 |
| 2N2222 | 5 V at 10 uA | 60 V at 10 uA | 30 V at 10 mA | 200 |
| 2N2222A | 6 V at 10 uA | 75 V at 10 uA | 40 V at 10 mA | 200 |

Selecting a preset applies its suggested beta.  The transistor's normal
**Beta/hFE** field remains editable because production-device gain spans a
large range and depends strongly on collector current.

The default and `spice-default` models also receive a generic 6 V B-E and 60 V
B-C avalanche model.  Internal transistor models used inside packaged IC
macromodels retain avalanche disabled unless explicitly configured.

## Electrical model

Each reverse junction uses a smooth soft-knee current:

```text
Iavalanche = IBV / ln(2) * softplus((Vreverse - BV) / Vknee)
```

This gives exactly the data-sheet test current `IBV` at the stated minimum
breakdown voltage `BV`.  Far below breakdown the current becomes negligible;
above the knee it approaches a bounded linear slope instead of an unbounded
exponential.  The bounded slope is important for CircuitJS convergence when a
user accidentally drives a junction far beyond its rating.

The default knee width is 50 mV.  At 6 V and 10 uA, its differential resistance
is approximately 6.93 kohm.  The model is linearized and stamped directly into
the transistor's modified-nodal-analysis matrix, with avalanche current included
in base, collector, emitter, power, scope, and information-panel values.

The model represents the two physical PN-junction breakdowns, V(BR)EBO and
V(BR)CBO.  V(BR)CEO is retained as an important data-sheet rating but is not
implemented as an independent fixed C-E zener: collector-emitter breakdown
depends on base termination and avalanche multiplication.

## Open-base reverse C-E snapback

A reverse-avalanche oscillator needs negative resistance and memory, not just a
monotonic zener knee.  With the emitter positive, collector negative, and base
open, B-E avalanche feeds the forward-biased B-C junction.  Regenerative
avalanche then makes the device jump from a high-voltage, low-current state to
a lower-voltage conducting state.  It releases only after current falls below
the holding current.

The implementation follows CircuitJS's stateful DIAC and spark-gap pattern:

- direct reverse B-E, where B-C is not forward-biased, keeps the ordinary
  monotonic data-sheet zener/noise curve;
- open-base reverse C-E snapback is enabled only while B-C is forward-biased;
- the off branch stays low-current until the empirical strike threshold, which
  prevents a false stable load-line clamp;
- after strike, a smooth voltage-offset resistance holds the B-E branch near
  its sustain voltage;
- the state returns to off below the holding current or if B-C ceases to be
  forward-biased.

Built-in empirical defaults are:

| Preset | B-E strike | B-E sustain | Holding current | On resistance |
| --- | ---: | ---: | ---: | ---: |
| 2N2222 / 2N2222A | 7.6 V | 6.4 V | 1 mA | 50 ohm |
| 2N3904 | 7.8 V | 6.5 V | 1 mA | 50 ohm |

The observable reverse E-C firing voltage is higher than the B-E strike by the
forward B-C junction voltage.  These are nominal behavioral values, not
manufacturer-guaranteed limits; real samples vary substantially.  A copied
transistor model exposes **B-E Snapback Strike Voltage**, **B-E Snapback Sustain
Voltage**, **B-E Snapback Holding Current**, and **B-E Snapback On Resistance**
for adjustment.

## Synthetic avalanche noise

The preset noise is a uniform random equivalent voltage of +/-20 mV.  It uses
the same `app.random.nextDouble()` source and once-per-timestep update pattern
as CircuitJS's existing Noise source.  The transistor converts it to an
internal Norton current using the B-E avalanche differential conductance.

Noise is:

- generated only inside the transistor;
- zero below the B-E breakdown threshold;
- disabled during DC analysis;
- active only for B-E reverse avalanche, the common transistor-zener noise
  configuration;
- editable in a copied/custom transistor model through **Synthetic B-E
  Avalanche Noise Peak (V)**.

This is intentionally a useful audible/visible synthetic source, not a physical
shot-noise, temperature, bandwidth, or damage model.  Real avalanche amplitude
varies strongly between individual transistors and operating currents.  Reverse
B-E avalanche can also degrade a real transistor; the simulation does not model
damage or ageing.

## Verification

- Dependency-free tests verify the 6 V/10 uA data-sheet anchor, negligible
  pre-breakdown current, monotonicity, bounded high-voltage slope, and exact
  noise gating.
- Full GWT compilation succeeds in all five browser permutations.
- Browser integration verifies all selectable presets and export preservation.
- At 5 V reverse B-E bias, measured noise is zero.
- At 8 V through 100 kohm, the 2N3904 junction clamps at an average 6.052 V and
  produces approximately 42.2 mV peak-to-peak synthetic noise.
- Isolated B-C fixtures measure approximately 60 V for 2N3904 and 2N2222,
  and 75 V for 2N2222A.
- The non-A 2N2222 B-E fixture clamps at approximately 5.04 V, independently
  verifying its lower 5 V data-sheet anchor.
- The user's exact 9 V, 10 uF, 2N2222A saved oscillator repeatedly triggers and
  releases.  The automated browser run measured six state transitions, a 3.20
  to 8.01 V reverse E-C swing, about 0.39 mA peak LED current, and roughly 0.9 s
  between avalanche firings.

The importable `examples/bjt-avalanche-noise.txt` circuit includes a reverse
2N3904, 8 V bias through 100 kohm, and a 60-second Audio Output.  Run the
simulation, then use **Play Audio** to hear the generated noise.

## Manufacturer sources

- [onsemi 2N3904 data sheet](https://www.onsemi.com/pdf/datasheet/2n3904-d.pdf)
- [Central Semiconductor 2N2222 data sheet](https://my.centralsemi.com/datasheets/2N2221.PDF)
- [onsemi P2N2222A data sheet](https://www.onsemi.com/download/data-sheet/pdf/p2n2222a-d.pdf)
- [STMicroelectronics 2N2222A data sheet](https://www.st.com/resource/en/datasheet/2n2222a.pdf)
- [LCA reverse-avalanche measurements and negative-resistance explanation](https://lcamtuf.substack.com/p/cursed-circuits-6-reverse-avalanche)
- [EDN 2N3904 reverse-avalanche oscillator measurements](https://www.edn.com/unusual-2n3904-transistor-circuit/)

The voltage and test-current anchors come directly from the manufacturers'
off-characteristics tables.  The strike/sustain values are behavioral
approximations informed by published bench measurements because ordinary BJT
data sheets do not characterize the negative-resistance region.  Capacitance,
transit-time, and nominal forward parameters are compact-model approximations
and should not be treated as guaranteed production limits.
