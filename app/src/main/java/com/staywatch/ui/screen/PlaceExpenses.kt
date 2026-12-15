package com.staywatch.ui.screen

import android.database.SQLException
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.staywatch.data.local.PlaceExpense
import com.staywatch.data.local.TripDao
import com.staywatch.data.local.TripStay
import com.staywatch.ui.components.StayDateField
import com.staywatch.util.parseExpenseAmount
import com.staywatch.util.validatePlaceExpense
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun PlaceExpenses(dao: TripDao, place: TripStay) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }
    var expanded by rememberSaveable(place.id) { mutableStateOf(false) }
    var visibleCount by rememberSaveable(place.id) { mutableIntStateOf(10) }
    val totalFlow = remember(dao, place.id) { dao.observePlaceTotal(place.id).catch { e ->
        if (e is SQLException) error = "Could not load the expense total." else throw e
    } }
    val expensesFlow = remember(dao, place.id, expanded) { (if (expanded) dao.observePlaceExpenses(place.id) else flowOf(emptyList())).catch { e ->
        if (e is SQLException) error = "Could not load expenses." else throw e
    } }
    val fuelFlow = remember(dao, place.id, expanded) { (if (expanded) dao.observePlaceFuel(place.id) else flowOf(emptyList())).catch { e ->
        if (e is SQLException) error = "Could not load fuel expenses." else throw e
    } }
    val total by totalFlow.collectAsState(initial = null)
    val expenses by expensesFlow.collectAsState(initial = null)
    val fuel by fuelFlow.collectAsState(initial = null)
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PlaceExpense?>(null) }
    var deleting by remember { mutableStateOf<PlaceExpense?>(null) }
    var saving by remember { mutableStateOf(false) }

    fun write(operation: suspend () -> Boolean, done: () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                if (operation()) { error = null; done() }
                else {
                    error = "Could not save expense; the place or expense may have been removed."
                    Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                }
            } catch (_: SQLException) {
                error = "Could not save expense. Please try again."
                Toast.makeText(context, error, Toast.LENGTH_LONG).show()
            } finally { saving = false }
        }
    }

    if (editorOpen) {
        ExpenseEditor(place, editing, saving, onDismiss = { if (!saving) editorOpen = false }) { expense ->
            write({
                if (expense.id == 0L) { dao.insertPlaceExpense(expense); true }
                else dao.updatePlaceExpense(expense) == 1
            }) { editorOpen = false }
        }
    }
    deleting?.let { expense ->
        AlertDialog(
            onDismissRequest = { if (!saving) deleting = null },
            title = { Text("Delete expense?") },
            text = { Text("Delete ${expense.category} · ${expenseAmount(expense.amountPaise)}?") },
            confirmButton = { TextButton(enabled = !saving, onClick = {
                write({ dao.deletePlaceExpense(expense.id) == 1 }) { deleting = null }
            }) { Text("Delete") } },
            dismissButton = { TextButton(enabled = !saving, onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
    HorizontalDivider()
    Text("Place expenses", style = MaterialTheme.typography.titleSmall)
    if (total == null) {
        Text(if (error == null) "Loading expenses…" else "Total unavailable")
    } else {
        Text("Total for ${place.place}: ${expenseAmount(total!!)}")
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Row {
        TextButton(onClick = { editing = null; editorOpen = true }) { Text("Add expense") }
        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide expenses" else "View expenses") }
    }
    if (expanded) {
        if (expenses?.isEmpty() == true && fuel?.isEmpty() == true) Text("No expenses yet.")
        val manual = expenses.orEmpty()
        val detected = fuel.orEmpty()
        manual.take(visibleCount).forEach { expense ->
            Text("${expense.date} · ${expense.category} · ${expenseAmount(expense.amountPaise)}")
            if (expense.description.isNotBlank()) Text(expense.description, style = MaterialTheme.typography.bodySmall)
            Row {
                TextButton(onClick = { editing = expense; editorOpen = true }) { Text("Edit expense") }
                TextButton(onClick = { deleting = expense }) { Text("Delete expense") }
            }
        }
        detected.take((visibleCount - manual.size).coerceAtLeast(0)).forEach { expense ->
            Text("${expense.date} · Fuel · ${expenseAmount(expense.amountPaise)}")
            Text("Detected fuel can be removed from trip fuel expenses.", style = MaterialTheme.typography.bodySmall)
        }
        if (manual.size.toLong() + detected.size > visibleCount) {
            TextButton(onClick = { visibleCount += 10 }) { Text("Show more expenses") }
        }
    }
}

@Composable
private fun ExpenseEditor(place: TripStay, expense: PlaceExpense?, saving: Boolean, onDismiss: () -> Unit, onSave: (PlaceExpense) -> Unit) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date()) }
    var date by rememberSaveable(expense?.id, place.id) {
        mutableStateOf(expense?.date ?: if (today in place.fromDate..place.toDate) today else place.fromDate)
    }
    var category by rememberSaveable(expense?.id, place.id) { mutableStateOf(expense?.category.orEmpty()) }
    var description by rememberSaveable(expense?.id, place.id) { mutableStateOf(expense?.description.orEmpty()) }
    var amount by rememberSaveable(expense?.id, place.id) {
        mutableStateOf(expense?.let { String.format(Locale.ROOT, "%d.%02d", it.amountPaise / 100, it.amountPaise % 100) }.orEmpty())
    }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (expense == null) "Add expense for ${place.place}" else "Edit expense") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StayDateField("Payment date", date, { date = it })
                Text("Payment dates can be outside the visit dates, for example advance bookings.", style = MaterialTheme.typography.bodySmall)
                Text("Choose a category or enter your own", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Food", "Stay", "Fuel", "Transport", "Activities", "Other").forEach { option ->
                        FilterChip(selected = category.equals(option, ignoreCase = true), onClick = { category = option },
                            label = { Text(option) })
                    }
                }
                OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount in ₹") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(description, { description = it }, label = { Text("Notes (optional)") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(enabled = !saving, onClick = {
            val paise = parseExpenseAmount(amount)
            val cleanCategory = category.trim()
            val cleanDescription = description.trim()
            error = if (paise == null) "Enter a valid amount above zero, with at most two decimal places."
                else validatePlaceExpense(date, cleanCategory, cleanDescription, paise)
            if (error == null && paise != null) {
                onSave(PlaceExpense(id = expense?.id ?: 0, stayId = place.id, date = date,
                    category = cleanCategory, description = cleanDescription, amountPaise = paise))
            }
        }) { Text("Save") } },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } }
    )
}
