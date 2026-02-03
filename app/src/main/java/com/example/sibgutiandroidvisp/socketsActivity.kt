package com.example.sibgutiandroidvisp

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.sibgutiandroidvisp.R
import org.zeromq.SocketType
import org.zeromq.ZContext
import org.zeromq.ZMQ
import kotlin.concurrent.thread

class socketsActivity : AppCompatActivity() {

    private var log_tag : String = "MY_ZMQ_TAG"

    private lateinit var tvSockets: TextView
    private lateinit var btnStartZMQ: Button
    private lateinit var btnConnectToPC: Button
    private var textString : String = ""
    private lateinit var handler: Handler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_sockets)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        tvSockets = findViewById(R.id.tvSockets)
        btnStartZMQ = findViewById(R.id.btnStartZMQ)
        btnConnectToPC = findViewById(R.id.btnConnectToPC)
        handler = Handler(Looper.getMainLooper())

        btnStartZMQ.setOnClickListener {
            btnStartZMQ.isEnabled = false
            btnConnectToPC.isEnabled = false
            logToUI("Запускаю android zmq сервер и клиент...")
            startZMQCommunication()
        }

        btnConnectToPC.setOnClickListener {
            btnStartZMQ.isEnabled = false
            btnConnectToPC.isEnabled = false
            logToUI("Запускаю андроид клиент на подключение к пк...")
            thread { startPCClient() }
        }
    }

    private fun logToUI(message: String) {
        Log.d(log_tag, message)
        handler.post {
            tvSockets.append("\n${message}")
        }
    }

    private fun startZMQCommunication() {
        thread { startServer() }

        Thread.sleep(500)

        thread { startClient() }
    }

    fun startServer() {
        ZContext().use { context ->
            try {
                val socket = context.createSocket(SocketType.REP)
                socket.bind("tcp://127.0.0.1:2222")
                logToUI("[сервер] подключен к tcp://127.0.0.1:2222. Ждем клиент...")
                var counter: Int = 0

                while(!Thread.currentThread().isInterrupted){

                    val requestBytes = socket.recv(0) ?: break
                    val request = String(requestBytes, ZMQ.CHARSET)
                    counter++
                    logToUI("[сервер] получен запрос [$counter]: $request")

                    handler.postDelayed({
                        tvSockets.text = tvSockets.text.toString() + "\nполученное от клиента сообщение = $counter"
                    }, 0)

                    Thread.sleep(1000)

                    val response = "сообщение от zmq сервера!"
                    socket.send(response.toByteArray(ZMQ.CHARSET), 0)
                    logToUI("[сервер] Выслан ответ: $response")
                }
                socket.close()
            } catch (e: Exception) {
                logToUI("[сервер] ошибка: ${e.message}")
            }
        }
    }

    fun startClient() {
        ZContext().use { context ->
            try {
                val socket = context.createSocket(SocketType.REQ)
                socket.connect("tcp://127.0.0.1:2222")
                logToUI("[клиент] Подключено tcp://127.0.0.1:2222. Высылаем реквесты...")

                val request = "Hello from Android client!"
                for(i in 1..3){
                    socket.send(request.toByteArray(ZMQ.CHARSET), 0)
                    logToUI("[клиент] Отправлено $i: $request")

                    val reply = socket.recv(0) ?: break
                    logToUI("[клиент] Получено $i: " + String(reply, ZMQ.CHARSET))
                    Thread.sleep(500)
                }
                socket.close()
            } catch (e: Exception) {
                logToUI("[клиент] ERROR: ${e.message}")
            }
        }

        logToUI("[клиент] Внутренняя связь пройдена, включаем кнопки.")
        handler.post {
            btnStartZMQ.isEnabled = true
            btnConnectToPC.isEnabled = true
        }
    }


    fun startPCClient() {
        val PC_SERVER_ADDRESS = "tcp://10.18.33.226:25565"
        val MESSAGE_TO_SERVER = "Hello from Andorid!"

        ZContext().use { context ->
            try {
                val socket = context.createSocket(SocketType.REQ)
                socket.setReceiveTimeOut(5000)
                socket.setSendTimeOut(5000)

                socket.connect(PC_SERVER_ADDRESS)
                logToUI("[пк клиент] подключено к $PC_SERVER_ADDRESS. отправляю сообщение...")

                for(i in 1..5){
                    socket.send(MESSAGE_TO_SERVER.toByteArray(ZMQ.CHARSET), 0)
                    logToUI("[пк клиент] отправлено $i: $MESSAGE_TO_SERVER")

                    val reply = socket.recv(0)

                    if (reply != null) {
                        val replyString = String(reply, ZMQ.CHARSET)
                        logToUI("[пк клиент] получен ответ $i: $replyString")
                    } else {
                        logToUI("[пк клиент] ошибка: нет ответа от сервера (Timeout/Connection).")
                        break
                    }

                    Thread.sleep(1000)
                }
                socket.close()
            } catch (e: Exception) {
                logToUI("[пк клиент] ошибка: ${e.message}. неправильный айпи или фаервол мешает :(!")
            }
        }

        logToUI("[клиент] Общение окончено. Включаю кнопки")
        handler.post {
            btnStartZMQ.isEnabled = true
            btnConnectToPC.isEnabled = true
        }
    }
}