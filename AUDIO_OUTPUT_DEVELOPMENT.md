# One-minute Audio Output

`AudioOutputElm` now supports up to 60 seconds of generated audio.

- Newly placed **Add Audio Output** elements default to 60 seconds.
- The **Duration (s)** edit control has a 0-60 second range.
- Imported text/XML and manually entered values are capped at 60 seconds to
  prevent accidental unbounded browser memory allocation.
- Existing saved Audio Output elements retain their saved duration.  Edit their
  **Duration (s)** value to 60, or place a new Audio Output element.

At the default 8000 Hz sampling rate, one minute contains 480,000 samples.  At
the maximum 48,000 Hz rate, it contains 2,880,000 samples.  Higher sampling
rates therefore require substantially more browser memory and simulation time.

The browser regression test in `browser-tests/audio-output-browser-test.html`
imports a 60-second/8000 Hz element, verifies the 480,000-sample capacity,
checks that XML export/re-import preserves it, verifies the new-element default,
confirms that an oversized imported value is capped before allocation, and
allocates the full 2,880,000-sample one-minute buffer at 48 kHz.
