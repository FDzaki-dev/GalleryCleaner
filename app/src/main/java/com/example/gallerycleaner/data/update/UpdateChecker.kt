package com.example.gallerycleaner

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Batch49 — In-app update, step 1/2 (check-only; download+install UI wired
 * next batch, see PROJECT_STATE.md Pending Queue).
 *
 * Hits GitHub's `/releases/latest` REST API for this repo and decides
 * whether the release currently published is one the person hasn't
 * seen/installed yet.
 *
 * IMPORTANT — why this compares tag STRINGS, not version NUMBERS:
 * The app's own `BuildConfig.VERSION_CODE`/`VERSION_NAME` come from
 * `git rev-list --count HEAD` (commit count), while the GitHub Release
 * tag (`v1.0.<run_number>`, see `.github/workflows/build.yml`) comes from
 * `GITHUB_RUN_NUMBER` — a different, unrelated counter for the exact same
 * release (already flagged as a known mismatch in PROJECT_STATE.md, e.g.
 * APK showing v1.0.44 next to a GitHub Release already at v1.0.165).
 * Comparing those two numbers against each other is meaningless — a
 * higher run_number does not mean "newer than my commit-count version".
 * Fixing that dual-numbering scheme is out of scope for this task (it
 * touches the protected workflow/build files for an unrelated reason), so
 * instead this class sidesteps it entirely: it remembers the tag_name of
 * the release it last told the person about (SharedPreferences, one
 * string), and only reports "update available" when the API returns a
 * *different* tag than that. First-ever check on a fresh install has
 * nothing to compare against yet, so it takes the current latest tag as
 * its baseline and reports up-to-date rather than guessing.
 */
object UpdateChecker {

    private const val TAG = "UpdateChecker"
    private const val GITHUB_API_URL =
        "https://api.github.com/repos/FDzaki-dev/GalleryCleaner/releases/latest"
    private const val PREFS_NAME = "update_checker_prefs"
    private const val KEY_LAST_KNOWN_TAG = "last_known_tag"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    data class UpdateInfo(
        val tagName: String,
        val releaseName: String,
        val releaseNotes: String,
        val shortSummary: String,
        val apkDownloadUrl: String,
        val apkSizeBytes: Long,
        val apkFileName: String,
    )

    private const val SUMMARY_MAX_BULLETS = 5
    private const val SUMMARY_MAX_CHARS = 320

    /**
     * Batch51 — turns the release body into a short, human-readable
     * summary instead of a raw dump: strips `## ` headers, `by @user in
     * <url>` attribution suffixes, and the `**Full Changelog**: <compare-
     * url>` line — that link just points back at a diff, which isn't a
     * substitute for a short in-app summary. Caps at [SUMMARY_MAX_BULLETS]
     * bullets / [SUMMARY_MAX_CHARS] chars so the update dialog stays
     * short. Falls back to a generic line when the body is empty or
     * nothing survives the filtering.
     *
     * Batch76 — the body no longer comes from GitHub's PR-based
     * `generate_release_notes: true`. This repo's workflow pushes straight
     * to `main` (Termux scripts, never a PR), so that feature had nothing
     * to list — every release's "What's Changed" came back empty, which is
     * exactly why the fallback above used to fire on every single release,
     * not just one. `build.yml` now builds the body itself from `git log`
     * messages since the previous tag, in the same `## ` / `- ` /
     * `**Full Changelog**` shape, so this method's filtering needed 0
     * changes. The `by @user in <url>` stripping above is now mostly
     * dormant (this repo's commits aren't PR-attributed) but left in
     * place — harmless no-op here, still correct if a release is ever cut
     * with GitHub's PR-based notes again.
     */
    private fun buildShortSummary(rawBody: String): String {
        if (rawBody.isBlank()) return "Ada rilis baru."

        val attributionSuffix = Regex("""\s+by\s+@\S+\s+in\s+\S+$""", RegexOption.IGNORE_CASE)
        val bullets = rawBody.lineSequence()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.startsWith("#") &&
                    !line.startsWith("**Full Changelog")
            }
            .map { line ->
                line.removePrefix("*").removePrefix("-").trim()
                    .replace(attributionSuffix, "")
                    .trim()
            }
            .filter { it.isNotBlank() }
            .take(SUMMARY_MAX_BULLETS)
            .map { "• $it" }
            .toList()

        if (bullets.isEmpty()) return "Ada rilis baru."

        val joined = bullets.joinToString("\n")
        return if (joined.length > SUMMARY_MAX_CHARS) {
            joined.take(SUMMARY_MAX_CHARS).trimEnd() + "…"
        } else {
            joined
        }
    }

    sealed class CheckResult {
        data object UpToDate : CheckResult()
        data class UpdateAvailable(val info: UpdateInfo) : CheckResult()
        data class Error(val message: String) : CheckResult()
    }

    /** GitHub membatasi permintaan tanpa login per alamat IP; batas itu dijawab 403 atau 429. */
    private fun httpErrorMessage(response: Response): String {
        val resetSeconds = response.header("x-ratelimit-reset")?.toLongOrNull()
        val limited = response.header("x-ratelimit-remaining") == "0"
        if (!limited || resetSeconds == null) return "Kesalahan API GitHub: HTTP ${response.code}"
        val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(resetSeconds * 1_000))
        return "Batas cek GitHub untuk jaringan ini tercapai. Coba lagi pukul $time atau ganti jaringan."
    }

    suspend fun checkForUpdate(context: Context): CheckResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(GITHUB_API_URL)
                .header("Accept", "application/vnd.github+json")
                // GitHub's REST API rejects requests with no User-Agent.
                .header("User-Agent", "GalleryCleaner-App")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext CheckResult.Error(httpErrorMessage(response))
                }

                val bodyString = response.body?.string()
                    ?: return@withContext CheckResult.Error("Respons kosong")

                val json = JSONObject(bodyString)
                val tagName = json.optString("tag_name", "")
                if (tagName.isEmpty()) {
                    return@withContext CheckResult.Error("Rilis tidak memiliki tag_name")
                }

                val assets: JSONArray = json.optJSONArray("assets") ?: JSONArray()
                var apkUrl: String? = null
                var apkSize = 0L
                var apkName = ""
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "").ifEmpty { null }
                        apkSize = asset.optLong("size", 0L)
                        apkName = name
                        break
                    }
                }

                if (apkUrl == null) {
                    return@withContext CheckResult.Error("Rilis terbaru tidak memiliki berkas .apk")
                }

                val rawNotes = json.optString("body", "")
                val info = UpdateInfo(
                    tagName = tagName,
                    releaseName = json.optString("name", tagName),
                    releaseNotes = rawNotes,
                    shortSummary = buildShortSummary(rawNotes),
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = apkSize,
                    apkFileName = apkName,
                )

                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val lastKnownTag = prefs.getString(KEY_LAST_KNOWN_TAG, null)

                when (lastKnownTag) {
                    null -> {
                        // Fresh install / first check ever: no baseline to
                        // compare against, see class doc. Set it now.
                        prefs.edit().putString(KEY_LAST_KNOWN_TAG, tagName).apply()
                        CheckResult.UpToDate
                    }
                    tagName -> CheckResult.UpToDate
                    else -> CheckResult.UpdateAvailable(info)
                }
            }
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.w(TAG, "Update check failed (network)", e)
            CheckResult.Error(e.message ?: "Masalah jaringan")
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            Log.w(TAG, "Update check failed (parse)", e)
            CheckResult.Error(e.message ?: "Kesalahan tak terduga")
        }
    }

    /**
     * Call once a release has been downloaded (or explicitly dismissed by
     * the person) so the *next* check doesn't re-report the same tag.
     */
    fun markTagAsKnown(context: Context, tagName: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_KNOWN_TAG, tagName)
            .apply()
    }

    /**
     * Batch53 — read-only lookup of the tag last recorded via
     * [markTagAsKnown]. Used to pair a leftover downloaded APK
     * (`ApkDownloader.findDownloadedApk`) with the version it belongs to
     * when Settings reopens, without hitting the GitHub API again.
     */
    fun getLastKnownTag(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_KNOWN_TAG, null)
}
