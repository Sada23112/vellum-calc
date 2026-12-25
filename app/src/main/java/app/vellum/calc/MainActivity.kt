package app.vellum.calc

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.vellum.calc.data.CalcStore
import app.vellum.calc.data.HistoryItem
import app.vellum.calc.databinding.ActivityMainBinding
import app.vellum.calc.engine.EvalResult
import app.vellum.calc.engine.JeeConstant
import app.vellum.calc.engine.JeeConstants
import app.vellum.calc.engine.MathEngine
import app.vellum.calc.engine.UnitCategory
import app.vellum.calc.engine.UnitConverter
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var store: CalcStore

    private var expression: String = ""
    private var lastLiveResult: Double = 0.0
    private var hasValidResult: Boolean = false
    private var justEvaluated: Boolean = false
    private var secondFn: Boolean = false

    // Units mode state
    private var categories: List<UnitCategory> = emptyList()
    private var selectedCatIndex: Int = 0
    private var fromUnitIndex: Int = 2 // eV default in Energy
    private var toUnitIndex: Int = 0   // J default in Energy

    // Split mode state
    private var splitPeople: Int = 2
    private var splitTipPercent: Int = 0

    private enum class Mode { CALC, UNITS, SPLIT }
    private var currentMode: Mode = Mode.CALC

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        store = CalcStore(this)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyInsets()
        setupTopBar()
        setupCalcKeypad()
        setupScientificStrip()
        setupUnitsMode()
        setupSplitMode()

        updateSciUi()
        updateAngleUi()
        renderDisplay()
        switchMode(Mode.CALC)
    }

    private fun applyInsets() {
        val side = dp(14)
        val top = dp(12)
        val bottom = dp(12)
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            binding.rootContainer.setPadding(
                side + bars.left,
                top + bars.top,
                side + bars.right,
                bottom + bars.bottom.coerceAtLeast(ime.bottom)
            )
            insets
        }
    }

    private fun setupTopBar() {
        binding.tabCalc.setOnClickListener { tap(it); switchMode(Mode.CALC) }
        binding.tabUnits.setOnClickListener { tap(it); switchMode(Mode.UNITS) }
        binding.tabSplit.setOnClickListener { tap(it); switchMode(Mode.SPLIT) }

        binding.btnToggleSci.setOnClickListener {
            tap(it)
            store.sciMode = !store.sciMode
            updateSciUi()
            renderDisplay()
        }

        binding.btnHistory.setOnClickListener {
            tap(it)
            showHistoryDialog()
        }
    }

    private fun switchMode(mode: Mode) {
        currentMode = mode
        binding.panelCalc.visibility = if (mode == Mode.CALC) View.VISIBLE else View.GONE
        binding.panelUnits.visibility = if (mode == Mode.UNITS) View.VISIBLE else View.GONE
        binding.panelSplit.visibility = if (mode == Mode.SPLIT) View.VISIBLE else View.GONE
        binding.btnToggleSci.visibility = if (mode == Mode.CALC) View.VISIBLE else View.INVISIBLE

        styleTab(binding.tabCalc, mode == Mode.CALC)
        styleTab(binding.tabUnits, mode == Mode.UNITS)
        styleTab(binding.tabSplit, mode == Mode.SPLIT)

        if (mode == Mode.UNITS) recomputeUnit()
        if (mode == Mode.SPLIT) recomputeSplit()
    }

    private fun styleTab(view: TextView, active: Boolean) {
        if (active) {
            view.setBackgroundResource(R.drawable.bg_pill_active)
            view.setTextColor(ContextCompat.getColor(this, R.color.vellum_primary))
        } else {
            view.background = null
            view.setTextColor(ContextCompat.getColor(this, R.color.vellum_on_surface_variant))
        }
    }

    private fun updateSciUi() {
        val on = store.sciMode
        binding.scientificStrip.visibility = if (on) View.VISIBLE else View.GONE
        binding.btnAngleMode.visibility = if (on) View.VISIBLE else View.GONE
        binding.btnConstants.visibility = if (on) View.VISIBLE else View.GONE
        binding.btnToggleSci.setBackgroundResource(
            if (on) R.drawable.bg_pill_active else R.drawable.bg_pill_track
        )
        binding.btnToggleSci.setTextColor(
            ContextCompat.getColor(
                this,
                if (on) R.color.vellum_primary else R.color.vellum_on_surface_variant
            )
        )
    }

    private fun updateAngleUi() {
        binding.btnAngleMode.text = if (store.useDegrees) "DEG" else "RAD"
    }

    private fun setupCalcKeypad() {
        binding.btnAngleMode.setOnClickListener {
            tap(it)
            store.useDegrees = !store.useDegrees
            updateAngleUi()
            renderDisplay()
        }

        binding.btnConstants.setOnClickListener {
            tap(it)
            showConstantsDialog()
        }

        binding.btnAns.setOnClickListener {
            tap(it)
            appendToken("Ans", startsFresh = justEvaluated)
        }

        binding.quickConvertRow.setOnClickListener {
            tap(it)
            if (store.sciMode) {
                if (hasValidResult) {
                    copyToClipboard("Vellum Result", MathEngine.format(lastLiveResult, forceScientific = true))
                }
            } else {
                showRateDialog()
            }
        }

        binding.resultText.setOnLongClickListener {
            if (hasValidResult) {
                copyToClipboard("Vellum Result", MathEngine.formatPlainForInput(lastLiveResult))
            }
            true
        }

        val digits = listOf(
            binding.key0 to "0", binding.key1 to "1", binding.key2 to "2",
            binding.key3 to "3", binding.key4 to "4", binding.key5 to "5",
            binding.key6 to "6", binding.key7 to "7", binding.key8 to "8",
            binding.key9 to "9", binding.keyDot to "."
        )
        digits.forEach { (view, text) ->
            view.setOnClickListener {
                tap(it)
                appendToken(text, startsFresh = justEvaluated)
            }
        }

        val ops = listOf(
            binding.keyAdd to "+",
            binding.keySub to "−",
            binding.keyMul to "×",
            binding.keyDiv to "÷",
            binding.keyPercent to "%"
        )
        ops.forEach { (view, op) ->
            view.setOnClickListener {
                tap(it)
                if (justEvaluated && hasValidResult) {
                    expression = MathEngine.formatPlainForInput(lastLiveResult)
                    justEvaluated = false
                }
                if (expression.isEmpty() && op != "−") {
                    expression = "0"
                }
                val last = expression.lastOrNull()
                if (op != "%" && last != null && last in "+−×÷" && op != "−") {
                    expression = expression.dropLast(1) + op
                } else {
                    expression += op
                }
                renderDisplay()
            }
        }

        binding.keyAC.setOnClickListener {
            tap(it)
            expression = ""
            justEvaluated = false
            hasValidResult = false
            lastLiveResult = 0.0
            binding.calcStatusHint.text = ""
            renderDisplay()
        }

        binding.keyBackspace.setOnClickListener {
            tap(it)
            if (expression.isNotEmpty()) {
                val funcSuffixes = listOf("asin(", "acos(", "atan(", "sin(", "cos(", "tan(", "log(", "ln(", "sqrt(", "cbrt(", "Ans")
                val match = funcSuffixes.firstOrNull { expression.endsWith(it) }
                expression = if (match != null) expression.dropLast(match.length) else expression.dropLast(1)
            }
            justEvaluated = false
            renderDisplay()
        }
        binding.keyBackspace.setOnLongClickListener {
            expression = ""
            justEvaluated = false
            renderDisplay()
            true
        }

        binding.keyEquals.setOnClickListener {
            tap(it)
            if (expression.isBlank()) return@setOnClickListener
            when (val res = MathEngine.evaluate(expression, store.useDegrees, store.lastAns)) {
                is EvalResult.Ok -> {
                    val formatted = MathEngine.format(res.value)
                    val rawPlain = MathEngine.formatPlainForInput(res.value)
                    store.addHistory(expression, formatted, rawPlain)
                    store.lastAns = res.value
                    lastLiveResult = res.value
                    hasValidResult = true
                    justEvaluated = true
                    binding.resultText.text = formatted
                    binding.resultText.setTextColor(ContextCompat.getColor(this, R.color.vellum_primary))
                    binding.calcStatusHint.text = "Saved"
                    updateSecondaryStrip(res.value)
                }
                is EvalResult.Error -> {
                    binding.calcStatusHint.text = res.message
                    binding.resultText.setTextColor(ContextCompat.getColor(this, R.color.vellum_error))
                }
            }
        }
    }

    private fun setupScientificStrip() {
        binding.sci2nd.setOnClickListener {
            tap(it)
            secondFn = !secondFn
            refreshSecondLabels()
        }

        binding.sciSin.setOnClickListener { tap(it); appendToken(if (secondFn) "asin(" else "sin(", justEvaluated) }
        binding.sciCos.setOnClickListener { tap(it); appendToken(if (secondFn) "acos(" else "cos(", justEvaluated) }
        binding.sciTan.setOnClickListener { tap(it); appendToken(if (secondFn) "atan(" else "tan(", justEvaluated) }
        binding.sciLn.setOnClickListener { tap(it); appendToken(if (secondFn) "e^(" else "ln(", justEvaluated) }
        binding.sciLog.setOnClickListener { tap(it); appendToken(if (secondFn) "10^(" else "log(", justEvaluated) }

        binding.sciLParen.setOnClickListener { tap(it); appendToken("(", justEvaluated) }
        binding.sciRParen.setOnClickListener { tap(it); appendToken(")", false) }
        binding.sciSqrt.setOnClickListener { tap(it); appendToken(if (secondFn) "∛(" else "√(", justEvaluated) }
        binding.sciPow.setOnClickListener {
            tap(it)
            if (justEvaluated && hasValidResult) {
                expression = MathEngine.formatPlainForInput(lastLiveResult)
                justEvaluated = false
            }
            appendToken(if (secondFn) "²" else "^", false)
        }
        binding.sciFact.setOnClickListener {
            tap(it)
            if (justEvaluated && hasValidResult) {
                expression = MathEngine.formatPlainForInput(lastLiveResult)
                justEvaluated = false
            }
            appendToken(if (secondFn) "^-1" else "!", false)
        }
        binding.sciPi.setOnClickListener { tap(it); appendToken("π", justEvaluated) }
        binding.sciE.setOnClickListener { tap(it); appendToken("e", justEvaluated) }
        binding.sciExp10.setOnClickListener { tap(it); appendToken("E", false) }

        refreshSecondLabels()
    }

    private fun refreshSecondLabels() {
        binding.sci2nd.setBackgroundResource(if (secondFn) R.drawable.bg_pill_active else R.drawable.bg_key_sci)
        binding.sciSin.text = if (secondFn) "sin⁻¹" else "sin"
        binding.sciCos.text = if (secondFn) "cos⁻¹" else "cos"
        binding.sciTan.text = if (secondFn) "tan⁻¹" else "tan"
        binding.sciLn.text = if (secondFn) "eˣ" else "ln"
        binding.sciLog.text = if (secondFn) "10ˣ" else "log"
        binding.sciSqrt.text = if (secondFn) "∛" else "√"
        binding.sciPow.text = if (secondFn) "x²" else "xʸ"
        binding.sciFact.text = if (secondFn) "1/x" else "n!"
    }

    private fun appendToken(token: String, startsFresh: Boolean) {
        if (startsFresh) {
            expression = ""
            justEvaluated = false
        }
        expression += token
        binding.calcStatusHint.text = ""
        renderDisplay()
    }

    private fun renderDisplay() {
        binding.expressionText.text = if (expression.isEmpty()) "0" else expression
        binding.exprScroll.post { binding.exprScroll.fullScroll(View.FOCUS_RIGHT) }
        binding.resultText.setTextColor(ContextCompat.getColor(this, R.color.vellum_on_surface))

        if (expression.isBlank()) {
            hasValidResult = false
            lastLiveResult = 0.0
            binding.resultText.text = "0"
            updateSecondaryStrip(0.0)
            return
        }

        when (val res = MathEngine.evaluate(expression, store.useDegrees, store.lastAns)) {
            is EvalResult.Ok -> {
                hasValidResult = true
                lastLiveResult = res.value
                binding.resultText.text = MathEngine.format(res.value)
                updateSecondaryStrip(res.value)
            }
            is EvalResult.Error -> {
                hasValidResult = false
                if (!justEvaluated) {
                    binding.resultText.text = "…"
                }
            }
        }
    }

    private fun updateSecondaryStrip(value: Double) {
        if (store.sciMode) {
            binding.quickConvertLabel.text = "Scientific notation (tap to copy)"
            binding.quickConvertChip.text = MathEngine.format(value, forceScientific = true)
        } else {
            val usd = value / store.inrPerUsd
            binding.quickConvertLabel.text = String.format(Locale.US, "Quick convert · INR → USD (₹%.2f)", store.inrPerUsd)
            binding.quickConvertChip.text = String.format(Locale.US, "≈ $%.2f", usd)
        }
    }

    private fun showHistoryDialog() {
        val dialog = Dialog(this, R.style.Theme_VellumDialog)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val view = layoutInflater.inflate(R.layout.dialog_history, null)
        dialog.setContentView(view)

        val recycler = view.findViewById<RecyclerView>(R.id.historyRecycler)
        val empty = view.findViewById<TextView>(R.id.historyEmptyText)
        val clearBtn = view.findViewById<TextView>(R.id.btnClearHistory)

        fun load() {
            val items = store.getHistory()
            empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            recycler.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
            recycler.layoutManager = LinearLayoutManager(this)
            recycler.adapter = HistoryAdapter(items) { item ->
                expression = item.resultRaw
                justEvaluated = false
                renderDisplay()
                dialog.dismiss()
            }
        }

        clearBtn.setOnClickListener {
            store.clearHistory()
            load()
        }

        load()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.90f).toInt(),
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    private fun showConstantsDialog() {
        val dialog = Dialog(this, R.style.Theme_VellumDialog)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val view = layoutInflater.inflate(R.layout.dialog_constants, null)
        dialog.setContentView(view)

        val recycler = view.findViewById<RecyclerView>(R.id.constantsRecycler)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = ConstantsAdapter(JeeConstants.ALL) { constant ->
            appendToken(constant.insertExpr, justEvaluated)
            binding.calcStatusHint.text = "${constant.symbol} inserted"
            dialog.dismiss()
        }

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.90f).toInt(),
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    private fun showRateDialog() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(String.format(Locale.US, "%.2f", store.inrPerUsd))
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Offline INR per 1 USD")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val v = input.text?.toString()?.toDoubleOrNull()
                if (v != null && v > 0.0) {
                    store.inrPerUsd = v
                    categories = UnitConverter.buildCategories(store.inrPerUsd)
                    updateSecondaryStrip(lastLiveResult)
                    recomputeUnit()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // =====================================
    // UNITS CONVERTER (JEE + Currency)
    // =====================================
    private fun setupUnitsMode() {
        categories = UnitConverter.buildCategories(store.inrPerUsd)
        renderUnitCategoryPills()

        binding.unitInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = recomputeUnit()
        })

        binding.unitFromPicker.setOnClickListener { pickUnit(isFrom = true) }
        binding.unitToPicker.setOnClickListener { pickUnit(isFrom = false) }
        binding.unitSwapButton.setOnClickListener {
            tap(it)
            val tmp = fromUnitIndex
            fromUnitIndex = toUnitIndex
            toUnitIndex = tmp
            recomputeUnit()
        }

        binding.btnSendUnitToCalc.setOnClickListener {
            val cat = categories[selectedCatIndex]
            val raw = binding.unitInput.text?.toString()?.toDoubleOrNull() ?: 0.0
            val out = UnitConverter.convert(raw, cat.units[fromUnitIndex], cat.units[toUnitIndex])
            expression = MathEngine.formatPlainForInput(out)
            justEvaluated = false
            switchMode(Mode.CALC)
            renderDisplay()
        }
    }

    private fun renderUnitCategoryPills() {
        binding.unitCategoryRow.removeAllViews()
        categories.forEachIndexed { idx, cat ->
            val pill = TextView(this).apply {
                text = cat.name
                textSize = 12f
                typeface = android.graphics.Typeface.MONOSPACE
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setBackgroundResource(if (idx == selectedCatIndex) R.drawable.bg_pill_active else R.drawable.bg_pill_track)
                setTextColor(
                    ContextCompat.getColor(
                        this@MainActivity,
                        if (idx == selectedCatIndex) R.color.vellum_primary else R.color.vellum_on_surface_variant
                    )
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener {
                    tap(it)
                    selectedCatIndex = idx
                    fromUnitIndex = if (cat.name == "Energy") 2 else 0
                    toUnitIndex = if (cat.name == "Energy") 0 else 1.coerceAtMost(cat.units.lastIndex)
                    renderUnitCategoryPills()
                    recomputeUnit()
                }
            }
            binding.unitCategoryRow.addView(pill)
        }
    }

    private fun pickUnit(isFrom: Boolean) {
        val cat = categories[selectedCatIndex]
        val labels = cat.units.map { it.label }.toTypedArray()
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("${cat.name} unit")
            .setItems(labels) { _, which ->
                if (isFrom) fromUnitIndex = which else toUnitIndex = which
                recomputeUnit()
            }
            .show()
    }

    private fun recomputeUnit() {
        if (categories.isEmpty()) return
        val cat = categories[selectedCatIndex]
        val from = cat.units[fromUnitIndex.coerceIn(0, cat.units.lastIndex)]
        val to = cat.units[toUnitIndex.coerceIn(0, cat.units.lastIndex)]
        binding.unitFromPicker.text = "${from.code} ▾"
        binding.unitToPicker.text = "${to.code} ▾"

        val inputVal = binding.unitInput.text?.toString()?.toDoubleOrNull() ?: 0.0
        val converted = UnitConverter.convert(inputVal, from, to)
        binding.unitOutput.text = MathEngine.format(converted)
        binding.unitHintText.text = if (cat.name == "Currency") {
            String.format(Locale.US, "Offline rate: 1 USD = ₹%.2f (edit in Calc strip)", store.inrPerUsd)
        } else {
            "100% offline · ${from.label} → ${to.label}"
        }
    }

    // =====================================
    // SPLIT BILL MODE
    // =====================================
    private fun setupSplitMode() {
        binding.splitAmountInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = recomputeSplit()
        })

        binding.splitMinus.setOnClickListener {
            tap(it)
            splitPeople = (splitPeople - 1).coerceAtLeast(1)
            recomputeSplit()
        }
        binding.splitPlus.setOnClickListener {
            tap(it)
            splitPeople = (splitPeople + 1).coerceAtMost(99)
            recomputeSplit()
        }
        renderSplitTipChips()
    }

    private fun renderSplitTipChips() {
        binding.splitTipRow.removeAllViews()
        listOf(0, 5, 10, 12, 18).forEach { pct ->
            val chip = TextView(this).apply {
                text = "$pct%"
                textSize = 12f
                typeface = android.graphics.Typeface.MONOSPACE
                gravity = android.view.Gravity.CENTER
                setPadding(0, dp(9), 0, dp(9))
                setBackgroundResource(if (pct == splitTipPercent) R.drawable.bg_pill_active else R.drawable.bg_pill_track)
                setTextColor(
                    ContextCompat.getColor(
                        this@MainActivity,
                        if (pct == splitTipPercent) R.color.vellum_primary else R.color.vellum_on_surface_variant
                    )
                )
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = if (pct != 18) dp(6) else 0
                }
                setOnClickListener {
                    tap(it)
                    splitTipPercent = pct
                    renderSplitTipChips()
                    recomputeSplit()
                }
            }
            binding.splitTipRow.addView(chip)
        }
    }

    private fun recomputeSplit() {
        val base = binding.splitAmountInput.text?.toString()?.toDoubleOrNull() ?: 0.0
        val total = base * (1.0 + splitTipPercent / 100.0)
        val perPerson = total / splitPeople
        binding.splitPeopleText.text = splitPeople.toString()
        binding.splitPerPersonText.text = String.format(Locale.US, "₹ %s", MathEngine.format(perPerson))
        binding.splitTotalWithTaxText.text = String.format(
            Locale.US,
            "Total with %d%% tax/tip: ₹ %s",
            splitTipPercent,
            MathEngine.format(total)
        )
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(this, "Copied: $text", Toast.LENGTH_SHORT).show()
    }

    private fun tap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // Lightweight inline adapters
    private class HistoryAdapter(
        private val items: List<HistoryItem>,
        private val onClick: (HistoryItem) -> Unit
    ) : RecyclerView.Adapter<HistoryAdapter.VH>() {
        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val time: TextView = v.findViewById(R.id.histTime)
            val expr: TextView = v.findViewById(R.id.histExpr)
            val res: TextView = v.findViewById(R.id.histResult)
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_history, parent, false))
        override fun getItemCount() = items.size
        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.time.text = item.timeLabel
            holder.expr.text = item.expression
            holder.res.text = item.resultFormatted
            holder.itemView.setOnClickListener { onClick(item) }
        }
    }

    private class ConstantsAdapter(
        private val items: List<JeeConstant>,
        private val onClick: (JeeConstant) -> Unit
    ) : RecyclerView.Adapter<ConstantsAdapter.VH>() {
        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val symbol: TextView = v.findViewById(R.id.constSymbol)
            val name: TextView = v.findViewById(R.id.constName)
            val unit: TextView = v.findViewById(R.id.constUnit)
            val value: TextView = v.findViewById(R.id.constValue)
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_constant, parent, false))
        override fun getItemCount() = items.size
        override fun onBindViewHolder(holder: VH, position: Int) {
            val c = items[position]
            holder.symbol.text = c.symbol
            holder.name.text = c.name
            holder.unit.text = c.unit
            holder.value.text = c.valueText
            holder.itemView.setOnClickListener { onClick(c) }
        }
    }
}
