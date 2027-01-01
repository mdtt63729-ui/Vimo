package aos.vimo.ui.screens.settings.topics

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.TipsAndUpdates
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aos.vimo.R
import aos.vimo.data.recommendation.NeuroTopicCatalog
import aos.vimo.ui.components.settings.SettingsPage
import aos.vimo.ui.components.settings.SettingsTabs
import aos.vimo.ui.components.settings.notice
import aos.vimo.ui.components.shared.VimoConfirmDialog
import aos.vimo.ui.components.shared.VimoConnectedToggleGroup
import aos.vimo.ui.components.shared.VimoPillChip
import aos.vimo.ui.components.shared.VimoPillSection
import aos.vimo.ui.components.shared.VimoToggleOption
import aos.vimo.ui.components.topicCategoryIcon
import aos.vimo.ui.components.topicCategoryNameRes
import aos.vimo.ui.screens.settings.index.TopicsIndex

private val TabsBottomPadding = 8.dp
private val SectionVerticalPadding = 12.dp

/**
 * The topics recommendations lean towards and the ones they avoid. Interests are the same pill
 * clouds as onboarding; blocked topics are typed or picked from suggestions.
 */
@Composable
internal fun TopicPreferencesScreen(
    onBack: (() -> Unit)?,
    highlight: String?,
    tab: String?,
    viewModel: TopicPreferencesViewModel = hiltViewModel(),
) {
    val interests by viewModel.interests.collectAsStateWithLifecycle()
    val blocked by viewModel.blocked.collectAsStateWithLifecycle()
    val blockedPick by viewModel.blockedPick.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(tab ?: SettingsTabs.TOPICS_INTERESTS) }
    val suggestions = stringArrayResource(R.array.settings_block_suggestions).toList()
    val customInterests = interests.filterNot { it in viewModel.catalogueTopics }.sorted()

    blockedPick?.let { topic ->
        VimoConfirmDialog(
            title = stringResource(R.string.topic_blocked_pick_title, topic),
            text = stringResource(R.string.topic_blocked_pick_text),
            confirmLabel = stringResource(R.string.topic_blocked_pick_confirm),
            onConfirm = viewModel::pickBlocked,
            onDismiss = viewModel::dismissBlockedPick,
        )
    }

    SettingsPage(
        title = stringResource(R.string.settings_topics_title),
        onBack = onBack,
        highlight = highlight,
        header = {
            VimoConnectedToggleGroup(
                options =
                    listOf(
                        VimoToggleOption(
                            SettingsTabs.TOPICS_INTERESTS,
                            stringResource(R.string.settings_topics_tab_interests),
                            Icons.Outlined.Favorite,
                        ),
                        VimoToggleOption(
                            SettingsTabs.TOPICS_BLOCKED,
                            stringResource(R.string.settings_topics_tab_blocked),
                            Icons.Outlined.Block,
                        ),
                    ),
                selected = selectedTab,
                onSelected = { selectedTab = it },
                modifier = Modifier.padding(bottom = TabsBottomPadding),
            )
        },
    ) {
        if (selectedTab == SettingsTabs.TOPICS_BLOCKED) {
            notice("topics.blocked.notice", text = { stringResource(R.string.hidden_content_desc) }, icon = Icons.Outlined.Security)
            item(TopicsIndex.block.key) {
                TopicInput(
                    label = stringResource(R.string.block_topic_title),
                    placeholder = stringResource(R.string.block_topic_placeholder),
                    actionLabel = stringResource(R.string.create),
                    onSubmit = viewModel::block,
                )
            }
            val remaining = unblockedSuggestions(suggestions, blocked)
            if (remaining.isNotEmpty()) {
                item(TopicsIndex.quickAdd.key) {
                    TopicChipSection(
                        title = stringResource(R.string.quick_add),
                        modifier = Modifier.padding(vertical = SectionVerticalPadding),
                    ) {
                        TopicSuggestionChips(remaining, onClick = viewModel::block)
                    }
                }
            }
            if (blocked.isNotEmpty()) {
                item("topics.blocked.list") {
                    TopicChipSection(
                        title = stringResource(R.string.currently_blocked),
                        modifier = Modifier.padding(vertical = SectionVerticalPadding),
                    ) {
                        RemovableTopicChips(blocked.sorted(), R.string.desc_unblock_topic, onRemove = viewModel::unblock)
                    }
                }
            }
        } else {
            notice("topics.interests.notice", text = { stringResource(R.string.your_interests_desc) }, icon = Icons.Outlined.TipsAndUpdates)
            NeuroTopicCatalog.TOPIC_CATEGORIES.forEach { category ->
                item("topics.category.${category.name}") {
                    VimoPillSection(
                        title = stringResource(topicCategoryNameRes(category.name)),
                        icon = topicCategoryIcon(category.icon),
                        selectedCount = category.topics.count(interests::contains),
                        modifier = Modifier.padding(vertical = SectionVerticalPadding),
                    ) {
                        category.topics.forEach { topic ->
                            VimoPillChip(label = topic, selected = topic in interests, onClick = { viewModel.toggleInterest(topic) })
                        }
                    }
                }
            }
            if (customInterests.isNotEmpty()) {
                item("topics.custom") {
                    TopicChipSection(
                        title = stringResource(R.string.settings_topics_your_topics),
                        modifier = Modifier.padding(vertical = SectionVerticalPadding),
                    ) {
                        RemovableTopicChips(customInterests, R.string.desc_remove_topic, onRemove = viewModel::removeInterest)
                    }
                }
            }
            item(TopicsIndex.addInterest.key) {
                TopicInput(
                    label = stringResource(R.string.ui_custom_interest_title),
                    placeholder = stringResource(R.string.ui_custom_interest_hint),
                    actionLabel = stringResource(R.string.ui_add_interest),
                    onSubmit = viewModel::addInterest,
                )
            }
        }
    }
}
