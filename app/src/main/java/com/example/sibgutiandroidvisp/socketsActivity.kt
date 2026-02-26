package com.example.sibgutiandroidvisp

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telephony.*
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.json.JSONArray
import org.json.JSONObject
import org.zeromq.SocketType
import org.zeromq.ZContext
import org.zeromq.ZMQ
import kotlin.concurrent.thread

class socketsActivity : AppCompatActivity() {

    private var log_tag : String = "MY_ZMQ_TAG"
    private lateinit var tvSockets: TextView
    private lateinit var btnStartZMQ: Button
    private lateinit var btnConnectToPC: Button
    private lateinit var etIP: EditText
    private lateinit var etPort: EditText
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
        etIP = findViewById(R.id.etIP)
        etPort = findViewById(R.id.etPort)
        handler = Handler(Looper.getMainLooper())

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED ||
            ActivityCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ), 1)
        }

        btnStartZMQ.setOnClickListener {
            btnStartZMQ.isEnabled = false
            btnConnectToPC.isEnabled = false
            logToUI("внутренний тест...")
            startZMQCommunication()
        }

        btnConnectToPC.setOnClickListener {
            val ip = etIP.text.toString().trim()
            val port = etPort.text.toString().trim()

            if (ip.isEmpty() || port.isEmpty()) {
                logToUI("Ошибка: введите IP и Порт!")
                return@setOnClickListener
            }

            val fullAddress = "tcp://$ip:$port"
            btnStartZMQ.isEnabled = false
            btnConnectToPC.isEnabled = false
            logToUI("отправление на $fullAddress...")
            thread { startPCClient(fullAddress) }
        }
    }

    private fun logToUI(message: String) {
        Log.d(log_tag, message)
        handler.post { tvSockets.append("\n$message") }
    }

    @SuppressLint("MissingPermission")
    private fun getJsonLocation(): JSONObject {
        val json = JSONObject()
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val location: Location? = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

        json.put("Latitude", location?.latitude ?: 0.0)
        json.put("Longitude", location?.longitude ?: 0.0)
        json.put("Altitude", location?.altitude ?: 0.0)
        json.put("Accuracy", location?.accuracy ?: 0.0)
        json.put("CurrentTime", System.currentTimeMillis())
        return json
    }

    @SuppressLint("MissingPermission")
    private fun getJsonTelephony(): JSONArray {
        val jsonArray = JSONArray()
        val tm = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val allInfo = tm.allCellInfo ?: return jsonArray

        for (info in allInfo) {
            val cellJson = JSONObject()

            if (info is CellInfoLte) {
                cellJson.put("Type", "LTE")
                val id = info.cellIdentity
                val sig = info.cellSignalStrength
                cellJson.put("Band", id.earfcn)
                cellJson.put("CellIdentity", id.ci)
                cellJson.put("EARFCN", id.earfcn)
                cellJson.put("MCC", id.mccString)
                cellJson.put("MNC", id.mncString)
                cellJson.put("PCI", id.pci)
                cellJson.put("TAC", id.tac)

                cellJson.put("ASU_Level", sig.asuLevel)
                cellJson.put("CQI", sig.cqi)
                cellJson.put("RSRP", sig.rsrp)
                cellJson.put("RSRQ", sig.rsrq)
                cellJson.put("RSSI", sig.rssi)
                cellJson.put("RSSNR", sig.rssnr)
                cellJson.put("Timing_Advance", sig.timingAdvance)
            }
            else if (info is CellInfoGsm) {
                cellJson.put("Type", "GSM")
                val id = info.cellIdentity
                val sig = info.cellSignalStrength
                cellJson.put("CellIdentity", id.cid)
                cellJson.put("BSIC", id.bsic)
                cellJson.put("ARFCN", id.arfcn)
                cellJson.put("LAC", id.lac)
                cellJson.put("MCC", id.mccString)
                cellJson.put("MNC", id.mncString)
                cellJson.put("PSC", id.psc)

                cellJson.put("Dbm", sig.dbm)
                cellJson.put("RSSI", sig.asuLevel)
                cellJson.put("Timing_Advance", sig.timingAdvance)
            }
            else if (Build.VERSION.SDK_INT >= 29 && info is CellInfoNr) {
                cellJson.put("Type", "NR")
                val id = info.cellIdentity as CellIdentityNr
                val sig = info.cellSignalStrength as CellSignalStrengthNr
                cellJson.put("Band", id.nrarfcn)
                cellJson.put("NCI", id.nci)
                cellJson.put("PCI", id.pci)
                cellJson.put("Nrargcn", id.nrarfcn)
                cellJson.put("TAC", id.tac)
                cellJson.put("MCC", id.mccString)
                cellJson.put("MNC", id.mncString)

                cellJson.put("SS_RSRP", sig.ssRsrp)
                cellJson.put("SS_RSRQ", sig.ssRsrq)
                cellJson.put("SS_SINR", sig.ssSinr)
            }
            jsonArray.put(cellJson)
        }
        return jsonArray
    }

    fun startPCClient(address: String) {
        ZContext().use { context ->
            try {
                val socket = context.createSocket(SocketType.REQ)
                socket.receiveTimeOut = 5000
                socket.connect(address)

                for(i in 1..5){
                    val mainPacket = JSONObject()
                    mainPacket.put("Location", getJsonLocation())
                    mainPacket.put("Cells", getJsonTelephony())
                    mainPacket.put("Iteration", i)

                    val jsonString = mainPacket.toString()
                    socket.send(jsonString.toByteArray(ZMQ.CHARSET), 0)

                    logToUI("[ПК] Отправлен пакет #$i")

                    val reply = socket.recv(0)
                    if (reply != null) {
                        logToUI("[ПК] Ответ получен")
                    } else {
                        logToUI("[ПК] Таймаут (сервер не ответил)")
                        break
                    }
                    Thread.sleep(2000)
                }
                socket.close()
            } catch (e: Exception) {
                logToUI("Ошибка клиента: ${e.message}")
            }
        }

        handler.post {
            btnStartZMQ.isEnabled = true
            btnConnectToPC.isEnabled = true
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
                while(!Thread.currentThread().isInterrupted){
                    val requestBytes = socket.recv(0) ?: break
                    socket.send("OK".toByteArray(ZMQ.CHARSET), 0)
                }
            } catch (e: Exception) { logToUI("Серверная ошибка: ${e.message}") }
        }
    }

    fun startClient() {
        ZContext().use { context ->
            try {
                val socket = context.createSocket(SocketType.REQ)
                socket.connect("tcp://127.0.0.1:2222")
                socket.send("Test".toByteArray(ZMQ.CHARSET), 0)
                socket.recv(0)
                logToUI("Внутренний тест OK")
            } catch (e: Exception) { logToUI("Клиентская ошибка: ${e.message}") }
        }
        handler.post {
            btnStartZMQ.isEnabled = true
            btnConnectToPC.isEnabled = true
        }
    }
}