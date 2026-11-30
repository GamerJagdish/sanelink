package com.sanelink.app.shizuku

import android.content.ClipData
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import java.lang.reflect.Method

/**
 * The system clipboard, used directly through its binder from the shell user (Shizuku's or
 * adb's uid 2000). Shell holds READ_CLIPBOARD_IN_BACKGROUND, so it can read, write and listen
 * to the clipboard from the background, where an app needs focus to read it at all.
 *
 * Only runs in a shell process (the Shizuku user service): no Android Context, hidden APIs by
 * reflection, method shapes matched by parameter types so it works across Android versions
 * (getPrimaryClip took (pkg, userId) on 10, (pkg, tag, userId) on 11-13, and gained a deviceId
 * on 14).
 */
object ShellClipboard {

    const val SHELL_PACKAGE = "com.android.shell"
    private const val LISTENER_DESCRIPTOR = "android.content.IOnPrimaryClipChangedListener"

    private val clipboard: Any by lazy {
        val serviceManager = Class.forName("android.os.ServiceManager")
        val binder = serviceManager.getMethod("getService", String::class.java).invoke(null, "clipboard") as IBinder
        val stub = Class.forName("android.content.IClipboard\$Stub")
        stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)!!
    }

    private fun method(name: String): Method =
        clipboard.javaClass.methods.first { it.name == name }

    /**
     * Arguments for [m] after its leading [lead] values: the calling package for the first
     * String, null for a later String (attribution tag), user 0 and the default device for ints.
     */
    private fun args(m: Method, vararg lead: Any?): Array<Any?> {
        val types = m.parameterTypes
        val out = arrayOfNulls<Any?>(types.size)
        var stringsSeen = 0
        types.forEachIndexed { i, t ->
            out[i] = when {
                i < lead.size -> lead[i]
                t == String::class.java -> if (stringsSeen++ == 0) SHELL_PACKAGE else null
                t == Int::class.javaPrimitiveType -> 0
                else -> null
            }
        }
        return out
    }

    /**
     * The current clip, or null. Reading it makes Android show "Shell pasted from your
     * clipboard" once for a clip another app put there; [readLabel] doesn't.
     */
    fun readClip(): ClipData? = try {
        val m = method("getPrimaryClip")
        m.invoke(clipboard, *args(m)) as ClipData?
    } catch (_: Throwable) {
        null
    }

    /** The current clip's label, without reading its content (no access notice). */
    fun readLabel(): CharSequence? = try {
        val m = method("getPrimaryClipDescription")
        (m.invoke(clipboard, *args(m)) as android.content.ClipDescription?)?.label
    } catch (_: Throwable) {
        null
    }

    /** The clipboard's text, or null when it holds no text (or reading failed). */
    fun readText(): String? =
        readClip()?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.let { it.text?.toString() ?: it.uri?.toString() }

    /** Puts [text] on the clipboard as plain text, labelled [label]. */
    fun writeText(label: String, text: String): Boolean = try {
        val m = method("setPrimaryClip")
        m.invoke(clipboard, *args(m, ClipData.newPlainText(label, text)))
        true
    } catch (_: Throwable) {
        false
    }

    /**
     * Calls [onChange] on every clipboard change (on a binder thread). Returns a handle to stop
     * listening, or null when the system refused the listener.
     */
    fun listen(onChange: () -> Unit): (() -> Unit)? {
        val listener = object : Binder() {
            init {
                attachInterface(null, LISTENER_DESCRIPTOR)
            }

            override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
                if (code == INTERFACE_TRANSACTION) {
                    reply?.writeString(LISTENER_DESCRIPTOR)
                    return true
                }
                if (code == FIRST_CALL_TRANSACTION) {
                    // dispatchPrimaryClipChanged(): one-way, no reply
                    runCatching { onChange() }
                    return true
                }
                return super.onTransact(code, data, reply, flags)
            }
        }
        val listenerClass = Class.forName("android.content.IOnPrimaryClipChangedListener")
        val asInterface = Class.forName("android.content.IOnPrimaryClipChangedListener\$Stub")
            .getMethod("asInterface", IBinder::class.java)
        val proxy = asInterface.invoke(null, listener)
        return try {
            val add = method("addPrimaryClipChangedListener")
            add.invoke(clipboard, *args(add, proxy))
            val remove = method("removePrimaryClipChangedListener")
            val stop: () -> Unit = { runCatching { remove.invoke(clipboard, *args(remove, proxy)) } }
            check(listenerClass.isInstance(proxy))
            stop
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * Probe for trying [ShellClipboard] from adb, as the same shell user Shizuku runs as:
 * `adb shell CLASSPATH=<apk> app_process /system/bin com.sanelink.app.shizuku.ShellClipboardProbe`
 */
object ShellClipboardProbe {
    @JvmStatic
    fun main(args: Array<String>) {
        println("read: " + ShellClipboard.readText())
        if (args.firstOrNull() == "write") println("write: " + ShellClipboard.writeText("probe", args.getOrElse(1) { "probe" }))
        if (args.firstOrNull() == "clean") {
            // The real clean mode, with the bundled ClearURLs rules read from this APK
            val apk = System.getProperty("java.class.path")!!.split(":").first()
            val rulesJson = java.util.zip.ZipFile(apk).use { zip ->
                zip.getInputStream(zip.getEntry("assets/rules.json")).bufferedReader().readText()
            }
            val data = shellJson.decodeFromString<com.sanelink.app.core.model.ClearUrlsData>(rulesJson)
            val cleaner = ShellCleaner()
            cleaner.setRules(shellJson.encodeToString(ShellRules.serializer(), ShellRules(data)))
            cleaner.callback = object : IShellCleanCallback.Stub() {
                override fun onCleaned(eventJson: String) = println("cleaned -> $eventJson")
            }
            println("cleaning: " + cleaner.start() + " with ${data.providers.size} providers")
            Thread.sleep((args.getOrNull(1)?.toLongOrNull() ?: 30) * 1000)
            cleaner.stop()
        }
        if (args.firstOrNull() == "listen") {
            val stop = ShellClipboard.listen { println("changed -> " + ShellClipboard.readText()) }
            println("listening: " + (stop != null))
            Thread.sleep((args.getOrNull(1)?.toLongOrNull() ?: 20) * 1000)
            stop?.invoke()
        }
    }
}
