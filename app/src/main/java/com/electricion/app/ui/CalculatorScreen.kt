package com.electricion.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.electricion.app.R
import kotlin.math.abs
import kotlin.math.sqrt

/** Pure electrical formulas used by the calculations tab. */
object Calc {
    /** Resistivity at about 70 °C, Ω·mm²/m. */
    const val RHO_CU = 0.0225
    const val RHO_AL = 0.036
    val SIZES = listOf(1.5, 2.5, 4.0, 6.0, 10.0, 16.0, 25.0, 35.0, 50.0, 70.0, 95.0, 120.0)
    /** IEC 60364-5-52, method B2, copper, PVC, 30 °C: two loaded conductors (single-phase). */
    private val AMP_1PH = listOf(16.5, 23.0, 30.0, 38.0, 52.0, 69.0, 90.0, 111.0, 133.0, 168.0, 201.0, 232.0)
    /** Same, three loaded conductors (three-phase). */
    private val AMP_3PH = listOf(15.0, 20.0, 27.0, 34.0, 46.0, 62.0, 80.0, 99.0, 118.0, 149.0, 179.0, 206.0)
    val BREAKERS = listOf(6, 10, 13, 16, 20, 25, 32, 40, 50, 63, 80, 100, 125)

    fun rho(copper: Boolean) = if (copper) RHO_CU else RHO_AL

    fun ampacity(size: Double, threePhase: Boolean, copper: Boolean): Double {
        val i = SIZES.indexOf(size)
        if (i < 0) return 0.0
        val a = if (threePhase) AMP_3PH[i] else AMP_1PH[i]
        return if (copper) a else a * 0.78
    }

    /** Voltage drop in volts; [lengthM] is the one-way length. */
    fun drop(threePhase: Boolean, lengthM: Double, current: Double, size: Double, copper: Boolean, cosPhi: Double): Double {
        val k = if (threePhase) sqrt(3.0) else 2.0
        return k * lengthM * current * rho(copper) * cosPhi / size
    }

    /** Power lost in the conductors, W. */
    fun loss(threePhase: Boolean, lengthM: Double, current: Double, size: Double, copper: Boolean): Double {
        val r = rho(copper) * lengthM / size
        return (if (threePhase) 3.0 else 2.0) * current * current * r
    }

    fun current(threePhase: Boolean, powerW: Double, voltage: Double, cosPhi: Double): Double =
        if (threePhase) powerW / (sqrt(3.0) * voltage * cosPhi) else powerW / (voltage * cosPhi)

    fun power(threePhase: Boolean, current: Double, voltage: Double, cosPhi: Double): Double =
        if (threePhase) sqrt(3.0) * voltage * current * cosPhi else voltage * current * cosPhi

    fun breakerFor(current: Double): Int? = BREAKERS.firstOrNull { it >= current - 1e-9 }

    /** Results of Ohm's law from any two of U, I, R, P: (U, I, R, P), or null. */
    fun ohm(u: Double?, i: Double?, r: Double?, p: Double?): DoubleArray? = when {
        u != null && i != null -> doubleArrayOf(u, i, u / i, u * i)
        u != null && r != null -> doubleArrayOf(u, u / r, r, u * u / r)
        u != null && p != null -> doubleArrayOf(u, p / u, u * u / p, p)
        i != null && r != null -> doubleArrayOf(i * r, i, r, i * i * r)
        i != null && p != null -> doubleArrayOf(p / i, i, p / (i * i), p)
        r != null && p != null -> doubleArrayOf(sqrt(p * r), sqrt(p / r), r, p)
        else -> null
    }
}

fun fmt(x: Double): String = when {
    x.isNaN() || x.isInfinite() -> "—"
    abs(x) >= 1000 -> "%.0f".format(x)
    abs(x) >= 100 -> "%.1f".format(x)
    abs(x) >= 1 -> "%.2f".format(x)
    else -> "%.3f".format(x)
}

private fun num(s: String): Double? = parseNumber(s)?.toDouble()?.takeIf { it > 0 && !it.isNaN() }

private enum class CalcTab(val label: Int, val icon: String) {
    OHM(R.string.calc_ohm, "Ω"),
    POWER(R.string.calc_power, "⚡"),
    DROP(R.string.calc_drop, "↘"),
    SIZE(R.string.calc_size, "⌀"),
    RESISTORS(R.string.calc_resistors, "≡"),
    ENERGY(R.string.calc_energy, "€"),
}

@Composable
fun CalculatorScreen(modifier: Modifier = Modifier) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier) {
        ScrollableTabRow(
            selectedTabIndex = tab,
            edgePadding = 8.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            CalcTab.entries.forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t.icon + "  " + stringResource(t.label)) })
            }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (CalcTab.entries[tab]) {
                CalcTab.OHM -> OhmCalc()
                CalcTab.POWER -> PowerCalc()
                CalcTab.DROP -> DropCalc()
                CalcTab.SIZE -> SizeCalc()
                CalcTab.RESISTORS -> ResistorCalc()
                CalcTab.ENERGY -> EnergyCalc()
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun NumField(label: String, value: String, unit: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        suffix = { Text(unit) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun <T> Choice(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((v, label) in options) {
            FilterChip(selected = v == selected, onClick = { onSelect(v) }, label = { Text(label) })
        }
    }
}

@Composable
private fun Formula(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ResultCard(rows: List<Pair<String, String>>, status: Pair<String, Boolean>? = null) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEachIndexed { i, (k, v) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        v,
                        style = if (i == 0) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            if (status != null) {
                HorizontalDivider()
                Text(
                    (if (status.second) "✓ " else "✗ ") + status.first,
                    color = if (status.second) Brand.Ok else Brand.Bad,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PhaseChoice(threePhase: Boolean, onChange: (Boolean) -> Unit) {
    Choice(
        listOf(false to stringResource(R.string.calc_phase_1), true to stringResource(R.string.calc_phase_3)),
        threePhase, onChange,
    )
}

@Composable
private fun MaterialChoice(copper: Boolean, onChange: (Boolean) -> Unit) {
    Choice(
        listOf(true to stringResource(R.string.calc_copper), false to stringResource(R.string.calc_aluminium)),
        copper, onChange,
    )
}

@Composable
private fun OhmCalc() {
    var u by rememberSaveable { mutableStateOf("") }
    var i by rememberSaveable { mutableStateOf("") }
    var r by rememberSaveable { mutableStateOf("") }
    var p by rememberSaveable { mutableStateOf("") }
    Hint(stringResource(R.string.calc_enter_two))
    NumField(stringResource(R.string.calc_voltage), u, "V", { u = it })
    NumField(stringResource(R.string.calc_current), i, "A", { i = it })
    NumField(stringResource(R.string.calc_resistance), r, "Ω", { r = it })
    NumField(stringResource(R.string.calc_power_p), p, "W", { p = it })
    OutlinedButton(onClick = { u = ""; i = ""; r = ""; p = "" }) { Text(stringResource(R.string.calc_clear)) }
    Calc.ohm(num(u), num(i), num(r), num(p))?.let { res ->
        ResultCard(listOf(
            stringResource(R.string.calc_voltage) to fmt(res[0]) + " V",
            stringResource(R.string.calc_current) to fmt(res[1]) + " A",
            stringResource(R.string.calc_resistance) to fmt(res[2]) + " Ω",
            stringResource(R.string.calc_power_p) to fmt(res[3]) + " W",
        ))
    }
    Formula("U = I·R    I = U/R    R = U/I    P = U·I = I²·R = U²/R")
}

@Composable
private fun PowerCalc() {
    var three by rememberSaveable { mutableStateOf(false) }
    var u by rememberSaveable { mutableStateOf("230") }
    var cos by rememberSaveable { mutableStateOf("1") }
    var pKw by rememberSaveable { mutableStateOf("") }
    var i by rememberSaveable { mutableStateOf("") }
    PhaseChoice(three) { three = it; u = if (it) "400" else "230" }
    NumField(stringResource(R.string.calc_voltage), u, "V", { u = it })
    NumField(stringResource(R.string.calc_cosphi), cos, "", { cos = it })
    Hint(stringResource(R.string.calc_enter_p_or_i))
    NumField(stringResource(R.string.calc_power_p), pKw, "kW", { pKw = it; if (it.isNotBlank()) i = "" })
    NumField(stringResource(R.string.calc_current), i, "A", { i = it; if (it.isNotBlank()) pKw = "" })
    val uv = num(u)
    val c = num(cos)?.coerceAtMost(1.0)
    if (uv != null && c != null) {
        val pw = num(pKw)?.times(1000)
        val cur = pw?.let { Calc.current(three, it, uv, c) } ?: num(i)
        if (cur != null) {
            val power = pw ?: Calc.power(three, cur, uv, c)
            val apparent = power / c
            ResultCard(listOf(
                stringResource(R.string.calc_current) to fmt(cur) + " A",
                stringResource(R.string.calc_power_p) to fmt(power / 1000) + " kW",
                stringResource(R.string.calc_apparent) to fmt(apparent / 1000) + " kVA",
                stringResource(R.string.calc_breaker) to (Calc.breakerFor(cur)?.let { "$it A" } ?: "> 125 A"),
            ))
        }
    }
    Formula(if (three) "I = P / (√3·U·cos φ)" else "I = P / (U·cos φ)")
}

@Composable
private fun DropCalc() {
    var three by rememberSaveable { mutableStateOf(false) }
    var u by rememberSaveable { mutableStateOf("230") }
    var i by rememberSaveable { mutableStateOf("16") }
    var len by rememberSaveable { mutableStateOf("20") }
    var size by rememberSaveable { mutableStateOf(2.5) }
    var copper by rememberSaveable { mutableStateOf(true) }
    var cos by rememberSaveable { mutableStateOf("1") }
    var limit by rememberSaveable { mutableStateOf(3.0) }
    PhaseChoice(three) { three = it; u = if (it) "400" else "230" }
    NumField(stringResource(R.string.calc_voltage), u, "V", { u = it })
    NumField(stringResource(R.string.calc_current), i, "A", { i = it })
    NumField(stringResource(R.string.calc_length), len, "m", { len = it })
    Text(stringResource(R.string.calc_section), style = MaterialTheme.typography.labelLarge)
    Choice(Calc.SIZES.map { it to (if (it < 10) "%.1f".format(it) else "%.0f".format(it)) + " mm²" }, size) { size = it }
    MaterialChoice(copper) { copper = it }
    NumField(stringResource(R.string.calc_cosphi), cos, "", { cos = it })
    Text(stringResource(R.string.calc_limit), style = MaterialTheme.typography.labelLarge)
    Choice(listOf(3.0 to "3 %", 4.0 to "4 %", 5.0 to "5 %"), limit) { limit = it }
    val uv = num(u); val cur = num(i); val l = num(len); val c = num(cos)?.coerceAtMost(1.0)
    if (uv != null && cur != null && l != null && c != null) {
        val du = Calc.drop(three, l, cur, size, copper, c)
        val pct = du / uv * 100
        ResultCard(
            listOf(
                stringResource(R.string.calc_drop_result) to fmt(du) + " V  (" + "%.2f".format(pct) + " %)",
                stringResource(R.string.calc_voltage_at_end) to fmt(uv - du) + " V",
                stringResource(R.string.calc_loss) to fmt(Calc.loss(three, l, cur, size, copper)) + " W",
                stringResource(R.string.calc_ampacity) to fmt(Calc.ampacity(size, three, copper)) + " A",
            ),
            status = if (pct <= limit) stringResource(R.string.calc_ok) to true else stringResource(R.string.calc_too_high) to false,
        )
    }
    Formula((if (three) "ΔU = √3·L·I·ρ·cos φ / S" else "ΔU = 2·L·I·ρ·cos φ / S") + "    ρ Cu 0.0225, Al 0.036 Ω·mm²/m")
}

@Composable
private fun SizeCalc() {
    var three by rememberSaveable { mutableStateOf(false) }
    var u by rememberSaveable { mutableStateOf("230") }
    var i by rememberSaveable { mutableStateOf("16") }
    var len by rememberSaveable { mutableStateOf("20") }
    var copper by rememberSaveable { mutableStateOf(true) }
    var cos by rememberSaveable { mutableStateOf("1") }
    var limit by rememberSaveable { mutableStateOf(3.0) }
    PhaseChoice(three) { three = it; u = if (it) "400" else "230" }
    NumField(stringResource(R.string.calc_voltage), u, "V", { u = it })
    NumField(stringResource(R.string.calc_current), i, "A", { i = it })
    NumField(stringResource(R.string.calc_length), len, "m", { len = it })
    MaterialChoice(copper) { copper = it }
    NumField(stringResource(R.string.calc_cosphi), cos, "", { cos = it })
    Text(stringResource(R.string.calc_limit), style = MaterialTheme.typography.labelLarge)
    Choice(listOf(3.0 to "3 %", 4.0 to "4 %", 5.0 to "5 %"), limit) { limit = it }
    val uv = num(u); val cur = num(i); val l = num(len); val c = num(cos)?.coerceAtMost(1.0)
    if (uv != null && cur != null && l != null && c != null) {
        val size = Calc.SIZES.firstOrNull { s ->
            Calc.ampacity(s, three, copper) >= cur && Calc.drop(three, l, cur, s, copper, c) / uv * 100 <= limit
        }
        if (size == null) {
            ResultCard(emptyList(), status = stringResource(R.string.calc_none) to false)
        } else {
            val amp = Calc.ampacity(size, three, copper)
            val du = Calc.drop(three, l, cur, size, copper, c)
            val breaker = Calc.BREAKERS.lastOrNull { it >= cur - 1e-9 && it <= amp }
            ResultCard(listOf(
                stringResource(R.string.calc_min_section) to (if (size < 10) "%.1f".format(size) else "%.0f".format(size)) + " mm²",
                stringResource(R.string.calc_ampacity) to fmt(amp) + " A",
                stringResource(R.string.calc_drop_result) to fmt(du) + " V  (" + "%.2f".format(du / uv * 100) + " %)",
                stringResource(R.string.calc_breaker) to (breaker?.let { "$it A" } ?: "—"),
            ))
        }
    }
    Formula(stringResource(R.string.calc_size_note))
}

@Composable
private fun ResistorCalc() {
    var text by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(stringResource(R.string.calc_resistor_values)) },
        placeholder = { Text("100 220 330") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        modifier = Modifier.fillMaxWidth(),
    )
    val values = text.split(Regex("[\\s;]+")).mapNotNull { num(it) }
    if (values.isNotEmpty()) {
        ResultCard(listOf(
            stringResource(R.string.calc_series) to fmt(values.sum()) + " Ω",
            stringResource(R.string.calc_parallel) to fmt(1.0 / values.sumOf { 1.0 / it }) + " Ω",
            "" to stringResource(R.string.calc_count, values.size),
        ))
    }
    Formula("Rs = R1 + R2 + …    1/Rp = 1/R1 + 1/R2 + …")
}

@Composable
private fun EnergyCalc() {
    var pw by rememberSaveable { mutableStateOf("2000") }
    var hours by rememberSaveable { mutableStateOf("2") }
    var days by rememberSaveable { mutableStateOf("30") }
    var price by rememberSaveable { mutableStateOf("0.15") }
    NumField(stringResource(R.string.calc_power_p), pw, "W", { pw = it })
    NumField(stringResource(R.string.calc_hours), hours, "h", { hours = it })
    NumField(stringResource(R.string.calc_days), days, "", { days = it })
    NumField(stringResource(R.string.calc_price), price, "", { price = it })
    val p = num(pw); val h = num(hours); val d = num(days)
    if (p != null && h != null && d != null) {
        val kwh = p / 1000 * h * d
        val cost = num(price)?.let { kwh * it }
        ResultCard(listOfNotNull(
            stringResource(R.string.calc_energy_res) to fmt(kwh) + " kWh",
            cost?.let { stringResource(R.string.calc_cost) to "%.2f".format(it) },
        ))
    }
    Formula("E = P · t")
}
