package br.com.alura.gestbov.bastao

import br.com.alura.gestbov.balanca.InterpretadorPeso
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/*
 * "Testar aparelho": mostra o que um bastão ou uma balança de outra marca manda, do jeito que
 * chega, e diz se o app entendeu. Só observa: a leitura normal continua igual.
 * Kotlin puro, testável no JVM (ver CapturaAparelhoTest).
 */

enum class TipoAparelho { BASTAO, BALANCA }

/** Uma linha recebida. Iguais em sequência viram uma só, com [vezes]. */
data class TrechoRecebido(
    val texto: String,
    /** O que o app leu dela (chip ou peso), ou null se não entendeu. */
    val entendido: String?,
    val vezes: Int,
    val em: Long,
    /** false = o aparelho não marcou o fim da linha (o app nunca chega a ler). */
    val terminada: Boolean = true
)

data class Recebido(
    /** Do mais novo para o mais antigo. */
    val trechos: List<TrechoRecebido> = emptyList(),
    /** O que chegou e ainda está sem fim de linha. */
    val sobra: String = "",
    val entendidas: Int = 0,
    val naoEntendidas: Int = 0,
    /** Quando chegou o último pedaço (null = nada ainda). */
    val ultimoEm: Long? = null
)

class CapturaAparelho(
    private val tipo: TipoAparelho,
    private val agora: () -> Long = System::currentTimeMillis
) {
    private val _recebido = MutableStateFlow(Recebido())
    val recebido: StateFlow<Recebido> = _recebido.asStateFlow()

    private val linha = StringBuilder()
    private val interpretador = InterpretadorPeso()

    @Volatile
    private var ligada = false

    /** Tela aberta: começa do zero. Fora dela não guarda nada. */
    @Synchronized
    fun ligar() {
        limpar()
        ligada = true
    }

    @Synchronized
    fun desligar() {
        ligada = false
        limpar()
    }

    @Synchronized
    fun limpar() {
        linha.setLength(0)
        interpretador.limpar()
        _recebido.value = Recebido()
    }

    /** Reconectou: o pedaço que sobrou da conexão anterior não emenda no novo. */
    @Synchronized
    fun novaConexao() {
        linha.setLength(0)
        interpretador.limpar()
        _recebido.value = _recebido.value.copy(sobra = "")
    }

    /** Recebe o mesmo pedaço que vai para o leitor normal. */
    @Synchronized
    fun receber(bytes: ByteArray, quantidade: Int) {
        if (!ligada || quantidade <= 0) return
        var r = _recebido.value.copy(ultimoEm = agora())
        for (i in 0 until quantidade) {
            val c = (bytes[i].toInt() and 0xFF).toChar()
            if (c == '\r' || c == '\n') {
                if (linha.isNotEmpty()) r = r.com(linha.toString(), terminada = true)
                linha.setLength(0)
            } else {
                // começo de mensagem encerra a anterior, como no LeitorLinhas
                if (c == '\u0002' && linha.isNotEmpty()) {
                    r = r.com(linha.toString(), terminada = true)
                    linha.setLength(0)
                }
                linha.append(c)
                if (c == '\u0003') { // fim de mensagem: fica escrito, para o suporte ver
                    r = r.com(linha.toString(), terminada = true)
                    linha.setLength(0)
                }
                if (linha.length >= MAXIMO_TRECHO) {
                    r = r.com(linha.toString(), terminada = false)
                    linha.setLength(0)
                }
            }
        }
        _recebido.value = r.copy(sobra = visivel(linha.toString()))
    }

    private fun Recebido.com(bruto: String, terminada: Boolean): Recebido {
        val entendido = if (terminada) entender(bruto) else null
        val texto = visivel(bruto)
        val topo = trechos.firstOrNull()
        val novos = if (topo != null && topo.texto == texto && topo.terminada == terminada) {
            listOf(topo.copy(vezes = topo.vezes + 1, em = agora())) + trechos.drop(1)
        } else {
            (listOf(TrechoRecebido(texto, entendido, 1, agora(), terminada)) + trechos).take(MAXIMO_LINHAS)
        }
        return copy(
            trechos = novos,
            entendidas = entendidas + if (entendido != null) 1 else 0,
            naoEntendidas = naoEntendidas + if (entendido == null) 1 else 0
        )
    }

    /** Usa as MESMAS regras da leitura normal: o que aparece aqui como entendido funciona no app. */
    private fun entender(bruto: String): String? {
        val texto = bruto.filter { it != '\u0002' && it != '\u0003' }
        if (texto.length > MAIOR_LINHA_LIDA) return null
        return when (tipo) {
            TipoAparelho.BASTAO -> extrairCodigoRfid(texto)
            TipoAparelho.BALANCA -> interpretador.ler(texto)?.let {
                it.kg.toString().removeSuffix(".0").replace('.', ',') + " kg"
            }
        }
    }

    private companion object {
        const val MAXIMO_TRECHO = 120
        const val MAXIMO_LINHAS = 40
    }
}

/** O [LeitorLinhas] joga fora linha maior que isto. */
private const val MAIOR_LINHA_LIDA = 64

/** Letras e números como estão; o que não aparece na tela vira código: <02>. */
internal fun visivel(bruto: String): String = buildString {
    for (c in bruto) {
        if (c.code in 32..126) append(c)
        else append('<').append(c.code.toString(16).uppercase().padStart(2, '0')).append('>')
    }
}

enum class Resultado { ESPERANDO, FUNCIONA, ATENCAO, NAO_ENTENDEU }

data class Diagnostico(val resultado: Resultado, val titulo: String, val explicacao: String)

private const val ESPERA_SEM_NADA_MS = 15_000L
private const val SILENCIO_BALANCA_MS = 3_000L

/** Leituras de peso de que o app precisa para firmar sozinho (ver FiltroEstabilidade). */
private const val MINIMO_PESOS = 3

/** O que dizer para quem está testando, em palavras de curral. */
fun diagnosticar(
    tipo: TipoAparelho,
    status: StatusBastao,
    r: Recebido,
    /** Desde quando está conectado e escutando. */
    desde: Long,
    agora: Long,
    /** Aparelho só com Bluetooth de baixa energia (BLE), que o app ainda não usa. */
    soBle: Boolean = false
): Diagnostico {
    val balanca = tipo == TipoAparelho.BALANCA
    val aparelho = if (balanca) "a balança" else "o bastão"
    val botao = if (balanca) "Balança" else "Bastão"

    if (r.ultimoEm == null) {
        if (soBle) return Diagnostico(
            Resultado.NAO_ENTENDEU, "Este aparelho não conecta no app",
            "Ele usa um tipo de Bluetooth (BLE) que o app ainda não tem. Envie o resultado para o suporte."
        )
        return when (status) {
            StatusBastao.BLUETOOTH_DESLIGADO -> Diagnostico(
                Resultado.ESPERANDO, "Bluetooth desligado", "Ligue o Bluetooth do celular para testar."
            )
            StatusBastao.SEM_PERMISSAO -> Diagnostico(
                Resultado.ESPERANDO, "Falta permitir o Bluetooth", "Toque no botão $botao, com o símbolo do Bluetooth, e permita."
            )
            StatusBastao.DESCONECTADO -> Diagnostico(
                Resultado.ESPERANDO, "Nenhum aparelho conectado", "Toque no botão $botao, com o símbolo do Bluetooth, e escolha o aparelho na lista."
            )
            StatusBastao.CONECTANDO -> Diagnostico(
                Resultado.ESPERANDO, "Conectando…", "Deixe $aparelho ${if (balanca) "ligada" else "ligado"} e perto do celular."
            )
            StatusBastao.RECONECTANDO -> Diagnostico(
                Resultado.ATENCAO, "Ainda não conectou",
                "Veja se $aparelho está ${if (balanca) "ligada" else "ligado"}, perto e sem outro celular conectado. O app continua tentando."
            )
            StatusBastao.CONECTADO ->
                if (agora - desde < ESPERA_SEM_NADA_MS) Diagnostico(
                    Resultado.ESPERANDO, "Conectou. Agora teste",
                    if (balanca) "Coloque um peso na balança." else "Leia um brinco com o bastão."
                ) else Diagnostico(
                    Resultado.ATENCAO, "Conectou, mas não chegou nada",
                    if (balanca) "Coloque um peso. Se já colocou, a balança pode estar com o envio por Bluetooth desligado ou só mandar quando alguém pede."
                    else "Leia um brinco. Se já leu, o bastão pode estar com o envio por Bluetooth desligado."
                )
        }
    }

    // a primeira linha pode chegar cortada: basta ter entendido a maioria
    if (r.entendidas > 0 && r.entendidas >= r.naoEntendidas) {
        if (balanca && r.entendidas < MINIMO_PESOS && agora - r.ultimoEm > SILENCIO_BALANCA_MS) return Diagnostico(
            Resultado.ATENCAO, "Entendi o peso, mas parou de chegar",
            "O app espera a balança mandar o peso sem parar. Esta pode não firmar o peso sozinha."
        )
        val ultimo = r.trechos.firstOrNull { it.entendido != null }?.entendido.orEmpty()
        return Diagnostico(
            Resultado.FUNCIONA, "Funciona no app",
            if (balanca) "O app leu $ultimo. Confira se é o que está no visor da balança."
            else "O app leu o chip $ultimo."
        )
    }

    val amostra = r.trechos.joinToString(" ") { it.texto } + " " + r.sobra
    val semFim = r.trechos.none { it.terminada }
    val soCodigo = Regex("<[0-9A-F]{2}>").findAll(amostra).count() * 2 > amostra.replace(Regex("<[0-9A-F]{2}>"), "x").length
    val motivo = when {
        r.entendidas > 0 -> "Só uma parte do que chega está num formato que o app conhece."
        soCodigo -> "Vem em código de máquina, não em números."
        semFim -> "O aparelho não marca onde termina cada leitura."
        !balanca && Regex("""\d{15}""").containsMatchIn(amostra.replace(" ", "")) ->
            "O número do chip chega, mas com outra coisa junto."
        balanca && Regex("""\d\s*lbs?\b""", RegexOption.IGNORE_CASE).containsMatchIn(amostra) ->
            "O peso vem em libras. Mude a balança para kg e teste de novo."
        balanca && r.trechos.any { Regex("""[+-]?\d+""").matches(it.texto.trim()) } ->
            "O peso vem sem vírgula e sem kg: não dá para saber se 3500 é 3500 ou 350,0."
        balanca && Regex("""\d""").containsMatchIn(amostra) -> "Chegam números, mas escritos de outro jeito."
        else -> "O que chega não parece ${if (balanca) "peso" else "número de chip"}."
    }
    return Diagnostico(
        Resultado.NAO_ENTENDEU, "Conecta, mas o app não entende",
        "$motivo Envie o resultado para o suporte."
    )
}

/** Texto para mandar ao suporte: o suficiente para adaptar o app sem ter o aparelho na mão. */
fun textoDoTeste(
    tipo: TipoAparelho,
    nome: String?,
    d: Diagnostico,
    r: Recebido,
    celular: String,
    versaoApp: String,
    hora: (Long) -> String
): String = buildString {
    appendLine("GestBov: teste de ${if (tipo == TipoAparelho.BALANCA) "balança" else "bastão"}")
    appendLine("Aparelho: ${nome ?: "não conectado"}")
    appendLine("Resultado: ${d.titulo}. ${d.explicacao}")
    appendLine("Linhas entendidas: ${r.entendidas} | não entendidas: ${r.naoEntendidas}")
    appendLine("Celular: $celular | App: $versaoApp")
    appendLine()
    if (r.ultimoEm == null) append("Não chegou nada do aparelho.")
    else {
        appendLine("O que chegou (do mais novo ao mais antigo):")
        if (r.sobra.isNotEmpty()) appendLine("[sem fim de linha] ${r.sobra}")
        r.trechos.forEach { t ->
            append(hora(t.em)).append(if (t.terminada) " " else " [sem fim de linha] ").append('"').append(t.texto).append('"')
            if (t.vezes > 1) append(" x${t.vezes}")
            appendLine(if (t.entendido != null) " -> ${t.entendido}" else " -> não entendeu")
        }
    }
}.trimEnd()
