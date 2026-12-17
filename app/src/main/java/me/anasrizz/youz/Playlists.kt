package me.anasrizz.youz

import android.content.Context
import org.json.JSONArray

/** Playlists of offline files, kept on this phone. A playlist is a name and a list of file addresses. */
object Playlists {
    private fun prefs(c: Context) = c.getSharedPreferences("playlists", Context.MODE_PRIVATE)

    fun all(c: Context): Map<String, List<String>> {
        val out = mutableListOf<Pair<String, List<String>>>()
        for ((key, value) in prefs(c).all) {
            val raw = value as? String ?: continue
            val list = runCatching { val arr = JSONArray(raw); List(arr.length()) { arr.getString(it) } }.getOrDefault(emptyList())
            out.add(key to list)
        }
        val sorted = out.sortedBy { entry -> entry.first.lowercase() }
        return LinkedHashMap<String, List<String>>().also { map -> sorted.forEach { map[it.first] = it.second } }
    }

    private fun put(c: Context, name: String, uris: List<String>) = prefs(c).edit().putString(name, JSONArray(uris).toString()).apply()

    /** Creates a playlist and returns the name actually used (a number is added if the name is taken). */
    fun create(c: Context, wanted: String, uris: List<String> = emptyList()): String {
        val base = wanted.trim().ifEmpty { "New playlist" }
        val existing = prefs(c).all.keys
        var name = base; var n = 2
        while (name in existing) name = "$base ($n)".also { n++ }
        put(c, name, uris.distinct())
        return name
    }

    fun rename(c: Context, old: String, wanted: String): Boolean {
        val name = wanted.trim()
        val list = all(c)[old] ?: return false
        if (name.isEmpty() || (name != old && name in prefs(c).all.keys)) return false
        prefs(c).edit().remove(old).putString(name, JSONArray(list).toString()).apply()
        return true
    }

    fun delete(c: Context, name: String) = prefs(c).edit().remove(name).apply()
    fun add(c: Context, name: String, uris: List<String>) { put(c, name, ((all(c)[name] ?: emptyList()) + uris).distinct()) }
    fun remove(c: Context, name: String, uris: Collection<String>) { put(c, name, (all(c)[name] ?: emptyList()) - uris.toSet()) }

    /** Drops files that no longer exist from every playlist (after a delete). */
    fun forget(c: Context, uris: Collection<String>) = all(c).forEach { (n, l) -> if (l.any { it in uris }) put(c, n, l - uris.toSet()) }

    fun replace(c: Context, old: String, new: String) = all(c).forEach { (n, l) -> if (old in l) put(c, n, l.map { if (it == old) new else it }) }
}
