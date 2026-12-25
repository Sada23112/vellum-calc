# Vellum Calc

An ultra-lightweight, zero-permission glassmorphism calculator for Android — combining everyday clarity, **offline unit conversion**, **bill splitting**, and **JEE-grade scientific calculation** inside the shared **Vellum** design system.

- **Stack:** Pure native Kotlin + Android Views (`core-ktx` + `recyclerview` only — zero math libs, zero ads, zero internet permission)
- **Target:** Android 9+ (`minSdk 28`, `targetSdk 36`), tuned for smooth 60/90 Hz performance on 4 GB RAM devices

## Features

- **Calc + Convert Studio (`Calc` | `Units` | `Split`):**
  - Clean frosted keypad with live expression preview, tabular numerals, haptic tap feedback, and an offline `INR → USD` secondary preview chip (tap to customize rate).
  - Toggle **`Sci`** for a compact 2-row JEE scientific strip: `DEG`/`RAD`, `2nd` (`sin⁻¹`, `cos⁻¹`, `tan⁻¹`, `eˣ`, `10ˣ`, `∛`, `x²`, `1/x`), `(`, `)`, `xʸ`, `n!`, `π`, `e`, `×10ⁿ` (`E` notation), and **`Ans`**.
  - **`Const` Sheet:** 16 curated JEE Physics & Chemistry constants (`c`, `g`, `h`, `ħ`, `Nₐ`, `R`, `kB`, `e`, `G`, `ε₀`, `kₑ`, `mₑ`, `mₚ`, `F`, `σ`) — tap any constant to insert directly.
  - **History Tape:** Persistent local calculation history — tap any entry to reuse its result.
- **Custom Recursive-Descent Math Engine (`MathEngine.kt`):**
  - Right-associative `^` (`2^3^2 = 512`), textbook unary minus (`-2^2 = -4`), implicit multiplication (`2π`, `3(4+5)`, `2sin(30)`), scientific `E` notation (`6.022E23`), clean trig noise snapping (`sin(180°) = 0`, `cos(90°) = 0`), and Unicode superscript scientific formatting (`6.022 × 10²³`).
- **Offline Unit Converter:** Energy (`J`, `kJ`, `eV`, `keV`, `cal`, `kcal`, `kWh`), Pressure (`Pa`, `kPa`, `atm`, `bar`, `mmHg`), Length (`m`, `cm`, `mm`, `nm`, `Å`, `km`, `in`, `ft`), Mass (`kg`, `g`, `mg`, `amu`, `lb`), Temp (`°C`, `K`, `°F`), Angle (`deg`, `rad`), and editable offline Currency (`INR`, `USD`, `EUR`).
- **Split Bill:** People stepper + tax/tip quick chips (`0%`–`18%`) + live per-person total.

## Build & Install

```bash
gradle assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```
