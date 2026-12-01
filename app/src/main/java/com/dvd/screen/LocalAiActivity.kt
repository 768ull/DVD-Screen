package com.dvd.screen

import android.app.Activity
import android.app.ActivityManager
import android.os.PowerManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Native offline assistant. The app ships only the small runtime; model files
 * are optional, downloaded after an explicit tap, and kept in private storage.
 */
class LocalAiActivity : Activity() {
    private data class LocalModel(
        val title: String,
        val fileName: String,
        val url: String,
        val sizeLabel: String,
        val warning: String
    )

    private val models = listOf(
        LocalModel(
            "SmolLM2 135M — mais leve (143 MB)",
            "SmolLM2_135M_Instruct.litertlm",
            "https://huggingface.co/litert-community/SmolLM2-135M-Instruct/resolve/main/SmolLM2_135M_Instruct.litertlm",
            "143 MB",
            "É a opção mais leve; respostas simples e capacidade limitada."
        ),
        LocalModel(
            "SmolLM2 360M — equilíbrio (374 MB)",
            "SmolLM2_360M_instruct.litertlm",
            "https://huggingface.co/litert-community/SmolLM2-360M-Instruct/resolve/main/SmolLM2_360M_instruct.litertlm",
            "374 MB",
            "Maior e potencialmente mais capaz, mas também usa mais RAM."
        ),
        LocalModel(
            "Qwen3 0.6B INT4 — mais capaz (343 MB)",
            "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
            "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
            "343 MB",
            "Pode exigir bastante RAM durante a geração. Não é recomendado para aparelhos com pouca memória."
        )
    )

    private val worker = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val shuttingDown = AtomicBoolean(false)
    @Volatile private var engine: Engine? = null
    @Volatile private var conversation: Conversation? = null
    @Volatile private var loadedFileName: String? = null

    private lateinit var modelSpinner: Spinner
    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var chatMessages: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var inputText: EditText
    private lateinit var sendButton: Button
    private var selectedModelIndex = 0

    private val modelDirectory: File
        get() = File(filesDir, "offline-ai-models").apply { if (!exists()) mkdirs() }

    private fun modelFile(model: LocalModel = models[selectedModelIndex]) =
        File(modelDirectory, model.fileName)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(4, 10, 18)
        window.navigationBarColor = Color.rgb(4, 10, 18)
        buildInterface()
        showModelState()
        addMessage(
            "DVD IA",
            "Escolha um dos três modelos e baixe somente o que pretende usar. " +
                "Depois do download, a conversa funciona localmente, sem enviar mensagens para a internet."
        )
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(Color.rgb(4, 10, 18))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "DVD SCREEN • IA OFFLINE"
            textSize = 18f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        header.addView(title, LinearLayout.LayoutParams(0, dp(42), 1f))
        header.addView(makeButton("VOLTAR") { finish() })
        root.addView(header)

        val modelLabel = makeLabel("MODELO LOCAL")
        root.addView(modelLabel)
        modelSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@LocalAiActivity,
                android.R.layout.simple_spinner_item,
                models.map { it.title }
            ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            setOnItemSelectedListener(object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    selectedModelIndex = position
                    showModelState()
                }
            })
        }
        root.addView(modelSpinner, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(44)
        ))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        actions.addView(makeButton("BAIXAR") { downloadSelectedModel() },
            LinearLayout.LayoutParams(0, dp(42), 1f))
        actions.addView(makeButton("CARREGAR") { loadSelectedModel() },
            LinearLayout.LayoutParams(0, dp(42), 1f))
        actions.addView(makeButton("APAGAR") { deleteSelectedModel() },
            LinearLayout.LayoutParams(0, dp(42), 1f))
        root.addView(actions)

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        root.addView(progressBar, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(5)
        ))

        statusText = makeLabel("")
        statusText.textSize = 11f
        root.addView(statusText)

        val advisor = makeButton("ANALISAR E OTIMIZAR RECURSOS") {
            showPerformanceAdvice()
        }
        root.addView(advisor, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(40)
        ))

        chatScroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.rgb(8, 18, 30))
        }
        chatMessages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        chatScroll.addView(chatMessages)
        root.addView(chatScroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }
        inputText = EditText(this).apply {
            hint = "Pergunte sobre o aplicativo ou os 14 jogos..."
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.WHITE)
            textSize = 14f
            minLines = 2
            maxLines = 3
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setBackgroundColor(Color.rgb(20, 34, 50))
        }
        composer.addView(inputText, LinearLayout.LayoutParams(0, dp(54), 1f))
        sendButton = makeButton("ENVIAR") { sendMessage() }
        composer.addView(sendButton, LinearLayout.LayoutParams(dp(92), dp(54)))
        root.addView(composer)

        setContentView(root)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun makeLabel(textValue: String) = TextView(this).apply {
        text = textValue
        textSize = 12f
        setTextColor(Color.rgb(185, 210, 235))
        setPadding(dp(3), dp(4), dp(3), dp(4))
    }

    private fun makeButton(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 10f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(16, 76, 126))
            setOnClickListener { action() }
        }

    private fun showModelState() {
        if (!::statusText.isInitialized) return
        val model = models[selectedModelIndex]
        val file = modelFile(model)
        val state = if (file.isFile && file.length() > 1024L) {
            "Modelo baixado: " + model.sizeLabel + ". " + model.warning
        } else {
            "Ainda não baixado. Download opcional de " + model.sizeLabel +
                ". " + model.warning + " O primeiro download exige internet."
        }
        statusText.text = state
    }

    private fun downloadSelectedModel() {
        val model = models[selectedModelIndex]
        val destination = modelFile(model)
        if (destination.isFile && destination.length() > 1024L) {
            statusText.text = "Este modelo já está no aparelho. Toque em CARREGAR."
            return
        }
        progressBar.progress = 0
        progressBar.visibility = View.VISIBLE
        statusText.text = "Baixando " + model.title + " — somente porque você solicitou..."
        setModelControlsEnabled(false)
        worker.execute {
            val temporary = File(modelDirectory, model.fileName + ".part")
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(model.url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20000
                    readTimeout = 60000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "DVD-Screen-Android")
                }
                val code = connection.responseCode
                if (code !in 200..299) throw IllegalStateException("Servidor respondeu HTTP " + code)
                val expected = connection.contentLengthLong
                var received = 0L
                BufferedInputStream(connection.inputStream).use { input ->
                    FileOutputStream(temporary).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            if (shuttingDown.get()) throw InterruptedException("Download cancelado.")
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            received += count
                            if (expected > 0L) {
                                val percent = ((received * 100L) / expected).toInt().coerceIn(0, 100)
                                mainHandler.post { progressBar.progress = percent }
                            }
                        }
                        output.flush()
                        output.fd.sync()
                    }
                }
                if (received < 1024L || (expected > 0L && received != expected)) {
                    throw IllegalStateException("Download incompleto; o arquivo foi descartado.")
                }
                if (destination.exists()) destination.delete()
                if (!temporary.renameTo(destination)) {
                    throw IllegalStateException("Não foi possível salvar o modelo no armazenamento privado.")
                }
                mainHandler.post {
                    progressBar.progress = 100
                    statusText.text = "Download concluído. O modelo está salvo no aparelho e pode funcionar offline. Toque em CARREGAR."
                    setModelControlsEnabled(true)
                }
            } catch (error: Exception) {
                temporary.delete()
                mainHandler.post {
                    statusText.text = "Falha no download: " + (error.message ?: error.javaClass.simpleName)
                    setModelControlsEnabled(true)
                }
            } finally {
                connection?.disconnect()
                mainHandler.post { progressBar.visibility = View.GONE }
            }
        }
    }

    private fun loadSelectedModel() {
        val model = models[selectedModelIndex]
        val file = modelFile(model)
        if (!file.isFile || file.length() < 1024L) {
            statusText.text = "Baixe este modelo primeiro. Nenhum modelo é instalado junto com o APK."
            return
        }
        statusText.text = "Carregando a IA no processador do aparelho. A primeira abertura pode demorar..."
        setModelControlsEnabled(false)
        worker.execute {
            var newEngine: Engine? = null
            try {
                conversation?.close()
                conversation = null
                engine?.close()
                engine = null
                loadedFileName = null

                newEngine = Engine(
                    EngineConfig(
                        modelPath = file.absolutePath,
                        backend = Backend.CPU(),
                        cacheDir = cacheDir.absolutePath
                    )
                )
                newEngine.initialize()
                val newConversation = newEngine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(
                            "Você é a assistente local do DVD Screen. Responda em português do Brasil, " +
                                "de forma clara e prática. Ajude a usar o aplicativo Android DVD Screen, " +
                                "a animação do logo que rebate nas quatro paredes, os controles e os 14 " +
                                "minijogos nativos: Tanques, Rebatedor, Rebatedor duplo, Passagem, Corrida, " +
                                "Corrida 3 pistas, Túnel, Chuva de blocos, Linhas, Contra-ataque, Cobra, " +
                                "Travessia, Combinação e Blocos. Pode sugerir como reduzir consumo de CPU, " +
                                "RAM, bateria e aquecimento. Não diga que alterou configurações, código ou " +
                                "arquivos: você apenas conversa e orienta."
                        ),
                        samplerConfig = SamplerConfig(topK = 20, topP = 0.9, temperature = 0.65)
                    )
                )
                engine = newEngine
                conversation = newConversation
                loadedFileName = model.fileName
                newEngine = null
                mainHandler.post {
                    statusText.text = "IA pronta. A conversa usa o modelo salvo localmente; pode desligar a internet."
                    setModelControlsEnabled(true)
                    inputText.requestFocus()
                }
            } catch (error: Exception) {
                try { newEngine?.close() } catch (_: Exception) {}
                mainHandler.post {
                    statusText.text = "Não foi possível carregar o modelo: " +
                        (error.message ?: error.javaClass.simpleName)
                    setModelControlsEnabled(true)
                }
            }
        }
    }

    private fun sendMessage() {
        val prompt = inputText.text.toString().trim()
        if (prompt.isEmpty()) return
        if (conversation == null || loadedFileName != models[selectedModelIndex].fileName) {
            statusText.text = "Carregue o modelo selecionado antes de conversar."
            return
        }
        inputText.setText("")
        addMessage("Você", prompt)
        val response = addMessage("DVD IA", "")
        sendButton.isEnabled = false
        statusText.text = "A IA está respondendo localmente..."
        worker.execute {
            try {
                val activeConversation = conversation
                    ?: throw IllegalStateException("A conversa local não está carregada.")
                activeConversation.sendMessageAsync(prompt, object : MessageCallback {
                    override fun onMessage(message: Message) {
                        val part = message.toString()
                        if (part.isNotEmpty()) {
                            mainHandler.post {
                                response.append(part)
                                chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }
                            }
                        }
                    }

                    override fun onDone() {
                        mainHandler.post {
                            sendButton.isEnabled = true
                            statusText.text = "Resposta concluída sem enviar a conversa para a internet."
                        }
                    }

                    override fun onError(throwable: Throwable) {
                        mainHandler.post {
                            response.append("\nErro: " + (throwable.message ?: "falha na inferência"))
                            sendButton.isEnabled = true
                            statusText.text = "A inferência local encontrou um erro."
                        }
                    }
                })
            } catch (error: Exception) {
                mainHandler.post {
                    response.append("\nErro: " + (error.message ?: error.javaClass.simpleName))
                    sendButton.isEnabled = true
                    statusText.text = "Falha ao enviar a mensagem."
                }
            }
        }
    }

    private fun addMessage(author: String, body: String): TextView {
        val view = TextView(this).apply {
            text = if (body.isEmpty()) "$author: " else "$author: $body"
            textSize = 13f
            setTextColor(if (author == "Você") Color.WHITE else Color.rgb(150, 215, 255))
            setPadding(dp(4), dp(7), dp(4), dp(7))
        }
        chatMessages.addView(view, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }
        return view
    }

    private fun deleteSelectedModel() {
        val file = modelFile()
        worker.execute {
            try {
                if (loadedFileName == file.name) {
                    conversation?.close()
                    conversation = null
                    engine?.close()
                    engine = null
                    loadedFileName = null
                }
                val deleted = !file.exists() || file.delete()
                mainHandler.post {
                    statusText.text = if (deleted) "Modelo removido do armazenamento privado."
                        else "Não foi possível apagar o arquivo do modelo."
                    setModelControlsEnabled(true)
                }
            } catch (error: Exception) {
                mainHandler.post {
                    statusText.text = "Falha ao liberar o modelo: " +
                        (error.message ?: error.javaClass.simpleName)
                    setModelControlsEnabled(true)
                }
            }
        }
    }

    private fun showPerformanceAdvice() {
        val manager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(memory)
        val gib = 1024.0 * 1024.0 * 1024.0
        val totalGb = memory.totalMem / gib
        val freeGb = memory.availMem / gib
        val recommendation = when {
            totalGb < 4.0 || freeGb < 1.0 -> "SmolLM2 135M"
            totalGb < 6.0 || freeGb < 1.7 -> "SmolLM2 360M"
            else -> "Qwen3 0.6B INT4 (teste e monitore a RAM)"
        }
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val power = getSystemService(POWER_SERVICE) as PowerManager
            when (power.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "normal"
                PowerManager.THERMAL_STATUS_LIGHT -> "leve"
                PowerManager.THERMAL_STATUS_MODERATE -> "moderado"
                PowerManager.THERMAL_STATUS_SEVERE -> "alto"
                PowerManager.THERMAL_STATUS_CRITICAL -> "crítico"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "emergência"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "desligamento térmico"
                else -> "não informado"
            }
        } else {
            "indisponível nesta versão do Android"
        }
        statusText.text = String.format(
            java.util.Locale.getDefault(),
            "Otimizador local • RAM total: %.1f GB • disponível: %.1f GB • temperatura térmica: %s. Modelo sugerido: %s. " +
                "A animação e os jogos reduzem a frequência de desenho quando o Android informa aquecimento; a física continua com passos de tempo próprios.",
            totalGb, freeGb, thermal, recommendation
        )
    }

    private fun setModelControlsEnabled(enabled: Boolean) {
        if (!::modelSpinner.isInitialized) return
        modelSpinner.isEnabled = enabled
        sendButton.isEnabled = enabled && conversation != null
    }

    override fun onDestroy() {
        shuttingDown.set(true)
        try {
            worker.execute {
                try { conversation?.close() } catch (_: Exception) {}
                try { engine?.close() } catch (_: Exception) {}
                conversation = null
                engine = null
            }
            worker.shutdown()
        } catch (_: Exception) {
            worker.shutdownNow()
        }
        super.onDestroy()
    }
}
