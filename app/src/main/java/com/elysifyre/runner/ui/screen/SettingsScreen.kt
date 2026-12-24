package com.elysifyre.runner.ui.screen

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.ui.CouiPage
import com.elysifyre.runner.ui.CouiTopBarStyle
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.preference.SwitchPreference

/**
 * Settings page: the COUI settings recipe —
 * `PreferenceCategory` + `Card` + `CardListGroup { item { ... } }`.
 *
 * No hand-made dividers and no padding around row icons; the group draws them.
 */
@Composable
fun SettingsScreen(
    downloadDir: String,
    modifier: Modifier = Modifier,
    blurEnabled: Boolean = true,
    onBlurEnabledChange: (Boolean) -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    CouiPage(
        title = stringResource(R.string.settings_title),
        modifier = modifier,
        topBarStyle = CouiTopBarStyle.SettingsHome,
        bottomBar = bottomBar,
    ) {
        item(key = "download_category") {
            PreferenceCategory(title = stringResource(R.string.settings_section_download))
        }
        item(key = "download_card") {
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_download_dir),
                            summary = downloadDir,
                            onClick = {},
                        )
                    }
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.settings_blur),
                            checked = blurEnabled,
                            onCheckedChange = onBlurEnabledChange,
                        )
                    }
                }
            }
        }

        item(key = "about_category") {
            PreferenceCategory(title = stringResource(R.string.settings_section_about))
        }
        item(key = "about_card") {
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_engine),
                            summary = stringResource(R.string.settings_engine_summary),
                            onClick = {},
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_open_source),
                            onClick = {},
                        )
                    }
                }
            }
        }
    }
}
