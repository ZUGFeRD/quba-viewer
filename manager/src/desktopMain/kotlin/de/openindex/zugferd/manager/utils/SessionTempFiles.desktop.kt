/*
 * Copyright (c) 2024-2025 Andreas Rudolph <andy@openindex.de>.
 *
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package de.openindex.zugferd.manager.utils

import de.openindex.zugferd.manager.APP_LOGGER
import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes
import kotlin.io.path.Path

/**
 * The temp files of one running Quba: HTML previews, opened attachments, PDF export.
 *
 * All of them go into one folder per Quba process, `<temp>/quba-session-<random>/`, which holds
 * a lock file for as long as Quba runs. The lock is a file lock of the operating system, so it
 * is released however the process ends: normal exit, crash, "End task" in the task manager.
 * After a power loss there are no locks at all once the computer is back up. So:
 * - on a normal exit [deleteSession] removes the whole folder;
 * - otherwise the next Quba start finds a folder whose lock it can take, which means its owner
 *   is gone, and deletes it ([deleteLeftovers]). A folder whose lock is taken belongs to another
 *   running Quba and stays, so two Quba windows never delete each other's files.
 *
 * A process id in the folder would not do: Windows reuses them, so after a reboot the same id
 * can belong to another program, and the folder would never be cleaned up.
 *
 * Files Windows won't let go of (an attachment still open in Excel, say) stay behind and are
 * tried again at the next start.
 */
class SessionTempFiles(private val root: Path) {

    private class Session(val dir: Path, val channel: FileChannel, val lock: FileLock)

    private var session: Session? = null

    /** The session folder. Created together with its lock on first use. */
    @Synchronized
    fun dir(): Path {
        session?.let { return it.dir }
        Files.createDirectories(root)
        val dir = Files.createTempDirectory(root, SESSION_PREFIX)
        val channel = FileChannel.open(dir.resolve(LOCK_FILE), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
        val lock = try {
            channel.tryLock() ?: throw IOException("Sperrdatei in $dir ist belegt.")
        } catch (e: Exception) {
            channel.close()
            throw e
        }
        session = Session(dir, channel, lock)
        APP_LOGGER.info("Temp-Ordner dieser Sitzung: $dir")
        return dir
    }

    /** The subfolder [name] of the session folder, created if needed. */
    fun subDir(name: String): File = dir().resolve(name).toFile().apply { mkdirs() }

    @Synchronized
    private fun currentDir(): Path? = session?.dir

    /**
     * Deletes the session folder with everything in it. Called on a normal exit, after the
     * browsers are closed. What can't be deleted now is removed at the next start.
     */
    @Synchronized
    fun deleteSession() {
        val s = session ?: return
        session = null
        try {
            s.lock.release()
        } catch (e: IOException) {
            // The channel closes below anyway, which releases the lock as well.
        }
        try {
            s.channel.close()
        } catch (e: IOException) {
            APP_LOGGER.warn("Sperrdatei konnte nicht geschlossen werden: ${e.message}")
        }
        if (!deleteSessionDir(s.dir)) {
            APP_LOGGER.info("Temp-Ordner nicht vollständig gelöscht, Rest folgt beim nächsten Start: ${s.dir}")
        }
    }

    /**
     * Deletes a session folder whose lock is released. The lock file goes last, and only when
     * everything else is gone: if a file is still held (open in Excel, say), the folder keeps
     * its lock file, so the next start sees a free lock and tries again right away.
     */
    private fun deleteSessionDir(dir: Path): Boolean {
        var complete = true
        for (child in dir.toFile().listFiles() ?: emptyArray()) {
            if (child.name != LOCK_FILE && !deleteTree(child.toPath())) complete = false
        }
        return complete && deleteTree(dir)
    }

    /**
     * Deletes what earlier Quba sessions left behind after a crash, a forced shutdown or a
     * power loss: session folders whose lock is free, and temp files of Quba versions before
     * session folders (only when older than a day, as such a Quba may still be running).
     * Runs at startup in the background.
     */
    fun deleteLeftovers() {
        val entries = root.toFile().listFiles() ?: return
        val now = System.currentTimeMillis()
        var sessions = 0
        var legacy = 0
        for (entry in entries) {
            val name = entry.name
            try {
                when {
                    name.startsWith(SESSION_PREFIX) && entry.isDirectory -> {
                        val dir = entry.toPath()
                        if (dir != currentDir() && isAbandoned(dir, now) && deleteSessionDir(dir)) sessions++
                    }

                    LEGACY_PREFIXES.any { name.startsWith(it) } &&
                        now - entry.lastModified() > LEGACY_MAX_AGE_MS -> {
                        if (deleteTree(entry.toPath())) legacy++
                    }
                }
            } catch (e: Exception) {
                APP_LOGGER.debug("Temp-Rest $entry nicht gelöscht: ${e.message}")
            }
        }
        if (sessions > 0 || legacy > 0) {
            APP_LOGGER.info("Temp-Reste gelöscht: $sessions Sitzungsordner, $legacy alte Dateien/Ordner.")
        }
    }

    /** Whether no running Quba holds the session folder [dir]. */
    private fun isAbandoned(dir: Path, now: Long): Boolean {
        val lockFile = dir.resolve(LOCK_FILE)
        if (!Files.exists(lockFile)) {
            // Either a session that is creating its lock file right now, or one that died in
            // exactly that moment. Only the latter gets old.
            return now - dir.toFile().lastModified() > NO_LOCK_GRACE_MS
        }
        val channel = try {
            FileChannel.open(lockFile, StandardOpenOption.WRITE)
        } catch (e: IOException) {
            return false
        }
        return channel.use {
            try {
                val lock = it.tryLock() ?: return@use false
                lock.release()
                true
            } catch (e: OverlappingFileLockException) {
                // Held by this very process.
                false
            } catch (e: IOException) {
                false
            }
        }
    }

    companion object {
        const val SESSION_PREFIX = "quba-session-"
        const val LOCK_FILE = "session.lock"

        /** Temp file names of Quba versions that wrote straight into the temp folder. */
        val LEGACY_PREFIXES = listOf("quba_att_", "quba_html_", "quba_visual_export_")

        const val LEGACY_MAX_AGE_MS = 24L * 60 * 60 * 1000
        const val NO_LOCK_GRACE_MS = 10L * 60 * 1000
    }
}

/** Temp files of this Quba process, in the system's temp folder. */
val SESSION_TEMP = SessionTempFiles(Path(System.getProperty("java.io.tmpdir")))

/**
 * Deletes [path] and, for a folder, everything in it. Links and junctions are deleted
 * themselves, never followed, so cleaning up can't reach files outside [path].
 * Returns whether everything is gone.
 */
internal fun deleteTree(path: Path): Boolean {
    val attrs = try {
        Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
    } catch (e: IOException) {
        return !Files.exists(path, LinkOption.NOFOLLOW_LINKS)
    }
    var complete = true
    // On Windows a junction reports as directory and "other"; it must not be entered.
    if (attrs.isDirectory && !attrs.isSymbolicLink && !attrs.isOther) {
        val children = path.toFile().listFiles() ?: emptyArray()
        for (child in children) {
            if (!deleteTree(child.toPath())) complete = false
        }
    }
    return try {
        Files.deleteIfExists(path)
        complete
    } catch (e: IOException) {
        false
    }
}

/**
 * Writes [bytes] to [target] so that [target] is either missing or complete: first into a
 * `.part` file next to it, then renamed in one step. A crash or power loss in between leaves
 * only the `.part` file, which is never used.
 */
internal fun writeFileCompletely(target: File, bytes: ByteArray) {
    val part = File(target.parentFile, target.name + ".part")
    part.writeBytes(bytes)
    Files.move(part.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
}
