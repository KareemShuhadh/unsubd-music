package com.unsubd.music

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        /*
         * Must happen before ANY HttpURLConnection is created in this process:
         * Android's connection pool keeps sockets to the home server alive, and
         * after the server restarts those dead sockets read as
         * "unexpected end of stream" until the process dies. Our server speaks
         * one-connection-per-request anyway, so pooling buys nothing.
         */
        System.setProperty("http.keepAlive", "false")
    }
}
