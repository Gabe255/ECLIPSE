package com.eclipse.launcher.feature.game

import com.eclipse.launcher.core.design.grab
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.eclipse.launcher.core.data.GameEntity
import com.eclipse.launcher.core.design.CosmicBackground
import com.eclipse.launcher.core.design.Eclipse
import com.eclipse.launcher.core.design.EclipseButton
import com.eclipse.launcher.core.design.FocusCard
import com.eclipse.launcher.core.library.SystemCatalog

/** Global search across every system's games. */
@Composable
fun SearchScreen(query: String, results: List<GameEntity>, onQuery: (String) -> Unit, onOpen: (GameEntity) -> Unit, onBack: () -> Unit) {
    val c = Eclipse.colors
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { field.grab() }
    CosmicBackground {
        Column(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 28.dp)) {
            Row { Text("SEARCH", style = MaterialTheme.typography.headlineMedium, color = c.text, modifier = Modifier.weight(1f)); EclipseButton("Back", onBack) }
            Spacer(Modifier.height(14.dp))
            BasicTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(color = c.text), cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth().focusRequester(field).border(2.dp, c.accent, RoundedCornerShape(14.dp)).padding(16.dp),
            )
            Spacer(Modifier.height(14.dp))
            if (query.isNotBlank() && results.isEmpty()) Text("No games match \"$query\".", color = c.textDim, style = MaterialTheme.typography.bodyLarge)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(results, key = { it.uri }) { g ->
                    FocusCard(onClick = { onOpen(g) }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(14.dp), focusScale = 1.02f) { f ->
                        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(g.title, style = MaterialTheme.typography.titleMedium, color = if (f) c.text else c.textDim, modifier = Modifier.weight(1f))
                            Text(SystemCatalog.byId(g.systemId)?.name ?: g.systemId, style = MaterialTheme.typography.labelMedium, color = c.textFaint)
                        }
                    }
                }
            }
        }
    }
}
