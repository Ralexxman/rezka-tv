package dev.alaev.rezkatv.rezka

import java.io.Closeable

interface ChatSocket : Closeable {

    fun send(text: String)

    suspend fun receive(): String?
}
