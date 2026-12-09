package com.zora.chat

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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
    private var remoteName = "Pengguna ZORA"
    private var remoteVideoHint: TextView? = null
    private var localVideoHint: TextView? = null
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
    private var connectedAtSaved = false
    private var connectedAtElapsed = 0L
    private var durationSeconds = 0L
    private var ending = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val connectionTimeout = Runnable {
        if (!connected && !isFinishing) {
            callRef.get().addOnSuccessListener { snapshot ->
                if (connected || isFinishing) return@addOnSuccessListener
                val state = snapshot.getString("status").orEmpty()
                endCall(if (state == "ringing") "missed" else "failed")
            }.addOnFailureListener { if (!connected && !isFinishing) endCall("failed") }
        }
    }
    private var previousAudioMode = AudioManager.MODE_NORMAL
    private var previousSpeakerphone = false
    private lateinit var status: TextView
    private lateinit var durationLabel: TextView
    private lateinit var controls: LinearLayout
    private val durationTicker = object : Runnable {
        override fun run() {
            if (!connected || ending || isFinishing) return
            durationSeconds = ((SystemClock.elapsedRealtime() - connectedAtElapsed) / 1000L).coerceAtLeast(0L)
            durationLabel.text = String.format(java.util.Locale.US, "%02d:%02d", durationSeconds / 60L, durationSeconds % 60L)
            mainHandler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        callId = intent.getStringExtra("callId").orEmpty()
        caller = intent.getBooleanExtra("caller", false)
        videoCall = intent.getStringExtra("type") == "video"
        isDark = intent.getBooleanExtra("isDark", true)
        localUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        remoteUid = intent.getStringExtra("remoteUid").orEmpty()
        remoteName = intent.getStringExtra("remoteName").orEmpty().ifBlank { "Pengguna ZORA" }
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
        val bg = if (isDark) android.graphics.Color.rgb(7, 13, 27) else android.graphics.Color.rgb(239, 245, 249)
        val primary = if (isDark) android.graphics.Color.WHITE else android.graphics.Color.rgb(20, 40, 59)
        val mutedTextColor = if (isDark) 0xFFB8C7D9.toInt() else 0xFF617789.toInt()
        val glass = if (isDark) 0xD91B2940.toInt() else 0xEFFFFFFF.toInt()
        val edge = if (isDark) 0x557DD3FC.toInt() else 0x779BCBD1.toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 18, 18, 24)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isDark) intArrayOf(0xFF101C32.toInt(), 0xFF070D1B.toInt())
                else intArrayOf(0xFFEAF3F7.toInt(), 0xFFF7FAFC.toInt())
            )
        }

        status = TextView(this).apply {
            text = if (videoCall) "MENGHUBUNGKAN VIDEO" else "MENGHUBUNGKAN PANGGILAN"
            textSize = 11f
            letterSpacing = .08f
            setTextColor(primary)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(glass)
                cornerRadius = 40f
                setStroke(1, edge)
            }
            setPadding(22, 0, 22, 0)
        }
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { setColor(glass); cornerRadius = 28f; setStroke(1, edge) }
            setPadding(8, 5, 16, 5)
        }
        val back = TextView(this).apply {
            text = "‹"
            textSize = 34f
            gravity = Gravity.CENTER
            setTextColor(primary)
            setPadding(8, 0, 14, 4)
            setOnClickListener { endCall("ended") }
        }
        topBar.addView(back, LinearLayout.LayoutParams(48, 52))
        val identityTitle = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        identityTitle.addView(TextView(this).apply {
            text = remoteName
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(primary)
            maxLines = 1
        })
        identityTitle.addView(TextView(this).apply {
            text = if (videoCall) "Panggilan video ZORA" else "Panggilan suara ZORA"
            textSize = 11f
            setTextColor(mutedTextColor)
        })
        topBar.addView(identityTitle, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(topBar, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 })
        root.addView(status, LinearLayout.LayoutParams(-1, 42).apply { bottomMargin = 5 })
        durationLabel = TextView(this).apply {
            text = "00:00"
            textSize = 18f
            letterSpacing = .08f
            gravity = Gravity.CENTER
            setTextColor(primary)
            visibility = View.GONE
        }
        root.addView(durationLabel, LinearLayout.LayoutParams(-1, 34).apply { bottomMargin = 8 })

        if (videoCall) {
            val videoStage = android.widget.FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    setColor(if (isDark) 0xFF050A13.toInt() else 0xFFDCE7ED.toInt())
                    cornerRadius = 28f
                    setStroke(1, edge)
                }
                clipToOutline = true
            }
            remoteRenderer = SurfaceViewRenderer(this).apply {
                setZOrderMediaOverlay(false)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setMirror(false)
            }
            videoStage.addView(remoteRenderer, android.widget.FrameLayout.LayoutParams(-1, -1))
            remoteVideoHint = TextView(this).apply {
                text = "Menunggu video dari $remoteName..."
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(primary)
                setPadding(24, 24, 24, 24)
                setBackgroundColor(0x66050A13)
            }
            videoStage.addView(remoteVideoHint, android.widget.FrameLayout.LayoutParams(-1, -1))
            localRenderer = SurfaceViewRenderer(this).apply {
                setZOrderMediaOverlay(true)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FIT)
                setMirror(true)
            }
            val pip = android.widget.FrameLayout.LayoutParams(
                (112 * resources.displayMetrics.density).toInt(),
                (158 * resources.displayMetrics.density).toInt(),
                Gravity.TOP or Gravity.END
            ).apply {
                topMargin = (14 * resources.displayMetrics.density).toInt()
                marginEnd = (14 * resources.displayMetrics.density).toInt()
            }
            localRenderer?.background = GradientDrawable().apply {
                setColor(0xFF1A2638.toInt())
                cornerRadius = 20f
                setStroke(2, 0xAAFFFFFF.toInt())
            }
            val localPreview = android.widget.FrameLayout(this).apply {
                background = GradientDrawable().apply { setColor(0xFF1A2638.toInt()); cornerRadius = 20f; setStroke(2, 0xAAFFFFFF.toInt()) }
                clipToOutline = true
            }
            localPreview.addView(localRenderer, android.widget.FrameLayout.LayoutParams(-1, -1))
            localVideoHint = TextView(this).apply {
                text = "Menyiapkan kamera..."
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(android.graphics.Color.WHITE)
                setBackgroundColor(0x88050A13.toInt())
            }
            localPreview.addView(localVideoHint, android.widget.FrameLayout.LayoutParams(-1, -1))
            videoStage.addView(localPreview, pip)
            root.addView(videoStage, LinearLayout.LayoutParams(-1, 0, 1f))
        } else {
            val identity = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            val avatar = TextView(this).apply {
                text = "Z"
                textSize = 46f
                setTextColor(primary)
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    if (isDark) intArrayOf(0xFF344A70.toInt(), 0xFF182840.toInt())
                    else intArrayOf(0xFFBBD5E4.toInt(), 0xFFE0EDF3.toInt())
                ).apply {
                    shape = GradientDrawable.OVAL
                    setStroke(2, edge)
                }
            }
            val avatarSize = (132 * resources.displayMetrics.density).toInt()
            identity.addView(avatar, LinearLayout.LayoutParams(avatarSize, avatarSize))
            identity.addView(TextView(this).apply {
                text = "Panggilan suara"
                textSize = 23f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(primary)
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 26 })
            identity.addView(TextView(this).apply {
                text = "ZORA CHAT"
                textSize = 12f
                letterSpacing = .16f
                setTextColor(mutedTextColor)
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
            root.addView(identity, LinearLayout.LayoutParams(-1, 0, 1f))
        }

        controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                setColor(glass)
                cornerRadius = 34f
                setStroke(1, edge)
            }
            setPadding(7, 7, 7, 7)
        }
        root.addView(controls, LinearLayout.LayoutParams(-1, 78).apply { topMargin = 16 })
        setContentView(root)

        addControl("Bisukan") {
            muted = !muted
            localAudio?.setEnabled(!muted)
            (it as TextView).text = if (muted) "Nyalakan suara" else "Bisukan"
            it.alpha = if (muted) .72f else 1f
        }
        if (videoCall) addControl("Kamera") {
            cameraEnabled = !cameraEnabled
            localVideo?.setEnabled(cameraEnabled)
            (it as TextView).text = if (cameraEnabled) "Kamera" else "Kamera mati"
            it.alpha = if (cameraEnabled) 1f else .72f
        }
        if (videoCall) addControl("Balik") {
            cameraCapturer?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
                override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                    runOnUiThread { status.text = if (isFrontCamera) "KAMERA DEPAN" else "KAMERA BELAKANG" }
                }
                override fun onCameraSwitchError(errorDescription: String) {
                    runOnUiThread { status.text = "GAGAL GANTI KAMERA" }
                }
            })
        }
        addControl("Suara luar") {
            speakerEnabled = !speakerEnabled
            (getSystemService(AUDIO_SERVICE) as AudioManager).isSpeakerphoneOn = speakerEnabled
            (it as TextView).text = if (speakerEnabled) "Suara luar" else "Suara ponsel"
            it.alpha = if (speakerEnabled) 1f else .72f
        }
        addControl("Akhiri", danger = true) { endCall("ended") }
    }

    private fun addControl(label: String, danger: Boolean = false, action: (View) -> Unit) {
        val button = TextView(this).apply {
            text = label
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(3, 0, 3, 0)
            setTextColor(if (!danger && !isDark) 0xFF20364D.toInt() else android.graphics.Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                when {
                    danger -> intArrayOf(0xFFE65B68.toInt(), 0xFFD94355.toInt())
                    isDark -> intArrayOf(0xDD344967.toInt(), 0xCC1C2B43.toInt())
                    else -> intArrayOf(0xFFF8FCFF.toInt(), 0xFFDDEAF2.toInt())
                }
            ).apply {
                cornerRadius = 22f
                setStroke(1, if (danger) 0x66FFFFFF else if (isDark) 0x557DD3FC else 0x779BCBD1)
            }
            elevation = 0f
            setOnClickListener(action)
        }
        controls.addView(button, LinearLayout.LayoutParams(0, 58, 1f).apply {
            marginStart = 3
            marginEnd = 3
        })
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
                            if (!connected) {
                                connected = true
                                connectedAtElapsed = SystemClock.elapsedRealtime()
                                durationLabel.visibility = View.VISIBLE
                                durationSeconds = 0L
                                durationLabel.text = "00:00"
                                mainHandler.post(durationTicker)
                                if (!connectedAtSaved) {
                                    connectedAtSaved = true
                                    callRef.update("connectedAt", FieldValue.serverTimestamp())
                                }
                            }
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
            override fun onAddStream(stream: MediaStream) {
                if (videoCall) runOnUiThread {
                    stream.videoTracks.firstOrNull()?.let { track ->
                        track.setEnabled(true)
                        remoteRenderer?.let { track.addSink(it) }
                        remoteVideoHint?.visibility = View.GONE
                    }
                }
            }
            override fun onRemoveStream(stream: MediaStream) {}
            override fun onDataChannel(channel: DataChannel) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver, streams: Array<MediaStream>) {
                val track = receiver.track()
                if (track is VideoTrack && videoCall) runOnUiThread {
                    track.setEnabled(true)
                    remoteRenderer?.let { track.addSink(it) }
                    remoteVideoHint?.visibility = View.GONE
                }
            }
            override fun onTrack(transceiver: RtpTransceiver) {
                val track = transceiver.receiver.track()
                if (track is VideoTrack && videoCall) runOnUiThread {
                    track.setEnabled(true)
                    remoteRenderer?.let { track.addSink(it) }
                    remoteVideoHint?.visibility = View.GONE
                }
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
                cameraCapturer = enumerator.createCapturer(camera, object : CameraVideoCapturer.CameraEventsHandler {
                    override fun onCameraError(errorDescription: String) { runOnUiThread { localVideoHint?.text = "Kamera tidak dapat digunakan"; localVideoHint?.visibility = View.VISIBLE } }
                    override fun onCameraDisconnected() { runOnUiThread { localVideoHint?.text = "Kamera terputus"; localVideoHint?.visibility = View.VISIBLE } }
                    override fun onCameraFreezed(errorDescription: String) { runOnUiThread { localVideoHint?.text = "Kamera terhenti"; localVideoHint?.visibility = View.VISIBLE } }
                    override fun onCameraOpening(cameraName: String) { runOnUiThread { localVideoHint?.text = "Menyiapkan kamera..."; localVideoHint?.visibility = View.VISIBLE } }
                    override fun onFirstFrameAvailable() { runOnUiThread { localVideoHint?.visibility = View.GONE } }
                    override fun onCameraClosed() {}
                }) as? CameraVideoCapturer
                videoSource = f.createVideoSource(false)
                val textureHelper = SurfaceTextureHelper.create("ZoraCamera", egl!!.eglBaseContext)
                surfaceTextureHelper = textureHelper
                cameraCapturer?.initialize(textureHelper, this, videoSource!!.capturerObserver)
                try {
                    cameraCapturer?.startCapture(640, 480, 24)
                } catch (error: Exception) {
                    localVideoHint?.text = "Kamera gagal dimulai"
                    localVideoHint?.visibility = View.VISIBLE
                }
                val videoTrack = f.createVideoTrack("zora_video_$callId", videoSource)
                localVideo = videoTrack
                localRenderer?.let { videoTrack.addSink(it) }
                connection.addTrack(videoTrack, listOf("zora_stream"))
            } else {
                localVideoHint?.text = "Kamera tidak ditemukan"
                localVideoHint?.visibility = View.VISIBLE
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
        mainHandler.removeCallbacks(durationTicker)
        status.postDelayed({ finish() }, 1400)
    }

    private fun endCall(state: String) {
        if (isFinishing || ending) return
        ending = true
        mainHandler.removeCallbacks(connectionTimeout)
        status.text = if (state == "missed") "Tidak dijawab" else "Mengakhiri panggilan..."
        mainHandler.removeCallbacks(durationTicker)
        if (connected) durationSeconds = ((SystemClock.elapsedRealtime() - connectedAtElapsed) / 1000L).coerceAtLeast(0L)
        callRef.update(mapOf("status" to state, "endedAt" to FieldValue.serverTimestamp()))
            .addOnCompleteListener {
                if (connected) callRef.update("durationSeconds", durationSeconds)
                finish()
            }
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        endCall("ended")
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(connectionTimeout)
        mainHandler.removeCallbacks(durationTicker)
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
