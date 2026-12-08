package id.my.rgmtrv.beryllium.storage

import id.my.rgmtrv.beryllium.core.BerylliumCore
import id.my.rgmtrv.beryllium.data.BookDao
import id.my.rgmtrv.beryllium.data.StorageProfileDao
import id.my.rgmtrv.beryllium.data.StorageProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Saves profiles (config encrypted) and opens a BerylliumCore for one. */
class StorageProfileRepository(private val dao: StorageProfileDao, private val bookDao: BookDao) {

    val profiles = dao.getAll()

    suspend fun save(name: String, scheme: StorageScheme, cfg: Map<String, String>): Long =
        dao.insert(
            StorageProfileEntity(
                name = name,
                scheme = scheme.id,
                configCipher = withContext(Dispatchers.IO) { ConfigCipher.encrypt(scheme.toConfig(cfg)) },
                createdAt = System.currentTimeMillis()
            )
        )

    /** Removes the profile and its books from the library (cached downloads stay until cleared). */
    suspend fun delete(id: Long) {
        dao.delete(id)
        bookDao.deleteProfileBooks(id)
    }

    suspend fun ids(): List<Long> = dao.ids()

    /** Opens a core for the profile and closes it when [block] returns. */
    suspend fun <T> withCore(id: Long, block: suspend (BerylliumCore) -> T): T {
        val (scheme, cfg) = config(id)
        return BerylliumCore(scheme, cfg).use { block(it) }
    }

    /** Connects with an unsaved config; the failure carries OpenDAL's message. */
    suspend fun test(scheme: StorageScheme, cfg: Map<String, String>): Result<Unit> = runCatching {
        BerylliumCore(scheme.id, scheme.toConfig(cfg)).use { it.check() }
    }

    private suspend fun config(id: Long): Pair<String, Map<String, String>> {
        val profile = dao.get(id) ?: error("Storage profile $id not found")
        return profile.scheme to withContext(Dispatchers.IO) { ConfigCipher.decrypt(profile.configCipher) }
    }
}
