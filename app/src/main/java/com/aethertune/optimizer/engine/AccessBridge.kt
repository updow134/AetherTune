package com.aethertune.optimizer.engine

import android.content.Context
import com.flyfishxu.kadb.Kadb
import com.flyfishxu.kadb.cert.KadbCert
import com.flyfishxu.kadb.cert.OkioFilePrivateKeyStore
import okio.Path.Companion.toPath
import java.io.File

/** Local wireless-debugging shell. No external manager app. */
object AccessBridge {
    @Volatile private var ready = false
    private var link: Kadb? = null
    private var linkPort = -1

    fun install(context: Context) {
        if (ready) return
        val key = File(context.filesDir, "adb_user_key.pem")
        KadbCert.configure(store = OkioFilePrivateKeyStore(privateKeyPath = key.absolutePath.toPath()))
        ready = true
    }

    private var linkHost = ""

    suspend fun pair(host: String, port: Int, code: String) {
        check(ready) { "Acesso ainda não iniciou" }
        Kadb.pair(host, port, code.trim())
    }

    @Synchronized
    fun shell(host: String, port: Int, command: String): ExecResult {
        if (!ready) return ExecResult(-1, "", "Acesso ainda não iniciou")
        if (port !in 1..65535) return ExecResult(-1, "", "Porta de conexão inválida")
        return runCatching {
            val client = client(host, port)
            val response = client.shell(command)
            ExecResult(response.exitCode, response.output.trim(), response.errorOutput.trim())
        }.getOrElse { error ->
            close()
            ExecResult(-1, "", error.message ?: error.javaClass.simpleName)
        }
    }

    @Synchronized
    fun close() {
        runCatching { link?.close() }
        link = null
        linkPort = -1
        linkHost = ""
    }

    private fun client(host: String, port: Int): Kadb {
        val current = link
        if (current != null && linkPort == port && linkHost == host) return current
        runCatching { current?.close() }
        val created = Kadb.create(host, port, 5000, 8000)
        link = created
        linkPort = port
        linkHost = host
        return created
    }
}
