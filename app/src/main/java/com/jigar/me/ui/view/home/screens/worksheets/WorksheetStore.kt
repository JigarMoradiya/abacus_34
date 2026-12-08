package com.jigar.me.ui.view.home.screens.worksheets

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ClipData
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Resources
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintJob
import android.print.PrintManager
import android.app.PendingIntent
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.os.ConfigurationCompat
import com.jigar.me.R
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.view.ab.AbDivisionSign
import com.jigar.me.ui.view.ab.AbWorld
import com.jigar.me.utils.CommonUtils
import com.jigar.me.utils.FreemiumManager
import com.jigar.me.utils.FreemiumWindow
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale

/*
 * The app side of the worksheet maker: the last filters of each card, today's free sheet, the printed words in the app
 * language, and the PDF (make, print, share). The pure rules live in WorksheetModel.kt.
 * iOS mirror: Abacus/Main/Worksheets/WorksheetStore.swift
 */

@get:StringRes
val WSCard.titleRes: Int
    get() = when (this) {
        WSCard.ADD_SUB -> R.string.exercise_title_add_sub
        WSCard.MULTIPLY -> R.string.Multiplication
        WSCard.DIVIDE -> R.string.Division
    }

/** The big sign on the card. Division follows the sign the parent picked in Settings. */
val WSCard.symbol: String
    get() = when (this) {
        WSCard.ADD_SUB -> "+ −"
        WSCard.MULTIPLY -> "×"
        WSCard.DIVIDE -> AbDivisionSign.sign
    }

val WSCard.accent: Color
    get() = when (this) {
        WSCard.ADD_SUB -> Color(0xFF43A047)
        WSCard.MULTIPLY -> Color(0xFFFB8C00)
        WSCard.DIVIDE -> Color(0xFF8E24AA)
    }

val WSCard.world: AbWorld
    get() = when (this) {
        WSCard.ADD_SUB -> AbWorld.Meadow
        WSCard.MULTIPLY -> AbWorld.Sunset
        WSCard.DIVIDE -> AbWorld.Lagoon
    }

object WorksheetStore {
    private fun key(card: WSCard) = "ws_options_${card.raw}"
    private const val USED_DAY = "ws_free_day"
    private const val USED_SHEET = "ws_free_sheet"

    /** The phone's region (not the app language): Letter paper in the US, Canada, Mexico and the Philippines. */
    private fun region(): String? = runCatching { ConfigurationCompat.getLocales(Resources.getSystem().configuration)[0]?.country }.getOrNull()

    /** The first filters: the app's division sign, Letter paper in the US, Canada, Mexico and the Philippines. */
    fun defaults(): WSOptions = WSOptions.defaults(if (AbDivisionSign.sign == ":") WSDivSign.COLON else WSDivSign.OBELUS, region())

    /** The filters this card was last used with (each card keeps its own). */
    fun options(prefs: AppPreferencesHelper, card: WSCard): WSOptions {
        val saved = prefs.getCustomParam(key(card), "")
        return if (saved.isEmpty()) defaults() else WSOptions.fromJson(saved, base = defaults())
    }

    fun save(prefs: AppPreferencesHelper, card: WSCard, o: WSOptions) = prefs.setCustomParam(key(card), o.toJson())

    // ─── 1 free sheet a day ───

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { calendar = GregorianCalendar(Locale.US) }.format(Date())

    /** A real paid plan: more than 1 page needs it, the free window does not count (owner 2026-12-04). */
    fun paid(prefs: AppPreferencesHelper): Boolean = CommonUtils.checkPurchaseForExerciseExamCCM(prefs)

    fun unlimited(prefs: AppPreferencesHelper): Boolean = FreemiumManager.worksheetsUnlimited(paid(prefs))

    /** "Nothing free" mode: no free daily sheet (owner 2026-12-05); cards, filters and the preview stay open. */
    fun locked(prefs: AppPreferencesHelper): Boolean = FreemiumWindow.coreLocked(paid(prefs))

    /** May this sheet be printed or shared now? */
    fun mayOutput(prefs: AppPreferencesHelper, sheet: String): Boolean = WorksheetAllowance.allowed(
        unlimited = unlimited(prefs), locked = locked(prefs), sheet = sheet, today = today(),
        usedDay = prefs.getCustomParam(USED_DAY, "").ifEmpty { null }, usedSheet = prefs.getCustomParam(USED_SHEET, "").ifEmpty { null },
    )

    /** Today's free sheet was used by [sheet] (only counted for a free user after the free window). */
    fun markOutput(prefs: AppPreferencesHelper, sheet: String) {
        if (unlimited(prefs)) return
        prefs.setCustomParam(USED_DAY, today())
        prefs.setCustomParam(USED_SHEET, sheet)
    }

    /** The sheet the maker opens on for [card]: today's used free sheet again, or [fresh] (WorksheetAllowance.startSeed). */
    fun startSeed(prefs: AppPreferencesHelper, card: WSCard, fresh: Int): Int = WorksheetAllowance.startSeed(
        card, unlimited = unlimited(prefs), today = today(),
        usedDay = prefs.getCustomParam(USED_DAY, "").ifEmpty { null }, usedSheet = prefs.getCustomParam(USED_SHEET, "").ifEmpty { null },
        fresh = fresh,
    )

    /** One more finished Print / Share of [card] today, for the student report (WorksheetDownloads; sent by ProgressSyncManager). */
    fun countDownload(prefs: AppPreferencesHelper, card: WSCard) {
        val key = WorksheetDownloads.KEY
        prefs.setCustomParam(key, WorksheetDownloads.adding(card, today(), prefs.getCustomParam(key, "").ifEmpty { null }))
    }

    /** A free user after the free window who already printed or shared today's sheet. */
    fun freeSheetUsedToday(prefs: AppPreferencesHelper): Boolean = !unlimited(prefs) && prefs.getCustomParam(USED_DAY, "") == today()

    /** A template from the resources with Android's `%1$d` / `%1$s` turned into the page's `{n}` / [named] form. */
    private fun template(r: Resources, @StringRes id: Int, named: String = "n"): String =
        r.getString(id).replace("%1\$d", "{n}").replace("%1\$s", "{$named}")

    private fun pluralTemplate(r: Resources, id: Int, n: Int): String = r.getQuantityString(id, n).replace("%1\$d", "{n}")

    /** The printed words in the language the app shows now. Arabic headers run right to left; the maths stays left to right. */
    fun text(context: Context): WSText {
        val r = context.resources
        return WSText(
            brand = "Abacus Kids",
            titleAddSub = r.getString(R.string.exercise_title_add_sub),
            titleMultiply = r.getString(R.string.Multiplication),
            titleDivide = r.getString(R.string.Division),
            titleRead = r.getString(R.string.ws_title_read),
            answerKey = r.getString(R.string.ws_answer_key),
            name = r.getString(R.string.ws_name),
            date = r.getString(R.string.ws_date),
            score = r.getString(R.string.ws_score),
            footerApp = r.getString(R.string.ws_footer_app),
            rights = "© 2018 Vedaavi. " + r.getString(R.string.ws_rights),
            colourBeads = r.getString(R.string.ws_colour_beads_bar),
            writeNumber = r.getString(R.string.ws_write_number_shown),
            pickFormula = r.getString(R.string.ws_pick_formula),
            readWrite = r.getString(R.string.ws_read_write),
            readColour = r.getString(R.string.ws_read_colour),
            readBoth = r.getString(R.string.ws_read_both),
            pictures = template(r, R.string.ws_n_pictures),
            rodOne = template(r, R.string.ws_n_rod),
            rodMany = template(r, R.string.ws_n_rods),
            digit = pluralTemplate(r, R.plurals.ws_n_digit, 3),
            digitOne = pluralTemplate(r, R.plurals.ws_n_digit, 1),
            digitTwo = pluralTemplate(r, R.plurals.ws_n_digit, 2),
            questions = template(r, R.string.ws_n_questions),
            noRemainders = r.getString(R.string.ws_no_remainders),
            finalOnlyNote = r.getString(R.string.ws_final_only_note),
            upTo = template(r, R.string.ws_up_to_n),
            facts = template(r, R.string.ws_n_facts),
            sums = template(r, R.string.ws_n_sums),
            numbersRange = template(r, R.string.ws_numbers_range),
            numbersEach = template(r, R.string.ws_numbers_each),
            formulasList = template(r, R.string.ws_formulas_list, named = "list"),
            formulasCount = template(r, R.string.ws_n_formulas),
            allFormulas = r.getString(R.string.ws_all_formulas),
            directOnly = r.getString(R.string.ws_direct_only),
            smallFriend = r.getString(R.string.ws_small_friend),
            bigFriend = r.getString(R.string.ws_big_friend),
            family = r.getString(R.string.l2_chapter10_title),
            mix = template(r, R.string.ws_mix_range, named = "range"),
            rtl = r.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL,
        )
    }

    /** "1D", "2D" ... for the digit-type chips ("2D × 1D"). */
    fun digitShort(context: Context, n: Int): String = context.resources.getQuantityString(R.plurals.ws_n_digit_short, n, n)
}

/** Debug builds only (set from the `ab_screen` previews): screenshot helpers, never touched in a release. */
object WorksheetDebug {
    /** Open the Filter panel scrolled to the bottom (Pages, Paper). */
    var filtersAtEnd = false
    /** Open the full-screen viewer as soon as the maker shows. */
    var openZoom = false
    /** Write this sheet's real PDF to the app's external files dir (`ws_test.pdf`) when the maker opens. */
    var writePdf = false
}

/** Makes the PDF and hands it to the print window or the share sheet. */
object WorksheetOutput {
    /**
     * The question pages, then their answer pages when the filter asks for them; the watermark on every page. Call off the
     * main thread. null when the PDF could not be written. PDFs are kept 1 day (cacheDir/Worksheets, WorksheetFiles).
     */
    fun makePDF(context: Context, card: WSCard, options: WSOptions, seed: Int, paid: Boolean, text: WSText): File? {
        val o = options.copy(pages = WorksheetAllowance.pages(options.pages, paid))
        val pages = WorksheetPage.allPages(card, o, seed, text)
        val file = WorksheetFiles.newPdf(File(context.cacheDir, "Worksheets"), fileName(card, o, text), System.currentTimeMillis())
        return if (WorksheetPDF.write(pages, o.paper, file, WorksheetPainter.watermark(context), WorksheetPainter.logo(context))) file else null
    }

    /** "Abacus Kids - Multiplication - 2026-12-04" (no characters a file name cannot hold). */
    fun fileName(card: WSCard, o: WSOptions, t: WSText): String =
        "${t.brand} - ${WorksheetPage.title(card, o, t)} - ${WorksheetStore.today()}".replace(Regex("[/\\\\:?%*|\"<>]"), " ")

    /**
     * The system print window with the written PDF. [done] is true once the job was sent to a printer (or saved as PDF
     * from it); false when the parent backed out.
     */
    fun print(activity: Activity, file: File, jobName: String, paper: WSPaper, done: (Boolean) -> Unit) {
        val manager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return done(false)
        var job: PrintJob? = null
        var reported = false
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?, cancellationSignal: CancellationSignal?,
                                  callback: LayoutResultCallback, extras: Bundle?) {
                if (cancellationSignal?.isCanceled == true) { callback.onLayoutCancelled(); return }
                val info = PrintDocumentInfo.Builder(file.name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build()
                callback.onLayoutFinished(info, oldAttributes != newAttributes)
            }

            override fun onWrite(pages: Array<out PageRange>?, destination: ParcelFileDescriptor, cancellationSignal: CancellationSignal?,
                                 callback: WriteResultCallback) {
                // the PDF is already written: stream it as it is
                val ok = runCatching {
                    FileInputStream(file).use { input -> FileOutputStream(destination.fileDescriptor).use { input.copyTo(it) } }
                }.isSuccess
                if (cancellationSignal?.isCanceled == true) callback.onWriteCancelled()
                else if (ok) callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) else callback.onWriteFailed(null)
            }

            override fun onFinish() {
                if (reported) return
                reported = true
                val j = job
                done(j != null && (j.isQueued || j.isStarted || j.isCompleted || j.isBlocked))
            }
        }
        // the print window starts on the sheet's own paper (it picked Letter for an A4 sheet: owner's Xiaomi 2026-12-05)
        val media = if (paper == WSPaper.LETTER) PrintAttributes.MediaSize.NA_LETTER else PrintAttributes.MediaSize.ISO_A4
        job = runCatching { manager.print(jobName, adapter, PrintAttributes.Builder().setMediaSize(media).build()) }.getOrNull()
        if (job == null && !reported) { reported = true; done(false) }
    }

    private const val SHARED_ACTION = "com.jigar.me.WORKSHEET_SHARED"
    private var shareReceiver: BroadcastReceiver? = null

    /**
     * The share sheet with the PDF (WhatsApp, Gmail, Drive ...). Android tells the app which app the parent picked (not
     * whether that app then sent it): [done] is called once, true when an app was picked. A share sheet closed without a
     * pick never calls it.
     */
    fun share(activity: Activity, file: File, done: (Boolean) -> Unit) {
        val uri = runCatching { FileProvider.getUriForFile(activity, activity.packageName + ".worksheets", file) }.getOrNull() ?: return done(false)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            // The PDF also as ClipData: createChooser then gives the share sheet its own read grant. Without it the
            // share sheet could not read the file, and Gmail opened with "Permission denied" and hung (Xiaomi 2026-12-05).
            // (built by hand: ClipData.newUri asks the provider for its type and crashed on the Xiaomi, "connection is null")
            clipData = ClipData(file.name, arrayOf("application/pdf"), ClipData.Item(uri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val app = activity.applicationContext
        shareReceiver?.let { runCatching { app.unregisterReceiver(it) } }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                runCatching { app.unregisterReceiver(this) }
                if (shareReceiver === this) shareReceiver = null
                done(true)
            }
        }
        shareReceiver = receiver
        ContextCompat.registerReceiver(app, receiver, IntentFilter(SHARED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        val picked = PendingIntent.getBroadcast(app, 7104, Intent(SHARED_ACTION).setPackage(app.packageName), flags)
        val chooser = Intent.createChooser(send, null, picked.intentSender)
        runCatching { activity.startActivity(chooser) }.onFailure {
            runCatching { app.unregisterReceiver(receiver) }
            shareReceiver = null
            done(false)
        }
    }
}
