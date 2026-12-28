package com.tok.app

object RustBridge {
    init { System.loadLibrary("tokcore") }
    /** 0: TikTok, 1: другой HTTPS-сайт, 2: запрещено */
    external fun classify(url: String): Int
}
