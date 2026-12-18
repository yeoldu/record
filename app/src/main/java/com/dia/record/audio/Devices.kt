package com.dia.record.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class MicDevice(val key: String, val name: String, val kind: String, val isBluetooth: Boolean, val stereo: Boolean)

private val bluetoothTypes = buildSet {
    add(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
    if (Build.VERSION.SDK_INT >= 31) add(AudioDeviceInfo.TYPE_BLE_HEADSET)
}

fun AudioDeviceInfo.isBluetoothMic() = type in bluetoothTypes

private fun kindOf(d: AudioDeviceInfo): String = when (d.type) {
    AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Встроенный"
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth"
    AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Проводная гарнитура"
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB"
    AudioDeviceInfo.TYPE_TELEPHONY -> "Телефония"
    else -> if (Build.VERSION.SDK_INT >= 31 && d.type == AudioDeviceInfo.TYPE_BLE_HEADSET) "Bluetooth LE" else "Другой"
}

/** Микрофоны, с которых можно записывать. Телефонную линию и служебные входы скрываем. */
fun listMics(context: Context): List<MicDevice> {
    val am = context.getSystemService(AudioManager::class.java)
    val devices = am.getDevices(AudioManager.GET_DEVICES_INPUTS)
        .filter { it.type != AudioDeviceInfo.TYPE_TELEPHONY && it.type != AudioDeviceInfo.TYPE_REMOTE_SUBMIX && it.type != AudioDeviceInfo.TYPE_FM_TUNER }
    // У встроенного микрофона несколько записей (низ, верх, задний) с одинаковым именем телефона:
    // подписываем их адресом, если он есть, иначе номером.
    val builtins = devices.filter { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
    return devices.map { d ->
        val base = d.productName?.toString()?.takeIf { it.isNotBlank() } ?: kindOf(d)
        val name = if (d.type == AudioDeviceInfo.TYPE_BUILTIN_MIC && builtins.size > 1) {
            val addr = if (Build.VERSION.SDK_INT >= 28) d.address.takeIf { it.isNotBlank() } else null
            "Микрофон телефона · ${addr ?: (builtins.indexOf(d) + 1)}"
        } else if (d.type == AudioDeviceInfo.TYPE_BUILTIN_MIC) "Микрофон телефона" else base
        MicDevice(deviceKey(d), name, kindOf(d), d.isBluetoothMic(), d.channelCounts.let { it.isEmpty() || it.any { c -> c >= 2 } } && !d.isBluetoothMic())
    }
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
    awaitClose { am.unregisterAudioDeviceCallback(cb) }
}
