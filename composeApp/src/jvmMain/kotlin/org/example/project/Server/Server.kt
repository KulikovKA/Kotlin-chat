package org.example.project.Server

import Connection.Message
import Connection.User
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.example.project.Connection.IOHandler
import java.net.ServerSocket
import java.net.Socket

class Server {
    private val users = mutableListOf<User>()
    val server = ServerSocket(1337)

    constructor() {
        println("server created")
    }

    suspend fun start() = coroutineScope {
        while (true) {
            val socket = server.accept()
            println("Client connected: ${socket.inetAddress}")
            launch {
                try {
                    client(socket)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private fun client(socket: Socket) {
        val handler = IOHandler(socket)

        val username = handler.read()?.trim() ?: return
        synchronized(users) {
            // Удаляем старые сессии с таким же именем, если они зависли
            users.removeAll { it.username.trim().equals(username, ignoreCase = true) }
            users.add(User(username, socket))
        }
        println("User registered: $username")

        try {
            while (true) {
                val line = handler.read() ?: break
                val parts = line.split('|', limit = 3)
                if (parts.size == 3) {
                    sendPrivate(parts[2], username, parts[1])
                } else {
                    val text = line.substringAfter('|', line)
                    sendToAllUsers(text, username)
                }
            }
        } catch (e: Exception) {
            // Клиент отключился
        } finally {
            synchronized(users) {
                users.removeAll { it.username.trim().equals(username, ignoreCase = true) }
            }
            println("User disconnected: $username")
            try {
                socket.close()
            } catch (e: Exception) {}
        }
    }

    fun sendToAllUsers(message: String, username: String) {
        val deadUsers = mutableListOf<User>()
        val activeUsers = synchronized(users) { users.toList() }

        for (user in activeUsers) {
            try {
                val socket = user.getSocket(user.username)
                if (socket == null || socket.isClosed) {
                    deadUsers.add(user)
                    continue
                }
                val handler = IOHandler(socket)
                handler.write(Message(message, User(username)))
                println("message: ${message}, to user: ${user.username}")
            } catch (e: Exception) {
                println("Failed to send message to ${user.username}")
                deadUsers.add(user)
            }
        }

        if (deadUsers.isNotEmpty()) {
            synchronized(users) {
                users.removeAll(deadUsers)
            }
        }
    }

    fun sendPrivate(message: String, sender: String, recipient: String) {
        val msg = Message(message, User(sender), User(recipient))
        val deadUsers = mutableListOf<User>()
        val activeUsers = synchronized(users) { users.toList() }

        for (user in activeUsers) {
            val uName = user.username.trim()
            if (uName.equals(recipient.trim(), ignoreCase = true) || 
                uName.equals(sender.trim(), ignoreCase = true)) {
                try {
                    val socket = user.getSocket(user.username)
                    if (socket == null || socket.isClosed) {
                        deadUsers.add(user)
                        continue
                    }
                    val handler = IOHandler(socket)
                    handler.write(msg)
                    println("private: ${message}, from: $sender, to: $recipient, delivered: ${user.username}")
                } catch (e: Exception) {
                    println("Failed to send private message to ${user.username}")
                    deadUsers.add(user)
                }
            }
        }

        if (deadUsers.isNotEmpty()) {
            synchronized(users) {
                users.removeAll(deadUsers)
            }
        }
    }
}