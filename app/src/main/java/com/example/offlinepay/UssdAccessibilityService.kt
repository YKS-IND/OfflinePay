package com.example.offlinepay

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class UssdAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!UssdState.isRunning || event == null) return

        val rootNode = rootInActiveWindow ?: return
        val dialogText = extractAllText(rootNode).lowercase()

        // Always stop if it asks for UPI PIN (Security boundary)
        if (dialogText.contains("pin") || dialogText.contains("mpin")) {
            UssdState.isRunning = false
            UssdState.step = 0
            return
        }

        // Match the current *99# menu screen and decide what to type
        val textToSend: String? = when {
            UssdState.step == 0 && dialogText.contains("send money") -> {
                UssdState.step = 1
                "1" // Option 1: Send Money
            }
            UssdState.step == 1 && dialogText.contains("mobile") -> {
                UssdState.step = 2
                "1" // Option 1: Send via Mobile Number
            }
            UssdState.step == 2 && (dialogText.contains("enter mobile") || dialogText.contains("mobile no")) -> {
                UssdState.step = 3
                UssdState.mobileNumber
            }
            UssdState.step == 3 && dialogText.contains("amount") -> {
                UssdState.step = 4
                UssdState.amount
            }
            UssdState.step == 4 && dialogText.contains("remark") -> {
                UssdState.step = 5
                "1" // Skip or enter simple remark
            }
            else -> null
        }

        if (textToSend != null) {
            fillAndSend(rootNode, textToSend)
        }
    }

    private fun fillAndSend(rootNode: AccessibilityNodeInfo, text: String) {
        // 1. Find the text input box in the USSD popup
        val inputNode = findNodeByClass(rootNode, "android.widget.EditText")
        if (inputNode != null) {
            val args = Bundle()
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            inputNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

            // 2. Find and click the "Send" button
            val sendButtons = rootNode.findAccessibilityNodeInfosByText("Send")
                .ifEmpty { rootNode.findAccessibilityNodeInfosByText("SEND") }
                .ifEmpty { rootNode.findAccessibilityNodeInfosByText("OK") }

            sendButtons.firstOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
    }

    private fun extractAllText(node: AccessibilityNodeInfo?): String {
        if (node == null) return ""
        val sb = StringBuilder()
        if (node.text != null) sb.append(node.text).append(" ")
        for (i in 0 until node.childCount) {
            sb.append(extractAllText(node.getChild(i)))
        }
        return sb.toString()
    }

    private fun findNodeByClass(node: AccessibilityNodeInfo?, className: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.className?.toString() == className) return node
        for (i in 0 until node.childCount) {
            val found = findNodeByClass(node.getChild(i), className)
            if (found != null) return found
        }
        return null
    }

    override fun onInterrupt() {
        UssdState.isRunning = false
    }
}