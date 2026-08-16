# Fork modifications

Copyright © 2026 Nerding and Hoarding. Licensed under GPL-3.0-or-later.

This fork is based on CircuitJS1 release 4.1.4, upstream commit `c0b264e462fb8935c09b0e2a4dfa884debbde6b5`.

## Native vactrol

- Adds a new `VactrolElm` and independent `VactrolModel`; it does not derive from or edit an existing resistor, photoresistor, optocoupler, or composite element.
- Uses four electrically isolated terminals aligned to CircuitJS's normal 16-pixel snap grid.
- Models an LED driving an LDR with editable dark resistance, resistance/current curve, minimum resistance, and asymmetric response times.
- Adds text/XML serialization, drawing, editing, menu registration, and regression tests.

## NPN reverse avalanche and noise

- Adds reverse base-emitter and base-collector junction avalanche stamping.
- Adds stateful open-base reverse-C-E snapback so relaxation oscillators can strike and release.
- Generates synthetic noise inside an avalanching transistor, based on CircuitJS's existing noise-source random process; no separate noise component is inserted.
- Adds selectable 2N3904, 2N2222, and 2N2222A presets based on published minimum breakdown ratings.

## One-minute audio

- Raises the Audio Output duration limit to 60 seconds and makes 60 seconds the default for new elements.
- Caps imported and edited durations before allocating memory.
- Preserves the duration through text and XML serialization.

## Distribution

- Adds a four-simulator GitHub Pages showcase containing the supplied reverse-avalanche oscillator, analog noise generator, vactrol VCA, and vactrol VCF.
- Updates the desktop wrapper to a pinned Electron release with sandboxing, context isolation, disabled renderer Node.js integration, narrow IPC file operations, and reproducible Windows packaging.
- Adds CI builds, public release packaging, checksums, and build provenance.

Detailed implementation notes and test results are in `VACTROL_DEVELOPMENT.md`, `BJT_AVALANCHE_DEVELOPMENT.md`, and `AUDIO_OUTPUT_DEVELOPMENT.md`.
