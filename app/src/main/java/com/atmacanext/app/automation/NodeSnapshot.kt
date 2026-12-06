package com.atmacanext.app.automation

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

data class NodeSnapshot(
    val text: String?,
    val contentDescription: String?,
    val viewId: String?,
    val className: String?,
    val clickable: Boolean,
    val enabled: Boolean,
    val bounds: Rect,
    val scrollable: Boolean = false,
    val selected: Boolean = false,
    val checked: Boolean = false,
    val editable: Boolean = false,
    val visible: Boolean = true,
    val clickLabel: String? = null,
    val stateLabel: String? = null,
)

fun AccessibilityNodeInfo.toSnapshot(readActionLabels: Boolean = false): NodeSnapshot {
    val rect = Rect()
    getBoundsInScreen(rect)
    return NodeSnapshot(
        text = text?.toString(),
        contentDescription = contentDescription?.toString(),
        viewId = viewIdResourceName,
        className = className?.toString(),
        clickable = isClickable,
        enabled = isEnabled,
        bounds = rect,
        scrollable = isScrollable,
        selected = isSelected,
        checked = isChecked,
        editable = isEditable,
        visible = isVisibleToUser,
        clickLabel = if (readActionLabels && isClickable) actionList.firstOrNull { it.id == AccessibilityNodeInfo.ACTION_CLICK }?.label?.toString() else null,
        stateLabel = if (readActionLabels && android.os.Build.VERSION.SDK_INT >= 30) stateDescription?.toString() else null,
    )
}
