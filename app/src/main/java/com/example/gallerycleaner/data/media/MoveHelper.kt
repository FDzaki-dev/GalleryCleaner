package com.example.gallerycleaner

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import android.util.Log

/**
 * Moves a MediaStore item into a different folder — the backend for
 * ROADMAP.md Fase A item 2 ("Organize" swipe action / 3rd action button).
 *
 * Mirrors ImageCompressor's exact scoped-storage dance for the same reason
 * DeleteHelper does: writing to a MediaStore entry the app doesn't own hits
 * the Android 10+ permission wall, and Android exposes the same "try, and
 * if denied, ask via a system prompt" two-step for updates as for deletes.
 *
 * Correction (Batch16 audit): ROADMAP.md previously claimed a `moveTo`
 * primitive already existed in `MediaDataSource`. That was wrong — grep
 * only ever matched `Cursor.moveToNext()`, an unrelated API. No move
 * primitive existed before this file. Built from scratch here.
 */
object MoveHelper {

    sealed class Result {
        /** [newRelativePath] is what to reflect in local app state (e.g.
         *  removing the item from the currently-open folder's group). */
        data class Success(val newRelativePath: String) : Result()
        /** Batch62 (Audit Gap P1 #9): the file itself was confirmed moved on
         *  disk, but MediaStore's row could NOT be confirmed updated (the
         *  direct ContentResolver.update() call either matched 0 rows or
         *  threw, AND the media scanner's own follow-up scan — awaited, not
         *  fire-and-forget — still came back without a valid entry at the
         *  new location). No longer produced since the pre-API-29 path was removed (minSdk 31).
         *  Callers should NOT silently treat this the same as [Success] for
         *  local state — the whole point is surfacing the ambiguity rather
         *  than repeating the bug this replaces (see PROJECT_STATE.md
         *  Batch62 for what MainActivity.kt does with it). */
        data class PartialSuccess(val newRelativePath: String) : Result()
        /** Destination is the same folder the item is already in — nothing
         *  to do, not an error. */
        object AlreadyThere : Result()
        object Failed : Result()
        data class NeedsPermission(val recoverySender: android.content.IntentSender) : Result()
    }

    /** True on API levels where `MediaStore.createWriteRequest()` exists —
     *  same batched single-consent-dialog path used for compression, and
     *  the one MainActivity should prefer for a multi-select "Organize"
     *  from grid mode. Below this, per-item `RecoverableSecurityException`
     *  handling (caught below) is the only mechanism available. */
    fun supportsBatchWriteRequest(): Boolean = true

    /** [targetRelativePath] must match the shape `MediaItem.relativePath`
     *  already uses elsewhere in this app: a folder path with a trailing
     *  slash, e.g. `"Pictures/GalleryCleaner/Organized/"`.
     * */
    fun moveTo(context: Context, item: MediaItem, targetRelativePath: String): Result {
        val normalizedTarget = if (targetRelativePath.endsWith("/")) targetRelativePath else "$targetRelativePath/"
        if (normalizedTarget == item.relativePath) return Result.AlreadyThere

        return moveViaRelativePath(context, item, normalizedTarget)
    }

    /** API 29+: updating RELATIVE_PATH through the provider physically
     *  relocates the underlying file on disk — this is the documented,
     *  intended way to "move" a MediaStore entry under scoped storage,
     *  not just a metadata change. */
    private fun moveViaRelativePath(context: Context, item: MediaItem, normalizedTarget: String): Result {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.RELATIVE_PATH, normalizedTarget)
        }
        return try {
            val rows = context.contentResolver.update(item.uri, values, null, null)
            if (rows > 0) Result.Success(normalizedTarget) else Result.Failed
        } catch (e: RecoverableSecurityException) {
            Result.NeedsPermission(e.userAction.actionIntent.intentSender)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            Log.e("MoveHelper", "Gagal memindahkan (RELATIVE_PATH): ${item.uri}", e)
            Result.Failed
        }
    }
}
