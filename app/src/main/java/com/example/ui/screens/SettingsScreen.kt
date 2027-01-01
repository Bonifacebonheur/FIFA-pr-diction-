package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.ApiProviderType
import com.example.data.model.ProviderOptions
import com.example.ui.PredictorUiState
import com.example.ui.components.AlertBanner
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDemo
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonLoss
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.OnEmeraldDark
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: PredictorUiState,
    onSaveConfig: (ApiProviderType, String, Int, ProviderOptions) -> Unit,
    onTestConnection: () -> Unit,
    onClearApiKey: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onResetDemo: () -> Unit,
    onDismissAlert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.config
    var selectedProvider by remember(cfg.provider) { mutableStateOf(cfg.provider) }
    var providerMenuExpanded by remember { mutableStateOf(false) }
    var apiKeyDraft by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    var betsapiLeague by remember(cfg.providerOptions.betsapiLeagueId) {
        mutableStateOf(cfg.providerOptions.betsapiLeagueId)
    }
    var apiFootballLeague by remember(cfg.providerOptions.apiFootballLeagueId) {
        mutableStateOf(cfg.providerOptions.apiFootballLeagueId)
    }
    var apiFootballSeason by remember(cfg.providerOptions.apiFootballSeason) {
        mutableStateOf(cfg.providerOptions.apiFootballSeason)
    }
    var customUpcoming by remember(cfg.providerOptions.customUpcomingUrl) {
        mutableStateOf(cfg.providerOptions.customUpcomingUrl)
    }
    var customResults by remember(cfg.providerOptions.customResultsUrl) {
        mutableStateOf(cfg.providerOptions.customResultsUrl)
    }
    var customHeader by remember(cfg.providerOptions.customAuthHeader) {
        mutableStateOf(cfg.providerOptions.customAuthHeader)
    }
    var minHistoryFloat by remember(cfg.minHistoryMatches) {
        mutableFloatStateOf(cfg.minHistoryMatches.toFloat())
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = SlateCardElevated,
        unfocusedContainerColor = SlateCardElevated,
        focusedBorderColor = EmeraldPrimary,
        unfocusedBorderColor = SlateOutline
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Text(
                text = "Configuration API & Sécurité",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
        }

        item(key = "alert") {
            AlertBanner(alert = state.alert, onDismiss = onDismissAlert)
        }

        // Demo Mode Isolation Card
        item(key = "demo_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = if (cfg.demoMode) AmberContainer.copy(alpha = 0.65f) else SlateCard,
                border = BorderStroke(1.dp, if (cfg.demoMode) AmberDemo.copy(alpha = 0.6f) else SlateOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Mode Démonstration (Isolé)",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (cfg.demoMode) AmberSoft else TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Espace d'essai séparé des vraies statistiques API.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = cfg.demoMode,
                            onCheckedChange = onToggleDemoMode,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AmberSoft,
                                checkedTrackColor = AmberDemo.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.testTag("demo_mode_switch")
                        )
                    }

                    OutlinedButton(
                        onClick = onResetDemo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reset_demo_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Réinitialiser l'historique Démo")
                    }
                }
            }
        }

        // External API Card
        item(key = "api_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, SlateOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = EmeraldSoft, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Fournisseur & Clé API chiffrée",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "Stockée exclusivement sur votre appareil via chiffrement matériel Android Keystore (AES-256-GCM). Jamais écrite dans le code public.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    // Provider selector
                    ExposedDropdownMenuBox(
                        expanded = providerMenuExpanded,
                        onExpandedChange = { providerMenuExpanded = !providerMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedProvider.displayName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Fournisseur API") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerMenuExpanded) },
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("provider_selector_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = providerMenuExpanded,
                            onDismissRequest = { providerMenuExpanded = false }
                        ) {
                            ApiProviderType.entries.forEach { provider ->
                                DropdownMenuItem(
                                    text = { Text(provider.displayName) },
                                    onClick = {
                                        selectedProvider = provider
                                        providerMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Key status badge
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (cfg.hasApiKey) EmeraldContainer else SlateCardElevated,
                        border = BorderStroke(
                            1.dp,
                            if (cfg.hasApiKey) EmeraldPrimary.copy(alpha = 0.5f) else SlateOutline
                        )
                    ) {
                        Text(
                            text = if (cfg.hasApiKey) {
                                "Clé enregistrée : ${cfg.apiKeyMasked}"
                            } else {
                                "Aucune clé enregistrée"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cfg.hasApiKey) EmeraldSoft else TextMuted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    // API key input
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text("Nouvelle clé API") },
                        placeholder = { Text("Laisser vide pour conserver la clé actuelle") },
                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Afficher/Masquer la clé"
                                )
                            }
                        },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("api_key_input")
                    )

                    // Provider-specific fields
                    when (selectedProvider) {
                        ApiProviderType.BETSAPI -> {
                            OutlinedTextField(
                                value = betsapiLeague,
                                onValueChange = { betsapiLeague = it },
                                label = { Text("ID Ligue BetsAPI (optionnel)") },
                                placeholder = { Text("Vide = filtre auto Esoccer / FIFA") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        ApiProviderType.APIFOOTBALL -> {
                            OutlinedTextField(
                                value = apiFootballLeague,
                                onValueChange = { apiFootballLeague = it },
                                label = { Text("ID Ligue API-Football") },
                                placeholder = { Text("Ex: ID ligue virtuelle") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = apiFootballSeason,
                                onValueChange = { apiFootballSeason = it },
                                label = { Text("Saison") },
                                placeholder = { Text("2026") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        ApiProviderType.CUSTOM -> {
                            OutlinedTextField(
                                value = customUpcoming,
                                onValueChange = { customUpcoming = it },
                                label = { Text("URL HTTPS matchs à venir") },
                                placeholder = { Text("https://api.exemple.com/upcoming") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = customResults,
                                onValueChange = { customResults = it },
                                label = { Text("URL HTTPS résultats terminés") },
                                placeholder = { Text("https://api.exemple.com/results") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = customHeader,
                                onValueChange = { customHeader = it },
                                label = { Text("Header d'authentification") },
                                placeholder = { Text("x-api-key ou Authorization") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Min history slider
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Seuil minimal de matchs historiques : ${minHistoryFloat.roundToInt()} matchs / équipe",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Bloque toute prédiction en dessous de ce seuil.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Slider(
                            value = minHistoryFloat,
                            onValueChange = { minHistoryFloat = it },
                            valueRange = 3f..15f,
                            steps = 11,
                            colors = SliderDefaults.colors(
                                thumbColor = EmeraldPrimary,
                                activeTrackColor = EmeraldPrimary
                            ),
                            modifier = Modifier.testTag("min_history_slider")
                        )
                    }

                    // Save button
                    Button(
                        onClick = {
                            onSaveConfig(
                                selectedProvider,
                                apiKeyDraft,
                                minHistoryFloat.roundToInt(),
                                ProviderOptions(
                                    betsapiLeagueId = betsapiLeague,
                                    apiFootballLeagueId = apiFootballLeague,
                                    apiFootballSeason = apiFootballSeason,
                                    customUpcomingUrl = customUpcoming,
                                    customResultsUrl = customResults,
                                    customAuthHeader = customHeader
                                )
                            )
                            apiKeyDraft = ""
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = OnEmeraldDark
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_config_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Enregistrer en sécurité", fontWeight = FontWeight.Bold)
                    }

                    // Test connection button
                    OutlinedButton(
                        onClick = onTestConnection,
                        enabled = !state.isTestingConnection,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_connection_button")
                    ) {
                        if (state.isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.WifiFind, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tester la connexion")
                    }

                    if (cfg.hasApiKey) {
                        OutlinedButton(
                            onClick = onClearApiKey,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = CrimsonContainer.copy(alpha = 0.4f),
                                contentColor = CrimsonSoft
                            ),
                            border = BorderStroke(1.dp, CrimsonLoss.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("clear_api_key_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Supprimer la clé enregistrée")
                        }
                    }
                }
            }
        }

        item(key = "free_notice") {
            Text(
                text = "100 % gratuit • Aucun paiement intégré • Aucune donnée inventée en mode réel.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        item(key = "spacer") { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
