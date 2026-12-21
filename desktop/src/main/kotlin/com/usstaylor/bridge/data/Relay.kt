package com.usstaylor.bridge.data

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class HttpStatus(val code: Int) : IOException("HTTP $code")

/**
 * The bridge relay: a small JSON service that sits next to the crew mailbox.
 * See RELAY.md in the source for the protocol (GET/POST /api/messages, GET /api/crew, /api/status, /api/mission).
 */
class Relay(base: String, private val key: String) {
    private val root = base.trim().trimEnd('/')
    val encrypted = root.startsWith("https://", ignoreCase = true)

    private fun open(path: String, method: String): HttpURLConnection {
        val c = URL(root + path).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 20_000
        c.requestMethod = method
        c.setRequestProperty("Accept", "application/json")
        c.setRequestProperty("User-Agent", "USS-Taylor-Bridge")
        if (key.isNotBlank()) c.setRequestProperty("Authorization", "Bearer ${key.trim()}")
        return c
    }

    private fun read(c: HttpURLConnection): JSONObject {
        try {
            val code = c.responseCode
            if (code !in 200..299) throw HttpStatus(code)
            val txt = c.inputStream.bufferedReader().use { it.readText() }
            return if (txt.isBlank()) JSONObject() else JSONObject(txt)
        } finally {
            c.disconnect()
        }
    }

    fun get(path: String): JSONObject = read(open(path, "GET"))

    fun post(path: String, body: JSONObject): JSONObject {
        val c = open(path, "POST")
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        return read(c)
    }

    /** Optional endpoints: 404 means the relay doesn't serve that feed, which the app shows as NO DATA. */
    fun getOptional(path: String): JSONObject? = try {
        get(path)
    } catch (e: HttpStatus) {
        if (e.code == 404) null else throw e
    }
}
