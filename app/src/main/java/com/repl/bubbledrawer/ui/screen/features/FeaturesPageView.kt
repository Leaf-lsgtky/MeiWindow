package com.repl.bubbledrawer.ui.screen.features

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.repl.bubbledrawer.R
import com.repl.bubbledrawer.pin.PinManageActivity
import com.repl.bubbledrawer.ui.component.AnimatedFeatureRow
import com.repl.bubbledrawer.ui.component.CardItem
import com.repl.bubbledrawer.ui.component.FeatureGlyph
import com.repl.bubbledrawer.ui.component.groupedCardItems
import com.repl.bubbledrawer.ui.util.LeadSpacer
import com.repl.bubbledrawer.ui.util.PageBottomSpacer
import com.repl.bubbledrawer.ui.util.PageScaffold

/**
 * Features hub — categorizes all module capabilities into distinct dedicated screens
 * following the HyperMusicCover architecture.
 *
 * Each entry carries a looping glyph that shows what the feature actually does, so the page
 * reads at a glance instead of being eight identical lines of text.
 */
@Composable
fun FeaturesPageView(
    extraBottomPadding: Dp = 0.dp,
) {
    val context = LocalContext.current

    PageScaffold(
        title = stringResource(R.string.tab_features),
        extraBottomPadding = extraBottomPadding,
    ) {
        item(key = "lead") { LeadSpacer() }

        groupedCardItems(
            keyPrefix = "features_list",
            items = listOf(
                featureCard(
                    key = "trigger",
                    glyph = FeatureGlyph.Trigger,
                    titleRes = R.string.features_trigger_title,
                    summaryRes = R.string.features_trigger_summary,
                ) { context.startActivity(Intent(context, TriggerActivity::class.java)) },
                featureCard(
                    key = "fan",
                    glyph = FeatureGlyph.Fan,
                    titleRes = R.string.features_fan_title,
                    summaryRes = R.string.features_fan_summary,
                ) { context.startActivity(Intent(context, FanDockActivity::class.java)) },
                featureCard(
                    key = "panel",
                    glyph = FeatureGlyph.Panel,
                    titleRes = R.string.features_panel_title,
                    summaryRes = R.string.features_panel_summary,
                ) { context.startActivity(Intent(context, MorePanelActivity::class.java)) },
                featureCard(
                    key = "manage",
                    glyph = FeatureGlyph.Manage,
                    titleRes = R.string.features_manage_title,
                    summaryRes = R.string.features_manage_summary,
                ) { context.startActivity(Intent(context, PinManageActivity::class.java)) },
                featureCard(
                    key = "light_open",
                    glyph = FeatureGlyph.LightOpen,
                    titleRes = R.string.features_light_open_title,
                    summaryRes = R.string.features_light_open_summary,
                ) { context.startActivity(Intent(context, LightOpenActivity::class.java)) },
                featureCard(
                    key = "freeform",
                    glyph = FeatureGlyph.Freeform,
                    titleRes = R.string.features_freeform_title,
                    summaryRes = R.string.features_freeform_summary,
                ) { context.startActivity(Intent(context, FreeformActivity::class.java)) },
                featureCard(
                    key = "freeform_extend",
                    glyph = FeatureGlyph.Extend,
                    titleRes = R.string.features_freeform_extend_title,
                    summaryRes = R.string.features_freeform_extend_summary,
                ) { context.startActivity(Intent(context, FreeformExtendActivity::class.java)) },
                featureCard(
                    key = "freeform_other",
                    glyph = FeatureGlyph.Other,
                    titleRes = R.string.features_freeform_other_title,
                    summaryRes = R.string.features_freeform_other_summary,
                ) { context.startActivity(Intent(context, FreeformOtherActivity::class.java)) },
            ),
        )

        item(key = "bottom-spacer") { PageBottomSpacer() }
    }
}

/**
 * One feature entry: a stable key, its demo glyph, and the navigation action.
 *
 * Strings stay as resource IDs here and are resolved inside [CardItem]'s composable content
 * — a plain (non-composable) factory can be called from `listOf`, but `stringResource` cannot.
 */
private fun featureCard(
    key: String,
    glyph: FeatureGlyph,
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
    onClick: () -> Unit,
): CardItem = CardItem(key) {
    AnimatedFeatureRow(
        glyph = glyph,
        title = stringResource(titleRes),
        summary = stringResource(summaryRes),
        onClick = onClick,
    )
}
