package com.expensetracker.feature.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.expensetracker.domain.model.Category
import kotlinx.coroutines.launch

// ─── Preset Icons and Colors ──────────────────────────────────────────────────

internal data class CategoryIconOption(val key: String, val imageVector: ImageVector, val label: String)

internal val PRESET_ICONS = listOf(
    CategoryIconOption("restaurant", Icons.Default.Restaurant, "Restaurante"),
    CategoryIconOption("fastfood", Icons.Default.Fastfood, "Comida Rápida"),
    CategoryIconOption("shopping_cart", Icons.Default.ShoppingCart, "Compras"),
    CategoryIconOption("directions_car", Icons.Default.DirectionsCar, "Transporte"),
    CategoryIconOption("movie", Icons.Default.Movie, "Entretenimiento"),
    CategoryIconOption("local_hospital", Icons.Default.LocalHospital, "Salud"),
    CategoryIconOption("receipt_long", Icons.AutoMirrored.Filled.ReceiptLong, "Servicios"),
    CategoryIconOption("home", Icons.Default.Home, "Hogar"),
    CategoryIconOption("school", Icons.Default.School, "Educación"),
    CategoryIconOption("fitness_center", Icons.Default.FitnessCenter, "Deportes"),
    CategoryIconOption("flight", Icons.Default.Flight, "Viajes"),
    CategoryIconOption("pets", Icons.Default.Pets, "Mascotas"),
    CategoryIconOption("work", Icons.Default.Work, "Trabajo"),
    CategoryIconOption("help_outline", Icons.AutoMirrored.Filled.HelpOutline, "Otro"),
)

internal val PRESET_COLORS = listOf(
    "#FF7043", // Deep Orange
    "#42A5F5", // Blue
    "#66BB6A", // Green
    "#AB47BC", // Purple
    "#EF5350", // Red
    "#FFA726", // Orange
    "#26A69A", // Teal
    "#EC407A", // Pink
    "#7E57C2", // Deep Purple
    "#8D6E63", // Brown
    "#78909C", // Blue Grey
    "#9E9E9E", // Grey
)

internal fun getCategoryIconVector(iconKey: String): ImageVector {
    return PRESET_ICONS.find { it.key == iconKey }?.imageVector ?: Icons.AutoMirrored.Filled.HelpOutline
}

internal fun parseHexColor(colorHex: String): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(colorHex))
    }.getOrElse { Color(0xFF9E9E9E) }
}

// ─── Main Screen ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel = hiltViewModel(),
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var isAddingNew by remember { mutableStateOf(false) }
    var categoryToDelete by remember { mutableStateOf<Category?>(null) }

    val sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { isAddingNew = true },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Agregar categoría")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (categories.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No hay categorías disponibles",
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
                        items = categories,
                        key = { it.id },
                    ) { category ->
                        CategoryRow(
                            category = category,
                            onEdit = { editingCategory = category },
                            onDelete = { categoryToDelete = category },
                        )
                    }
                }
            }
        }
    }

    // Add / Edit Bottom Sheet
    if (isAddingNew || editingCategory != null) {
        val target = editingCategory
        ModalBottomSheet(
            onDismissRequest = {
                isAddingNew = false
                editingCategory = null
            },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            AddEditCategoryBottomSheet(
                initialCategory = target,
                onSave = { name, icon, colorHex ->
                    if (target == null) {
                        viewModel.addCategory(name, icon, colorHex)
                    } else {
                        viewModel.updateCategory(
                            target.copy(name = name, icon = icon, colorHex = colorHex)
                        )
                    }
                    scope.launch { sheetState.hide() }.invokeOnCompletion {
                        isAddingNew = false
                        editingCategory = null
                    }
                },
                onDismiss = {
                    scope.launch { sheetState.hide() }.invokeOnCompletion {
                        isAddingNew = false
                        editingCategory = null
                    }
                },
            )
        }
    }

    // Delete Confirmation Dialog
    if (categoryToDelete != null) {
        val cat = categoryToDelete!!
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            title = { Text("Eliminar categoría") },
            text = {
                Text(
                    "¿Estás seguro de que deseas eliminar la categoría \"${cat.name}\"? " +
                    "Las transacciones asociadas se moverán a \"Sin categoría\"."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCategory(cat)
                        categoryToDelete = null
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { categoryToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

// ─── Category Row ─────────────────────────────────────────────────────────────

@Composable
fun CategoryRow(
    category: Category,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val categoryColor = parseHexColor(category.colorHex)
    val iconVector = getCategoryIconVector(category.icon)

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
            // Category Icon with tinted background circle
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(categoryColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = category.name,
                    tint = categoryColor,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Category Name and default tag if applicable
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (category.isDefault) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = "Predeterminada",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Action buttons (hidden for default seeded categories)
            if (!category.isDefault) {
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
}

// ─── Add / Edit Bottom Sheet ──────────────────────────────────────────────────

@Composable
fun AddEditCategoryBottomSheet(
    initialCategory: Category?,
    onSave: (name: String, icon: String, colorHex: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialCategory?.name ?: "") }
    var selectedIcon by remember { mutableStateOf(initialCategory?.icon ?: PRESET_ICONS.first().key) }
    var selectedColor by remember { mutableStateOf(initialCategory?.colorHex ?: PRESET_COLORS.first()) }
    var isError by remember { mutableStateOf(false) }

    val isEditing = initialCategory != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
    ) {
        Text(
            text = if (isEditing) "Editar categoría" else "Nueva categoría",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 16.dp),
        )

        HorizontalDivider()
        Spacer(modifier = Modifier.height(16.dp))

        // Name input
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                if (isError && it.isNotBlank()) isError = false
            },
            label = { Text("Nombre de la categoría") },
            singleLine = true,
            isError = isError,
            supportingText = if (isError) {
                { Text("El nombre no puede estar vacío") }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Icon picker section
        Text(
            text = "Ícono",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PRESET_ICONS.forEach { iconOption ->
                val isSelected = iconOption.key == selectedIcon
                val activeColor = parseHexColor(selectedColor)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) activeColor.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .then(
                            if (isSelected) Modifier.border(2.dp, activeColor, CircleShape)
                            else Modifier
                        )
                        .clickable { selectedIcon = iconOption.key },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = iconOption.imageVector,
                        contentDescription = iconOption.label,
                        tint = if (isSelected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Color picker section
        Text(
            text = "Color",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PRESET_COLORS.forEach { hex ->
                val isSelected = hex.equals(selectedColor, ignoreCase = true)
                val color = parseHexColor(hex)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(color)
                        .then(
                            if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            else Modifier
                        )
                        .clickable { selectedColor = hex },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Seleccionado",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Save & Cancel buttons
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
                    if (name.trim().isBlank()) {
                        isError = true
                    } else {
                        onSave(name.trim(), selectedIcon, selectedColor)
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (isEditing) "Guardar" else "Crear")
            }
        }
    }
}
