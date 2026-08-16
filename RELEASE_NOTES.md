# Falstad Circuit Simulator Vactrol DIY synth mod — first public beta

This unofficial CircuitJS fork adds:

- a native four-terminal vactrol (LED/LDR), including editable response and normal snap-grid terminals;
- expanded NPN BJT reverse-avalanche and zener-like behavior, open-base snapback, and transistor-generated noise;
- selectable 2N3904, 2N2222, and 2N2222A presets;
- Audio Output recordings and WAV export up to one minute;
- four supplied DIY synth examples in the live website.

## Windows download

Download the `win-x64.zip`, extract it to a folder, and run the application `.exe`. The ZIP is portable and does not install or change system-wide settings.

This first beta is not Authenticode-signed, so Microsoft Defender SmartScreen may show an **Unknown publisher** warning. Verify the ZIP with `SHA256SUMS.txt` and the GitHub build-provenance attestation. The long-term release plan is to add an organization-validated or extended-validation code-signing certificate and a signed installer when the project obtains one.

## License

Fork modifications are Copyright © 2026 Nerding and Hoarding. The combined fork is distributed under GNU GPL-3.0-or-later. Upstream CircuitJS attribution and license notices are preserved in the download and repository.

These models are approximations for education and experimentation. Verify behavior and component ratings in hardware before relying on a circuit.
