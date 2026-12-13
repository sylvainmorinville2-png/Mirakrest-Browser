package com.example.model

import java.security.SecureRandom
import java.util.Locale
import java.util.UUID

/**
 * 18 verified North American (US/Canada) mobile device models across 6 manufacturers
 * pairing authentic GSMA Type Allocation Codes (TAC) with Silicon Hardware Clades,
 * manufacturer OUI prefixes, User-Agent signatures, and Widevine security tiers.
 */
enum class MobileDevicePreset(
    val brand: String,
    val displayName: String,
    val modelCode: String,
    val tierLabel: String,
    val tac8: String,
    val sampleSnr6: String,
    val hardwareClade: HardwareClade,
    val ouiPrefix: String,
    val widevineLevel: String,
    val customUa: String
) {
    // 1. Samsung (North American U / U1 Unlocked & Carrier Variants)
    SAMSUNG_S26_ULTRA(
        brand = "Samsung",
        displayName = "Galaxy S26 Ultra",
        modelCode = "SM-S948U1",
        tierLabel = "Flagship",
        tac8 = "35291338",
        sampleSnr6 = "481920",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "2C:BA:BA",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 16; SM-S948U1) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"
    ),
    SAMSUNG_S26(
        brand = "Samsung",
        displayName = "Galaxy S26",
        modelCode = "SM-S942U1",
        tierLabel = "Flagship",
        tac8 = "35534233",
        sampleSnr6 = "704115",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "50:77:05",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 16; SM-S942U1) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"
    ),
    SAMSUNG_A36_5G(
        brand = "Samsung",
        displayName = "Galaxy A36 5G",
        modelCode = "SM-A366U1",
        tierLabel = "Mid-Tier",
        tac8 = "35016515",
        sampleSnr6 = "639284",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "A0:CC:2B",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 15; SM-A366U1) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
    ),

    // 2. Google Pixel (North American US/CA Sub-6 & mmWave Variants)
    PIXEL_10_PRO_XL(
        brand = "Google Pixel",
        displayName = "Pixel 10 Pro XL",
        modelCode = "GUL82",
        tierLabel = "Flagship",
        tac8 = "35106801",
        sampleSnr6 = "519042",
        hardwareClade = HardwareClade.TENSOR_G4,
        ouiPrefix = "3C:28:6D",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 16; Pixel 10 Pro XL) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"
    ),
    PIXEL_10(
        brand = "Google Pixel",
        displayName = "Pixel 10",
        modelCode = "GK2MP",
        tierLabel = "Flagship",
        tac8 = "35390069",
        sampleSnr6 = "842617",
        hardwareClade = HardwareClade.TENSOR_G4,
        ouiPrefix = "D8:6C:63",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 16; Pixel 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"
    ),
    PIXEL_9A(
        brand = "Google Pixel",
        displayName = "Pixel 9a",
        modelCode = "GXQ96",
        tierLabel = "Mid-Tier",
        tac8 = "35595239",
        sampleSnr6 = "190374",
        hardwareClade = HardwareClade.TENSOR_G4,
        ouiPrefix = "F4:F5:E8",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 15; Pixel 9a) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
    ),

    // 3. Motorola (North American US/CA Unlocked -1 / -3 Variants)
    MOTO_RAZR_50(
        brand = "Motorola",
        displayName = "Razr 50 / 2024",
        modelCode = "XT2453-3",
        tierLabel = "Flagship Foldable",
        tac8 = "35463954",
        sampleSnr6 = "308491",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "14:30:C6",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 15; motorola razr 2024) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
    ),
    MOTO_EDGE_2025(
        brand = "Motorola",
        displayName = "Edge (2025)",
        modelCode = "XT2519-1",
        tierLabel = "Upper Mid-Tier",
        tac8 = "35817018",
        sampleSnr6 = "924710",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "60:BE:B5",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 15; motorola edge 2025) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
    ),
    MOTO_G_STYLUS_2025(
        brand = "Motorola",
        displayName = "Moto G Stylus 5G (2025)",
        modelCode = "XT2517-3",
        tierLabel = "Mid-Tier",
        tac8 = "35423432",
        sampleSnr6 = "615803",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "88:79:7E",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 15; moto g stylus 5G - 2025) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
    ),

    // 4. Apple iPhone (North American US/CA eSIM-Only Variants)
    IPHONE_17_PRO_MAX(
        brand = "Apple iPhone",
        displayName = "iPhone 17 Pro Max",
        modelCode = "A3257",
        tierLabel = "Flagship",
        tac8 = "35775740",
        sampleSnr6 = "274918",
        hardwareClade = HardwareClade.APPLE_A18_PRO,
        ouiPrefix = "3C:06:30",
        widevineLevel = "FairPlay / L3",
        customUa = "Mozilla/5.0 (iPhone; CPU iPhone OS 19_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/19.0 Mobile/15E148 Safari/604.1"
    ),
    IPHONE_17_PRO(
        brand = "Apple iPhone",
        displayName = "iPhone 17 Pro",
        modelCode = "A3256",
        tierLabel = "Flagship",
        tac8 = "35716590",
        sampleSnr6 = "403856",
        hardwareClade = HardwareClade.APPLE_A18_PRO,
        ouiPrefix = "A4:83:E7",
        widevineLevel = "FairPlay / L3",
        customUa = "Mozilla/5.0 (iPhone; CPU iPhone OS 19_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/19.0 Mobile/15E148 Safari/604.1"
    ),
    IPHONE_16E(
        brand = "Apple iPhone",
        displayName = "iPhone 16e",
        modelCode = "A3212",
        tierLabel = "Mid-Tier",
        tac8 = "35706788",
        sampleSnr6 = "816290",
        hardwareClade = HardwareClade.APPLE_A18_PRO,
        ouiPrefix = "F0:18:98",
        widevineLevel = "FairPlay / L3",
        customUa = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.4 Mobile/15E148 Safari/604.1"
    ),

    // 5. Nubia / RedMagic (North American Official Global/NA Unlocked Variants)
    REDMAGIC_11_PRO(
        brand = "Nubia",
        displayName = "RedMagic 11 Pro",
        modelCode = "NX809J",
        tierLabel = "Flagship Gaming",
        tac8 = "86653408",
        sampleSnr6 = "331904",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "74:23:44",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 16; NX809J) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"
    ),
    REDMAGIC_10_PRO(
        brand = "Nubia",
        displayName = "RedMagic 10 Pro",
        modelCode = "NX789J",
        tierLabel = "Flagship Gaming",
        tac8 = "86509507",
        sampleSnr6 = "740281",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "74:23:44",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 15; NX789J) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
    ),
    REDMAGIC_10_AIR(
        brand = "Nubia",
        displayName = "RedMagic 10 Air",
        modelCode = "NX779J",
        tierLabel = "Upper Mid-Tier Gaming",
        tac8 = "86956707",
        sampleSnr6 = "592047",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "74:23:44",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 15; NX779J) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
    ),

    // 6. Sony Xperia (Official North American XQ-xx62 Series Variants)
    SONY_XPERIA_1_V(
        brand = "Sony Xperia",
        displayName = "Xperia 1 V",
        modelCode = "XQ-DQ62",
        tierLabel = "Flagship",
        tac8 = "35851358",
        sampleSnr6 = "148920",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "40:2B:A1",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 15; XQ-DQ62) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
    ),
    SONY_XPERIA_1_IV(
        brand = "Sony Xperia",
        displayName = "Xperia 1 IV",
        modelCode = "XQ-CT62",
        tierLabel = "Flagship",
        tac8 = "35119411",
        sampleSnr6 = "627395",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "54:42:49",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 14; XQ-CT62) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36"
    ),
    SONY_XPERIA_5_IV(
        brand = "Sony Xperia",
        displayName = "Xperia 5 IV",
        modelCode = "XQ-CQ62",
        tierLabel = "Compact Flagship",
        tac8 = "35368922",
        sampleSnr6 = "905418",
        hardwareClade = HardwareClade.SNAPDRAGON_8_GEN3,
        ouiPrefix = "6C:0E:0D",
        widevineLevel = "L1",
        customUa = "Mozilla/5.0 (Linux; Android 14; XQ-CQ62) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36"
    );

    companion object {
        val brands: List<String> = listOf("Samsung", "Google Pixel", "Motorola", "Apple iPhone", "Nubia", "Sony Xperia")
        fun byBrand(brand: String): List<MobileDevicePreset> = entries.filter { it.brand == brand }
    }
}

/**
 * 12 telecom network operators across Canada (3-digit MNC), United States (3-digit MNC),
 * and United Kingdom (2-digit MNC) with MCC, MNC, PLMN, TADIG, ICCID issuer prefix,
 * primary APN gateway, and geographically aligned timezone/locale defaults.
 */
enum class TelecomCarrierPreset(
    val countryName: String,
    val countryIso: String,
    val dialingCode: String,
    val displayName: String,
    val mcc: String,
    val mnc: String,
    val altMncs: String,
    val plmnId: String,
    val tadig: String,
    val iccidPrefix: String,
    val primaryApn: String,
    val defaultTimezone: String,
    val defaultLocale: String
) {
    // 1. Canada (ISO: CA · +1 · MCC: 302 · 3-digit MNC -> 6-digit PLMN)
    CA_ROGERS(
        countryName = "Canada",
        countryIso = "ca",
        dialingCode = "+1",
        displayName = "Rogers Wireless",
        mcc = "302",
        mnc = "720",
        altMncs = "320, 721, 820",
        plmnId = "302720",
        tadig = "CANRW",
        iccidPrefix = "8930272",
        primaryApn = "ltemobile.apn",
        defaultTimezone = "America/Toronto",
        defaultLocale = "en-CA"
    ),
    CA_TELUS(
        countryName = "Canada",
        countryIso = "ca",
        dialingCode = "+1",
        displayName = "TELUS Mobility",
        mcc = "302",
        mnc = "220",
        altMncs = "221, 222, 860, 880(MOCN)",
        plmnId = "302220",
        tadig = "CANTS",
        iccidPrefix = "891223",
        primaryApn = "sp.telus.com",
        defaultTimezone = "America/Vancouver",
        defaultLocale = "en-CA"
    ),
    CA_FREEDOM(
        countryName = "Canada",
        countryIso = "ca",
        dialingCode = "+1",
        displayName = "Freedom Mobile",
        mcc = "302",
        mnc = "490",
        altMncs = "491",
        plmnId = "302490",
        tadig = "CANGW",
        iccidPrefix = "8930249",
        primaryApn = "internet.freedommobile.ca",
        defaultTimezone = "America/Toronto",
        defaultLocale = "en-CA"
    ),
    CA_SASKTEL(
        countryName = "Canada",
        countryIso = "ca",
        dialingCode = "+1",
        displayName = "SaskTel Mobility",
        mcc = "302",
        mnc = "780",
        altMncs = "680, 750, 781, 880(MOCN)",
        plmnId = "302780",
        tadig = "CANST",
        iccidPrefix = "89302780",
        primaryApn = "pda.stm.sk.ca",
        defaultTimezone = "America/Regina",
        defaultLocale = "en-CA"
    ),

    // 2. United States (ISO: US · +1 · MCC: 310/311/313 · 3-digit MNC -> 6-digit PLMN)
    US_ATT(
        countryName = "United States",
        countryIso = "us",
        dialingCode = "+1",
        displayName = "AT&T Mobility",
        mcc = "310",
        mnc = "410",
        altMncs = "280, 150, 170",
        plmnId = "310410",
        tadig = "USACG",
        iccidPrefix = "8901410",
        primaryApn = "nxtgenphone",
        defaultTimezone = "America/New_York",
        defaultLocale = "en-US"
    ),
    US_TMOBILE(
        countryName = "United States",
        countryIso = "us",
        dialingCode = "+1",
        displayName = "T-Mobile US",
        mcc = "310",
        mnc = "260",
        altMncs = "160, 311-490, 310-120",
        plmnId = "310260",
        tadig = "USAW6",
        iccidPrefix = "8901260",
        primaryApn = "fast.t-mobile.com",
        defaultTimezone = "America/Los_Angeles",
        defaultLocale = "en-US"
    ),
    US_VERIZON(
        countryName = "United States",
        countryIso = "us",
        dialingCode = "+1",
        displayName = "Verizon Wireless",
        mcc = "311",
        mnc = "480",
        altMncs = "310-012, 311-012",
        plmnId = "311480",
        tadig = "USAVZ",
        iccidPrefix = "891480",
        primaryApn = "vzwinternet",
        defaultTimezone = "America/New_York",
        defaultLocale = "en-US"
    ),
    US_BOOST_DISH(
        countryName = "United States",
        countryIso = "us",
        dialingCode = "+1",
        displayName = "Boost / Dish 5G SA",
        mcc = "313",
        mnc = "340",
        altMncs = "350 (Rainbow eSIM)",
        plmnId = "313340",
        tadig = "5G-VoNR",
        iccidPrefix = "89105",
        primaryApn = "wireless.dish.com",
        defaultTimezone = "America/Denver",
        defaultLocale = "en-US"
    ),

    // 3. United Kingdom (ISO: GB · +44 · MCC: 234 · 2-digit MNC -> 5-digit PLMN)
    UK_EE(
        countryName = "United Kingdom",
        countryIso = "gb",
        dialingCode = "+44",
        displayName = "EE (BT Group)",
        mcc = "234",
        mnc = "30",
        altMncs = "31, 32, 33, 235-02",
        plmnId = "23430",
        tadig = "GBRME",
        iccidPrefix = "894430",
        primaryApn = "everywhere",
        defaultTimezone = "Europe/London",
        defaultLocale = "en-GB"
    ),
    UK_VODAFONE(
        countryName = "United Kingdom",
        countryIso = "gb",
        dialingCode = "+44",
        displayName = "Vodafone UK",
        mcc = "234",
        mnc = "15",
        altMncs = "235-91, 235-92",
        plmnId = "23415",
        tadig = "GBRVF",
        iccidPrefix = "894410",
        primaryApn = "wap.vodafone.co.uk",
        defaultTimezone = "Europe/London",
        defaultLocale = "en-GB"
    ),
    UK_VMO2(
        countryName = "United Kingdom",
        countryIso = "gb",
        dialingCode = "+44",
        displayName = "VMO2 (O2 UK)",
        mcc = "234",
        mnc = "10",
        altMncs = "02, 11",
        plmnId = "23410",
        tadig = "GBRCN",
        iccidPrefix = "894411",
        primaryApn = "mobile.o2.co.uk",
        defaultTimezone = "Europe/London",
        defaultLocale = "en-GB"
    ),
    UK_THREE(
        countryName = "United Kingdom",
        countryIso = "gb",
        dialingCode = "+44",
        displayName = "Three UK",
        mcc = "234",
        mnc = "20",
        altMncs = "—",
        plmnId = "23420",
        tadig = "GBRHU",
        iccidPrefix = "894420",
        primaryApn = "three.co.uk",
        defaultTimezone = "Europe/London",
        defaultLocale = "en-GB"
    );

    companion object {
        val countries: List<String> = listOf("United States", "Canada", "United Kingdom")
        fun byCountry(countryName: String): List<TelecomCarrierPreset> = entries.filter { it.countryName == countryName }
    }
}

data class GeneratedDeviceIdentity(
    val imei: String,
    val snr6: String,
    val serialNumber: String,
    val androidId: String,
    val advertisingId: String,
    val wifiMac: String,
    val bluetoothMac: String,
    val widevineId: String,
    val widevineLevel: String
)

data class GeneratedSimIdentity(
    val imsi: String,
    val iccid: String
)

/**
 * Generates mathematically coherent synthetic mobile hardware & SIM/telephony
 * identities (Luhn-checked IMEI & ICCID, 15-digit IMSI, SSAID, GAID/IDFA,
 * manufacturer-OUI Wi-Fi & Bluetooth MACs, and Widevine DRM unique device IDs).
 * Strictly synthetic container data — never reads physical device identifiers.
 */
object MobileIdentityGenerator {
    private val secureRng = SecureRandom()
    private val hexChars = "0123456789abcdef"
    private val upperAlnum = "0123456789ABCDEFGHJKLMNPQRSTUVWXYZ"

    /**
     * Computes the Luhn (Mod-10) check digit for any numeric payload (14-digit IMEI base or 18-digit ICCID base).
     */
    fun computeLuhnCheckDigit(numericBase: String): Int {
        val digits = numericBase.filter { it.isDigit() }.map { it - '0' }
        var checksum = 0
        // Traverse from right to left so the rightmost base digit is doubled (matching both 14-digit IMEI & 18/19-digit ICCID)
        for (i in digits.indices.reversed()) {
            var d = digits[i]
            val posFromRight = digits.size - 1 - i
            if (posFromRight % 2 == 0) {
                d *= 2
                if (d > 9) d -= 9
            }
            checksum += d
        }
        return (10 - (checksum % 10)) % 10
    }

    /**
     * Verifies whether a full numeric identifier (15-digit IMEI or 19–20-digit ICCID) passes Luhn mod-10.
     */
    fun verifyLuhn(fullNumeric: String): Boolean {
        val clean = fullNumeric.filter { it.isDigit() }
        if (clean.length < 2) return false
        val body = clean.dropLast(1)
        val expected = computeLuhnCheckDigit(body)
        return (clean.last() - '0') == expected
    }

    /**
     * Builds a mathematically valid 15-digit IMEI from an 8-digit GSMA TAC and 6-digit SNR.
     */
    fun buildValidImei(tac8: String, serial6: String): String {
        val t = tac8.filter { it.isDigit() }.padEnd(8, '0').take(8)
        val s = serial6.filter { it.isDigit() }.padStart(6, '0').take(6)
        val base14 = "$t$s"
        val cd = computeLuhnCheckDigit(base14)
        return "$base14$cd"
    }

    /**
     * Builds a valid 15-digit IMSI: [MCC (3)] + [MNC (2 or 3)] + [MSIN (10 or 9)] = 15 digits.
     */
    fun buildValidImsi(mcc: String, mnc: String, rng: java.util.Random = secureRng): String {
        val plmn = (mcc + mnc).filter { it.isDigit() }
        val msinLen = (15 - plmn.length).coerceAtLeast(1)
        val msin = buildString(msinLen) {
            repeat(msinLen) { append(rng.nextInt(10)) }
        }
        return "$plmn$msin"
    }

    /**
     * Builds a Luhn-valid 19-digit ICCID starting with the carrier's official IIN prefix.
     */
    fun buildValidIccid(iccidPrefix: String, rng: java.util.Random = secureRng): String {
        val prefix = iccidPrefix.filter { it.isDigit() }.take(10)
        val fillerLen = (18 - prefix.length).coerceAtLeast(1)
        val body18 = buildString(18) {
            append(prefix)
            repeat(fillerLen) { append(rng.nextInt(10)) }
        }.take(18)
        val cd = computeLuhnCheckDigit(body18)
        return "$body18$cd"
    }

    fun generateDeviceIdentity(
        preset: MobileDevicePreset,
        useSampleSnr: Boolean = false,
        rng: java.util.Random = secureRng
    ): GeneratedDeviceIdentity {
        val snr6 = if (useSampleSnr) {
            preset.sampleSnr6
        } else {
            String.format(Locale.US, "%06d", rng.nextInt(1_000_000))
        }
        val imei = buildValidImei(preset.tac8, snr6)
        val serial = buildBrandSerial(preset.brand, snr6, rng)
        val androidId = randomHex(16, rng)
        val adId = UUID.randomUUID().toString().lowercase(Locale.US)
        val wifiMac = buildOuiMac(preset.ouiPrefix, rng)
        // Bluetooth MAC uses same vendor OUI with an incremented/distinct NIC suffix
        val btMac = buildOuiMac(preset.ouiPrefix, rng, forceDistinctFrom = wifiMac)
        val widevineId = randomHex(32, rng).uppercase(Locale.US)

        return GeneratedDeviceIdentity(
            imei = imei,
            snr6 = snr6,
            serialNumber = serial,
            androidId = androidId,
            advertisingId = adId,
            wifiMac = wifiMac,
            bluetoothMac = btMac,
            widevineId = widevineId,
            widevineLevel = preset.widevineLevel
        )
    }

    fun generateSimIdentity(
        carrier: TelecomCarrierPreset,
        rng: java.util.Random = secureRng
    ): GeneratedSimIdentity {
        return GeneratedSimIdentity(
            imsi = buildValidImsi(carrier.mcc, carrier.mnc, rng),
            iccid = buildValidIccid(carrier.iccidPrefix, rng)
        )
    }

    private fun buildBrandSerial(brand: String, snr6: String, rng: java.util.Random): String {
        fun randAlnum(len: Int) = buildString(len) {
            repeat(len) { append(upperAlnum[rng.nextInt(upperAlnum.length)]) }
        }
        return when (brand) {
            "Samsung" -> "R5CX${randAlnum(2)}${snr6.take(5)}"
            "Google Pixel" -> "4A${snr6.take(2)}1FDH${randAlnum(4)}"
            "Motorola" -> "ZY22${randAlnum(2)}${snr6.take(4)}"
            "Apple iPhone" -> "${randAlnum(4)}${snr6.take(4)}${randAlnum(2)}"
            "Nubia" -> "NX${snr6}${randAlnum(4)}"
            "Sony Xperia" -> "HQ62${snr6.take(4)}${randAlnum(4)}"
            else -> "SN${snr6}${randAlnum(4)}"
        }
    }

    private fun buildOuiMac(
        ouiPrefix: String,
        rng: java.util.Random,
        forceDistinctFrom: String? = null
    ): String {
        var mac: String
        do {
            val b4 = String.format(Locale.US, "%02X", rng.nextInt(256))
            val b5 = String.format(Locale.US, "%02X", rng.nextInt(256))
            val b6 = String.format(Locale.US, "%02X", rng.nextInt(256))
            mac = "$ouiPrefix:$b4:$b5:$b6"
        } while (mac == forceDistinctFrom)
        return mac
    }

    private fun randomHex(length: Int, rng: java.util.Random): String = buildString(length) {
        repeat(length) { append(hexChars[rng.nextInt(16)]) }
    }
}
