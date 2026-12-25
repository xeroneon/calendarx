package dev.calendarx.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.ReadState
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.LocalCxColors

/** Common chrome: top bar, optional tool row, status slot, content, bottom bar and FAB. */
@Composable
fun TabScaffold(
    topBar: @Composable () -> Unit,
    toolRow: (@Composable () -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    syncUi: SyncUi,
    readState: ReadState,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    selectedTab: Tab,
    onSelectTab: (Tab) -> Unit,
    fabDescription: String? = null,
    onFab: (() -> Unit)? = null,
    offlineLine1: String = Copy.OFFLINE_SHOWING_SAVED,
    offlineLine2: String? = null,
    showBottomBar: Boolean = true,
    reserveBottomBarSpace: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = LocalCxColors.current
    val zone = java.time.ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.surface),
    ) {
        Column(Modifier.fillMaxSize()) {
            topBar()
            toolRow?.invoke()
            header?.invoke()
            when (readState) {
                ReadState.Loading -> CxSyncRow(Copy.SYNCING, SyncTone.SYNCING, onRefresh, refreshing = true)
                is ReadState.Failed -> CxErrorCard(
                    message = syncUi.error?.message ?: "Unknown error",
                    onRetry = onRefresh,
                    onSettings = onSettings,
                )
                is ReadState.Offline -> CxOfflineBar(
                    line1 = offlineLine1,
                    line2 = offlineLine2 ?: syncUi.offlineLine(now, zone),
                    onRefresh = onRefresh,
                )
                ReadState.Loaded, ReadState.Empty -> CxSyncRow(
                    label = if (syncUi.syncing) Copy.SYNCING else syncUi.syncLabel(now, zone),
                    tone = when {
                        syncUi.syncing -> SyncTone.SYNCING
                        syncUi.isStale(now) -> SyncTone.STALE
                        else -> SyncTone.FRESH
                    },
                    onRefresh = onRefresh,
                    refreshing = syncUi.syncing,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                content = content,
            )
            if (showBottomBar && reserveBottomBarSpace) {
                // Keep the content above the floating bar (height + lift + nav inset).
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .height(CxDims.bottomBar + CxDims.bottomBarLift),
                )
            }
        }
        if (showBottomBar) {
            CxBottomBar(
                selected = selectedTab,
                onSelect = onSelectTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        if (fabDescription != null && onFab != null) {
            CxFab(
                contentDescription = fabDescription,
                onClick = onFab,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(
                        end = CxDims.fabMargin,
                        bottom = CxDims.bottomBar + CxDims.bottomBarLift + CxDims.fabMargin,
                    ),
            )
        }
    }
}
