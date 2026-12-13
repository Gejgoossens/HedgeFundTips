package app.hedgefundtips.ui.positions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.hedgefundtips.R
import app.hedgefundtips.domain.market.Instrument
import app.hedgefundtips.domain.portfolio.PositionInputError
import app.hedgefundtips.ui.components.EmptyCard
import app.hedgefundtips.ui.components.GradientButton
import app.hedgefundtips.ui.components.HeaderBlock
import app.hedgefundtips.ui.components.OutlinedBlock
import app.hedgefundtips.ui.theme.HftColors

/** Add a position (search, pick, amounts) or edit/delete one. Closes itself through [onDone] after saving. */
@Composable
fun PositionFormScreen(
    state: PositionFormState,
    actions: PositionFormActions,
    onBack: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(state.done) { if (state.done) onDone() }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    LazyColumn(
        modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = insets.calculateTopPadding() + 8.dp,
            bottom = insets.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            TextButton(onClick = onBack, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("← " + stringResource(R.string.back), color = HftColors.Ink)
            }
        }
        item {
            HeaderBlock {
                val title =
                    if (state.mode == FormMode.Add) R.string.position_add_title else R.string.position_edit_title
                Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, color = HftColors.Ink)
            }
        }
        when {
            state.mode == FormMode.Loading -> Unit
            state.mode == FormMode.NotFound -> item { EmptyCard(stringResource(R.string.position_not_found)) }
            state.selected == null -> searchItems(state, actions)
            else -> formItems(state, state.selected, actions, onDeleteClick = { confirmDelete = true })
        }
        item {
            Text(
                stringResource(R.string.position_local_only),
                style = MaterialTheme.typography.bodySmall,
                color = HftColors.InkSoft,
            )
        }
    }
    if (confirmDelete && state.selected != null) {
        DeleteDialog(
            ticker = state.selected.symbol,
            onConfirm = {
                confirmDelete = false
                actions.onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

private fun LazyListScope.searchItems(state: PositionFormState, actions: PositionFormActions) {
    item {
        OutlinedTextField(
            value = state.query,
            onValueChange = actions.onQueryChange,
            label = { Text(stringResource(R.string.position_search_label)) },
            singleLine = true,
            isError = PositionInputError.INSTRUMENT in state.errors,
            supportingText = errorText(
                PositionInputError.INSTRUMENT in state.errors,
                R.string.position_error_instrument,
            ),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    when {
        state.searchFailed -> item { EmptyCard(stringResource(R.string.position_search_failed)) }
        state.results.isEmpty() && !state.searching && state.query.trim().length >= 2 ->
            item { EmptyCard(stringResource(R.string.position_search_empty)) }
        else -> items(state.results, key = { it.symbol }) { InstrumentRow(it, onClick = { actions.onSelect(it) }) }
    }
}

private fun LazyListScope.formItems(
    state: PositionFormState,
    instrument: Instrument,
    actions: PositionFormActions,
    onDeleteClick: () -> Unit,
) {
    item {
        InstrumentRow(
            instrument,
            onClick = null,
            trailing = if (state.mode == FormMode.Add) {
                { TextButton(onClick = actions.onClearSelection) { Text(stringResource(R.string.position_change)) } }
            } else {
                null
            },
        )
    }
    item {
        AmountField(
            value = state.quantity,
            onValueChange = actions.onQuantityChange,
            label = R.string.position_quantity,
            error = if (PositionInputError.QUANTITY in state.errors) R.string.position_error_quantity else null,
        )
    }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AmountField(
                value = state.price,
                onValueChange = actions.onPriceChange,
                label = R.string.position_price,
                error = if (PositionInputError.PRICE in state.errors) R.string.position_error_price else null,
                modifier = Modifier.weight(2f),
            )
            OutlinedTextField(
                value = state.currency,
                // No forced capitals: "GBp" (pence) must stay typeable; parseCurrency upper-cases the rest.
                onValueChange = actions.onCurrencyChange,
                label = { Text(stringResource(R.string.position_currency)) },
                singleLine = true,
                isError = PositionInputError.CURRENCY in state.errors,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (PositionInputError.STORAGE in state.errors) {
        item { Text(stringResource(R.string.position_error_storage), color = MaterialTheme.colorScheme.error) }
    }
    if (PositionInputError.ALREADY_HELD in state.errors) {
        item { Text(stringResource(R.string.position_error_already_held), color = MaterialTheme.colorScheme.error) }
    }
    if (PositionInputError.CURRENCY in state.errors) {
        item { Text(stringResource(R.string.position_error_currency), color = MaterialTheme.colorScheme.error) }
    }
    item { GradientButton(stringResource(R.string.position_save), onClick = actions.onSave, Modifier.fillMaxWidth()) }
    if (state.mode == FormMode.Edit) {
        item {
            TextButton(onClick = onDeleteClick, modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)) {
                Text(stringResource(R.string.position_delete), color = HftColors.Down)
            }
        }
    }
}

@Composable
private fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: Int,
    error: Int?,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        isError = error != null,
        supportingText = errorText(error != null, error ?: 0),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
    )
}

private fun errorText(show: Boolean, text: Int): (@Composable () -> Unit)? =
    if (show) ({ Text(stringResource(text)) }) else null

@Composable
internal fun InstrumentRow(
    instrument: Instrument,
    onClick: (() -> Unit)?,
    trailing: (@Composable () -> Unit)? = null,
) {
    val clickable = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    OutlinedBlock(Modifier.fillMaxWidth().then(clickable)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(instrument.symbol, style = MaterialTheme.typography.titleMedium, color = HftColors.Ink)
                Text(
                    listOf(instrument.name, instrument.exchange).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = HftColors.InkSoft,
                )
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun DeleteDialog(ticker: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(R.string.position_delete_confirm, ticker)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
            ) { Text(stringResource(R.string.position_delete_yes), color = HftColors.Down) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
