package io.github.tavantuan24.asalife.fixtures

import android.util.AtomicFile
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject

/**
 * Android's rename replaces the target atomically. Robolectric on a Windows host
 * cannot rename onto an existing file and only logs the failure, so a second
 * AtomicFile write is silently lost. This keeps device semantics on every host.
 */
@Implements(AtomicFile::class)
class ShadowReplacingAtomicFile {
    @RealObject
    private lateinit var realFile: AtomicFile

    @Implementation
    protected fun finishWrite(str: FileOutputStream?) {
        if (str == null) return
        runCatching { str.fd.sync() }
        str.close()
        val base = realFile.baseFile
        Files.move(
            File(base.path + ".new").toPath(),
            base.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    }
}
