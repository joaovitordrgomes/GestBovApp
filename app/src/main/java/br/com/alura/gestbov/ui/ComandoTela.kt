package br.com.alura.gestbov.ui

// ======================================================================================
// Comando por voz nas telas de trabalho (pesagem, manejo, mover, conferência, anotação).
// Aqui só o texto: a fala vira uma lista de comandos (testável sem Android).
// O microfone e as ações de cada tela ficam em VozTela.kt.
// ======================================================================================

/** O que dá para falar numa tela de trabalho. */
sealed class ComandoTela {
    data class Brinco(val numero: String) : ComandoTela()
    data class Peso(val kg: Double) : ComandoTela()
    object PegarPeso : ComandoTela()
    object Desfazer : ComandoTela()
    object Finalizar : ComandoTela()
    object Confirmar : ComandoTela()
    object Cancelar : ComandoTela()
    object Parar : ComandoTela()
    data class Observacao(val texto: String) : ComandoTela()
    /** Palavra própria da tela (ex.: o tipo da anotação, "urgente", "pular"). */
    data class Palavra(val valor: String) : ComandoTela()
    data class Erro(val mensagem: String) : ComandoTela()
}

private enum class GatilhoTela { BRINCO, PESO, PEGAR, DESFAZER, FINALIZAR, CONFIRMAR, CANCELAR, PARAR, OBS }

private val GATILHOS_TELA: List<Pair<List<String>, GatilhoTela>> = listOf(
    "brinco" to GatilhoTela.BRINCO, "brinca" to GatilhoTela.BRINCO, "numero do brinco" to GatilhoTela.BRINCO,
    "peso" to GatilhoTela.PESO, "pesa" to GatilhoTela.PESO,
    "pegar o peso" to GatilhoTela.PEGAR, "pega o peso" to GatilhoTela.PEGAR, "pegar peso" to GatilhoTela.PEGAR,
    "pega peso" to GatilhoTela.PEGAR, "pegar esse peso" to GatilhoTela.PEGAR, "pega esse peso" to GatilhoTela.PEGAR,
    "desfazer" to GatilhoTela.DESFAZER, "desfaz" to GatilhoTela.DESFAZER, "tirar o ultimo" to GatilhoTela.DESFAZER,
    "finalizar" to GatilhoTela.FINALIZAR, "finaliza" to GatilhoTela.FINALIZAR, "terminar" to GatilhoTela.FINALIZAR,
    "encerrar" to GatilhoTela.FINALIZAR, "salvar" to GatilhoTela.FINALIZAR, "salva" to GatilhoTela.FINALIZAR,
    "confirmar" to GatilhoTela.CONFIRMAR, "confirma" to GatilhoTela.CONFIRMAR, "pode salvar" to GatilhoTela.CONFIRMAR,
    "esta certo" to GatilhoTela.CONFIRMAR,
    "cancelar" to GatilhoTela.CANCELAR, "cancela" to GatilhoTela.CANCELAR, "corrigir" to GatilhoTela.CANCELAR,
    "parar de ouvir" to GatilhoTela.PARAR, "desligar o microfone" to GatilhoTela.PARAR,
    "desligar microfone" to GatilhoTela.PARAR, "parar microfone" to GatilhoTela.PARAR,
    "observacao" to GatilhoTela.OBS, "anotacao" to GatilhoTela.OBS, "obs" to GatilhoTela.OBS
).map { (f, g) -> f.split(' ') to g }.sortedByDescending { it.first.size }

/**
 * Interpreta uma fala numa tela de trabalho. [palavras] são as palavras próprias da tela
 * (tipos de anotação, "urgente"...): achadas em qualquer lugar da fala, viram [ComandoTela.Palavra].
 * Conversa sem nada disso: lista vazia (o microfone ignora em silêncio).
 */
fun interpretarComandoTela(fala: String, palavras: List<String> = emptyList()): List<ComandoTela> {
    val t = tokens(fala)
    val palavrasNorm = palavras.map { it to tokens(it) }.filter { it.second.isNotEmpty() }
        .sortedByDescending { it.second.size }
    val ehPalavra = palavrasNorm.any { it.second == t }
    if (!ehPalavra && t.size <= 2 && t.firstOrNull() in setOf("sim", "isso", "certo")) return listOf(ComandoTela.Confirmar)
    if (!ehPalavra && t.size <= 2 && t.firstOrNull() == "nao") return listOf(ComandoTela.Cancelar)
    val originais = HashMap<String, String>()
    for (o in fala.trim().split(Regex("\\s+"))) {
        val limpo = o.trim('.', ',', '!', '?')
        if (limpo.isNotEmpty()) originais.putIfAbsent(semAcento(limpo.lowercase()), limpo)
    }
    val saida = mutableListOf<ComandoTela>()
    var i = 0
    while (i < t.size) {
        val g = GATILHOS_TELA.firstOrNull { (f, _) -> i + f.size <= t.size && f.indices.all { t[i + it] == f[it] } }
        if (g != null) {
            i += g.first.size
            when (g.second) {
                GatilhoTela.BRINCO -> {
                    val n = lerNumero(t, i)
                    val d = n?.first?.filter { it.isDigit() }.orEmpty()
                    if (n == null || d.isEmpty()) saida += ComandoTela.Erro("Não peguei o número do brinco. Fale de novo.")
                    else { saida += ComandoTela.Brinco(d); i += n.second }
                }
                GatilhoTela.PESO -> {
                    val n = lerNumero(t, i)
                    val kg = n?.first?.replace(',', '.')?.toDoubleOrNull()
                    when {
                        n == null || kg == null -> saida += ComandoTela.Erro("Não peguei o peso. Fale, por exemplo: peso 350.")
                        kg < 10 || kg > PESO_MAXIMO_KG -> { saida += ComandoTela.Erro("Peso de ${n.first} quilos não dá. Confira."); i += n.second }
                        else -> {
                            saida += ComandoTela.Peso(kg); i += n.second
                            if (i < t.size && t[i] in setOf("kg", "quilos", "quilo", "kilos")) i++
                        }
                    }
                }
                GatilhoTela.PEGAR -> saida += ComandoTela.PegarPeso
                GatilhoTela.DESFAZER -> saida += ComandoTela.Desfazer
                GatilhoTela.FINALIZAR -> saida += ComandoTela.Finalizar
                GatilhoTela.CONFIRMAR -> saida += ComandoTela.Confirmar
                GatilhoTela.CANCELAR -> saida += ComandoTela.Cancelar
                GatilhoTela.PARAR -> saida += ComandoTela.Parar
                GatilhoTela.OBS -> {
                    // texto livre até o fim (menos um "salvar"/"finalizar" no final)
                    var fim = t.size
                    if (fim > i && t[fim - 1] in setOf("salvar", "salva", "finalizar")) fim--
                    val texto = t.subList(i, fim).joinToString(" ") { originais[it] ?: it }
                    if (texto.isBlank()) saida += ComandoTela.Erro("Não peguei a observação.")
                    else saida += ComandoTela.Observacao(texto.replaceFirstChar { it.uppercase() })
                    i = fim
                }
            }
            continue
        }
        val p = palavrasNorm.firstOrNull { (_, ps) -> i + ps.size <= t.size && ps.indices.all { t[i + it] == ps[it] } }
        if (p != null) {
            saida += ComandoTela.Palavra(p.first)
            i += p.second.size
            continue
        }
        i++
    }
    return saida
}
