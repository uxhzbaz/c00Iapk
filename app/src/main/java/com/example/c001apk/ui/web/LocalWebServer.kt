package com.example.c001apk.ui.web

import com.example.c001apk.logic.network.ApiService
import com.example.c001apk.logic.network.ApiServiceCreator
import com.example.c001apk.logic.network.ServiceType
import com.example.c001apk.ui.discover.awaitCall
import com.example.c001apk.util.PrefManager
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import kotlin.concurrent.thread

object LocalWebServer {

    @Volatile
    var running = false
        private set

    @Volatile
    var lanEnabled = false
        private set

    var port = 8765
        private set

    var token = ""
        private set

    private var serverSocket: ServerSocket? = null
    private val api by lazy { ApiServiceCreator.create<ApiService>(ServiceType.API_SERVICE) }

    fun start(lan: Boolean, requestedPort: Int = 8765): Boolean {
        if (running) return true
        port = requestedPort
        lanEnabled = lan
        token = buildString {
            val random = SecureRandom()
            repeat(24) { append("ABCDEFGHJKLMNPQRSTUVWXYZ23456789"[random.nextInt(32)]) }
        }
        return runCatching {
            val address = if (lan) InetAddress.getByName("0.0.0.0")
            else InetAddress.getByName("127.0.0.1")
            serverSocket = ServerSocket(port, 50, address)
            running = true
            thread(isDaemon = true, name = "c001apk-web") {
                while (running) {
                    val socket = runCatching { serverSocket?.accept() }.getOrNull() ?: break
                    thread(isDaemon = true) { handle(socket) }
                }
            }
            true
        }.getOrDefault(false)
    }

    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        token = ""
    }

    private fun handle(socket: Socket) {
        socket.use { client ->
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val requestLine = reader.readLine().orEmpty()
            val parts = requestLine.split(" ")
            val target = parts.getOrNull(1).orEmpty()
            val path = target.substringBefore("?")
            val query = parseQuery(target.substringAfter("?", ""))
            val provided = query["token"].orEmpty()
            val authorized = token.isNotEmpty() && provided == token
            val response = when {
                !authorized -> 401 to html("需要访问令牌", "请在地址后加上 ?token=令牌")
                path == "/" -> 200 to indexHtml()
                path == "/api/status" -> 200 to JSONObject()
                    .put("running", true)
                    .put("lan", lanEnabled)
                    .put("login", PrefManager.isLogin)
                    .put("username", PrefManager.username)
                    .toString()
                path == "/api/feed" -> 200 to feedJson(query)
                else -> 404 to html("未找到", path)
            }
            val body = response.second.toByteArray(Charsets.UTF_8)
            val type = if (path.startsWith("/api/")) "application/json; charset=utf-8"
            else "text/html; charset=utf-8"
            val header = buildString {
                append("HTTP/1.1 ${response.first} OK\r\n")
                append("Content-Type: $type\r\n")
                append("Content-Length: ${body.size}\r\n")
                append("Cache-Control: no-store\r\n")
                append("X-Content-Type-Options: nosniff\r\n")
                append("Connection: close\r\n\r\n")
            }
            client.getOutputStream().apply {
                write(header.toByteArray(Charsets.UTF_8))
                write(body)
                flush()
            }
        }
    }

    private fun feedJson(query: Map<String, String>): String {
        val url = query["url"].orEmpty().ifEmpty { "#/feed/digestList" }
        val page = query["page"]?.toIntOrNull() ?: 1
        return runCatching {
            runBlocking {
                api.getDataListRaw(url, "Web", "", null, page).awaitCall().string()
            }
        }.getOrElse {
            JSONObject().put("error", it.message ?: "读取失败").toString()
        }
    }

    private fun parseQuery(text: String): Map<String, String> {
        if (text.isEmpty()) return emptyMap()
        return text.split("&").mapNotNull {
            val parts = it.split("=", limit = 2)
            if (parts.size == 2) {
                URLDecoder.decode(parts[0], "UTF-8") to URLDecoder.decode(parts[1], "UTF-8")
            } else null
        }.toMap()
    }

    private fun indexHtml(): String {
        return """
            <!doctype html><html lang="zh-CN"><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <title>c001apk Web</title>
            <style>
            body{font-family:system-ui,sans-serif;margin:0;background:#f4f6f8;color:#17202a}
            main{max-width:860px;margin:auto;padding:28px 18px}
            .card{background:white;border-radius:28px;padding:22px;margin:14px 0}
            button{border:0;border-radius:999px;padding:12px 20px;background:#0b6e4f;color:white}
            pre{white-space:pre-wrap;word-break:break-word}
            </style></head><body><main>
            <h1>c001apk Web</h1>
            <div class="card"><p>只读访问，不暴露账号 Cookie，不接受写入操作。</p>
            <button onclick="loadFeed()">读取头条精选</button></div>
            <div class="card"><pre id="out">等待读取</pre></div>
            </main><script>
            const token=new URLSearchParams(location.search).get('token')||'';
            async function loadFeed(){
              const out=document.getElementById('out');out.textContent='读取中';
              const r=await fetch('/api/feed?token='+encodeURIComponent(token));
              out.textContent=JSON.stringify(await r.json(),null,2);
            }
            </script></body></html>
        """.trimIndent()
    }

    private fun html(title: String, text: String): String {
        return "<!doctype html><html lang=\"zh-CN\"><meta charset=\"utf-8\">" +
            "<title>$title</title><main style=\"font-family:system-ui;padding:28px\">" +
            "<h1>$title</h1><p>$text</p></main></html>"
    }
}
