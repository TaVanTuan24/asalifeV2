package io.github.tavantuan24.asalife.feature.placeholder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.not_available_yet
import org.jetbrains.compose.resources.stringResource

@Composable
fun PlaceholderScreen(
    title: String,
    body: String,
    action: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineSmall)
        Text(text = body, style = MaterialTheme.typography.bodyLarge)
        Button(onClick = {}, enabled = false, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(action)
        }
        Text(
            text = stringResource(Res.string.not_available_yet),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
