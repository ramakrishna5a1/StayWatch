package com.staywatch.ui.screen

import android.database.SQLException
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.staywatch.data.local.TripCostRow
import com.staywatch.data.local.TripDao
import com.staywatch.data.local.TripStay
import kotlinx.coroutines.flow.catch
import java.util.Locale

internal data class CategoryCost(val category: String, val amountPaise: Long)
internal data class TripCosts(
    val total: Long,
    val unassigned: Long,
    val byPlace: Map<Long, Long>,
    val byCategory: List<CategoryCost>
)

internal fun summarizeTripCosts(rows: List<TripCostRow>): TripCosts {
    val byPlace = mutableMapOf<Long, Long>()
    val byCategory = linkedMapOf<String, CategoryCost>()
    var total = 0L
    var unassigned = 0L
    rows.forEach { row ->
        total += row.amountPaise
        if (row.stayId == null) unassigned += row.amountPaise
        else byPlace[row.stayId] = (byPlace[row.stayId] ?: 0L) + row.amountPaise
        val name = row.category.trim()
        val key = name.lowercase(Locale.ROOT)
        val previous = byCategory[key]
        byCategory[key] = CategoryCost(previous?.category ?: name, (previous?.amountPaise ?: 0L) + row.amountPaise)
    }
    return TripCosts(total, unassigned, byPlace, byCategory.values.sortedByDescending { it.amountPaise })
}

@Composable
internal fun TripCostInsights(dao: TripDao, tripId: Long, places: List<TripStay>?) {
    var error by remember { mutableStateOf<String?>(null) }
    val flow = remember(dao, tripId) { dao.observeTripCosts(tripId).catch { e ->
        if (e is SQLException) error = "Could not load trip costs." else throw e
    } }
    val rows by flow.collectAsState(initial = null)
    val costs = remember(rows) { rows?.let(::summarizeTripCosts) }
    var expanded by rememberSaveable(tripId) { mutableStateOf(false) }
    var visiblePlaces by rememberSaveable(tripId) { mutableIntStateOf(5) }
    var visibleCategories by rememberSaveable(tripId) { mutableIntStateOf(5) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Trip cost insights", style = MaterialTheme.typography.titleMedium)
            Text("Entire trip · all dates", style = MaterialTheme.typography.bodySmall)
            Text(if (costs != null) "Total: ${expenseAmount(costs.total)}"
                else if (error != null) "Total unavailable" else "Loading costs…")
            Text("Includes manual expenses and saved fuel, including automatic matches. Fuel awaiting confirmation is excluded.", style = MaterialTheme.typography.bodySmall)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide breakdown" else "View breakdown") }
            if (expanded && costs != null) {
                Text("By category", style = MaterialTheme.typography.titleSmall)
                if (costs.byCategory.isEmpty()) Text("No expenses yet.")
                costs.byCategory.take(visibleCategories).forEach { category ->
                    Text("${category.category}: ${expenseAmount(category.amountPaise)}")
                }
                if (costs.byCategory.size > visibleCategories) {
                    TextButton(onClick = { visibleCategories += 5 }) { Text("Show more categories") }
                }
                HorizontalDivider()
                Text("By place", style = MaterialTheme.typography.titleSmall)
                if (places == null) Text("Loading places…")
                else {
                    if (places.isEmpty()) Text("No places yet.")
                    places.take(visiblePlaces).forEach { place ->
                        Text("${place.place} (${place.fromDate} to ${place.toDate}): ${expenseAmount(costs.byPlace[place.id] ?: 0L)}")
                    }
                    if (places.size > visiblePlaces) TextButton(onClick = { visiblePlaces += 5 }) { Text("Show more places") }
                }
                if (costs.unassigned > 0) Text("Fuel awaiting place assignment: ${expenseAmount(costs.unassigned)}")
            }
        }
    }
}
