package io.github.tavantuan24.asalife.asahome

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.tavantuan24.asalife.asahome.life.LifeGlance
import io.github.tavantuan24.asalife.asahome.w3.AsaHomeInviteWorker
import io.github.tavantuan24.asalife.asahome.w3.AsaHomePhotoExport
import io.github.tavantuan24.asalife.asahome.w3.AsaHomeWidgetMidnightWorker
import io.github.tavantuan24.asalife.asahome.w3.AsaHomeWidgetProvider
import java.io.File
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Review round 2 (t283u): gallery export, invite worker, widget and its midnight refresh. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AsaHomeR2PlatformTest {
    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
    }

    private fun photo(name: String = "asahome_20261127_1.png", bytes: Int = 64): File {
        val dir = File(app.filesDir, "photos").apply { mkdirs() }
        return File(dir, name).apply { writeBytes(ByteArray(bytes) { it.toByte() }) }
    }

    @Test
    fun photoSave_writesPendingThenPublishes_inPicturesAsaLife() = runBlocking<Unit> {
        val media = Robolectric.buildContentProvider(FakeMedia::class.java).create(MediaStore.AUTHORITY).get()
        media.dir = File(app.cacheDir, "fake_media").apply { mkdirs() }
        val f = photo()
        assertNull(AsaHomePhotoExport(app).run("PHOTO_SAVE", f.path))
        val inserted = media.inserts.single()
        assertEquals(1, inserted.getAsInteger(MediaStore.Images.Media.IS_PENDING), "hidden from the gallery while copying")
        assertEquals("Pictures/AsaLife", inserted.getAsString(MediaStore.Images.Media.RELATIVE_PATH))
        assertEquals("image/png", inserted.getAsString(MediaStore.Images.Media.MIME_TYPE))
        assertEquals(0, media.updates.single().getAsInteger(MediaStore.Images.Media.IS_PENDING), "published once complete")
        assertEquals(64L, media.written().length())
    }

    @Test
    fun photoSave_copyFails_removesThePendingRow() = runBlocking<Unit> {
        val media = Robolectric.buildContentProvider(FakeMedia::class.java).create(MediaStore.AUTHORITY).get()
        media.dir = null   // openFile fails
        assertEquals("io", AsaHomePhotoExport(app).run("PHOTO_SAVE", photo().path))
        assertEquals(1, media.deletes)
        assertTrue(media.updates.isEmpty())
    }

    @Test
    fun photoExport_refusesForeignPaths() = runBlocking<Unit> {
        val outside = File(System.getProperty("java.io.tmpdir"), "r2other/photos/asahome_x.png").apply { parentFile!!.mkdirs(); writeBytes(ByteArray(4)) }
        assertEquals("path", AsaHomePhotoExport(app).run("PHOTO_SAVE", "/etc/passwd"))
        assertEquals("path", AsaHomePhotoExport(app).run("PHOTO_SHARE", photo("notes.png").path))
        assertEquals("path", AsaHomePhotoExport(app).run("PHOTO_SAVE", File(app.filesDir, "photos/../photos/missing.png").path))
        // a file outside the app's own folders
        assertEquals("path", AsaHomePhotoExport(app).run("PHOTO_SAVE", outside.path))
        assertEquals("unsupported", AsaHomePhotoExport(app).run("PHOTO_PRINT", photo().path))
    }

    @Test
    fun photoShare_copiesOnlyTheLatest_andGrantsRead() = runBlocking<Unit> {
        val shareDir = File(app.cacheDir, AsaHomePhotoExport.SHARE_DIR).apply { mkdirs() }
        File(shareDir, "asahome_old.png").writeText("old")
        val f = photo("asahome_new.png")
        assertNull(AsaHomePhotoExport(app).run("PHOTO_SHARE", f.path))
        assertEquals(listOf("asahome_new.png"), shareDir.list()!!.toList(), "older share copies are removed")
        val chooser = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals("image/png", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val uri = send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)!!
        assertEquals("${app.packageName}.asahome.photos", uri.authority)
    }

    @Test
    fun inviteWorker_permissionGate_andStop() = runBlocking<Unit> {
        val wm = WorkManager.getInstance(app)
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(!AsaHomeInviteWorker.canNotify(app))
        AsaHomeInviteWorker.setEnabled(app, true)
        assertTrue(wm.getWorkInfosForUniqueWork(AsaHomeInviteWorker.WORK).get().none { it.state == WorkInfo.State.ENQUEUED }, "no worker while notifications are blocked")
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(AsaHomeInviteWorker.canNotify(app))
        AsaHomeInviteWorker.setEnabled(app, true)
        assertEquals(WorkInfo.State.ENQUEUED, wm.getWorkInfosForUniqueWork(AsaHomeInviteWorker.WORK).get().single().state)
        AsaHomeInviteWorker.stop(app)
        assertEquals(WorkInfo.State.CANCELLED, wm.getWorkInfosForUniqueWork(AsaHomeInviteWorker.WORK).get().single().state)
        // Outside AsaLifeApplication (no container), the worker is a quiet no-op.
        val w = TestListenableWorkerBuilder<AsaHomeInviteWorker>(app).build()
        assertTrue(w.doWork() is ListenableWorker.Result.Success)
    }

    @Test
    fun widget_statusText_views_midnight_cancellation() = runBlocking<Unit> {
        assertEquals("Chạm để ghé nhà Asa", AsaHomeWidgetProvider.statusText(null, null))
        val g = LifeGlance(tasksDone = 1, tasksTotal = 3, storyReady = true, visitedToday = false, invites = false)
        val t = AsaHomeWidgetProvider.statusText(g, 42)
        assertTrue(t.startsWith("Việc nhỏ hôm nay 1/3 · 42 xu"))
        assertTrue(t.endsWith("Có chương truyện mới chờ bạn"))
        assertTrue(AsaHomeWidgetProvider.statusText(g.copy(tasksDone = 3, storyReady = false), null).endsWith("xong hết rồi, giỏi quá"))
        assertNotNull(AsaHomeWidgetProvider.views(app, g, 42))
        val bkk = ZoneId.of("Asia/Bangkok")
        val at2330 = java.time.ZonedDateTime.of(2026, 11, 27, 23, 30, 0, 0, bkk).toInstant().toEpochMilli()
        assertEquals(31 * 60_000L, AsaHomeWidgetProvider.millisToMidnight(at2330, bkk))
        val at0000 = java.time.ZonedDateTime.of(2026, 11, 28, 0, 0, 30, 0, bkk).toInstant().toEpochMilli()
        assertTrue(AsaHomeWidgetProvider.millisToMidnight(at0000, bkk) > 23 * 3_600_000L)
        assertEquals(31 * 60_000L, AsaHomeWidgetProvider.scheduleMidnight(app, source = at2330 to kotlinx.datetime.TimeZone.of("Asia/Bangkok")))
        val info = WorkManager.getInstance(app).getWorkInfosForUniqueWork(AsaHomeWidgetProvider.MIDNIGHT_WORK).get().single()
        assertEquals(WorkInfo.State.ENQUEUED, info.state)
        val mw = TestListenableWorkerBuilder<AsaHomeWidgetMidnightWorker>(app).build()
        assertTrue(mw.doWork() is ListenableWorker.Result.Success)
        assertNull(AsaHomeWidgetProvider.readSafely<Int> { error("db") }, "errors become no data")
        assertFailsWith<CancellationException> { AsaHomeWidgetProvider.readSafely<Int> { throw CancellationException("gone") } }
    }

    /** Minimal MediaStore stand-in: records inserts/updates and writes into a temp folder. */
    class FakeMedia : ContentProvider() {
        val inserts = mutableListOf<ContentValues>()
        val updates = mutableListOf<ContentValues>()
        var deletes = 0
        var dir: File? = null
        fun written(): File = File(dir, "1.png")
        override fun onCreate() = true
        override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
        override fun getType(uri: Uri) = "image/png"
        override fun insert(uri: Uri, values: ContentValues?): Uri {
            inserts += ContentValues(values)
            return Uri.withAppendedPath(uri, "1")
        }
        override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int { deletes++; return 1 }
        override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<out String>?): Int {
            updates += ContentValues(values)
            return 1
        }
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val d = dir ?: throw java.io.FileNotFoundException("no media")
            val f = written().apply { if (!exists()) createNewFile() }
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.parseMode(mode))
        }
    }
}
