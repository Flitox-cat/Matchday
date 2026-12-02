package com.matchday.app.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.matchday.app.domain.GoalProfile
import com.matchday.app.domain.Insight
import com.matchday.app.domain.MarketAnalysis
import com.matchday.app.domain.MarketFamily
import com.matchday.app.domain.MarketPick
import com.matchday.app.domain.MatchItem
import com.matchday.app.ui.Formats
import com.matchday.app.ui.components.Banner
import com.matchday.app.ui.components.EmptyState
import com.matchday.app.ui.components.InfoCard
import com.matchday.app.ui.theme.Accent

private fun pct(x: Double?) = x?.let { "${Math.round(it * 100)}%" } ?: "N/A"
private fun probColor(p: Double) = when { p >= 0.75 -> Accent.Green; p >= 0.6 -> Accent.Orange; else -> Accent.Red }

@Composable
private fun ProbBar(p: Double, color: Color) {
    Box(Modifier.width(60.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(color.copy(alpha = 0.18f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(p.toFloat().coerceIn(0f, 1f)).clip(RoundedCornerShape(3.dp)).background(color))
    }
}

/** Every market ranked from highest to lowest probability (10+ rows), with the top recommendations marked. */
/** Most likely final scores (Overview). */
@Composable
fun ScoreCard(item: MatchItem, a: MarketAnalysis) {
    if (a.scores.isEmpty()) return
    InfoCard {
        Text("Predicted score", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        a.scores.forEachIndexed { idx, s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                val (h, w) = s.score.split("-").let { it.getOrElse(0) { "" } to it.getOrElse(1) { "" } }
                Text("${item.homeTeam} $h – $w ${item.awayTeam}", style = if (idx == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                    fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f), maxLines = 3)
                s.probability?.let { Text("${Math.round(it * 100)}%", style = MaterialTheme.typography.titleSmall, color = Accent.Purple) }
            }
        }
        a.scoreNote?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
    }
}

@Composable
fun TopSelectionsCard(item: MatchItem, a: MarketAnalysis, insights: List<Insight>, compact: Boolean) {
    var showAll by rememberSaveable(item.id, compact) { mutableStateOf(false) }
    val ranked = a.markets.filter { it.probability < com.matchday.app.domain.MarketEngine.MAX_PROB && it.market != "AH" }
    val limit = if (showAll) ranked.size else if (compact) 10 else 15
    val recommended = a.top.map { it.key }.toSet()
    InfoCard {
        Text("Best selections (all markets)", style = MaterialTheme.typography.titleMedium)
        Text(
            "Every market ranked from the highest to the lowest estimated probability. Near-certainties (95%+) are left out because they can't be bet at a useful price. " +
                "★ = recommended (different kinds of bet, 60%+ and a fair price). Tap a row for evidence and risks.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        if (a.top.isEmpty()) {
            Text("NO RECOMMENDATION: ${a.noPickReason ?: "no market is strong enough."} The ranking below is for information only.",
                style = MaterialTheme.typography.bodySmall, color = Accent.Red, modifier = Modifier.padding(bottom = 6.dp))
        }
        ranked.take(limit).forEachIndexed { i, m ->
            RankRow(i + 1, m, recommended.contains(m.key), insights, expandedDefault = !compact && i == 0)
        }
        if (ranked.size > 10) {
            Text(
                if (showAll) "Show less" else "Show all ${ranked.size} markets",
                style = MaterialTheme.typography.labelMedium, color = Accent.Blue,
                modifier = Modifier.padding(top = 8.dp).clickable { showAll = !showAll },
            )
        }
        val best = a.top.firstOrNull()
        val next = ranked.firstOrNull { best != null && it.key != best.key }
        if (best != null && next != null) {
            Text(
                "Why \"${best.label}\" is the main pick: ${pct(best.probability)}, ahead of ${next.label} (${pct(next.probability)}) and the result markets " +
                    "(${item.homeTeam} ${pct(a.markets.firstOrNull { it.market == "1X2" && it.sel == "HOME" }?.probability)}, " +
                    "${item.awayTeam} ${pct(a.markets.firstOrNull { it.market == "1X2" && it.sel == "AWAY" }?.probability)}).",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun RankRow(rank: Int, m: MarketPick, recommended: Boolean, insights: List<Insight>, expandedDefault: Boolean) {
    var open by rememberSaveable(m.key) { mutableStateOf(expandedDefault) }
    val c = probColor(m.probability)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
            .background(if (recommended) c.copy(alpha = 0.10f) else Color.Transparent)
            .clickable { open = !open }.padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$rank", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
            Column(Modifier.weight(1f)) {
                Text((if (recommended) "★ " else "") + m.label, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (recommended) FontWeight.Bold else FontWeight.Normal, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(
                    m.family.label + " · " + (m.odds?.let { "${Formats.odds(it)} ${m.bookmaker ?: ""}" + (m.edge?.let { e -> " (value ${if (e >= 0) "+" else ""}${Math.round(e * 100)}%)" } ?: "") } ?: "1xBet odds: not loaded"),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            ProbBar(m.probability, c)
            Text(pct(m.probability), style = MaterialTheme.typography.titleSmall, color = c, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
        }
        if (open) {
            Label("Statistical evidence", Accent.Blue)
            m.evidence.forEach { Bullet(it) }
            m.injuryShift?.takeIf { kotlin.math.abs(it) >= 0.005 }?.let {
                Label("Injuries & line-ups", Accent.Orange)
                Bullet("Reported absences moved this market by ${if (it > 0) "+" else ""}${Math.round(it * 1000) / 10.0} points.")
            }
            val hist = insights.filter { it.leans.isNotEmpty() }.take(3)
            if (hist.isNotEmpty()) {
                Label("Historical factors", Accent.Purple)
                hist.forEach { Bullet("${it.title}: ${it.impact}") }
            }
            if (m.risks.isNotEmpty()) {
                Label("Risks", Accent.Red)
                m.risks.forEach { Bullet(it) }
            }
        }
    }
}

@Composable
private fun Label(t: String, c: Color) {
    Text(t, style = MaterialTheme.typography.labelMedium, color = c, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun Bullet(t: String) {
    Text("•  $t", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
}

/** Full Markets tab: top selections, team goal profiles, injury impact, every market ranked. */
@Composable
fun MarketsTab(item: MatchItem, state: DetailUiState) {
    val a = state.markets
    if (a == null) {
        EmptyState("Data unavailable", "Market analysis needs a prediction with expected goals (league table or odds for this match).")
        return
    }
    Column {
        if (item.competition.sport == com.matchday.app.domain.SportType.FOOTBALL && item.status == com.matchday.app.domain.MatchStatus.UPCOMING) CustomBetCard(item, a)
        TopSelectionsCard(item, a, state.insights, compact = false)
        ProfilesCard(a)
        InfoCard {
            Text("Injuries, suspensions & line-ups", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            a.injuryNotes.forEach { Bullet(it) }
            Bullet(if (state.extras.lineups.isNotEmpty()) "Line-ups confirmed: see the Squad tab." else "Line-ups not confirmed yet; the analysis updates when you reopen the match closer to kick-off.")
        }
        if (state.history.loading) Banner("Team records still loading: probabilities will update when they arrive.", color = Accent.Purple)
        AllMarketsCard(a)
        InfoCard {
            Text("Not analysed", style = MaterialTheme.typography.titleSmall)
            a.unavailable.forEach { (k, v) -> Bullet("$k: $v") }
        }
    }
}

@Composable
private fun ProfilesCard(a: MarketAnalysis) {
    val rows = listOfNotNull(a.homeAtHome, a.awayAway, a.homeAll, a.awayAll)
    InfoCard {
        Text("How the teams score and concede", style = MaterialTheme.typography.titleMedium)
        Text("Expected goals: ${String.format("%.2f", a.expectedHome)} – ${String.format("%.2f", a.expectedAway)}",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (rows.isEmpty()) {
            Text("Data unavailable (match history not loaded).", style = MaterialTheme.typography.bodySmall); return@InfoCard
        }
        Spacer(Modifier.height(6.dp))
        val cols = listOf<Pair<String, (GoalProfile) -> String>>(
            "Games" to { p -> "${p.games}" },
            "Scored / game" to { p -> String.format("%.1f", p.avgFor) },
            "Conceded / game" to { p -> String.format("%.1f", p.avgAgainst) },
            "Over 1.5" to { p -> pct(p.over15) }, "Over 2.5" to { p -> pct(p.over25) }, "Over 3.5" to { p -> pct(p.over35) },
            "BTTS" to { p -> pct(p.btts) }, "Clean sheets" to { p -> pct(p.cleanSheets) },
            "Failed to score" to { p -> pct(p.failedToScore) }, "Scored 2+" to { p -> pct(p.scored2plus) },
        )
        Row(Modifier.fillMaxWidth()) {
            Text("", modifier = Modifier.weight(1.4f))
            rows.forEach { Text(it.label, style = MaterialTheme.typography.labelSmall, color = Accent.Blue, textAlign = TextAlign.End, maxLines = 2, modifier = Modifier.weight(1f)) }
        }
        cols.forEach { (name, fn) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.4f))
                rows.forEach { Text(fn(it), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.weight(1f)) }
            }
        }
        Text("Last 10 games each, ESPN results. First-/second-half scoring records: Data unavailable in free sources.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun AllMarketsCard(a: MarketAnalysis) {
    InfoCard {
        Text("Every market by type", style = MaterialTheme.typography.titleMedium)
        Text(
            "Probability = goals model blended with the teams' real records (up to 30%). Odds: ${a.priceSource ?: "none loaded"}; markets without a price show N/A.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MarketFamily.values().forEach { fam ->
            val list = a.markets.filter { it.family == fam }
            if (list.isEmpty()) return@forEach
            Spacer(Modifier.height(8.dp))
            Text(fam.label, style = MaterialTheme.typography.titleSmall, color = Accent.Purple)
            list.forEach { m ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(m.label, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    ProbBar(m.probability, probColor(m.probability))
                    Text(pct(m.probability), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(42.dp))
                    Text(m.odds?.let { Formats.odds(it) } ?: "N/A", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.width(46.dp),
                        color = if (m.odds == null) MaterialTheme.colorScheme.onSurfaceVariant else Accent.Green)
                    Text(m.edge?.let { (if (it >= 0) "+" else "") + Math.round(it * 100) + "%" } ?: "", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End,
                        modifier = Modifier.width(40.dp), color = when { m.edge == null -> Color.Unspecified; m.edge!! >= 0.03 -> Accent.Green; m.edge!! < 0 -> Accent.Red; else -> Accent.Orange })
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** Finished match: every prediction saved before kick-off, marked correct, failed or void. */
@Composable
fun PredictionResultsCard(item: MatchItem, res: List<com.matchday.app.data.repo.SettledPrediction>?) {
    val W = com.matchday.app.data.repo.PickTracker.Outcome.WIN
    val L = com.matchday.app.data.repo.PickTracker.Outcome.LOSS
    var filter by androidx.compose.runtime.saveable.rememberSaveable(item.id) { androidx.compose.runtime.mutableStateOf("All") }
    InfoCard {
        Text("Prediction results", style = MaterialTheme.typography.titleMedium)
        if (res == null) {
            Text("No predictions were saved for this match before kick-off (it wasn't opened or analysed in Daily Picks before it started).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@InfoCard
        }
        val won = res.filter { it.outcome == W }; val lost = res.filter { it.outcome == L }
        val other = res.size - won.size - lost.size
        Text("Final score ${item.homeTeam} ${item.homeScore} – ${item.awayScore} ${item.awayTeam}", style = MaterialTheme.typography.bodySmall)
        Text("✅ ${won.size} correct   ❌ ${lost.size} failed" + (if (other > 0) "   ➖ $other void / can't be settled" else ""),
            style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        val strong = res.filter { it.pick.probability >= 0.6 && (it.outcome == W || it.outcome == L) }
        if (strong.isNotEmpty()) Text("Predictions of 60%+: ${strong.count { it.outcome == W }} of ${strong.size} correct", style = MaterialTheme.typography.labelSmall, color = Accent.Purple)
        val rec = res.filter { it.recommended }
        if (rec.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("★ Recommended before kick-off", style = MaterialTheme.typography.titleSmall)
            rec.sortedByDescending { it.pick.probability }.forEach { ResultRow(it) }
        }
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            items(listOf("All", "Correct", "Failed")) { f ->
                androidx.compose.material3.FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f) })
            }
        }
        res.filter { when (filter) { "Correct" -> it.outcome == W; "Failed" -> it.outcome == L; else -> true } }
            .sortedByDescending { it.pick.probability }.forEach { ResultRow(it) }
        Text("Predictions as they stood before kick-off (chance and the real price at that time). Football is settled on 90 minutes; " +
            "markets that need data the free feed doesn't keep (corners, first scorer, quarters) are marked ➖.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun ResultRow(r: com.matchday.app.data.repo.SettledPrediction) {
    val icon = when (r.outcome) {
        com.matchday.app.data.repo.PickTracker.Outcome.WIN -> "✅"
        com.matchday.app.data.repo.PickTracker.Outcome.LOSS -> "❌"
        else -> "➖"
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(icon, modifier = Modifier.padding(end = 8.dp))
        Text(r.pick.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 3)
        Text("${Math.round(r.pick.probability * 100)}%" + (r.pick.odds?.let { " @ " + String.format("%.2f", it) } ?: ""),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
