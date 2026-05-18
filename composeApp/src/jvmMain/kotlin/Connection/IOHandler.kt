package org.example.project.Connection

import Connection.Message
import java.io.BufferedReader
import java.io.BufferedWriter
import java.net.Socket

class IOHandler(socket: Socket) {
    private val reader: BufferedReader = socket.getInputStream().bufferedReader()
    private val writer: BufferedWriter = socket.getOutputStream().bufferedWriter()

    fun writeUserName(userName: String) {
        writer.write(userName)
        writer.newLine()
        writer.flush()
    }

    fun write(message: Message) {
            val line = if (message.dest != null) {
                "${message.orig.username}|${message.dest!!.username}|${message.message}"
            } else {
                "${message.orig.username}|${message.message}"
            }
            writer.write(line)
            writer.newLine()
            writer.flush()
    }

    fun read(): String? {
            val line = reader.readLine()
            return line
    }
}
