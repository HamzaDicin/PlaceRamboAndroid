package com.placerambo.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

/** Phase 1 only: an empty tab with its title, replaced screen by screen in the next phases. */
@Composable
fun TabPlaceholder(@StringRes title: Int, onSettings: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize()) {
        LogoTopBar(onSettings)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(title), style = MaterialTheme.typography.headlineSmall)
        }
    }
}
