package com.example.pluginb

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.ui.Messages
import com.intellij.ide.plugins.PluginManager
import com.intellij.openapi.extensions.PluginId

class StartWebServerAction : AnAction("Start Web Server") {

    override fun actionPerformed(e: AnActionEvent) {
        // 检查 PluginA 状态
        val pluginAId = PluginId.getId("com.example.plugina")
        val isPluginAInstalled = PluginManager.isPluginInstalled(pluginAId)

        try {
            WebServerService.getInstance().startServer(8080)

            val message = buildString {
                appendLine("✅ Web server started on port 8080")
                appendLine()
                appendLine("📊 Plugin A Status:")
                appendLine("  • Installed: $isPluginAInstalled")
                appendLine("  • Plugin ID: com.example.plugina")
                appendLine("  • Action ID: com.example.plugina.LineCountAction")
                appendLine()
                appendLine("📝 Test URLs:")
                appendLine("  • GET  http://localhost:8080/api/plugin-a/status")
                appendLine("  • POST http://localhost:8080/api/plugin-a/invoke")
                appendLine()
                appendLine("📦 Example curl command:")
                appendLine("""  curl -X POST http://localhost:8080/api/plugin-a/invoke \""")
                appendLine("""    -H "Content-Type: application/json" \""")
                appendLine("""    -d '{"filePath":"C:/path/to/your/file.java"}'""")
            }

            Messages.showInfoMessage(message, "Plugin B - Server Started")

        } catch (ex: Exception) {
            Messages.showErrorDialog(
                "Failed to start server: ${ex.message}",
                "Plugin B - Error"
            )
        }
    }
}