package io.singbox.compose.ui.flclash

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.R
import io.singbox.compose.core.LatencyTestBus
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.ui.RegionBadge
import kotlinx.coroutines.delay

private data class FlClashProxyGroup(
    val id: String,
    val name: String,
    val profiles: List<ProxyProfile>,
)

@Composable
internal fun FlClashProxiesScreen(
    snapshot: UiSnapshot,
    callbacks: FlClashCallbacks,
) {
    val latencyState by LatencyTestBus.state.collectAsStateWithLifecycle()
    LaunchedEffect(latencyState.results) {
        if (latencyState.results.isNotEmpty()) {
            delay(350)
            callbacks.onLatencies(latencyState.results)
        }
    }
    val groups = remember(snapshot.subscriptions, snapshot.profiles) {
        buildList {
            add(FlClashProxyGroup("__all__", "全部节点", snapshot.profiles))
            snapshot.subscriptions.forEach { subscription ->
                val profiles = snapshot.profiles.filter { it.subscriptionId == subscription.id }
                if (profiles.isNotEmpty()) {
                    add(FlClashProxyGroup(subscription.id, subscription.name, profiles))
                }
            }
            val local = snapshot.profiles.filter { it.subscriptionId == null }
            if (local.isNotEmpty()) {
                add(FlClashProxyGroup("__local__", "本地节点", local))
            }
        }
    }
    var selectedGroupId by remember { mutableStateOf("__all__") }
    val active = groups.firstOrNull { it.id == selectedGroupId } ?: groups.first()

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(FlClashDimens.GridSpacing),
        verticalArrangement = Arrangement.spacedBy(FlClashDimens.GridSpacing),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "代理",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        "${snapshot.profiles.size} 个节点 · ${snapshot.selectedProfile?.name.orEmpty().ifBlank { "未选择" }}",
                        modifier = Modifier.padding(top = 3.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = callbacks.onRequestLatencyTest,
                    enabled = !latencyState.running,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_speed),
                        contentDescription = if (latencyState.running) {
                            "测速中 ${latencyState.completedCount}/${latencyState.totalCount}"
                        } else {
                            "全部测速"
                        },
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                groups.forEach { group ->
                    val selected = group.id == active.id
                    Surface(
                        onClick = { selectedGroupId = group.id },
                        shape = RoundedCornerShape(FlClashDimens.PillCorner),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        contentColor = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ) {
                        Text(
                            "${group.name} ${group.profiles.size}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        items(
            items = active.profiles,
            key = { it.id },
            span = { GridItemSpan(1) },
        ) { profile ->
            FlClashProxyCard(
                profile = profile,
                selected = profile.id == snapshot.selectedProfileId,
                onClick = { callbacks.onSelectProfile(profile.id) },
                onFavorite = { callbacks.onFavorite(profile.id, !profile.favorite) },
            )
        }
    }
}

@Composable
private fun FlClashProxyCard(
    profile: ProxyProfile,
    selected: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
) {
    val colors = FlClashColors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FlClashDimens.CardCorner))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(FlClashDimens.CardCorner),
        color = if (selected) {
            colors.selectedBackground
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(1.dp, colors.selectedBorder)
        } else {
            null
        },
        shadowElevation = if (selected) 0.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FlClashDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RegionBadge(
                    name = profile.name,
                    size = 30.dp,
                    corner = 9.dp,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.size(7.dp))
                Text(
                    profile.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(FlClashDimens.PillCorner),
                    color = if (selected) {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.66f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                ) {
                    Text(
                        profile.type.label,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    profile.latencyMs?.let { "$it ms" } ?: "未测速",
                    style = MaterialTheme.typography.labelLarge,
                    color = flClashLatencyColor(profile.latencyMs),
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (selected) "当前节点" else "点按切换",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onFavorite),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(
                            if (profile.favorite) R.drawable.ic_star else R.drawable.ic_star_outline,
                        ),
                        contentDescription = if (profile.favorite) "取消收藏" else "收藏",
                        tint = if (profile.favorite) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
