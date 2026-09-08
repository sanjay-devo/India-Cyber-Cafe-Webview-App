package com.indiacybercafe.app

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.indiacybercafe.app.databinding.ActivityComingSoonBinding

class ComingSoonActivity : AppCompatActivity() {

    private lateinit var binding: ActivityComingSoonBinding
    private var pulseAnimator: AnimatorSet? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        
        binding = ActivityComingSoonBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Setup Toolbar as ActionBar for back navigation
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setDisplayShowHomeEnabled(true)

        binding.toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        binding.btnContinueExternal.setOnClickListener {
            val url = "https://b.indiacybercafe.com/"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        }

        startPulseAnimation()
    }

    private fun startPulseAnimation() {
        // Accessibility check for reduced motion
        val duration = 1800L
        
        val scaleX = ObjectAnimator.ofFloat(binding.btnContinueExternal, View.SCALE_X, 1f, 1.04f, 1f)
        val scaleY = ObjectAnimator.ofFloat(binding.btnContinueExternal, View.SCALE_Y, 1f, 1.04f, 1f)
        
        // Animate elevation for the glow effect if supported
        val elevation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ObjectAnimator.ofFloat(binding.btnContinueExternal, "elevation", 6f, 14f, 6f)
        } else {
            ObjectAnimator.ofFloat(binding.btnContinueExternal, "translationZ", 0f, 8f, 0f)
        }

        pulseAnimator = AnimatorSet().apply {
            playTogether(scaleX, scaleY, elevation)
            this.duration = duration
            interpolator = AccelerateDecelerateInterpolator()
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    animation.start() // Loop manually for better control
                }
            })
            start()
        }
    }

    override fun onDestroy() {
        pulseAnimator?.cancel()
        super.onDestroy()
    }
}