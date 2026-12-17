package com.veyra.browser

import com.veyra.browser.engine.AdTrackerBlocker
import com.veyra.browser.engine.BlockCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class AdTrackerBlockerTest {

    @Test
    fun blocksKnownAdDomainsAndSubdomains() {
        assertEquals(
            BlockCategory.AD,
            AdTrackerBlocker.classifyRequest(
                requestUrl = "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
                pageHost = "example.com",
                blockAds = true,
                blockTrackers = true
            )
        )
        assertEquals(
            BlockCategory.AD,
            AdTrackerBlocker.classifyRequest(
                requestUrl = "https://sub.doubleclick.net/pixel",
                pageHost = "news.example.com",
                blockAds = true,
                blockTrackers = true
            )
        )
    }

    @Test
    fun blocksKnownTrackerDomains() {
        assertEquals(
            BlockCategory.TRACKER,
            AdTrackerBlocker.classifyRequest(
                requestUrl = "https://www.google-analytics.com/analytics.js",
                pageHost = "example.org",
                blockAds = true,
                blockTrackers = true
            )
        )
    }

    @Test
    fun respectsDisabledFlagsAndFirstPartyHost() {
        assertEquals(
            BlockCategory.NONE,
            AdTrackerBlocker.classifyRequest(
                requestUrl = "https://doubleclick.net/ad.js",
                pageHost = "example.com",
                blockAds = false,
                blockTrackers = true
            )
        )
        assertEquals(
            BlockCategory.NONE,
            AdTrackerBlocker.classifyRequest(
                requestUrl = "https://github.com/assets/app.js",
                pageHost = "github.com",
                blockAds = true,
                blockTrackers = true
            )
        )
    }
}
