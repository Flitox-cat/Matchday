package com.matchday.app.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.matchday.app.domain.BetCondition
import com.matchday.app.domain.BetCondition.Kind
import com.matchday.app.domain.CustomBet
import com.matchday.app.domain.MarketAnalysis
import com.matchday.app.domain.MatchItem
import com.matchday.app.ui.components.InfoCard
import com.matchday.app.ui.theme.Accent

/** "Your prediction": build any combination of conditions on the final score and get its chance and fair odds. */
@Composable
fun CustomBetCard(item: MatchItem, a: MarketAnalysis) {
    val conds = remember(item.id) { mutableStateListOf<BetCondition>() }
    var kind by rememberSaveable(item.id) { mutableStateOf(Kind.RESULT) }
    var option by rememberSaveable(item.id, kind) { mutableStateOf(defaultOption(kind)) }
    var n by rememberSaveable(item.id, kind) { mutableStateOf(defaultN(kind)) }
    var m by rememberSaveable(item.id, kind) { mutableStateOf(0) }
    fun res(sel: String) = a.markets.firstOrNull { it.market == "1X2" && it.sel == sel }?.probability
    val pH = res("HOME"); val pD = res("DRAW"); val pA = res("AWAY")

    InfoCard {
        Text("Your prediction", style = MaterialTheme.typography.titleMedium)
        Text("Pick what you think will happen (add as many conditions as you like - all must come true) and get its chance and fair odds.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (pH == null || pD == null || pA == null) {
            Text("Data unavailable: this match has no result prediction.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            return@InfoCard
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(Kind.values().toList()) { k -> FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.title) }) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
            items(optionsFor(kind, item)) { (code, text) -> FilterChip(selected = option == code, onClick = { option = code }, label = { Text(text, maxLines = 1) }) }
        }
        if (kind != Kind.RESULT && kind != Kind.BTTS) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Stepper(if (kind == Kind.EXACT) item.homeTeam else when (kind) { Kind.TOTAL -> if (option == "EXACT") "Goals" else "Line"; Kind.MARGIN -> "Goals"; else -> "Goals" },
                    if (kind == Kind.TOTAL && option != "EXACT") "$n.5" else "$n", { n = (n - 1).coerceAtLeast(if (kind == Kind.MARGIN) 1 else 0) }, { n = (n + 1).coerceAtMost(9) })
                if (kind == Kind.EXACT) {
                    Spacer(Modifier.width(12.dp))
                    Stepper(item.awayTeam, "$m", { m = (m - 1).coerceAtLeast(0) }, { m = (m + 1).coerceAtMost(9) })
                }
            }
        }
        val draft = BetCondition(kind, option, n, m)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(draft.label(item.homeTeam, item.awayTeam), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 2)
            Button(onClick = { conds.removeAll { it.kind == draft.kind && it.kind != Kind.HOME_GOALS && it.kind != Kind.AWAY_GOALS && it.kind != Kind.TOTAL }; conds += draft }) { Text("Add") }
        }
        if (conds.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Your prediction", style = MaterialTheme.typography.titleSmall, color = Accent.Blue)
            conds.toList().forEach { c ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("•  " + c.label(item.homeTeam, item.awayTeam), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 2)
                    TextButton(onClick = { conds.remove(c) }) { Text("✕") }
                }
            }
            val p = CustomBet.probability(conds, a.expectedHome, a.expectedAway, pH, pD, pA)
            Spacer(Modifier.height(6.dp))
            if (p < 0.0005) Text("Impossible or almost impossible together (under 0.1%).", style = MaterialTheme.typography.titleSmall, color = Accent.Orange)
            else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Chance ${if (p < 0.01) String.format("%.1f", p * 100) else Math.round(p * 100).toString()}%", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, color = if (p >= 0.6) Accent.Green else if (p >= 0.3) Accent.Orange else Accent.Live, modifier = Modifier.weight(1f))
                    Text("Fair odds ${String.format("%.2f", 1 / p)}", style = MaterialTheme.typography.titleMedium, color = Accent.Purple)
                }
                Text("Fair odds = 1 ÷ chance, not a bookmaker price. A bookmaker price above ${String.format("%.2f", 1 / p)} is better value; below it, the bookmaker's margin is against you.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = { conds.clear() }, modifier = Modifier.padding(top = 4.dp)) { Text("Clear") }
        }
        Text("From this match's expected goals (${String.format("%.1f – %.1f", a.expectedHome, a.expectedAway)}) and result chances; settled on 90 minutes.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Stepper(label: String, value: String, minus: () -> Unit, plus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(end = 4.dp))
        TextButton(onClick = minus) { Text("−") }
        Text(value, style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = plus) { Text("+") }
    }
}

private fun defaultOption(k: Kind) = when (k) {
    Kind.RESULT -> "HOME"; Kind.TOTAL -> "OVER"; Kind.HOME_GOALS, Kind.AWAY_GOALS -> "MIN"; Kind.BTTS -> "YES"; Kind.MARGIN -> "HOME"; Kind.EXACT -> "EXACT"
}

private fun defaultN(k: Kind) = when (k) { Kind.TOTAL -> 2; Kind.HOME_GOALS, Kind.AWAY_GOALS -> 1; Kind.MARGIN -> 2; Kind.EXACT -> 1; else -> 0 }

private fun optionsFor(k: Kind, item: MatchItem): List<Pair<String, String>> = when (k) {
    Kind.RESULT -> listOf("HOME" to "${item.homeTeam} win", "DRAW" to "Draw", "AWAY" to "${item.awayTeam} win", "1X" to "Home or draw", "X2" to "Away or draw", "12" to "No draw")
    Kind.TOTAL -> listOf("OVER" to "Over", "UNDER" to "Under", "EXACT" to "Exactly")
    Kind.HOME_GOALS, Kind.AWAY_GOALS -> listOf("MIN" to "At least", "MAX" to "At most", "EXACT" to "Exactly")
    Kind.BTTS -> listOf("YES" to "Yes", "NO" to "No")
    Kind.MARGIN -> listOf("HOME" to item.homeTeam, "AWAY" to item.awayTeam)
    Kind.EXACT -> listOf("EXACT" to "Score")
}
