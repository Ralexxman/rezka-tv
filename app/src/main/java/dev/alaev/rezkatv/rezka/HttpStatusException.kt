package dev.alaev.rezkatv.rezka

import java.io.IOException

class HttpStatusException(status: Int, path: String, val body: String) : IOException("HTTP $status for $path")
