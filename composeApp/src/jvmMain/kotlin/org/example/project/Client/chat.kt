package org.example.project.Client

import Connection.Message
import Connection.User
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import java.net.Socket
import kotlinx.coroutines.*
import org.example.project.Connection.IOHandler

@Composable
@Preview
fun chat() {
    val scope = rememberCoroutineScope()

    var userName by remember { mutableStateOf("") }
    var serverIp by remember { mutableStateOf("127.0.0.1") }
    var serverPort by remember { mutableStateOf("1337") }

    var socket by remember { mutableStateOf<Socket?>(null) }
    var handler by remember { mutableStateOf<IOHandler?>(null) }

    var isLoggedIn by remember { mutableStateOf(false) }
    var isConnecting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val scrollState = rememberScrollState()
    var message by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf<Message>() }

    Column(modifier = Modifier.fillMaxSize()) {

        if (!isLoggedIn) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (errorMessage.isNotBlank()) {
                    Text(text = errorMessage, color = Color.Red)
                }

                TextField(
                    value = userName,
                    onValueChange = { userName = it },
                    label = { Text("Введите имя") }
                )

                TextField(
                    value = serverIp,
                    onValueChange = { serverIp = it },
                    label = { Text("IP Сервера") }
                )

                TextField(
                    value = serverPort,
                    onValueChange = { serverPort = it },
                    label = { Text("Порт Сервера") }
                )

                Button(
                    enabled = !isConnecting && userName.isNotBlank() && serverIp.isNotBlank() && serverPort.isNotBlank(),
                    onClick = {
                        isConnecting = true
                        errorMessage = ""
                        scope.launch(Dispatchers.IO) {
                            try {
                                val s = Socket(serverIp, serverPort.toIntOrNull() ?: 1337)
                                val h = IOHandler(s)
                                h.writeUserName(userName.trim())
                                
                                withContext(Dispatchers.Main) {
                                    socket = s
                                    handler = h
                                    isLoggedIn = true
                                    isConnecting = false
                                }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    errorMessage = "Не удалось подключиться: ${e.message}"
                                    isConnecting = false
                                }
                            }
                        }
                    }
                ) {
                    Text(if (isConnecting) "Подключение..." else "Войти в чат")
                }
            }
        } else {
            val activeHandler = handler
            if (activeHandler != null) {
                Row(modifier = Modifier.weight(10f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(5f)
                            .verticalScroll(scrollState)
                    ) {
                        SelectionContainer {
                            Column {
                                Text("Вы вошли как: $userName (для отправки личного сообщения введите: текст //Имя)")
                                for (m in messages) {
                                    Row {
                                        if (m.dest != null) {
                                            Text(
                                                text = "[Лично] ${m.orig.username} -> ${m.dest?.username}: ${m.message}",
                                                color = Color.Red
                                            )
                                        } else {
                                            Text(text = "${m.orig.username}: ${m.message}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Column(modifier = Modifier.weight(5f)) {
                        TextField(
                            value = message,
                            onValueChange = { message = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxSize(),
                            label = { Text("Введите сообщение... (добавьте //Имя для приватного)") }
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        TextButton(
                            modifier = Modifier.fillMaxSize(),
                            onClick = {
                                if (message.isNotBlank()) {
                                    val msg = parseOutgoingMessage(message, userName)
                                    activeHandler.write(msg)
                                    message = ""
                                }
                            }
                        ) {
                            Text("Отправить")
                        }
                    }
                }

                LaunchedEffect(activeHandler) {
                    withContext(Dispatchers.IO) {
                        while (isActive) {
                            try {
                                val incoming = activeHandler.read()
                                if (incoming != null) {
                                    withContext(Dispatchers.Main) {
                                        messages.add(parseIncomingMessage(incoming))
                                    }
                                }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    errorMessage = "Соединение разорвано: ${e.message}"
                                    isLoggedIn = false
                                    socket = null
                                    handler = null
                                }
                                break
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseOutgoingMessage(input: String, userName: String): Message {
    val delimiter = "//"
    val delimiterIndex = input.lastIndexOf(delimiter)
    if (delimiterIndex >= 0) {
        val text = input.substring(0, delimiterIndex).trim()
        val recipient = input.substring(delimiterIndex + delimiter.length).trim()
        if (text.isNotBlank() && recipient.isNotBlank()) {
            return Message(text, User(userName), User(recipient))
        }
    }
    return Message(input, User(userName))
}

private fun parseIncomingMessage(incoming: String): Message {
    val parts = incoming.split('|', limit = 3)
    return if (parts.size == 3) {
        Message(parts[2], User(parts[0]), User(parts[1]))
    } else {
        Message(incoming.substringAfter('|'), User(incoming.substringBefore('|')))
    }
}
