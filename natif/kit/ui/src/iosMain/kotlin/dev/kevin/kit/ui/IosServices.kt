package dev.kevin.kit.ui

import dev.kevin.kit.save.KeyValueStore
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.Foundation.NSData
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.UIKit.UISelectionFeedbackGenerator

/** NSUserDefaults, synchronisé à chaque écriture. */
class IosStore : KeyValueStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun read(key: String): String? = defaults.stringForKey(key)

    override fun write(
        key: String,
        value: String,
    ): Boolean {
        defaults.setObject(value, key)
        return defaults.synchronize()
    }

    override fun remove(key: String) {
        defaults.removeObjectForKey(key)
    }
}

/** Taptic Engine : générateurs d'impact, de sélection et de notification d'UIKit. */
class IosHaptics : Haptics {
    private val selection = UISelectionFeedbackGenerator()
    private val light = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight)
    private val rigid = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleRigid)
    private val heavy = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy)
    private val notification = UINotificationFeedbackGenerator()

    override fun tick() {
        selection.selectionChanged()
    }

    override fun click() {
        rigid.impactOccurredWithIntensity(0.8)
    }

    override fun thud(strength: Float) {
        heavy.impactOccurredWithIntensity(0.4 + 0.6 * strength.coerceIn(0f, 1f).toDouble())
    }

    override fun success() {
        notification.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeSuccess)
    }

    override fun failure() {
        light.impactOccurredWithIntensity(1.0)
        notification.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeError)
    }
}

/**
 * Sons par AVAudioPlayer (plusieurs lecteurs par son court, pour que les graines se chevauchent),
 * session « ambient » : la musique de l'utilisateur continue et le bouton silence est respecté.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosSounds : SoundPlayer {
    private val players = mutableMapOf<String, List<AVAudioPlayer>>()
    private val next = mutableMapOf<String, Int>()
    private var music: AVAudioPlayer? = null
    private var musicName: String? = null
    private var suspended = false

    init {
        // La session s'active d'elle-même à la première lecture.
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, null)
    }

    override suspend fun load(sounds: Map<String, ByteArray>) {
        for ((name, bytes) in sounds) {
            val data = bytes.toNSData()
            val copies = if (bytes.size < SHORT_SOUND_LIMIT) VOICES else 1
            players[name] =
                (0 until copies).mapNotNull {
                    AVAudioPlayer(data, null).also { p -> p.prepareToPlay() }
                }
        }
    }

    override fun play(
        name: String,
        volume: Float,
    ) {
        if (suspended || volume <= 0f) return
        val list = players[name] ?: return
        if (list.isEmpty()) return
        val i = next[name] ?: 0
        next[name] = (i + 1) % list.size
        val p = list[i]
        p.volume = volume
        p.currentTime = 0.0
        p.play()
    }

    override fun loop(
        name: String,
        volume: Float,
    ) {
        if (musicName == name && music != null) {
            music?.volume = volume
            return
        }
        stopLoop()
        val p = players[name]?.firstOrNull() ?: return
        p.numberOfLoops = -1
        p.volume = volume
        if (!suspended) p.play()
        music = p
        musicName = name
    }

    override fun stopLoop() {
        music?.stop()
        music = null
        musicName = null
    }

    override fun suspendAll(suspended: Boolean) {
        this.suspended = suspended
        if (suspended) music?.pause() else music?.play()
    }

    private fun ByteArray.toNSData(): NSData =
        usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
        }

    private companion object {
        const val VOICES = 4
        const val SHORT_SOUND_LIMIT = 1_000_000
    }
}
