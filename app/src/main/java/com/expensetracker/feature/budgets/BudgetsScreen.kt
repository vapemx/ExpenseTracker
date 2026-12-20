package com.expensetracker.feature.budgets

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.expensetracker.data.local.dao.BudgetWithCategory
import com.expensetracker.domain.model.Category
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ─── Period options ───────────────────────────────────────────────────────────

private val PERIOD_OPTIONS = listOf("WEEKLY", "MONTHLY", "YEARLY")
private val PERIOD_LABELS = mapOf(
    "WEEKLY" to "Semanal",
    "MONTHLY" to "Mensual",
    "YEARLY" to "Anual",
)

private fun periodLabel(periodType: String) = PERIOD_LABELS[periodType] ?: periodType

private fun formatAmount(amount: Double): String {
    val fmt = NumberFormat.getNumberInstance(Locale("es", "MX"))
    fmt.minimumFractionDigits = 2
    fmt.maximumFractionDigits = 2
    return "$${fmt.format(amount)}"
}

private fun formatDate(epochMillis: Long): String {
    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    return sdf.format(Date(epochMillis))
}

// ─── Main Screen ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(
    viewModel: BudgetsViewModel = hiltViewModel(),
) {
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    var editingBudget by remember { mutableStateOf<BudgetWithCategory?>(null) }
    var isAddingNew by remember { mutableStateOf(false) }
    var budgetToDelete by remember { mutableStateOf<BudgetWithCategory?>(null) }

    val sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Show duplicate-budget error from ViewModel
    LaunchedEffect(Unit) {
        viewModel.duplicateError.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = { isAddingNew = true }) {
                Icon(Icons.Default.Add, contentDescription = "Agregar presupuesto")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (budgets.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No hay presupuestos definidos",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = budgets,
                        key = { it.budget.id },
                    ) { bwc ->
                        BudgetRow(
                            budgetWithCategory = bwc,
                            onEdit = { editingBudget = bwc },
                            onDelete = { budgetToDelete = bwc },
                        )
                    }
                }
            }
        }
    }

    // Add / Edit Bottom Sheet
    if (isAddingNew || editingBudget != null) {
        val target = editingBudget
        ModalBottomSheet(
            onDismissRequest = {
                isAddingNew = false
                editingBudget = null
            },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            AddEditBudgetBottomSheet(
                initialBudget = target,
                categories = categories,
                onSave = { categoryId, limitAmount, periodType, startDate ->
                    if (target == null) {
                        viewModel.addBudget(categoryId, limitAmount, periodType, startDate)
                    } else {
                        viewModel.updateBudget(
                            id = target.budget.id,
                            categoryId = categoryId,
                            limitAmount = limitAmount,
                            periodType = periodType,
                            startDate = startDate,
                        )
                    }
                    scope.launch { sheetState.hide() }.invokeOnCompletion {
                        isAddingNew = false
                        editingBudget = null
                    }
                },
                onDismiss = {
                    scope.launch { sheetState.hide() }.invokeOnCompletion {
                        isAddingNew = false
                        editingBudget = null
                    }
                },
            )
        }
    }

    // Delete Confirmation Dialog
    if (budgetToDelete != null) {
        val bwc = budgetToDelete!!
        val scopeLabel = bwc.categoryName ?: "Global"
        AlertDialog(
            onDismissRequest = { budgetToDelete = null },
            title = { Text("Eliminar presupuesto") },
            text = {
                Text("¿Deseas eliminar el presupuesto \"$scopeLabel\"?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBudget(bwc.budget.id)
                        budgetToDelete = null
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { budgetToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

// ─── Budget Row ───────────────────────────────────────────────────────────────

@Composable
fun BudgetRow(
    budgetWithCategory: BudgetWithCategory,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val budget = budgetWithCategory.budget
    val isGlobal = budget.categoryId == null

    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Scope badge
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isGlobal) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "Global",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    } else {
                        Text(
                            text = budgetWithCategory.categoryName ?: "—",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${formatAmount(budget.limitAmount)}  ·  ${periodLabel(budget.periodType)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Inicio: ${formatDate(budget.startDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Action buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

// ─── Add / Edit Bottom Sheet ──────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditBudgetBottomSheet(
    initialBudget: BudgetWithCategory?,
    categories: List<Category>,
    onSave: (categoryId: Long?, limitAmount: Double, periodType: String, startDate: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val isEditing = initialBudget != null

    // Scope toggle: true = global, false = per-category
    var isGlobal by remember {
        mutableStateOf(initialBudget?.budget?.categoryId == null)
    }

    var selectedCategoryId by remember {
        mutableStateOf(initialBudget?.budget?.categoryId)
    }

    var amountText by remember {
        mutableStateOf(
            if (initialBudget != null) initialBudget.budget.limitAmount.toBigDecimal()
                .stripTrailingZeros().toPlainString()
            else ""
        )
    }

    var selectedPeriod by remember {
        mutableStateOf(initialBudget?.budget?.periodType ?: "MONTHLY")
    }

    var startDate by remember {
        mutableLongStateOf(initialBudget?.budget?.startDate ?: System.currentTimeMillis())
    }

    var amountError by remember { mutableStateOf(false) }
    var categoryError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }

    // DatePicker dialog
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = startDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { startDate = it }
                    showDatePicker = false
                }) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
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
    ) {
        Text(
            text = if (isEditing) "Editar presupuesto" else "Nuevo presupuesto",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 16.dp),
        )

        HorizontalDivider()
        Spacer(modifier = Modifier.height(16.dp))

        // ── Scope toggle ──────────────────────────────────────────────────────
        Text(
            text = "Tipo",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listOf(true to "Global", false to "Por categoría").forEach { (global, label) ->
                val selected = isGlobal == global
                Button(
                    onClick = {
                        isGlobal = global
                        if (global) selectedCategoryId = null
                        categoryError = false
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // ── Category dropdown (visible only for per-category) ─────────────────
        if (!isGlobal) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Categoría",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))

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
                    label = { Text("Seleccionar categoría") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownExpanded)
                    },
                    isError = categoryError,
                    supportingText = if (categoryError) {
                        { Text("Selecciona una categoría") }
                    } else null,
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
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ── Amount field ──────────────────────────────────────────────────────
        OutlinedTextField(
            value = amountText,
            onValueChange = {
                amountText = it
                if (amountError && it.isNotBlank()) amountError = false
            },
            label = { Text("Límite (MXN)") },
            singleLine = true,
            isError = amountError,
            supportingText = if (amountError) {
                { Text("Ingresa un monto válido mayor a 0") }
            } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(16.dp))

        // ── Period selector ───────────────────────────────────────────────────
        Text(
            text = "Período",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            PERIOD_OPTIONS.forEachIndexed { index, period ->
                SegmentedButton(
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = PERIOD_OPTIONS.size,
                    ),
                    onClick = { selectedPeriod = period },
                    selected = selectedPeriod == period,
                    label = { Text(periodLabel(period)) },
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── Start date ────────────────────────────────────────────────────────
        Text(
            text = "Fecha de inicio",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = formatDate(startDate),
            onValueChange = {},
            readOnly = true,
            label = { Text("Inicio del período") },
            modifier = Modifier
                .fillMaxWidth(),
            trailingIcon = {
                TextButton(onClick = { showDatePicker = true }) {
                    Text("Cambiar")
                }
            }
        )

        Spacer(modifier = Modifier.height(24.dp))

        // ── Action buttons ────────────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            ) {
                Text("Cancelar")
            }
            Button(
                onClick = {
                    val amount = amountText.trim().toDoubleOrNull()
                    val amountValid = amount != null && amount > 0.0
                    val categoryValid = isGlobal || selectedCategoryId != null

                    amountError = !amountValid
                    categoryError = !categoryValid

                    if (amountValid && categoryValid) {
                        onSave(
                            if (isGlobal) null else selectedCategoryId,
                            amount!!,
                            selectedPeriod,
                            startDate,
                        )
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (isEditing) "Guardar" else "Crear")
            }
        }
    }
}
