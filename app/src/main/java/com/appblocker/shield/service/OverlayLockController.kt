package com.appblocker.shield.service

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.util.TypedValue
import android.view.ActionMode
import android.view.Gravity
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.appblocker.shield.R
import com.appblocker.shield.data.AppContainer
import com.appblocker.shield.data.ManualTypingGuard
import com.appblocker.shield.data.PasswordTier
import com.appblocker.shield.data.RelockPolicy
import com.appblocker.shield.data.UnlockSessionManager
import com.appblocker.shield.data.VerificationResult

/**
 * Full-screen system overlay lock window rendered via WindowManager (TYPE_APPLICATION_OVERLAY).
 * Immune to Android 12-16 and OEM background activity launch (BAL) restrictions.
 */
class OverlayLockController(private val context: Context) {

    private val appContext = context.applicationContext
    private val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rootView: View? = null
    private var cooldownRunnable: Runnable? = null

    @Volatile
    var isShowing: Boolean = false
        private set

    fun show(
        targetPackage: String,
        isSettingsGuard: Boolean,
        passwordTier: PasswordTier = PasswordTier.HARD,
        onGoHome: () -> Unit
    ): Boolean {
        if (isShowing) return true
        if (!Settings.canDrawOverlays(appContext)) return false

        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post {
                showOnMainThread(targetPackage, isSettingsGuard, passwordTier, onGoHome)
            }
            return true
        }
        return showOnMainThread(targetPackage, isSettingsGuard, passwordTier, onGoHome)
    }

    private fun showOnMainThread(
        targetPackage: String,
        isSettingsGuard: Boolean,
        passwordTier: PasswordTier,
        onGoHome: () -> Unit
    ): Boolean {
        if (isShowing) return true
        if (!Settings.canDrawOverlays(appContext)) return false

        val container = AppContainer.get(appContext)
        val passwordManager = container.passwordManager
        val sessionManager = container.unlockSessionManager

        val effectiveTier = if (isSettingsGuard) {
            if (passwordManager.hasUninstallPassword()) PasswordTier.UNINSTALL else PasswordTier.HARD
        } else if (passwordTier == PasswordTier.EASY && !passwordManager.hasEasyPassword()) {
            PasswordTier.HARD
        } else {
            passwordTier
        }

        val title = if (isSettingsGuard) {
            "Proteksi Anti-Uninstall"
        } else {
            container.installedAppsRepository.getAppName(targetPackage)
        }
        val subtitle = if (isSettingsGuard) {
            "Halaman Pengaturan atau Uninstall dilindungi oleh ${effectiveTier.label}."
        } else {
            when (container.preferencesRepository.relockPolicy.value) {
                RelockPolicy.AFTER_10_MINUTES ->
                    "Masukkan ${effectiveTier.label} untuk akses selama 10 menit."
                RelockPolicy.AFTER_5_MINUTES ->
                    "Masukkan ${effectiveTier.label} untuk akses selama 5 menit."
                else ->
                    "Masukkan ${effectiveTier.label} untuk membuka aplikasi ini."
            }
        }
        val iconDrawable = if (isSettingsGuard) {
            null
        } else {
            container.installedAppsRepository.getAppIcon(targetPackage)
        }

        val root = BackInterceptFrameLayout(appContext) {
            dismiss()
            onGoHome()
        }.apply {
            setBackgroundColor(COLOR_BACKGROUND)
            isFocusableInTouchMode = true
        }

        val scrollView = ScrollView(appContext).apply {
            isFillViewport = true
        }

        val content = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val padH = dp(24)
            val padV = dp(40)
            setPadding(padH, padV, padH, padV)
        }

        // Icon
        if (isSettingsGuard || iconDrawable == null) {
            val iconCircle = FrameLayout(appContext).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(COLOR_PRIMARY_CONTAINER)
                }
            }
            val iconView = ImageView(appContext).apply {
                setImageDrawable(ContextCompat.getDrawable(appContext, R.drawable.ic_shield))
                setColorFilter(COLOR_PRIMARY)
            }
            iconCircle.addView(
                iconView,
                FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER)
            )
            content.addView(
                iconCircle,
                LinearLayout.LayoutParams(dp(76), dp(76)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            )
        } else {
            val iconView = ImageView(appContext).apply {
                setImageDrawable(iconDrawable)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            content.addView(
                iconView,
                LinearLayout.LayoutParams(dp(76), dp(76)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            )
        }

        // Title
        val titleView = TextView(appContext).apply {
            text = title
            setTextColor(COLOR_TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        content.addView(
            titleView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(16)
            }
        )

        // Tier badge pill
        val badgeView = TextView(appContext).apply {
            text = effectiveTier.label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            val (badgeBg, badgeText) = when (effectiveTier) {
                PasswordTier.EASY -> COLOR_EASY_CONTAINER to COLOR_EASY_TEXT
                PasswordTier.UNINSTALL -> COLOR_UNINSTALL_CONTAINER to COLOR_UNINSTALL_TEXT
                PasswordTier.HARD -> COLOR_PRIMARY_CONTAINER to COLOR_PRIMARY_DARK
            }
            setTextColor(badgeText)
            setPadding(dp(12), dp(4), dp(12), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(badgeBg)
            }
        }
        content.addView(
            badgeView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(8)
            }
        )

        // Subtitle
        val subtitleView = TextView(appContext).apply {
            text = subtitle
            setTextColor(COLOR_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
        }
        content.addView(
            subtitleView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
        )

        // White rounded card
        val card = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(20)
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(Color.WHITE)
            }
            elevation = dp(2).toFloat()
        }

        val inputContainer = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(Color.WHITE)
                setStroke(dp(1), COLOR_BORDER)
            }
            setPadding(dp(14), dp(4), dp(6), dp(4))
        }

        lateinit var showPasteBlocked: () -> Unit
        lateinit var clearPasteBlockedIfShown: () -> Unit

        val noOpActionModeCallback = object : ActionMode.Callback {
            override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean = false
            override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean = false
            override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean = false
            override fun onDestroyActionMode(mode: ActionMode?) {}
        }

        val passwordInput = NoPasteEditText(appContext) { showPasteBlocked() }.apply {
            hint = effectiveTier.label
            setHintTextColor(COLOR_TEXT_SECONDARY)
            setTextColor(COLOR_TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_PASSWORD or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            transformationMethod = PasswordTransformationMethod.getInstance()
            isSingleLine = true
            isLongClickable = false
            setTextIsSelectable(false)
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            privateImeOptions = "nm"
            customSelectionActionModeCallback = noOpActionModeCallback
            customInsertionActionModeCallback = noOpActionModeCallback
            imeOptions = EditorInfo.IME_ACTION_DONE
            background = null
            filters = arrayOf(
                InputFilter { source, start, end, dest, dstart, dend ->
                    val oldText = dest.toString()
                    val inserted = source.subSequence(start, end)
                    val candidateNewText =
                        oldText.substring(0, dstart) + inserted + oldText.substring(dend)
                    if (ManualTypingGuard.isAllowedManualEdit(oldText, candidateNewText)) {
                        clearPasteBlockedIfShown()
                        null
                    } else {
                        showPasteBlocked()
                        dest.subSequence(dstart, dend)
                    }
                }
            )
        }

        var passwordVisible = false
        val toggleBtn = ImageButton(appContext).apply {
            setImageDrawable(ContextCompat.getDrawable(appContext, R.drawable.ic_visibility))
            setColorFilter(COLOR_TEXT_SECONDARY)
            background = null
            contentDescription = "Tampilkan password"
            setOnClickListener {
                passwordVisible = !passwordVisible
                val cursor = passwordInput.selectionEnd
                if (passwordVisible) {
                    passwordInput.transformationMethod = null
                    setImageDrawable(
                        ContextCompat.getDrawable(appContext, R.drawable.ic_visibility_off)
                    )
                } else {
                    passwordInput.transformationMethod = PasswordTransformationMethod.getInstance()
                    setImageDrawable(
                        ContextCompat.getDrawable(appContext, R.drawable.ic_visibility)
                    )
                }
                if (cursor >= 0) {
                    passwordInput.setSelection(cursor.coerceAtMost(passwordInput.text.length))
                }
            }
        }

        inputContainer.addView(
            passwordInput,
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )
        inputContainer.addView(
            toggleBtn,
            LinearLayout.LayoutParams(dp(44), dp(44))
        )
        card.addView(
            inputContainer,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val errorView = TextView(appContext).apply {
            setTextColor(COLOR_ERROR)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            visibility = View.GONE
        }
        showPasteBlocked = {
            errorView.text = ManualTypingGuard.PASTE_BLOCKED_MESSAGE
            errorView.visibility = View.VISIBLE
        }
        clearPasteBlockedIfShown = {
            if (errorView.text?.toString() == ManualTypingGuard.PASTE_BLOCKED_MESSAGE) {
                errorView.visibility = View.GONE
            }
        }
        card.addView(
            errorView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
        )

        val unlockBtn = Button(appContext).apply {
            text = "Buka Kunci"
            isAllCaps = false
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(COLOR_PRIMARY)
            }
        }
        card.addView(
            unlockBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply {
                topMargin = dp(16)
            }
        )

        val homeBtn = Button(appContext).apply {
            text = "Kembali ke Beranda"
            isAllCaps = false
            setTextColor(COLOR_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            background = null
            setOnClickListener {
                dismiss()
                onGoHome()
            }
        }
        card.addView(
            homeBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(44)
            ).apply {
                topMargin = dp(8)
            }
        )

        content.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(24)
            }
        )

        scrollView.addView(content)
        root.addView(
            scrollView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        fun updateLockoutUi() {
            val remaining = passwordManager.getRemainingLockoutSeconds()
            if (remaining > 0) {
                passwordInput.isEnabled = false
                unlockBtn.isEnabled = false
                unlockBtn.text = "Tunggu $remaining dtk"
                errorView.text = "Terkunci sementara. Coba lagi dalam $remaining detik."
                errorView.visibility = View.VISIBLE
                unlockBtn.backgroundTintList = ColorStateList.valueOf(COLOR_DISABLED)

                val next = Runnable { updateLockoutUi() }
                cooldownRunnable = next
                mainHandler.postDelayed(next, 1000L)
            } else {
                cooldownRunnable = null
                passwordInput.isEnabled = true
                unlockBtn.isEnabled = true
                unlockBtn.text = "Buka Kunci"
                unlockBtn.backgroundTintList = ColorStateList.valueOf(COLOR_PRIMARY)
                if (errorView.text.startsWith("Terkunci sementara")) {
                    errorView.visibility = View.GONE
                }
            }
        }

        fun attemptUnlock() {
            if (passwordManager.getRemainingLockoutSeconds() > 0) {
                updateLockoutUi()
                return
            }
            val entered = passwordInput.text?.toString().orEmpty()
            if (entered.isEmpty()) {
                errorView.text = "Masukkan password terlebih dahulu."
                errorView.visibility = View.VISIBLE
                return
            }
            when (val result = passwordManager.verifyPassword(entered, effectiveTier)) {
                VerificationResult.Success -> {
                    hideKeyboard(passwordInput)
                    val unlockKey = if (isSettingsGuard) {
                        UnlockSessionManager.SETTINGS_GUARD_KEY
                    } else {
                        targetPackage
                    }
                    sessionManager.markUnlocked(unlockKey)
                    dismiss()
                }
                is VerificationResult.WrongPassword -> {
                    passwordInput.setText("")
                    errorView.text = "Password salah. Sisa percobaan: ${result.attemptsRemaining}."
                    errorView.visibility = View.VISIBLE
                }
                is VerificationResult.LockedOut -> {
                    passwordInput.setText("")
                    updateLockoutUi()
                }
            }
        }

        unlockBtn.setOnClickListener { attemptUnlock() }
        passwordInput.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                attemptUnlock()
                true
            } else {
                false
            }
        }

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            gravity = Gravity.CENTER
        }

        return try {
            windowManager.addView(root, layoutParams)
            rootView = root
            isShowing = true
            updateLockoutUi()
            root.requestFocus()
            passwordInput.requestFocus()
            true
        } catch (e: Exception) {
            rootView = null
            isShowing = false
            false
        }
    }

    fun dismiss() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { dismissOnMainThread() }
            return
        }
        dismissOnMainThread()
    }

    private fun dismissOnMainThread() {
        cooldownRunnable?.let { mainHandler.removeCallbacks(it) }
        cooldownRunnable = null

        val view = rootView
        rootView = null
        isShowing = false
        if (view != null) {
            runCatching { windowManager.removeViewImmediate(view) }
        }
    }

    private fun hideKeyboard(view: View) {
        val imm = appContext.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            appContext.resources.displayMetrics
        ).toInt()
    }

    private class NoPasteEditText(
        context: Context,
        private val onPasteBlocked: () -> Unit
    ) : EditText(context) {
        override fun onTextContextMenuItem(id: Int): Boolean {
            return when (id) {
                android.R.id.paste, android.R.id.pasteAsPlainText -> {
                    onPasteBlocked()
                    false
                }
                android.R.id.copy, android.R.id.cut -> false
                else -> super.onTextContextMenuItem(id)
            }
        }

        override fun isSuggestionsEnabled(): Boolean = false
    }

    private class BackInterceptFrameLayout(
        context: Context,
        private val onBackPressed: () -> Unit
    ) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                onBackPressed()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    companion object {
        private val COLOR_BACKGROUND = Color.parseColor("#F6F7FB")
        private val COLOR_PRIMARY = Color.parseColor("#3949AB")
        private val COLOR_PRIMARY_DARK = Color.parseColor("#283593")
        private val COLOR_PRIMARY_CONTAINER = Color.parseColor("#E8EAF6")
        private val COLOR_EASY_CONTAINER = Color.parseColor("#DCFCE7")
        private val COLOR_EASY_TEXT = Color.parseColor("#14532D")
        private val COLOR_UNINSTALL_CONTAINER = Color.parseColor("#FEE2E2")
        private val COLOR_UNINSTALL_TEXT = Color.parseColor("#991B1B")
        private val COLOR_TEXT_PRIMARY = Color.parseColor("#111827")
        private val COLOR_TEXT_SECONDARY = Color.parseColor("#4B5563")
        private val COLOR_BORDER = Color.parseColor("#CBD5E1")
        private val COLOR_ERROR = Color.parseColor("#DC2626")
        private val COLOR_DISABLED = Color.parseColor("#9CA3AF")
    }
}
