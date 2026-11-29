package com.zora.chat

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import org.webrtc.*
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * One-to-one WebRTC call screen. Firestore is used only for authenticated signaling;
 * media travels peer-to-peer (or through a configured TURN relay).
 */
class WebRtcCallActivity : Activity() {
    private val db by lazy { FirebaseFirestore.getInstance() }
    private lateinit var callRef: DocumentReference
    private var callId = ""
    private var caller = false
    private var videoCall = false
    private var isDark = true
    private var localUid = ""
    private var remoteUid = ""
    private var factory: PeerConnectionFactory? = null
    private var peer: PeerConnection? = null
    private var egl: EglBase? = null
    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var cameraCapturer: CameraVideoCapturer? = null
    private var videoSource: VideoSource? = null
    private var localAudio: AudioTrack? = null
    private var localAudioSource: AudioSource? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var localVideo: VideoTrack? = null
    private var callListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var descriptionListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var answerListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var candidateListener: com.google.firebase.firestore.ListenerRegistration? = null
    private val pendingRemoteCandidates = ConcurrentLinkedQueue<IceCandidate>()
    private var remoteDescriptionReady = false
    private var muted = false
    private var cameraEnabled = true
    private var speakerEnabled = true
    private var started = false
    private var connected = false
    private var ending = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val connectionTimeout = Runnable { if (!connected && !isFinishing) endCall("failed") }
    private var previousAudioMode = AudioManager.MODE_NORMAL
    private var previousSpeakerphone = false
    private lateinit var status: TextView
    private lateinit var controls: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        callId = intent.getStringExtra("callId").orEmpty()
        caller = intent.getBooleanExtra("caller", false)
        videoCall = intent.getStringExtra("type") == "video"
        isDark = intent.getBooleanExtra("isDark", true)
        localUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        remoteUid = intent.getStringExtra("remoteUid").orEmpty()
        if (callId.isBlank() || localUid.isBlank() || remoteUid.isBlank()) { finish(); return }
        callRef = db.collection("calls").document(callId)
        val pageColor = if (isDark) android.graphics.Color.rgb(7, 21, 28) else android.graphics.Color.rgb(243, 247, 250)
        window.statusBarColor = pageColor
        window.navigationBarColor = pageColor
        buildUi()
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (videoCall) needed += Manifest.permission.CAMERA
        val missing = needed.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) ActivityCompat.requestPermissions(this, missing.toTypedArray(), 71)
        else startCall()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 18, 18, 24)
            setBackgroundColor(if (isDark) android.graphics.Color.rgb(7, 21, 28) else android.graphics.Color.rgb(243, 247, 250))
        }
        status = TextView(this).apply {
            text = if (videoCall) "Menghubungkan video..." else "Menghubungkan panggilan..."
            textSize = 18f
            setTextColor(if (isDark) android.graphics.Color.WHITE else android.graphics.Color.rgb(20, 40, 59))
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                if (isDark) intArrayOf(0xDD23414B.toInt(), 0xCC142938.toInt())
                else intArrayOf(0xF7FFFFFF.toInt(), 0xDDEAF5F7.toInt())
            ).apply {
                cornerRadius = 42f
                setStroke(1, if (isDark) 0x6657D7C3.toInt() else 0x889BCBD1.toInt())
            }
            setPadding(18, 8, 18, 8)
        }
        root.addView(status, LinearLayout.LayoutParams(-1, 56))
        if (videoCall) {
            remoteRenderer = SurfaceViewRenderer(this).apply { setZOrderMediaOverlay(false) }
            root.addView(remoteRenderer, LinearLayout.LayoutParams(-1, 0, 1f))
            localRenderer = SurfaceViewRenderer(this).apply { setZOrderMediaOverlay(true) }
            root.addView(localRenderer, LinearLayout.LayoutParams(150, 210))
        }
        controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                if (isDark) intArrayOf(0xDD23414B.toInt(), 0xCC142938.toInt())
                else intArrayOf(0xF7FFFFFF.toInt(), 0xDDEAF5F7.toInt())
            ).apply {
                cornerRadius = 52f
                setStroke(1, if (isDark) 0x6657D7C3 else 0x889BCBD1.toInt())
            }
            setPadding(6, 5, 6, 5)
        }
        val controlParams = LinearLayout.LayoutParams(-1, 82).apply {
            topMargin = 18
        }
        root.addView(controls, controlParams)
        setContentView(root)
        addControl("Mute") {
            muted = !muted
            localAudio?.setEnabled(!muted)
            (it as Button).text = if (muted) "Unmute" else "Mute"
        }
        if (videoCall) addControl("Kamera") {
            cameraEnabled = !cameraEnabled
            localVideo?.setEnabled(cameraEnabled)
            (it as Button).text = if (cameraEnabled) "Kamera" else "Kamera mati"
        }
        if (videoCall) addControl("Balik kamera") {
            cameraCapturer?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
                override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                    runOnUiThread { status.text = if (isFrontCamera) "Kamera depan" else "Kamera belakang" }
                }
                override fun onCameraSwitchError(errorDescription: String) {
                    runOnUiThread { status.text = "Gagal mengganti kamera: $errorDescription" }
                }
            })
        }
        addControl("Speaker") {
            speakerEnabled = !speakerEnabled
            (getSystemService(AUDIO_SERVICE) as AudioManager).isSpeakerphoneOn = speakerEnabled
            (it as Button).text = if (speakerEnabled) "Speaker aktif" else "Speaker mati"
        }
        addControl("Akhiri") { endCall("ended") }
    }

    private fun addControl(label: String, action: (View) -> Unit) {
        val button = Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 10f
            setTextColor(if (isDark) android.graphics.Color.WHITE else android.graphics.Color.rgb(20, 40, 59))
            backgroundTintList = null
            background = GradientDrawable().apply {
                setColor(if (isDark) 0xCC315866.toInt() else 0xE4D8EDF1.toInt())
                cornerRadius = 30f
                setStroke(1, if (isDark) 0x6657D7C3 else 0x889BCBD1.toInt())
            }
            elevation = 5f
            setOnClickListener(action)
        }
        val params = LinearLayout.LayoutParams(0, 58, 1f).apply {
            marginStart = 3
            marginEnd = 3
        }
        controls.addView(button, params)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 71) {
            if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) startCall()
            else {
                status.text = "Izin mikrofon/kamera diperlukan untuk panggilan."
                callRef.update("status", if (caller) "failed" else "permission_denied")
                finish()
            }
        }
    }

    private fun startCall() {
        if (started) return
        started = true
        status.text = "Menyiapkan koneksi aman..."
        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        previousAudioMode = audioManager.mode
        previousSpeakerphone = audioManager.isSpeakerphoneOn
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = speakerEnabled
        mainHandler.postDelayed(connectionTimeout, 45_000)
        egl = EglBase.create()
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(this).createInitializationOptions()
        )
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl!!.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl!!.eglBaseContext))
            .createPeerConnectionFactory()
        if (videoCall) {
            remoteRenderer?.init(egl!!.eglBaseContext, null)
            localRenderer?.init(egl!!.eglBaseContext, null)
            remoteRenderer?.setEnableHardwareScaler(true)
            localRenderer?.setEnableHardwareScaler(true)
        }
        callRef.addSnapshotListener { snap, error ->
            if (error != null || snap == null || !snap.exists()) { endCall("failed"); return@addSnapshotListener }
            val state = snap.getString("status").orEmpty()
            if (state in listOf("ended", "rejected", "missed", "failed", "permission_denied")) {
                status.text = when (state) { "rejected" -> "Panggilan ditolak"; "missed" -> "Tidak terjawab"; else -> "Panggilan berakhir" }
                finishAfterDelay()
            }
        }.also { callListener = it }
        val iceServers = mutableListOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
        )
        db.collection("app_config").document("webrtc").get().addOnSuccessListener { config ->
            val configured = config.get("iceServers") as? List<*>
            configured.orEmpty().forEach { raw ->
                val item = raw as? Map<*, *> ?: return@forEach
                val urls = item["urls"] as? List<*> ?: listOfNotNull(item["urls"] as? String)
                val username = item["username"] as? String
                val credential = item["credential"] as? String
                urls.filterIsInstance<String>().forEach { url ->
                    val builder = PeerConnection.IceServer.builder(url)
                    if (!username.isNullOrBlank()) builder.setUsername(username)
                    if (!credential.isNullOrBlank()) builder.setPassword(credential)
                    iceServers.add(builder.createIceServer())
                }
            }
            createPeer(iceServers)
        }.addOnFailureListener { createPeer(iceServers) }
    }

    private fun createPeer(iceServers: List<PeerConnection.IceServer>) {
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        peer = factory?.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                runOnUiThread {
                    status.text = when (state) {
                        PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED -> {
                            connected = true
                            mainHandler.removeCallbacks(connectionTimeout)
                            "Terhubung"
                        }
                        PeerConnection.IceConnectionState.CHECKING -> "Menghubungkan..."
                        PeerConnection.IceConnectionState.DISCONNECTED -> "Koneksi terputus, mencoba kembali..."
                        PeerConnection.IceConnectionState.FAILED -> "Koneksi gagal. Periksa jaringan/TURN."
                        else -> "Menunggu koneksi..."
                    }
                    if (state == PeerConnection.IceConnectionState.FAILED) endCall("failed")
                }
            }
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {}
            override fun onIceCandidate(candidate: IceCandidate) {
                val collection = if (caller) "callerCandidates" else "receiverCandidates"
                callRef.collection(collection).add(mapOf(
                    "sdpMid" to candidate.sdpMid, "sdpMLineIndex" to candidate.sdpMLineIndex,
                    "candidate" to candidate.sdp, "fromUid" to localUid
                ))
            }
            override fun onIceCandidatesRemoved(candidates: Array<IceCandidate>) {}
            override fun onAddStream(stream: MediaStream) {}
            override fun onRemoveStream(stream: MediaStream) {}
            override fun onDataChannel(channel: DataChannel) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver, streams: Array<MediaStream>) {
                val track = receiver.track()
                if (track is VideoTrack && videoCall) runOnUiThread { remoteRenderer?.let { track.addSink(it) } }
            }
            override fun onTrack(transceiver: RtpTransceiver) {
                val track = transceiver.receiver.track()
                if (track is VideoTrack && videoCall) runOnUiThread { remoteRenderer?.let { track.addSink(it) } }
            }
        })
        if (peer == null) { endCall("failed"); return }
        addLocalMedia()
        listenForRemoteCandidates()
        if (caller) createOffer() else listenForOffer()
    }

    private fun addLocalMedia() {
        val f = factory ?: return
        val connection = peer ?: return
        val audioConstraints = MediaConstraints()
        val audioSource = f.createAudioSource(audioConstraints)
        localAudioSource = audioSource
        val audioTrack = f.createAudioTrack("zora_audio_$callId", audioSource)
        localAudio = audioTrack
        connection.addTrack(audioTrack, listOf("zora_stream"))
        if (videoCall) {
            val enumerator = Camera2Enumerator(this)
            val camera = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                ?: enumerator.deviceNames.firstOrNull()
            if (camera != null) {
                cameraCapturer = enumerator.createCapturer(camera, null) as? CameraVideoCapturer
                videoSource = f.createVideoSource(false)
                val textureHelper = SurfaceTextureHelper.create("ZoraCamera", egl!!.eglBaseContext)
                surfaceTextureHelper = textureHelper
                cameraCapturer?.initialize(
                    textureHelper,
                    this, videoSource!!.capturerObserver
                )
                cameraCapturer?.startCapture(640, 480, 24)
                val videoTrack = f.createVideoTrack("zora_video_$callId", videoSource)
                localVideo = videoTrack
                localRenderer?.let { videoTrack.addSink(it) }
                connection.addTrack(videoTrack, listOf("zora_stream"))
            }
        }
    }

    private fun createOffer() {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", videoCall.toString()))
        }
        peer?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription) {
                peer?.setLocalDescription(object : SdpObserverAdapter() {
                    override fun onSetSuccess() {
                        callRef.update(mapOf("offerSdp" to mapOf("type" to desc.type.canonicalForm(), "sdp" to desc.description),
                            "mediaStartedAt" to FieldValue.serverTimestamp()))
                            .addOnFailureListener { status.text = "Gagal mengirim penawaran koneksi."; endCall("failed") }
                    }
                    override fun onSetFailure(error: String) { status.text = "Gagal menyiapkan koneksi: $error"; endCall("failed") }
                }, desc)
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(error: String) { status.text = "Offer gagal: $error"; endCall("failed") }
            override fun onSetFailure(error: String) { status.text = "SDP gagal: $error"; endCall("failed") }
        }, constraints)
        listenForAnswer()
    }

    private fun listenForOffer() {
        descriptionListener = callRef.addSnapshotListener { snap, error ->
            val offer = snap?.get("offerSdp") as? Map<*, *> ?: return@addSnapshotListener
            if (error != null || peer?.remoteDescription != null) return@addSnapshotListener
            val type = SessionDescription.Type.fromCanonicalForm(offer["type"] as? String ?: "offer")
            val desc = SessionDescription(type, offer["sdp"] as? String ?: return@addSnapshotListener)
            peer?.setRemoteDescription(object : SdpObserverAdapter() {
                override fun onSetSuccess() {
                    remoteDescriptionReady = true
                    drainCandidates()
                    val constraints = MediaConstraints()
                    peer?.createAnswer(object : SdpObserverAdapter() {
                        override fun onCreateSuccess(answer: SessionDescription) {
                            peer?.setLocalDescription(object : SdpObserverAdapter() {
                                override fun onSetSuccess() {
                                    callRef.update("answerSdp", mapOf("type" to answer.type.canonicalForm(), "sdp" to answer.description))
                                        .addOnFailureListener { status.text = "Gagal mengirim jawaban koneksi."; endCall("failed") }
                                }
                                override fun onSetFailure(error: String) { status.text = "Jawaban koneksi gagal: $error"; endCall("failed") }
                            }, answer)
                        }
                        override fun onCreateFailure(error: String) { endCall("failed") }
                    }, constraints)
                }
            }, desc)
        }
    }

    private fun listenForAnswer() {
        answerListener = callRef.addSnapshotListener { snap, error ->
            val answer = snap?.get("answerSdp") as? Map<*, *> ?: return@addSnapshotListener
            if (error != null || peer?.remoteDescription != null) return@addSnapshotListener
            val desc = SessionDescription(SessionDescription.Type.fromCanonicalForm(answer["type"] as? String ?: "answer"),
                answer["sdp"] as? String ?: return@addSnapshotListener)
            peer?.setRemoteDescription(object : SdpObserverAdapter() {
                override fun onSetSuccess() { remoteDescriptionReady = true; drainCandidates() }
                override fun onSetFailure(error: String) { endCall("failed") }
            }, desc)
        }
    }

    private fun listenForRemoteCandidates() {
        val collection = if (caller) "receiverCandidates" else "callerCandidates"
        candidateListener = callRef.collection(collection).addSnapshotListener { snap, error ->
            if (error != null) return@addSnapshotListener
            snap?.documentChanges?.forEach { change ->
                if (change.type.name == "ADDED") {
                    val d = change.document
                    val candidate = IceCandidate(d.getString("sdpMid"), (d.getLong("sdpMLineIndex") ?: 0L).toInt(), d.getString("candidate").orEmpty())
                    if (remoteDescriptionReady) peer?.addIceCandidate(candidate) else pendingRemoteCandidates.add(candidate)
                }
            }
        }
    }

    private fun drainCandidates() {
        while (true) {
            val candidate = pendingRemoteCandidates.poll() ?: break
            peer?.addIceCandidate(candidate)
        }
    }

    private fun finishAfterDelay() {
        mainHandler.removeCallbacks(connectionTimeout)
        status.postDelayed({ finish() }, 1400)
    }

    private fun endCall(state: String) {
        if (isFinishing || ending) return
        ending = true
        mainHandler.removeCallbacks(connectionTimeout)
        status.text = "Mengakhiri panggilan..."
        callRef.update(mapOf("status" to state, "endedAt" to FieldValue.serverTimestamp()))
            .addOnCompleteListener { finish() }
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        endCall("ended")
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(connectionTimeout)
        callListener?.remove()
        descriptionListener?.remove()
        answerListener?.remove()
        candidateListener?.remove()
        try { cameraCapturer?.stopCapture() } catch (_: Exception) {}
        cameraCapturer?.dispose()
        localAudio?.dispose()
        localAudioSource?.dispose()
        localVideo?.dispose()
        videoSource?.dispose()
        surfaceTextureHelper?.dispose()
        peer?.close()
        peer?.dispose()
        factory?.dispose()
        localRenderer?.release()
        remoteRenderer?.release()
        egl?.release()
        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        audioManager.isSpeakerphoneOn = previousSpeakerphone
        audioManager.mode = previousAudioMode
        super.onDestroy()
    }

    private abstract class SdpObserverAdapter : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String) {}
        override fun onSetFailure(error: String) {}
    }
}
