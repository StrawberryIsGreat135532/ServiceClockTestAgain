package com.serviceclock.app

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

object DaemonMain {
    @JvmStatic
    fun main(args: Array<String>) {
        val token = args.firstOrNull() ?: DaemonClient.SECRET_TOKEN
        val server = ServerSocket(DaemonClient.PORT, 50, InetAddress.getByName("127.0.0.1"))
        server.reuseAddress = true

        while (true) {
            try {
                val client = server.accept()
                Thread { handleClient(client, token) }.start()
            } catch (_: Exception) {
            }
        }
    }

    private fun handleClient(socket: Socket, expectedToken: String) {
        socket.use { s ->
            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
            val out = PrintWriter(s.getOutputStream(), true)
            val raw = reader.readLine()?.trim() ?: return
            val parts = raw.split(" ", limit = 2)
            if (parts.size < 2 || parts[0] != expectedToken) {
                out.println("ERR: unauthorized")
                out.println("__END__")
                return
            }

            val cmdParts = parts[1].trim().split(" ")
            val action = cmdParts[0]
            val arg1 = cmdParts.getOrNull(1)

            val result = when (action) {
                "PING" -> "OK PONG"
                "MAX_USERS" -> runSh("pm get-max-users")
                "LIST_USERS" -> runSh("pm list users")
                "CREATE_USER" -> {
                    val safeName = (arg1 ?: "Amarok").replace(Regex("[^a-zA-Z0-9_-]"), "")
                    runSh("pm create-user \"$safeName\"")
                }
                "INSTALL_SELF" -> {
                    val uid = arg1?.toIntOrNull()
                    if (uid != null && uid > 0) {
                        runSh("pm install-existing --user $uid com.serviceclock.app")
                    } else "ERR: invalid user"
                }
                "HIDE_SWITCHER" -> {
                    val v = if (arg1 == "0") "0" else "1"
                    runSh("settings put global user_switcher_enabled $v")
                }
                "SWITCH" -> {
                    val uid = arg1?.toIntOrNull()
                    if (uid != null && uid >= 0) runSh("am switch-user $uid")
                    else "ERR: invalid user"
                }
                "LOCK_EXIT" -> {
                    val uid = arg1?.toIntOrNull()
                    if (uid != null && uid > 0) {
                        val r = runSh("am switch-user 0")
                        Thread.sleep(1000)
                        runSh("am stop-user -f $uid")
                        r
                    } else "ERR: invalid user"
                }
                else -> "ERR: unknown command"
            }

            out.println(result.ifEmpty { "OK" })
            out.println("__END__")
        }
    }

    private fun runSh(cmd: String): String {
        val proc = Runtime.getRuntime().exec(arrayOf("sh", "-c", cmd))
        val stdout = proc.inputStream.bufferedReader().readText().trim()
        val stderr = proc.errorStream.bufferedReader().readText().trim()
        proc.waitFor()
        return listOf(stdout, stderr).filter { it.isNotEmpty() }.joinToString("\n")
    }
}
