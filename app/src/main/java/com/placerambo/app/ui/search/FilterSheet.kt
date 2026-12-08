package com.placerambo.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.placerambo.app.R
import com.placerambo.app.domain.Catalog
import com.placerambo.app.domain.ListingQuery
import com.placerambo.app.ui.components.Labels
import com.placerambo.app.ui.components.cityName

/** The website's filter panel: category, city, deal type, price range, condition. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(initial: ListingQuery, onApply: (ListingQuery) -> Unit, onReset: () -> Unit, onDismiss: () -> Unit) {
    var draft by remember { mutableStateOf(initial) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.filters), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })

            Group(stringResource(R.string.category)) {
                Choice(stringResource(R.string.allCategories), draft.category == null) { draft = draft.copy(category = null) }
                Catalog.categories.forEach { c ->
                    Choice(stringResource(Labels.category(c.slug)), draft.category == c.slug) { draft = draft.copy(category = c.slug) }
                }
            }
            Group(stringResource(R.string.city)) {
                Choice(stringResource(R.string.allCities), draft.city == null) { draft = draft.copy(city = null) }
                Catalog.cities.forEach { c -> Choice(cityName(c), draft.city == c) { draft = draft.copy(city = c) } }
            }
            Group(stringResource(R.string.dealType)) {
                Choice(stringResource(R.string.any), draft.deal == null) { draft = draft.copy(deal = null) }
                Catalog.deals.forEach { d -> Choice(stringResource(Labels.deal(d)), draft.deal == d) { draft = draft.copy(deal = d) } }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${stringResource(R.string.price)} (${stringResource(R.string.currency)})", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PriceField(stringResource(R.string.priceMin), draft.min, Modifier.weight(1f)) { draft = draft.copy(min = it) }
                    PriceField(stringResource(R.string.priceMax), draft.max, Modifier.weight(1f)) { draft = draft.copy(max = it) }
                }
            }

            Group(stringResource(R.string.condition)) {
                Choice(stringResource(R.string.any), draft.condition == null) { draft = draft.copy(condition = null) }
                Catalog.conditions.forEach { c ->
                    Choice(stringResource(Labels.condition(c) ?: R.string.any), draft.condition == c) { draft = draft.copy(condition = c) }
                }
            }

            Row(Modifier.padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onReset, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.reset)) }
                Button(onClick = { onApply(draft) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.apply)) }
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun PriceField(label: String, value: Long?, modifier: Modifier, onChange: (Long?) -> Unit) {
    OutlinedTextField(
        value = value?.toString().orEmpty(),
        // Digits only, like the website (replace(/\D/g, "")).
        onValueChange = { s -> onChange(s.filter(Char::isDigit).take(12).toLongOrNull()) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}
