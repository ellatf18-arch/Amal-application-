package com.example.core

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class AmalCopy(
    val tagline: String,
    val positioning: String,
    val getBusinessOnline: String,
    val exploreAmal: String,
    val navExplore: String,
    val navOwner: String,
    val navMenuQr: String,
    val navAiStudio: String,
    val navOpsMore: String,
    val signInWithGoogle: String,
    val registerBusiness: String,
    val publishMenu: String,
    val previewPublicMenu: String,
    val lowBandwidthLabel: String,
    val currencyLabel: String,
    val launchedFrom: String,
)

object AmalLocalization {
    fun copy(language: AppLanguage): AmalCopy = when (language) {
        AppLanguage.ENGLISH -> AmalCopy(
            tagline = "ONE PLATFORM. INFINITE POSSIBILITIES.",
            positioning = "One Intelligent Platform for Every Food and Hospitality Business.",
            getBusinessOnline = "Get Your Business Online",
            exploreAmal = "Explore AMAL",
            navExplore = "Explore",
            navOwner = "Owner",
            navMenuQr = "Menu & QR",
            navAiStudio = "AI Studio",
            navOpsMore = "Ops & Admin",
            signInWithGoogle = "Sign in with Google",
            registerBusiness = "Register Business",
            publishMenu = "Publish Menu",
            previewPublicMenu = "View Public Menu",
            lowBandwidthLabel = "Low-Bandwidth Mode",
            currencyLabel = "ETB",
            launchedFrom = "Jimma, Oromia • Ethiopia → Global",
        )
        AppLanguage.AMHARIC -> AmalCopy(
            tagline = "አንድ መድረክ። ማለቂያ የሌላቸው እድሎች።",
            positioning = "ለእያንዳንዱ የምግብ እና የእንግዳ ተቀባይነት ንግድ አንድ ብልህ መድረክ።",
            getBusinessOnline = "ንግድዎን ኦንላይን ያድርጉ",
            exploreAmal = "AMALን ያስሱ",
            navExplore = "መነሻ",
            navOwner = "ዳሽቦርድ",
            navMenuQr = "ሜኑ እና QR",
            navAiStudio = "AI ረዳት",
            navOpsMore = "አስተዳደር",
            signInWithGoogle = "በGoogle ይግቡ",
            registerBusiness = "ንግድ ይመዝግቡ",
            publishMenu = "ሜኑ ይልቀቁ",
            previewPublicMenu = "የሕዝብ ሜኑ ይዩ",
            lowBandwidthLabel = "ዝቅተኛ ዳታ ሁነታ",
            currencyLabel = "ብር (ETB)",
            launchedFrom = "ጅማ፣ ኦሮሚያ • ኢትዮጵያ → ዓለም",
        )
        AppLanguage.AFAAN_OROMO -> AmalCopy(
            tagline = "WALTAAJII TOKKO. CARRAALEE DAANGAA HIN QABNE.",
            positioning = "Daldala Nyaataa fi Keessummeessaa Hundaaf Waltaajii Qaroo Tokko.",
            getBusinessOnline = "Daldala Keessan Toora Interneetii Galchaa",
            exploreAmal = "AMAL Qoradhaa",
            navExplore = "Daawwii",
            navOwner = "Abbaa Qabeenyaa",
            navMenuQr = "Meenuu & QR",
            navAiStudio = "AI Studio",
            navOpsMore = "Bulchiinsa",
            signInWithGoogle = "Google'n Seenaa",
            registerBusiness = "Daldala Galmeessaa",
            publishMenu = "Meenuu Maxxansaa",
            previewPublicMenu = "Meenuu Hawaasaa Ilaalaa",
            lowBandwidthLabel = "Haala Daataa Xiqqaa",
            currencyLabel = "ETB",
            launchedFrom = "Jimmaa, Oromiyaa • Itoophiyaa → Addunyaa",
        )
    }

    fun formatEtb(amount: Double): String {
        val fmt = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return "ETB ${fmt.format(amount)}"
    }

    fun addisAbabaQuotaDayKey(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("Africa/Addis_Ababa")
        return sdf.format(Date(nowMs))
    }
}
