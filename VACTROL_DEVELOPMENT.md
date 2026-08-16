# Native CircuitJS vactrol

This branch adds a new four-terminal CircuitJS element named **Vactrol
(LED/LDR)**.  It is a native element written from scratch; it does not extend,
edit, or wrap CircuitJS's resistor, photoresistor, optocoupler, or composite
elements.

## Where to find it

Open **Draw > Add Active Building Blocks > Add Vactrol (LED/LDR)**.  Draw it
from left to right:

- upper/lower pins on the left: LED anode and cathode;
- upper/lower pins on the right: isolated LDR terminals.

Always put a current-limiting resistor in series with the LED input.  Select the
component and choose **Edit** to set dark resistance, resistance at 1 mA,
current/resistance exponent, minimum resistance, turn-on time, and turn-off
time.

The ready-to-import example is `examples/vactrol-demo.txt`.

## Model

The default transfer curve is a compact VTL5C3-like approximation:

```text
Rtarget = clamp(30 kohm * (ILED / 1 mA)^(-0.8), 1.5 kohm, 10 Mohm)
```

Its nominal checkpoints are:

| LED current | Static LDR resistance |
| ---: | ---: |
| 0 | 10 Mohm |
| 1 mA | 30 kohm |
| 10 mA | 4.75 kohm |
| 40 mA | 1.57 kohm |

The stored state is conductance rather than resistance.  It follows the target
with an exact first-order update, so the model cannot numerically overshoot
when CircuitJS changes its timestep.  The default rise constant is 2.5 ms.  The
8.403 ms decay constant is calibrated to reach approximately 100 kohm 35 ms
after removing a 40 mA input.  Rise and decay are deliberately asymmetric,
matching real resistive optoisolators better than an instantaneous controlled
resistor.

The LED uses its own nonlinear diode model, fitted to about 1.65 V at 20 mA and
3 V reverse breakdown.  The LED and LDR matrices are electrically isolated;
only the optical conductance state couples them.

These defaults are an engineering approximation, not a manufacturer SPICE
model.  Unit tolerance, temperature coefficient, light-history effects,
maximum ratings, the approximately 5 pF output capacitance, and small
input/output stray capacitance are not simulated.  All primary transfer and
timing values are editable so a measured part can be fitted.

## How a new CircuitJS component is added

CircuitJS uses one Java/GWT source tree for the browser simulator.  Its desktop
application is Electron loading that compiled web tree from `resources/app/war`.
Consequently, one new Java element supports both targets.

The new implementation consists of:

- `VactrolElm.java`: geometry, drawing, four posts, diode stamping, isolated
  output conductance stamping, serialization, edit fields, and information;
- `VactrolModel.java`: dependency-free transfer and time-domain behavior;
- one menu entry in `Menus.java`, which lets CircuitJS's generated
  `ElementFactory` register the new class and its unique dump type, 391.

No existing electrical component class was changed.  The only unrelated source
adjustment is a cross-platform final-file check in `build.gradle`, allowing the
upstream `makeSite` task to finish on Windows without the Unix `ls` command.

For another new element, the important CircuitJS contracts are:

1. Derive a new class directly or indirectly from `CircuitElm`, with draw and
   text-import constructors.
2. Allocate an unused dump type and implement `getDumpType()`.
3. Define posts, geometry, drawing, matrix stamping, current calculation,
   connectivity, serialization, and editable parameters appropriate to the
   model.
4. Add the class name to a menu.  The current build scans those menu entries to
   generate `ElementFactory` registrations.
5. Compile all GWT permutations, then test numerical behavior, text/XML
   round-trips, browser execution, and the packaged desktop runtime.

The upstream explanation is in
[INTERNALS.md](https://github.com/pfalstad/circuitjs1/blob/master/INTERNALS.md),
especially **Adding New Elements** and the modified nodal analysis sections.

## Build and run

CircuitJS currently builds with Java 8 and the checked-in Gradle wrapper.  This
development copy uses a portable Eclipse Temurin JDK 8 under `.tools`; nothing
was installed system-wide.  To reproduce with any JDK 8:

```powershell
$env:JAVA_HOME = 'C:\path\to\jdk8'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat makeSite --no-daemon --console plain
```

Serve the generated `site` directory over HTTP and open `circuitjs.html` for
the browser version.  For the desktop version, copy an official CircuitJS
Electron directory to a new folder, then copy the contents of `site` into that
copy's `resources/app/war` directory.  Keeping a separate directory prevents an
upstream/original installation from being overwritten.

The already packaged desktop result is in the sibling directory
`CircuitJS1-Vactrol-Desktop`; launch `circuitjs1.exe` there.

## Verification performed

- Pure model tests verify the 0/1/10/40 mA curve, monotonicity, the 63% rise
  definition, the 35 ms decay point, and coarse-timestep stability.
- Full GWT compilation succeeds in all five browser permutations and generates
  `VactrolElm` in `ElementFactory`.
- Browser integration creates the element from dump type 391, verifies four
  16-pixel-grid-aligned terminals, runs two electrically isolated circuits,
  measures 1.57 kohm at
  approximately 40 mA and 99.5 kohm 35 ms after turn-off, and round-trips both
  text and XML formats.
- The packaged Electron desktop app was launched headlessly and independently
  verified to instantiate `VactrolElm`, report four posts, and export it.

Run the dependency-free model test after compiling its two files with `javac`.
Run `browser-tests/vactrol-browser-test.html` through a local web server and a
browser for the full integration test.  `browser-tests/desktop-cdp-test.mjs`
probes a desktop instance started with a Chromium remote-debugging port.

## Research sources

- [CircuitJS1 source and build instructions](https://github.com/pfalstad/circuitjs1)
- [CircuitJS internals and new-element guide](https://github.com/pfalstad/circuitjs1/blob/master/INTERNALS.md)
- [CircuitJS JavaScript interface](https://www.falstad.com/circuit/doc/js-interface.html)
- [PerkinElmer optoelectronics/Vactrol catalogue](https://ka-electronics.com/images/pdf/Perkin_Elmer_Photocell_Vactrol_Catalog.pdf)

The catalogue's VTL5C3 data and application notes informed the default anchor
points and asymmetric response.  In particular, the catalogue specifies dark
resistance measurement after dark adaptation, off resistance ten seconds after
input removal, conductance rise at 63%, significant response dependence on
drive level, and broad device-to-device matching limits.  Those caveats are why
the component exposes model parameters instead of claiming an exact universal
vactrol curve.
