package com.tok.app

object RustBridge {
    init { System.loadLibrary("tokcore") }
    /** 0: внутри Tok, 1: сторонний HTTPS-сайт, 2: запрещено */
    external fun classify(url: String): Int
    external fun startUrl(saved: String): String
    external fun diagnostics(): String
}
