package com.example.model

enum class DnsResolverTier(val label: String, val subtitle: String) {
    TOP_10_PUBLIC(
        label = "Top 10 Public",
        subtitle = "Fast, widely-deployed public resolvers for privacy, security, or ad-blocking"
    ),
    UNCOMMON_NICHE(
        label = "Uncommon / Niche (10)",
        subtitle = "Rarely-referenced independent, carrier, and IX resolvers — verify DoH/DNSSEC before trusting"
    )
}

data class DnsResolverPreset(
    val id: String,
    val name: String,
    val tier: DnsResolverTier,
    val ipv4Primary: String,
    val ipv4Secondary: String = "",
    val ipv6Primary: String = "",
    val ipv6Secondary: String = "",
    val dohUrl: String = "",
    val dotHostname: String = "",
    val priorityTag: String,
    val description: String,
    val caveat: String = "",
    val supportsCustomNextDnsId: Boolean = false
) {
    val supportsDoh: Boolean
        get() = dohUrl.isNotBlank()

    val ipv4Summary: String
        get() = if (ipv4Secondary.isNotBlank()) "$ipv4Primary / $ipv4Secondary" else ipv4Primary

    val ipv6Summary: String
        get() = when {
            ipv6Primary.isNotBlank() && ipv6Secondary.isNotBlank() -> "$ipv6Primary / $ipv6Secondary"
            ipv6Primary.isNotBlank() -> ipv6Primary
            else -> ""
        }

    fun effectiveDohUrl(customNextDnsId: String = ""): String {
        if (!supportsDoh) return ""
        val cleanId = customNextDnsId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "")
        return if (supportsCustomNextDnsId && cleanId.isNotBlank()) {
            "https://dns.nextdns.io/$cleanId"
        } else {
            dohUrl
        }
    }
}

object MiraketDnsCatalog {
    val top10Public: List<DnsResolverPreset> = listOf(
        DnsResolverPreset(
            id = "cloudflare",
            name = "Cloudflare",
            tier = DnsResolverTier.TOP_10_PUBLIC,
            ipv4Primary = "1.1.1.1",
            ipv4Secondary = "1.0.0.1",
            ipv6Primary = "2606:4700:4700::1111",
            ipv6Secondary = "2606:4700:4700::1001",
            dohUrl = "https://cloudflare-dns.com/dns-query",
            dotHostname = "1dot1dot1dot1.cloudflare-dns.com",
            priorityTag = "Fastest • Privacy",
            description = "Widely rated the fastest public resolver with a no-data-sale pledge and 24-hour log deletion.",
            caveat = "Limited parental controls on the free tier."
        ),
        DnsResolverPreset(
            id = "quad9",
            name = "Quad9",
            tier = DnsResolverTier.TOP_10_PUBLIC,
            ipv4Primary = "9.9.9.9",
            ipv4Secondary = "149.112.112.112",
            ipv6Primary = "2620:fe::fe",
            ipv6Secondary = "2620:fe::9",
            dohUrl = "https://dns.quad9.net/dns-query",
            dotHostname = "dns.quad9.net",
            priorityTag = "Max Security • No-Log",
            description = "Security-first pick auto-blocking known malicious domains from a real-time threat feed with zero data collection.",
            caveat = "Slightly slower than Cloudflare or Google on some networks."
        ),
        DnsResolverPreset(
            id = "google_dns",
            name = "Google Public DNS",
            tier = DnsResolverTier.TOP_10_PUBLIC,
            ipv4Primary = "8.8.8.8",
            ipv4Secondary = "8.8.4.4",
            ipv6Primary = "2001:4860:4860::8888",
            ipv6Secondary = "2001:4860:4860::8844",
            dohUrl = "https://dns.google/dns-query",
            dotHostname = "dns.google",
            priorityTag = "Most Reliable",
            description = "Extremely reliable and fast on global anycast infrastructure.",
            caveat = "Collects some aggregate browsing/query diagnostics."
        ),
        DnsResolverPreset(
            id = "adguard",
            name = "AdGuard DNS",
            tier = DnsResolverTier.TOP_10_PUBLIC,
            ipv4Primary = "94.140.14.14",
            ipv4Secondary = "94.140.15.15",
            ipv6Primary = "2a10:50c0::ad1:ff",
            ipv6Secondary = "2a10:50c0::ad2:ff",
            dohUrl = "https://dns.adguard-dns.com/dns-query",
            dotHostname = "dns.adguard-dns.com",
            priorityTag = "Ad & Tracker Block",
            description = "Blocks ads and trackers at the DNS layer with no extra extension required.",
            caveat = "May occasionally block legitimate referral or analytics-gated links."
        ),
        DnsResolverPreset(
            id = "opendns",
            name = "OpenDNS",
            tier = DnsResolverTier.TOP_10_PUBLIC,
            ipv4Primary = "208.67.222.222",
            ipv4Secondary = "208.67.220.220",
            ipv6Primary = "2620:119:35::35",
            ipv6Secondary = "2620:119:53::53",
            dohUrl = "https://doh.opendns.com/dns-query",
            dotHostname = "dns.opendns.com",
            priorityTag = "Anti-Phishing • Filter",
            description = "Cisco-operated resolver popular for content filtering and phishing protection.",
            caveat = "Advanced custom filtering features require a paid tier."
        ),
        DnsResolverPreset(
            id = "nextdns",
            name = "NextDNS",
            tier = DnsResolverTier.TOP_10_PUBLIC,
            ipv4Primary = "45.90.28.0",
            ipv4Secondary = "45.90.30.0",
            ipv6Primary = "2a07:a8c0::",
            ipv6Secondary = "2a07:a8c1::",
            dohUrl = "https://dns.nextdns.io",
            dotHostname = "dns.nextdns.io",
            priorityTag = "Customizable • Freemium",
            description = "Highly customizable filtering rules, blocklists, and dashboard analytics.",
            caveat = "Free tier capped at 300,000 queries/month; enter your NextDNS profile ID below.",
            supportsCustomNextDnsId = true
        ),
        DnsResolverPreset(
            id = "cleanbrowsing",
            name = "CleanBrowsing",
            tier = DnsResolverTier.TOP_10_PUBLIC,
            ipv4Primary = "185.228.168.9",
            ipv4Secondary = "185.228.169.9",
            ipv6Primary = "2a0d:2a00:1::2",
            ipv6Secondary = "2a0d:2a00:2::2",
            dohUrl = "https://doh.cleanbrowsing.org/doh/security-filter/",
            dotHostname = "security-filter-dns.cleanbrowsing.org",
            priorityTag = "Family • Security Filter",
            description = "Built for families and schools with tiered content and malware filtering.",
            caveat = "Can be overly restrictive for general adult browsing."
        ),
        DnsResolverPreset(
            id = "comodo_secure",
            name = "Comodo Secure DNS",
            tier = DnsResolverTier.TOP_10_PUBLIC,
            ipv4Primary = "8.26.56.26",
            ipv4Secondary = "8.20.247.20",
            dohUrl = "",
            dotHostname = "",
            priorityTag = "Anti-Phishing",
            description = "Anti-phishing focused recursive resolver that is straightforward to configure.",
            caveat = "Slower than top leaders; no native DoH endpoint (classic DNS 53)."
        ),
        DnsResolverPreset(
            id = "dns_watch",
            name = "DNS Watch",
            tier = DnsResolverTier.TOP_10_PUBLIC,
            ipv4Primary = "84.200.69.80",
            ipv4Secondary = "84.200.70.40",
            ipv6Primary = "2001:1608:10:25::1c04:b12f",
            ipv6Secondary = "2001:1608:10:25::9249:d69b",
            dohUrl = "",
            dotHostname = "",
            priorityTag = "Neutral • No-Log",
            description = "Minimalist and neutral resolver with no censorship, no filtering, and no logging.",
            caveat = "Provides no malware/phishing filtering and no public DoH URI."
        ),
        DnsResolverPreset(
            id = "verisign",
            name = "Verisign Public DNS",
            tier = DnsResolverTier.TOP_10_PUBLIC,
            ipv4Primary = "64.6.64.6",
            ipv4Secondary = "64.6.65.6",
            ipv6Primary = "2620:74:1b::1:1",
            ipv6Secondary = "2620:74:1c::2:2",
            dohUrl = "",
            dotHostname = "",
            priorityTag = "Stability • Privacy",
            description = "Operated by registry infrastructure veteran Verisign, favoring stability and privacy over raw speed.",
            caveat = "Classic UDP/TCP resolver; verify DoH/DoT availability before relying on encrypted transport."
        )
    )

    val uncommonNiche: List<DnsResolverPreset> = listOf(
        DnsResolverPreset(
            id = "dns_sb",
            name = "DNS.SB",
            tier = DnsResolverTier.UNCOMMON_NICHE,
            ipv4Primary = "185.222.222.222",
            ipv4Secondary = "45.11.45.11",
            ipv6Primary = "2a09::",
            ipv6Secondary = "2a11::",
            dohUrl = "https://doh.dns.sb/dns-query",
            dotHostname = "dot.sb",
            priorityTag = "Independent • DoH/DoT",
            description = "Small independent privacy resolver rarely named in mainstream roundups.",
            caveat = "Independent operator; verify DNSSEC & uptime for critical sessions."
        ),
        DnsResolverPreset(
            id = "gcore_dns",
            name = "G-Core DNS",
            tier = DnsResolverTier.UNCOMMON_NICHE,
            ipv4Primary = "95.85.95.85",
            ipv4Secondary = "2.56.220.2",
            ipv6Primary = "2a03:90c0:999d::1",
            ipv6Secondary = "2a03:90c0:9992::1",
            dohUrl = "https://dns.gcorelabs.com/dns-query",
            dotHostname = "dns.gcorelabs.com",
            priorityTag = "CDN Infra Resolver",
            description = "Global CDN-provider recursive resolver obscure outside infrastructure circles.",
            caveat = "Test latency and DNSSEC validation in your region."
        ),
        DnsResolverPreset(
            id = "trex_finland",
            name = "TREX (Finland)",
            tier = DnsResolverTier.UNCOMMON_NICHE,
            ipv4Primary = "195.140.195.21",
            ipv4Secondary = "195.140.195.22",
            ipv6Primary = "2001:67c:2b0::1",
            ipv6Secondary = "2001:67c:2b0::2",
            dohUrl = "",
            dotHostname = "",
            priorityTag = "Finnish IX • DNS64",
            description = "Rare Finnish academic / Tampere Region Exchange resolver with DNS64 variants.",
            caveat = "Regional IX resolver; confirm DoH/DoT & DNSSEC support before production use."
        ),
        DnsResolverPreset(
            id = "msk_ix",
            name = "MSK-IX DNS",
            tier = DnsResolverTier.UNCOMMON_NICHE,
            ipv4Primary = "62.76.76.62",
            ipv4Secondary = "62.76.62.76",
            ipv6Primary = "2001:6d0:6d0::2001",
            ipv6Secondary = "2001:6d0:d6::2001",
            dohUrl = "",
            dotHostname = "",
            priorityTag = "Moscow IX",
            description = "Moscow Internet Exchange public recursive resolver.",
            caveat = "Regional IX resolver without public DoH; evaluate jurisdiction & latency."
        ),
        DnsResolverPreset(
            id = "ntt_gin",
            name = "NTT (x.ns.gin.ntt.net)",
            tier = DnsResolverTier.UNCOMMON_NICHE,
            ipv4Primary = "129.250.35.250",
            ipv4Secondary = "129.250.35.251",
            ipv6Primary = "2001:418:3ff::53",
            ipv6Secondary = "2001:418:3ff::1:53",
            dohUrl = "",
            dotHostname = "",
            priorityTag = "Tier-1 Carrier",
            description = "NTT Global IP Network Tier-1 carrier resolver; notably fast across Europe/NL.",
            caveat = "Classic UDP/TCP port 53 resolver; does not publish a consumer DoH URI."
        ),
        DnsResolverPreset(
            id = "quad101_twnic",
            name = "Quad101 (TWNIC, Taiwan)",
            tier = DnsResolverTier.UNCOMMON_NICHE,
            ipv4Primary = "101.101.101.101",
            ipv4Secondary = "101.102.103.104",
            ipv6Primary = "2001:de4::101",
            ipv6Secondary = "2001:de4::102",
            dohUrl = "https://dns.twnic.tw/dns-query",
            dotHostname = "101.101.101.101",
            priorityTag = "Taiwan Registry • DoH",
            description = "Taiwan Network Information Center national registry resolver, rarely cited in English.",
            caveat = "Confirm latency outside APAC before setting as daily driver."
        ),
        DnsResolverPreset(
            id = "hurricane_electric",
            name = "Hurricane Electric",
            tier = DnsResolverTier.UNCOMMON_NICHE,
            ipv4Primary = "74.82.42.42",
            ipv4Secondary = "",
            ipv6Primary = "2001:470:20::2",
            ipv6Secondary = "",
            dohUrl = "https://ordns.he.net/dns-query",
            dotHostname = "ordns.he.net",
            priorityTag = "Backbone • DoH/DoT",
            description = "Well-known to network engineers, obscure to general users; includes regional nodes.",
            caveat = "Verify DNSSEC behavior for your target destinations."
        ),
        DnsResolverPreset(
            id = "yandex_dns",
            name = "Yandex.DNS",
            tier = DnsResolverTier.UNCOMMON_NICHE,
            ipv4Primary = "77.88.8.8",
            ipv4Secondary = "77.88.8.1",
            ipv6Primary = "2a02:6b8::feed:0ff",
            ipv6Secondary = "2a02:6b8:0:1::feed:0ff",
            dohUrl = "https://common.dot.dns.yandex.net/dns-query",
            dotHostname = "common.dot.dns.yandex.net",
            priorityTag = "Regional • DoH/DoT",
            description = "Public resolver operated by Yandex with Basic/Safe/Family tiers.",
            caveat = "May not be globally anycast and may lean on upstream resolvers — test before relying on it."
        ),
        DnsResolverPreset(
            id = "verisign_niche",
            name = "Verisign Public DNS (Niche)",
            tier = DnsResolverTier.UNCOMMON_NICHE,
            ipv4Primary = "64.6.64.6",
            ipv4Secondary = "64.6.65.6",
            ipv6Primary = "2620:74:1b::1:1",
            ipv6Secondary = "2620:74:1c::2:2",
            dohUrl = "",
            dotHostname = "",
            priorityTag = "Under-Referenced Stable",
            description = "Genuinely under-referenced registry-backed public resolver prioritizing uptime & privacy.",
            caveat = "Classic UDP/TCP 53; confirm DoH/DoT requirements on untrusted Wi-Fi."
        ),
        DnsResolverPreset(
            id = "freenom_world",
            name = "Freenom World",
            tier = DnsResolverTier.UNCOMMON_NICHE,
            ipv4Primary = "80.80.80.80",
            ipv4Secondary = "80.80.81.81",
            dohUrl = "",
            dotHostname = "",
            priorityTag = "Legacy • Niche",
            description = "Memorable, long-running public resolver almost never mentioned in modern lists.",
            caveat = "Legacy service; verify live reachability and lack of DoH/DNSSEC before routing traffic."
        )
    )

    val allResolvers: List<DnsResolverPreset> = top10Public + uncommonNiche

    fun findById(id: String): DnsResolverPreset {
        return allResolvers.firstOrNull { it.id == id } ?: top10Public.first()
    }
}

data class MiraketProvincePreset(
    val code: String,
    val label: String,
    val cities: List<String>
)

data class MiraketCountryGeoPreset(
    val code: String,
    val label: String,
    val provinces: List<MiraketProvincePreset>
)

/**
 * Hierarchical Country -> Province/State -> City directory for Miraket Network (ProxMint Residential).
 */
object MiraketGeoCatalog {
    val countries: List<MiraketCountryGeoPreset> = listOf(
        MiraketCountryGeoPreset("", "Worldwide (Any Exit)", emptyList()),
        MiraketCountryGeoPreset(
            code = "us",
            label = "United States",
            provinces = listOf(
                MiraketProvincePreset("california", "California", listOf("Los Angeles", "San Francisco", "San Diego", "San Jose")),
                MiraketProvincePreset("newyork", "New York", listOf("New York", "Buffalo", "Rochester")),
                MiraketProvincePreset("texas", "Texas", listOf("Dallas", "Austin", "Houston")),
                MiraketProvincePreset("florida", "Florida", listOf("Miami", "Orlando", "Tampa")),
                MiraketProvincePreset("illinois", "Illinois", listOf("Chicago", "Naperville")),
                MiraketProvincePreset("washington", "Washington", listOf("Seattle", "Bellevue"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "ca",
            label = "Canada",
            provinces = listOf(
                MiraketProvincePreset("ontario", "Ontario", listOf("Toronto", "Ottawa", "Mississauga")),
                MiraketProvincePreset("britishcolumbia", "British Columbia", listOf("Vancouver", "Victoria", "Surrey")),
                MiraketProvincePreset("quebec", "Quebec", listOf("Montreal", "Quebec City")),
                MiraketProvincePreset("alberta", "Alberta", listOf("Calgary", "Edmonton"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "gb",
            label = "United Kingdom",
            provinces = listOf(
                MiraketProvincePreset("england", "England", listOf("London", "Manchester", "Birmingham")),
                MiraketProvincePreset("scotland", "Scotland", listOf("Edinburgh", "Glasgow")),
                MiraketProvincePreset("wales", "Wales", listOf("Cardiff"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "de",
            label = "Germany",
            provinces = listOf(
                MiraketProvincePreset("hesse", "Hesse", listOf("Frankfurt")),
                MiraketProvincePreset("berlin", "Berlin", listOf("Berlin")),
                MiraketProvincePreset("bavaria", "Bavaria", listOf("Munich"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "fr",
            label = "France",
            provinces = listOf(
                MiraketProvincePreset("iledefrance", "Île-de-France", listOf("Paris")),
                MiraketProvincePreset("auvergnerhonealpes", "Auvergne-Rhône-Alpes", listOf("Lyon")),
                MiraketProvincePreset("provencealpescotedazur", "Provence", listOf("Marseille"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "nl",
            label = "Netherlands",
            provinces = listOf(
                MiraketProvincePreset("northholland", "North Holland", listOf("Amsterdam")),
                MiraketProvincePreset("southholland", "South Holland", listOf("Rotterdam", "The Hague"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "au",
            label = "Australia",
            provinces = listOf(
                MiraketProvincePreset("newsouthwales", "New South Wales", listOf("Sydney")),
                MiraketProvincePreset("victoria", "Victoria", listOf("Melbourne")),
                MiraketProvincePreset("queensland", "Queensland", listOf("Brisbane"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "jp",
            label = "Japan",
            provinces = listOf(
                MiraketProvincePreset("tokyo", "Tokyo", listOf("Tokyo")),
                MiraketProvincePreset("osaka", "Osaka", listOf("Osaka"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "br",
            label = "Brazil",
            provinces = listOf(
                MiraketProvincePreset("saopaulo", "São Paulo", listOf("Sao Paulo", "Campinas")),
                MiraketProvincePreset("riodejaneiro", "Rio de Janeiro", listOf("Rio de Janeiro"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "mx",
            label = "Mexico",
            provinces = listOf(
                MiraketProvincePreset("mexicocity", "Mexico City", listOf("Mexico City")),
                MiraketProvincePreset("jalisco", "Jalisco", listOf("Guadalajara")),
                MiraketProvincePreset("nuevoleon", "Nuevo León", listOf("Monterrey"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "es",
            label = "Spain",
            provinces = listOf(
                MiraketProvincePreset("madrid", "Madrid", listOf("Madrid")),
                MiraketProvincePreset("catalonia", "Catalonia", listOf("Barcelona"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "it",
            label = "Italy",
            provinces = listOf(
                MiraketProvincePreset("lombardy", "Lombardy", listOf("Milan")),
                MiraketProvincePreset("lazio", "Lazio", listOf("Rome"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "ch",
            label = "Switzerland",
            provinces = listOf(
                MiraketProvincePreset("zurich", "Zurich", listOf("Zurich")),
                MiraketProvincePreset("geneva", "Geneva", listOf("Geneva"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "se",
            label = "Sweden",
            provinces = listOf(
                MiraketProvincePreset("stockholm", "Stockholm", listOf("Stockholm")),
                MiraketProvincePreset("vastragotaland", "Västra Götaland", listOf("Gothenburg"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "pl",
            label = "Poland",
            provinces = listOf(
                MiraketProvincePreset("masovian", "Masovian", listOf("Warsaw")),
                MiraketProvincePreset("lesserpoland", "Lesser Poland", listOf("Krakow"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "sg",
            label = "Singapore",
            provinces = listOf(
                MiraketProvincePreset("singapore", "Central Singapore", listOf("Singapore"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "kr",
            label = "South Korea",
            provinces = listOf(
                MiraketProvincePreset("seoul", "Seoul", listOf("Seoul")),
                MiraketProvincePreset("busan", "Busan", listOf("Busan"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "in",
            label = "India",
            provinces = listOf(
                MiraketProvincePreset("maharashtra", "Maharashtra", listOf("Mumbai", "Pune")),
                MiraketProvincePreset("karnataka", "Karnataka", listOf("Bengaluru")),
                MiraketProvincePreset("delhi", "Delhi", listOf("New Delhi"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "ae",
            label = "United Arab Emirates",
            provinces = listOf(
                MiraketProvincePreset("dubai", "Dubai", listOf("Dubai")),
                MiraketProvincePreset("abudhabi", "Abu Dhabi", listOf("Abu Dhabi"))
            )
        ),
        MiraketCountryGeoPreset(
            code = "za",
            label = "South Africa",
            provinces = listOf(
                MiraketProvincePreset("gauteng", "Gauteng", listOf("Johannesburg", "Pretoria")),
                MiraketProvincePreset("westerncape", "Western Cape", listOf("Cape Town"))
            )
        )
    )

    fun provincesForCountry(countryCode: String): List<MiraketProvincePreset> {
        return countries.firstOrNull { it.code.equals(countryCode.trim(), ignoreCase = true) }?.provinces.orEmpty()
    }

    fun citiesForProvince(countryCode: String, province: String): List<String> {
        val clean = province.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
        return provincesForCountry(countryCode)
            .firstOrNull {
                it.code.equals(clean, ignoreCase = true) ||
                    it.label.lowercase().replace(Regex("[^a-z0-9]"), "") == clean
            }
            ?.cities
            .orEmpty()
    }
}

data class DnsProbeResult(
    val resolverId: String,
    val resolverName: String,
    val usedDoh: Boolean,
    val endpointTested: String,
    val reachable: Boolean,
    val latencyMs: Long,
    val resolvedSample: String,
    val summary: String,
    val testedAtEpochMs: Long = System.currentTimeMillis()
)

enum class WebRtcLeakVerdict(val label: String, val isSafe: Boolean) {
    NO_LEAK_DISABLED("No Leak — WebRTC Disabled", true),
    NO_LEAK_RELAY_LOCKED("No Leak — Proxy Relay Locked", true),
    CAUTION_LOCAL_EXPOSED("Caution — Local LAN / mDNS Candidates Visible", false),
    LEAK_DETECTED("WebRTC Leak Detected — Public/Direct IP Exposed", false)
}

data class WebRtcLeakTestReport(
    val verdict: WebRtcLeakVerdict,
    val activePolicy: WebRtcPolicy,
    val proxyActive: Boolean,
    val exitIpObserved: String,
    val localInterfaceIps: List<String>,
    val iceHostCandidates: List<String>,
    val iceSrflxCandidates: List<String>,
    val iceRelayCandidates: List<String>,
    val blockedByBrowserPolicy: Boolean,
    val summary: String,
    val testedAtEpochMs: Long = System.currentTimeMillis()
)

/**
 * Pure Kotlin analyzer for ICE candidates & Android interface addresses returned by WebRTC leak probes.
 */
object WebRtcLeakAnalyzer {
    private val ipv4Regex = Regex("""\b(\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3})\b""")

    fun parseCandidateIp(candidateLine: String): String? {
        return ipv4Regex.find(candidateLine)?.groupValues?.getOrNull(1)
    }

    fun evaluate(
        policy: WebRtcPolicy,
        proxyActive: Boolean,
        exitIpObserved: String,
        localInterfaceIps: List<String>,
        rawIceCandidates: List<String>,
        blockedByPolicy: Boolean
    ): WebRtcLeakTestReport {
        val hostList = mutableListOf<String>()
        val srflxList = mutableListOf<String>()
        val relayList = mutableListOf<String>()

        rawIceCandidates.forEach { line ->
            val ip = parseCandidateIp(line) ?: line.take(48)
            when {
                line.contains(" typ relay", ignoreCase = true) -> relayList.add(ip)
                line.contains(" typ srflx", ignoreCase = true) -> srflxList.add(ip)
                line.contains(" typ host", ignoreCase = true) -> hostList.add(ip)
                else -> hostList.add(ip)
            }
        }

        val uniqueHosts = hostList.distinct()
        val uniqueSrflx = srflxList.distinct()
        val uniqueRelay = relayList.distinct()

        val verdict = when {
            policy == WebRtcPolicy.DISABLED || blockedByPolicy -> WebRtcLeakVerdict.NO_LEAK_DISABLED
            uniqueSrflx.isNotEmpty() && proxyActive -> WebRtcLeakVerdict.LEAK_DETECTED
            uniqueSrflx.isNotEmpty() && policy == WebRtcPolicy.DEFAULT -> WebRtcLeakVerdict.LEAK_DETECTED
            policy == WebRtcPolicy.PROXY_ONLY && uniqueHosts.isEmpty() -> WebRtcLeakVerdict.NO_LEAK_RELAY_LOCKED
            uniqueHosts.isNotEmpty() -> WebRtcLeakVerdict.CAUTION_LOCAL_EXPOSED
            else -> WebRtcLeakVerdict.NO_LEAK_RELAY_LOCKED
        }

        val summary = when (verdict) {
            WebRtcLeakVerdict.NO_LEAK_DISABLED ->
                "RTCPeerConnection is hard-blocked by policy. Zero ICE candidates or LAN/WAN IPs can leak."
            WebRtcLeakVerdict.NO_LEAK_RELAY_LOCKED ->
                "WebRTC is locked to iceTransportPolicy='relay'. No direct STUN srflx or local host IP leaked."
            WebRtcLeakVerdict.CAUTION_LOCAL_EXPOSED ->
                "Detected ${uniqueHosts.size} local host candidate(s). Switch WebRTC policy to Disabled or Proxy Relay Only."
            WebRtcLeakVerdict.LEAK_DETECTED ->
                "STUN discovered direct public IP(s): ${uniqueSrflx.joinToString(", ")}. Lock WebRTC to Proxy Relay Only or Disable."
        }

        return WebRtcLeakTestReport(
            verdict = verdict,
            activePolicy = policy,
            proxyActive = proxyActive,
            exitIpObserved = exitIpObserved.ifBlank { "Unresolved" },
            localInterfaceIps = localInterfaceIps.distinct(),
            iceHostCandidates = uniqueHosts,
            iceSrflxCandidates = uniqueSrflx,
            iceRelayCandidates = uniqueRelay,
            blockedByBrowserPolicy = blockedByPolicy,
            summary = summary
        )
    }
}
