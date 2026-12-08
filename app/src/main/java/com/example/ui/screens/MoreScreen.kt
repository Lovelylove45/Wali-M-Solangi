package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.ExpenseCategory
import com.example.data.local.entity.ExpenseEntity
import com.example.data.preferences.AppLanguage
import com.example.domain.export.ReportTable
import com.example.domain.export.ReportType
import com.example.ui.StoreUiState
import com.example.ui.i18n.LocalAppStrings

@Composable
fun MoreScreen(
    state: StoreUiState,
    initialTab: Int = 0,
    onAddExpense: (ExpenseCategory, String, Double, String) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    buildReportTable: (ReportType) -> ReportTable,
    onLanguageSelected: (AppLanguage) -> Unit,
    onUpdateStoreProfile: (String, String, String) -> Unit,
    onSetPin: (String) -> Unit,
    onRemovePin: () -> Unit,
    onLockNow: () -> Unit,
    onExportBackupJson: suspend () -> Result<String>,
    onRestoreBackupJson: (String, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) {
        selectedTab = initialTab
    }

    val tabs = listOf(
        strings.expensesTab to "more_tab_expenses",
        strings.profitLossTab to "more_tab_pnl",
        strings.reportsTab to "more_tab_reports",
        strings.settingsTab to "more_tab_settings"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            tabs.forEachIndexed { idx, (label, tag) ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) },
                    modifier = Modifier.testTag(tag)
                )
            }
        }

        when (selectedTab) {
            0 -> ExpensesView(
                state = state,
                onAddExpense = onAddExpense,
                onDeleteExpense = onDeleteExpense
            )
            1 -> ProfitAndLossView(state = state)
            2 -> ReportsView(
                buildReportTable = buildReportTable,
                onNotify = onNotify
            )
            else -> SettingsView(
                state = state,
                onLanguageSelected = onLanguageSelected,
                onUpdateStoreProfile = onUpdateStoreProfile,
                onSetPin = onSetPin,
                onRemovePin = onRemovePin,
                onLockNow = onLockNow,
                onExportBackupJson = onExportBackupJson,
                onRestoreBackupJson = onRestoreBackupJson,
                onNotify = onNotify
            )
        }
    }
}
