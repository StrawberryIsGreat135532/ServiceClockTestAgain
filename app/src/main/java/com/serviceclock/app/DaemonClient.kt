package com.serviceclock.app

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.Socket

object DaemonClient {
    const val PORT = 45789
    // Change this to your own secret phrase before building!
    const val SECRET_TOKEN = "change_this_secret_9821"

    fun send(command: String): String {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress("127.0.0.1", PORT), 1500)
                socket.soTimeout = 5000
                val out = PrintWriter(socket.getOutputStream(), true)
                val input = BufferedReader(InputStreamReader(socket.getInputStream()))
                out.println("$SECRET_TOKEN $command")
                val lines = mutableListOf<String>()
                var line: String?
                while (input.readLine().also { line = it } != null) {
                    if (line == "__END__") break
                    lines.add(line!!)
                }
                lines.joinToString("\n")
            }
        } catch (e: Exception) {
            "ERR: ${e.message}"
        }
    }
}
