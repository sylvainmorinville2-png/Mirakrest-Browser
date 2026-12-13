package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.security.ProxMintApiClient
import com.example.ui.theme.MonoFontFamily

data class MiraketNetworkUiState(
    val isProxMintBusy: Boolean = false,
    val proxMintAccount: ProxMintAccountSnapshot? = null,
    val proxMintUsage: ProxMintUsageSummary? = null,
    val proxMintCheckResult: ProxMintCheckResult? = null,
    val proxMintGeneratedLines: List<String> = emptyList(),
    val proxMintStatusMessage: String = "",
    val proxMintErrorMessage: String = "",
    val isDnsProbeRunning: Boolean = false,
    val dnsProbeResult: DnsProbeResult? = null,
    val isWebRtcTestRunning: Boolean = false,
    val webRtcLeakReport: WebRtcLeakTestReport? = null
)

/**
 * Standalone Miraket Network Submenu:
 * 1. ProxMint Residential Proxy (Country / Province-State / City targeting + SOCKS5 or HTTP/HTTPS)
 * 2. DNS-over-HTTPS (DoH) Toggle & Curated DNS Server Directory (Top 10 Public + 10 Uncommon/Niche)
 * 3. Live WebRTC Leak Test (Local Interface + Exit IP + In-Page ICE Candidate Probe)
 */
@Composable
fun MiraketNetworkSubmenuOverlay(
    activeProfile: ContainerProfile,
    browserSettings: BrowserSettingsEntity,
    networkState: MiraketNetworkUiState,
    onApplyProfile: (ContainerProfile) -> Unit,
    onUpdateSettings: ((BrowserSettingsEntity) -> BrowserSettingsEntity) -> Unit,
    onSyncProxMintAccount: (ContainerProfile, (ContainerProfile) -> Unit) -> Unit,
    onTestProxMintConnection: (ContainerProfile) -> Unit,
    onGenerateProxMintLines: (ContainerProfile) -> Unit,
    onRotateProxMintStickyIp: (ContainerProfile, (ContainerProfile) -> Unit) -> Unit,
    onProbeDnsResolver: (DnsResolverPreset, Boolean, String) -> Unit,
    onRunWebRtcLeakTest: (ContainerProfile) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    var draft by remember(activeProfile.id) { mutableStateOf(activeProfile) }
    var selectedDnsTier by remember { mutableStateOf(DnsResolverTier.TOP_10_PUBLIC) }
    var nextDnsIdDraft by remember(browserSettings.customNextDnsProfileId) {
        mutableStateOf(browserSettings.customNextDnsProfileId)
    }

    val activeResolver = browserSettings.selectedDnsResolver
    val apiKeyConfigured = ProxMintApiClient.isApiKeyConfigured()
    val provinces = remember(draft.proxMintCountryCode) {
        MiraketGeoCatalog.provincesForCountry(draft.proxMintCountryCode)
    }
    val cities = remember(draft.proxMintCountryCode, draft.proxMintState) {
        MiraketGeoCatalog.citiesForProvince(draft.proxMintCountryCode, draft.proxMintState)
    }

    fun applyProxMintChange(
        protocol: ProxyProtocol = if (draft.proxyProtocol == ProxyProtocol.SOCKS5) ProxyProtocol.SOCKS5 else ProxyProtocol.HTTP,
        baseUser: String = draft.proxMintBaseUsername.ifBlank { ProxMintGatewayBuilder.stripTargetingSuffix(draft.proxyUsername) },
        password: String = draft.proxyPassword,
        sessionMode: ProxMintSessionMode = draft.proxMintSessionMode,
        country: String = draft.proxMintCountryCode,
        state: String = draft.proxMintState,
        city: String = draft.proxMintCity,
        stickyTtl: Int = draft.proxMintStickyTtlMinutes,
        stickyPort: Int = draft.proxMintStickyPort
    ) {
        val updated = ProxMintGatewayBuilder.applyToProfile(
            profile = draft,
            protocol = protocol,
            baseUsername = baseUser,
            password = password,
            sessionMode = sessionMode,
            countryCode = country,
            state = state,
            city = city,
            stickyTtlMinutes = stickyTtl,
            stickyPort = stickyPort
        )
        draft = updated
        onApplyProfile(updated)
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("miraket_network_submenu"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_miraket_network_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Close Miraket Network"
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Miraket Network",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ProxMint Residential • DNS-over-HTTPS • WebRTC Leak Test",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (draft.proxyProtocol != ProxyProtocol.NONE && draft.proxyHost.isNotBlank()) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        1.dp,
                        if (draft.proxyProtocol != ProxyProtocol.NONE) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )
                ) {
                    Text(
                        text = if (draft.proxyProtocol == ProxyProtocol.NONE) "DIRECT"
                        else "${draft.proxyProtocol.name} :${draft.proxyPort}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (draft.proxyProtocol != ProxyProtocol.NONE) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("miraket_network_list"),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                // =====================================================================
                // SECTION 1: PROXMINT RESIDENTIAL PROXY (COUNTRY / PROVINCE / CITY + SOCKS5 / HTTPS)
                // =====================================================================
                item(key = "miraket_proxmint_section") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("miraket_proxmint_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(
                                            text = "ProxMint Residential Gateway",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "gw.proxmint.com • Choose Country / Province / City & SOCKS5 or HTTP/HTTPS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (apiKeyConfigured) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = if (apiKeyConfigured) "API READY" else "MANUAL CREDS",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (apiKeyConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            // Protocol selector: Direct / HTTP(S) :823 / SOCKS5 :824
                            Text(
                                text = "Proxy Protocol",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = draft.proxyProtocol == ProxyProtocol.NONE,
                                    onClick = {
                                        val next = draft.copy(proxMintEnabled = false, proxyProtocolName = ProxyProtocol.NONE.name)
                                        draft = next
                                        onApplyProfile(next)
                                    },
                                    label = { Text("Direct (Off)") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("miraket_proto_direct")
                                )
                                FilterChip(
                                    selected = draft.proxyProtocol == ProxyProtocol.HTTP,
                                    onClick = { applyProxMintChange(protocol = ProxyProtocol.HTTP) },
                                    label = { Text("HTTP / HTTPS (:823)") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("miraket_proto_https")
                                )
                                FilterChip(
                                    selected = draft.proxyProtocol == ProxyProtocol.SOCKS5,
                                    onClick = { applyProxMintChange(protocol = ProxyProtocol.SOCKS5) },
                                    label = { Text("SOCKS5 (:824)") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("miraket_proto_socks5")
                                )
                            }

                            // Country selector chips
                            Text(
                                text = "1. Country",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MiraketGeoCatalog.countries.forEach { country ->
                                    FilterChip(
                                        selected = draft.proxMintCountryCode.equals(country.code, ignoreCase = true),
                                        onClick = {
                                            applyProxMintChange(
                                                country = country.code,
                                                state = "",
                                                city = ""
                                            )
                                        },
                                        label = { Text(country.label) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("miraket_country_${country.code.ifBlank { "world" }}")
                                    )
                                }
                            }

                            // Province / State selector chips (when a country with presets is selected)
                            if (provinces.isNotEmpty()) {
                                Text(
                                    text = "2. Province / State",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = draft.proxMintState.isBlank(),
                                        onClick = { applyProxMintChange(state = "", city = "") },
                                        label = { Text("Any Province/State") },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                    provinces.forEach { prov ->
                                        val isSel = draft.proxMintState.equals(prov.code, ignoreCase = true) ||
                                            draft.proxMintState.equals(prov.label, ignoreCase = true)
                                        FilterChip(
                                            selected = isSel,
                                            onClick = { applyProxMintChange(state = prov.code, city = "") },
                                            label = { Text(prov.label) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("miraket_province_${prov.code}")
                                        )
                                    }
                                }
                            }

                            // City selector chips (when a province/state with cities is selected)
                            if (cities.isNotEmpty()) {
                                Text(
                                    text = "3. City",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = draft.proxMintCity.isBlank(),
                                        onClick = { applyProxMintChange(city = "") },
                                        label = { Text("Any City") },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                    cities.forEach { cityName ->
                                        val normalizedCity = cityName.lowercase().replace(" ", "")
                                        val isSel = draft.proxMintCity.equals(cityName, ignoreCase = true) ||
                                            draft.proxMintCity.equals(normalizedCity, ignoreCase = true)
                                        FilterChip(
                                            selected = isSel,
                                            onClick = { applyProxMintChange(city = normalizedCity) },
                                            label = { Text(cityName) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("miraket_city_$normalizedCity")
                                        )
                                    }
                                }
                            }

                            // Custom Country ISO / Province / City text overrides (any location worldwide)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = draft.proxMintCountryCode,
                                    onValueChange = { applyProxMintChange(country = it.trim().lowercase().take(2)) },
                                    label = { Text("Country ISO") },
                                    placeholder = { Text("us / br / sg") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(0.75f)
                                        .testTag("miraket_country_input")
                                )
                                OutlinedTextField(
                                    value = draft.proxMintState,
                                    onValueChange = { applyProxMintChange(state = it) },
                                    label = { Text("Province / State") },
                                    placeholder = { Text("ontario / california") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .testTag("miraket_province_input")
                                )
                                OutlinedTextField(
                                    value = draft.proxMintCity,
                                    onValueChange = { applyProxMintChange(city = it) },
                                    label = { Text("City") },
                                    placeholder = { Text("toronto / miami") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .testTag("miraket_city_input")
                                )
                            }

                            // Session Mode (Rotating / Sticky TTL / Sticky Port)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ProxMintSessionMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = draft.proxMintSessionMode == mode,
                                        onClick = { applyProxMintChange(sessionMode = mode) },
                                        label = { Text(mode.label) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            // Gateway Credentials (auto-filled by Sync Account or manual)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = draft.proxMintBaseUsername.ifBlank { ProxMintGatewayBuilder.stripTargetingSuffix(draft.proxyUsername) },
                                    onValueChange = { applyProxMintChange(baseUser = it) },
                                    label = { Text("ProxMint Username") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = draft.proxyPassword,
                                    onValueChange = { applyProxMintChange(password = it) },
                                    label = { Text("Password") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.weight(0.9f)
                                )
                            }

                            // Live resolved endpoint readout
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Active Exit: ${if (draft.proxyProtocol == ProxyProtocol.NONE) "Direct Connection" else "${draft.proxyProtocol.name.lowercase()}://${draft.proxyHost}:${draft.proxyPort}"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (draft.proxyUsername.isNotBlank() && draft.proxyProtocol != ProxyProtocol.NONE) {
                                        Text(
                                            text = "Routed User: ${draft.proxyUsername}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = MonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // Action Buttons: Sync / Test Exit / Rotate IP
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onSyncProxMintAccount(draft) { draft = it } },
                                    enabled = !networkState.isProxMintBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("miraket_proxmint_sync_button")
                                ) {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Sync API", maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = { onTestProxMintConnection(draft) },
                                    enabled = !networkState.isProxMintBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("miraket_proxmint_test_button")
                                ) {
                                    Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Test Exit", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onRotateProxMintStickyIp(draft) { draft = it } },
                                    enabled = !networkState.isProxMintBusy,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("miraket_proxmint_rotate_button")
                                ) {
                                    Icon(Icons.Default.Autorenew, contentDescription = "Rotate sticky residential IP", modifier = Modifier.size(16.dp))
                                }
                            }

                            if (networkState.proxMintStatusMessage.isNotBlank()) {
                                Text(
                                    text = networkState.proxMintStatusMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (networkState.proxMintErrorMessage.isNotBlank()) {
                                Text(
                                    text = networkState.proxMintErrorMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            networkState.proxMintCheckResult?.let { chk ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Verified Exit: ${chk.exitIp} • ${chk.country.ifBlank { "Residential" }} • ${chk.latencyMs}ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // =====================================================================
                // SECTION 2: DNS-OVER-HTTPS (DoH) TOGGLE & CURATED DNS RESOLVER LIST
                // =====================================================================
                item(key = "miraket_dns_header_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("miraket_dns_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                    Column {
                                        Text(
                                            text = "DNS-over-HTTPS (DoH) & Resolvers",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Encrypts DNS queries inside HTTPS so local Wi-Fi/ISP cannot inspect lookups",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = browserSettings.dnsOverHttpsEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings { it.copy(dnsOverHttpsEnabled = enabled) }
                                    },
                                    modifier = Modifier.testTag("miraket_doh_toggle")
                                )
                            }

                            // Active DNS Resolver Summary Banner
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Active: ${activeResolver.name}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = activeResolver.priorityTag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Text(
                                        text = "IPv4: ${activeResolver.ipv4Summary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily
                                    )
                                    if (activeResolver.ipv6Summary.isNotBlank()) {
                                        Text(
                                            text = "IPv6: ${activeResolver.ipv6Summary}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = MonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val dohTarget = activeResolver.effectiveDohUrl(browserSettings.customNextDnsProfileId)
                                    Text(
                                        text = when {
                                            browserSettings.dnsOverHttpsEnabled && dohTarget.isNotBlank() ->
                                                "DoH Active: $dohTarget"
                                            browserSettings.dnsOverHttpsEnabled ->
                                                "Note: ${activeResolver.name} has no public DoH URI (classic DNS/53 fallback)"
                                            else ->
                                                "DoH Disabled — Using standard DNS (${activeResolver.ipv4Primary})"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = if (browserSettings.dnsOverHttpsEnabled && dohTarget.isNotBlank()) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.tertiary
                                        }
                                    )
                                    if (activeResolver.dotHostname.isNotBlank()) {
                                        Text(
                                            text = "Android Private DNS (DoT): ${activeResolver.dotHostname}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (activeResolver.supportsCustomNextDnsId) {
                                OutlinedTextField(
                                    value = nextDnsIdDraft,
                                    onValueChange = { raw ->
                                        nextDnsIdDraft = raw
                                        onUpdateSettings { it.copy(customNextDnsProfileId = raw.trim()) }
                                    },
                                    label = { Text("NextDNS Configuration ID (optional)") },
                                    placeholder = { Text("e.g. a1b2c3") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("miraket_nextdns_id_input")
                                )
                            }

                            // Test Active DNS Resolver Button
                            FilledTonalButton(
                                onClick = {
                                    onProbeDnsResolver(
                                        activeResolver,
                                        browserSettings.dnsOverHttpsEnabled,
                                        browserSettings.customNextDnsProfileId
                                    )
                                },
                                enabled = !networkState.isDnsProbeRunning,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("miraket_test_dns_button")
                            ) {
                                if (networkState.isDnsProbeRunning) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Test ${activeResolver.name} (${if (browserSettings.dnsOverHttpsEnabled && activeResolver.supportsDoh) "DoH" else "DNS/53"})")
                            }

                            networkState.dnsProbeResult?.let { probe ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (probe.reachable) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("miraket_dns_probe_result")
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${probe.resolverName} • ${if (probe.reachable) "ONLINE" else "FAILED"} • ${probe.latencyMs}ms",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (probe.reachable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                        )
                                        Text(
                                            text = probe.summary,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = MonoFontFamily
                                        )
                                    }
                                }
                            }

                            // Tier selector: Top 10 Public vs 10 Uncommon / Niche
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DnsResolverTier.entries.forEach { tier ->
                                    FilterChip(
                                        selected = selectedDnsTier == tier,
                                        onClick = { selectedDnsTier = tier },
                                        label = { Text(tier.label, maxLines = 1) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("miraket_dns_tier_${tier.name.lowercase()}")
                                    )
                                }
                            }

                            if (selectedDnsTier == DnsResolverTier.UNCOMMON_NICHE) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Niche Resolver Caveats: Treat these as specialty picks to test rather than vetted defaults. Confirm DNSSEC & DoH/DoT support before trusting them with sensitive traffic (note: legacy dns0.eu is retired and excluded).",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // DNS Resolver Rows (for currently selected tier)
                val visibleResolvers = if (selectedDnsTier == DnsResolverTier.TOP_10_PUBLIC) {
                    MiraketDnsCatalog.top10Public
                } else {
                    MiraketDnsCatalog.uncommonNiche
                }
                items(visibleResolvers, key = { it.id }) { resolver ->
                    val isSelected = browserSettings.selectedDnsResolverId == resolver.id
                    Surface(
                        onClick = {
                            onUpdateSettings { it.copy(selectedDnsResolverId = resolver.id) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("miraket_dns_item_${resolver.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = resolver.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (resolver.supportsDoh) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = if (resolver.supportsDoh) "DoH/DoT" else "DNS 53",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (resolver.supportsDoh) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${resolver.ipv4Summary}  •  ${resolver.priorityTag}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (resolver.ipv6Summary.isNotBlank()) {
                                Text(
                                    text = "IPv6: ${resolver.ipv6Summary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = resolver.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (resolver.caveat.isNotBlank()) {
                                Text(
                                    text = "Note: ${resolver.caveat}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // =====================================================================
                // SECTION 3: LIVE WEBRTC LEAK TEST
                // =====================================================================
                item(key = "miraket_webrtc_leak_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("miraket_webrtc_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.WifiTetheringError, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                Column {
                                    Text(
                                        text = "WebRTC Leak Test & ICE Lock",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Audits RTCPeerConnection STUN/ICE candidates against your active proxy & LAN interfaces",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // WebRTC Policy Selector
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WebRtcPolicy.entries.forEach { pol ->
                                    FilterChip(
                                        selected = draft.webrtcPolicy == pol,
                                        onClick = {
                                            val updated = draft.copy(webrtcPolicyName = pol.name)
                                            draft = updated
                                            onApplyProfile(updated)
                                        },
                                        label = { Text(pol.label) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("miraket_webrtc_policy_${pol.name.lowercase()}")
                                    )
                                }
                            }

                            Button(
                                onClick = { onRunWebRtcLeakTest(draft) },
                                enabled = !networkState.isWebRtcTestRunning,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("miraket_run_webrtc_test_button")
                            ) {
                                if (networkState.isWebRtcTestRunning) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Run WebRTC Leak Test")
                            }

                            networkState.webRtcLeakReport?.let { rep ->
                                val statusColor = if (rep.verdict.isSafe) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = statusColor.copy(alpha = 0.13f),
                                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("miraket_webrtc_report")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = rep.verdict.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor
                                        )
                                        Text(
                                            text = rep.summary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = "Policy: ${rep.activePolicy.label}  •  Exit IP: ${rep.exitIpObserved}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = MonoFontFamily
                                        )
                                        Text(
                                            text = "Device LAN IPs: ${rep.localInterfaceIps.joinToString(", ").ifBlank { "Hidden / None" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = MonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "ICE Host: ${rep.iceHostCandidates.size} • STUN Srflx: ${rep.iceSrflxCandidates.size} • Relay: ${rep.iceRelayCandidates.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = MonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!rep.verdict.isSafe) {
                                            Spacer(Modifier.height(4.dp))
                                            FilledTonalButton(
                                                onClick = {
                                                    val locked = draft.copy(webrtcPolicyName = WebRtcPolicy.DISABLED.name)
                                                    draft = locked
                                                    onApplyProfile(locked)
                                                    onRunWebRtcLeakTest(locked)
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Lock & Disable WebRTC Now")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // SECTION 4: C++ GECKO ENGINE, HTTP/2 AKAMAI & TLS JA4 WIRE COHERENCE
                item(key = "miraket_cpp_http2_section") {
                    CppStealthAndHttp2CoherenceCard(
                        profile = draft,
                        onProfileUpdated = { updated ->
                            draft = updated
                            onApplyProfile(updated)
                        },
                        tagPrefix = "miraket_"
                    )
                }
            }
        }
    }
}
