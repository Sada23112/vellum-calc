package app.vellum.calc.engine

data class UnitOption(
    val code: String,
    val label: String,
    val toBase: (Double) -> Double,
    val fromBase: (Double) -> Double
)

data class UnitCategory(
    val name: String,
    val units: List<UnitOption>
)

/**
 * 100% offline unit converter tailored for everyday use + JEE Physics & Chemistry.
 */
object UnitConverter {

    fun buildCategories(inrPerUsd: Double): List<UnitCategory> = listOf(
        UnitCategory(
            name = "Energy",
            units = listOf(
                UnitOption("J", "Joule (J)", { it }, { it }),
                UnitOption("kJ", "Kilojoule (kJ)", { it * 1000.0 }, { it / 1000.0 }),
                UnitOption("eV", "Electron-volt (eV)", { it * 1.602176634e-19 }, { it / 1.602176634e-19 }),
                UnitOption("keV", "Kiloelectron-volt", { it * 1.602176634e-16 }, { it / 1.602176634e-16 }),
                UnitOption("cal", "Calorie (cal)", { it * 4.184 }, { it / 4.184 }),
                UnitOption("kcal", "Kilocalorie (kcal)", { it * 4184.0 }, { it / 4184.0 }),
                UnitOption("kWh", "Kilowatt-hour", { it * 3.6e6 }, { it / 3.6e6 })
            )
        ),
        UnitCategory(
            name = "Pressure",
            units = listOf(
                UnitOption("Pa", "Pascal (Pa)", { it }, { it }),
                UnitOption("kPa", "Kilopascal (kPa)", { it * 1000.0 }, { it / 1000.0 }),
                UnitOption("atm", "Atmosphere (atm)", { it * 101325.0 }, { it / 101325.0 }),
                UnitOption("bar", "Bar", { it * 100000.0 }, { it / 100000.0 }),
                UnitOption("mmHg", "mmHg / Torr", { it * 133.322368 }, { it / 133.322368 })
            )
        ),
        UnitCategory(
            name = "Length",
            units = listOf(
                UnitOption("m", "Meter (m)", { it }, { it }),
                UnitOption("cm", "Centimeter (cm)", { it * 0.01 }, { it / 0.01 }),
                UnitOption("mm", "Millimeter (mm)", { it * 0.001 }, { it / 0.001 }),
                UnitOption("nm", "Nanometer (nm)", { it * 1e-9 }, { it / 1e-9 }),
                UnitOption("Å", "Angstrom (Å)", { it * 1e-10 }, { it / 1e-10 }),
                UnitOption("km", "Kilometer (km)", { it * 1000.0 }, { it / 1000.0 }),
                UnitOption("in", "Inch (in)", { it * 0.0254 }, { it / 0.0254 }),
                UnitOption("ft", "Foot (ft)", { it * 0.3048 }, { it / 0.3048 })
            )
        ),
        UnitCategory(
            name = "Mass",
            units = listOf(
                UnitOption("kg", "Kilogram (kg)", { it }, { it }),
                UnitOption("g", "Gram (g)", { it * 0.001 }, { it / 0.001 }),
                UnitOption("mg", "Milligram (mg)", { it * 1e-6 }, { it / 1e-6 }),
                UnitOption("amu", "Atomic mass (u)", { it * 1.6605390666e-27 }, { it / 1.6605390666e-27 }),
                UnitOption("lb", "Pound (lb)", { it * 0.45359237 }, { it / 0.45359237 })
            )
        ),
        UnitCategory(
            name = "Temp",
            units = listOf(
                UnitOption("°C", "Celsius (°C)", { it }, { it }),
                UnitOption("K", "Kelvin (K)", { it - 273.15 }, { it + 273.15 }),
                UnitOption("°F", "Fahrenheit (°F)", { (it - 32.0) * 5.0 / 9.0 }, { it * 9.0 / 5.0 + 32.0 })
            )
        ),
        UnitCategory(
            name = "Angle",
            units = listOf(
                UnitOption("deg", "Degree (°)", { it }, { it }),
                UnitOption("rad", "Radian (rad)", { Math.toDegrees(it) }, { Math.toRadians(it) })
            )
        ),
        UnitCategory(
            name = "Currency",
            units = listOf(
                UnitOption("INR", "Indian Rupee (₹)", { it }, { it }),
                UnitOption("USD", "US Dollar ($)", { it * inrPerUsd }, { it / inrPerUsd }),
                UnitOption("EUR", "Euro (€)", { it * (inrPerUsd * 1.08) }, { it / (inrPerUsd * 1.08) })
            )
        )
    )

    fun convert(value: Double, from: UnitOption, to: UnitOption): Double {
        return to.fromBase(from.toBase(value))
    }
}
