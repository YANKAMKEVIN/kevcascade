package dev.kevin.kit.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dev.kevin.kit.save.KeyValueStore
import java.io.File

/** Préférences Android ; `commit()` pour une écriture durable avant de rendre la main. */
class AndroidStore(
    context: Context,
    name: String,
) : KeyValueStore {
    private val prefs: SharedPreferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun read(key: String): String? = prefs.getString(key, null)

    @SuppressLint("ApplySharedPref")
    override fun write(
        key: String,
        value: String,
    ): Boolean = prefs.edit().putString(key, value).commit()

    @SuppressLint("ApplySharedPref")
    override fun remove(key: String) {
        prefs.edit().remove(key).commit()
    }
}

/**
 * Vibrations riches : primitives de composition (Android 11+, moteur haptique du S24 par exemple),
 * effets prédéfinis (Android 10), puis simples impulsions.
 */
class AndroidHaptics(
    context: Context,
) : Haptics {
    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private val rich: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            vibrator?.areAllPrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_TICK,
                VibrationEffect.Composition.PRIMITIVE_CLICK,
                VibrationEffect.Composition.PRIMITIVE_THUD,
            ) == true

    override fun tick() = primitive(PRIMITIVE_TICK, 0.35f, PREDEF_TICK, 6)

    override fun click() = primitive(PRIMITIVE_CLICK, 0.7f, PREDEF_CLICK, 14)

    override fun thud(strength: Float) =
        primitive(
            PRIMITIVE_THUD,
            0.4f + 0.6f * strength.coerceIn(0f, 1f),
            PREDEF_HEAVY,
            25 + (strength * 40).toInt(),
        )

    override fun success() {
        val v = vibrator ?: return
        if (rich && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            v.vibrate(
                VibrationEffect
                    .startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.5f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.75f, 70)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 70)
                    .compose(),
            )
        } else {
            oneShot(40)
        }
    }

    override fun failure() {
        val v = vibrator ?: return
        if (rich && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            v.vibrate(
                VibrationEffect
                    .startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.8f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.5f, 120)
                    .compose(),
            )
        } else {
            oneShot(60)
        }
    }

    private fun primitive(
        id: Int,
        scale: Float,
        predefined: Int,
        fallbackMs: Int,
    ) {
        val v = vibrator ?: return
        when {
            rich && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                v.vibrate(VibrationEffect.startComposition().addPrimitive(id, scale).compose())
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> v.vibrate(VibrationEffect.createPredefined(predefined))
            else -> oneShot(fallbackMs)
        }
    }

    private fun oneShot(ms: Int) {
        vibrator?.vibrate(VibrationEffect.createOneShot(ms.toLong(), VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private companion object {
        const val PRIMITIVE_TICK = 7
        const val PRIMITIVE_CLICK = 1
        const val PRIMITIVE_THUD = 2
        const val PREDEF_TICK = 2
        const val PREDEF_CLICK = 0
        const val PREDEF_HEAVY = 5
    }
}

/** Sons courts par SoundPool (faible latence, plusieurs à la fois), musique par MediaPlayer en boucle. */
class AndroidSounds(
    private val context: Context,
) : SoundPlayer {
    private val attributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    private val pool =
        SoundPool
            .Builder()
            .setMaxStreams(MAX_STREAMS)
            .setAudioAttributes(attributes)
            .build()
    private val ids = mutableMapOf<String, Int>()
    private val files = mutableMapOf<String, File>()
    private var music: MediaPlayer? = null
    private var musicName: String? = null
    private var suspended = false

    override suspend fun load(sounds: Map<String, ByteArray>) {
        val dir = File(context.cacheDir, "sons").apply { mkdirs() }
        for ((name, bytes) in sounds) {
            val f = File(dir, "$name.wav")
            if (!f.exists() || f.length() != bytes.size.toLong()) f.writeBytes(bytes)
            files[name] = f
            if (bytes.size < SHORT_SOUND_LIMIT) ids[name] = pool.load(f.absolutePath, 1)
        }
    }

    override fun play(
        name: String,
        volume: Float,
    ) {
        if (suspended || volume <= 0f) return
        val id = ids[name] ?: return
        pool.play(id, volume, volume, 1, 0, 1f)
    }

    override fun loop(
        name: String,
        volume: Float,
    ) {
        if (musicName == name && music != null) {
            music?.setVolume(volume, volume)
            return
        }
        stopLoop()
        val f = files[name] ?: return
        music =
            MediaPlayer().apply {
                setAudioAttributes(attributes)
                setDataSource(f.absolutePath)
                isLooping = true
                setVolume(volume, volume)
                prepare()
                if (!suspended) start()
            }
        musicName = name
    }

    override fun stopLoop() {
        music?.release()
        music = null
        musicName = null
    }

    override fun suspendAll(suspended: Boolean) {
        this.suspended = suspended
        if (suspended) {
            music?.takeIf { it.isPlaying }?.pause()
            pool.autoPause()
        } else {
            music?.start()
            pool.autoResume()
        }
    }

    private companion object {
        const val MAX_STREAMS = 8
        const val SHORT_SOUND_LIMIT = 1_000_000
    }
}
