package com.goog.libcache.model

class HttpResponse(val code: Int, val headers: Map<String, String>, val body: HttpResponseBody?) {

    val isSuccessful: Boolean
        get() = code in 200..299

    val isRedirect: Boolean
        get() = when (code) {
            HTTP_PERM_REDIRECT, HTTP_TEMP_REDIRECT,
            HTTP_MULT_CHOICE,
            HTTP_MOVED_PERM,
            HTTP_MOVED_TEMP,
            HTTP_SEE_OTHER -> true
            else -> false
        }


    val isSupportRangeRequest: Boolean
        get() {
            val s = headers["Accept-Ranges"] ?: headers["accept-ranges"]
            return !(s.isNullOrBlank() || "none".equals(s, ignoreCase = true))
        }


    companion object {
        const val HTTP_TEMP_REDIRECT = 307
        const val HTTP_PERM_REDIRECT = 308
        const val HTTP_MULT_CHOICE = 300
        const val HTTP_MOVED_PERM = 301
        const val HTTP_MOVED_TEMP = 302
        const val HTTP_SEE_OTHER = 303

    }
}
