package com.tutpro.baresip.plus

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.telecom.CallAudioState
import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.DisconnectCause
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class ConnectionService : ConnectionService() {

    companion object {

        private const val TAG = "BaresipConnection"
        val connections = ConcurrentHashMap<Long, BaresipConnection>()
        var pendingOutgoingConnection: BaresipConnection? = null
        var lastDisconnectTime = 0L

        fun promoteOutgoingConnection(callp: Long) {
            pendingOutgoingConnection?.let {
                it.callp = callp
                connections[callp] = it
                pendingOutgoingConnection = null
            }
        }

        fun onCallClosed(callp: Long) {
            connections[callp]?.let {
                it.setDisconnected(DisconnectCause(DisconnectCause.REMOTE))
                it.safeDestroy()
                connections.remove(callp)
            }
        }

        fun setOutput(callp: Long, speaker: Boolean) {
            connections[callp]?.let {
                Log.d(TAG, "Setting audio route for $callp to speaker=$speaker")
                @Suppress("DEPRECATION")
                val currentRoute = it.callAudioState?.route ?: CallAudioState.ROUTE_EARPIECE
                @Suppress("DEPRECATION")
                if (speaker)
                    it.setAudioRoute(CallAudioState.ROUTE_SPEAKER)
                else if (currentRoute == CallAudioState.ROUTE_SPEAKER)
                    it.setAudioRoute(CallAudioState.ROUTE_EARPIECE)
            }
        }
    }

    override fun onCreateIncomingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ): Connection {
        val extras = request?.extras
        val uap = extras?.getLong("uap") ?: 0L
        val callp = extras?.getLong("callp") ?: 0L
        val peerUri = extras?.getString("peerUri") ?: ""

        Log.d(TAG, "onCreateIncomingConnection for $peerUri")

        val connection = BaresipConnection(uap, callp)
        connections[callp] = connection
        val telecomUri = (if (peerUri.startsWith("sip:") || peerUri.startsWith("tel:")) peerUri else "sip:$peerUri").toUri()
        connection.setAddress(telecomUri,
            TelecomManager.PRESENTATION_ALLOWED)
        connection.connectionCapabilities = Connection.CAPABILITY_SUPPORT_HOLD or
                Connection.CAPABILITY_HOLD or
                Connection.CAPABILITY_MERGE_CONFERENCE or
                Connection.CAPABILITY_SWAP_CONFERENCE
        if (request?.accountHandle?.id == BaresipService.SIP_ACCOUNT_ID)
            connection.connectionProperties = Connection.PROPERTY_SELF_MANAGED
        connection.audioModeIsVoip = true

        val call = Call.ofCallp(callp)
        if (call != null) BaresipService.instance?.handleIncomingCall(call)

        val ua = UserAgent.ofUap(uap)
        if (ua != null) {
            val contactName = Utils.friendlyUri(this, peerUri, ua.account)
            if (contactName != peerUri)
                connection.setCallerDisplayName(contactName, TelecomManager.PRESENTATION_ALLOWED)

            connection.setRinging()
            if (ua.account.answerMode == Api.ANSWERMODE_AUTO) {
                Log.d(TAG, "Auto-answering call $callp")
                Handler(Looper.getMainLooper()).postDelayed({
                    connection.onAnswer()
                }, 2000)
            }
        }

        return connection
    }

    override fun onCreateIncomingConnectionFailed(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ) {
        Log.e(TAG, "onCreateIncomingConnectionFailed")
    }

    override fun onCreateOutgoingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ): Connection {
        val rootExtras = request?.extras
        val nestedExtras = rootExtras?.getBundle(TelecomManager.EXTRA_OUTGOING_CALL_EXTRAS)

        var uap = rootExtras?.getLong("uap", 0L).takeIf { it != 0L }
            ?: nestedExtras?.getLong("uap") ?: 0L

        if (uap == 0L && BaresipService.uas.value.isNotEmpty()) {
            uap = BaresipService.uas.value[0].uap
            Log.d(TAG, "Outgoing connection request from system, using default uap $uap")
        }

        val conferenceCall = rootExtras?.getBoolean("conferenceCall", false) ?:
            nestedExtras?.getBoolean("conferenceCall") ?: false

        val pstnCall = rootExtras?.getBoolean("pstnCall", false) ?:
        nestedExtras?.getBoolean("pstnCall") ?: false

        val videoCall = rootExtras?.getBoolean("videoCall", false) ?:
            nestedExtras?.getBoolean("videoCall") ?: false

        val onHoldCallp = rootExtras?.getLong("onHoldCallp", 0L).takeIf { it != 0L }
            ?: nestedExtras?.getLong("onHoldCallp") ?: 0L

        val address = request?.address?.toString() ?: ""

        Log.d(TAG, "onCreateOutgoingConnection to $address (uap=$uap)")

        val ua = UserAgent.ofUap(uap)
        val sipUri = if (!pstnCall) {
            val peerUri = when {
                address.startsWith("tel:") -> Utils.cleanTelUri(address)
                address.startsWith("sip:") -> address
                Utils.isTelNumber(address) -> "tel:" + Utils.cleanTelNumber(address)
                else -> address
            }
            val resolvedUri = when {
                Utils.isTelUri(peerUri) -> when {
                    ua != null && ua.account.isMobile -> peerUri
                    ua != null -> Utils.telToSip(peerUri, ua.account)
                    else -> peerUri
                }
                peerUri.startsWith("sip:") -> peerUri
                ua != null -> Utils.uriComplete(peerUri, ua.account.aor)
                else -> "sip:$peerUri"
            }
            if (!Utils.checkUri(resolvedUri)) {
                Log.e(TAG, "Invalid outgoing URI: $address (resolved=$resolvedUri)")
                return Connection.createFailedConnection(
                    DisconnectCause(
                        DisconnectCause.ERROR,
                        null,
                        String.format(getString(R.string.invalid_sip_or_tel_uri), address),
                        "Invalid URI"
                    )
                )
            }
            resolvedUri
        } else {
            ""
        }

        val connection = BaresipConnection(uap, 0L)
        pendingOutgoingConnection = connection

        connection.setAddress(request?.address, TelecomManager.PRESENTATION_ALLOWED)

        if (ua != null) {
            val contactName = Utils.friendlyUri(this, address, ua.account)
            if (contactName != address)
                connection.setCallerDisplayName(contactName, TelecomManager.PRESENTATION_ALLOWED)
        }

        connection.connectionCapabilities = Connection.CAPABILITY_SUPPORT_HOLD or
                Connection.CAPABILITY_HOLD or
                Connection.CAPABILITY_MERGE_CONFERENCE or
                Connection.CAPABILITY_SWAP_CONFERENCE
        if (request?.accountHandle?.id == BaresipService.SIP_ACCOUNT_ID)
            connection.connectionProperties = Connection.PROPERTY_SELF_MANAGED

        if (!pstnCall) {
            connection.audioModeIsVoip = true
            if (BaresipService.isServiceRunning && BaresipService.isNativeReady)
                BaresipService.instance?.runCall(uap, sipUri, conferenceCall, videoCall, onHoldCallp)
            else {
                val baresipService = Intent(this, BaresipService::class.java).apply {
                    action = "Start Call"
                    putExtra("uap", uap)
                    putExtra("uri", sipUri)
                    putExtra("conferenceCall", conferenceCall)
                    putExtra("videoCall", videoCall)
                    putExtra("onHoldCallp", onHoldCallp)
                }
                ContextCompat.startForegroundService(this, baresipService)
            }
        }

        connection.setDialing()
        return connection
    }

    override fun onCreateOutgoingConnectionFailed(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ) {
        Log.e(TAG, "onCreateOutgoingConnectionFailed")
        pendingOutgoingConnection = null
    }

    inner class BaresipConnection(val uap: Long, var callp: Long) : Connection() {

        var isDisconnecting = false
        private var isDestroyed = false

        fun safeDestroy() {
            if (!isDestroyed) {
                isDestroyed = true
                destroy()
            }
        }

        override fun onAnswer() {
            Log.d(TAG, "Telecom Connection onAnswer $callp")
            val answerIntent = Intent(this@ConnectionService, BaresipService::class.java)
            answerIntent.action = "Call Answer"
            answerIntent.putExtra("uap", uap)
            answerIntent.putExtra("callp", callp)
            try {
                startService(answerIntent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start service for Call Answer: $e")
            }
            val intent = Intent(this@ConnectionService, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            intent.putExtra("action", "call answer")
            intent.putExtra("callp", callp)
            startActivity(intent)
            BaresipService.instance?.updateStatusNotification()
            setActive()
        }

        override fun onReject() {
            if (isDestroyed) return
            isDestroyed = true
            Log.d(TAG, "Telecom Connection onReject $callp")
            val u = uap
            val c = callp
            CoroutineScope(Dispatchers.IO).launch {
                if (Call.ofCallp(c) != null)
                    Api.ua_hangup(u, c, 486, "Rejected")
            }
            setDisconnected(DisconnectCause(DisconnectCause.REJECTED))
            connections.remove(callp)
            destroy()
        }

        override fun onDisconnect() {
            if (isDestroyed) return
            isDestroyed = true

            val now = System.currentTimeMillis()
            if (now - lastDisconnectTime < 500) return
            lastDisconnectTime = now

            Log.d(TAG, "Telecom Connection onDisconnect $callp")

            if (callp == 0L) {
                pendingOutgoingConnection = null
                setDisconnected(DisconnectCause(DisconnectCause.CANCELED))
                destroy()
                return
            }

            val u = uap
            val c = callp
            CoroutineScope(Dispatchers.IO).launch {
                if (Call.ofCallp(c) != null)
                    Api.ua_hangup(u, c, 0, "")
            }

            setDisconnected(DisconnectCause(DisconnectCause.LOCAL))
            connections.remove(callp)
            destroy()
        }

        override fun onAbort() {
            if (isDestroyed) return
            isDestroyed = true
            Log.d(TAG, "Telecom Connection onAbort $callp")
            if (callp != 0L) {
                val u = uap
                val c = callp
                CoroutineScope(Dispatchers.IO).launch {
                    if (Call.ofCallp(c) != null)
                        Api.ua_hangup(u, c, 0, "")
                }
                connections.remove(callp)
            }
            else
                pendingOutgoingConnection = null
            setDisconnected(DisconnectCause(DisconnectCause.CANCELED))
            destroy()
        }

        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun onCallAudioStateChanged(state: CallAudioState?) {
            if (state == null || isDisconnecting || getState() == STATE_DISCONNECTED) return
            super.onCallAudioStateChanged(state)
            Log.d(TAG, "onCallAudioStateChanged: $state")
            state.let {
                if (BaresipService.isMicMuted != it.isMuted) {
                    BaresipService.setMicMute(it.isMuted)
                    BaresipService.postServiceEvent(
                        ServiceEvent(
                            "mic muted,${it.isMuted}",
                            arrayListOf(uap, callp),
                            System.nanoTime()
                        )
                    )
                }
                val isSpeaker = it.route == CallAudioState.ROUTE_SPEAKER
                val call = Call.ofCallp(callp)
                val status = call?.status?.value ?: "idle"
                val hasPendingOrActiveConnection = connections.isNotEmpty() || pendingOutgoingConnection != null
                if (isSpeaker != BaresipService.speakerPhone && (status != "connected" || hasPendingOrActiveConnection)) {
                    if (status != "connected") {
                        Log.d(
                            TAG,
                            "Suppressing speaker update,$isSpeaker during call setup " +
                                "(status=$status, intent=${BaresipService.speakerPhone})"
                        )
                        return@let
                    }
                }
                if (status == "connected" && BaresipService.speakerPhone != isSpeaker) {
                    Log.d(TAG, "Syncing speakerPhone variable to hardware state: $isSpeaker")
                    BaresipService.speakerPhone = isSpeaker
                }
                BaresipService.postServiceEvent(
                    ServiceEvent("speaker update,$isSpeaker", arrayListOf(uap, callp), System.nanoTime())
                )
            }
        }

        override fun onHold() {
            Log.d(TAG, "Telecom Connection onHold $callp")
            val call = Call.ofCallp(callp)
            if (call != null) {
                if (!call.conferenceCall) {
                    // 1. Force SIP Signaling
                    if (Api.call_hold(call.callp, true)) {
                        // 2. Sync Call object state
                        call.onhold = true
                        call.callOnHold.value = true
                        call.showOnHoldNotice.value = true
                        // 3. Tell Telecom the move is complete
                        setOnHold()
                    }
                    else
                        Log.e(TAG, "SIP Hold failed for $callp")
                }
                else
                    setOnHold()
            }
        }

        override fun onUnhold() {
            Log.d(TAG, "Telecom Connection onUnhold $callp")
            val call = Call.ofCallp(callp)
            if (call != null) {
                if (!call.conferenceCall) {
                    // 1. Force SIP Signaling
                    if (Api.call_hold(call.callp, false)) {
                        // 2. Sync Call object state
                        call.onhold = false
                        call.callOnHold.value = false
                        call.showOnHoldNotice.value = false
                        // 3. Tell Telecom we are active
                        setActive()
                    }
                    else
                        Log.e(TAG, "SIP Resume failed for $callp")
                }
                else
                    setActive()
            }
        }

        override fun onPlayDtmfTone(c: Char) {
            Log.d(TAG, "Telecom Connection onPlayDtmfTone $c")
            if (callp != 0L) {
                val call = Call.ofCallp(callp)
                call?.sendDigit(c)
            }
        }
    }
}
