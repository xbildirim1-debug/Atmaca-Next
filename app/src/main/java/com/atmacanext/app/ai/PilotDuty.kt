package com.atmacanext.app.ai

import com.atmacanext.app.automation.AutomationRuntimeState
import com.atmacanext.app.automation.XFlowStage
import com.atmacanext.app.domain.model.TaskType

/**
 * Decides which pauses Pilot may lift on its own.
 * A person, a locked screen, a permission dialog or an unconfirmed post stays paused.
 */
internal object PilotDuty {
    fun shouldAutoResume(message: String, runtime: AutomationRuntimeState? = null): Boolean {
        if (runtime?.taskType == TaskType.LINK_ENGAGEMENT &&
            runtime.flowStage in setOf(XFlowStage.OPEN_TARGET_LINK, XFlowStage.PERFORM_LINK_ACTION)) return false
        val lower = message.lowercase()
        val held = listOf(
            "kullanıcı",
            "kullanici",
            "bildirimden",
            "ekran kapandı",
            "ekran kapandi",
            "kilit",
            "izin",
            "belirsiz",
            "tekrar gönderil",
            "tekrar gonderil",
            "kontrol et",
            "durduruldu",
        )
        return held.none { it in lower }
    }
}
