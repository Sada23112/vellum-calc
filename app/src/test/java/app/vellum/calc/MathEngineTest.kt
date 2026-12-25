package app.vellum.calc

import app.vellum.calc.engine.EvalResult
import app.vellum.calc.engine.MathEngine
import app.vellum.calc.engine.UnitConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MathEngineTest {

    private fun evalOk(expr: String, deg: Boolean = true, ans: Double = 0.0): Double {
        val res = MathEngine.evaluate(expr, useDegrees = deg, lastAns = ans)
        assertTrue("Expected Ok for '$expr' but got $res", res is EvalResult.Ok)
        return (res as EvalResult.Ok).value
    }

    @Test
    fun basicAndPrecedence() {
        assertEquals(1463.2, evalOk("1,240 × 1.18"), 1e-6)
        assertEquals(512.0, evalOk("2^3^2"), 1e-6)
        assertEquals(-4.0, evalOk("-2^2"), 1e-6)
        assertEquals(4.0, evalOk("(-2)^2"), 1e-6)
        assertEquals(120.0, evalOk("5!"), 1e-6)
        assertEquals(0.5, evalOk("2^-1"), 1e-6)
    }

    @Test
    fun jeeTrigLogAndImplicitMultiply() {
        assertEquals(0.5, evalOk("sin(30)", deg = true), 1e-9)
        assertEquals(0.0, evalOk("cos(90)", deg = true), 1e-9)
        assertEquals(1.0, evalOk("tan(45)", deg = true), 1e-9)
        assertEquals(1.0, evalOk("sin(30)^2+cos(30)^2", deg = true), 1e-9)
        assertEquals(30.0, evalOk("asin(0.5)", deg = true), 1e-9)
        assertEquals(1.0, evalOk("sin(π/2)", deg = false), 1e-9)
        assertEquals(1.0, evalOk("2sin(30)", deg = true), 1e-9)
        assertEquals(21.0, evalOk("3(4+3)"), 1e-9)
        assertEquals(2.0, evalOk("log(100)"), 1e-9)
        assertEquals(1.0, evalOk("ln(e)"), 1e-9)
        assertEquals(3.0, evalOk("∛(27)"), 1e-9)
    }

    @Test
    fun scientificNotationAndConstants() {
        // Faraday constant check: N_A * e ≈ 96472.44 C/mol
        assertEquals(96472.44, evalOk("6.022E23×1.602E-19"), 1.0)
        assertEquals(0.002, evalOk("2E−3"), 1e-9)
        assertEquals(25.0, evalOk("Ans^2", ans = 5.0), 1e-9)
        assertEquals("6.022 × 10²³", MathEngine.format(6.022e23))
    }

    @Test
    fun errorHandlingAndAutoParens() {
        assertTrue(MathEngine.evaluate("10÷0", true) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("ln(-1)", true) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("√(-4)", true) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("tan(90)", true) is EvalResult.Error)
        assertEquals(0.5, evalOk("sin(30", deg = true), 1e-9)
    }

    @Test
    fun unitConverterPhysics() {
        val cats = UnitConverter.buildCategories(84.0)
        val energy = cats.first { it.name == "Energy" }
        val eV = energy.units.first { it.code == "eV" }
        val joule = energy.units.first { it.code == "J" }
        assertEquals(1.602176634e-19, UnitConverter.convert(1.0, eV, joule), 1e-26)
        assertEquals(1.0, UnitConverter.convert(1.602176634e-19, joule, eV), 1e-9)

        val temp = cats.first { it.name == "Temp" }
        val c = temp.units.first { it.code == "°C" }
        val k = temp.units.first { it.code == "K" }
        assertEquals(300.15, UnitConverter.convert(27.0, c, k), 1e-6)
    }
}
