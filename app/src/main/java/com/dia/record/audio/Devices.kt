package com.dia.record.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.dia.record.R
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

data class MicDevice(val key: String, val name: String, val kind: MicKind, val isBluetooth: Boolean, val stereo: Boolean)

private val bluetoothTypes = buildSet {
    add(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
    if (Build.VERSION.SDK_INT >= 31) add(AudioDeviceInfo.TYPE_BLE_HEADSET)
}

fun AudioDeviceInfo.isBluetoothMic() = type in bluetoothTypes

enum class MicKind { BUILTIN, BLUETOOTH, BLE, WIRED, USB, OTHER }

private fun kindOf(d: AudioDeviceInfo): MicKind = when (d.type) {
    AudioDeviceInfo.TYPE_BUILTIN_MIC -> MicKind.BUILTIN
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> MicKind.BLUETOOTH
    AudioDeviceInfo.TYPE_WIRED_HEADSET -> MicKind.WIRED
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> MicKind.USB
    else -> if (Build.VERSION.SDK_INT >= 31 && d.type == AudioDeviceInfo.TYPE_BLE_HEADSET) MicKind.BLE else MicKind.OTHER
}

fun kindLabel(ctx: Context, k: MicKind): String = when (k) {
    MicKind.BUILTIN -> ctx.getString(R.string.kind_builtin)
    MicKind.BLUETOOTH -> "Bluetooth"
    MicKind.BLE -> "Bluetooth LE"
    MicKind.WIRED -> ctx.getString(R.string.kind_wired)
    MicKind.USB -> "USB"
    MicKind.OTHER -> ctx.getString(R.string.kind_other)
}

/** Микрофоны, с которых можно записывать. Телефонную линию и служебные входы скрываем. */
fun listMics(context: Context): List<MicDevice> {
    val am = context.getSystemService(AudioManager::class.java)
    val devices = am.getDevices(AudioManager.GET_DEVICES_INPUTS)
        .filter { it.type != AudioDeviceInfo.TYPE_TELEPHONY && it.type != AudioDeviceInfo.TYPE_REMOTE_SUBMIX && it.type != AudioDeviceInfo.TYPE_FM_TUNER }
    // У встроенного микрофона несколько записей (низ, верх, задний) с одинаковым именем телефона:
    // подписываем их адресом, если он есть, иначе номером.
    val builtins = devices.filter { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
    val visible = devices.map { d ->
        val base = d.productName?.toString()?.takeIf { it.isNotBlank() } ?: kindLabel(context, kindOf(d))
        val phone = context.getString(R.string.phone_mic)
        val name = if (d.type == AudioDeviceInfo.TYPE_BUILTIN_MIC && builtins.size > 1) {
            val addr = if (Build.VERSION.SDK_INT >= 28) d.address.takeIf { it.isNotBlank() } else null
            "$phone · ${addr ?: (builtins.indexOf(d) + 1)}"
        } else if (d.type == AudioDeviceInfo.TYPE_BUILTIN_MIC) phone else base
        MicDevice(deviceKey(d), name, kindOf(d), d.isBluetoothMic(), d.channelCounts.let { it.isEmpty() || it.any { c -> c >= 2 } } && !d.isBluetoothMic())
    }
    // Гарнитуры, которые подключены для звонков, но сейчас не выбраны Android: их микрофона нет
    // среди устройств ввода, пока на них не переведён звонковый канал (это делает BluetoothCall).
    // Ключ тот же, что у видимой гарнитуры, поэтому выбор не теряется, когда она становится активной.
    val shownAddresses = if (Build.VERSION.SDK_INT >= 28) devices.filter { it.isBluetoothMic() }.map { it.address }.toSet() else emptySet()
    val hidden = BtHeadsets.devices.value.filter { it.address !in shownAddresses }.map { h ->
        MicDevice(scoKey(h), h.name, MicKind.BLUETOOTH, isBluetooth = true, stereo = false)
    }
    return visible + hidden
}

fun scoKey(h: BtHeadset) = "${AudioDeviceInfo.TYPE_BLUETOOTH_SCO}|${h.address}|${h.name}"

/** Адрес Bluetooth-гарнитуры из ключа микрофона, если это гарнитура для звонков; иначе null. */
fun scoAddress(key: String): String? {
    val parts = key.split('|')
    return if (parts.size >= 2 && parts[0] == AudioDeviceInfo.TYPE_BLUETOOTH_SCO.toString() && parts[1].isNotBlank()) parts[1] else null
}

fun deviceKey(d: AudioDeviceInfo): String {
    val addr = if (Build.VERSION.SDK_INT >= 28) d.address else ""
    return "${d.type}|$addr|${d.productName}"
}

fun findDevice(context: Context, key: String): AudioDeviceInfo? =
    if (key.isEmpty()) null
    else context.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { deviceKey(it) == key }

/** Список микрофонов, который обновляется при подключении и отключении гарнитур. */
fun micsFlow(context: Context): Flow<List<MicDevice>> = callbackFlow {
    val am = context.getSystemService(AudioManager::class.java)
    val cb = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) { trySend(listMics(context)) }
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) { trySend(listMics(context)) }
    }
    trySend(listMics(context))
    am.registerAudioDeviceCallback(cb, Handler(Looper.getMainLooper()))
    BtHeadsets.start(context)
    val headsets = launch { BtHeadsets.devices.collect { trySend(listMics(context)) } }
    awaitClose { am.unregisterAudioDeviceCallback(cb); headsets.cancel() }
}
