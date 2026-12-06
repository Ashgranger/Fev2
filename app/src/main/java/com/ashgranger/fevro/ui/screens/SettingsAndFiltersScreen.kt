package com.ashgranger.fevro.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashgranger.fevro.BuildConfig
import com.ashgranger.fevro.R
import com.ashgranger.fevro.data.BrowserPreferencesState
import com.ashgranger.fevro.data.DarkWebpageMode
import com.ashgranger.fevro.data.FilterRuleEntity
import com.ashgranger.fevro.data.FilterSubscriptionEntity
import com.ashgranger.fevro.data.FilterUpdateCadence
import com.ashgranger.fevro.data.ImageLoadingPolicy
import com.ashgranger.fevro.data.ShieldAllowlistEntity
import com.ashgranger.fevro.data.StartupBehavior
import com.ashgranger.fevro.data.ThemeMode
import com.ashgranger.fevro.data.WebCacheMode
import com.ashgranger.fevro.localization.AppLanguage
import com.ashgranger.fevro.localization.LocalAppStrings
import com.ashgranger.fevro.ui.theme.MonoCodeStyle
import com.ashgranger.fevro.ui.theme.ShieldEmerald
import com.ashgranger.fevro.viewmodel.SearchEngine
import com.ashgranger.fevro.viewmodel.SettingsSection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsAndFiltersScreen(
    section: SettingsSection,
    preferences: BrowserPreferencesState,
    searchEngines: List<SearchEngine>,
    filterSubscriptions: List<FilterSubscriptionEntity>,
    userCustomRules: List<FilterRuleEntity>,
    allowlistedHosts: List<ShieldAllowlistEntity>,
    isUpdatingFilters: Boolean,
    isDefaultBrowser: Boolean,
    diagnostics: EngineDiagnosticsInfo,
    onSectionChange: (SettingsSection) -> Unit,
    onUpdatePreferences: ((BrowserPreferencesState) -> BrowserPreferencesState) -> Unit,
    onApplyPrivacyLevel: (com.ashgranger.fevro.data.PrivacyLevel) -> Unit = {},
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onRequestSetDefaultBrowser: () -> Unit,
    onSelectSearchEngine: (String) -> Unit,
    onAddCustomSearchEngine: (name: String, templateUrl: String) -> Unit,
    onDeleteCustomSearchEngine: (String) -> Unit,
    onToggleFilterSubscription: (String, Boolean) -> Unit,
    onAddCustomFilterSubscription: (name: String, url: String) -> Unit,
    onDeleteCustomFilterSubscription: (String) -> Unit,
    onUpdateFilterListsNow: () -> Unit,
    onAddCustomBlockedDomain: (String) -> Unit,
    onRemoveCustomBlockedDomain: (String) -> Unit,
    onRemoveAllowlistedHost: (String) -> Unit,
    onOpenCustomization: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPasswordVault: () -> Unit,
    onOpenFeedback: () -> Unit,
    onClearCacheOnly: () -> Unit,
    onClearAllBrowsingData: () -> Unit,
    onResetAllSitePermissions: () -> Unit,
    onResetAllSettings: () -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    val selectedLanguage = remember(preferences.appLanguageTag) {
        AppLanguage.fromTag(preferences.appLanguageTag)
    }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showAddEngineDialog by remember { mutableStateOf(false) }
    var showAddFilterSubDialog by remember { mutableStateOf(false) }
    var showAddBlockRuleDialog by remember { mutableStateOf(false) }
    var showClearAllDataConfirm by remember { mutableStateOf(false) }
    var showResetSitePermsConfirm by remember { mutableStateOf(false) }
    var showResetAllSettingsConfirm by remember { mutableStateOf(false) }
    var showPrivacySummaryDialog by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    BackHandler(enabled = isSearchActive) {
        isSearchActive = false
        searchQuery = ""
        keyboardController?.hide()
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    val searchResults = remember(
        searchQuery,
        strings,
        selectedLanguage,
        preferences,
        searchEngines,
        isDefaultBrowser,
        diagnostics
    ) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            buildSearchableSettings(
                query = searchQuery,
                strings = strings,
                selectedLanguage = selectedLanguage,
                preferences = preferences,
                searchEngines = searchEngines,
                isDefaultBrowser = isDefaultBrowser,
                diagnostics = diagnostics,
                onUpdatePreferences = onUpdatePreferences,
                onOpenLanguageDialog = { showLanguageDialog = true },
                onOpenCustomization = onOpenCustomization,
                onRequestSetDefaultBrowser = onRequestSetDefaultBrowser,
                onOpenAddSearchEngineDialog = { showAddEngineDialog = true },
                onOpenPasswordVault = onOpenPasswordVault,
                onOpenFeedback = onOpenFeedback,
                onClearCacheOnly = onClearCacheOnly,
                onUpdateFilterListsNow = onUpdateFilterListsNow,
                onOpenAddFilterSubDialog = { showAddFilterSubDialog = true },
                onOpenAddBlockRuleDialog = { showAddBlockRuleDialog = true },
                onRequestClearAllData = { showClearAllDataConfirm = true },
                onOpenDownloads = onOpenDownloads,
                onRequestResetSitePermissions = { showResetSitePermsConfirm = true },
                onRequestResetAllSettings = { showResetAllSettingsConfirm = true },
                onJumpToSection = { targetSection ->
                    onSectionChange(targetSection)
                    isSearchActive = false
                    searchQuery = ""
                    keyboardController?.hide()
                }
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Column {
                    if (isSearchActive) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    isSearchActive = false
                                    searchQuery = ""
                                    keyboardController?.hide()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_search_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Exit settings search"
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search settings…",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                            keyboardActions = KeyboardActions(
                                                onSearch = { keyboardController?.hide() }
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(searchFocusRequester)
                                                .testTag("settings_search_input")
                                        )
                                    }
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { searchQuery = "" },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("settings_search_clear_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Clear search",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_close_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close settings")
                            }
                            Image(
                                painter = painterResource(id = R.drawable.fevro_browser_icon),
                                contentDescription = "Fevro Browser icon",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.settings,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = strings.settingsSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { isSearchActive = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_search_button")
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = "Search settings")
                            }
                            IconButton(
                                onClick = onOpenCustomization,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_jump_customization")
                            ) {
                                Icon(Icons.Filled.Palette, contentDescription = strings.customization)
                            }
                        }
                    }

                    if (!isSearchActive || searchQuery.isBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SettingsSection.entries.forEach { sec ->
                                val selected = section == sec
                                val tabIcon = when (sec) {
                                    SettingsSection.GENERAL -> Icons.Filled.Settings
                                    SettingsSection.ENGINE -> Icons.Filled.Speed
                                    SettingsSection.SHIELD -> Icons.Filled.Shield
                                    SettingsSection.DOWNLOADS -> Icons.Filled.Download
                                    SettingsSection.ADVANCED -> Icons.Filled.Tune
                                }
                                Surface(
                                    onClick = { onSectionChange(sec) },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    },
                                    border = if (selected) null else BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                    ),
                                    modifier = Modifier.testTag("settings_tab_${sec.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = tabIcon,
                                            contentDescription = null,
                                            tint = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = strings.settingsTabLabel(sec),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (isSearchActive && searchQuery.isNotBlank()) {
                    settingsSearchResultsList(
                        query = searchQuery.trim(),
                        results = searchResults,
                        strings = strings,
                        onClearSearch = { searchQuery = "" }
                    )
                } else when (section) {
                    SettingsSection.GENERAL -> {
                        // App Language Picker Card
                        item { SettingsSectionTitle(strings.appLanguageTitle) }
                        item {
                            Surface(
                                onClick = { showLanguageDialog = true },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_language_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Language,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (selectedLanguage == AppLanguage.SYSTEM) {
                                                strings.systemDefaultLabel
                                            } else {
                                                selectedLanguage.nativeName
                                            },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = strings.appLanguageSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = if (selectedLanguage == AppLanguage.SYSTEM) {
                                                "AUTO"
                                            } else {
                                                selectedLanguage.tag.uppercase()
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Unified Appearance Card (merges Theme Mode, Dark Web Pages, Force Dark & Wallpaper)
                        item { SettingsSectionTitle("Appearance") }
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_unified_appearance_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    // App Theme Mode (Dark / AMOLED / System / Light)
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "App Theme",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                            Text(
                                                text = preferences.themeMode.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf(
                                                ThemeMode.SYSTEM to "System",
                                                ThemeMode.LIGHT to "Light",
                                                ThemeMode.DARK to "Dark",
                                                ThemeMode.AMOLED to "AMOLED"
                                            ).forEach { (mode, label) ->
                                                val selected = preferences.themeMode == mode
                                                Surface(
                                                    onClick = { onUpdatePreferences { it.copy(themeMode = mode) } },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("settings_theme_${mode.name.lowercase()}")
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                                    // Dark Web Pages (Off / Auto / Force Dark)
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Web Page Dark Mode",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = when (preferences.darkWebpageMode) {
                                                DarkWebpageMode.OFF -> "Show websites in their original light or dark colors"
                                                DarkWebpageMode.AUTO -> "Follow app dark theme on supported websites"
                                                DarkWebpageMode.ALWAYS -> "Force all websites into dark theme regardless of their CSS"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            DarkWebpageMode.entries.forEach { mode ->
                                                val selected = preferences.darkWebpageMode == mode
                                                val label = when (mode) {
                                                    DarkWebpageMode.OFF -> "Off"
                                                    DarkWebpageMode.AUTO -> "Auto"
                                                    DarkWebpageMode.ALWAYS -> "Force Dark"
                                                }
                                                Surface(
                                                    onClick = {
                                                        onUpdatePreferences {
                                                            it.copy(
                                                                darkWebpageMode = mode,
                                                                forceDarkWebPages = mode == DarkWebpageMode.ALWAYS
                                                            )
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("settings_dark_web_${mode.name.lowercase()}")
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                                    // Wallpaper, Accents & Toolbar Shortcuts entry
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(onClick = onOpenCustomization)
                                            .padding(vertical = 4.dp)
                                            .testTag("settings_wallpaper_shortcut"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Palette,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Accents, Wallpaper & Toolbar Shortcuts",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                            Text(
                                                text = "${preferences.accentPreset.displayName} • ${preferences.startPageWallpaper.label} wallpaper",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Filled.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Default Browser Setting Card
                        item { SettingsSectionTitle(strings.defaultBrowserSection) }
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isDefaultBrowser) {
                                    ShieldEmerald.copy(alpha = 0.10f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isDefaultBrowser) {
                                        ShieldEmerald.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_default_browser_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isDefaultBrowser) Icons.Filled.Check else Icons.Filled.Public,
                                        contentDescription = null,
                                        tint = if (isDefaultBrowser) ShieldEmerald else MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isDefaultBrowser) {
                                                strings.isDefaultBrowserTitle
                                            } else {
                                                strings.setDefaultBrowserTitle
                                            },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = if (isDefaultBrowser) {
                                                strings.isDefaultBrowserSubtitle
                                            } else {
                                                strings.setDefaultBrowserSubtitle
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isDefaultBrowser) {
                                        OutlinedButton(
                                            onClick = onRequestSetDefaultBrowser,
                                            modifier = Modifier.testTag("settings_change_default_browser_button")
                                        ) {
                                            Text(strings.manage)
                                        }
                                    } else {
                                        Button(
                                            onClick = onRequestSetDefaultBrowser,
                                            modifier = Modifier.testTag("settings_set_default_browser_button")
                                        ) {
                                            Text(strings.setDefaultAction)
                                        }
                                    }
                                }
                            }
                        }

                        // Search Engines
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SettingsSectionTitle(strings.searchEngineSection)
                                TextButton(
                                    onClick = { showAddEngineDialog = true },
                                    modifier = Modifier.testTag("add_custom_search_engine_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(strings.addCustom)
                                }
                            }
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    searchEngines.forEach { engine ->
                                        val isSelected = preferences.defaultSearchEngineId == engine.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onSelectSearchEngine(engine.id) }
                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    engine.name,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    engine.searchUrlTemplate,
                                                    style = MonoCodeStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (isSelected) {
                                                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = ShieldEmerald)
                                            }
                                            if (engine.isCustom) {
                                                IconButton(onClick = { onDeleteCustomSearchEngine(engine.id) }) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "Delete custom search engine")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            SettingSwitchRow(
                                title = strings.liveSearchSuggestions,
                                subtitle = "Real-time autocomplete from your selected search engine (paused in Incognito)",
                                checked = preferences.searchSuggestionsEnabled,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(searchSuggestionsEnabled = v) } },
                                tag = "setting_live_search_suggestions"
                            )
                        }

                        // Browsing Defaults
                        item { SettingsSectionTitle(strings.browsingDefaultsSection) }
                        item {
                            SettingSwitchRow(
                                title = strings.requestDesktopByDefault,
                                subtitle = "Open new tabs with full desktop viewport and User-Agent",
                                checked = preferences.defaultDesktopMode,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(defaultDesktopMode = v) } },
                                tag = "setting_default_desktop"
                            )
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(strings.defaultPageTextZoom, style = MaterialTheme.typography.titleSmall)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text("${preferences.defaultTextZoomPercent}%", style = MonoCodeStyle)
                                            TextButton(
                                                onClick = { onUpdatePreferences { it.copy(defaultTextZoomPercent = 100) } },
                                                enabled = preferences.defaultTextZoomPercent != 100,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.testTag("settings_zoom_reset_button")
                                            ) {
                                                Text(strings.reset, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                    Slider(
                                        value = preferences.defaultTextZoomPercent.toFloat(),
                                        onValueChange = { v ->
                                            onUpdatePreferences { it.copy(defaultTextZoomPercent = (v / 5f).roundToInt() * 5) }
                                        },
                                        valueRange = 50f..200f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.primary,
                                            activeTrackColor = MaterialTheme.colorScheme.primary,
                                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            activeTickColor = Color.Transparent,
                                            inactiveTickColor = Color.Transparent
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("settings_zoom_slider")
                                    )
                                }
                            }
                        }

                        // Startup & Tabs Basics
                        item { SettingsSectionTitle("On Startup") }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                StartupBehavior.entries.forEach { behavior ->
                                    SelectableOptionCard(
                                        title = behavior.label,
                                        subtitle = behavior.subtitle,
                                        selected = preferences.startupBehavior == behavior,
                                        onClick = { onUpdatePreferences { it.copy(startupBehavior = behavior) } },
                                        tag = "setting_startup_${behavior.name.lowercase()}"
                                    )
                                }
                            }
                        }
                        item { SettingsSectionTitle("Tabs & Autofill") }
                        item {
                            SettingSwitchRow(
                                title = "Open New Links in Background",
                                subtitle = "Stay on the current tab when opening links in a new tab",
                                checked = preferences.openLinksInBackground,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(openLinksInBackground = v) } },
                                tag = "setting_open_links_background"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Confirm Before Closing All Tabs",
                                subtitle = "Ask before clearing all open tabs in the tab switcher",
                                checked = preferences.confirmCloseAllTabs,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(confirmCloseAllTabs = v) } },
                                tag = "setting_confirm_close_all_tabs"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Form Autofill",
                                subtitle = "Remember form inputs on trusted websites (disabled in Incognito)",
                                checked = preferences.saveFormAutofill,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(saveFormAutofill = v) } },
                                tag = "setting_form_autofill"
                            )
                        }

                        // Local Encrypted Password Manager
                        item { SettingsSectionTitle("Local Encrypted Password Manager") }
                        item {
                            SettingSwitchRow(
                                title = "Enable Password Manager & Auto-Fill",
                                subtitle = "Encrypted locally with AES-256-GCM (never leaves device)",
                                checked = preferences.passwordManagerEnabled,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(passwordManagerEnabled = v) } },
                                tag = "setting_password_manager_enabled"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Offer to Save Passwords",
                                subtitle = "Prompt to save login credentials when signing into HTTPS sites",
                                checked = preferences.autoPromptSavePasswords,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(autoPromptSavePasswords = v) } },
                                tag = "setting_auto_prompt_passwords"
                            )
                        }
                        item {
                            Button(
                                onClick = onOpenPasswordVault,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_open_password_vault")
                            ) {
                                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Open Password Vault (${diagnostics.savedPasswordsCount} saved)")
                            }
                        }

                        // Cross-link to Customization + Feedback
                        item {
                            Surface(
                                onClick = onOpenCustomization,
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_open_customization_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Themes, Start Page & Layout?", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Open Customization for Accent Colors, Omnibox Position & Reader Style",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = onOpenFeedback,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_feedback_button")
                            ) {
                                Icon(Icons.Filled.Feedback, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Send Quick Feedback")
                            }
                        }
                        item { SettingsSectionTitle("About & Privacy") }
                        item {
                            Surface(
                                onClick = { showPrivacySummaryDialog = true },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_about_privacy_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Fevro Browser v${BuildConfig.VERSION_NAME}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "On-device privacy policy, permissions & developer info",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    SettingsSection.ENGINE -> {
                        item { SettingsSectionTitle("Rendering Engine Optimization") }
                        item {
                            SettingSwitchRow(
                                title = "Turbo Speed Mode",
                                subtitle = "Strips heavy ad iframes, prioritizes core scripts, and optimizes page loading",
                                checked = preferences.turboModeEnabled,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(turboModeEnabled = v) } },
                                tag = "setting_turbo_mode"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "CSS & Layout Acceleration",
                                subtitle = "Injects content-visibility: auto hints to accelerate long-page painting",
                                checked = preferences.cssPerfOptimizationEnabled,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(cssPerfOptimizationEnabled = v) } },
                                tag = "setting_css_perf"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Block Automatic Media Playback",
                                subtitle = "Require tap gesture before videos or audio can start playing",
                                checked = preferences.requireUserGestureForMedia,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(requireUserGestureForMedia = v) } },
                                tag = "setting_block_autoplay"
                            )
                        }

                        item { SettingsSectionTitle("Image Loading Policy") }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ImageLoadingPolicy.entries.forEach { policy ->
                                    SelectableOptionCard(
                                        title = policy.label,
                                        subtitle = policy.subtitle,
                                        selected = preferences.imageLoadingPolicy == policy,
                                        onClick = { onUpdatePreferences { it.copy(imageLoadingPolicy = policy) } },
                                        tag = "setting_img_${policy.name.lowercase()}"
                                    )
                                }
                            }
                        }

                        item { SettingsSectionTitle("HTTP & WebView Cache Policy") }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                WebCacheMode.entries.forEach { mode ->
                                    SelectableOptionCard(
                                        title = mode.label,
                                        subtitle = mode.subtitle,
                                        selected = preferences.webCacheMode == mode,
                                        onClick = { onUpdatePreferences { it.copy(webCacheMode = mode) } },
                                        tag = "setting_cache_${mode.name.lowercase()}"
                                    )
                                }
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = onClearCacheOnly,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_clear_cache_only")
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Clear Web Cache Only (Keep Logins)")
                            }
                        }
                    }

                    SettingsSection.SHIELD -> {
                        // One-Tap Privacy Levels (Standard / Strict / Paranoid)
                        item { SettingsSectionTitle("One-Tap Privacy Level") }
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_privacy_level_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Protection Preset",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                            )
                                            Text(
                                                text = "Switches DNS, tracker blocking, cookies & fingerprint shield together",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = ShieldEmerald.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = preferences.privacyLevel.tagline,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = ShieldEmerald,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        com.ashgranger.fevro.data.PrivacyLevel.entries.forEach { level ->
                                            val selected = preferences.privacyLevel == level
                                            Surface(
                                                onClick = { onApplyPrivacyLevel(level) },
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("settings_privacy_level_${level.name.lowercase()}")
                                            ) {
                                                Text(
                                                    text = level.label,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = preferences.privacyLevel.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        item { SettingsSectionTitle("Fevro Shield Ad & Tracker Blocker") }
                        item {
                            SettingSwitchRow(
                                title = "Enable Fevro Shield Globally",
                                subtitle = "${diagnostics.activeFilterRules} active host blocking rules in memory",
                                checked = preferences.shieldEnabledGlobally,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(shieldEnabledGlobally = v) } },
                                tag = "setting_shield_global"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Cosmetic Ad Hiding & Slot Collapse",
                                subtitle = "Hide leftover ad containers, sponsored cards, and collapse empty gaps",
                                checked = preferences.cosmeticBlockingEnabled,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(cosmeticBlockingEnabled = v) } },
                                tag = "setting_cosmetic_blocking"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Strip URL Tracking Parameters",
                                subtitle = "Clean utm_*, fbclid, gclid, and referral tags from navigated links",
                                checked = preferences.stripTrackingParamsEnabled,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(stripTrackingParamsEnabled = v) } },
                                tag = "setting_strip_tracking_params"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Block Popups & Ad Redirects",
                                subtitle = "Stop background popunder windows and click-hijack redirects",
                                checked = preferences.blockPopupsAndRedirects,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(blockPopupsAndRedirects = v) } },
                                tag = "setting_block_popups"
                            )
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Blocking Categories", style = MaterialTheme.typography.titleSmall)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = preferences.blockAds,
                                            onClick = { onUpdatePreferences { it.copy(blockAds = !it.blockAds) } },
                                            label = { Text("Ads") }
                                        )
                                        FilterChip(
                                            selected = preferences.blockTrackers,
                                            onClick = { onUpdatePreferences { it.copy(blockTrackers = !it.blockTrackers) } },
                                            label = { Text("Trackers") }
                                        )
                                        FilterChip(
                                            selected = preferences.blockSocial,
                                            onClick = { onUpdatePreferences { it.copy(blockSocial = !it.blockSocial) } },
                                            label = { Text("Social") }
                                        )
                                        FilterChip(
                                            selected = preferences.blockAnnoyances,
                                            onClick = { onUpdatePreferences { it.copy(blockAnnoyances = !it.blockAnnoyances) } },
                                            label = { Text("Banners") }
                                        )
                                    }
                                }
                            }
                        }

                        // Filter List Subscriptions
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SettingsSectionTitle("Filter Subscriptions")
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { showAddFilterSubDialog = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add URL", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Button(
                                        onClick = onUpdateFilterListsNow,
                                        enabled = !isUpdatingFilters,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("update_filters_now_button")
                                    ) {
                                        if (isUpdatingFilters) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(15.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        } else {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Text("Update", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    filterSubscriptions.forEachIndexed { idx, sub ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    sub.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${sub.ruleCount} rules • Updated ${if (sub.lastUpdatedAt > 0) dateFmt.format(Date(sub.lastUpdatedAt)) else "Pending"}",
                                                    style = MonoCodeStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (!sub.isBuiltIn) {
                                                IconButton(onClick = { onDeleteCustomFilterSubscription(sub.id) }) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "Delete custom filter list")
                                                }
                                            }
                                            Switch(
                                                checked = sub.isEnabled,
                                                onCheckedChange = { onToggleFilterSubscription(sub.id, it) }
                                            )
                                        }
                                        if (idx < filterSubscriptions.lastIndex) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Automatic List Update Cadence", style = MaterialTheme.typography.titleSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterUpdateCadence.entries.forEach { cadence ->
                                            FilterChip(
                                                selected = preferences.filterUpdateCadence == cadence,
                                                onClick = { onUpdatePreferences { it.copy(filterUpdateCadence = cadence) } },
                                                label = { Text(cadence.label) }
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Auto-update on Wi-Fi only", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = preferences.filterUpdateWifiOnly,
                                            onCheckedChange = { v -> onUpdatePreferences { it.copy(filterUpdateWifiOnly = v) } }
                                        )
                                    }
                                }
                            }
                        }

                        // Custom User Block Rules & Allowlist
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SettingsSectionTitle("Custom Block Rules (${userCustomRules.size})")
                                TextButton(onClick = { showAddBlockRuleDialog = true }) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Add Domain")
                                }
                            }
                        }
                        if (userCustomRules.isNotEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        userCustomRules.forEach { rule ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(rule.domain, style = MonoCodeStyle, modifier = Modifier.weight(1f))
                                                IconButton(onClick = { onRemoveCustomBlockedDomain(rule.domain) }) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "Remove rule")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (allowlistedHosts.isNotEmpty()) {
                            item { SettingsSectionTitle("Paused Sites (Allowlist)") }
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        allowlistedHosts.forEach { entry ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(entry.host, style = MonoCodeStyle, modifier = Modifier.weight(1f))
                                                IconButton(onClick = { onRemoveAllowlistedHost(entry.host) }) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "Re-enable shield for site")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Secure DNS (DNS-over-HTTPS)
                        item { SettingsSectionTitle("Secure DNS (DNS-over-HTTPS)") }
                        item {
                            SecureDnsSettingsSection(
                                preferences = preferences,
                                onUpdatePreferences = onUpdatePreferences
                            )
                        }

                        // Privacy & Network Hardening
                        item { SettingsSectionTitle("Privacy & Network Headers") }
                        item {
                            SettingSwitchRow(
                                title = "Safe Browsing Warnings",
                                subtitle = "On-device phishing, homograph & crypto-drainer checks, plus WebView Safe Browsing on supported devices",
                                checked = preferences.safeBrowsingWarningsEnabled,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(safeBrowsingWarningsEnabled = v) } },
                                tag = "setting_safe_browsing_warnings"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "HTTPS-Only Mode",
                                subtitle = "Automatically upgrade insecure HTTP links to encrypted HTTPS",
                                checked = preferences.httpsOnlyMode,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(httpsOnlyMode = v) } },
                                tag = "setting_https_only"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Block Third-Party Cookies",
                                subtitle = "Prevent cross-site tracking cookies across domains",
                                checked = preferences.blockThirdPartyCookies,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(blockThirdPartyCookies = v) } },
                                tag = "setting_block_3p_cookies"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Send Do Not Track (DNT: 1)",
                                subtitle = "Include DNT request header and navigator.doNotTrack signal",
                                checked = preferences.sendDoNotTrack,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(sendDoNotTrack = v) } },
                                tag = "setting_send_dnt"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Send Global Privacy Control (Sec-GPC: 1)",
                                subtitle = "Opt out of personal data sale/sharing via Sec-GPC header and DOM signal",
                                checked = preferences.sendGlobalPrivacyControl,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(sendGlobalPrivacyControl = v) } },
                                tag = "setting_send_gpc"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "WebRTC IP Leak Protection",
                                subtitle = "Restrict WebRTC ICE transport to prevent local IP address exposure",
                                checked = preferences.enableWebRtcProtection,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(enableWebRtcProtection = v) } },
                                tag = "setting_webrtc_protection"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Anti-Fingerprinting Protection",
                                subtitle = "Standardize hardware concurrency and memory signals against trackers",
                                checked = preferences.enableAntiFingerprinting,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(enableAntiFingerprinting = v) } },
                                tag = "setting_anti_fingerprinting"
                            )
                        }
                        item { SettingsSectionTitle("Automatic Cleanup on Exit") }
                        item {
                            SettingSwitchRow(
                                title = "Clear History on Exit",
                                subtitle = "Automatically wipe local browsing history when leaving Fevro Browser",
                                checked = preferences.clearHistoryOnExit,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(clearHistoryOnExit = v) } }
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Clear Cache on Exit",
                                subtitle = "Automatically purge cached web files when closing the app",
                                checked = preferences.clearCacheOnExit,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(clearCacheOnExit = v) } }
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Clear Cookies & Site Storage on Exit",
                                subtitle = "Sign out of websites and clear cookies whenever you close Fevro Browser",
                                checked = preferences.clearCookiesOnExit,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(clearCookiesOnExit = v) } },
                                tag = "setting_clear_cookies_exit"
                            )
                        }
                        item {
                            OutlinedButton(
                                onClick = { showClearAllDataConfirm = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_clear_all_data")
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(8.dp))
                                Text("Clear All History, Cache & Cookies", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    SettingsSection.DOWNLOADS -> {
                        item { SettingsSectionTitle("Download Manager") }
                        item {
                            Button(
                                onClick = onOpenDownloads,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_open_downloads_manager")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Open Downloads Manager (${diagnostics.downloadsCount} files)")
                            }
                        }

                        item { SettingsSectionTitle("Transfer Rules & Queueing") }
                        item {
                            SettingSwitchRow(
                                title = "Download on Wi-Fi Only",
                                subtitle = "Pause new downloads automatically when connected on cellular data",
                                checked = preferences.downloadWifiOnly,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(downloadWifiOnly = v) } },
                                tag = "setting_download_wifi_only"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Ask Before Downloading",
                                subtitle = "Show file name, host, and type confirmation before starting webpage downloads",
                                checked = preferences.askBeforeDownloading,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(askBeforeDownloading = v) } },
                                tag = "setting_ask_before_downloading"
                            )
                        }
                        item {
                            SettingSwitchRow(
                                title = "Auto-Retry Failed Transfers",
                                subtitle = "Automatically retry interrupted network downloads before marking failed",
                                checked = preferences.autoRetryDownloads,
                                onCheckedChange = { v -> onUpdatePreferences { it.copy(autoRetryDownloads = v) } },
                                tag = "setting_auto_retry_downloads"
                            )
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Max Concurrent Downloads: ${preferences.maxConcurrentDownloads}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Additional files queue automatically and start as active slots complete.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        (1..5).forEach { count ->
                                            FilterChip(
                                                selected = preferences.maxConcurrentDownloads == count,
                                                onClick = { onUpdatePreferences { it.copy(maxConcurrentDownloads = count) } },
                                                label = { Text("$count") },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("setting_max_concurrent_$count")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { SettingsSectionTitle("Smart Auto-Naming & Duplicates") }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                com.ashgranger.fevro.data.DownloadDuplicatePolicy.entries.forEach { policy ->
                                    SelectableOptionCard(
                                        title = policy.label,
                                        subtitle = policy.subtitle,
                                        selected = preferences.downloadDuplicatePolicy == policy,
                                        onClick = { onUpdatePreferences { it.copy(downloadDuplicatePolicy = policy) } },
                                        tag = "setting_download_dup_${policy.name.lowercase()}"
                                    )
                                }
                            }
                        }
                    }

                    SettingsSection.ADVANCED -> {
                        advancedSettingsSection(
                            preferences = preferences,
                            diagnostics = diagnostics,
                            onUpdatePreferences = onUpdatePreferences,
                            onRequestResetSitePermissions = { showResetSitePermsConfirm = true },
                            onRequestResetAllSettings = { showResetAllSettingsConfirm = true }
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    if (showPrivacySummaryDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacySummaryDialog = false },
            title = { Text("About Fevro Browser") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • ${BuildConfig.APPLICATION_ID}",
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Fevro Browser is a fast, privacy-first web browser with built-in ad & tracker blocking (Fevro Shield), DNS-over-HTTPS, encrypted local password storage, offline reading list, reader mode with text-to-speech, Picture-in-Picture media controls, and a multi-threaded download manager.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Privacy & Permissions",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "• Your browsing history, bookmarks, open tabs, and AES-256-GCM encrypted passwords stay locally on your device.\n• Fevro Browser contains zero third-party ad networks and disables advertising ID collection.\n• Camera, Microphone, and Location permissions are optional and requested strictly when a website asks for them.\n• Support: ashgranger51@gmail.com",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showPrivacySummaryDialog = false },
                    modifier = Modifier.testTag("settings_about_privacy_close")
                ) {
                    Text("Close")
                }
            }
        )
    }

    if (showAddEngineDialog) {
        var name by remember { mutableStateOf("") }
        var template by remember { mutableStateOf("https://kagi.com/search?q={query}") }
        AlertDialog(
            onDismissRequest = { showAddEngineDialog = false },
            title = { Text("Add Custom Search Engine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Engine Name") }, singleLine = true)
                    OutlinedTextField(
                        value = template,
                        onValueChange = { template = it },
                        label = { Text("Search URL (use {query})") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCustomSearchEngine(name, template)
                        showAddEngineDialog = false
                    },
                    enabled = name.isNotBlank() && template.isNotBlank()
                ) { Text("Add Engine") }
            },
            dismissButton = { TextButton(onClick = { showAddEngineDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddFilterSubDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFilterSubDialog = false },
            title = { Text("Add Filter List URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("List Name") }, singleLine = true)
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Hosts / EasyList URL") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCustomFilterSubscription(name, url)
                        showAddFilterSubDialog = false
                    },
                    enabled = url.isNotBlank()
                ) { Text("Subscribe") }
            },
            dismissButton = { TextButton(onClick = { showAddFilterSubDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddBlockRuleDialog) {
        var domain by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddBlockRuleDialog = false },
            title = { Text("Add Custom Blocked Domain") },
            text = {
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text("Domain (e.g. tracker.example.com)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCustomBlockedDomain(domain)
                        showAddBlockRuleDialog = false
                    },
                    enabled = domain.contains('.')
                ) { Text("Block Domain") }
            },
            dismissButton = { TextButton(onClick = { showAddBlockRuleDialog = false }) { Text("Cancel") } }
        )
    }

    if (showClearAllDataConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllDataConfirm = false },
            title = { Text("Clear All Browsing Data?") },
            text = { Text("This permanently deletes local browsing history, web cache, and site cookies.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearAllDataConfirm = false
                        onClearAllBrowsingData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Clear Now") }
            },
            dismissButton = { TextButton(onClick = { showClearAllDataConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showResetSitePermsConfirm) {
        AlertDialog(
            onDismissRequest = { showResetSitePermsConfirm = false },
            title = { Text("Reset All Site Permissions?") },
            text = { Text("Clears all per-site Camera, Microphone, Location, JavaScript, Cookie, and Autoplay overrides.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetSitePermsConfirm = false
                        onResetAllSitePermissions()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Reset Permissions") }
            },
            dismissButton = { TextButton(onClick = { showResetSitePermsConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showResetAllSettingsConfirm) {
        AlertDialog(
            onDismissRequest = { showResetAllSettingsConfirm = false },
            title = { Text("Reset All Settings?") },
            text = { Text("Restores all browser settings and customization preferences to their defaults. Your bookmarks, passwords, reading list, and downloads are kept.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetAllSettingsConfirm = false
                        onResetAllSettings()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Reset Defaults") }
            },
            dismissButton = { TextButton(onClick = { showResetAllSettingsConfirm = false }) { Text(strings.cancel) } }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(strings.chooseLanguageTitle) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val isSelected = selectedLanguage == lang
                        Surface(
                            onClick = {
                                onSelectAppLanguage(lang)
                                showLanguageDialog = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            border = if (isSelected) {
                                BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("language_option_${lang.tag}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (lang == AppLanguage.SYSTEM) strings.systemDefaultLabel else lang.nativeName,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = lang.englishName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (lang.isRtl) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "RTL",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = ShieldEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showLanguageDialog = false },
                    modifier = Modifier.testTag("language_dialog_close")
                ) {
                    Text(strings.close)
                }
            }
        )
    }
}
