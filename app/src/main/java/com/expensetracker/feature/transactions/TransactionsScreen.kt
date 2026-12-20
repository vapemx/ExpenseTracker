package com.expensetracker.feature.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.expensetracker.domain.model.Category
import com.expensetracker.domain.model.TimePeriod
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

// ─── Screen ──────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()

    // Bottom sheet state for editing a transaction's category.
    var editingItem by remember { mutableStateOf<TransactionWithCategory?>(null) }
    val editSheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Delete confirmation dialog
    var itemToDelete by remember { mutableStateOf<TransactionWithCategory?>(null) }

    // Bottom sheet state for adding a new transaction.
    var showAddSheet by remember { mutableStateOf(false) }
    val addSheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val scope = rememberCoroutineScope()

    // Custom date range picker dialog
    var showDateRangePicker by remember { mutableStateOf(false) }

    if (showDateRangePicker) {
        CustomDateRangeDialog(
            onDismiss = { showDateRangePicker = false },
            onConfirm = { startMillis, endMillis ->
                viewModel.selectPeriod(TimePeriod.Custom(startMillis, endMillis))
                showDateRangePicker = false
            },
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddSheet = true }) {
                Icon(Icons.Default.Add, contentDescription = "Agregar transacción")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Period filter chips
            PeriodFilterRow(
                selected = selectedPeriod,
                onSelect = { period ->
                    if (period is TimePeriod.Custom) {
                        showDateRangePicker = true
                    } else {
                        viewModel.selectPeriod(period)
                    }
                },
            )

            HorizontalDivider()

            if (transactions.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Sin transacciones en este período",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = transactions,
                        key = { it.transaction.id },
                    ) { item ->
                        TransactionItem(
                            item = item,
                            onClick = { editingItem = item },
                        )
                    }
                }
            }
        }
    }

    // Delete confirmation dialog
    if (itemToDelete != null) {
        val item = itemToDelete!!
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text("Eliminar transacción") },
            text = { Text("¿Deseas eliminar \"${item.transaction.merchant}\"? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteTransaction(item.transaction)
                    itemToDelete = null
                    // Also close the edit sheet if it was open for this item
                    if (editingItem?.transaction?.id == item.transaction.id) {
                        scope.launch { editSheetState.hide() }.invokeOnCompletion { editingItem = null }
                    }
                }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) { Text("Cancelar") }
            },
        )
    }

    // Edit category bottom sheet
    if (editingItem != null) {
        ModalBottomSheet(
            onDismissRequest = { editingItem = null },
            sheetState = editSheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            EditCategoryBottomSheet(
                categories = categories,
                currentCategoryId = editingItem!!.transaction.categoryId,
                onCategorySelected = { categoryId ->
                    viewModel.updateCategory(editingItem!!.transaction.id, categoryId)
                    scope.launch {
                        editSheetState.hide()
                    }.invokeOnCompletion {
                        editingItem = null
                    }
                },
                onDelete = {
                    val toDelete = editingItem
                    scope.launch { editSheetState.hide() }.invokeOnCompletion {
                        editingItem = null
                        itemToDelete = toDelete
                    }
                },
                onDismiss = {
                    scope.launch { editSheetState.hide() }.invokeOnCompletion { editingItem = null }
                },
            )
        }
    }

    // Add transaction bottom sheet
    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = addSheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            AddTransactionBottomSheet(
                categories = categories,
                onSave = { amount, merchant, categoryId, timestampMillis ->
                    viewModel.addManual(amount, merchant, categoryId, timestampMillis)
                    scope.launch { addSheetState.hide() }.invokeOnCompletion {
                        showAddSheet = false
                    }
                },
                onDismiss = {
                    scope.launch { addSheetState.hide() }.invokeOnCompletion {
                        showAddSheet = false
                    }
                },
            )
        }
    }
}

// ─── Period filter row ────────────────────────────────────────────────────────

private data class PeriodOption(val label: String, val period: TimePeriod)

private val periodOptions = listOf(
    PeriodOption("Semana", TimePeriod.Week),
    PeriodOption("Mes", TimePeriod.Month),
    PeriodOption("Año", TimePeriod.Year),
    PeriodOption("Personalizado", TimePeriod.Custom(0L, 0L)), // sentinel — opens picker
)

@Composable
private fun PeriodFilterRow(
    selected: TimePeriod,
    onSelect: (TimePeriod) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(periodOptions) { option ->
            val isSelected = when {
                option.period is TimePeriod.Custom && selected is TimePeriod.Custom -> true
                else -> selected::class == option.period::class
            }
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option.period) },
                label = { Text(option.label) },
            )
        }
    }
}

// ─── Transaction item ─────────────────────────────────────────────────────────

private val currencyFormat = NumberFormat.getCurrencyInstance(Locale("es", "MX"))
private val dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("es", "MX"))

@Composable
fun TransactionItem(
    item: TransactionWithCategory,
    onClick: () -> Unit,
) {
    val tx = item.transaction
    val category = item.category

    val categoryColor = runCatching {
        Color(android.graphics.Color.parseColor(category?.colorHex ?: "#9E9E9E"))
    }.getOrElse { Color(0xFF9E9E9E) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Category color dot
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(categoryColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(categoryColor),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Merchant + date
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.merchant,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Category chip
                    if (category != null) {
                        CategoryChip(name = category.name, color = categoryColor)
                    }
                    // Date
                    Text(
                        text = Instant.ofEpochMilli(tx.timestamp)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                            .format(dateFormatter),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right side: amount + bank badge
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = currencyFormat.format(tx.amount),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFB00020), // ExpenseRed
                )
                Spacer(modifier = Modifier.height(2.dp))
                BankBadge(bankSource = tx.bankSource)
            }
        }
    }
}

@Composable
private fun CategoryChip(name: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = color.copy(alpha = 0.15f),
    ) {
        Text(
            text = name,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun BankBadge(bankSource: String) {
    val label = when (bankSource) {
        "BBVA" -> "BBVA"
        "HEY_BANCO" -> "Hey Banco"
        "MANUAL" -> "Manual"
        else -> bankSource
    }
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            fontSize = 10.sp,
        )
    }
}

// ─── Edit Category Bottom Sheet ───────────────────────────────────────────────

@Composable
fun EditCategoryBottomSheet(
    categories: List<Category>,
    currentCategoryId: Long,
    onCategorySelected: (Long) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 32.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Cambiar categoría",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(onClick = onDelete) {
                Text("Eliminar", color = MaterialTheme.colorScheme.error)
            }
        }

        HorizontalDivider()
        Spacer(modifier = Modifier.height(8.dp))

        // Category grid — 2 columns using LazyColumn with Row pairs
        val rows = categories.chunked(2)
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(rows) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { category ->
                        val isSelected = category.id == currentCategoryId
                        val catColor = runCatching {
                            Color(android.graphics.Color.parseColor(category.colorHex))
                        }.getOrElse { Color(0xFF9E9E9E) }

                        CategoryGridItem(
                            category = category,
                            color = catColor,
                            isSelected = isSelected,
                            onClick = { onCategorySelected(category.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    // Fill empty last slot if odd number of categories
                    if (rowItems.size < 2) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 8.dp),
        ) {
            Text("Cancelar")
        }
    }
}

@Composable
private fun CategoryGridItem(
    category: Category,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (isSelected) color.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
    val borderColor = if (isSelected) color else Color.Transparent

    Surface(
        modifier = modifier
            .height(56.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        tonalElevation = if (isSelected) 4.dp else 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Text(
                text = category.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ─── Add Transaction Bottom Sheet ─────────────────────────────────────────────

private fun formatDate(epochMillis: Long): String {
    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    return sdf.format(Date(epochMillis))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionBottomSheet(
    categories: List<Category>,
    onSave: (amount: Double, merchant: String, categoryId: Long, timestampMillis: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var amountText by remember { mutableStateOf("") }
    var merchantText by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var timestampMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var amountError by remember { mutableStateOf(false) }
    var merchantError by remember { mutableStateOf(false) }
    var categoryError by remember { mutableStateOf(false) }

    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Date picker dialog
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = timestampMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { timestampMillis = it }
                    showDatePicker = false
                }) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Nueva transacción",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )

        HorizontalDivider()

        // Amount
        OutlinedTextField(
            value = amountText,
            onValueChange = {
                amountText = it
                if (amountError && it.isNotBlank()) amountError = false
            },
            label = { Text("Monto (MXN)") },
            singleLine = true,
            isError = amountError,
            supportingText = if (amountError) { { Text("Ingresa un monto válido mayor a 0") } } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        // Merchant / description
        OutlinedTextField(
            value = merchantText,
            onValueChange = {
                merchantText = it
                if (merchantError && it.isNotBlank()) merchantError = false
            },
            label = { Text("Comercio / Descripción") },
            singleLine = true,
            isError = merchantError,
            supportingText = if (merchantError) { { Text("Ingresa una descripción") } } else null,
            modifier = Modifier.fillMaxWidth(),
        )

        // Category dropdown
        val selectedCategory = categories.find { it.id == selectedCategoryId }
        ExposedDropdownMenuBox(
            expanded = categoryDropdownExpanded,
            onExpandedChange = { categoryDropdownExpanded = it },
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = selectedCategory?.name ?: "",
                onValueChange = {},
                readOnly = true,
                label = { Text("Categoría") },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownExpanded)
                },
                isError = categoryError,
                supportingText = if (categoryError) { { Text("Selecciona una categoría") } } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            )
            ExposedDropdownMenu(
                expanded = categoryDropdownExpanded,
                onDismissRequest = { categoryDropdownExpanded = false },
            ) {
                categories.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(cat.name) },
                        onClick = {
                            selectedCategoryId = cat.id
                            categoryDropdownExpanded = false
                            if (categoryError) categoryError = false
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    )
                }
            }
        }

        // Date
        OutlinedTextField(
            value = formatDate(timestampMillis),
            onValueChange = {},
            readOnly = true,
            label = { Text("Fecha") },
            modifier = Modifier.fillMaxWidth(),
            trailingIcon = {
                TextButton(onClick = { showDatePicker = true }) { Text("Cambiar") }
            }
        )

        // Action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                Text("Cancelar")
            }
            Button(
                onClick = {
                    val amount = amountText.trim().toDoubleOrNull()
                    val amountValid = amount != null && amount > 0.0
                    val merchantValid = merchantText.trim().isNotEmpty()
                    val categoryValid = selectedCategoryId != null

                    amountError = !amountValid
                    merchantError = !merchantValid
                    categoryError = !categoryValid

                    if (amountValid && merchantValid && categoryValid) {
                        onSave(amount!!, merchantText.trim(), selectedCategoryId!!, timestampMillis)
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("Guardar")
            }
        }
    }
}

// ─── Custom Date Range Picker Dialog ─────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomDateRangeDialog(
    onDismiss: () -> Unit,
    onConfirm: (startMillis: Long, endMillis: Long) -> Unit,
) {
    val pickerState = rememberDateRangePickerState()

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                DateRangePicker(
                    state = pickerState,
                    title = { Text("Seleccionar rango", modifier = Modifier.padding(start = 16.dp, top = 8.dp)) },
                    showModeToggle = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancelar") }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            val start = pickerState.selectedStartDateMillis ?: return@TextButton
                            val end = pickerState.selectedEndDateMillis ?: return@TextButton
                            onConfirm(start, end)
                        },
                        enabled = pickerState.selectedStartDateMillis != null &&
                            pickerState.selectedEndDateMillis != null,
                    ) {
                        Text("Confirmar")
                    }
                }
            }
        }
    }
}
