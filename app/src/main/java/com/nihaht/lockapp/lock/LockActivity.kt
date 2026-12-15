package com.nihaht.lockapp.lock

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.nihaht.lockapp.appContainer
import com.nihaht.lockapp.service.HabitBlock
import com.nihaht.lockapp.ui.components.BiometricHelper
import com.nihaht.lockapp.ui.theme.LockAppTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Pantalla que se muestra encima de una app bloqueada. Vive en su propia
 * tarea, excluida de recientes y con FLAG_SECURE (sin capturas ni miniaturas).
 */
class LockActivity : FragmentActivity() {

    private val viewModel: LockViewModel by viewModels()
    private lateinit var biometricPrompt: BiometricPrompt
    private var biometricShowing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()

        biometricPrompt = BiometricHelper.createPrompt(
            activity = this,
            onSuccess = { viewModel.onBiometricSuccess() },
            onFinished = { biometricShowing = false },
        )

        // Atrás nunca vuelve a la app bloqueada: lleva a la pantalla de inicio.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })

        if (!handleIntent(intent)) return

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appContainer.errors.messages.collect { text ->
                    Toast.makeText(this@LockActivity, text, Toast.LENGTH_LONG).show()
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.map { it.unlocked }.distinctUntilChanged().collect { unlocked ->
                    if (unlocked) finish()
                }
            }
        }

        setContent {
            LockAppTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val entry by viewModel.entry.state.collectAsStateWithLifecycle()

                // Lanza la huella automáticamente una vez por app, si está permitida.
                val pauseActive = state.pauseEnabled && !state.pausePassed
                LaunchedEffect(state.packageName, state.ready, state.biometricAvailable, pauseActive) {
                    if (state.ready && state.biometricAvailable && !pauseActive && entry.lockoutRemainingMs == 0L) {
                        showBiometric()
                    }
                }

                LockScreen(
                    state = state,
                    entry = entry,
                    controller = viewModel.entry,
                    onBiometric = ::showBiometric,
                    onPauseContinue = viewModel::onPauseContinue,
                    onGoHome = ::goHome,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?): Boolean {
        val packageName = intent?.getStringExtra(EXTRA_PACKAGE)
        if (packageName.isNullOrEmpty()) {
            finish()
            return false
        }
        val block = intent.getStringExtra(EXTRA_BLOCK)?.let { name ->
            HabitBlock.entries.firstOrNull { it.name == name }
        }
        viewModel.load(
            packageName,
            intent.getBooleanExtra(EXTRA_USE_MASTER, false),
            intent.getBooleanExtra(EXTRA_PAUSE, false),
            block,
        )
        return true
    }

    private fun showBiometric() {
        val state = viewModel.state.value
        if (!state.biometricAvailable || biometricShowing || isFinishing) return
        biometricShowing = true
        try {
            biometricPrompt.authenticate(BiometricHelper.promptInfo("Desbloquear ${state.appLabel}"))
        } catch (e: Exception) {
            biometricShowing = false
            appContainer.errors.report("No se pudo usar la huella; usa el PIN", e)
        }
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(home)
        } catch (e: Exception) {
            appContainer.errors.report("No se pudo ir a la pantalla de inicio", e)
        }
        finish()
    }

    companion object {
        private const val EXTRA_PACKAGE = "com.nihaht.lockapp.extra.PACKAGE"
        private const val EXTRA_USE_MASTER = "com.nihaht.lockapp.extra.USE_MASTER"
        private const val EXTRA_PAUSE = "com.nihaht.lockapp.extra.PAUSE"
        private const val EXTRA_BLOCK = "com.nihaht.lockapp.extra.BLOCK"

        fun intent(
            context: Context,
            packageName: String,
            useMaster: Boolean = false,
            pauseAllowed: Boolean = false,
        ): Intent =
            Intent(context, LockActivity::class.java)
                .putExtra(EXTRA_PACKAGE, packageName)
                .putExtra(EXTRA_USE_MASTER, useMaster)
                .putExtra(EXTRA_PAUSE, pauseAllowed)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
                )

        /** Pantalla de modo foco u horario nocturno: no se desbloquea con PIN. */
        fun blockIntent(context: Context, packageName: String, block: HabitBlock): Intent =
            intent(context, packageName).putExtra(EXTRA_BLOCK, block.name)
    }
}
