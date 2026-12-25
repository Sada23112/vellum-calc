package app.vellum.calc.engine

data class JeeConstant(
    val symbol: String,
    val name: String,
    val valueText: String,
    val insertExpr: String,
    val unit: String
)

/**
 * Curated Physics & Chemistry constants essential for JEE Main & Advanced.
 */
object JeeConstants {
    val ALL: List<JeeConstant> = listOf(
        JeeConstant("c", "Speed of light", "2.998 × 10⁸", "2.998E8", "m/s"),
        JeeConstant("g", "Standard gravity", "9.80665", "9.80665", "m/s²"),
        JeeConstant("h", "Planck constant", "6.626 × 10⁻³⁴", "6.626E-34", "J·s"),
        JeeConstant("ħ", "Reduced Planck", "1.055 × 10⁻³⁴", "1.0546E-34", "J·s"),
        JeeConstant("Nₐ", "Avogadro number", "6.022 × 10²³", "6.022E23", "mol⁻¹"),
        JeeConstant("R", "Universal gas", "8.314", "8.314", "J/mol·K"),
        JeeConstant("Rₐ", "Gas const (L·atm)", "0.0821", "0.0821", "L·atm/mol·K"),
        JeeConstant("kB", "Boltzmann constant", "1.381 × 10⁻²³", "1.381E-23", "J/K"),
        JeeConstant("e", "Elementary charge", "1.602 × 10⁻¹⁹", "1.602E-19", "C"),
        JeeConstant("G", "Gravitational const", "6.674 × 10⁻¹¹", "6.674E-11", "N·m²/kg²"),
        JeeConstant("ε₀", "Vacuum permittivity", "8.854 × 10⁻¹²", "8.854E-12", "F/m"),
        JeeConstant("kₑ", "Coulomb constant", "8.988 × 10⁹", "8.988E9", "N·m²/C²"),
        JeeConstant("mₑ", "Electron mass", "9.109 × 10⁻³¹", "9.109E-31", "kg"),
        JeeConstant("mₚ", "Proton mass", "1.673 × 10⁻²⁷", "1.673E-27", "kg"),
        JeeConstant("F", "Faraday constant", "96485", "96485", "C/mol"),
        JeeConstant("σ", "Stefan–Boltzmann", "5.67 × 10⁻⁸", "5.67E-8", "W/m²·K⁴")
    )
}
