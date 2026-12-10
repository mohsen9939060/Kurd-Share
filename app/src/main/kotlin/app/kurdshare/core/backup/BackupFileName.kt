package app.kurdshare.core.backup

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Suggested file name for a new backup, e.g. `kurd-share-backup-20261210.json`. */
object BackupFileName {
    fun suggest(timeMillis: Long): String {
        val format = SimpleDateFormat("yyyyMMdd", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return "kurd-share-backup-${format.format(Date(timeMillis))}.json"
    }
}
