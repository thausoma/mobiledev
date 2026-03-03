package com.example.sibgutiandroidvisp

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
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
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import org.zeromq.SocketType
import org.zeromq.ZContext
import org.zeromq.ZMQ
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread
import androidx.core.graphics.toColorInt

class socketsActivity : AppCompatActivity() {

    private val logTag = "MY_ZMQ_TAG"
    private lateinit var tvSockets: TextView
    private lateinit var btnStreamRecord: Button
    private lateinit var etIP: EditText
    private lateinit var etPort: EditText
    private lateinit var handler: Handler
    private lateinit var locationManager: LocationManager
    private lateinit var notificationManager: NotificationManager

    private var isStreaming = false
    private var okCounter = 0

    private val CHANNEL_ID = "telemetry_channel"
    private val NOTIF_ID_STATUS = 101

    private var currentBestLocation: Location? = null

    private val myLocationListener = LocationListener { location ->
        currentBestLocation = location
        Log.d(logTag, "Fix: Lat=${location.latitude}, Alt=${location.altitude}")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_sockets)

        notificationManager = getSystemService(NotificationManager::class.java)
        locationManager = getSystemService(LocationManager::class.java)
        handler = Handler(Looper.getMainLooper())

        createNotificationChannel()

        tvSockets = findViewById(R.id.tvSockets)
        btnStreamRecord = findViewById(R.id.btnStreamRecord)
        etIP = findViewById(R.id.etIP)
        etPort = findViewById(R.id.etPort)

        ActivityCompat.requestPermissions(this, arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.FOREGROUND_SERVICE
        ), 1)

        btnStreamRecord.setOnClickListener {
            if (!isStreaming) startStreaming() else stopStreaming()
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "SubSUTIS Telemetry", NotificationManager.IMPORTANCE_HIGH)
        notificationManager.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission", "SetTextI18n")
    private fun startStreaming() {
        val ip = etIP.text.toString().trim()
        val port = etPort.text.toString().trim()
        if (ip.isEmpty() || port.isEmpty()) return

        okCounter = 0
        isStreaming = true
        btnStreamRecord.text = "■ STOP RECORD"
        btnStreamRecord.setBackgroundColor(Color.DKGRAY)

        locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 0f, myLocationListener)

        val address = "tcp://$ip:$port"
        logToUI("Старт: $address")

        updateNotification("Запуск трансляции...")

        thread { runStreamLoop(address) }
    }

    private fun stopStreaming() {
        isStreaming = false
        locationManager.removeUpdates(myLocationListener)
        notificationManager.cancelAll()
        btnStreamRecord.text = "■ НАЧАТЬ ТРАНСЛЯЦИЮ"
        btnStreamRecord.setBackgroundColor("#D32F2F".toColorInt())
        logToUI("Остановлено.")
    }

    private fun runStreamLoop(address: String) {
        ZContext().use { context ->
            try {
                val socket = context.createSocket(SocketType.REQ)
                socket.receiveTimeOut = 3000
                socket.connect(address)

                while (isStreaming && !Thread.currentThread().isInterrupted) {
                    val packet = buildFullPacket()
                    socket.send(packet.toString().toByteArray(ZMQ.CHARSET), 0)

                    val reply = socket.recv(0)
                    val replyStr = reply?.let { String(it, ZMQ.CHARSET) }

                    if (replyStr == "OK") {
                        okCounter++
                        updateNotification("Передача: OK ($okCounter)")
                    } else {
                        updateNotification("СВЯЗЬ ПОТЕРЯНА!")
                    }

                    val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                    logToUI("[$time] Пакет #$okCounter")

                    Thread.sleep(5000L)
                }
            } catch (e: Exception) {
                logToUI("Ошибка: ${e.message}")
                handler.post { stopStreaming() }
            }
        }
    }

    private fun updateNotification(text: String) {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("SubSUTIS-telemetry")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            notificationManager.notify(NOTIF_ID_STATUS, builder.build())
        }
    }

    @SuppressLint("MissingPermission")
    private fun buildFullPacket(): JSONObject {
        val loc = currentBestLocation
        val root = JSONObject()

        root.put("Latitude", loc?.latitude ?: 0.0)
        root.put("Longitude", loc?.longitude ?: 0.0)
        root.put("Altitude", loc?.altitude ?: 0.0)
        root.put("Accuracy", loc?.accuracy ?: 0.0)
        root.put("Current Time", System.currentTimeMillis())

        val cellsArray = JSONArray()
        val tm = getSystemService(TelephonyManager::class.java)

        tm.allCellInfo?.forEach { info ->
            val cell = JSONObject()
            when (info) {
                is CellInfoLte -> {
                    cell.put("Type", "LTE")
                    val id = info.cellIdentity
                    val sig = info.cellSignalStrength

                    cell.put("Band", id.bands.joinToString())
                    cell.put("CellIdentity", id.ci)
                    cell.put("EARFCN", id.earfcn)
                    cell.put("MCC", id.mccString)
                    cell.put("MNC", id.mncString)
                    cell.put("PCI", id.pci)
                    cell.put("TAC", id.tac)

                    cell.put("ASU Level", sig.asuLevel)
                    cell.put("CQI", sig.cqi)
                    cell.put("RSRP", sig.rsrp)
                    cell.put("RSRQ", sig.rsrq)
                    cell.put("RSSI", sig.rssi)
                    cell.put("RSSNR", sig.rssnr)
                    cell.put("Timing Advance", sig.timingAdvance)
                }
                is CellInfoNr -> {
                    cell.put("Type", "NR")
                    val id = info.cellIdentity as CellIdentityNr
                    val sig = info.cellSignalStrength as CellSignalStrengthNr

                    cell.put("Band", id.bands.joinToString())
                    cell.put("NCI", id.nci)
                    cell.put("PCI", id.pci)
                    cell.put("Nrargcn", id.nrarfcn)
                    cell.put("TAC", id.tac)
                    cell.put("MCC", id.mccString)
                    cell.put("MNC", id.mncString)

                    cell.put("SS-RSRP", sig.ssRsrp)
                    cell.put("SS-RSRQ", sig.ssRsrq)
                    cell.put("SS-SINR", sig.ssSinr)
                }
                is CellInfoGsm -> {
                    cell.put("Type", "GSM")
                    val id = info.cellIdentity
                    val sig = info.cellSignalStrength

                    cell.put("CellIdentity", id.cid)
                    cell.put("BSIC", id.bsic)
                    cell.put("ARFCN", id.arfcn)
                    cell.put("LAC", id.lac)
                    cell.put("MCC", id.mccString)
                    cell.put("MNC", id.mncString)

                    cell.put("Dbm", sig.dbm)
                    cell.put("RSSI", sig.rssi)
                    cell.put("Timing Advance", sig.timingAdvance)
                }
            }
            if (cell.length() > 0) cellsArray.put(cell)
        }
        root.put("Cells", cellsArray)

        if (cellsArray.length() > 0) {
            val first = cellsArray.getJSONObject(0)
            root.put("Net Type", first.optString("Type"))
            val rsrp = when (first.optString("Type")) {
                "LTE" -> first.optInt("RSRP")
                "NR" -> first.optInt("SS-RSRP")
                else -> first.optInt("Dbm")
            }
            root.put("Primary_RSRP", rsrp)
        }

        return root
    }

    private fun logToUI(m: String) = handler.post { tvSockets.append("\n$m") }
}