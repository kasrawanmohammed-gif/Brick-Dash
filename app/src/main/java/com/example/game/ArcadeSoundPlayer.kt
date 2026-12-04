package com.example.game

import android.media.AudioManager
import android.media.ToneGenerator

class ArcadeSoundPlayer {
  private val toneGenerator: ToneGenerator? =
    runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 42) }.getOrNull()

  fun play(event: GameSoundEvent, enabled: Boolean) {
    if (!enabled) return
    val tg = toneGenerator ?: return
    runCatching {
      when (event) {
        GameSoundEvent.PADDLE_BOUNCE -> tg.startTone(ToneGenerator.TONE_PROP_BEEP, 35)
        GameSoundEvent.WALL_BOUNCE -> tg.startTone(ToneGenerator.TONE_PROP_ACK, 20)
        GameSoundEvent.BRICK_BREAK -> tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 45)
        GameSoundEvent.BRICK_ARMOR_HIT -> tg.startTone(ToneGenerator.TONE_SUP_PIP, 25)
        GameSoundEvent.POWERUP_COLLECT -> tg.startTone(ToneGenerator.TONE_PROP_PROMPT, 90)
        GameSoundEvent.LIFE_LOST -> tg.startTone(ToneGenerator.TONE_PROP_NACK, 150)
        GameSoundEvent.STAGE_CLEAR -> tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 180)
      }
    }
  }

  fun release() {
    runCatching { toneGenerator?.release() }
  }
}
