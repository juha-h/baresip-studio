package com.tutpro.baresip.plus

import android.Manifest
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Size
import androidx.appcompat.app.AppCompatDelegate
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.nio.charset.StandardCharsets

object Config {

    private val configPath = BaresipService.filesPath + "/config"
    val audioModules = listOf("opus", "amr", "ilbc", "libg722", "g7221", "g729", "codec2", "g711")
    private lateinit var config: String
    private lateinit var previousConfig: String
    private lateinit var previousLines: List<String>
    var videoSizes = mutableListOf<String>()
    private var initialized = false

    fun isInitialized(): Boolean {
        return initialized
    }

    fun initialize(ctx: Context) {

        config = try {
            ctx.assets.open("config.static").bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            Log.w(TAG, "Failed to open config.static with default context ($e), trying fresh context")
            try {
                ctx.createPackageContext(ctx.packageName, 0).assets.open("config.static").bufferedReader().use {
                    it.readText()
                }
            } catch (e2: Exception) {
                Log.e(TAG, "Failed to open config.static even with fresh context: $e2")
                throw e
            }
        }
        val fileBytes = if (File(configPath).exists()) Utils.getFileContents(configPath) else null
        if (fileBytes == null) {
            for (module in audioModules)
                config = "${config}module ${module}.so\n"
            previousConfig = config
        }
        else
            previousConfig = String(fileBytes, StandardCharsets.ISO_8859_1)
        previousLines = previousConfig.split("\n")

        val logLevel = previousVariable("log_level")
        if (logLevel == "") {
            config = "${config}log_level 2\n"
            Log.logLevel = Log.LogLevel.WARN
        }
        else {
            config = "${config}log_level $logLevel\n"
            BaresipService.logLevel = logLevel.toInt()
            Log.logLevelSet(BaresipService.logLevel)
        }

        val autoStart = previousVariable("auto_start")
        config = if (autoStart != "")
            "${config}auto_start $autoStart\n"
        else
            "${config}auto_start no\n"

        val sipListen = previousVariable("sip_listen")
        if (sipListen != "") config = "${config}sip_listen $sipListen\n"

        val addressFamily = previousVariable("net_af")
        if (addressFamily != "") {
            config = "${config}net_af $addressFamily\n"
            BaresipService.addressFamily = addressFamily
        }

        val transportProtocols = previousVariable("sip_transports")
        if (transportProtocols != "") config = "${config}sip_transports $transportProtocols\n"

        val sipCertificate = previousVariable("sip_certificate")
        if (sipCertificate != "") config = "${config}sip_certificate $sipCertificate\n"

        val sipVerifyServer = previousVariable("sip_verify_server")
        if (sipVerifyServer != "") config = "${config}sip_verify_server $sipVerifyServer\n"

        val caBundlePath = "${BaresipService.filesPath}/ca_bundle.crt"
        val caBundleFile = File(caBundlePath)
        val caFilePath = "${BaresipService.filesPath}/ca_certs.crt"
        val caFile = File(caFilePath)
        if (caFile.exists())
            caFile.copyTo(caBundleFile, true)
        else
            caBundleFile.writeBytes(byteArrayOf())
        Log.d(TAG, "Size of caFile = ${caBundleFile.length()}")
        val cacertsPath = "/system/etc/security/cacerts"
        val cacertsDir = File(cacertsPath)
        var caCount = 0
        if (cacertsDir.exists()) {
            cacertsDir.walk().forEach {
                if (it.isFile) {
                    caBundleFile.appendBytes(
                        it.readBytes()
                            .toString(Charsets.UTF_8)
                            .substringBefore("Certificate:")
                            .toByteArray(Charsets.UTF_8)
                    )
                    caCount++
                }
            }
            Log.d(TAG, "Added $caCount ca certificates from $cacertsPath")
        }
        else
            Log.w(TAG, "Directory $cacertsDir does not exist!")
        Log.d(TAG, "Size of caBundleFile = ${caBundleFile.length()}")
        config = "${config}sip_cafile $caBundlePath\n"

        val dynamicDns = previousVariable("dyn_dns")
        if (dynamicDns == "no") {
            config = "${config}dyn_dns no\n"
            for (server in previousVariables("dns_server"))
                config = "${config}dns_server $server\n"
        }
        else {
            config = "${config}dyn_dns yes\n"
            for (dnsServer in BaresipService.dnsServers) {
                val hostAddress = dnsServer.hostAddress ?: continue
                config = if (Utils.checkIpV4(hostAddress))
                    "${config}dns_server ${hostAddress}:53\n"
                else
                    "${config}dns_server [${hostAddress}]:53\n"
            }
            BaresipService.dynDns = true
        }

        val userAgent = previousVariable("user_agent")
        if (userAgent != "") config = "${config}user_agent $userAgent\n"

        val maxMmsImagesSize = previousVariable("max_mms_images_size")
        if (maxMmsImagesSize != "") {
            config = "${config}max_mms_images_size $maxMmsImagesSize\n"
            BaresipService.maxMmsImagesSize = (maxMmsImagesSize.toIntOrNull() ?: 600) * 1024
        }
        else {
            config = "${config}max_mms_images_size 600\n"
            BaresipService.maxMmsImagesSize = 600 * 1024
        }

        val sipCuserRandom = previousVariable("sip_cuser_random")
        config = if (sipCuserRandom != "")
            "${config}sip_cuser_random $sipCuserRandom\n"
        else
            "${config}sip_cuser_random yes\n"

        val darkTheme = previousVariable("dark_theme")
        Preferences(ctx).displayTheme = if (darkTheme == "yes") {
            config = "${config}dark_theme yes\n"
            BaresipService.darkTheme.value = true
            AppCompatDelegate.MODE_NIGHT_YES
        }
        else {
            BaresipService.darkTheme.value = false
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }

        val dynamicColors = previousVariable("dynamic_colors")
        BaresipService.dynamicColors.value = if (dynamicColors == "yes") {
            config = "${config}dynamic_colors yes\n"
            true
        }
        else {
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            false
        }

        val colorblind = previousVariable("colorblind")
        config = if (colorblind != "")
            "${config}colorblind $colorblind\n"
        else
            "${config}colorblind no\n"
        BaresipService.colorblind = colorblind == "yes"

        val proximitySensing = previousVariable("proximity_sensing")
        config = if (proximitySensing != "")
            "${config}proximity_sensing $proximitySensing\n"
        else
            "${config}proximity_sensing yes\n"
        BaresipService.proximitySensing = proximitySensing != "no"

        var contactsMode = previousVariable("contacts_mode").lowercase()
        if (contactsMode != "") {
            if (contactsMode != "baresip" &&
                    !Utils.checkPermissions(ctx, arrayOf(Manifest.permission.READ_CONTACTS,
                            Manifest.permission.WRITE_CONTACTS)))
                contactsMode = "baresip"
        }
        else
            contactsMode = "baresip"
        config = "${config}contacts_mode $contactsMode\n"
        BaresipService.contactsMode = contactsMode

        val contactAction = previousVariable("contact_action")
        config = if (contactAction != "")
            "${config}contact_action $contactAction\n"
        else
            "${config}contact_action call\n"
        BaresipService.contactAction = if (contactAction != "") contactAction else "call"

        config = "${config}snd_path ${BaresipService.filesPath}/recordings\n"

        val callVolume = previousVariable("call_volume")
        if (callVolume != "") {
            config = "${config}call_volume $callVolume\n"
            BaresipService.callVolume = callVolume.toInt()
        }
        else
            config = "${config}call_volume ${BaresipService.callVolume}\n"

        val speakerPhone = previousVariable("speaker_phone")
        if (speakerPhone != "") {
            config = "${config}speaker_phone $speakerPhone\n"
            BaresipService.speakerPhoneAuto = speakerPhone == "yes"
        }
        else {
            config = "${config}speaker_phone no\n"
            BaresipService.speakerPhoneAuto = false
        }
        BaresipService.speakerPhone = false

        val previousModules = previousVariables("module")
        for (module in audioModules)
            if ("${module}.so" in previousModules ||
                    (module == "libg722" && "g722.so" in previousModules) ||
                    module == "ilbc")
                config = "${config}module ${module}.so\n"

        Utils.aecAgcNsCheck()

        val micGain = previousVariable("augain")
        config = if (BaresipService.agcAvailable || micGain == ""  || micGain == "1.0")
            "${config}augain 1.0\n"
        else
            "${config}module augain.so\naugain $micGain\n"

        val opusBitRate = previousVariable("opus_bitrate")
        config = if (opusBitRate == "")
            "${config}opus_bitrate 28000\n"
        else
            "${config}opus_bitrate $opusBitRate\n"

        val opusPacketLoss = previousVariable("opus_packet_loss")
        config = if (opusPacketLoss == "")
            "${config}opus_packet_loss 1\n"
        else
            "${config}opus_packet_loss $opusPacketLoss\n"

        val audioDelay = previousVariable("audio_delay")
        if (audioDelay != "") {
            config = "${config}audio_delay $audioDelay\n"
            BaresipService.audioDelay = audioDelay.toLong()
        }
        else
            config = "${config}audio_delay ${BaresipService.audioDelay}\n"

        val defaultSizes = arrayListOf("320x240", "640x480", "720x480", "720x720", "960x720", "1280x720", "1920x1080")
        try {
            val cameraManager = ctx.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            if (cameraManager != null) {
                for (id in cameraManager.cameraIdList) {
                    val cameraCharacteristics = cameraManager.getCameraCharacteristics(id)
                    if (cameraCharacteristics.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_FRONT)
                        continue
                    val streamConfigurationMap = cameraCharacteristics[CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP]
                        ?: continue
                    val sizes = streamConfigurationMap.getOutputSizes(ImageFormat.YUV_420_888) ?: continue
                    for (size in sizes)
                        if (size.toString() in defaultSizes && size.toString() !in videoSizes)
                            videoSizes.add(size.toString())
                }
                if (videoSizes.isEmpty()) {
                    for (id in cameraManager.cameraIdList) {
                        val cameraCharacteristics = cameraManager.getCameraCharacteristics(id)
                        val streamConfigurationMap = cameraCharacteristics[CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP]
                            ?: continue
                        val sizes = streamConfigurationMap.getOutputSizes(ImageFormat.YUV_420_888) ?: continue
                        for (size in sizes)
                            if (size.toString() in defaultSizes && size.toString() !in videoSizes)
                                videoSizes.add(size.toString())
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to query camera sizes: $e")
        }

        if (videoSizes.isEmpty()) {
            videoSizes.addAll(defaultSizes)
        }

        val videoSize = previousVariable("video_size")
        BaresipService.videoSize = if (videoSize !in videoSizes) {
            if ("1280x720" in videoSizes)
                Size(1280, 720)
            else
                Size(640, 480)
        }
        else
            Size(videoSize.substringBefore("x").toInt(),
                videoSize.substringAfter("x").toInt())
        config = "${config}video_size " +
                "${BaresipService.videoSize.width}x${BaresipService.videoSize.height}\n"

        if (Utils.supportedCameras(ctx).isNotEmpty()) {
            config = "${config}module avformat.so\n"
            config = "${config}module selfview.so\n"
            config = "${config}video_selfview pip\n"
        }
        else
            Log.w(TAG, "No supported cameras!")

        val videoFps = previousVariable("video_fps")
        config = if (videoFps != "" && videoFps != "15.0")
            "${config}video_fps $videoFps\n"
        else
            "${config}video_fps 15\n"

        val toneCountry = previousVariable("tone_country")
        if (toneCountry != "")
            BaresipService.toneCountry = toneCountry
        config = "${config}tone_country ${BaresipService.toneCountry}\n"

        val ilbcMode = previousVariable("ilbc_mode")
        config = if (ilbcMode != "")
            "${config}ilbc_mode $ilbcMode\n"
        else
            "${config}ilbc_mode 20\n"

        initialized = true
        save()
    }

    private fun previousVariable(name: String): String {
        for (line in previousLines) {
            val nameValue = line.split(" ", limit = 2)
            if (nameValue.size == 2 && nameValue[0] == name) return nameValue[1].trim()
        }
        return ""
    }

    private fun previousVariables(name: String): ArrayList<String> {
        val result = ArrayList<String>()
        for (line in previousLines) {
            val nameValue = line.split(" ", limit = 2)
            if (nameValue.size == 2 && nameValue[0] == name) result.add(nameValue[1].trim())
        }
        return result
    }

    fun variable(name: String): String {
        if (!initialized) return ""
        for (line in config.split("\n")) {
            val nameValue = line.split(" ", limit = 2)
            if (nameValue.size == 2 && nameValue[0] == name) return nameValue[1].trim()
        }
        return ""
    }

    fun variables(name: String): ArrayList<String> {
        val result = ArrayList<String>()
        if (!initialized) return result
        for (line in config.split("\n")) {
            val nameValue = line.split(" ", limit = 2)
            if (nameValue.size == 2 && nameValue[0] == name) result.add(nameValue[1].trim())
        }
        return result
    }

    fun addVariable(name: String, value: String) {
        if (!initialized) return
        config += "$name $value\n"
    }

    fun removeVariable(variable: String) {
        if (!initialized) return
        config = Utils.removeLinesStartingWithString(config, "$variable ")
    }

    fun removeVariableValue(variable: String, value: String) {
        if (!initialized) return
        config = Utils.removeLinesStartingWithString(config, "$variable $value")
    }

    fun replaceVariable(variable: String, value: String) {
        removeVariable(variable)
        if (value != "") addVariable(variable, value)
    }

    fun reset() {
        Utils.deleteFile(File(configPath))
    }

    fun save() {
        if (!initialized) return
        Utils.putFileContents(configPath, config.toByteArray())
        Log.d(TAG, "Saved new config '$config'")
        // Api.reload_config()
    }

    fun dnsServers(): String {
        return if (variable("dyn_dns") == "yes")
            ""
        else {
            val servers = variables("dns_server")
            var serverList = ""
            for (server in servers)
                serverList += ", $server"
            serverList.trimStart(',').trimStart(' ')
        }
    }

    fun dnsServersString(dnsServers: List<InetAddress>): String {
        var servers = ""
        for (dnsServer in dnsServers) {
            val hostAddr = dnsServer.hostAddress ?: continue
            var address = hostAddr.removePrefix("/")
            address = if (Utils.checkIpV4(address))
                "${address}:53"
            else
                "[${address}]:53"
            servers = if (servers == "")
                address
            else
                "${servers},${address}"
        }
        return servers
    }

    fun updateDnsServers(dnsServers: List<InetAddress>): Int {
        val servers = dnsServersString(dnsServers)
        return Api.net_use_nameserver(servers)
    }

}
