package com.dia.record.audio

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.CallAudioState
import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.DisconnectCause
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Гарнитура, подключённая для звонков (HFP): адрес и имя. */
data class BtHeadset(val address: String, val name: String)

/**
 * Все Bluetooth-гарнитуры, подключённые для звонков.
 *
 * AudioManager показывает микрофон только одной из них — той, что Android выбрал для звонков.
 * Остальные видны только через профиль HEADSET, поэтому список берём оттуда.
 */
@SuppressLint("MissingPermission")
object BtHeadsets {
    private val _devices = MutableStateFlow<List<BtHeadset>>(emptyList())
    val devices: StateFlow<List<BtHeadset>> = _devices
    private var proxy: BluetoothHeadset? = null
    private var started = false

    fun allowed(ctx: Context) = Build.VERSION.SDK_INT < 31 ||
        ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    /** Подключается к профилю один раз; повторный вызов после выдачи разрешения тоже безопасен. */
    @Synchronized
    fun start(context: Context) {
        val ctx = context.applicationContext
        if (started || !allowed(ctx)) return
        val adapter = ctx.getSystemService(BluetoothManager::class.java)?.adapter ?: return
        started = true
        adapter.getProfileProxy(ctx, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, p: BluetoothProfile) {
                proxy = p as BluetoothHeadset
                refresh(ctx)
            }
            override fun onServiceDisconnected(profile: Int) {
                proxy = null
                _devices.value = emptyList()
            }
        }, BluetoothProfile.HEADSET)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = refresh(ctx)
        }
        val filter = IntentFilter(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        else ctx.registerReceiver(receiver, filter)
    }

    private fun refresh(ctx: Context) {
        if (!allowed(ctx)) return
        _devices.value = runCatching {
            proxy?.connectedDevices.orEmpty().map { BtHeadset(it.address, it.name ?: it.address) }
        }.getOrDefault(emptyList())
    }

    fun device(ctx: Context, address: String): BluetoothDevice? =
        if (!BluetoothAdapter.checkBluetoothAddress(address)) null
        else ctx.getSystemService(BluetoothManager::class.java)?.adapter?.getRemoteDevice(address)
}

/**
 * Внутренний «звонок» на время записи с Bluetooth-микрофона.
 *
 * Только через Telecom приложение может попросить Android перевести звонковый канал на нужную
 * гарнитуру, если подключено несколько. В журнал звонков такой звонок не попадает.
 * Если гарнитура «кладёт трубку», запись останавливается.
 */
@SuppressLint("MissingPermission")
object BluetoothCall {
    private const val TAG = "BluetoothCall"
    @Volatile internal var connection: RecConnection? = null
    @Volatile internal var pendingAddress: String? = null

    private fun handle(ctx: Context) =
        PhoneAccountHandle(ComponentName(ctx, RecordConnectionService::class.java), "record")

    /**
     * Начинает звонок и переводит звук на гарнитуру [address]. Возвращает true, когда Android
     * сообщил, что канал открыт именно на ней. Ждёт до 6 секунд.
     */
    fun start(ctx: Context, address: String): Boolean {
        if (Build.VERSION.SDK_INT < 28) return false
        return runCatching {
            val tm = ctx.getSystemService(TelecomManager::class.java)
            val h = handle(ctx)
            tm.registerPhoneAccount(
                PhoneAccount.builder(h, "Record").setCapabilities(PhoneAccount.CAPABILITY_SELF_MANAGED).build()
            )
            if (!tm.isOutgoingCallPermitted(h)) { Log.w(TAG, "outgoing call not permitted"); return false }
            pendingAddress = address
            connection = null
            tm.placeCall(Uri.fromParts("record", "mic", null), Bundle().apply {
                putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, h)
            })
            val until = System.currentTimeMillis() + 6000
            var asked = false
            while (System.currentTimeMillis() < until) {
                val c = connection
                if (c != null) {
                    if (!asked) { BtHeadsets.device(ctx, address)?.let { c.requestBluetoothAudioCompat(it) }; asked = true }
                    if (c.onDevice(address)) return true
                }
                Thread.sleep(100)
            }
            Log.w(TAG, "route to $address timed out")
            connection != null
        }.getOrElse { Log.e(TAG, "start failed", it); end(); false }
    }

    /** Завершает звонок, если он был. */
    fun end() {
        pendingAddress = null
        connection?.let {
            it.setDisconnected(DisconnectCause(DisconnectCause.LOCAL))
            it.destroy()
        }
        connection = null
    }
}

internal class RecConnection : Connection() {
    @Volatile var audioState: CallAudioState? = null

    init {
        connectionProperties = PROPERTY_SELF_MANAGED
        audioModeIsVoip = true
        setAddress(Uri.fromParts("record", "mic", null), TelecomManager.PRESENTATION_ALLOWED)
        setCallerDisplayName("Record", TelecomManager.PRESENTATION_ALLOWED)
    }

    @Deprecated("Deprecated in Java")
    override fun onCallAudioStateChanged(state: CallAudioState) {
        audioState = state
    }

    @SuppressLint("MissingPermission")
    fun onDevice(address: String): Boolean {
        val s = audioState ?: return false
        if (s.route != CallAudioState.ROUTE_BLUETOOTH) return false
        return Build.VERSION.SDK_INT < 28 || s.activeBluetoothDevice?.address == address
    }

    fun requestBluetoothAudioCompat(device: BluetoothDevice) {
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= 28) requestBluetoothAudio(device)
    }

    // Гарнитура положила трубку или система завершила звонок — останавливаем запись.
    override fun onDisconnect() { Recorder.stop(); BluetoothCall.end() }
    override fun onAbort() { Recorder.stop(); BluetoothCall.end() }
}

class RecordConnectionService : ConnectionService() {
    override fun onCreateOutgoingConnection(account: PhoneAccountHandle?, request: ConnectionRequest?): Connection {
        val c = RecConnection()
        c.setActive()
        BluetoothCall.connection = c
        return c
    }

    override fun onCreateOutgoingConnectionFailed(account: PhoneAccountHandle?, request: ConnectionRequest?) {
        Log.w("BluetoothCall", "outgoing connection failed")
    }
}
