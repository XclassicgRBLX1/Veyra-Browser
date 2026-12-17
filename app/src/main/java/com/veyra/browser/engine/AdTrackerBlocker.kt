package com.veyra.browser.engine

import android.webkit.WebResourceResponse
import com.veyra.browser.rust.VeyraNative
import java.io.ByteArrayInputStream
import java.net.URI

enum class BlockCategory {
    NONE, AD, TRACKER
}

object AdTrackerBlocker {

    private val AD_DOMAINS = hashSetOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "adnxs.com",
        "adsrvr.org",
        "advertising.com",
        "adform.net",
        "adroll.com",
        "adcolony.com",
        "admob.com",
        "applovin.com",
        "amazon-adsystem.com",
        "criteo.com",
        "criteo.net",
        "outbrain.com",
        "taboola.com",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "casalemedia.com",
        "media.net",
        "moatads.com",
        "revcontent.com",
        "mgid.com",
        "propellerads.com",
        "popads.net",
        "popcash.net",
        "exoclick.com",
        "bidswitch.net",
        "smartadserver.com",
        "yieldmo.com",
        "zedo.com",
        "sharethrough.com",
        "33across.com",
        "inmobi.com",
        "vungle.com",
        "unityads.unity3d.com"
    )

    private val TRACKER_DOMAINS = hashSetOf(
        "google-analytics.com",
        "analytics.google.com",
        "googletagmanager.com",
        "googletagservices.com",
        "scorecardresearch.com",
        "quantserve.com",
        "hotjar.com",
        "mixpanel.com",
        "segment.io",
        "segment.com",
        "amplitude.com",
        "fullstory.com",
        "clarity.ms",
        "mouseflow.com",
        "crazyegg.com",
        "chartbeat.com",
        "omtrdc.net",
        "demdex.net",
        "krxd.net",
        "bluekai.com",
        "rlcdn.com",
        "tapad.com",
        "dotomi.com",
        "newrelic.com",
        "nr-data.net",
        "sentry.io",
        "bugsnag.com",
        "branch.io",
        "appsflyer.com",
        "adjust.com",
        "kochava.com",
        "pixel.facebook.com",
        "connect.facebook.net",
        "analytics.twitter.com",
        "ads-twitter.com",
        "pixel.wp.com",
        "sb.scorecardresearch.com",
        "mc.yandex.ru",
        "statcounter.com"
    )

    private val AD_PATH_KEYWORDS = listOf(
        "/pagead/", "/adsense/", "/adserver/", "/doubleclick/",
        "/bannerad", "/popunder", "prebid.js", "gpt.js"
    )

    private val TRACKER_PATH_KEYWORDS = listOf(
        "/gtag/js", "/analytics.js", "/fbevents.js", "/pixel?",
        "/collect?v=", "/beacon.js", "fingerprintjs"
    )

    fun classifyRequest(
        requestUrl: String,
        pageHost: String,
        blockAds: Boolean,
        blockTrackers: Boolean
    ): BlockCategory {
        if (!blockAds && !blockTrackers) return BlockCategory.NONE
        if (VeyraNative.isNativeLoaded) {
            return when (VeyraNative.classifyRequest(requestUrl, pageHost, blockAds, blockTrackers)) {
                1 -> BlockCategory.AD
                2 -> BlockCategory.TRACKER
                else -> BlockCategory.NONE
            }
        }
        val uri = runCatching { URI(requestUrl) }.getOrNull() ?: return BlockCategory.NONE
        val host = (uri.host ?: "").lowercase()
        if (host.isBlank()) return BlockCategory.NONE

        // Do not block first-party main host directly
        if (host == pageHost || pageHost.endsWith(".$host")) {
            return BlockCategory.NONE
        }

        if (blockAds && matchesDomainSet(host, AD_DOMAINS)) {
            return BlockCategory.AD
        }
        if (blockTrackers && matchesDomainSet(host, TRACKER_DOMAINS)) {
            return BlockCategory.TRACKER
        }

        val lowerUrl = requestUrl.lowercase()
        if (blockAds && AD_PATH_KEYWORDS.any { lowerUrl.contains(it) }) {
            return BlockCategory.AD
        }
        if (blockTrackers && TRACKER_PATH_KEYWORDS.any { lowerUrl.contains(it) }) {
            return BlockCategory.TRACKER
        }
        return BlockCategory.NONE
    }

    fun matchesDomainSet(host: String, domainSet: Set<String>): Boolean {
        if (domainSet.contains(host)) return true
        var idx = host.indexOf('.')
        while (idx != -1 && idx + 1 < host.length) {
            val parent = host.substring(idx + 1)
            if (domainSet.contains(parent)) return true
            idx = host.indexOf('.', idx + 1)
        }
        return false
    }

    fun emptyBlockedResponse(): WebResourceResponse = WebResourceResponse(
        "text/plain",
        "utf-8",
        200,
        "Blocked by VEYRA Shield",
        mapOf("X-Veyra-Shield" to "blocked"),
        ByteArrayInputStream(ByteArray(0))
    )

    const val COSMETIC_AD_HIDE_JS = """
        (function() {
            if (window.__veyraCosmeticApplied) return;
            window.__veyraCosmeticApplied = true;
            var style = document.createElement('style');
            style.id = 'veyra-adblock-style';
            style.textContent = [
                'ins.adsbygoogle',
                '[id^="google_ads_iframe"]',
                '[id^="div-gpt-ad"]',
                '.ad-container, .ad-banner, .sponsored-ad, .taboola-widget, .outbrain-widget',
                '[data-ad-slot], [data-google-query-id]'
            ].join(',') + ' { display: none !important; height: 0 !important; min-height: 0 !important; }';
            (document.head || document.documentElement).appendChild(style);
        })();
    """
}
