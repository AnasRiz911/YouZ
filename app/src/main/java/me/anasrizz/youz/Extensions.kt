package me.anasrizz.youz

import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File
import java.util.zip.ZipInputStream
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.*

private const val CONTROLS = "controls@youz.anasrizz.me"

class ExtensionsActivity : ComponentActivity() {
    private lateinit var box: LinearLayout
    private val controller by lazy { MainActivity.runtime(this).webExtensionController }
    private val prefs by lazy { getSharedPreferences("youz", MODE_PRIVATE) }

    private val xpiPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val file = File(filesDir, "install.xpi")
            contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
            install(Uri.fromFile(file).toString())
        }.onFailure { fail(it) }
    }
    private val zipPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching { loadDev(uri) }.onFailure { fail(it) }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48) }
        setContentView(Ui.withDock(this, "YouZ", ScrollView(this).apply { addView(box) }))
        controller.promptDelegate = object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(extension: WebExtension, permissions: Array<String>,
                origins: Array<String>
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                val result = GeckoResult<WebExtension.PermissionPromptResponse>()
                fun answer(ok: Boolean) { result.complete(WebExtension.PermissionPromptResponse(ok, false)) }
                Sheet(this@ExtensionsActivity, "Install ${extension.metaData.name}?",
                    "Permissions:\n" + (permissions + origins).joinToString("\n").ifEmpty { "None" }, false)
                    .button("Install") { answer(true) }.button("Cancel") { answer(false) }.show()
                return result
            }
        }
        refresh()
    }

    override fun onDestroy() {
        controller.promptDelegate = null
        super.onDestroy()
    }

    private fun title(text: String) = box.addView(TextView(this).apply {
        this.text = text; textSize = 14f; setTextColor(Ui.ACCENT); setPadding(24, 48, 0, 16)
    })
    private fun button(text: String, run: () -> Unit) = box.addView(Ui.row(this, text, run))
    private fun fail(error: Throwable?) {
        Sheet(this, "Could not complete", reason(error)).button("OK").show()
    }
    private fun <T> GeckoResult<T>.done() = accept({ refresh() }, { fail(it) })
    private fun install(url: String) = controller.install(url).done()

    private fun refresh() {
        controller.list().accept({ installed ->
            if (isDestroyed) return@accept
            box.removeAllViews()
            title("Installed")
            val blocker = MainActivity.blocker
            MainActivity.blockerError?.let { error -> button("uBlock Origin failed to start") { fail(Exception(error)) } }
            (listOfNotNull(blocker) + installed.orEmpty().filter { it.id != CONTROLS && it.id != blocker?.id }).forEach { ext ->
                val state = if (ext.metaData.enabled) "On" else "Off"
                button("${ext.metaData.name} ${ext.metaData.version} · $state") { manage(ext) }
            }
            title("Developer extensions")
            val dev = dev()
            for (i in 0 until dev.length()) dev.getJSONObject(i).let { item ->
                val state = if (item.getBoolean("enabled")) "On" else "Off"
                button("${item.getString("name")} · $state") { manageDev(i) }
            }
            val names = (installed.orEmpty().map { it.metaData.name.orEmpty() }).joinToString("|")
            val quick = listOf("Dark Reader" to "darkreader", "SponsorBlock" to "sponsorblock", "uBlacklist" to "ublacklist")
                .filterNot { names.contains(it.first, ignoreCase = true) }
            if (quick.isNotEmpty()) title("Quick install")
            quick.forEach { (name, slug) -> button(name) { installFromStore(slug) } }
            title("Add")
            button("Install YouTube Downloader (avi12)") { fromRelease() }
            button("Search Mozilla add-ons") { search() }
            button("Install from addons.mozilla.org") { fromStore() }
            button("Install signed XPI or ZIP file") { xpiPicker.launch(arrayOf("*/*")) }
            button("Load developer ZIP") { zipPicker.launch(arrayOf("*/*")) }
            Ui.group(box)
        }, { fail(it) })
    }

    private fun manage(ext: WebExtension) {
        val on = ext.metaData.enabled
        val sheet = Sheet(this, ext.metaData.name ?: ext.id, ext.metaData.description ?: "")
        sheet.button(if (on) "Turn off" else "Turn on") {
            val source = WebExtensionController.EnableSource.USER
            (if (on) controller.disable(ext, source) else controller.enable(ext, source)).accept({ changed ->
                if (changed != null && ext.id == MainActivity.blocker?.id) MainActivity.blocker = changed
                MainActivity.dirty = true
                refresh()
            }, { fail(it) })
        }
        ext.metaData.optionsPageUrl?.takeIf { on }?.let { url ->
            sheet.button("Configure") { startActivity(android.content.Intent(this, PageActivity::class.java).putExtra("url", url)) }
        }
        if (!ext.isBuiltIn) sheet.button("Delete") { controller.uninstall(ext).done() }
        sheet.button("Close").show()
    }

    // YouTube Downloader by avi12 (Apache-2.0, https://github.com/avi12/youtube-downloader).
    // Not bundled: its newest signed Firefox build is looked up from the project's releases and installed from there.
    private fun fromRelease() {
        Sheet(this, "YouTube Downloader by avi12",
            "Downloading videos may break YouTube's Terms of Service. Only save what you have the right to keep. " +
                "This is a third-party extension, and Android's Firefox engine may refuse it (install error -11).")
            .button("Install") {
                Thread {
                    runCatching {
                        val api = java.net.URL("https://api.github.com/repos/avi12/youtube-downloader/releases/latest")
                        val conn = (api.openConnection() as java.net.HttpURLConnection).apply {
                            setRequestProperty("Accept", "application/vnd.github+json"); connectTimeout = 15000; readTimeout = 15000
                        }
                        val assets = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).getJSONArray("assets")
                        val url = (0 until assets.length()).map { assets.getJSONObject(it) }
                            .firstOrNull { it.getString("name").endsWith(".xpi") }
                            ?.getString("browser_download_url") ?: error("No Firefox (.xpi) file in the latest release")
                        runOnUiThread { install(url) }
                    }.onFailure { runOnUiThread { fail(it) } }
                }.start()
            }.button("Cancel").show()
    }

    /** Picks the newest version that is built for Android and runs on this engine. */
    private fun installFromStore(slug: String) {
        val wait = Sheet(this, "Finding an Android version").also { it.progress(); it.show() }
        val engine = org.mozilla.geckoview.BuildConfig.MOZILLA_VERSION.substringBefore('.').toInt()
        Thread {
            val result = runCatching {
                val api = "https://addons.mozilla.org/api/v5/addons/addon/${Uri.encode(slug)}/versions/?page_size=50"
                val connection = java.net.URL(api).openConnection() as java.net.HttpURLConnection
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                require(connection.responseCode != 404) { "No add-on called \"$slug\" was found." }
                val versions = JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).getJSONArray("results")
                val match = (0 until versions.length()).map { versions.getJSONObject(it) }.firstOrNull {
                    val min = it.getJSONObject("compatibility").optJSONObject("android")?.optString("min")
                    min != null && min.substringBefore('.').toInt() <= engine
                }
                requireNotNull(match) { "This add-on has no Android version that works with YouZ." }
                    .getJSONObject("file").getString("url")
            }
            runOnUiThread {
                wait.dismiss()
                if (isDestroyed) return@runOnUiThread
                result.onSuccess { install(it) }.onFailure { fail(it) }
            }
        }.start()
    }

    private fun reason(error: Throwable?): String {
        val code = (error as? WebExtension.InstallException)?.code
        return when (code) {
            null -> error?.message ?: error.toString()
            -1 -> "The download failed. Check your connection."
            -3 -> "The file is damaged or is not an extension."
            -5 -> "The extension is not signed by Mozilla. Use Load developer ZIP instead."
            -10 -> "Mozilla has blocked this extension."
            -11 -> "This extension does not work on Android, or needs a newer engine than YouZ has."
            else -> "Installation failed (code $code)."
        }
    }

    private fun search() {
        val sheet = Sheet(this, "Search add-ons", "Shows extensions made for Android.")
        val field = sheet.input("Name or purpose")
        sheet.button("Search") {
            val query = field.text.toString().trim()
            if (query.isNotEmpty()) results(query)
        }.button("Cancel").show()
    }

    private fun results(query: String) {
        val wait = Sheet(this, "Searching").also { it.progress(); it.show() }
        Thread {
            val result = runCatching {
                val api = "https://addons.mozilla.org/api/v5/addons/search/?app=android&type=extension&page_size=8&q=${Uri.encode(query)}"
                val connection = java.net.URL(api).openConnection()
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                val found = JSONObject(connection.getInputStream().bufferedReader().use { it.readText() }).getJSONArray("results")
                (0 until found.length()).map { i ->
                    val item = found.getJSONObject(i)
                    // Names are given per language.
                    val names = item.getJSONObject("name")
                    val name = names.optString("en-US").ifEmpty {
                        names.keys().asSequence().map { names.optString(it) }.firstOrNull { it.isNotEmpty() && it != "null" } ?: item.getString("slug")
                    }
                    name to item.getString("slug")
                }
            }
            runOnUiThread {
                wait.dismiss()
                if (isDestroyed) return@runOnUiThread
                result.onSuccess { list ->
                    val sheet = Sheet(this, "Results", if (list.isEmpty()) "Nothing found for \"$query\"." else "Tap one to install it.")
                    list.forEach { (name, slug) -> sheet.button(name) { installFromStore(slug) } }
                    sheet.button("Close").show()
                }.onFailure { fail(it) }
            }
        }.start()
    }

    private fun fromStore() {
        val sheet = Sheet(this, "Add from Mozilla", "Paste the add-on page link or its short name.")
        val field = sheet.input("ublock-origin")
        sheet.button("Install") {
            val text = field.text.toString().trim().trimEnd('/')
            val slug = text.substringAfter("/addon/", text).substringBefore('/')
            if (slug.isNotEmpty()) installFromStore(slug)
        }.button("Cancel").show()
    }

    // Developer extensions: unsigned ZIPs cannot be installed by Gecko, so their
    // content scripts and styles are run on YouTube by the YouZ extension.
    private fun dev() = JSONArray(prefs.getString("dev", "[]"))
    private fun save(dev: JSONArray) { prefs.edit().putString("dev", dev.toString()).apply(); MainActivity.dirty = true; refresh() }

    private fun loadDev(uri: Uri) {
        val files = mutableMapOf<String, String>()
        var total = 0
        ZipInputStream(contentResolver.openInputStream(uri)!!).use { zip ->
            generateSequence { zip.nextEntry }.filter { !it.isDirectory }.forEach { entry ->
                if (entry.name.substringAfterLast('.') in listOf("json", "js", "css")) {
                    val text = zip.readBytes().decodeToString()
                    total += text.length
                    require(total < 2_000_000) { "Scripts are larger than 2 MB" }
                    files[entry.name] = text
                }
            }
        }
        val path = requireNotNull(files.keys.filter { it.endsWith("manifest.json") }.minByOrNull { it.length }) { "No manifest.json" }
        val root = path.removeSuffix("manifest.json")
        val manifest = JSONObject(files.getValue(path))
        val scripts = requireNotNull(manifest.optJSONArray("content_scripts")) { "No content_scripts in manifest" }
        fun collect(key: String) = (0 until scripts.length()).flatMap { i ->
            val list = scripts.getJSONObject(i).optJSONArray(key) ?: JSONArray()
            (0 until list.length()).map { files[root + list.getString(it).removePrefix("/")] ?: "" }
        }.joinToString("\n;\n")
        save(dev().put(JSONObject().put("name", manifest.optString("name", "Developer extension"))
            .put("enabled", true).put("js", collect("js")).put("css", collect("css").replace("\n;\n", "\n"))))
    }

    private fun manageDev(index: Int) {
        val all = dev()
        val item = all.getJSONObject(index)
        val on = item.getBoolean("enabled")
        Sheet(this, item.getString("name"), "Runs on YouTube. Reload the page after changes.")
            .button(if (on) "Turn off" else "Turn on") { save(all.apply { item.put("enabled", !on) }) }
            .button("Edit code") {
                val editor = Sheet(this, "Edit", "JavaScript, then CSS")
                val js = editor.input("JavaScript", item.getString("js"), true)
                val css = editor.input("CSS", item.getString("css"), true)
                editor.button("Save") { item.put("js", js.text.toString()).put("css", css.text.toString()); save(all) }
                    .button("Cancel").show()
            }
            .button("Delete") {
                Sheet(this, "Delete this extension?", "Its code, including your edits, is removed from YouZ.")
                    .button("Delete") { all.remove(index); save(all) }.button("Cancel").show()
            }
            .button("Close").show()
    }
}

/** An extension's own settings page. */
class PageActivity : ComponentActivity() {
    private val session = GeckoSession()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val view = GeckoView(this)
        session.open(MainActivity.runtime(this))
        view.setSession(session)
        session.loadUri(intent.getStringExtra("url")!!)
        setContentView(Ui.withDock(this, "YouZ", view))
    }

    override fun onDestroy() { session.close(); super.onDestroy() }
}
