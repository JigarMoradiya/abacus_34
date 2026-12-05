package com.jigar.me.utils

import android.content.Context
import android.telephony.TelephonyManager
import com.revenuecat.purchases.Purchases
import java.util.Locale

/** The user's country as ISO 3166-1 alpha-2 ("IN"), for the admin's push filters; null when nothing is known. */
object DeviceCountry {
    // The Play Store country (what the user is billed in) is the most reliable; RevenueCat knows it once the store has
    // connected. Before that: the SIM or network country (the carrier, not a display setting), then the phone's region.
    fun code(context: Context): String? {
        val store = try { Purchases.sharedInstance.storefrontCountryCode } catch (e: Exception) { null }
        val telephony = try { context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager } catch (e: Exception) { null }
        val sim = try { telephony?.simCountryIso } catch (e: Exception) { null }
        val network = try { telephony?.networkCountryIso } catch (e: Exception) { null }
        return pick(listOf(store, sim, network, Locale.getDefault().country))
    }

    /** The first real two-letter country among [candidates]. A Play account without a country answers "ZZ" (unknown), so the
     *  placeholder codes count as no answer and the search goes on to the SIM, the network and the phone's region. */
    fun pick(candidates: List<String?>): String? = candidates
        .map { it?.trim()?.uppercase(Locale.ROOT).orEmpty() }
        .firstOrNull { it.length == 2 && it.all { c -> c in 'A'..'Z' } && !isPlaceholder(it) }

    // ISO 3166-1 user-assigned codes: AA, QM-QZ, XA-XZ, ZZ. XK is in that range but is used for Kosovo, a real country.
    private fun isPlaceholder(code: String): Boolean = when {
        code == "XK" -> false
        code == "AA" || code == "ZZ" -> true
        code[0] == 'Q' -> code[1] >= 'M'
        else -> code[0] == 'X'
    }
}
