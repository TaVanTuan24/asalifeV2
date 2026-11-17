package io.github.tavantuan24.asalife.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.content.Context
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * Auto Backup (fullBackupOnly) with the scope in the backup XML rules. The
 * agent exists only to note that a restore happened: the restored alarms were
 * armed on another phone, so their past occurrences are not misses here.
 */
class AsaBackupAgent : BackupAgent() {
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit

    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit

    override fun onRestoreFinished() {
        RestoreMarker.mark(this)
    }
}

/** Lives in no-backup storage, so a backup never carries it to another phone. */
object RestoreMarker {
    private fun file(context: Context) = File(context.noBackupFilesDir, "restored_from_backup")

    fun mark(context: Context) {
        runCatching { file(context).createNewFile() }
    }

    /** True once after a restore. */
    fun consume(context: Context): Boolean = file(context).delete()
}
