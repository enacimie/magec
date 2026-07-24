package com.simploid.runtime.error

class ErrorMapper {
    fun map(throwable: Throwable): String = when (throwable) {
        is java.net.ConnectException,
        is java.net.UnknownHostException -> "No connection"
        is java.io.IOException -> "Connection error"
        else -> "An unexpected error occurred"
    }
}