package io.github.vedantjoshi23.kairos.erasure

import java.io.File

/**
 * The pending request as a small file in no-backup storage, which no erasure part deletes, so it
 * survives a crash mid-erasure. It holds the scope's name only: no user data.
 */
class FilePendingErasure(private val file: File) : PendingErasure {
    override fun read(): ErasureScope? = runCatching {
        if (file.exists()) ErasureScope.valueOf(file.readText().trim()) else null
    }.getOrNull()

    override fun write(scope: ErasureScope) {
        // Synchronous and replaced whole: the request must be on disk before any deletion starts.
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(scope.name)
        check(temp.renameTo(file)) { "erasure request not saved" }
    }

    override fun clear() {
        file.delete()
    }
}
