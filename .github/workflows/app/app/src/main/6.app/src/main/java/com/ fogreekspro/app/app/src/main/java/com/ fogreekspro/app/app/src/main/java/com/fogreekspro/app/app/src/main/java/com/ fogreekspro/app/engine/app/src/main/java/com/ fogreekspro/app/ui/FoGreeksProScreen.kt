package com.fogreekspro.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fogreekspro.app.engine.*

private object DarkPalette {
    val Bg = Color(0xFF0B0E14)
    val Card = Color(0xFF131822)
    val CardAlt = Color(0xFF1A2232)
    val TextMain = Color(0xFFF1F5F9)
    val TextSub = Color(0xFF94A3B8)
    val Green = Color(0xFF16C784)
    val Red = Color(0xFFEA3943)
    val Yellow = Color(0xFFF5B942)
    val Blue = Color(0xFF3861FB)
}

private enum class AppTab(val title: String, val icon: ImageVector) {
    HOME("HOME", Icons.Outlined.Home),
    CHAIN("CHAIN", Icons.Outlined.TableChart),
    GREEKS("GREEKS", Icons.Outlined.Calculate),
    IV("IV", Icons.Outlined.ShowChart),
    BAN_LIST("BAN LIST", Icons.Outlined.Gavel),
    WATCH("WATCH", Icons.Outlined.BookmarkBorder),
    SETTINGS("SETTINGS", Icons.Outlined.Settings)
}

@Composable
fun FoGreeksProScreen() {
    val scheme = darkColorScheme(
        primary = DarkPalette.Blue,
        background = DarkPalette.Bg,
        surface = DarkPalette.Card,
        surfaceVariant = DarkPalette.CardAlt,
        onBackground = DarkPalette.TextMain,
        onSurface = DarkPalette.TextMain
    )

    var selectedTab by remember { mutableStateOf(AppTab.GREEKS) }

    MaterialTheme(colorScheme = scheme) {
        Scaffold(
            containerColor = DarkPalette.Bg,
            bottomBar = {
                NavigationBar(containerColor = DarkPalette.Card) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.title) },
                            label = { Text(tab.title, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = DarkPalette.Blue,
                                selectedTextColor = DarkPalette.Blue,
                                unselectedIconColor = DarkPalette.TextSub,
                                unselectedTextColor = DarkPalette.TextSub,
                                indicatorColor = DarkPalette.CardAlt
                            )
                        )
                    }
                }
            }
        ) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "F&O GREEKS PRO — ${selectedTab.title}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DarkPalette.TextMain
                )

                when (selectedTab) {
                    AppTab.GREEKS -> GreeksAndScenarioTab()
                    AppTab.BAN_LIST -> BanListAndExitTab()
                    else -> StatusNoticeCard(
                        title = "${selectedTab.title} Module",
                        statusTag = "DATA INCOMPLETE",
                        message = "Connect authorized broker/NSE Clearing feed in SETTINGS to populate live market rows. Offline calculation engines are active in GREEKS and BAN LIST."
                    )
                }
            }
        }
    }
}

@Composable
private fun GreeksAndScenarioTab() {
    var model by remember { mutableStateOf(ModelType.BSM) }
    var side by remember { mutableStateOf(OptionSide.CE) }
    var spotText by remember { mutableStateOf("24500.0") }
    var strikeText by remember { mutableStateOf("24500.0") }
    var dteText by remember { mutableStateOf("15.0") }
    var ivPctText by remember { mutableStateOf("14.5") }
    var ratePctText by remember { mutableStateOf("6.5") }
    var divPctText by remember { mutableStateOf("1.2") }
    var spotShockPct by remember { mutableStateOf(1.0) }
    var volShockPct by remember { mutableStateOf(2.0) }
    var daysForward by remember { mutableStateOf(1.0) }

    val spec = OptionSpec(
        side = side,
        spot = spotText.toDoubleOrNull() ?: 24500.0,
        futures = null,
        strike = strikeText.toDoubleOrNull() ?: 24500.0,
        yearsToExpiry = kotlin.math.max(0.0, (dteText.toDoubleOrNull() ?: 15.0) / 365.0),
        vol = kotlin.math.max(0.0001, (ivPctText.toDoubleOrNull() ?: 14.5) / 100.0),
        riskFreeRate = (ratePctText.toDoubleOrNull() ?: 6.5) / 100.0,
        dividendYield = (divPctText.toDoubleOrNull() ?: 1.2) / 100.0
    )

    val greeks = QuantAndBanEngine.priceAndGreeks(spec, model)
    val scen = QuantAndBanEngine.simulateScenario(
        base = spec,
        model = model,
        spotPctChange = spotShockPct / 100.0,
        volAbsChange = volShockPct / 100.0,
        daysElapsed = daysForward,
        qty = 1
    )

    Card(colors = CardDefaults.cardColors(containerColor = DarkPalette.Card)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Model & Contract", fontWeight = FontWeight.SemiBold, color = DarkPalette.TextMain)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModelType.entries.forEach { m ->
                    FilterChip(selected = model == m, onClick = { model = m }, label = { Text(m.name) })
                }
                OptionSide.entries.forEach { s ->
                    FilterChip(selected = side == s, onClick = { side = s }, label = { Text(s.name) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = spotText, onValueChange = { spotText = it }, label = { Text("Spot") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = strikeText, onValueChange = { strikeText = it }, label = { Text("Strike") }, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = dteText, onValueChange = { dteText = it }, label = { Text("Days to Exp") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = ivPctText, onValueChange = { ivPctText = it }, label = { Text("IV %") }, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = ratePctText, onValueChange = { ratePctText = it }, label = { Text("Rate %") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = divPctText, onValueChange = { divPctText = it }, label = { Text("Div Yield %") }, modifier = Modifier.weight(1f))
            }
            Text("Theo Price: ${"%.2f".format(greeks.price)}", fontWeight = FontWeight.Bold, color = DarkPalette.Green)
            Text("Delta: ${"%.4f".format(greeks.delta)} | Gamma: ${"%.5f".format(greeks.gamma)}", color = DarkPalette.TextMain)
            Text("Theta/Day: ${"%.4f".format(greeks.thetaPerDay)} | Vega(1%): ${"%.4f".format(greeks.vega1Pct)} | Rho(1%): ${"%.4f".format(greeks.rho1Pct)}", color = DarkPalette.TextSub)
        }
    }

    Card(colors = CardDefaults.cardColors(containerColor = DarkPalette.Card)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Scenario Repricing (Full Reprice)", fontWeight = FontWeight.SemiBold, color = DarkPalette.TextMain)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(-2.0, -1.0, 1.0, 2.0).forEach { pct ->
                    FilterChip(
                        selected = spotShockPct == pct,
                        onClick = { spotShockPct = pct },
                        label = { Text("S ${if (pct > 0) "+" else ""}${pct.toInt()}%") }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(-2.0, 0.0, 2.0, 5.0).forEach { vPct ->
                    FilterChip(
                        selected = volShockPct == vPct,
                        onClick = { volShockPct = vPct },
                        label = { Text("IV ${if (vPct > 0) "+" else ""}${vPct.toInt()}%") }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1.0, 3.0, 5.0, 7.0).forEach { d ->
                    FilterChip(
                        selected = daysForward == d,
                        onClick = { daysForward = d },
                        label = { Text("+${d.toInt()}d") }
                    )
                }
            }
            val pnlColor = if (scen.estPnl >= 0.0) DarkPalette.Green else DarkPalette.Red
            Text("New Theo: ${"%.2f".format(scen.newPrice)} | Change: ${"%.2f".format(scen.diffPrice)}", fontWeight = FontWeight.Bold, color = pnlColor)
            Text("Δ Impact: ${"%.2f".format(scen.deltaImpact)} | Γ Impact: ${"%.2f".format(scen.gammaImpact)}", color = DarkPalette.TextMain)
            Text("Θ Impact: ${"%.2f".format(scen.thetaImpact)} | Vega Impact: ${"%.2f".format(scen.vegaImpact)}", color = DarkPalette.TextSub)
        }
    }
}

@Composable
private fun BanListAndExitTab() {
    var freeFloatText by remember { mutableStateOf("500000000") }
    var addvQtyText by remember { mutableStateOf("8000000") }
    var futEqOiText by remember { mutableStateOf("62000000") }

    val ff = freeFloatText.toDoubleOrNull() ?: 500_000_000.0
    val addv = addvQtyText.toDoubleOrNull() ?: 8_000_000.0
    val oi = futEqOiText.toDoubleOrNull() ?: 62_000_000.0

    val mwpl = QuantAndBanEngine.calculateMwpl(ff, addv)
    val utilPct = if (mwpl > 0.0) (oi / mwpl) * 100.0 else 0.0
    val target80 = 0.80 * mwpl
    val reductionNeeded = kotlin.math.max(0.0, oi - target80)

    Card(colors = CardDefaults.cardColors(containerColor = DarkPalette.Card)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("NSE MWPL & Ban Exit Calculator", fontWeight = FontWeight.SemiBold, color = DarkPalette.TextMain)
            OutlinedTextField(value = freeFloatText, onValueChange = { freeFloatText = it }, label = { Text("Free Float Shares") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = addvQtyText, onValueChange = { addvQtyText = it }, label = { Text("3M ADDV Qty") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = futEqOiText, onValueChange = { futEqOiText = it }, label = { Text("Combined FutEq OI") }, modifier = Modifier.fillMaxWidth())

            Text("Applicable MWPL: ${"%.0f".format(mwpl)}", fontWeight = FontWeight.Bold, color = DarkPalette.TextMain)
            Text("MWPL Utilization: ${"%.2f".format(utilPct)}%", color = if (utilPct >= 95.0) DarkPalette.Red else DarkPalette.Yellow)
            Text("80% Target OI: ${"%.0f".format(target80)}", color = DarkPalette.TextSub)
            Text("Required FutEq OI Reduction: ${"%.0f".format(reductionNeeded)}", fontWeight = FontWeight.Bold, color = if (reductionNeeded > 0.0) DarkPalette.Red else DarkPalette.Green)
            Text(
                text = "Estimated metric only. Official ban entry (>95% EOD) and ban exit (<=80% combined FutEq OI) apply only upon clearing corporation declaration.",
                style = MaterialTheme.typography.bodySmall,
                color = DarkPalette.Yellow
            )
        }
    }
}

@Composable
private fun StatusNoticeCard(title: String, statusTag: String, message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = DarkPalette.Card)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(title, fontWeight = FontWeight.SemiBold, color = DarkPalette.TextMain)
                Text(statusTag, color = DarkPalette.Yellow, style = MaterialTheme.typography.labelSmall)
            }
            Text(message, color = DarkPalette.TextSub, style = MaterialTheme.typography.bodySmall)
        }
    }
}
