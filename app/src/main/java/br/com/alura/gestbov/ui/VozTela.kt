package br.com.alura.gestbov.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

// ======================================================================================
// Microfone das telas de trabalho (pesagem, manejo, mover, conferência, anotação).
// Mesmo microfone do cadastro: toca uma vez e ele fica ligado. Cada tela diz o que aceita
// em [AcoesVoz]; o que a tela não aceita vira aviso com som ("Aqui não dá para finalizar").
// ======================================================================================

/** Resposta da tela a um comando: null = aceito (o app só apita); texto = o que falar; erro = alerta. */
sealed class RespostaVoz {
    /** Aceito. [falar] null: a própria tela já fala (ex.: leitura do brinco no manejo). */
    data class Ok(val falar: String? = null, val mostrar: String? = null) : RespostaVoz()
    data class Erro(val mensagem: String) : RespostaVoz()
}

/**
 * O que a tela faz com cada comando. null = a tela não aceita aquele comando (vira aviso).
 * [palavras] e [palavra]: palavras próprias da tela.
 */
class AcoesVoz(
    val brinco: ((String) -> RespostaVoz)? = null,
    val peso: ((Double) -> RespostaVoz)? = null,
    val pegarPeso: (() -> RespostaVoz)? = null,
    val desfazer: (() -> RespostaVoz)? = null,
    val finalizar: (() -> RespostaVoz)? = null,
    val confirmar: (() -> RespostaVoz)? = null,
    val cancelar: (() -> RespostaVoz)? = null,
    val observacao: ((String) -> RespostaVoz)? = null,
    val palavras: List<String> = emptyList(),
    val palavra: ((String) -> RespostaVoz)? = null,
    /** Exemplo curto para o aviso de "microfone ligado". */
    val exemplo: String = "brinco 422"
)

/**
 * Microfone da tela: liga com um toque e fica ouvindo; cada frase vira ação da tela,
 * com bipe quando deu e tom de erro + fala quando não deu. [mostrar] põe o texto no aviso
 * da tela (cada tela tem o seu jeito de mostrar), [erro] = true quando é problema.
 */
@Composable
fun rememberVozDaTela(
    acoes: AcoesVoz,
    mostrar: (texto: String, erro: Boolean) -> Unit
): MicrofoneVoz {
    val fala = rememberFalaPesagem()
    val som = rememberFeedbackLeitura()
    var ref: MicrofoneVoz? = null
    val mic = rememberMicrofoneVoz { hipoteses ->
        val interpretadas = hipoteses.map { interpretarComandoTela(it, acoes.palavras) }
        val comandos = interpretadas.firstOrNull { c -> c.isNotEmpty() && c.none { it is ComandoTela.Erro } }
            ?: interpretadas.firstOrNull { it.isNotEmpty() }
            ?: return@rememberMicrofoneVoz
        val falas = mutableListOf<String>()
        val textos = mutableListOf<String>()
        val erros = mutableListOf<String>()
        var telaFala = false
        fun naoDa(que: String) = RespostaVoz.Erro("Aqui não dá para $que.")
        for (c in comandos) {
            val r: RespostaVoz = when (c) {
                is ComandoTela.Brinco -> acoes.brinco?.invoke(c.numero) ?: naoDa("ler brinco")
                is ComandoTela.Peso -> acoes.peso?.invoke(c.kg) ?: naoDa("digitar peso")
                ComandoTela.PegarPeso -> acoes.pegarPeso?.invoke() ?: naoDa("pegar o peso")
                ComandoTela.Desfazer -> acoes.desfazer?.invoke() ?: naoDa("desfazer")
                ComandoTela.Finalizar -> acoes.finalizar?.invoke() ?: naoDa("finalizar")
                ComandoTela.Confirmar -> acoes.confirmar?.invoke() ?: RespostaVoz.Erro("Não tem nada para confirmar agora.")
                ComandoTela.Cancelar -> acoes.cancelar?.invoke() ?: RespostaVoz.Ok()
                ComandoTela.Parar -> { ref?.desligar(); RespostaVoz.Ok("Microfone desligado.") }
                is ComandoTela.Observacao -> acoes.observacao?.invoke(c.texto) ?: naoDa("anotar")
                is ComandoTela.Palavra -> acoes.palavra?.invoke(c.valor) ?: RespostaVoz.Ok()
                is ComandoTela.Erro -> RespostaVoz.Erro(c.mensagem)
            }
            when (r) {
                is RespostaVoz.Ok -> {
                    if (r.falar != null) falas += r.falar else telaFala = true
                    (r.mostrar ?: r.falar)?.let { textos += it }
                }
                is RespostaVoz.Erro -> erros += r.mensagem
            }
        }
        if (erros.isNotEmpty()) {
            som.erro()
            mostrar((textos + erros).joinToString(" "), true)
            fala.falar(erros.first())
            ref?.pausar(700L + 65L * erros.first().length)
        } else {
            som.cadastrado()
            if (textos.isNotEmpty()) mostrar(textos.joinToString(" "), false)
            val frase = falas.joinToString(". ")
            if (frase.isNotBlank()) fala.falar(frase)
            // a tela pode estar falando a leitura ("animal 4 2 2, 12 lidos"): espera um pouco mais
            ref?.pausar(if (frase.isNotBlank()) 700L + 65L * frase.length else if (telaFala) 2_500L else 600L)
        }
    }
    ref = mic
    LaunchedEffect(mic.erro) {
        mic.erro?.let { som.erro(); mostrar(it, true) }
    }
    LaunchedEffect(mic.ligado) {
        if (mic.ligado) {
            som.aviso()
            mostrar("Microfone ligado: fale, por exemplo, \"${acoes.exemplo}\". Toque de novo ou diga \"parar de ouvir\" para desligar.", false)
        }
    }
    return mic
}
