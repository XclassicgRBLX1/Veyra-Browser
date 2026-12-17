use crate::url_engine::extract_host;

pub const BLOCK_NONE: i32 = 0;
pub const BLOCK_AD: i32 = 1;
pub const BLOCK_TRACKER: i32 = 2;

const AD_DOMAINS: &[&str] = &[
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
    "unityads.unity3d.com",
];

const TRACKER_DOMAINS: &[&str] = &[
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
    "statcounter.com",
];

const AD_PATH_KEYWORDS: &[&str] = &[
    "/pagead/",
    "/adsense/",
    "/adserver/",
    "/doubleclick/",
    "/bannerad",
    "/popunder",
    "prebid.js",
    "gpt.js",
];

const TRACKER_PATH_KEYWORDS: &[&str] = &[
    "/gtag/js",
    "/analytics.js",
    "/fbevents.js",
    "/pixel?",
    "/collect?v=",
    "/beacon.js",
    "fingerprintjs",
];

#[inline]
fn matches_domain_set(host: &str, list: &[&str]) -> bool {
    if list.contains(&host) {
        return true;
    }
    let mut rest = host;
    while let Some(dot) = rest.find('.') {
        let parent = &rest[dot + 1..];
        if parent.is_empty() {
            break;
        }
        if list.contains(&parent) {
            return true;
        }
        rest = parent;
    }
    false
}

pub fn classify_request(
    request_url: &str,
    page_host: &str,
    block_ads: bool,
    block_trackers: bool,
) -> i32 {
    if !block_ads && !block_trackers {
        return BLOCK_NONE;
    }
    let host = extract_host(request_url);
    if host.is_empty() {
        return BLOCK_NONE;
    }
    let page_lower = page_host.trim().to_ascii_lowercase();
    if !page_lower.is_empty() && (host == page_lower || page_lower.ends_with(&format!(".{host}"))) {
        return BLOCK_NONE;
    }

    if block_ads && matches_domain_set(&host, AD_DOMAINS) {
        return BLOCK_AD;
    }
    if block_trackers && matches_domain_set(&host, TRACKER_DOMAINS) {
        return BLOCK_TRACKER;
    }

    let lower = request_url.to_ascii_lowercase();
    if block_ads && AD_PATH_KEYWORDS.iter().any(|k| lower.contains(k)) {
        return BLOCK_AD;
    }
    if block_trackers && TRACKER_PATH_KEYWORDS.iter().any(|k| lower.contains(k)) {
        return BLOCK_TRACKER;
    }
    BLOCK_NONE
}
