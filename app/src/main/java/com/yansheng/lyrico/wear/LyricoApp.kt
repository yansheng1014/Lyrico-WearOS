package com.yansheng.lyrico.wear

import android.app.Application
import com.yansheng.lyrico.wear.audio.AudioTagRepository

class LyricoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AudioTagRepository.configureJAudioTagger()
    }
}
