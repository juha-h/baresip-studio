@file:Suppress("DEPRECATION")
package com.tutpro.baresip.plus

import android.Manifest.permission.CAMERA
import android.Manifest.permission.RECORD_AUDIO
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.role.RoleManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.ImageDecoder
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioManager.MODE_IN_CALL
import android.media.AudioManager.MODE_IN_COMMUNICATION
import android.media.AudioManager.MODE_NORMAL
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Build.VERSION
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.Manifest
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Settings
import android.system.OsConstants
import android.telecom.Connection
import android.telecom.DisconnectCause
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.ServiceState
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Size
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationCompat.MessagingStyle
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import androidx.lifecycle.MutableLiveData
import com.tutpro.baresip.plus.Utils.e164Uri
import com.tutpro.baresip.plus.Utils.toCircle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.URLDecoder
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.GregorianCalendar
import java.util.Timer
import java.util.TimerTask
import kotlin.concurrent.schedule
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

class BaresipService: Service() {

    internal lateinit var intent: Intent
    private lateinit var am: AudioManager
    private var nt: Ringtone? = null
    private var accRt: Ringtone? = null
    private lateinit var nm: NotificationManager
    private lateinit var snb: NotificationCompat.Builder
    private lateinit var cm: ConnectivityManager
    private lateinit var pm: PowerManager
    private lateinit var wm: WifiManager
    private lateinit var tm: TelecomManager
    private lateinit var btm: BluetoothManager
    private lateinit var telephonyManager: TelephonyManager
    private lateinit var telephonyCallback: TelephonyCallback
    @Suppress("DEPRECATION")
    private lateinit var phoneStateListener: PhoneStateListener
    private lateinit var vibrator: Vibrator
    private lateinit var partialWakeLock: PowerManager.WakeLock
    private lateinit var proximityWakeLock: PowerManager.WakeLock
    private lateinit var wifiLock: WifiManager.WifiLock
    private lateinit var bluetoothReceiver: BroadcastReceiver
    private lateinit var hotSpotReceiver: BroadcastReceiver
    private lateinit var airplaneModeReceiver: BroadcastReceiver
    private lateinit var simStateReceiver: BroadcastReceiver
    private lateinit var androidContactsObserver: ContentObserver
    private lateinit var networkCallback: ConnectivityManager.NetworkCallback
    private lateinit var stopState: String
    private lateinit var quitTimer: CountDownTimer
    private var mmsSentReceiver: BroadcastReceiver? = null

    private data class PendingMessage(val sender: String, val body: String, val time: Long, val images: List<String>)
    private val pendingMessages = mutableListOf<PendingMessage>()

    private var vbTimer: Timer? = null
    private var origVolume = mutableMapOf<Int, Int>()
    private var linkAddresses = mutableMapOf<String, String>()
    private var activeNetwork: Network? = null
    private val allNetworks = mutableSetOf<Network>()
    private val lastLinkProperties = mutableMapOf<Network, LinkProperties>()
    private val lastNetworkCapabilities = mutableMapOf<Network, NetworkCapabilities>()
    private var hotSpotIsEnabled = false
    private var hotSpotAddresses = mapOf<String, String>()
    private var mediaPlayer: MediaPlayer? = null
    private var androidContactsObserverRegistered = false
    private var hotSpotReceiverRegistered = false
    private var bluetoothReceiverRegistered = false
    private var airplaneModeReceiverRegistered = false
    private var simStateReceiverRegistered = false
    private var telephonyCallbackRegistered = false
    private var mmsSentReceiverRegistered = false
    private var isServiceClean = false
    private var cleanupRunnable: Runnable? = null
    private var previousMobileServiceState = -1
    private val registrationRetries = mutableMapOf<Long, Int>()
    private var pendingReinvite = false

    @SuppressLint("WakelockTimeout")
    override fun onCreate() {
        super.onCreate()

        Log.i(TAG, "BaresipService onCreate")
        instance = this

        intent = Intent("com.tutpro.baresip.plus.EVENT")
        intent.setPackage("com.tutpro.baresip.plus")

        filesPath = filesDir.absolutePath
        pName = packageName

        am = getSystemService(AUDIO_SERVICE) as AudioManager

        val ntUri = try {
            RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_NOTIFICATION)
        } catch (e: SecurityException) {
            // Samsung firmware may attempt to write Settings.System from this read call
            Log.w(TAG, "Failed to get default notification ringtone URI: ${e.message}")
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
        nt = if (ntUri != null) RingtoneManager.getRingtone(this, ntUri) else null

        val ringtoneUriPref = Preferences(this).ringtoneUri
        val rtUri = if (ringtoneUriPref.isNullOrEmpty())
            Settings.System.DEFAULT_RINGTONE_URI
        else
            ringtoneUriPref.toUri()
        rt = RingtoneManager.getRingtone(this, rtUri)

        nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannels()
        snb = NotificationCompat.Builder(this, LOW_CHANNEL_ID)

        pm = getSystemService(POWER_SERVICE) as PowerManager

        vibrator = if (VERSION.SDK_INT >= 31) {
            val vibratorManager = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        }
        else
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator

        Camera2.setContext(this)
        Camera2.setCameraManager(getSystemService(CAMERA_SERVICE) as CameraManager)

        // This is needed to keep service running also in Doze Mode
        partialWakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "com.tutpro.baresip:wakelock"
        ).apply { setReferenceCounted(false) }

        networkCallback = object : ConnectivityManager.NetworkCallback() {

            override fun onAvailable(network: Network) {
                super.onAvailable(network)
                Log.d(TAG, "Network $network is available")
                synchronized(allNetworks) { if (network !in allNetworks) allNetworks.add(network) }
            }

            override fun onLosing(network: Network, maxMsToLive: Int) {
                super.onLosing(network, maxMsToLive)
                Log.d(TAG, "Network $network is losing after $maxMsToLive ms")
            }

            override fun onLost(network: Network) {
                super.onLost(network)
                Log.d(TAG, "Network $network is lost")
                synchronized(allNetworks) { if (network in allNetworks) allNetworks.remove(network) }
                synchronized(lastLinkProperties) { lastLinkProperties.remove(network) }
                synchronized(lastNetworkCapabilities) { lastNetworkCapabilities.remove(network) }
                if (isServiceRunning) updateNetwork()
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                super.onCapabilitiesChanged(network, caps)
                val sameCaps = synchronized(lastNetworkCapabilities) {
                    Utils.networkCapabilitiesEqual(caps, lastNetworkCapabilities[network])
                }
                if (sameCaps) return
                synchronized(lastNetworkCapabilities) { lastNetworkCapabilities[network] = caps }
                Log.d(TAG, "Network $network caps changed: $caps")
                synchronized(allNetworks) { if (network !in allNetworks) allNetworks.add(network) }
                if (isServiceRunning) updateNetwork()
            }

            override fun onLinkPropertiesChanged(network: Network, props: LinkProperties) {
                super.onLinkPropertiesChanged(network, props)
                val sameProps = synchronized(lastLinkProperties) {
                    Utils.linkPropertiesEqual(props, lastLinkProperties[network])
                }
                if (sameProps) return
                synchronized(lastLinkProperties) { lastLinkProperties[network] = props }
                Log.d(TAG, "Network $network link properties changed: $props")
                synchronized(allNetworks) { if (network !in allNetworks) allNetworks.add(network) }
                if (isServiceRunning) updateNetwork()
            }
        }

        cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        cm.registerNetworkCallback(
            NetworkRequest.Builder().removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),
            networkCallback
        )

        wm = getSystemService(WIFI_SERVICE) as WifiManager
        hotSpotIsEnabled = Utils.isHotSpotOn(wm)

        hotSpotReceiver = object : BroadcastReceiver() {
            override fun onReceive(contxt: Context, intent: Intent) {
                val action = intent.action
                if ("android.net.wifi.WIFI_AP_STATE_CHANGED" == action) {
                    val state = intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, 0)
                    if (WifiManager.WIFI_STATE_ENABLED == state % 10) {
                        if (hotSpotIsEnabled)
                            Log.d(TAG, "HotSpot is still enabled")
                        else {
                            Log.d(TAG, "HotSpot is enabled")
                            hotSpotIsEnabled = true
                            Timer().schedule(1000) {
                                hotSpotAddresses = Utils.hotSpotAddresses()
                                Log.d(TAG, "HotSpot addresses $hotSpotAddresses")
                                if (hotSpotAddresses.isNotEmpty()) {
                                    var reset = false
                                    for ([k, v] in hotSpotAddresses)
                                        if (afMatch(k)) {
                                            if (Api.net_add_address_ifname(k, v) != 0)
                                                Log.e(TAG, "Failed to add $v address $k")
                                            else
                                                reset = true
                                        }
                                    if (reset) Timer().schedule(2000) { updateNetwork() }
                                }
                                else
                                    Log.w(TAG, "Could not get hotspot addresses")
                            }
                        }
                    }
                    else {
                        if (!hotSpotIsEnabled)
                            Log.d(TAG, "HotSpot is still disabled")
                        else {
                            Log.d(TAG, "HotSpot is disabled")
                            hotSpotIsEnabled = false
                            if (hotSpotAddresses.isNotEmpty()) {
                                for ([k, _] in hotSpotAddresses)
                                    if (Api.net_rm_address(k) != 0)
                                        Log.e(TAG, "Failed to remove address $k")
                                hotSpotAddresses = mapOf()
                                updateNetwork()
                            }
                        }
                    }
                }
            }
        }

        ContextCompat.registerReceiver(
            this,
            hotSpotReceiver,
            IntentFilter("android.net.wifi.WIFI_AP_STATE_CHANGED"),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        hotSpotReceiverRegistered = true

        airplaneModeReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_AIRPLANE_MODE_CHANGED) {
                    val isAirplaneModeOn = intent.getBooleanExtra("state", false)
                    Log.d(TAG, "Airplane mode changed: $isAirplaneModeOn")
                    if (VERSION.SDK_INT >= 29) updateMobileStatus()
                }
            }
        }
        ContextCompat.registerReceiver(
            this,
            airplaneModeReceiver,
            IntentFilter(Intent.ACTION_AIRPLANE_MODE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
        airplaneModeReceiverRegistered = true

        simStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == "android.intent.action.SIM_STATE_CHANGED") {
                    Log.d(TAG, "SIM state changed")
                    if (VERSION.SDK_INT >= 29) {
                        if (isSimReady())
                            Handler(Looper.getMainLooper()).postDelayed({
                                addMobileUserAgent()
                            }, 2000)
                        else
                            updateMobileStatus()
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            this,
            simStateReceiver,
            IntentFilter("android.intent.action.SIM_STATE_CHANGED"),
            ContextCompat.RECEIVER_EXPORTED
        )
        simStateReceiverRegistered = true

        tm = getSystemService(TELECOM_SERVICE) as TelecomManager

        btm = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        btAdapter = btm.adapter

        bluetoothReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                        val state = intent.getIntExtra(
                            BluetoothHeadset.EXTRA_STATE,
                            BluetoothHeadset.STATE_DISCONNECTED
                        )
                        when (state) {
                            BluetoothHeadset.STATE_CONNECTED -> {
                                Log.d(TAG, "Bluetooth headset is connected")
                                if (audioFocusRequest != null)
                                    startBluetoothSco(this@BaresipService, 1000L, 3)
                            }
                            BluetoothHeadset.STATE_DISCONNECTED -> {
                                Log.d(TAG, "Bluetooth headset is disconnected")
                                if (audioFocusRequest != null)
                                    stopBluetoothSco(this@BaresipService)
                            }

                        }
                    }
                    BluetoothHeadset.ACTION_AUDIO_STATE_CHANGED -> {
                        val state = intent.getIntExtra(
                            BluetoothHeadset.EXTRA_STATE,
                            BluetoothHeadset.STATE_AUDIO_DISCONNECTED
                        )
                        when (state) {
                            BluetoothHeadset.STATE_AUDIO_CONNECTED ->
                                Log.d(TAG, "Bluetooth headset audio is connected")
                            BluetoothHeadset.STATE_AUDIO_DISCONNECTED ->
                                Log.d(TAG, "Bluetooth headset audio is disconnected")
                        }
                    }
                    AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED -> {
                        val state = intent.getIntExtra(
                            AudioManager.EXTRA_SCO_AUDIO_STATE,
                            AudioManager.SCO_AUDIO_STATE_DISCONNECTED
                        )
                        when (state) {
                            AudioManager.SCO_AUDIO_STATE_CONNECTING ->
                                Log.d(TAG, "Bluetooth headset SCO is connecting")
                            AudioManager.SCO_AUDIO_STATE_CONNECTED ->
                                Log.d(TAG, "Bluetooth headset SCO is connected")
                            AudioManager.SCO_AUDIO_STATE_DISCONNECTED -> {
                                Log.d(TAG, "Bluetooth headset SCO is disconnected")
                                resetCallVolume()
                            }
                            AudioManager.SCO_AUDIO_STATE_ERROR ->
                                Log.d(TAG, "Bluetooth headset SCO state ERROR")
                        }
                    }
                }
            }
        }

        val bluetoothFilter = IntentFilter()
        bluetoothFilter.addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
        bluetoothFilter.addAction(BluetoothHeadset.ACTION_AUDIO_STATE_CHANGED)
        bluetoothFilter.addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
        ContextCompat.registerReceiver(
            this,
            bluetoothReceiver,
            bluetoothFilter,
            ContextCompat.RECEIVER_EXPORTED
        )
        bluetoothReceiverRegistered = true

        telephonyManager = getSystemService(TELEPHONY_SERVICE) as TelephonyManager
        if (VERSION.SDK_INT >= 31)
            telephonyCallback = object : TelephonyCallback(), TelephonyCallback.ServiceStateListener {
                override fun onServiceStateChanged(serviceState: ServiceState) {
                    updateMobileStatusFromServiceState(serviceState.state)
                }
            }
        else
            @Suppress("DEPRECATION")
            phoneStateListener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onServiceStateChanged(serviceState: ServiceState) {
                    updateMobileStatusFromServiceState(serviceState.state)
                }
            }

        proximityWakeLock = pm.newWakeLock(
            PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
            "com.tutpro.baresip.plus:proximity_wakelock"
        )

        wifiLock = if (VERSION.SDK_INT < 29)
            @Suppress("DEPRECATION")
            wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "Baresip")
        else
            wm.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "Baresip")
        wifiLock.setReferenceCounted(false)

        androidContactsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(self: Boolean) {
                Log.d(TAG, "Android contacts change")
                if (contactsMode != "baresip") {
                    Contact.loadAndroidContacts(this@BaresipService)
                    Contact.contactsUpdate()
                }
            }
        }

        stopState = "initial"
        quitTimer = object : CountDownTimer(5000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                Log.d(TAG, "Seconds remaining: ${millisUntilFinished / 1000}")
            }
            override fun onFinish() {
                when (stopState) {
                    "initial" -> {
                        if (isServiceRunning) {
                            isNativeReady = false
                            isServiceRunning = false
                            baresipStop(true)
                        }
                        stopState = "force"
                        quitTimer.start()
                    }
                    "force" -> {
                        cleanService()
                        isServiceRunning = false
                        postServiceEvent(ServiceEvent("stopped", arrayListOf(""), System.nanoTime()))
                        stopSelf()
                        // exitProcess(0)
                    }
                }
            }
        }

    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        val action: String

        if (intent == null) {
            action = "Start"
            Log.d(TAG, "Received onStartCommand with null intent")
        }
        else {
            // Utils.dumpIntent(intent)
            action = intent.action!!
            Log.d(TAG, "Received onStartCommand action $action")
        }

        if (isQuitting && action == "Start") {
            Log.d(TAG, "Ignoring Start action while quitting")
            return START_NOT_STICKY
        }

        val isFreshStart = !isStartReceived && !isServiceRunning

        if (action != "Stop") {
            if (isFreshStart) {
                showStatusNotification()
                isStartReceived = true
            }
            else
                updateStatusNotification()
        }

        when (action) {

            "Start" -> {
                val sender = intent?.getStringExtra("sender")
                val body = intent?.getStringExtra("body")
                val time = intent?.getLongExtra("time", 0L) ?: 0L
                val images = intent?.getStringArrayListExtra("images") ?: emptyList<String>()

                if (sender != null && body != null && time != 0L) {
                    Handler(Looper.getMainLooper()).post {
                        if (isNativeReady) {
                            val mobileUa = uas.value.find { it.account.isMobile }
                            if (mobileUa != null)
                                handleIncomingMessage(mobileUa.uap, sender, body, time, images)
                            else
                                synchronized(pendingMessages) {
                                    pendingMessages.add(PendingMessage(sender, body, time, images))
                                }
                        }
                        else
                            synchronized(pendingMessages) {
                                pendingMessages.add(PendingMessage(sender, body, time, images))
                            }
                    }
                }
            }

            "Process Incoming MMS" -> {
                val pdu = intent?.getByteArrayExtra("pdu")
                val subId = intent?.getIntExtra("subId", -1) ?: -1
                Utils.isIncomingMmsInProgress = true
                Thread {
                    try {
                        Log.i(TAG, "Process Incoming MMS started in background thread (subId: $subId)")

                        if (pdu != null) {
                            Log.d(TAG, "Parsing PDU (size ${pdu.size}) for Content-Location")
                            val pduString = String(pdu, StandardCharsets.ISO_8859_1)
                            val httpIndex = pduString.indexOf("http")
                            if (httpIndex != -1) {
                                var url = pduString.substring(httpIndex)
                                // Clean up URL: split at any character that is NOT part of a standard URL
                                url = url.split(Regex("""[^a-zA-Z0-9./?:=&\-]"""))[0]

                                Log.i(TAG, "Triggering MMS download from cleaned URL: $url")
                                try {
                                    val smsManager = if (subId != -1) {
                                        if (VERSION.SDK_INT >= 31)
                                            getSystemService(SmsManager::class.java).createForSubscriptionId(subId)
                                        else
                                            @Suppress("DEPRECATION")
                                            SmsManager.getSmsManagerForSubscriptionId(subId)
                                    }
                                    else if (VERSION.SDK_INT >= 31)
                                        getSystemService(SmsManager::class.java)
                                    else
                                        @Suppress("DEPRECATION")
                                        SmsManager.getDefault()

                                    val downloadFile = File(filesDir, "mms_download.dat")
                                    if (!downloadFile.exists()) downloadFile.createNewFile()
                                    // Use FileProvider to grant system telephony process access to our file
                                    val contentUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", downloadFile)

                                    // Action for the download completion intent
                                    val downloadAction = "com.tutpro.baresip.plus.MMS_DOWNLOADED"
                                    val downloadIntent = Intent(downloadAction).setPackage(packageName)
                                    val pi = PendingIntent.getBroadcast(this, 0, downloadIntent, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

                                    // Register receiver to log download result
                                    val receiver = object : BroadcastReceiver() {
                                        override fun onReceive(context: Context, intent: Intent) {
                                            val resCode = resultCode
                                            Log.i(TAG, "MMS Download callback received. Result: $resCode")
                                            if (resCode == Activity.RESULT_OK) {
                                                Log.i(TAG, "MMS Data downloaded successfully to file. Starting manual extraction.")
                                                Thread {
                                                    try {
                                                        val data = downloadFile.readBytes()
                                                        if (data.isNotEmpty()) {
                                                            extractFromRawPdu(data)
                                                        }
                                                    } catch (e: Exception) {
                                                        Log.e(TAG, "Manual PDU extraction failed: ${e.message}")
                                                    }
                                                }.start()
                                            }
                                            else
                                                Log.e(TAG, "MMS Download failed at system level. Code: $resCode")
                                            Utils.isIncomingMmsInProgress = false
                                            updateNetwork()
                                            try {
                                                context.unregisterReceiver(this)
                                            } catch (_: Exception) {}
                                        }
                                    }
                                    ContextCompat.registerReceiver(this, receiver, IntentFilter(downloadAction), ContextCompat.RECEIVER_NOT_EXPORTED)

                                    // Standard MmsConfig overrides to satisfy carrier requirements
                                    val configOverrides = Bundle().apply {
                                        putString(SmsManager.MMS_CONFIG_USER_AGENT, "Android-Mms/2.0")
                                        putString(SmsManager.MMS_CONFIG_UA_PROF_URL, "http://www.google.com/oha/rdf/ua-profile-kml.xml")
                                    }

                                    Log.d(TAG, "Requesting system download to $contentUri")
                                    // Grant temporary write permission to the system telephony process
                                    grantUriPermission("com.android.phone", contentUri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                                    smsManager.downloadMultimediaMessage(this, url, contentUri, configOverrides, pi)
                                } catch (e: Exception) {
                                    Log.e(TAG, "SmsManager download trigger failed: ${e.message}")
                                }
                            }
                            else
                                Log.w(TAG, "No http URL found in MMS PDU")
                        }

                        var attempts = 0
                        val maxAttempts = 30
                        val delayMs = 3000L

                        while (attempts < maxAttempts) {
                            val uri = "content://mms".toUri()
                            val now = System.currentTimeMillis()
                            // Query all messages from the last 15 minutes
                            val selection = "date > ${(now - 900000) / 1000}"
                            val cursor = try {
                                contentResolver.query(uri, null, selection, null, "date DESC")
                            } catch (e: Exception) {
                                Log.e(TAG, "Query content://mms failed: ${e.message}")
                                null
                            }

                            if (cursor != null && cursor.count > 0)
                                cursor.use { c ->
                                    while (c.moveToNext()) {
                                        val id = c.getString(c.getColumnIndexOrThrow("_id"))
                                        val mType = c.getInt(c.getColumnIndexOrThrow("m_type"))

                                        val partUri = "content://mms/part".toUri()
                                        val partCursor = contentResolver.query(partUri, null, "mid=$id", null, null)
                                        val partsCount = partCursor?.use { it.count } ?: 0

                                        // Type 132 is a retrieved message with actual content
                                        if (mType == 132 && partsCount > 0) {
                                            val address = getMmsAddrHelper(id) ?: "unknown"
                                            val bodyText = getMmsTextHelper(id)
                                            val extractedImages = getMmsImagesHelper(id)

                                            if (bodyText.isNotEmpty() || extractedImages.isNotEmpty()) {
                                                Log.i(TAG, "SUCCESS: Extracted MMS from Provider: $address")
                                                Handler(Looper.getMainLooper()).post {
                                                    val mobileUa = uas.value.find { it.account.isMobile }
                                                    if (mobileUa != null)
                                                        handleIncomingMessage(mobileUa.uap, address, bodyText, now, extractedImages)
                                                }
                                                return@Thread
                                            }
                                        }
                                    }
                                }

                            attempts++
                            try {
                                Thread.sleep(delayMs)
                            } catch (_: InterruptedException) {
                                break
                            }
                        }
                        Log.d(TAG, "MMS Polling finished (Provider didn't ingest message, manual extraction was primary).")
                    } finally {
                        Utils.isIncomingMmsInProgress = false
                        scheduleNetworkUpdate(5000L)
                    }
                }.start()
            }

            "Notification Dismissed" ->
                updateStatusNotification()

            "Start Content Observer" -> {
                registerAndroidContactsObserver()
                updateStatusNotification()
            }

            "Stop Content Observer" -> {
                unRegisterAndroidContactsObserver()
                updateStatusNotification()
            }

            "Call Answer" -> {
                val callp = intent!!.getLongExtra("callp", 0L)
                val video = intent.getBooleanExtra("video", false)
                val call = Call.ofCallp(callp)
                stopRinging()
                stopMediaPlayer()
                setCallVolume()
                proximitySensing(proximitySensing)
                call?.answer(video)
                updateStatusNotification()
            }

            "Call Reject" -> {
                val callp = intent!!.getLongExtra("callp", 0L)
                val call = Call.ofCallp(callp)
                nm.cancel(CALL_NOTIFICATION_ID)
                stopRinging()
                stopMediaPlayer()
                if (call == null)
                    Log.w(TAG, "onStartCommand did not find call $callp")
                else {
                    val peerUri = call.peerUri
                    val aor = call.ua.account.aor
                    Log.d(TAG, "Aor $aor rejected incoming call $callp from $peerUri")
                    call.reject()
                }
                updateStatusNotification()
            }

            "Call Hangup" -> {
                val callp = intent!!.getLongExtra("callp", 0L)
                Log.d(TAG, "onStartCommand Hangup action for $callp")
                val call = Call.ofCallp(callp)
                call?.hangup(0, "")
                updateStatusNotification()
            }

            "Transfer Deny" -> {
                val callp = intent!!.getLongExtra("callp", 0L)
                val call = Call.ofCallp(callp)
                if (call == null)
                    Log.w(TAG, "onStartCommand did not find call $callp")
                else
                    call.notifySipfrag(603, "Decline")
                nm.cancel(TRANSFER_NOTIFICATION_ID)
            }

            "Message Save" -> {
                val uap = intent!!.getLongExtra("uap", 0L)
                val ua = UserAgent.ofUap(uap)
                if (ua == null)
                    Log.w(TAG, "onStartCommand did not find UA $uap")
                else {
                    Message.updateAorMessage(
                        ua.account.aor,
                        intent.getStringExtra("time")!!.toLong()
                    )
                    ua.account.unreadMessages = Message.unreadMessages(ua.account.aor)
                }
                nm.cancel(MESSAGE_NOTIFICATION_ID)
            }

            "Message Delete" -> {
                val uap = intent!!.getLongExtra("uap", 0L)
                val ua = UserAgent.ofUap(uap)
                if (ua == null)
                    Log.w(TAG, "onStartCommand did not find UA $uap")
                else {
                    Message.deleteAorMessage(
                        ua.account.aor,
                        intent.getStringExtra("time")!!.toLong()
                    )
                    ua.account.unreadMessages = Message.unreadMessages(ua.account.aor)
                }
                nm.cancel(MESSAGE_NOTIFICATION_ID)
            }

            "Clear Unread" -> {
                val uap = intent!!.getLongExtra("uap", 0L)
                val ua = UserAgent.ofUap(uap)
                if (ua != null) {
                    val peerUri = intent.getStringExtra("peer")
                    if (peerUri != null)
                        Message.updateMessagesFromPearRead(ua.account.aor, peerUri)
                    else {
                        for (m in messages)
                            if (m.aor == ua.account.aor)
                                m.new = false
                        Message.save()
                    }
                    ua.account.unreadMessages = Message.unreadMessages(ua.account.aor)
                }
                nm.cancel(MESSAGE_NOTIFICATION_ID)
            }

            "Message Inline Reply" -> {
                val remoteInputResults = RemoteInput.getResultsFromIntent(intent!!)
                if (remoteInputResults != null) {
                    val replyText = remoteInputResults.getCharSequence(KEY_TEXT_REPLY)?.toString()
                    if (!replyText.isNullOrEmpty()) {
                        val uap = intent.getLongExtra("uap", -1L)
                        val ua = UserAgent.ofUap(uap)!!
                        val aor = ua.account.aor
                        var peerUri = intent.getStringExtra("peer")!!
                        val timeStamp = intent.getLongExtra("time", 0L)
                        if (Utils.isTelUri(peerUri)) {
                            if (ua.account.telProvider == "") {
                                Log.w(TAG, "No telephony provider for $aor")
                                peerUri = ""
                            }
                            else
                                peerUri = Utils.telToSip(peerUri, ua.account)
                        }
                        if (peerUri != "") {
                            Log.d(TAG, "Direct Reply from $aor to $peerUri: $replyText")
                            Message.updateAorMessage(aor, timeStamp)
                            val time = System.currentTimeMillis()
                            val msg = Message(
                                aor = aor,
                                peerUri = peerUri,
                                message = replyText,
                                timeStamp = time,
                                direction = MESSAGE_UP_WAIT,
                                responseCode = 0,
                                responseReason = "",
                                new = false
                            )
                            msg.add()
                            if (Api.message_send(uap, peerUri, replyText, time.toString()) != 0) {
                                Log.w(TAG, "message_send failed")
                                msg.direction = MESSAGE_UP_FAIL
                                msg.responseReason = getString(R.string.message_failed)
                            }
                            else
                                ua.account.unreadMessages = Message.unreadMessages(aor)
                        }
                    }
                }
                nm.cancel(MESSAGE_NOTIFICATION_ID)
            }

            "Update Notification" -> updateStatusNotification()

            "Check Roles" ->
                if (isNativeReady) addMobileUserAgent()

            "Clear Missed" -> {
                val uap = intent!!.getLongExtra("uap", 0L)
                val ua = UserAgent.ofUap(uap)
                if (ua != null) ua.account.missedCalls = false
                nm.cancel(CALL_MISSED_NOTIFICATION_ID)
            }

            "Start Call" -> {
                val uap = intent!!.getLongExtra("uap", 0L)
                val uri = intent.getStringExtra("uri")!!
                val conferenceCall = intent.getBooleanExtra("conferenceCall", false)
                val videoCall = intent.getBooleanExtra("videoCall", false)
                val onHoldCallp = intent.getLongExtra("onHoldCallp", 0L)
                if (!requestAudioFocus(this)) {
                    toast(getString(R.string.audio_focus_denied))
                    return START_STICKY
                }
                if (isNativeReady) {
                    val resolvedUap = if (uap != 0L) uap else uas.value.firstOrNull()?.uap ?: 0L
                    runCall(resolvedUap, uri, conferenceCall, videoCall, onHoldCallp)
                }
                else {
                    Log.d(TAG, "Native engine not ready yet, saving pending call intent for $uri")
                    pendingCallIntent = intent
                }
            }

            "Stop" -> {
                isQuitting = true
                val wasRunning = isServiceRunning
                isNativeReady = false
                isServiceRunning = false
                updateStatusNotification()
                cleanService()
                if (wasRunning) {
                    baresipStop(false)
                    quitTimer.start()
                }
            }

            else ->
                Log.e(TAG, "Unknown start action $action")
        }

        if (action != "Stop" && isFreshStart) {

            if (VERSION.SDK_INT < 31)
                @Suppress("DEPRECATION")
                synchronized(allNetworks) {
                    allNetworks.clear()
                    allNetworks.addAll(cm.allNetworks)
                }

            updateDnsServers()
            updatePartialWakeLock()

            val assets = arrayOf("accounts", "config", "contacts")
            var file = File(filesPath)
            if (!file.exists()) {
                Log.i(TAG, "Creating baresip directory")
                try {
                    File(filesPath).mkdirs()
                } catch (e: Error) {
                    Log.e(TAG, "Failed to create directory: ${e.message}")
                }
            }
            for (a in assets) {
                file = File("${filesPath}/$a")
                if (!file.exists() && a != "config") {
                    Log.i(TAG, "Copying asset '$a'")
                    Utils.copyAssetToFile(this, a, "$filesPath/$a")
                }
                else
                    Log.i(TAG, "Asset '$a' already copied")
                if (a == "config") Config.initialize(this)
            }

            Thread {
                if (contactsMode != "android") Contact.restoreBaresipContacts()
                if (contactsMode != "baresip") {
                    Contact.loadAndroidContacts(this)
                    registerAndroidContactsObserver()
                }
                Contact.contactsUpdate()

                CallHistory.restore()
                Blocked.restore()
                BlockRule.restore()
                Message.restore()

                val recordings = File(filesDir, "recordings")

                val restored = File(filesPath, "restored")
                if (restored.exists()) {
                    Log.d(TAG, "Clearing recordings")
                    CallHistory.clearRecordings()
                    CallHistory.save()
                    Message.save()
                    Blocked.save()
                    BlockRule.save()
                    if (recordings.exists()) recordings.deleteRecursively()
                    restored.delete()
                }

                File(filesDir, "recordings").mkdir()
                File(filesDir, "tmp").mkdir()

                hotSpotAddresses = Utils.hotSpotAddresses()
                linkAddresses = linkAddresses()
                if (linkAddresses.isEmpty()) toast(getString(R.string.no_network), Toast.LENGTH_LONG)
                var addresses = ""
                for ((key, value) in linkAddresses)
                    addresses = "$addresses;$key;$value"
                Log.i(TAG, "Link addresses: $addresses")

                val userAgent = Config.variable("user_agent")
                val software = if (userAgent != "")
                    userAgent
                else
                    "baresip v${BuildConfig.VERSION_NAME} " +
                            "(Android ${VERSION.RELEASE}/${System.getProperty("os.arch") ?: "?"})"

                val currentDnsServers = getDnsServers()
                val dnsServersStr = if (dynDns) Config.dnsServersString(currentDnsServers) else ""
                if (dynDns && dnsServersStr.isNotEmpty())
                    dnsServers = currentDnsServers

                baresipStart(
                    filesPath,
                    addresses.removePrefix(";"),
                    dnsServersStr,
                    logLevel,
                    software
                )
            }.start()

            isServiceRunning = true

            activeNetwork = cm.activeNetwork
            Log.i(TAG, "Active network: $activeNetwork")

            registerPhoneAccounts()

            Log.i(TAG, "AEC/AGC/NS available = $aecAvailable/$agcAvailable/$nsAvailable")

            if (!aecAvailable) toast(getString(R.string.no_aec), Toast.LENGTH_LONG)

            if (!supportedCameras) toast(getString(R.string.no_cameras), Toast.LENGTH_LONG)

            if (VERSION.SDK_INT >= 29 && isNativeReady) {
                addMobileUserAgent()
            }
        }

        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val currentNightMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        when (currentNightMode) {
            Configuration.UI_MODE_NIGHT_NO ->
                darkTheme.value = Preferences(this).displayTheme == AppCompatDelegate.MODE_NIGHT_YES
            Configuration.UI_MODE_NIGHT_YES ->
                darkTheme.value = true
        }
    }

    override fun onBind(intent: Intent): IBinder? {
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy at Baresip Service")
        cleanService()
        instance = null
        if (isServiceRunning) sendBroadcast(Intent("com.tutpro.baresip.Restart"))
    }

    @Suppress("unused")
    @SuppressLint("UnspecifiedImmutableFlag", "DiscouragedApi", "FullScreenIntentPolicy")
    @Keep
    fun uaEvent(event: String, uap: Long, callp: Long) {

        if (!isServiceRunning) return

        val ev = event.split(",")

        if (ev[0] == "create") {

            val existing = UserAgent.ofUap(uap)
            val ua = existing ?: UserAgent(uap)

            if (Utils.uriMatch(ua.account.aor, "sip:mobile@pstn")) ua.account.isMobile = true

            if (ua.account.isMobile) {
                if (VERSION.SDK_INT < 29) {
                    Log.d(TAG, "Removing Mobile account on API < 29")
                    Api.ua_destroy(uap)
                    ua.remove()
                    return
                }
                val roleManager = getSystemService(ROLE_SERVICE) as RoleManager
                val hasDialerRole = roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
                val hasSmsRole = roleManager.isRoleHeld(RoleManager.ROLE_SMS)
                val voiceSubId = SubscriptionManager.getDefaultVoiceSubscriptionId()
                if (isSimAbsent() ||
                        voiceSubId == SubscriptionManager.INVALID_SUBSCRIPTION_ID ||
                        (!hasDialerRole && !hasSmsRole)) {
                    Log.d(TAG, "Hiding Mobile account (SIM absent or default roles disabled)")
                    Api.ua_destroy(uap)
                    ua.remove()
                    return
                }
            }

            ua.status = if (ua.account.isMobile) {
                if (Utils.isAirplaneModeOn(this))
                    R.drawable.circle_white
                else
                    circleRed.getValue(colorblind)
            }
            else if (ua.account.regint == 0)
                R.drawable.circle_white
            else
                circleYellow.getValue(colorblind)

            ua.add()

            val acc = ua.account
            if (acc.authUser != "" && acc.authPass == NO_AUTH_PASS) {
                val password = aorPasswords[acc.aor]
                if (password != null) {
                    Api.account_set_auth_pass(acc.accp, password)
                    acc.authPass = password
                }
                else
                    Api.account_set_auth_pass(acc.accp, NO_AUTH_PASS)
            }

            Log.d(TAG, "Processed uaEvent create/${acc.aor}")
            return
        }

        if (ev[0] == "sndfile dump") {
            Log.d(TAG, "Got sndfile dump ${ev[1]}")
            if (Call.inCall()) {
                if (ev[1].endsWith("enc.wav"))
                    Call.calls()[0].dumpfiles[0] = ev[1]
                else
                    Call.calls()[0].dumpfiles[1] = ev[1]
            }
            return
        }

        if (ev[0] == "recorder sessionid") {
            val sessionId = ev[1].toInt()
            if (sessionId > 0 && sessionId != recorderSessionId) {
                Log.d(TAG, "got new recorder sessionid $sessionId (was $recorderSessionId)")
                recorderSessionId = sessionId
                aec?.release()
                aec = null
                agc?.release()
                agc = null
                ns?.release()
                ns = null
                if (aecAvailable)
                    try {
                        aec = AcousticEchoCanceler.create(sessionId)
                        if (aec != null) {
                            aec!!.enabled = true
                            Log.d(TAG, "AEC is ${if (aec!!.enabled) "enabled" else "not enabled"}")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Exception creating AEC: $e")
                    }
                if (agcAvailable)
                    try {
                        agc = AutomaticGainControl.create(sessionId)
                        if (agc != null) {
                            agc!!.enabled = true
                            Log.d(TAG, "AGC is ${if (agc!!.enabled) "enabled" else "not enabled"}")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Exception creating AGC: $e")
                    }
                if (nsAvailable)
                    try {
                        ns = NoiseSuppressor.create(sessionId)
                        if (ns != null) {
                            ns!!.enabled = true
                            Log.d(TAG, "NS is ${if (ns!!.enabled) "enabled" else "failed to enable"}")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Exception creating NS: $e")
                    }
            }
            return
        }

        val ua = UserAgent.ofUap(uap)
        val aor = ua?.account?.aor

        Log.d(TAG, "got uaEvent $event/$aor/$callp")

        if (ua == null) {
            when (ev[0]) {
                "snapshot" -> {
                    val file = File(ev[2])
                    if (file.length() > 0) {
                        val fileName = ev[2].split("/").last()
                        try {
                            val bitmap = Utils.decodeSampledBitmapFromFile(file.absolutePath, 1280, 720)
                            if (bitmap != null) {
                                Utils.savePicture(this, bitmap, fileName)
                                Log.d(TAG, "Saved snapshot to $fileName")
                            }
                            else
                                Log.e(TAG, "Failed to decode snapshot from ${file.absolutePath}")
                        } catch (e: IOException) {
                            Log.e(TAG, "Failed to save snapshot to $fileName: ${e.message}")
                        }
                    }
                    file.delete()
                }
                else ->
                    Log.w(TAG, "uaEvent did not find ua $uap")
            }
            return
        }

        val call = Call.ofCallp(callp)
        if (call == null && callp != 0L &&
                !setOf("incoming call", "call incoming", "call closed").contains(ev[0])) {
            Log.w(TAG, "uaEvent '$event' did not find call $callp")
            return
        }

        var newEvent: String? = null

        for (accountIndex in uas.value.indices) {
            if (uas.value[accountIndex].account.aor == aor) {
                when (ev[0]) {

                    "registering", "unregistering" -> {
                        if (ev[0] == "unregistering") registrationRetries.remove(uap)
                        ua.updateStatus(circleYellow.getValue(colorblind))
                        updateStatusNotification()
                        if (isMainVisible) registrationUpdate.postValue(System.currentTimeMillis())
                        return
                    }

                    "registered" -> {
                        registrationRetries.remove(uap)
                        ua.updateStatus(
                            if (Api.account_regint(ua.account.accp) == 0)
                                R.drawable.circle_white
                            else
                                circleGreen.getValue(colorblind)
                        )
                        updateStatusNotification()
                        if (isMainVisible) registrationUpdate.postValue(System.currentTimeMillis())
                        if (pendingReinvite && Call.inCall()) {
                            pendingReinvite = false
                            Log.d(TAG, "Forcing call_modify after successful REGISTER_OK")
                            for (call in Call.calls()) {
                                Api.call_modify(call.callp)
                            }
                        }
                        return
                    }

                    "registering failed" -> {
                        if (Api.account_regint(ua.account.accp) > 0) {
                            val retries = registrationRetries[uap] ?: 0
                            if (retries < 1) {
                                registrationRetries[uap] = retries + 1
                                Log.d(TAG, "Registration failed for $aor, retrying in 1s...")
                                Handler(Looper.getMainLooper()).postDelayed({
                                    if (isServiceRunning && UserAgent.ofUap(uap) != null) {
                                        Log.d(TAG, "Retrying registration for $aor")
                                        updateDnsServers()
                                        Api.ua_register(uap)
                                    }
                                }, 1000)
                                return
                            }
                        }
                        registrationRetries.remove(uap)
                        ua.updateStatus(
                            if (Api.account_regint(ua.account.accp) == 0)
                                R.drawable.circle_white
                            else
                                circleRed.getValue(colorblind)
                        )
                        updateStatusNotification()
                        if (isMainVisible) registrationUpdate.postValue(System.currentTimeMillis())
                        if (Utils.isVisible()) {
                            val reason = if (ev.size > 1) {
                                if (ev[1] == "Invalid argument") // Likely due to DNS lookup failure
                                    ": DNS lookup failed"
                                else
                                    ": ${ev[1]}"
                            }
                            else
                                ""
                            toast(String.format(getString(R.string.registering_failed), aor) + reason)
                        }
                        return
                    }

                    "call outgoing" -> {
                        if (call!!.status.value == "transferring") break
                        if (speakerPhoneAuto) speakerPhone = true
                        stopMediaPlayer()
                        setCallVolume()
                        ensureCommunicationMode()
                        proximitySensing(proximitySensing)
                    }

                    "call ringing" -> {
                        playRingBack()
                        return
                    }

                    "call progress" -> {
                        if ((ev[1].toInt() and Api.SDP_RECVONLY) != 0)
                            stopMediaPlayer()
                        else
                            playRingBack()
                        return
                    }

                    "incoming call" -> {
                        if (speakerPhoneAuto) speakerPhone = true
                        val peerUri = Utils.uriUnescape(ev[1])
                        var blockedCall = false
                        val toastMsg = if (Call.isAnyCallActive(this))
                            String.format(
                                getString(R.string.call_auto_rejected),
                                Utils.friendlyUri(this, peerUri, ua.account, unique = true)
                            )
                        else if (ua.account.blockUnknown &&
                                Contact.contactName(e164Uri(peerUri, ua.account.countryCode)) ==
                                    e164Uri(peerUri, ua.account.countryCode)) {
                            blockedCall = true
                            String.format(
                                getString(R.string.call_blocked),
                                Utils.friendlyUri(this, peerUri, ua.account, unique = true)
                            )
                        }
                        else if (ua.account.blockHidden && peerUri.contains("anonymous")) {
                            blockedCall = true
                            getString(R.string.hidden_call_blocked)
                        }
                        else if (isBlocked(ua.account.aor, peerUri)) {
                            blockedCall = true
                            String.format(
                                getString(R.string.call_blocked),
                                Utils.friendlyUri(this, peerUri, ua.account, unique = true)
                            )
                        }
                        else if (!Utils.checkPermissions(this, arrayOf(RECORD_AUDIO)))
                            getString(R.string.no_calls)
                        else
                            ""
                        if (toastMsg != "") {
                            Log.d(TAG, "Auto-rejecting incoming call to $uap from $peerUri")
                            Api.sip_treply(callp, 486, "Busy Here")
                            Api.bevent_stop(ev[2].toLong())
                            toast(toastMsg)
                            if (blockedCall) {
                                if (ua.account.callHistory)
                                    Blocked(
                                        aor = ua.account.aor,
                                        peerUri = peerUri,
                                        request = "invite",
                                        timeStamp = GregorianCalendar().timeInMillis
                                    ).add()
                            }
                            else {
                                val name = "callwaiting_$toneCountry"
                                val resourceId = resources.getIdentifier(
                                    name,
                                    "raw",
                                    packageName
                                )
                                if (resourceId != 0)
                                    ensureCommunicationMode()
                                else
                                    Log.e(TAG, "Callwaiting tone $name.wav not found")
                                if (ua.account.callHistory) {
                                    CallHistory(aor, peerUri, "in").add()
                                    ua.account.missedCalls = true
                                }
                            }
                            return
                        }
                        // callp holds SIP message pointer
                        Api.ua_accept(uap, callp)
                        return
                    }

                    "call incoming" -> {
                        val peerUri = Utils.uriUnescape(ev[1])
                        Log.d(TAG, "Incoming call $uap/$callp/$peerUri")
                        if (Call.ofCallp(callp) == null) Call(callp, ua, peerUri, "in", "incoming").add()
                        val extras = Bundle()
                        extras.putLong("uap", uap)
                        extras.putLong("callp", callp)
                        extras.putString("peerUri", peerUri)
                        try {
                            tm.addNewIncomingCall(getPhoneAccountHandle(this), extras)
                        } catch (e: Exception) {
                            Log.e(TAG, "Telecom addNewIncomingCall failed: ${e.message}")
                        }
                        return
                    }

                    "remote call answered" ->
                        newEvent = "call update"

                    "remote call offered" -> {
                        val callHasVideo = ev[1] == "1"
                        val remoteHasVideo = ev[2] == "1"
                        val ldir = ev[3].toInt()
                        val rdir = if (Utils.isCameraAvailable(this))
                            ev[4].toInt()
                        else
                            ev[4].toInt() and Api.SDP_RECVONLY
                        when (ev[5]) {
                            "0", "1" -> call!!.held = true  // inactive, recvonly
                            "2", "3" -> call!!.held = false // sendonly, sendrecv
                        }
                        if (!isMainVisible || call!!.status.value != "connected")
                            return
                        if (!(callHasVideo && remoteHasVideo && ldir == 0) &&
                                (!callHasVideo && remoteHasVideo && (rdir == Api.SDP_SENDRECV) && (ldir != rdir))
                        ) {
                            postServiceEvent(
                                ServiceEvent(
                                    "call video request",
                                    arrayListOf(uap, callp, rdir), System.nanoTime()
                                )
                            )
                            return
                        }
                        newEvent = "call update"
                    }

                    "call answered" -> {
                        stopMediaPlayer()
                        ConnectionService.connections[callp]?.setActive()
                        ensureCommunicationMode()
                        Handler(Looper.getMainLooper()).post {
                            if (call != null) {
                                if (call.status.value == "incoming")
                                    call.status.value = "answered"
                                else
                                    return@post
                            }
                        }
                    }

                    "call redirect", "video call redirect" ->
                        stopMediaPlayer()

                    "call established" -> {
                        ensureCommunicationMode()
                        stopMediaPlayer()
                        Log.d(TAG, "AoR $aor call $callp established")
                        Handler(Looper.getMainLooper()).post {
                            if (call != null) {
                                call.status.value = "connected"
                                call.onhold = false
                                call.startTime = GregorianCalendar()
                                if (call.conferenceCall) Api.cmd_exec("conference")
                            }
                            updateStatusNotification()
                            proximitySensing(proximitySensing)
                            if (isMicMuted) setMicMute(true)
                        }
                        if (!isMainVisible) return
                    }

                    "call update" -> {
                        Handler(Looper.getMainLooper()).post {
                            if (call != null) {
                                val newHeldState = when (ev[1].toInt()) {
                                    Api.SDP_INACTIVE, Api.SDP_RECVONLY -> true
                                    else -> false
                                }
                                val connection = ConnectionService.connections[callp]
                                if (call.held && !newHeldState) {
                                    Log.d(TAG, "Call ${call.callp} un-held by peer.")
                                    call.onhold = false
                                    // Use a Coroutine with a small delay to let the SIP
                                    // transaction (the re-INVITE from the peer) finish
                                    // before trying to hold the other call and resume this one.
                                    CoroutineScope(Dispatchers.Main).launch {
                                        delay(100.milliseconds)
                                        call.resume()
                                    }
                                }
                                call.held = newHeldState
                                if (newHeldState) {
                                    // Peer put us on hold
                                    call.showOnHoldNotice.value = true
                                    call.callOnHold.value = true
                                    if (connection?.state != Connection.STATE_HOLDING)
                                        connection?.setOnHold()
                                }
                                else {
                                    // Peer un-held us
                                    call.showOnHoldNotice.value = false
                                    if (!call.onhold) {
                                        call.callOnHold.value = false
                                        if (connection?.state != Connection.STATE_ACTIVE)
                                            connection?.setActive()
                                    }
                                }
                                if (call.state() == Api.CALL_STATE_EARLY)
                                    if ((ev[1].toInt() and Api.SDP_RECVONLY) != 0) stopMediaPlayer()
                                if (call.status.value == "connected" && !call.held && !call.onhold) {
                                    if (call.callOnHold.value || call.showOnHoldNotice.value) {
                                        Log.d(
                                            TAG,
                                            "Safety guard: Clearing stuck hold flags for ${call.callp}"
                                        )
                                        call.callOnHold.value = false
                                        call.showOnHoldNotice.value = false
                                        connection?.setActive()
                                    }
                                }
                            }
                        }
                        if (!isMainVisible || call?.status?.value != "connected") return
                    }

                    "call verified", "call secure" -> {
                        Handler(Looper.getMainLooper()).post {
                            if (call != null) {
                                if (ev[0] == "call secure")
                                    call.security = R.color.colorTrafficYellow
                                else {
                                    call.security = R.color.colorTrafficGreen
                                    call.zid = ev[1]
                                }
                            }
                        }
                        if (!isMainVisible) return
                    }

                    "call transfer" -> {
                        if (!Utils.isVisible()) {
                            val piFlags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                            val intent = Intent(this, MainActivity::class.java)
                            intent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                            intent.putExtra("action", "transfer show")
                                .putExtra("callp", callp).putExtra("uri", ev[1])
                            val pi = PendingIntent.getActivity(
                                this,
                                TRANSFER_REQ_CODE,
                                intent,
                                piFlags
                            )
                            val nb = NotificationCompat.Builder(this, HIGH_CHANNEL_ID)
                            val target = Utils.friendlyUri(this, ev[1], ua.account, unique = true)
                            nb.setSmallIcon(R.drawable.ic_notification_call)
                                .setColor(ContextCompat.getColor(this, R.color.colorPrimary))
                                .setContentIntent(pi)
                                .setDefaults(Notification.DEFAULT_SOUND)
                                .setAutoCancel(true)
                                .setContentTitle(getString(R.string.transfer_request_to))
                                .setContentText(target)
                            val acceptIntent = Intent(this, MainActivity::class.java)
                            acceptIntent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                            acceptIntent.putExtra("action", "transfer accept")
                                .putExtra("callp", callp).putExtra("uri", ev[1])
                            val acceptPendingIntent = PendingIntent.getActivity(
                                this,
                                ACCEPT_REQ_CODE,
                                acceptIntent,
                                piFlags
                            )
                            val denyIntent = Intent(this, BaresipService::class.java)
                            denyIntent.action = "Transfer Deny"
                            denyIntent.putExtra("callp", callp)
                            val denyPendingIntent = PendingIntent.getService(
                                this,
                                DENY_REQ_CODE,
                                denyIntent,
                                piFlags
                            )
                            nb.addAction(
                                R.drawable.ic_notification_call,
                                getString(R.string.accept),
                                acceptPendingIntent
                            )
                            nb.addAction(
                                R.drawable.ic_notification_call_end,
                                getString(R.string.deny),
                                denyPendingIntent
                            )
                            nm.notify(TRANSFER_NOTIFICATION_ID, nb.build())
                            return
                        }
                    }

                    "transfer failed" -> {
                        Log.d(TAG, "AoR $aor call $callp transfer failed: ${ev[1]}")
                        stopMediaPlayer()
                        call!!.referTo = ""
                        if (Utils.isVisible()) toast("${getString(R.string.transfer_failed)}: ${ev[1].trim()}")
                        if (!isMainVisible) return
                    }

                    "call dtmf" -> {}

                    "call closed" -> {
                        Log.d(TAG, "AoR $aor call $callp is closed prm: ${ev[1]}")
                        nm.cancel(CALL_NOTIFICATION_ID)
                        val connection = ConnectionService.connections[callp]
                        if (connection != null) {
                            val cause = when {
                                ev[1].contains("200") -> DisconnectCause.LOCAL
                                ev[1].contains("486") -> DisconnectCause.BUSY
                                ev[1].contains("404") -> DisconnectCause.ERROR
                                ev[1].contains("403") || ev[1].contains("401") ->
                                    DisconnectCause.RESTRICTED
                                else -> DisconnectCause.REMOTE
                            }
                            connection.setDisconnected(DisconnectCause(cause))
                            connection.safeDestroy()
                            ConnectionService.connections.remove(callp)
                        }
                        if (call != null) {
                            call.status.value = "closed"
                            call.terminated.value = true
                            call.remove()
                            Log.d(TAG, "uaEvent: call $callp closed and removed")
                            val noMoreCalls = synchronized(calls) { !Call.inCall() }
                            stopRinging()
                            stopMediaPlayer()
                            if (noMoreCalls) {
                                pendingReinvite = false
                                proximitySensing(false)
                                abandonAudioFocus(this)
                            }
                            val newCall = call.newCall
                            if (newCall != null) {
                                newCall.onHoldCall = null
                                call.newCall = null
                            }
                            val onHoldCall = call.onHoldCall
                            if (onHoldCall != null) {
                                onHoldCall.newCall = null
                                onHoldCall.referTo = ""
                                call.onHoldCall = null
                            }
                            val isConference = call.conferenceCall
                            val hasOtherCalls = synchronized(calls) { calls.any { it.ua == ua } }
                            if (noMoreCalls) releaseAudioEffects()
                            if (isConference && !hasOtherCalls) {
                                Log.d(TAG, "Last conference call closed, scheduling mixminus unload")
                                Handler(Looper.getMainLooper()).postDelayed({
                                    val conferenceActive = synchronized(calls) {
                                        calls.any { it.conferenceCall }
                                    }
                                    if (!conferenceActive) {
                                        Log.d(TAG, "Unloading mixminus module")
                                        Api.module_unload("mixminus")
                                    }
                                }, 1000)
                            }
                            val reason = ev[1]
                            val tone = ev[2]
                            if (tone == "busy")
                                playBusy()
                            else
                                ensureCommunicationMode()
                            if (call.dir == "out")
                                call.rejected = call.startTime == null &&
                                        !reason.startsWith("408") &&
                                        !reason.startsWith("480") &&
                                        !reason.startsWith("Connection reset by")
                            val missed = call.dir == "in" && call.startTime == null && !call.rejected
                            if (ua.account.callHistory) {
                                val completedElsewhere = missed && ev[2].startsWith("SIP") &&
                                        ev[2].contains(";cause=200")
                                CoroutineScope(Dispatchers.IO).launch {
                                    val history = CallHistory(aor, call.peerUri, call.dir)
                                    history.stopTime = GregorianCalendar()
                                    history.startTime = if (completedElsewhere)
                                        history.stopTime
                                    else
                                        call.startTime
                                    history.rejected = call.rejected
                                    if (call.dumpfiles[0] != "") history.recording = call.dumpfiles
                                    history.add()
                                    if (call.startTime != null && call.dumpfiles[0] != "") {
                                        delay(500.milliseconds)
                                        val rxFile = File(call.dumpfiles[0])
                                        val txFile = File(call.dumpfiles[1])
                                        val mergedFileName = rxFile.name
                                            .replace("dump", "rec")
                                            .replace("=>", "-")
                                            .replace("sip:", "")
                                            .replace("-enc", "")
                                            .replace("*", "#")
                                            .replace(";user=phone", "")
                                        val mergedFile = File(filesPath, mergedFileName)
                                        if (Utils.mergeWavFiles(rxFile, txFile, mergedFile)) {
                                            Log.d(TAG, "Automatic merge succeeded.")
                                            history.recording = arrayOf(mergedFile.absolutePath, "")
                                            CallHistory.save()
                                            try {
                                                rxFile.delete()
                                                txFile.delete()
                                            } catch (e: Exception) {
                                                Log.w(
                                                    TAG,
                                                    "Could not delete temporary raw files after merge: ${e.message}"
                                                )
                                            }
                                        }
                                        else {
                                            Log.e(
                                                TAG,
                                                "Automatic merge failed. Storing raw file paths as fallback."
                                            )
                                            history.recording = call.dumpfiles
                                        }
                                    }
                                }
                                ua.account.missedCalls = ua.account.missedCalls || missed
                            }
                            if (missed) showMissedCallNotification(uap, call.peerUri, aor)
                        }
                        updateStatusNotification()
                        if (!Utils.isVisible()) return
                        val reason = ev[1].trim()
                        if ((reason != "") && (ua.calls().isEmpty())) {
                            if (reason[0].isDigit()) {
                                if (reason[0] != '3') toast("${getString(R.string.call_failed)}: $reason")
                            }
                            else
                                toast("${getString(R.string.call_closed)}: ${Api.call_peer_uri(callp)}: $reason")
                        }
                    }
                }
                break
            }
        }

        postServiceEvent(
            ServiceEvent(newEvent ?: event, arrayListOf(uap, callp), System.nanoTime())
        )

    }

    @Suppress("unused")
    @SuppressLint("UnspecifiedImmutableFlag")
    @Keep
    fun messageEvent(uap: Long, peerUri: String, cType: String, msg: ByteArray) {

        val ua = UserAgent.ofUap(uap)
        if (ua == null) {
            Log.w(TAG, "messageEvent did not find ua $uap")
            return
        }

        val blockedHidden = ua.account.blockHidden && peerUri.contains("anonymous")
        val blockedUnknown = ua.account.blockUnknown &&
                Contact.contactName(e164Uri(peerUri, ua.account.countryCode)) ==
                    e164Uri(peerUri, ua.account.countryCode)

        if (blockedHidden || blockedUnknown) {
            Log.d(TAG, "Auto-rejecting incoming message by $uap from $peerUri")
            Blocked(
                aor = ua.account.aor,
                peerUri = peerUri,
                request = "message",
                timeStamp = GregorianCalendar().timeInMillis
            ).add()
            toast(
                if (blockedHidden)
                    getString(R.string.hidden_message_blocked)
                else
                    String.format(
                        getString(R.string.message_blocked),
                        Utils.friendlyUri(this, peerUri, ua.account, unique = true)
                    )
            )
            return
        }

        val charsetString = Utils.paramValue(cType.replace(" ", ""), "charset")
        val charset = try {
            Charset.forName(charsetString)
        } catch (_: Exception) {
            StandardCharsets.UTF_8
        }
        val text = try {
            String(msg, charset)
        } catch (e: Exception) {
            val error = "Decoding of message failed using charset $charset from $cType: ${e.message}!"
            Log.w(TAG, error)
            error
        }

        handleIncomingMessage(uap, peerUri, text, System.currentTimeMillis())
    }

    @SuppressLint("UnspecifiedImmutableFlag")
    fun handleIncomingMessage(uap: Long, peerUri: String, text: String, timeStamp: Long, images: List<String> = emptyList()) {

        val ua = UserAgent.ofUap(uap)
        if (ua == null) {
            Log.w(TAG, "handleIncomingMessage did not find ua $uap")
            return
        }

        val aor = ua.account.aor
        val sanitizedPeerUri = peerUri.removeSuffix("/")

        val decodedText = try {
            URLDecoder.decode(text.replace("+", "%2B"), "UTF-8")
        } catch (_: Exception) {
            text
        }

        if ((ua.account.blockUnknown &&
                Contact.contactName(e164Uri(sanitizedPeerUri, ua.account.countryCode)) ==
                        e164Uri(sanitizedPeerUri, ua.account.countryCode)) ||
                (ua.account.blockHidden && sanitizedPeerUri.contains("anonymous")) ||
                    isBlocked(aor, sanitizedPeerUri)) {
            Log.d(TAG, "Auto-rejecting blocked message from $sanitizedPeerUri")
            toast(
                if (ua.account.blockHidden && sanitizedPeerUri.contains("anonymous"))
                    getString(R.string.hidden_message_blocked)
                else
                    String.format(
                        getString(R.string.message_blocked),
                        Utils.friendlyUri(this, sanitizedPeerUri, ua.account, unique = true)
                    )
            )
            Blocked(
                aor = ua.account.aor,
                peerUri = sanitizedPeerUri,
                request = "message",
                timeStamp = GregorianCalendar().timeInMillis
            ).add()
            return
        }

        // Check for duplicates
        val lastMsg = messages.lastOrNull { m -> m.aor == aor }
        if (lastMsg != null && lastMsg.timeStamp == timeStamp && lastMsg.peerUri == sanitizedPeerUri &&
                lastMsg.message == decodedText) {
            Log.d(TAG, "Omit duplicate message from $sanitizedPeerUri")
            return
        }

        Log.d(TAG, "Message event for $uap from $sanitizedPeerUri at $timeStamp")
        Message(
            aor = aor,
            peerUri = sanitizedPeerUri,
            message = decodedText,
            timeStamp = timeStamp,
            direction = MESSAGE_DOWN,
            responseCode = 0,
            responseReason = "",
            new = true,
            images = images
        ).add()
        ua.account.unreadMessages = true

        if (!Utils.isVisible()) {
            val piFlags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NEW_TASK
            intent.putExtra("action", "message show").putExtra("uap", uap).putExtra("peer", sanitizedPeerUri)
            val pi = PendingIntent.getActivity(
                this,
                MESSAGE_REQ_CODE,
                intent,
                piFlags
            )

            val sender = createPerson(this, sanitizedPeerUri, ua.account)
            val localUserPerson = Person.Builder()
                .setName(getString(R.string.you))
                .setKey(ua.account.aor)
                .build()
            val messagingStyle = MessagingStyle(localUserPerson)
                .setConversationTitle(null)
                .setGroupConversation(false)
                .addMessage(decodedText, timeStamp, sender)

            val clearIntent = Intent(this, BaresipService::class.java)
            clearIntent.action = "Clear Unread"
            clearIntent.putExtra("uap", uap).putExtra("peer", sanitizedPeerUri)
            val dpi = PendingIntent.getService(this, MESSAGE_NOTIFICATION_ID, clearIntent, piFlags)

            val nb = NotificationCompat.Builder(this, HIGH_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_message)
                .setColor(ContextCompat.getColor(this, R.color.colorPrimary))
                .setContentIntent(pi)
                .setDeleteIntent(dpi)
                .setSound(Settings.System.DEFAULT_NOTIFICATION_URI)
                .setAutoCancel(true)
                .setStyle(messagingStyle)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .addPerson(sender)

            var unreadMessages = 0
            for (notification in nm.activeNotifications)
                if (notification.id == MESSAGE_NOTIFICATION_ID) {
                    unreadMessages = notification.notification.number
                    break
                }
            nb.setNumber(unreadMessages + 1)

            val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY).setLabel(getString(R.string.reply)).build()
            val directReplyIntent = Intent(this, BaresipService::class.java)
            directReplyIntent.action = "Message Inline Reply"
            directReplyIntent.putExtra("uap", uap).putExtra("peer", sanitizedPeerUri).putExtra("time", timeStamp)
            val directReplyPendingIntent = PendingIntent.getService(
                this,
                DIRECT_REPLY_REQ_CODE,
                directReplyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            val inlineReplyAction = NotificationCompat.Action.Builder(
                R.drawable.ic_notification_reply,
                getString(R.string.reply),
                directReplyPendingIntent
            ).addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(true)
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                .setAuthenticationRequired(true)
                .build()

            val saveIntent = Intent(this, BaresipService::class.java)
            saveIntent.action = "Message Save"
            saveIntent.putExtra("uap", uap).putExtra("time", timeStamp.toString())
            val savePendingIntent = PendingIntent.getService(this, SAVE_REQ_CODE, saveIntent, piFlags)
            val saveAction = NotificationCompat.Action.Builder(
                R.drawable.ic_notification_save,
                getString(R.string.save),
                savePendingIntent
            ).setAuthenticationRequired(true)
                .build()

            val deleteIntent = Intent(this, BaresipService::class.java)
            deleteIntent.action = "Message Delete"
            deleteIntent.putExtra("uap", uap).putExtra("time", timeStamp.toString())
            val deletePendingIntent = PendingIntent.getService(this, DELETE_REQ_CODE, deleteIntent, piFlags)
            val deleteAction = NotificationCompat.Action.Builder(
                R.drawable.ic_notification_delete,
                getString(R.string.delete),
                deletePendingIntent
            ).setAuthenticationRequired(true)
                .build()

            nb.addAction(inlineReplyAction).addAction(saveAction).addAction(deleteAction)
            nm.notify(MESSAGE_NOTIFICATION_ID, nb.build())

            return
        }

        if (nm.currentInterruptionFilter <= NotificationManager.INTERRUPTION_FILTER_ALL)
            nt?.play()

        postServiceEvent(
            ServiceEvent(
                "message show",
                arrayListOf(uap, sanitizedPeerUri),
                System.nanoTime()
            )
        )
    }

    @Keep
    @Suppress("UNUSED")
    fun messageResponse(responseCode: Int, responseReason: String, time: String) {
        Log.d(TAG, "Message response '$responseCode $responseReason' at $time")
        val timeStamp = time.toLong()
        val updatedMessages = synchronized(messagesLock) {
            messages.toMutableList()
        }
        for ([index, message] in updatedMessages.withIndex().reversed()) {
            if (message.timeStamp == timeStamp) {
                val newDirection = if (responseCode < 300) MESSAGE_UP else MESSAGE_UP_FAIL
                val newResponseCode = if (responseCode >= 300) responseCode else message.responseCode
                val newResponseReason = if (responseCode >= 300) responseReason else message.responseReason

                val newMessage = Message(
                    message.aor,
                    message.peerUri,
                    message.message,
                    message.timeStamp,
                    newDirection,
                    newResponseCode,
                    newResponseReason,
                    message.new,
                    message.images
                )
                updatedMessages[index] = newMessage
                synchronized(messagesLock) {
                    messages = updatedMessages.toList()
                }
                Message.save()
                messageUpdate.postValue(System.currentTimeMillis())
                break
            }
            else if (message.timeStamp < timeStamp - 60000)
                break
        }
    }

    private var audioModeChangedListener: AudioManager.OnModeChangedListener? = null

    fun runCall(uap: Long, uriText: String, conferenceCall: Boolean, videoCall: Boolean, onHoldCallp: Long) {

        val uri = Utils.uriUnescape(uriText)

        val ua = UserAgent.ofUap(uap)
        if (ua != null && ua.account.isMobile) {
            val user = Utils.uriUnescape(Utils.uriUserPart(uri))
            if (user == "*#06#") {
                val imei = getDeviceId(this)
                postServiceEvent(ServiceEvent("imei", arrayListOf(uap, user, imei), System.nanoTime()))
                return
            }
            if (Utils.isUssd(uri)) {
                sendUssd(user)
                return
            }
        }

        fun executeCall() {
            val handler = Handler(Looper.getMainLooper())
            handler.postDelayed({
                val ua = UserAgent.ofUap(uap)
                if (ua != null) {
                    if (conferenceCall && ua.calls().isEmpty()) Api.module_load("mixminus")
                    val videoDir = if (videoCall) {
                        if (Utils.isCameraAvailable(applicationContext))
                            Api.SDP_SENDRECV
                        else
                            Api.SDP_RECVONLY
                    }
                    else
                        Api.SDP_INACTIVE
                    val callp = ua.callAlloc(0L, Api.VIDMODE_ON)
                    if (callp != 0L) {
                        ConnectionService.promoteOutgoingConnection(callp)
                        val onHoldCall = Call.ofCallp(onHoldCallp)
                        val call = Call(callp, ua, uri, "out", "outgoing")
                        call.onHoldCall = onHoldCall
                        call.conferenceCall = conferenceCall
                        call.videoCall = videoCall
                        call.setMediaDirection(Api.SDP_SENDRECV, videoDir)
                        call.add()
                        updateStatusNotification()
                        if (onHoldCall != null) {
                            onHoldCall.newCall = call
                            onHoldCall.conferenceCall = true
                        }
                        if (!call.connect(uri)) {
                            Log.w(TAG, "call_connect $callp failed")
                            ConnectionService.onCallClosed(callp)
                            call.remove()
                            call.destroy()
                            updateStatusNotification()
                        }
                    }
                    else
                        ConnectionService.pendingOutgoingConnection?.let {
                            it.setDisconnected(DisconnectCause(DisconnectCause.ERROR))
                            it.destroy()
                            ConnectionService.pendingOutgoingConnection = null
                        }
                }
            }, audioDelay)
        }

        if (Call.hasTelecomCall()) executeCall()
        else if (VERSION.SDK_INT < 31) {
            Log.d(TAG, "Setting audio mode to MODE_IN_COMMUNICATION")
            am.mode = MODE_IN_COMMUNICATION
            executeCall()
        }
        else {
            val isAnyCallMode = am.mode == MODE_IN_COMMUNICATION || am.mode == MODE_IN_CALL
            if (isAnyCallMode) {
                Log.d(TAG, "Audio mode already in a call mode (${am.mode})")
                executeCall()
            }
            else {
                audioModeChangedListener = AudioManager.OnModeChangedListener { mode ->
                    if (mode == MODE_IN_COMMUNICATION || mode == MODE_IN_CALL) {
                        Log.d(TAG, "Audio mode changed to $mode")
                        audioModeChangedListener?.let {
                            am.removeOnModeChangedListener(it)
                            audioModeChangedListener = null
                        }
                        executeCall()
                    }
                }
                am.addOnModeChangedListener(mainExecutor, audioModeChangedListener!!)
                Log.d(TAG, "Setting audio mode to MODE_IN_COMMUNICATION (waiting for callback)")
                am.mode = MODE_IN_COMMUNICATION
            }
        }
    }

    @Suppress("unused")
    @Keep
    fun started() {
        Log.d(TAG, "Received 'started' from baresip")

        Handler(Looper.getMainLooper()).post {
            isNativeReady = true
            updateDnsServers()
            addMobileUserAgent()
            Account.saveAccounts()
            CallHistory.save()
            Message.save()
            Blocked.save()
            BlockRule.save()
            if (VERSION.SDK_INT >= 29) updateMobileStatus()

            val mobileUa = uas.value.find { it.account.isMobile }
            if (mobileUa != null)
                synchronized(pendingMessages) {
                    for ((sender, body, time, images) in pendingMessages)
                        handleIncomingMessage(mobileUa.uap, sender, body, time, images)
                    pendingMessages.clear()
                }

            // Process any calls that arrived while baresip is starting
            pendingCallIntent?.let { intent ->
                val callUap = intent.getLongExtra("uap", 0L)
                val uri = intent.getStringExtra("uri")
                val conferenceCall = intent.getBooleanExtra("conferenceCall", false)
                val videoCall = intent.getBooleanExtra("videoCall", false)
                val onHoldCallp = intent.getLongExtra("onHoldCallp", 0L)
                pendingCallIntent = null
                if (uri != null && ConnectionService.pendingOutgoingConnection != null) {
                    val resolvedUap = if (callUap != 0L) callUap else uas.value.firstOrNull()?.uap ?: 0L
                    Log.d(TAG, "Processing pending outgoing call to $uri with uap=$resolvedUap")
                    if (!requestAudioFocus(this))
                        toast(getString(R.string.audio_focus_denied))
                    else
                        runCall(resolvedUap, uri, conferenceCall, videoCall, onHoldCallp)
                }
            }

            InCallService.instance?.let { inCallService ->
                for (call in inCallService.calls) {
                    val aor = call.details.intentExtras?.getString("aor")
                    if (Call.ofCallp(call.hashCode().toLong()) == null) {
                        Log.d(TAG, "Processing pending external call ${call.hashCode()}")
                        handleExternalCall(call, aor)
                    }
                }
            }
        }

        registerTelephony()
        Api.net_debug()
        postServiceEvent(ServiceEvent("started", arrayListOf(callActionUri, callActionType), System.nanoTime()))
        callActionUri = ""
        callActionType = ""
        Log.d(TAG, "Battery optimizations are ignored: " +
                "${pm.isIgnoringBatteryOptimizations(packageName)}")
        Log.d(TAG, "Partial wake lock/wifi lock is held: " +
                "${partialWakeLock.isHeld}/${wifiLock.isHeld}")
        updateStatusNotification()
    }

    fun registerTelephony() {
        if (VERSION.SDK_INT >= 31 && !telephonyCallbackRegistered)
            try {
                telephonyManager.registerTelephonyCallback(mainExecutor, telephonyCallback)
                telephonyCallbackRegistered = true
                Log.d(TAG, "Registered TelephonyCallback")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to register TelephonyCallback: ${e.message}")
            }
        else if (!telephonyCallbackRegistered) {
            @Suppress("DEPRECATION")
            telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_SERVICE_STATE)
            telephonyCallbackRegistered = true
            Log.d(TAG, "Registered PhoneStateListener")
        }
    }

    @Suppress("unused")
    @Keep
    fun stopped(error: String) {
        Log.d(TAG, "Received 'stopped' from baresip with start error '$error'")
        isNativeReady = false
        quitTimer.cancel()
        cleanService()
        isServiceRunning = false
        postServiceEvent(ServiceEvent("stopped", arrayListOf(error), System.nanoTime()))
        stopSelf()
    }

    private fun createNotificationChannels() {
        nm.deleteNotificationChannel("com.tutpro.baresip.plus.low")
        val lowChannel = NotificationChannel(
            LOW_CHANNEL_ID, "No sound, no vibrate",
            NotificationManager.IMPORTANCE_LOW
        )
        lowChannel.description = "Background status notifications"
        lowChannel.enableVibration(false)
        lowChannel.setShowBadge(false)
        lowChannel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        nm.createNotificationChannel(lowChannel)
        val ringAttributes = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .build()
        val highChannel = NotificationChannel(
            HIGH_CHANNEL_ID,
            "Sound, vibrate, and peek",
            NotificationManager.IMPORTANCE_HIGH
        )
        highChannel.description = "Incoming calls and important alerts"
        highChannel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        highChannel.enableVibration(true)
        highChannel.setShowBadge(true)
        highChannel.setSound(Settings.System.DEFAULT_NOTIFICATION_URI, ringAttributes)
        nm.createNotificationChannel(highChannel)
        val mediumChannel = NotificationChannel(
            MEDIUM_CHANNEL_ID,
            "Sound only",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        mediumChannel.description = "Incoming messages"
        mediumChannel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        mediumChannel.enableVibration(false)
        mediumChannel.setShowBadge(true)
        mediumChannel.setSound(Settings.System.DEFAULT_NOTIFICATION_URI, ringAttributes)
        nm.createNotificationChannel(mediumChannel)
    }

    private fun buildStatusNotification(): Notification {
        if (VERSION.SDK_INT >= 31)
            snb.foregroundServiceBehavior = Notification.FOREGROUND_SERVICE_IMMEDIATE
        snb.setOngoing(true)
        val notification = snb.build()
        notification.flags = notification.flags or Notification.FLAG_NO_CLEAR or
                Notification.FLAG_ONGOING_EVENT
        return notification
    }

    @SuppressLint("UnspecifiedImmutableFlag")
    private fun showStatusNotification() {
        val intent = Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
        val pi = PendingIntent.getActivity(
            this,
            STATUS_REQ_CODE,
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )
        val deleteIntent = Intent(this, BaresipService::class.java)
            .setAction("Notification Dismissed")
        val dpi = PendingIntent.getService(
            this,
            STATUS_REQ_CODE,
            deleteIntent,
            PendingIntent.FLAG_IMMUTABLE
        )
        val notificationLayout = createStatusNotificationLayout()
        snb.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSmallIcon(R.drawable.ic_notification_b)
            .setContentIntent(pi)
            .setDeleteIntent(dpi)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(notificationLayout)

        val notification = buildStatusNotification()
        try {
            if (VERSION.SDK_INT >= 29)
                startForeground(STATUS_NOTIFICATION_ID, notification, foregroundServiceType())
            else
                startForeground(STATUS_NOTIFICATION_ID, notification)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start foreground service: ${e.message}")
            // Fallback to standard notification if background start is denied
            nm.notify(STATUS_NOTIFICATION_ID, notification)
            if (!isStartReceived && !isServiceRunning)
                stopSelf()
        }
    }

    private fun createStatusNotificationLayout(): RemoteViews {
        val notificationLayout = RemoteViews(packageName, R.layout.status_notification)
        val currentUas = uas.value
        for (i in 0..4) {
            val resId = when (i) {
                0 -> R.id.status0
                1 -> R.id.status1
                2 -> R.id.status2
                3 -> R.id.status3
                else -> R.id.status4
            }
            if (i < currentUas.size) {
                val icon = if (currentUas[i].status != 0) currentUas[i].status else R.drawable.circle_white
                notificationLayout.setImageViewResource(resId, icon)
                notificationLayout.setViewVisibility(resId, View.VISIBLE)
            }
            else {
                notificationLayout.setImageViewResource(resId, R.drawable.circle_white)
                notificationLayout.setViewVisibility(resId, View.INVISIBLE)
            }
        }
        if (currentUas.size > 5)
            notificationLayout.setViewVisibility(R.id.etc, View.VISIBLE)
        else
            notificationLayout.setViewVisibility(R.id.etc, View.INVISIBLE)

        return notificationLayout
    }

    fun updateStatusNotification() {

        val performUpdate = {
            val incomingCall = synchronized(calls) {
                calls.find {
                    it.status.value == "incoming" && !it.terminated.value
                }
            }
            if (incomingCall != null && !Utils.isVisible())
                showIncomingCallNotification(incomingCall)
            else {
                val activeCall = synchronized(calls) {
                    calls.find {
                        (it.status.value == "connected" || it.status.value == "outgoing"
                                || it.status.value == "answered") && !it.terminated.value
                    }
                }

                val targetId = if (activeCall != null) CALL_NOTIFICATION_ID else STATUS_NOTIFICATION_ID
                val builder = NotificationCompat.Builder(this, LOW_CHANNEL_ID)
                val intent = Intent(this, MainActivity::class.java)
                    .setAction(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)

                val pi = PendingIntent.getActivity(
                    this,
                    STATUS_REQ_CODE,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE
                )
                val deleteIntent = Intent(this, BaresipService::class.java).setAction("Notification Dismissed")
                val dpi = PendingIntent.getService(
                    this,
                    STATUS_REQ_CODE,
                    deleteIntent,
                    PendingIntent.FLAG_IMMUTABLE
                )

                builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setSmallIcon(R.drawable.ic_notification_b)
                    .setContentIntent(pi)
                    .setDeleteIntent(dpi)
                    .setOngoing(true)

                if (activeCall != null) {
                    val peerUri = activeCall.peerUri
                    val caller = Utils.friendlyUri(this, peerUri, activeCall.ua.account, unique = true)
                    val person = Person.Builder().setName(caller).build()

                    val hangupIntent = Intent(this, BaresipService::class.java)
                    hangupIntent.action = "Call Hangup"
                    hangupIntent.putExtra("callp", activeCall.callp)
                    val hpi = PendingIntent.getService(
                        this,
                        REJECT_REQ_CODE,
                        hangupIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    builder.setStyle(NotificationCompat.CallStyle.forOngoingCall(person, hpi))
                        .setCategory(Notification.CATEGORY_CALL)
                        .setPriority(NotificationCompat.PRIORITY_LOW)
                        .setWhen(activeCall.startTime?.timeInMillis ?: System.currentTimeMillis())
                        .setUsesChronometer(true)
                        .setContentText(
                            if (activeCall.onhold)
                                getString(R.string.call_is_on_hold)
                            else
                                when (activeCall.status.value) {
                                    "outgoing", "incoming" -> getString(R.string.call_is_ringing)
                                    "connected", "answered" -> getString(R.string.call_is_connected)
                                    else -> getString(R.string.call)
                                }
                        )
                }
                else {
                    val notificationLayout = createStatusNotificationLayout()
                    builder.setStyle(null)
                    builder.setStyle(NotificationCompat.DecoratedCustomViewStyle())
                        .setCategory(Notification.CATEGORY_SERVICE)
                        .setPriority(NotificationCompat.PRIORITY_MIN)
                        .setWhen(0)
                        .setShowWhen(false)
                        .setUsesChronometer(false)
                        .setContentTitle(getString(R.string.app_name_plus))
                        .setContentText("")
                        .setCustomContentView(notificationLayout)
                }

                if (VERSION.SDK_INT >= 31)
                    builder.foregroundServiceBehavior = Notification.FOREGROUND_SERVICE_IMMEDIATE

                builder.setOngoing(true)
                val notification = builder.build()
                notification.flags =
                    notification.flags or Notification.FLAG_NO_CLEAR or Notification.FLAG_ONGOING_EVENT

                try {
                    val fgsType = foregroundServiceType(activeCall)
                    if (VERSION.SDK_INT >= 29)
                        startForeground(targetId, notification, fgsType)
                    else
                        startForeground(targetId, notification)

                    if (activeCall == null)
                        nm.cancel(CALL_NOTIFICATION_ID)
                    else
                        nm.cancel(STATUS_NOTIFICATION_ID)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to update notification: ${e.message}")
                    nm.notify(targetId, notification)
                    if (!isStartReceived && !isServiceRunning) {
                        stopSelf()
                    }
                }
            }
        }

        if (Looper.myLooper() == Looper.getMainLooper())
            performUpdate()
        else
            Handler(Looper.getMainLooper()).post {
                performUpdate()
            }
    }

    private fun foregroundServiceType(activeCall: Call? = null): Int {
        var type = 0
        if (VERSION.SDK_INT >= 29) {
            if (activeCall != null) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
                if (VERSION.SDK_INT >= 30) {
                    if (ContextCompat.checkSelfPermission(this, RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                        type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    if (ContextCompat.checkSelfPermission(this, CAMERA) == PackageManager.PERMISSION_GRANTED)
                        type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                }
            }
        }
        if (VERSION.SDK_INT >= 34) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        return type
    }

    @SuppressLint("WakelockTimeout")
    private fun updatePartialWakeLock() {
        // Hold the wake lock as long as the service is active to ensure
        // native SIP timers (registration, keep-alives) continue to run.
        try {
            if (!partialWakeLock.isHeld) {
                Log.i(TAG, "Acquiring Partial Wake Lock")
                partialWakeLock.acquire()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error managing partialWakeLock: ${e.message}")
        }
    }

    fun handleExternalCall(telecomCall: android.telecom.Call, preferredAor: String? = null) {
        val rawUri = telecomCall.details.handle?.toString() ?: getString(R.string.unknown)
        val uri = Utils.uriUnescape(rawUri)

        if (uas.value.isEmpty()) {
            Log.e(TAG, "No User Agents available to handle external call")
            return
        }

        val ua = preferredAor?.let { UserAgent.ofAor(it) }
            ?: uas.value.find { it.account.isMobile }
            ?: uas.value[0]

        val telecomState = if (VERSION.SDK_INT >= 31)
            telecomCall.details.state
        else
            @Suppress("DEPRECATION") telecomCall.state

        val isIncoming = telecomState == android.telecom.Call.STATE_RINGING
        Log.d(TAG, "Handling external call " +
                "${if (isIncoming) "from" else "to"} $uri (preferredAor=$preferredAor)")

        val initialStatus = when (telecomState) {
            android.telecom.Call.STATE_RINGING -> "incoming"
            android.telecom.Call.STATE_DIALING, android.telecom.Call.STATE_CONNECTING -> "outgoing"
            else -> "connected"
        }

        if (isIncoming) {
            if (Call.isAnyCallActive(this)) {
                Log.d(TAG, "Auto-rejecting incoming PSTN call while another call is active")
                telecomCall.disconnect()
                toast(
                    String.format(getString(R.string.call_auto_rejected),
                        Utils.friendlyUri(this, uri, ua.account, unique = true))
                )
                if (ua.account.callHistory) {
                    CallHistory(ua.account.aor, uri, "in").add()
                    ua.account.missedCalls = true
                }
                return
            }
            val e164Uri = e164Uri(uri, ua.account.countryCode)
            val presentation = telecomCall.details.handlePresentation
            if (ua.account.blockHidden &&
                    (presentation == TelecomManager.PRESENTATION_RESTRICTED ||
                        presentation == TelecomManager.PRESENTATION_UNKNOWN)) {
                Log.d(TAG, "Auto-rejecting incoming PSTN hidden call")
                telecomCall.disconnect()
                toast(getString(R.string.hidden_call_blocked))
                if (ua.account.callHistory)
                    Blocked(
                        aor = ua.account.aor,
                        peerUri = uri,
                        request = "invite",
                        timeStamp = GregorianCalendar().timeInMillis
                    ).add()
                return
            }
            if (ua.account.blockUnknown && Contact.contactName(e164Uri) == e164Uri) {
                Log.d(TAG, "Auto-rejecting incoming PSTN call from $uri")
                telecomCall.disconnect()
                toast(
                    String.format(getString(R.string.call_blocked),
                    Utils.friendlyUri(this, uri, ua.account, unique = true))
                )
                if (ua.account.callHistory)
                    Blocked(
                        aor = ua.account.aor,
                        peerUri = uri,
                        request = "invite",
                        timeStamp = GregorianCalendar().timeInMillis
                    ).add()
                return
            }
            if (isBlocked(ua.account.aor, uri)) {
                Log.d(TAG, "Auto-rejecting incoming PSTN call from $uri by block rule")
                telecomCall.disconnect()
                toast(
                    String.format(getString(R.string.call_blocked),
                        Utils.friendlyUri(this, uri, ua.account, unique = true))
                )
                if (ua.account.callHistory)
                    Blocked(
                        aor = ua.account.aor,
                        peerUri = uri,
                        request = "invite",
                        timeStamp = GregorianCalendar().timeInMillis
                    ).add()
                return
            }
        }

        val call = Call.ExternalCall(
            telecomCall = telecomCall,
            ua = ua,
            peerUri = uri,
            dir = if (telecomState == android.telecom.Call.STATE_RINGING) "in" else "out",
            initialStatus = initialStatus
        )

        telecomCall.registerCallback(object : android.telecom.Call.Callback() {
            override fun onStateChanged(call: android.telecom.Call, state: Int) {
                super.onStateChanged(call, state)
                val newStatus = when (state) {
                    android.telecom.Call.STATE_RINGING ->
                        "incoming"
                    android.telecom.Call.STATE_DIALING, android.telecom.Call.STATE_CONNECTING ->
                        "outgoing"
                    android.telecom.Call.STATE_ACTIVE ->
                        "connected"
                    android.telecom.Call.STATE_DISCONNECTED, android.telecom.Call.STATE_DISCONNECTING ->
                        "closed"
                    android.telecom.Call.STATE_HOLDING -> {
                        calls.find { it.callp == call.hashCode().toLong() }?.onhold = true
                        "connected"
                    }
                    else -> "connected"
                }
                calls.find { it.callp == call.hashCode().toLong() }?.let {
                    if (it.status.value != newStatus) {
                        it.status.value = newStatus
                        if (newStatus == "connected") {
                            it.startTime = GregorianCalendar()
                            nm.cancel(CALL_NOTIFICATION_ID)
                            updateStatusNotification()
                        }
                        postServiceEvent(ServiceEvent(
                            "call update",
                            arrayListOf(it.ua.uap, it.callp),
                            System.nanoTime())
                        )
                        if (newStatus == "closed") handleExternalCallRemoved(call)
                    }
                }
            }
        })

        synchronized(calls) {
            calls.add(call)
        }
        setCallVolume()
        ensureCommunicationMode()

        if (isIncoming) {
            handleIncomingCall(call)
            if (ua.account.answerMode == Api.ANSWERMODE_AUTO) {
                Log.d(TAG, "Auto-answering external call ${call.callp}")
                Handler(Looper.getMainLooper()).postDelayed({
                    call.answer()
                }, 2000)
            }
        }
        else
            postServiceEvent(ServiceEvent(
                "call outgoing",
                arrayListOf(ua.uap, call.callp),
                System.nanoTime())
            )
    }

    fun handleExternalCallRemoved(telecomCall: android.telecom.Call) {
        val callp = telecomCall.hashCode().toLong()
        nm.cancel(CALL_NOTIFICATION_ID)
        val call = calls.find { it.callp == callp }
        if (call != null) {
            val uap = call.ua.uap
            val peerUri = call.peerUri
            val isMobile = call.ua.account.isMobile
            stopRinging()
            stopMediaPlayer()
            if (call.ua.account.callHistory) {
                val history = CallHistory(call.ua.account.aor, call.peerUri, call.dir)
                history.stopTime = GregorianCalendar()
                history.startTime = call.startTime
                history.rejected = call.rejected
                history.add()
                if (call.dir == "in" && call.startTime == null && !call.rejected) {
                    call.ua.account.missedCalls = true
                    showMissedCallNotification(uap, call.peerUri, call.ua.account.aor)
                }
            }
            synchronized(calls) { calls.remove(call) }
            postServiceEvent(ServiceEvent("call closed", arrayListOf(uap, callp), System.nanoTime()))
            if (isMobile)
                deleteSystemCallLog(peerUri)
        }
        if (!Call.inCall()) {
            proximitySensing(false)
            stopMediaPlayer()
            ensureCommunicationMode()
        }
        updateStatusNotification()
        messageUpdate.postValue(System.currentTimeMillis())
    }

    private fun deleteSystemCallLog(peerUri: String) {
        if (!Utils.checkPermissions(this, arrayOf(Manifest.permission.WRITE_CALL_LOG))) {
            Log.d(TAG, "No WRITE_CALL_LOG permission to delete system call log")
            return
        }

        val rawNumber = peerUri.removePrefix("tel:").removePrefix("sip:").split("@")[0].replace("%23", "#")
        val number = Utils.uriUnescape(rawNumber).trim()
        if (number.isEmpty()) return

        val handler = Handler(Looper.getMainLooper())
        val delays = listOf(2000L, 4000L, 7000L)
        for (delay in delays)
            handler.postDelayed({
                try {
                    val cutoffTime = System.currentTimeMillis() - 1800000 // 30 minutes
                    val e164Number = e164Uri(number, "")
                    val selection = "${CallLog.Calls.DATE} >= ? AND (${CallLog.Calls.NUMBER} = ? OR ${CallLog.Calls.NUMBER} = ? OR ${CallLog.Calls.NUMBER} LIKE ?)"
                    val selectionArgs = arrayOf(cutoffTime.toString(), number, e164Number, "%$number%")
                    val deleted = contentResolver.delete(
                        CallLog.Calls.CONTENT_URI,
                        selection,
                        selectionArgs
                    )
                    Log.d(TAG, "Deleted $deleted system call log entry/entries for $number (delay: $delay)")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to delete system call log for $number: $e")
                }
            }, delay)
    }

    fun addMobileUserAgent() {
        if (VERSION.SDK_INT >= 29) {

            val voiceSubId = SubscriptionManager.getDefaultVoiceSubscriptionId()
            val roleManager = getSystemService(ROLE_SERVICE) as RoleManager
            val hasDialerRole = roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
            val hasSmsRole = roleManager.isRoleHeld(RoleManager.ROLE_SMS)
            mobileNumber = Utils.getLine1Number(this, voiceSubId) ?: ""
            val existingMobileUa = uas.value.find {
                it.account.isMobile || Utils.uriMatch(it.account.aor, "sip:mobile@pstn")
            }

            val isSimReady = !isSimAbsent() && voiceSubId != SubscriptionManager.INVALID_SUBSCRIPTION_ID
            val hasRole = hasDialerRole || hasSmsRole

            if (!isSimReady || !hasRole) {
                if (existingMobileUa != null) {
                    Log.d(TAG, "Hiding Mobile account (SIM absent/not ready or default roles disabled)")
                    if (existingMobileUa.uap != 0L) Api.ua_destroy(existingMobileUa.uap)
                    existingMobileUa.remove()
                    updateStatusNotification()
                    if (isMainVisible)
                        registrationUpdate.postValue(System.currentTimeMillis())
                }
                return
            }

            val mobileAor = "sip:mobile@pstn"

            val isAirplaneModeOn = Utils.isAirplaneModeOn(this)
            val status = if (existingMobileUa?.status == circleGreen.getValue(colorblind))
                circleGreen.getValue(colorblind)
            else if (isAirplaneModeOn)
                R.drawable.circle_white
            else
                circleRed.getValue(colorblind)

            if (existingMobileUa != null) {
                if (existingMobileUa.status != status) {
                    Log.d(TAG, "Updating existing Mobile UA status to $status")
                    existingMobileUa.updateStatus(status)
                    updateStatusNotification()
                    if (isMainVisible)
                        registrationUpdate.postValue(System.currentTimeMillis())
                }
                if (hasDialerRole)
                    CallHistory.copyFromSystemCallLog(this, mobileAor)
                return
            }

            val accountsFile = File("$filesPath/accounts")
            var savedMobileLine: String? = null
            var savedMobileIndex = -1
            if (accountsFile.exists())
                try {
                    val savedLines = accountsFile.readLines().filter { it.isNotBlank() }
                    savedMobileIndex = savedLines.indexOfFirst {
                        it.contains("sip:mobile@pstn") || it.contains("is_mobile=yes")
                    }
                    if (savedMobileIndex != -1)
                        savedMobileLine = savedLines[savedMobileIndex]
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to read accounts file: $e")
                }

            if (savedMobileLine != null) {
                Log.d(TAG, "Restoring Mobile account from saved config: $savedMobileLine")
                val uap = Api.ua_alloc(savedMobileLine)
                if (uap != 0L) {
                    val mobileUa = UserAgent(uap)
                    mobileUa.account.isMobile = true
                    mobileUa.status = status
                    mobileUa.add()
                    UserAgent.ofUap(uap)?.moveTo(savedMobileIndex)
                    registerTelephony()
                    updateStatusNotification()
                    if (hasDialerRole)
                        CallHistory.copyFromSystemCallLog(this, mobileAor)
                    return
                }
            }

            Log.d(TAG, "Injecting new virtual Mobile account: $mobileAor")
            val account = Account(0L, mobileAor)
            account.isMobile = true
            account.nickName = "Mobile"
            account.regint = 0
            account.telProvider = ""
            val mobileUa = UserAgent(0L, account)
            mobileUa.status = status

            mobileUa.add()

            registerTelephony()
            if (isNativeReady) Account.saveAccounts()
            CallHistory.save()
            Message.save()
            updateStatusNotification()
            if (hasDialerRole)
                CallHistory.copyFromSystemCallLog(this, mobileAor)
        }
    }

    @SuppressLint("HardwareIds", "MissingPermission")
    private fun getDeviceId(context: Context): String {
        val tm = context.getSystemService(TELEPHONY_SERVICE) as TelephonyManager
        return try {
            tm.imei ?: tm.meid ?: "N/A"
        } catch (_: SecurityException) {
            getString(R.string.permission_denied)
        }
    }

    private fun toast(message: String, length: Int = Toast.LENGTH_SHORT) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(this, message, length).show() }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun updateMobileStatus(newStatus: Int? = null) {
        val roleManager = getSystemService(ROLE_SERVICE) as RoleManager
        val hasDialerRole = roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
        val hasSmsRole = roleManager.isRoleHeld(RoleManager.ROLE_SMS)
        val hasRole = hasDialerRole || hasSmsRole
        val isSimReady = isSimReady()
        val voiceSubId = SubscriptionManager.getDefaultVoiceSubscriptionId()
        val mobileUa = uas.value.find { it.account.isMobile }

        if (mobileUa == null || !isSimReady ||
                voiceSubId == SubscriptionManager.INVALID_SUBSCRIPTION_ID ||
                !hasRole) {
            addMobileUserAgent()
            return
        }

        mobileUa.let { ua ->
            val isAirplaneModeOn = Utils.isAirplaneModeOn(this)
            val status = newStatus ?: if (isAirplaneModeOn)
                R.drawable.circle_white
            else if (previousMobileServiceState == ServiceState.STATE_IN_SERVICE)
                circleGreen.getValue(colorblind)
            else
                circleRed.getValue(colorblind)

            if (ua.status != status) {
                Log.d(TAG, "Updating Mobile status to $status")
                ua.updateStatus(status)
                updateStatusNotification()
                if (isMainVisible) registrationUpdate.postValue(System.currentTimeMillis())
            }
        }
    }

    private fun updateMobileStatusFromServiceState(state: Int) {
        if (state == previousMobileServiceState) return
        previousMobileServiceState = state
        if (VERSION.SDK_INT >= 29) {
            val isAirplaneModeOn = Utils.isAirplaneModeOn(this)
            val isSimReady = isSimReady()
            val roleManager = getSystemService(ROLE_SERVICE) as RoleManager
            val isDefaultDialer = roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
            val hasSmsRole = roleManager.isRoleHeld(RoleManager.ROLE_SMS)
            val hasRole = isDefaultDialer || hasSmsRole
            val voiceCapable = if (VERSION.SDK_INT >= 35)
                telephonyManager.isDeviceVoiceCapable
            else
                telephonyManager.isVoiceCapable
            val isVoiceCapable = !isDefaultDialer || voiceCapable
            val voiceSubId = SubscriptionManager.getDefaultVoiceSubscriptionId()
            val status = if (state == ServiceState.STATE_IN_SERVICE && isSimReady &&
                    hasRole && isVoiceCapable &&
                    voiceSubId != SubscriptionManager.INVALID_SUBSCRIPTION_ID)
                circleGreen.getValue(colorblind)
            else if (!hasRole || isAirplaneModeOn || !isSimReady ||
                    !isVoiceCapable || voiceSubId == SubscriptionManager.INVALID_SUBSCRIPTION_ID)
                R.drawable.circle_white
            else
                circleRed.getValue(colorblind)
            Log.d(TAG, "Mobile service state changed: $state, updating status to $status (Airplane=$isAirplaneModeOn)")
            updateMobileStatus(status)
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendUssd(ussdCode: String) {
        val uap = uas.value.find { it.account.isMobile }?.uap ?: 0L
        val cleanCode = Utils.uriUnescape(ussdCode)
        val voiceSubId = SubscriptionManager.getDefaultVoiceSubscriptionId()
        val telephonyManager = getSystemService(TELEPHONY_SERVICE) as TelephonyManager
        val tm = if (voiceSubId != SubscriptionManager.INVALID_SUBSCRIPTION_ID)
            telephonyManager.createForSubscriptionId(voiceSubId)
        else
            telephonyManager
        try {
            tm.sendUssdRequest(cleanCode, object : TelephonyManager.UssdResponseCallback() {
                override fun onReceiveUssdResponse(
                    telephonyManager: TelephonyManager,
                    request: String,
                    response: CharSequence
                ) {
                    super.onReceiveUssdResponse(telephonyManager, request, response)
                    Log.d(TAG, "USSD response for $request: $response")
                    postServiceEvent(ServiceEvent("ussd response", arrayListOf(uap, request, response.toString()), System.nanoTime()))
                }

                override fun onReceiveUssdResponseFailed(
                    telephonyManager: TelephonyManager,
                    request: String,
                    failureCode: Int
                ) {
                    super.onReceiveUssdResponseFailed(telephonyManager, request, failureCode)
                    Log.d(TAG, "USSD response for $request failed with code $failureCode, placing Telecom PSTN call fallback")
                    placePstnCall(cleanCode)
                }
            }, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            Log.e(TAG, "Exception sending USSD request: ${e.message}, placing Telecom PSTN call fallback")
            placePstnCall(cleanCode)
        }
    }

    @SuppressLint("MissingPermission")
    private fun placePstnCall(ussdCode: String) {
        val uap = uas.value.find { it.account.isMobile }?.uap ?: 0L
        val telecomManager = getSystemService(TELECOM_SERVICE) as TelecomManager
        val phoneAccountHandle = if (VERSION.SDK_INT >= 29) Utils.pstnAccountHandle(this) else null
        val extras = Bundle().apply {
            if (phoneAccountHandle != null) {
                putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
            }
        }
        val telecomUri = Uri.fromParts("tel", ussdCode, null)
        try {
            Log.i(TAG, "Placing Telecom PSTN call for USSD code $telecomUri")
            postServiceEvent(ServiceEvent("ussd response", arrayListOf(uap, ussdCode, ""), System.nanoTime()))
            telecomManager.placeCall(telecomUri, extras)
        } catch (e: Exception) {
            Log.e(TAG, "Fallback placeCall failed: ${e.message}")
            val error = getString(R.string.ussd_failed)
            postServiceEvent(ServiceEvent("ussd fail", arrayListOf(uap, ussdCode, error), System.nanoTime()))
        }
    }

    @SuppressLint("FullScreenIntentPolicy")
    fun handleIncomingCall(call: Call) {
        val ua = call.ua
        val peerUri = call.peerUri
        val callp = call.callp

        val callerNumber = Utils.uriUserPart(peerUri)
        if (call !is Call.ExternalCall && shouldStartRinging(callerNumber)) startRinging(ua.account.ringtoneUri)

        if (!Utils.isVisible())
            showIncomingCallNotification(call)
        else
            updateStatusNotification()

        postServiceEvent(ServiceEvent(
            "call incoming",
            arrayListOf(ua.uap, callp),
            System.nanoTime()
        ))
    }

    @SuppressLint("UnspecifiedImmutableFlag", "FullScreenIntentPolicy")
    fun showIncomingCallNotification(call: Call) {
        val ua = call.ua
        val peerUri = call.peerUri
        val callp = call.callp

        val piFlags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val intent = Intent(this, MainActivity::class.java)
            .putExtra("action", "call show")
            .putExtra("callp", callp)
        intent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_NEW_TASK
        val pi = PendingIntent.getActivity(
            this,
            CALL_REQ_CODE,
            intent,
            piFlags
        )

        val diverterUri = call.diverterUri()
        val contentText = if (diverterUri != "")
            "${getString(R.string.is_calling)} (${getString(R.string.diverted_by)} ${Utils.friendlyUri(this, diverterUri, ua.account)})"
        else
            getString(R.string.is_calling)
        val caller = createPerson(this, peerUri, ua.account)
        val nb = NotificationCompat.Builder(this, HIGH_CHANNEL_ID)
        nb.setSmallIcon(R.drawable.ic_notification_call)
            .setColor(ContextCompat.getColor(this, R.color.colorPrimary))
            .setContentIntent(pi)
            .setCategory(Notification.CATEGORY_CALL)
            .setAutoCancel(false)
            .setOngoing(true)
            .setContentText(contentText)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .addPerson(caller)
            .setFullScreenIntent(pi, true)

        val answerIntent = Intent(this, MainActivity::class.java)
            .putExtra("action", "call answer")
            .putExtra("callp", callp)
        val api = PendingIntent.getActivity(
            this,
            ANSWER_REQ_CODE,
            answerIntent,
            piFlags
        )

        val rejectIntent = Intent(this, BaresipService::class.java)
        rejectIntent.action = "Call Reject"
        rejectIntent.putExtra("callp", callp)
        val rpi = PendingIntent.getService(
            this,
            REJECT_REQ_CODE,
            rejectIntent,
            piFlags
        )

        nb.setStyle(NotificationCompat.CallStyle.forIncomingCall(
            caller,
            rpi,
            api
        ))
        if (VERSION.SDK_INT >= 31)
            nb.foregroundServiceBehavior = Notification.FOREGROUND_SERVICE_IMMEDIATE

        val notification = nb.build()
        val fgsType = foregroundServiceType(call)
        try {
            if (VERSION.SDK_INT >= 29)
                startForeground(CALL_NOTIFICATION_ID, notification, fgsType)
            else
                startForeground(CALL_NOTIFICATION_ID, notification)
            nm.cancel(STATUS_NOTIFICATION_ID)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start foreground for incoming call: ${e.message}")
            nm.notify(CALL_NOTIFICATION_ID, notification)
            if (!isStartReceived && !isServiceRunning)
                stopSelf()
        }
    }

    private fun createPerson(ctx: Context, peerUri: String, account: Account): Person {
        val peer = Utils.friendlyUri(ctx, peerUri, account)
        val contact = Contact.findContact(peerUri)
        val contactColor = contact?.color() ?: "#B0B0B0"
        val initial = if (peer.isNotEmpty()) peer.take(1) else "?"
        val textAvatarBitmap = Utils.createTextAvatar(initial, contactColor)
        var icon = IconCompat.createWithBitmap(textAvatarBitmap)
        if (contact is Contact.BaresipContact) {
            if (contact.avatarImage != null)
                icon = IconCompat.createWithBitmap(contact.avatarImage!!.toCircle())
        }
        else if (contact is Contact.AndroidContact)
            if (contact.thumbnailUri != null)
                try {
                    val source = ImageDecoder.createSource(contentResolver, contact.thumbnailUri!!)
                    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                    icon = IconCompat.createWithBitmap(bitmap.toCircle())
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to load Android contact avatar: $e")
                }
        return Person.Builder().setName(peer).setIcon(icon).build()
    }

    private fun startRinging(accRingtoneUri: String = "") {
        am.mode = AudioManager.MODE_RINGTONE
        if (accRingtoneUri.isNotEmpty())
            accRt = RingtoneManager.getRingtone(this, accRingtoneUri.toUri())
        val ringtoneToPlay = accRt ?: rt
        ringtoneToPlay?.isLooping = true
        ringtoneToPlay?.play()
        if (shouldVibrate()) {
            val effect = VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE)
            vbTimer = Timer()
            vbTimer?.schedule(object : TimerTask() {
                override fun run() {
                    if (VERSION.SDK_INT >= 33)
                        vibrator.vibrate(
                            effect,
                            android.os.VibrationAttributes.Builder()
                                .setUsage(android.os.VibrationAttributes.USAGE_RINGTONE)
                                .build()
                        )
                    else {
                        val attributes = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(effect, attributes)
                    }
                }
            }, 500L, 2000L)
        }
    }

    private fun shouldStartRinging(callerNumber: String): Boolean {
        val currentFilter = nm.currentInterruptionFilter
        if (currentFilter <= NotificationManager.INTERRUPTION_FILTER_ALL) return true
        val channel = nm.getNotificationChannel(HIGH_CHANNEL_ID)
        return channel != null && channel.canBypassDnd() || isStarredContact(callerNumber)
    }

    private fun shouldVibrate(): Boolean {
        // 1. If the phone is in Silent mode, never vibrate
        if (am.ringerMode == AudioManager.RINGER_MODE_SILENT) return false
        // 2. If the phone is in Vibrate mode, always vibrate
        if (am.ringerMode == AudioManager.RINGER_MODE_VIBRATE) return true
        // 3. If the phone is in Normal (Ringing) mode:
        // First, check if the ringer volume is actually non-zero
        if (am.getStreamVolume(AudioManager.STREAM_RING) == 0) return false
        // Finally, check the system "Vibrate for calls" setting.
        return try {
            @Suppress("DEPRECATION")
            Settings.System.getInt(
                contentResolver,
                Settings.System.VIBRATE_WHEN_RINGING,
                0
            ) != 0
        } catch (_: Exception) {
            // If the setting can't be read, default to FALSE.
            false
        }
    }

    private fun isStarredContact(callerNumber: String): Boolean {
        if (contactsMode == "baresip" || callerNumber.isBlank()) return false
        val phoneUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(callerNumber)
        )
        val projection = arrayOf(ContactsContract.PhoneLookup.STARRED)
        try {
            val cursor = contentResolver.query(phoneUri, projection, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val isStarred = it.getInt(0) == 1
                    if (isStarred) Log.d(TAG, "Caller '$callerNumber' is a starred contact.")
                    return isStarred
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Could not query contacts for starred status: ${e.message}")
        }
        return false
    }

    private fun stopRinging() {
        accRt?.stop()
        accRt = null
        rt?.stop()
        if (vbTimer != null) {
            vbTimer?.cancel()
            vbTimer = null
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun playRingBack() {
        if (mediaPlayer == null) {
            val name = "ringback_$toneCountry"
            val resourceId = resources.getIdentifier(name, "raw", packageName)
            if (resourceId != 0) {
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(audioAttributes)
                    val afd = resources.openRawResourceFd(resourceId)
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    isLooping = true
                    prepare()
                    start()
                }
            }
            else
                Log.e(TAG, "Ringback tone $name.wav not found")
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun playBusy() {
        if (mediaPlayer == null) {
            val name = "busy_$toneCountry"
            val resourceId = resources.getIdentifier(name, "raw", packageName)
            if (resourceId != 0) {
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(audioAttributes)
                    val afd = resources.openRawResourceFd(resourceId)
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    setOnCompletionListener {
                        stopMediaPlayer()
                        ensureCommunicationMode()
                    }
                    prepare()
                    start()
                }
            }
            else
                Log.e(TAG, "Busy tone $name.wav not found")
        }
    }

    private fun stopMediaPlayer() {
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
    }

    private fun setCallVolume() {
        if (callVolume != 0)
            for (streamType in listOf(AudioManager.STREAM_MUSIC, AudioManager.STREAM_VOICE_CALL)) {
                origVolume[streamType] = am.getStreamVolume(streamType)
                val maxVolume = am.getStreamMaxVolume(streamType)
                am.setStreamVolume(
                    streamType,
                    (callVolume * 0.1 * maxVolume).roundToInt(),
                    0
                )
                Log.d(TAG, "Orig/new/max $streamType volume is " +
                        "${origVolume[streamType]}/${am.getStreamVolume(streamType)}/$maxVolume")
            }
    }

    private fun resetCallVolume() {
        if (callVolume != 0)
            for ([streamType, streamVolume] in origVolume) {
                am.setStreamVolume(streamType, streamVolume, 0)
                Log.d(TAG, "Reset $streamType volume to ${am.getStreamVolume(streamType)}")
            }
    }

    private fun ensureCommunicationMode() {
        val currentMode = am.mode
        val isAnyCallMode = currentMode == MODE_IN_COMMUNICATION || currentMode == MODE_IN_CALL
        val isCallActive = Call.inCall() || currentMode == MODE_IN_CALL

        if (isCallActive && isAnyCallMode)
            cleanupRunnable?.let {
                Log.d(TAG, "Canceling pending speakerphone cleanup because call is active")
                Handler(Looper.getMainLooper()).removeCallbacks(it)
                cleanupRunnable = null
            }
        else if (!isCallActive && currentMode == MODE_NORMAL)
            return

        Log.d(TAG, "Scheduling ensureCommunicationMode (current: $currentMode) in 500ms " +
                "(target speaker: $speakerPhone)")
        val handler = Handler(Looper.getMainLooper())
        cleanupRunnable?.let { handler.removeCallbacks(it) }

        val runnable = Runnable {
            cleanupRunnable = null
            val isCallActiveNow = Call.inCall() || am.mode == MODE_IN_CALL
            if (isCallActiveNow) {
                val hasTelecom = Call.hasTelecomCall()
                if (!hasTelecom && am.mode != MODE_IN_COMMUNICATION && am.mode != MODE_IN_CALL) {
                    am.mode = MODE_IN_COMMUNICATION
                    Log.d(TAG, "Manual Mode Guard: Setting MODE_IN_COMMUNICATON from ${am.mode}")
                }
                Log.d(TAG, "Applying speakerphone state: $speakerPhone")
                if (InCallService.instance != null) {
                    Log.d(TAG, "Using InCallService for audio route: $speakerPhone")
                    @Suppress("DEPRECATION")
                    val currentRoute = InCallService.instance!!.callAudioState?.route ?:
                        android.telecom.CallAudioState.ROUTE_EARPIECE
                    @Suppress("DEPRECATION")
                    if (speakerPhone)
                        InCallService.instance!!.setAudioRoute(android.telecom.CallAudioState.ROUTE_SPEAKER)
                    else if (currentRoute == android.telecom.CallAudioState.ROUTE_SPEAKER)
                        InCallService.instance!!.setAudioRoute(android.telecom.CallAudioState.ROUTE_EARPIECE)
                }
                else if (!hasTelecom || am.mode == MODE_IN_CALL) {
                    Log.d(TAG, "No Telecom connection or PSTN call, using AudioManager for speaker")
                    Utils.setSpeakerPhone(am, speakerPhone)
                }
                else
                    for (c in Call.calls())
                        ConnectionService.setOutput(c.callp, speakerPhone)
            }
            else {
                if (am.mode != MODE_NORMAL) {
                    am.mode = MODE_NORMAL
                    Log.d(TAG, "Manual Mode Guard: Resetting to MODE_NORMAL")
                    Utils.clearCommunicationDevice(am)
                }
                if (speakerPhone && !speakerPhoneAuto) {
                    Log.d(TAG, "Resetting speakerPhone runtime state after call")
                    speakerPhone = false
                    postServiceEvent(
                        ServiceEvent(
                            "speaker update,false",
                            arrayListOf(0L, 0L),
                            System.nanoTime()
                        )
                    )
                }
                if (isMicMuted) {
                    setMicMute(false)
                    postServiceEvent(
                        ServiceEvent(
                            "mic muted,false",
                            arrayListOf(0L, 0L),
                            System.nanoTime()
                        )
                    )
                }
                if (!Call.hasTelecomCall()) resetCallVolume()
            }
        }
        cleanupRunnable = runnable
        handler.postDelayed(runnable, 500)
    }

    fun toggleSpeakerphone() {
        speakerPhone = !speakerPhone
        // Notify the UI to update the icon color
        postServiceEvent(
            ServiceEvent("speaker update,$speakerPhone", arrayListOf(0L, 0L), System.nanoTime())
        )
        // Apply the new audio route
        ensureCommunicationMode()
    }

    @SuppressLint("WakelockTimeout", "Wakelock")
    private fun proximitySensing(enable: Boolean) {
        if (enable) {
            if (!proximityWakeLock.isHeld) {
                Log.d(TAG, "Acquiring proximity wake lock")
                proximityWakeLock.acquire()
            }
            else
                Log.d(TAG, "Proximity wake lock already acquired")
        }
        else if (proximityWakeLock.isHeld) {
            proximityWakeLock.release()
            Log.d(TAG, "Released proximity wake lock")
        }
        else
            Log.d(TAG, "Proximity wake lock is not held")
    }

    internal fun updateNetwork() {
        synchronized(this) {
            if (!isNativeReady || !isServiceRunning || isQuitting) return
        }
        if (Utils.isMmsInProgress) {
            Log.i(TAG, "Delaying transport reset because MMS is in progress")
            return
        }

        val dnsChanged = updateDnsServers()

        val addresses = linkAddresses()
        if (linkAddresses != addresses) Log.d(TAG, "Old/new link addresses $linkAddresses/$addresses")

        var added = 0
        for (a in addresses)
            if (!linkAddresses.containsKey(a.key)) {
                if (Api.net_add_address_ifname(a.key, a.value) != 0)
                    Log.e(TAG, "Failed to add address: $a")
                else
                    added++
            }

        var removed = 0
        for (a in linkAddresses)
            if (!addresses.containsKey(a.key)) {
                if (Api.net_rm_address(a.key) != 0)
                    Log.e(TAG, "Failed to remove address: $a")
                else
                    removed++
            }

        val active = cm.activeNetwork
        if (added != removed || activeNetwork != active || dnsChanged)
            Log.d(
                TAG,
                "Added/Removed = $added/$removed, " +
                    "Old/New Active = $activeNetwork/$active, DNS Changed = $dnsChanged"
            )

        if (added > 0 || removed > 0 || active != activeNetwork || dnsChanged) {
            Api.net_debug()
            linkAddresses = addresses
            activeNetwork = active
            if (Call.inCall()) pendingReinvite = true
            if (activeNetwork != null)
                Api.uag_reset_transp(register = true, reinvite = false)
        }

        val hasWifi = synchronized(allNetworks) {
            allNetworks.any { network ->
                val caps = cm.getNetworkCapabilities(network)
                caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            }
        }

        if (hasWifi) {
            if (!wifiLock.isHeld) {
                Log.d(TAG, "Acquiring WiFi Lock")
                wifiLock.acquire()
            }
        }
        else if (wifiLock.isHeld) {
            Log.d(TAG, "Releasing WiFi Lock")
            wifiLock.release()
        }
    }

    private fun linkAddresses(): MutableMap<String, String> {
        val addresses = mutableMapOf<String, String>()
        synchronized(allNetworks) {
            for (n in allNetworks) {
                val caps = cm.getNetworkCapabilities(n) ?: continue
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_FOREGROUND) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                ) {
                    val props = cm.getLinkProperties(n) ?: continue
                    for (la in props.linkAddresses)
                        if (la.scope == OsConstants.RT_SCOPE_UNIVERSE &&
                                props.interfaceName != null && la.address.hostAddress != null &&
                                afMatch(la.address.hostAddress!!))
                            addresses[la.address.hostAddress!!] = props.interfaceName!!
                }
            }
        }
        if (hotSpotIsEnabled)
            for ([k, v] in hotSpotAddresses)
                if (afMatch(k)) addresses[k] = v
        return addresses
    }

    private fun afMatch(address: String): Boolean {
        return when (addressFamily) {
            "" -> true
            "ipv4" -> address.contains(".")
            else -> address.contains(":")
        }
    }

    private fun getDnsServers(): List<InetAddress> {
        val servers = mutableListOf<InetAddress>()
        // Use DNS servers first from active network (if available)
        val activeNetwork = cm.activeNetwork
        if (activeNetwork != null) {
            val linkProps = cm.getLinkProperties(activeNetwork)
            if (linkProps != null) servers.addAll(linkProps.dnsServers)
        }
        // Then add DNS servers from the other networks
        synchronized(allNetworks) {
            for (n in allNetworks) {
                if (n == cm.activeNetwork) continue
                val linkProps = cm.getLinkProperties(n)
                if (linkProps != null)
                    for (server in linkProps.dnsServers)
                        if (!servers.contains(server)) servers.add(server)
            }
        }
        return servers
    }

    private fun updateDnsServers(): Boolean {
        if (!isServiceRunning || !dynDns) return false
        val servers = getDnsServers()
        // Update if change
        synchronized(dnsServers) {
            if (servers != dnsServers) {
                if (isNativeReady) {
                    if (Config.updateDnsServers(servers) != 0) {
                        Log.w(TAG, "Failed to update DNS servers '${servers}'")
                        return false
                    }
                    dnsServers = servers
                    return true
                }
            }
        }
        return false
    }

    private fun registerAndroidContactsObserver() {
        if (!androidContactsObserverRegistered)
            try {
                contentResolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI,
                        true, androidContactsObserver)
                androidContactsObserverRegistered = true
            } catch (e: SecurityException) {
                Log.i(TAG, "No Contacts permission: ${e.message}")
            }
    }

    private fun unRegisterAndroidContactsObserver() {
        if (androidContactsObserverRegistered) {
            contentResolver.unregisterContentObserver(androidContactsObserver)
            androidContactsObserverRegistered = false
        }
    }

    private fun registerPhoneAccounts() {
        val sipHandle = getPhoneAccountHandle(this, SIP_ACCOUNT_ID)
        val pstnHandle = getPhoneAccountHandle(this, PSTN_ACCOUNT_ID)

        try {
            // Clean up old handle if it was previously registered
            tm.unregisterPhoneAccount(getPhoneAccountHandle(this, "baresip_plus_phone_account"))
        } catch (_: Exception) {}

        val sipAccount = android.telecom.PhoneAccount.builder(sipHandle, getString(R.string.app_name_plus))
            .setCapabilities(android.telecom.PhoneAccount.CAPABILITY_SELF_MANAGED)
            .setIcon(android.graphics.drawable.Icon.createWithResource(this, R.mipmap.ic_launcher))
            .addSupportedUriScheme(android.telecom.PhoneAccount.SCHEME_SIP)
            .addSupportedUriScheme(android.telecom.PhoneAccount.SCHEME_TEL)
            .build()

        val pstnAccount = android.telecom.PhoneAccount.builder(pstnHandle, getString(R.string.app_name_plus) + " Mobile")
            .setCapabilities(android.telecom.PhoneAccount.CAPABILITY_CALL_PROVIDER)
            .setIcon(android.graphics.drawable.Icon.createWithResource(this, R.mipmap.ic_launcher))
            .addSupportedUriScheme(android.telecom.PhoneAccount.SCHEME_TEL)
            .build()

        try {
            tm.registerPhoneAccount(sipAccount)
            tm.registerPhoneAccount(pstnAccount)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register phone accounts: $e")
        }
    }

    fun isSimReady(): Boolean {
        val tm = getSystemService(TELEPHONY_SERVICE) as TelephonyManager
        return tm.simState == TelephonyManager.SIM_STATE_READY
    }

    fun isSimAbsent(): Boolean {
        val tm = getSystemService(TELEPHONY_SERVICE) as TelephonyManager
        return tm.simState == TelephonyManager.SIM_STATE_ABSENT
    }

    private fun cleanService() {
        if (isServiceClean) return
        isStartReceived = false
        pendingCallIntent = null
        callActionUri = ""
        callActionType = ""
        if (simStateReceiverRegistered) {
            try {
                unregisterReceiver(simStateReceiver)
            } catch (_: IllegalArgumentException) {}
            simStateReceiverRegistered = false
        }
        if (hotSpotReceiverRegistered) {
            try {
                unregisterReceiver(hotSpotReceiver)
            } catch (_: IllegalArgumentException) {}
            hotSpotReceiverRegistered = false
        }
        if (bluetoothReceiverRegistered) {
            try {
                unregisterReceiver(bluetoothReceiver)
            } catch (_: IllegalArgumentException) {}
            bluetoothReceiverRegistered = false
        }
        if (airplaneModeReceiverRegistered) {
            try {
                unregisterReceiver(airplaneModeReceiver)
            } catch (_: IllegalArgumentException) {}
            airplaneModeReceiverRegistered = false
        }
        if (mmsSentReceiverRegistered) {
            try {
                mmsSentReceiver?.let { unregisterReceiver(it) }
            } catch (_: IllegalArgumentException) {}
            mmsSentReceiverRegistered = false
        }
        if (telephonyCallbackRegistered) {
            if (VERSION.SDK_INT >= 31)
                try {
                    telephonyManager.unregisterTelephonyCallback(telephonyCallback)
                } catch (_: Exception) {}
            else
                @Suppress("DEPRECATION")
                telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE)
            telephonyCallbackRegistered = false
        }
        val callps = ConnectionService.connections.keys.toList()
        for (callp in callps)
            ConnectionService.onCallClosed(callp)
        ConnectionService.pendingOutgoingConnection?.let {
            it.setDisconnected(DisconnectCause(DisconnectCause.CANCELED))
            it.destroy()
            ConnectionService.pendingOutgoingConnection = null
        }
        stopRinging()
        stopMediaPlayer()
        abandonAudioFocus(this)
        uas.value = emptyList()
        uasStatus.value = emptyMap()
        callHistory.clear()
        messages = emptyList()
        if (this::nm.isInitialized) nm.cancelAll()
        if (this::partialWakeLock.isInitialized && partialWakeLock.isHeld)
            partialWakeLock.release()
        if (this::proximityWakeLock.isInitialized && proximityWakeLock.isHeld)
            proximityWakeLock.release()
        if (this::wifiLock.isInitialized) wifiLock.release()
        if (this::networkCallback.isInitialized)
            try {
                cm.unregisterNetworkCallback(networkCallback)
            } catch (_: Exception) {}
        if (androidContactsObserverRegistered) {
            try {
                contentResolver.unregisterContentObserver(androidContactsObserver)
            } catch (_: Exception) {}
            androidContactsObserverRegistered = false
        }
        releaseAudioEffects()
        isServiceClean = true
    }

    private fun showMissedCallNotification(uap: Long, peerUri: String, aor: String) {
        Utils.cancelMissedCallsNotification(this)
        Handler(Looper.getMainLooper()).postDelayed({
            Utils.cancelMissedCallsNotification(this)
        }, 1000)

        val piFlags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val account = Account.ofAor(aor) ?: UserAgent.ofUap(uap)?.account ?: Account.accounts().firstOrNull()
        val caller = if (account != null) Utils.friendlyUri(this, peerUri, account) else peerUri
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        intent.putExtra("action", "call missed").putExtra("uap", uap)
        val pi = PendingIntent.getActivity(
            this,
            CALL_REQ_CODE,
            intent,
            piFlags
        )

        val deleteIntent = Intent(this, BaresipService::class.java)
        deleteIntent.action = "Clear Missed"
        deleteIntent.putExtra("uap", uap)
        val dpi = PendingIntent.getService(this, CALL_MISSED_NOTIFICATION_ID, deleteIntent, piFlags)

        val nb = NotificationCompat.Builder(this, HIGH_CHANNEL_ID)
        nb.setSmallIcon(R.drawable.ic_notification_call_missed)
            .setColor(ContextCompat.getColor(this, R.color.colorPrimary))
            .setContentIntent(pi)
            .setDeleteIntent(dpi)
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
            .setAutoCancel(true)
            .setContentTitle(getString(R.string.missed_call_from))
            .setContentText(caller)

        var missedCalls = 0
        for (notification in nm.activeNotifications)
            if (notification.id == CALL_MISSED_NOTIFICATION_ID) {
                missedCalls = notification.notification.number
                break
            }

        nb.setNumber(missedCalls + 1)
        nm.notify(CALL_MISSED_NOTIFICATION_ID, nb.build())
    }

    private fun getMmsAddrHelper(id: String): String? {
        val uri = "content://mms/$id/addr".toUri()
        val cursor = contentResolver.query(uri, null, "msg_id=$id", null, null)
        var addr: String? = null
        cursor?.use {
            if (it.moveToFirst())
                do {
                    val type = it.getInt(it.getColumnIndexOrThrow("type"))
                    if (type == 137) { // PDU_FROM
                        addr = it.getString(it.getColumnIndexOrThrow("address"))
                        break
                    }
                } while (it.moveToNext())
        }
        return addr
    }

    private fun getMmsTextHelper(id: String): String {
        val selectionPart = "mid=$id"
        val uri = "content://mms/part".toUri()
        val cursor = contentResolver.query(uri, null, selectionPart, null, null)
        val sb = StringBuilder()
        cursor?.use {
            while (it.moveToNext()) {
                val type = it.getString(it.getColumnIndexOrThrow("ct"))
                if (type == "text/plain") {
                    val data = it.getString(it.getColumnIndexOrThrow("_data"))
                    val body = if (data != null)
                        try {
                            contentResolver.openInputStream("content://mms/part/${it.getString(it.getColumnIndexOrThrow("_id"))}".toUri())?.use { isStream ->
                                isStream.bufferedReader().use { r -> r.readText() }
                            }
                        } catch (_: Exception) { null }
                    else
                        it.getString(it.getColumnIndexOrThrow("text"))
                    if (body != null) sb.append(body)
                }
            }
        }
        return sb.toString()
    }

    private fun getMmsImagesHelper(id: String): ArrayList<String> {
        val selectionPart = "mid=$id"
        val uri = "content://mms/part".toUri()
        val cursor = contentResolver.query(uri, null, selectionPart, null, null)
        val images = ArrayList<String>()
        val imagesDir = File(filesDir, "mms_images")
        if (!imagesDir.exists()) imagesDir.mkdirs()
        cursor?.use {
            while (it.moveToNext()) {
                val type = it.getString(it.getColumnIndexOrThrow("ct"))
                if (type != null && type.startsWith("image/")) {
                    val partId = it.getString(it.getColumnIndexOrThrow("_id"))
                    val partUri = "content://mms/part/$partId".toUri()
                    val file = File(imagesDir, "mms_${partId}_${System.currentTimeMillis()}.jpg")
                    try {
                        contentResolver.openInputStream(partUri)?.use { isStream ->
                            file.outputStream().use { osStream ->
                                isStream.copyTo(osStream)
                            }
                        }
                        images.add(file.absolutePath)
                    } catch (_: Exception) {}
                }
            }
        }
        return images
    }

    private fun extractFromRawPdu(data: ByteArray) {
        Log.i(TAG, "Starting binary carving of MMS PDU (${data.size} bytes)")

        var sender = "unknown"
        var body = ""
        val images = ArrayList<String>()
        val imagesDir = File(filesDir, "mms_images")
        if (!imagesDir.exists()) imagesDir.mkdirs()

        try {
            // 1. Improved Sender Extraction (Look for "From" header 0x89)
            // In MMS binary, From is 0x89 followed by either a length or 0x80 (address token)
            val fromIndex = data.indexOf(0x89.toByte())
            if (fromIndex != -1) {
                // Skip the header byte and try to find the start of the number
                // Common pattern: 89 [length] 80 [number] 00
                var searchIndex = fromIndex + 1
                while (searchIndex < data.size && searchIndex < fromIndex + 10) {
                    if (data[searchIndex] == 0x80.toByte() || (data[searchIndex] in 0x30.toByte()..0x39.toByte())) {
                        if (data[searchIndex] == 0x80.toByte()) searchIndex++
                        val start = searchIndex
                        // Only allow '+' (0x2B) and '0'-'9' (0x30-0x39)
                        while (searchIndex < data.size && (data[searchIndex] == 0x2B.toByte() ||
                                        data[searchIndex] in 0x30.toByte()..0x39.toByte())) {
                            searchIndex++
                        }
                        if (searchIndex > start) {
                            sender = String(data.sliceArray(start until searchIndex), StandardCharsets.UTF_8)
                            Log.i(TAG, "Carved Sender: $sender")
                        }
                        break
                    }
                    searchIndex++
                }
            }

            // 2. Direct Image Carving (JPEG)
            // Carve all JPEGs found in the blob (FF D8 FF ... FF D9)
            var offset = 0
            val jpegHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
            val jpegFooter = byteArrayOf(0xFF.toByte(), 0xD9.toByte())

            while (offset < data.size) {
                val start = data.indexOf(jpegHeader, offset)
                if (start == -1) break

                val end = data.indexOf(jpegFooter, start + 3)
                if (end != -1) {
                    val imgData = data.sliceArray(start until end + 2)
                    if (imgData.size > 100) { // Ignore tiny noise
                        val file = File(imagesDir, "mms_carved_${System.currentTimeMillis()}_${images.size}.jpg")
                        file.writeBytes(imgData)
                        images.add(file.absolutePath)
                        Log.i(TAG, "Carved JPEG Image: ${file.name} (${imgData.size} bytes)")
                    }
                    offset = end + 2
                }
                else
                    break
            }

            // 3. Robust Text Extraction
            val pduString = String(data, StandardCharsets.ISO_8859_1)
            val textRegex = Regex("""[\x20-\x7E\s]{10,}""")
            val candidateTexts = textRegex.findAll(pduString)
                .map { it.value.trim() }
                .filter {
                    it.length > 3 &&
                    !it.endsWith(".txt") && !it.endsWith(".smil") && !it.endsWith(".xml") &&
                    !it.contains("http") && !it.contains("/") && !it.contains("content-") &&
                    !it.contains("region=") && !it.contains("<par") &&
                    !(it.startsWith("<") && it.endsWith(">")) &&
                    !it.contains("src=") && !it.startsWith("text0")
                }
                .toList()

            body = candidateTexts.lastOrNull() ?: ""
            if (body.isNotEmpty()) Log.i(TAG, "SUCCESS: Carved body text: $body")

        } catch (e: Exception) {
            Log.e(TAG, "Binary carving failed: ${e.message}")
        }

        if (images.isNotEmpty() || body.isNotEmpty()) {
            val peerUri = if (sender.startsWith("tel:") || sender.startsWith("sip:")) sender else "tel:$sender"
            Handler(Looper.getMainLooper()).post {
                val mobileUa = uas.value.find { it.account.isMobile }
                if (mobileUa != null)
                    handleIncomingMessage(mobileUa.uap, peerUri, body, System.currentTimeMillis(), images)
                else
                    synchronized(pendingMessages) {
                        pendingMessages.add(PendingMessage(peerUri, body, System.currentTimeMillis(), images))
                    }
            }
        }
    }

    private fun ByteArray.indexOf(pattern: ByteArray, startIndex: Int = 0): Int {
        if (startIndex < 0 || startIndex > size - pattern.size) return -1
        for (i in startIndex..size - pattern.size) {
            var found = true
            for (j in pattern.indices) {
                if (this[i + j] != pattern[j]) {
                    found = false
                    break
                }
            }
            if (found) return i
        }
        return -1
    }

    private external fun baresipStart(
        path: String,
        addresses: String,
        dnsServers: String,
        logLevel: Int,
        software: String
    )

    external fun baresipStop(force: Boolean)

    @SuppressLint("MutableCollectionMutableState")
    companion object {

        private const val TAG = "BaresipService"

        var instance: BaresipService? = null
        @Volatile
        var isServiceRunning = false
        @Volatile
        var isNativeReady = false
        @Volatile
        var isQuitting = false
        var pendingCallIntent: Intent? = null
        var mobileNumber = ""
        var isStartReceived = false
        var libraryLoaded = false
        var supportedCameras = false
        var isCameraFront = true
        var callVolume = 0
        var maxMmsImagesSize = 600 * 1024

        @Volatile
        var speakerPhone = false
        var speakerPhoneAuto = false
        var audioDelay = if (VERSION.SDK_INT < 31) 1500L else 500L
        var dynDns = false
        var filesPath = ""
        var pName = ""
        var logLevel = 2
        var sipTrace = false
        var callActionUri = ""
        var callActionType = ""
        var isMainVisible = false
        var isMicMuted = false
        var isRecOn = false
        var toneCountry = "us"
        var proximitySensing = true
        var videoSize = Size(0, 0)

        val uas = mutableStateOf(emptyList<UserAgent>())
        val uasStatus = mutableStateOf(emptyMap<String, Int>())
        var contacts by mutableStateOf(mutableListOf<Contact>())
        val baresipContacts = mutableStateOf(emptyList<Contact.BaresipContact>())
        val androidContacts = mutableStateOf(emptyList<Contact.AndroidContact>())
        val contactNames = mutableStateOf(emptyList<String>())

        val darkTheme = mutableStateOf(false)
        val dynamicColors = mutableStateOf(false)
        var messages by mutableStateOf(emptyList<Message>())
        val messageUpdate = MutableLiveData<Long>()
        val registrationUpdate = MutableLiveData<Long>()

        val serviceEvent = MutableLiveData<Event<Long>>()
        val serviceEvents = mutableListOf<ServiceEvent>()

        val calls = ArrayList<Call>()
        var callHistory = ArrayList<CallHistory>()
        var blocked = ArrayList<Blocked>()
        var blockRules = mutableListOf<BlockRule>()

        fun isBlocked(aor: String, uri: String): Boolean {
            for (rule in blockRules)
                if ((rule.aor == aor || rule.aor == "") && rule.matches(uri)) return true
            return false
        }

        var contactsMode by mutableStateOf("baresip")
        var contactAction by mutableStateOf("call")
        var addressFamily = ""
        var dnsServers = listOf<InetAddress>()

        val messagesLock = Any()

        // <aor, password> of those accounts that have auth username without auth password
        val aorPasswords = mutableMapOf<String, String>()
        var aecAvailable = false
        var agcAvailable = false
        var nsAvailable = false
        private var aec: AcousticEchoCanceler? = null
        private var agc: AutomaticGainControl? = null
        private var ns: NoiseSuppressor? = null
        private var recorderSessionId = 0
        private var btAdapter: BluetoothAdapter? = null
        private var audioFocusRequest: AudioFocusRequest? = null

        private fun releaseAudioEffects() {
            aec?.enabled = false
            aec?.release()
            aec = null
            agc?.enabled = false
            agc?.release()
            agc = null
            ns?.enabled = false
            ns?.release()
            ns = null
            recorderSessionId = 0
        }

        var rt: Ringtone? = null

        var colorblind = false
        val circleGreen = mapOf(
            true to R.drawable.circle_green_blind,
            false to R.drawable.circle_green
        )
        val circleYellow = mapOf(
            true to R.drawable.circle_yellow_blind,
            false to R.drawable.circle_yellow
        )
        val circleRed = mapOf(
            true to R.drawable.circle_red_blind,
            false to R.drawable.circle_red
        )

        internal const val KEY_TEXT_REPLY = "key_text_reply_baresip_plus"
        const val SIP_ACCOUNT_ID = "baresip_plus_sip_account"
        const val PSTN_ACCOUNT_ID = "baresip_plus_pstn_account"

        fun getPhoneAccountHandle(ctx: Context, id: String = SIP_ACCOUNT_ID): PhoneAccountHandle {
            val componentName = android.content.ComponentName(ctx, ConnectionService::class.java)
            return PhoneAccountHandle(componentName, id)
        }

        fun setMicMute(mute: Boolean) {
            instance?.let {
                val am = it.getSystemService(AUDIO_SERVICE) as AudioManager
                am.isMicrophoneMute = mute
            }
            isMicMuted = mute
            Api.calls_mute(mute)
        }

        fun postServiceEvent(event: ServiceEvent) {
            synchronized(serviceEvents) {
                serviceEvents.add(event)
                if (serviceEvents.size == 1) {
                    Log.d(TAG, "Posted service event ${event.event} at ${event.timeStamp}")
                    serviceEvent.postValue(Event(event.timeStamp))
                }
                else
                    Log.d(TAG, "Added service event ${event.event}")
            }
        }

        fun requestAudioFocus(ctx: Context): Boolean {
            Log.d(TAG, "Requesting audio focus")
            if (audioFocusRequest != null) {
                Log.d(TAG, "Already focused")
                return true
            }
            val am = ctx.getSystemService(AUDIO_SERVICE) as AudioManager
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            audioFocusRequest =
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(attributes)
                    .setOnAudioFocusChangeListener { }
                    .build()
            if (am.requestAudioFocus(audioFocusRequest!!) ==
                    AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
                Log.d(TAG, "requestAudioFocus granted")
            else {
                Log.w(TAG, "requestAudioFocus denied")
                audioFocusRequest = null
            }
            return audioFocusRequest != null
        }

        fun abandonAudioFocus(ctx: Context) {
            if (audioFocusRequest != null) {
                Log.d(TAG, "Abandoning audio focus")
                val am = ctx.getSystemService(AUDIO_SERVICE) as AudioManager
                if (am.abandonAudioFocusRequest(audioFocusRequest!!) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
                    audioFocusRequest = null
                else
                    Log.e(TAG, "Failed to abandon audio focus")
            }
        }

        private fun isBluetoothScoOn(am: AudioManager): Boolean {
            return if (VERSION.SDK_INT < 31)
                @Suppress("DEPRECATION")
                am.isBluetoothScoOn
            else if (am.communicationDevice != null)
                am.communicationDevice!!.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            else
                false
        }

        private fun startBluetoothSco(ctx: Context, delay: Long, count: Int) {
            val am = ctx.getSystemService(AUDIO_SERVICE) as AudioManager
            if (isBluetoothScoOn(am)) {
                Log.d(TAG, "Bluetooth SCO is already on")
                return
            }
            Log.d(TAG, "Starting Bluetooth SCO at count $count")
            Handler(Looper.getMainLooper()).postDelayed({
                if (VERSION.SDK_INT < 31) {
                    @Suppress("DEPRECATION")
                    am.startBluetoothSco()
                }
                else
                    Utils.setCommunicationDevice(am, AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
                if (!isBluetoothScoOn(am) && count > 1)
                    startBluetoothSco(ctx, delay, count - 1)
                else
                    am.isBluetoothScoOn = true
            }, delay)
        }

        private fun stopBluetoothSco(ctx: Context) {
            Log.d(TAG, "Stopping Bluetooth SCO")
            val am = ctx.getSystemService(AUDIO_SERVICE) as AudioManager
            if (!isBluetoothScoOn(am)) {
                Log.d(TAG, "Bluetooth SCO is already off")
                return
            }
            Handler(Looper.getMainLooper()).postDelayed({
                if (VERSION.SDK_INT < 31)
                    @Suppress("DEPRECATION")
                    am.stopBluetoothSco()
                else
                    am.clearCommunicationDevice()
                am.isBluetoothScoOn = false
            }, 100)
        }

        fun scheduleNetworkUpdate(delayMs: Long) {
            Handler(Looper.getMainLooper()).postDelayed({
                instance?.updateNetwork()
            }, delayMs)
        }
    }
}
