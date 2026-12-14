package io.github.uraniummc

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipFile

/** Reads the picture a mod ships inside its own jar (Fabric, Quilt, Forge, NeoForge). */
object ModIcons {
    private val cache = LruCache<String, Bitmap>(200)

    @JvmStatic
    fun load(context: Context, file: File): Drawable? {
        val key = file.absolutePath + ":" + file.lastModified()
        val bitmap = cache.get(key) ?: runCatching { read(file) }.getOrNull()?.also { cache.put(key, it) }
        return bitmap?.let { BitmapDrawable(context.resources, it) }
    }

    private fun read(file: File): Bitmap? = ZipFile(file).use { zip ->
        fun text(name: String) = zip.getEntry(name)?.let { zip.getInputStream(it).bufferedReader().readText() }

        fun iconOf(value: Any?): String? = when (value) {
            is String -> value
            // {"16": "a.png", "128": "b.png"}: take the largest.
            is JSONObject -> value.keys().asSequence().maxByOrNull { it.toIntOrNull() ?: 0 }?.let { value.optString(it) }
            else -> null
        }

        val path = text("fabric.mod.json")?.let { iconOf(JSONObject(it).opt("icon")) }
            ?: text("quilt.mod.json")?.let {
                iconOf(JSONObject(it).optJSONObject("quilt_loader")?.optJSONObject("metadata")?.opt("icon"))
            }
            ?: listOf("META-INF/neoforge.mods.toml", "META-INF/mods.toml").firstNotNullOfOrNull { name ->
                text(name)?.let { Regex("""logoFile\s*=\s*["']([^"']+)["']""").find(it)?.groupValues?.get(1) }
            }
            ?: text("mcmod.info")?.let { Regex(""""logoFile"\s*:\s*"([^"]+)"""").find(it)?.groupValues?.get(1) }
            ?: return null

        val entry = zip.getEntry(path.removePrefix("/")) ?: return null
        if (entry.size > 4_000_000) return null
        val bytes = zip.getInputStream(entry).readBytes()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 192) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
