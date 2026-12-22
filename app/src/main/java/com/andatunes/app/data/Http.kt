package com.andatunes.app.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object Http {
    private const val AGENT = "Andatunes/1.0 (https://github.com/newton224/andatunes)"

    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    fun open(url: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.setRequestProperty("User-Agent", AGENT)
        val code = c.responseCode
        if (code !in 200..299) {
            c.disconnect()
            throw IOException("Server returned $code")
        }
        return c
    }

    fun text(url: String): String = open(url).inputStream.bufferedReader().use { it.readText() }
}
