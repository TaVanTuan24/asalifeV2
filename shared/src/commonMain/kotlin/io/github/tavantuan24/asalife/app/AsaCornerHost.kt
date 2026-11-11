package io.github.tavantuan24.asalife.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp3_corner_owned
import io.github.tavantuan24.asalife.resources.wp3_corner_shop
import org.jetbrains.compose.resources.stringResource

@Composable
fun AsaCornerHost(
    section: CornerSection,
    onSectionChange: (CornerSection) -> Unit,
    modifier: Modifier = Modifier,
    owned: @Composable () -> Unit,
    shop: @Composable () -> Unit,
) {
    val holder = rememberSaveableStateHolder()
    Column(modifier.fillMaxSize()) {
        AsaV2Theme(darkTheme = isSystemInDarkTheme()) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
            ) {
                AsaChoiceChip(
                    label = stringResource(Res.string.wp3_corner_owned),
                    selected = section == CornerSection.Owned,
                    onClick = { onSectionChange(CornerSection.Owned) },
                    modifier = Modifier.testTag("corner_owned"),
                )
                AsaChoiceChip(
                    label = stringResource(Res.string.wp3_corner_shop),
                    selected = section == CornerSection.Shop,
                    onClick = { onSectionChange(CornerSection.Shop) },
                    modifier = Modifier.testTag("corner_shop"),
                )
            }
        }
        holder.SaveableStateProvider(section.name) {
            if (section == CornerSection.Owned) owned() else shop()
        }
    }
}
