package com.example.pluginb

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.ui.Messages

class StopWebServerAction : AnAction("Stop Web Server") {

    override fun actionPerformed(e: AnActionEvent) {
        WebServerService.getInstance().stopServer()
        Messages.showInfoMessage("Web server stopped", "Plugin B")
    }
}