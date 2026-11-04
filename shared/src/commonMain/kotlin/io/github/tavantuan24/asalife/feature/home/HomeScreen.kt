package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.art.artDrawable
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.asa_accessory_description
import io.github.tavantuan24.asalife.resources.asa_celebrating_description
import io.github.tavantuan24.asalife.resources.asa_equipped_description
import io.github.tavantuan24.asalife.resources.asa_happy_description
import io.github.tavantuan24.asalife.resources.asa_idle_description
import io.github.tavantuan24.asalife.resources.asa_outfit_accessory_description
import io.github.tavantuan24.asalife.resources.asa_sleepy_description
import io.github.tavantuan24.asalife.resources.asa_talking_description
import io.github.tavantuan24.asalife.resources.alarm_icon_description
import io.github.tavantuan24.asalife.resources.coin_balance
import io.github.tavantuan24.asalife.resources.coin_icon_description
import io.github.tavantuan24.asalife.resources.home_eyewear
import io.github.tavantuan24.asalife.resources.settings_icon_description
import io.github.tavantuan24.asalife.resources.data_error
import io.github.tavantuan24.asalife.resources.empty_profile
import io.github.tavantuan24.asalife.resources.home_accessory
import io.github.tavantuan24.asalife.resources.home_greeting
import io.github.tavantuan24.asalife.resources.home_outfit
import io.github.tavantuan24.asalife.resources.home_decoration
import io.github.tavantuan24.asalife.resources.open_inventory
import io.github.tavantuan24.asalife.resources.loading_data
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.title_alarms
import io.github.tavantuan24.asalife.resources.title_settings
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun asaDescription(expression: AsaExpression): String = stringResource(
    when (expression) {
        AsaExpression.IDLE -> Res.string.asa_idle_description
        AsaExpression.HAPPY -> Res.string.asa_happy_description
        AsaExpression.SLEEPY -> Res.string.asa_sleepy_description
        AsaExpression.TALKING -> Res.string.asa_talking_description
        AsaExpression.CELEBRATING -> Res.string.asa_celebrating_description
    },
)

@Composable
fun HomeScreen(
    state: HomeUiState,
    onRetry: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInventory: () -> Unit = {},
    onTapAsa: () -> Unit = {},
    character: AsaPresentationState? = null,
    motionAllowed: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (state) {
            HomeUiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.padding(top = 48.dp))
                Text(stringResource(Res.string.loading_data), style = MaterialTheme.typography.bodyLarge)
            }
            HomeUiState.Empty -> {
                Text(stringResource(Res.string.empty_profile), style = MaterialTheme.typography.bodyLarge)
                RetryButton(onRetry)
            }
            HomeUiState.Error -> {
                Text(stringResource(Res.string.data_error), style = MaterialTheme.typography.bodyLarge)
                RetryButton(onRetry)
            }
            is HomeUiState.Content -> HomeContent(
                state,
                onOpenAlarms,
                onOpenSettings,
                onOpenInventory,
                onTapAsa,
                character,
                motionAllowed,
            )
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState.Content,
    onOpenAlarms: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInventory: () -> Unit,
    onTapAsa: () -> Unit,
    character: AsaPresentationState?,
    motionAllowed: Boolean,
) {
    val expression = character?.animation?.expression ?: AsaExpression.IDLE
    val description = characterDescription(state, expression)
    Text(
        text = stringResource(Res.string.home_greeting, state.profile.displayName),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(
            painter = painterResource(artDrawable("icon_asa_coin_256")),
            contentDescription = stringResource(Res.string.coin_icon_description),
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = stringResource(Res.string.coin_balance, state.coinBalance.toString()),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("coin_balance"),
        )
    }
    state.equippedOutfitName?.let { name ->
        Text(
            text = stringResource(Res.string.home_outfit, name),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
    state.equippedAccessoryName?.let { name ->
        Text(
            text = stringResource(Res.string.home_accessory, name),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
    state.equippedEyewearName?.let { name ->
        Text(
            text = stringResource(Res.string.home_eyewear, name),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
    val decorationLines = state.equippedDecorations.map { it.name }.ifEmpty {
        listOfNotNull(state.equippedDecorationName)
    }
    decorationLines.forEach { name ->
        Text(
            text = stringResource(Res.string.home_decoration, name),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
    if (character != null) {
        AsaCharacterStage(
            presentation = character,
            outfitAssetKey = state.equippedOutfitAssetKey,
            accessoryAssetKey = state.equippedAccessoryAssetKey,
            decorationAssetKey = state.equippedDecorationAssetKey,
            outfitName = state.equippedOutfitName,
            accessoryName = state.equippedAccessoryName,
            decorationName = state.equippedDecorationName,
            eyewearAssetKey = state.equippedEyewearAssetKey,
            eyewearName = state.equippedEyewearName,
            decorations = state.equippedDecorations,
            foodName = null,
            onTap = onTapAsa,
            motionAllowed = motionAllowed,
        )
    } else {
        AsaCharacter(
            expression = expression,
            outfitAssetKey = state.equippedOutfitAssetKey ?: AssetCatalog.DEFAULT_OUTFIT,
            accessoryAssetKey = state.equippedAccessoryAssetKey,
            eyewearAssetKey = state.equippedEyewearAssetKey,
            modifier = Modifier
                .size(width = 220.dp, height = 260.dp)
                .testTag("asa_character"),
            contentDescription = description,
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onOpenInventory,
            modifier = Modifier.weight(1f).fillMaxHeight().testTag("open_inventory"),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                stringResource(Res.string.open_inventory),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = onOpenAlarms,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
            ActionIcon(artDrawable("icon_alarm_256"), stringResource(Res.string.alarm_icon_description))
            Text(
                stringResource(Res.string.title_alarms),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = onOpenSettings,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
            ActionIcon(artDrawable("icon_settings_256"), stringResource(Res.string.settings_icon_description))
            Text(
                stringResource(Res.string.title_settings),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActionIcon(resource: org.jetbrains.compose.resources.DrawableResource, description: String) {
    val icon = with(LocalDensity.current) { 28.sp.toDp() }
    Image(
        painter = painterResource(resource),
        contentDescription = description,
        modifier = Modifier
            .size(icon)
            .clip(CircleShape)
            .background(Color.White),
    )
}

@Composable
private fun characterDescription(state: HomeUiState.Content, expression: AsaExpression): String {
    val outfit = state.equippedOutfitName
    val accessory = state.equippedAccessoryName
    return when {
        outfit != null && accessory != null ->
            stringResource(Res.string.asa_outfit_accessory_description, outfit, accessory)
        outfit != null -> stringResource(Res.string.asa_equipped_description, outfit)
        accessory != null -> stringResource(Res.string.asa_accessory_description, accessory)
        else -> asaDescription(expression)
    }
}

@Composable
private fun RetryButton(onRetry: () -> Unit) {
    Button(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(Res.string.retry))
    }
}
