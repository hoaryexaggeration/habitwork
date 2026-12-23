package com.habitwork.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.habitwork.app.AppContainer
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.domain.focus.FocusSessionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FocusTimerReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_FOCUS_PHASE_END = "com.habitwork.app.FOCUS_PHASE_END"

        /**
         * Handles a phase-end alarm or a recovery check. The active session is
         * reconciled with the monotonic clock. A phase change shows a phase alert,
         * completion shows the completion alert, and the next alarm is scheduled.
         */
        suspend fun handle(container: AppContainer) {
            val previous = container.focusRepository.getActiveSessionSnapshot()
            val current = container.recoverFocusSessionUseCase()
            if (current == null) {
                container.focusTimerScheduler.sync(null)
                return
            }
            if (current.status == FocusSessionStatus.RUNNING && previous != null &&
                (previous.currentPhase != current.currentPhase ||
                    previous.currentRound != current.currentRound)
            ) {
                container.focusTimerScheduler.notifyPhaseEnded(current)
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FOCUS_PHASE_END) return
        val pendingResult = goAsync()
        val app = context.applicationContext as HabitWorkApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handle(app.container)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
