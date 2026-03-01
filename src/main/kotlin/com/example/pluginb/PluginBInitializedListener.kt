package com.example.pluginb

import com.intellij.ide.ApplicationInitializedListener
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.project.ProjectManagerListener

class PluginBInitializedListener : ApplicationInitializedListener {

    private val log = Logger.getInstance(PluginBInitializedListener::class.java)
    private val pluginAActionId = "com.example.plugina.LineCountAction"

    override fun componentsInitialized() {
        log.info("🚀 PluginB initializing...")

        ApplicationManager.getApplication().invokeLater {
            // 1. 启动 Web 服务器
            WebServerService.getInstance().startServer(8080)
            log.info("✅ Web server started")

            // 2. 监听项目打开事件
            setupProjectListener()

            // 3. 检查当前是否有项目
            checkCurrentProject()
        }
    }

    private fun setupProjectListener() {
        val connection = ApplicationManager.getApplication().messageBus.connect()
        connection.subscribe(ProjectManager.TOPIC, object : ProjectManagerListener {
            override fun projectOpened(project: Project) {
                log.info("📂 Project opened: ${project.name}")
                startResultListener(project)
            }
        })
        log.info("✅ Project listener setup complete")
    }

    private fun checkCurrentProject() {
        val project = ProjectManager.getInstance().openProjects.firstOrNull()
        if (project != null) {
            log.info("📂 Found existing project: ${project.name}")
            startResultListener(project)
        } else {
            log.info("📂 No open project yet, waiting for project to open")
        }
    }

    private fun startResultListener(project: Project) {
        log.info("🔍 Attempting to start result listener for project: ${project.name}")

        // 检查 PluginA 的 Action 是否存在
        val action = ActionManager.getInstance().getAction(pluginAActionId)
        log.info("🔍 PluginA action exists: ${action != null}")

        if (action == null) {
            log.warn("⚠️ PluginA action not found, cannot start listener")
            return
        }

        ApplicationManager.getApplication().invokeLater {
            try {
                ResultListenerService.getInstance().startListening(project)
                log.info("✅ Result listener started successfully for project: ${project.name}")

                // 简单验证：打印一条日志说明监听器已启动
                log.info("🔍 Listener should now be active")

            } catch (e: Exception) {
                log.error("❌ Failed to start result listener", e)
            }
        }
    }
}