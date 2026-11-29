package com.example.ui.screens.jobs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.SearchCatalogs
import com.example.domain.model.SearchFilters
import com.example.domain.model.SelectOption
import com.example.ui.theme.LocalEmpleoColors
import com.example.ui.theme.LucideIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiltersBottomSheet(
    initialFilters: SearchFilters,
    catalogs: SearchCatalogs,
    cities: List<SelectOption>,
    loadingCities: Boolean,
    onProvinceChanged: (String) -> Unit,
    onApply: (SearchFilters) -> Unit,
    onCreateAlert: (SearchFilters) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalEmpleoColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var vacante by remember(initialFilters) { mutableStateOf(initialFilters.vacante) }
    var codigo by remember(initialFilters) { mutableStateOf(initialFilters.ofertaNumero) }
    var provincia by remember(initialFilters) { mutableStateOf(initialFilters.provincia) }
    var ciudad by remember(initialFilters) { mutableStateOf(initialFilters.ciudad) }
    var area by remember(initialFilters) { mutableStateOf(initialFilters.area) }
    var remuneracion by remember(initialFilters) { mutableStateOf(initialFilters.remuneracion) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.textSecondary.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filtros de búsqueda",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary
                )
                TextButton(
                    onClick = {
                        onClear()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("clear_filters_button")
                ) {
                    Text("Limpiar", color = colors.textSecondary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.emerald,
                unfocusedBorderColor = colors.border,
                focusedContainerColor = colors.control,
                unfocusedContainerColor = colors.control,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = colors.emerald
            )

            OutlinedTextField(
                value = vacante,
                onValueChange = { vacante = it },
                label = { Text("Cargo o palabra clave") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = codigo,
                onValueChange = { codigo = it },
                label = { Text("Código de oferta (ej. OFERTA-2026-...)") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            SelectDropdownField(
                label = "Provincia",
                selectedValue = provincia,
                options = catalogs.provinces.ifEmpty { listOf(SelectOption("-1", "Todas")) },
                onSelect = { selected ->
                    provincia = selected
                    ciudad = "-1"
                    onProvinceChanged(selected)
                }
            )

            if (loadingCities) {
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.emerald,
                    trackColor = colors.control
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            SelectDropdownField(
                label = "Ciudad / Cantón",
                selectedValue = ciudad,
                options = cities.ifEmpty { listOf(SelectOption("-1", "Todas")) },
                enabled = provincia != "-1",
                onSelect = { ciudad = it }
            )

            Spacer(modifier = Modifier.height(12.dp))

            SelectDropdownField(
                label = "Área laboral",
                selectedValue = area,
                options = catalogs.areas.ifEmpty { listOf(SelectOption("-1", "Todas")) },
                onSelect = { area = it }
            )

            Spacer(modifier = Modifier.height(12.dp))

            SelectDropdownField(
                label = "Remuneración",
                selectedValue = remuneracion,
                options = catalogs.salaries.ifEmpty { listOf(SelectOption("-1", "Todos")) },
                onSelect = { remuneracion = it }
            )

            Spacer(modifier = Modifier.height(22.dp))

            val currentFilters = SearchFilters(
                vacante = vacante.trim(),
                ofertaNumero = codigo.trim(),
                provincia = provincia,
                ciudad = ciudad,
                area = area,
                remuneracion = remuneracion,
                pagina = 1
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onCreateAlert(currentFilters)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("create_alert_from_filters_button")
                ) {
                    Icon(
                        imageVector = LucideIcons.Bell,
                        contentDescription = null,
                        tint = colors.emerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Crear alerta", color = colors.emerald)
                }

                Button(
                    onClick = {
                        onApply(currentFilters)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.emerald,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("apply_filters_button")
                ) {
                    Text("Aplicar filtros")
                }
            }
        }
    }
}

@Composable
fun SelectDropdownField(
    label: String,
    selectedValue: String,
    options: List<SelectOption>,
    enabled: Boolean = true,
    onSelect: (String) -> Unit
) {
    val colors = LocalEmpleoColors.current
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.value == selectedValue }?.label ?: "Todas"

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (enabled) colors.control else colors.control.copy(alpha = 0.5f))
                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                .clickable(enabled = enabled) { expanded = true }
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (enabled) colors.textPrimary else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = LucideIcons.ChevronDown,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(colors.card)
                .heightIn(max = 320.dp)
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label,
                            color = if (option.value == selectedValue) colors.emerald else colors.textPrimary,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(option.value)
                    }
                )
            }
        }
    }
}
