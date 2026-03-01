package com.example.pluginb

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.ui.Messages

class StartWebServerAction : AnAction("Start Web Server") {

    override fun actionPerformed(e: AnActionEvent) {
        try {
            // 调用 Service 启动服务器
            WebServerService.getInstance().startServer(8080)

            Messages.showInfoMessage(
                "Web server started on port 8080\n\n" +
                        "Try: http://localhost:8080/\n" +
                        "     http://localhost:8080/health\n" +
                        "     http://localhost:8080/test",
                "Plugin B - Success"
            )
        } catch (ex: Exception) {
            Messages.showErrorDialog(
                "Failed to start server: ${ex.message}",
                "Plugin B - Error"
            )
        }
    }
}