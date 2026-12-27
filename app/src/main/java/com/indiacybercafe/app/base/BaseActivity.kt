package com.indiacybercafe.app.base

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * BaseActivity provides unified global functionality across all app activities:
 * - Edge-to-Edge transparency with light status bar and navigation bar styling.
 * - Window Insets handling for status bar & navigation bar spacing.
 * - Standardized header and back navigation setup.
 */
abstract class BaseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initEdgeToEdge()
    }

    /**
     * Initializes edge-to-edge transparent system bars with dark icons suitable
     * for the global light background (#F8FAFC).
     */
    protected open fun initEdgeToEdge() {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
    }

    /**
     * Applies system window insets (status bar top padding, navigation bar bottom padding)
     * to the root layout so UI elements stay properly spaced.
     */
    protected fun applyWindowInsets(rootView: View) {
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    /**
     * Utility to set up screen header title and back navigation view.
     */
    protected fun setupHeader(
        titleView: TextView? = null,
        backButtonView: View? = null,
        titleText: String? = null,
        onBackClick: (() -> Unit)? = null
    ) {
        titleText?.let { titleView?.text = it }
        backButtonView?.let { setupBackNavigation(it, onBackClick) }
    }

    /**
     * Utility to bind back navigation to a view (e.g. back button / back text).
     */
    protected fun setupBackNavigation(backButtonView: View, onBackClick: (() -> Unit)? = null) {
        backButtonView.setOnClickListener {
            if (onBackClick != null) {
                onBackClick()
            } else {
                onBackPressedDispatcher.onBackPressed()
            }
        }
    }

    /**
     * Utility to handle custom back button behavior via onBackPressedDispatcher.
     */
    protected fun handleCustomBackPress(action: () -> Unit) {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                action()
            }
        })
    }
}