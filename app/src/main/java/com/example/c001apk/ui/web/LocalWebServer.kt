package com.example.c001apk.ui.web

import com.example.c001apk.util.AddCookiesInterceptor
import com.example.c001apk.util.PrefManager
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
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
    private val client = OkHttpClient.Builder()
        .addInterceptor(AddCookiesInterceptor)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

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
        socket.use { clientSocket ->
            val reader = BufferedReader(InputStreamReader(clientSocket.getInputStream()))
            val requestLine = reader.readLine().orEmpty()
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0).orEmpty()
            val target = parts.getOrNull(1).orEmpty()
            val path = target.substringBefore("?")
            val query = parseQuery(target.substringAfter("?", ""))
            var contentLength = 0
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("Content-Length:", true)) {
                    contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                }
            }
            val bodyText = if (contentLength > 0) {
                val buffer = CharArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val count = reader.read(buffer, read, contentLength - read)
                    if (count < 0) break
                    read += count
                }
                String(buffer, 0, read)
            } else ""
            val authorized = token.isNotEmpty() && query["token"] == token
            val response = when {
                !authorized -> 401 to html("需要访问令牌", "请在地址后加上 ?token=令牌")
                path == "/" -> 200 to indexHtml()
                path == "/api/status" -> 200 to JSONObject()
                    .put("running", true)
                    .put("lan", lanEnabled)
                    .put("login", PrefManager.isLogin)
                    .put("username", decode(PrefManager.username))
                    .put("uid", PrefManager.uid)
                    .toString()
                path == "/api/proxy" -> 200 to proxy(method, query, bodyText)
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
            clientSocket.getOutputStream().apply {
                write(header.toByteArray(Charsets.UTF_8))
                write(body)
                flush()
            }
        }
    }

    private fun proxy(method: String, query: Map<String, String>, bodyText: String): String {
        val apiPath = query["path"].orEmpty()
        if (!apiPath.startsWith("/v6/")) {
            return JSONObject().put("error", "只允许 /v6/ 接口").toString()
        }
        val params = query - "token" - "path"
        val url = buildString {
            append("https://api.coolapk.com").append(apiPath)
            if (method != "POST" && params.isNotEmpty()) {
                append("?")
                append(params.entries.joinToString("&") {
                    java.net.URLEncoder.encode(it.key, "UTF-8") + "=" +
                        java.net.URLEncoder.encode(it.value, "UTF-8")
                })
            }
        }
        val builder = Request.Builder().url(url)
        if (method == "POST") {
            val form = FormBody.Builder()
            parseQuery(bodyText).forEach { (key, value) -> form.add(key, value) }
            params.forEach { (key, value) -> form.add(key, value) }
            builder.post(form.build())
        }
        return runCatching {
            client.newCall(builder.build()).execute().use { response ->
                response.body?.string().orEmpty()
            }
        }.getOrElse {
            JSONObject().put("error", it.message ?: "请求失败").toString()
        }
    }

    private fun parseQuery(text: String): Map<String, String> {
        if (text.isEmpty()) return emptyMap()
        return text.split("&").mapNotNull {
            val parts = it.split("=", limit = 2)
            if (parts.size == 2) decode(parts[0]) to decode(parts[1]) else null
        }.toMap()
    }

    private fun decode(value: String): String {
        return runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
    }

    private fun indexHtml(): String {
        return """
            <!doctype html><html lang="zh-CN"><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <title>c001apk Web</title>
            <style>
            :root{color-scheme:light dark}
            body{font-family:system-ui,sans-serif;margin:0;background:#f4f6f8;color:#17202a}
            header{position:sticky;top:0;background:inherit;padding:14px 18px;z-index:2}
            nav{display:flex;gap:8px;flex-wrap:wrap}
            button{border:0;border-radius:999px;padding:10px 18px;background:#dce8e2;cursor:pointer}
            button.on{background:#0b6e4f;color:#fff}
            main{max-width:860px;margin:auto;padding:8px 18px 90px}
            .card{background:#fff;border-radius:28px;padding:18px;margin:12px 0}
            .sub{opacity:.65;font-size:13px}
            img{max-width:100%;border-radius:20px}
            input,textarea{width:100%;box-sizing:border-box;border-radius:20px;padding:12px;border:1px solid #ccc}
            @media(prefers-color-scheme:dark){body{background:#101418;color:#e8ecef}.card{background:#1b2128}}
            </style></head><body>
            <header><h2>c001apk Web</h2><nav id="tabs"></nav>
            <p><input id="kw" placeholder="搜索动态、应用、用户"></p></header>
            <main><div id="out"></div></main>
            <script>
            const token=new URLSearchParams(location.search).get('token')||'';
            const out=document.getElementById('out');
            async function api(path,params={},method='GET',form=null){
              const q=new URLSearchParams({token,path,...params});
              const ctrl=new AbortController();
              const timer=setTimeout(()=>ctrl.abort(),20000);
              try{
                const r=await fetch('/api/proxy?'+q,{method,signal:ctrl.signal,body:form?new URLSearchParams(form):null});
                const text=await r.text();
                try{return JSON.parse(text)}catch(e){return {error:'接口返回异常: '+text.slice(0,200)}}
              }catch(e){
                return {error:'请求失败: '+e.message};
              }finally{clearTimeout(timer)}
            }
            function showError(d){
              if(d&&d.error){out.innerHTML='<div class="card">加载失败<br><span class="sub">'+esc(d.error)+'</span></div>';return true}
              if(d&&d.message&&!d.data){out.innerHTML='<div class="card">'+esc(d.message)+'</div>';return true}
              return false;
            }
            function esc(s){return String(s??'').replace(/[&<>"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]))}
            function rows(data){
              const list=Array.isArray(data)?data:(data.data||[]);
              const flat=[];
              for(const it of list){ if(it.entities&&it.entityType==='card') flat.push(...it.entities); else flat.push(it); }
              return flat;
            }
            function render(list){
              out.innerHTML=list.map(it=>{
                const u=it.userInfo||{};
                const title=it.title||it.message_title||'';
                const msg=it.message||it.description||it.subTitle||'';
                const pic=(it.pic||it.logo||'').split(',')[0];
                return '<div class="card">'+
                (u.username?'<b>'+esc(u.username)+'</b> <span class="sub">Lv.'+esc(u.level??'')+'</span>':'')+
                (title?'<h3>'+esc(title)+'</h3>':'')+'<p>'+esc(msg)+'</p>'+
                (pic?'<img loading="lazy" src="'+esc(pic)+'">':'')+
                (it.id?'<p><button onclick="likeFeed(\''+it.id+'\')">点赞</button> '+
                '<button onclick="replies(\''+it.id+'\')">评论</button></p>':'')+'</div>';
              }).join('')||'<div class="card">暂无数据</div>';
            }
            async function loadPage(url,title){
              out.innerHTML='<div class="card">加载中</div>';
              const d=await api('/v6/page/dataList',{url,title,page:1});
              if(!showError(d))render(rows(d));
            }
            async function likeFeed(id){await api('/v6/feed/like',{id},'POST');alert('已点赞')}
            async function replies(id){
              const d=await api('/v6/feed/replyList',{id,page:1,listType:'lastupdate_desc'});
              render(rows(d));
            }
            async function search(){
              const kw=document.getElementById('kw').value.trim(); if(!kw)return;
              render(rows(await api('/v6/search',{type:'feed',searchType:'all',sort:'default',keyword:kw,page:1})));
            }
            document.getElementById('kw').addEventListener('keydown',e=>{if(e.key==='Enter')search()});
            const pages=[
              ['头条',()=>loadPage('#/feed/digestList','头条')],
              ['关注',()=>loadPage('#/feed/followList','关注')],
              ['热榜',()=>loadPage('#/feed/hotList','热榜')],
              ['酷图',()=>loadPage('V11_FIND_COOLPIC','酷图')],
              ['发现',()=>loadPage('#/feed/newestList','发现')],
              ['应用',()=>loadPage('#/apk/list','应用')],
              ['游戏',()=>loadPage('#/game/list','游戏')],
              ['二手',()=>loadPage('#/erShou/list','二手')],
              ['通知',async()=>render(rows(await api('/v6/notificationV18/list',{page:1})))],
              ['收藏单',async()=>render(rows(await api('/v6/collection/list',{uid:'',showDefault:1,page:1})))],
              ['发布',()=>{
                out.innerHTML='<div class="card"><h3>发布动态</h3>'+
                '<textarea id="msg" rows="5" placeholder="说点什么"></textarea>'+
                '<p><button class="on" onclick="publish()">发布</button></p></div>';
              }]
            ];
            async function publish(){
              const message=document.getElementById('msg').value.trim(); if(!message)return;
              const d=await api('/v6/feed/createFeed',{},'POST',{type:'feed',message});
              alert(d.message||'已提交'); loadPage('#/feed/digestList','头条');
            }
            const tabs=document.getElementById('tabs');
            pages.forEach(([name,fn],i)=>{
              const b=document.createElement('button');b.textContent=name;
              b.onclick=()=>{document.querySelectorAll('#tabs button').forEach(x=>x.classList.remove('on'));b.classList.add('on');fn()};
              if(i===0)b.classList.add('on');
              tabs.appendChild(b);
            });
            pages[0][1]();
            </script></body></html>
        """.trimIndent()
    }

    private fun html(title: String, text: String): String {
        return "<!doctype html><html lang=\"zh-CN\"><meta charset=\"utf-8\">" +
            "<title>$title</title><main style=\"font-family:system-ui;padding:28px\">" +
            "<h1>$title</h1><p>$text</p></main></html>"
    }
}
