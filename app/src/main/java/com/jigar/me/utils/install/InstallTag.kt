package com.jigar.me.utils.install

import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * The tag of the Play Store link a parent installed from (the Play Install Referrer), e.g.
 * "utm_source=facebook&utm_medium=paid&utm_campaign=ad1". Play's own search gives "utm_source=google-play&utm_medium=organic";
 * a Google Ads click carries "gclid". The app sends the raw text to the server, which keeps the real rules
 * (backend src/helper/install-source.js); this copy only decides whether to ask "How did you find us?".
 */
data class InstallTag(val source: String?, val medium: String?, val campaign: String?) {

    /** A real tag (an ad, the website, a shared link), not Play's own search and not empty. */
    val isAd: Boolean get() = source != null && source != "google-play" && medium != "organic"

    companion object {
        fun parse(raw: String?): InstallTag {
            val text = raw?.trim().orEmpty()
            // some links send it encoded once more ("utm_source%3Dfacebook")
            val decoded = if (text.contains('=')) text else runCatching { URLDecoder.decode(text, "UTF-8") }.getOrDefault("")
            val params = decoded.split('&').mapNotNull { part ->
                val at = part.indexOf('=')
                if (at <= 0) null
                else part.substring(0, at) to runCatching { URLDecoder.decode(part.substring(at + 1), "UTF-8") }.getOrDefault("")
            }.toMap()
            var source = clean(params["utm_source"])
            var medium = clean(params["utm_medium"])
            if (source == null && listOf("gclid", "gbraid", "wbraid").any { !params[it].isNullOrBlank() }) {
                source = "google-ads"
                medium = medium ?: "cpc"
            }
            return InstallTag(source, medium, clean(params["utm_campaign"]))
        }

        /** The same cleaning as the server: lower case, spaces to "-", only a-z 0-9 . _ -; Play's "(not set)" is nothing. */
        private fun clean(value: String?): String? {
            val text = value?.trim()?.lowercase(Locale.ROOT)?.replace(Regex("\\s+"), "-")?.replace(Regex("[^a-z0-9._-]"), "")
            return text?.takeIf { it.isNotEmpty() && it != "not-set" }
        }

        /** Ask the parent only on a new install whose link had no tag (an ad's link already says where they came from). */
        fun asksFoundVia(freshInstall: Boolean, tag: InstallTag): Boolean = freshInstall && !tag.isAd

        /**
         * Which Home open asks (owner 2026-12-30): a link with no tag at all (or Play's "(not set)") tells nothing, so the
         * very first open asks; Play's own search ("google-play" / organic) still waits for the second open.
         */
        fun asksFoundViaAtOpen(homeOpens: Int, tag: InstallTag): Boolean = homeOpens >= (if (tag.source == null) 1 else 2)

        /** "2026-12-15T04:30:00Z" */
        fun isoUtc(millis: Long): String =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(millis))

        /** The app's own Share link: installs from it show as "share_app" in the admin panel. */
        fun shareLink(packageName: String): String =
            "https://play.google.com/store/apps/details?id=$packageName&referrer=utm_source%3Dshare_app%26utm_medium%3Dandroid"
    }
}
