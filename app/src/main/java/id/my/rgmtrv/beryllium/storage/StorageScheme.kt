package id.my.rgmtrv.beryllium.storage

/** One form field; [key] is the OpenDAL config key it fills. */
data class SchemeField(
    val key: String,
    val label: String,
    val secret: Boolean = false,
    val required: Boolean = true,
    val default: String = ""
)

/** The storage backends the profile form offers. [id] is the OpenDAL scheme name (FOLDER is ours, not OpenDAL's). */
enum class StorageScheme(val id: String, val label: String, val fields: List<SchemeField>) {
    B2(
        "b2", "B2", listOf(
            SchemeField("bucket", "Bucket name"),
            SchemeField("bucket_id", "Bucket ID"),
            SchemeField("application_key_id", "Key ID"),
            SchemeField("application_key", "Application key", secret = true),
        )
    ),
    S3(
        "s3", "S3", listOf(
            SchemeField("endpoint", "Endpoint", required = false),
            SchemeField("region", "Region", default = "us-east-1"),
            SchemeField("bucket", "Bucket"),
            SchemeField("access_key_id", "Access key ID"),
            SchemeField("secret_access_key", "Secret access key", secret = true),
        )
    ),
    WEBDAV(
        "webdav", "WebDAV", listOf(
            SchemeField("endpoint", "URL"),
            SchemeField("username", "Username", required = false),
            SchemeField("password", "Password", secret = true, required = false),
        )
    ),
    /** A folder on the device, read through Android's document picker; [fields] holds the tree URI. */
    FOLDER("folder", "Folder", listOf(SchemeField("tree", "Folder")));

    /** Every scheme's fields plus the folder to read books from (a picked folder is its own root). */
    val allFields: List<SchemeField> get() = if (this == FOLDER) fields else fields + ROOT

    /** Names of required fields left blank; empty means the form is complete. */
    fun missing(cfg: Map<String, String>): List<String> =
        allFields.filter { it.required && cfg[it.key].isNullOrBlank() }.map { it.label }

    /** Drops blank optional values so OpenDAL uses its own defaults. */
    fun toConfig(cfg: Map<String, String>): Map<String, String> =
        allFields.mapNotNull { f -> cfg[f.key]?.trim()?.takeIf { it.isNotEmpty() }?.let { f.key to it } }.toMap()

    companion object {
        val ROOT = SchemeField("root", "Folder", default = "/")
        fun of(id: String): StorageScheme = entries.first { it.id == id }
    }
}
