package com.veyra.browser.engine

import com.veyra.browser.rust.VeyraNative
import java.net.URI

data class ThreatAssessment(
    val isDangerous: Boolean,
    val reason: String = ""
)

object SafeBrowsingGuard {

    private val DANGEROUS_DOWNLOAD_EXTENSIONS = setOf(
        "apk", "exe", "msi", "bat", "cmd", "sh", "dex", "jar", "scr", "vbs", "ps1", "dmg"
    )

    private val KNOWN_SUSPICIOUS_DOMAINS = setOf(
        "testsafebrowsing.appspot.com",
        "malware.testing.google.test",
        "phishing.testing.google.test"
    )

    fun assessUrl(url: String): ThreatAssessment {
        if (url.isBlank()) return ThreatAssessment(false)
        if (VeyraNative.isNativeLoaded) {
            val reason = VeyraNative.assessUrlThreat(url)
            return ThreatAssessment(reason.isNotBlank(), reason)
        }
        val lower = url.trim().lowercase()
        if (lower.startsWith("javascript:") || lower.startsWith("vbscript:")) {
            return ThreatAssessment(true, "Blocked potentially unsafe script navigation scheme.")
        }
        val uri = runCatching { URI(url) }.getOrNull() ?: return ThreatAssessment(false)
        val scheme = (uri.scheme ?: "").lowercase()
        val host = (uri.host ?: "").lowercase()

        if (scheme == "javascript" || scheme == "vbscript") {
            return ThreatAssessment(true, "Blocked potentially unsafe script navigation scheme.")
        }

        if (KNOWN_SUSPICIOUS_DOMAINS.any { host == it || host.endsWith(".$it") }) {
            return ThreatAssessment(true, "Flagged by Safe Browsing threat intelligence.")
        }

        // Punycode homograph warning heuristic (mixed suspicious xn-- with auth-looking keywords)
        if (host.contains("xn--") &&
            (host.contains("login") || host.contains("bank") || host.contains("paypal") || host.contains("google"))
        ) {
            return ThreatAssessment(
                true,
                "Suspicious internationalized domain (possible homograph spoofing)."
            )
        }

        // Excessive credential-in-URL phishing pattern (https://trusted.com@evil.com)
        if (!uri.userInfo.isNullOrBlank() && uri.userInfo!!.contains(".")) {
            return ThreatAssessment(
                true,
                "Deceptive URL containing embedded '@' host spoofing."
            )
        }

        return ThreatAssessment(false)
    }

    fun isDangerousFileName(fileName: String): Boolean {
        if (VeyraNative.isNativeLoaded) {
            return VeyraNative.isDangerousFileName(fileName)
        }
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in DANGEROUS_DOWNLOAD_EXTENSIONS
    }
}
