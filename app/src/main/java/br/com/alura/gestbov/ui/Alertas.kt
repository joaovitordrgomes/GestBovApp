package br.com.alura.gestbov.ui

import br.com.alura.gestbov.bastao.EstadoBastao
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.lotesComPesagemIncompleta
import br.com.alura.gestbov.data.rotuloEstagio
import java.text.SimpleDateFormat
import java.util.Locale

/** Quanto o alerta pede de ação. A ordem do enum é a ordem na tela. */
enum class Gravidade {
    /** Dado preso ou envio falhando: precisa de alguém resolver. */
    CRITICA,

    /** Merece atenção, mas o trabalho segue (carência, pesagem pela metade). */
    ATENCAO,

    /** Só informa (sem internet, esperando envio, bastão desligado). */
    INFO
}

/** De que se trata: decide o ícone e para onde o toque leva. */
enum class TipoAlerta { CADASTRO_RECUSADO, ENVIO_FALHOU, PESAGEM_INCOMPLETA, CARENCIA, EQUIPAMENTO, AGUARDANDO_ENVIO, SEM_INTERNET }

/** Uma linha de um alerta que junta vários: abre a ficha ([animal]) ou a pesagem do estágio ([lote]). */
data class ItemAlerta(
    val titulo: String,
    /** O motivo, a data, a contagem... */
    val texto: String,
    val animal: Animal? = null,
    val lote: String? = null,
    /** Dia em que aconteceu, quando importa (começo do dia, em millis). */
    val quando: Long? = null
)

private fun itemDe(animal: Animal, texto: String) = ItemAlerta("Brinco ${animal.brinco}", texto, animal = animal)

data class AlertaCampo(
    val tipo: TipoAlerta,
    val titulo: String,
    val detalhe: String,
    val gravidade: Gravidade,
    val itens: List<ItemAlerta> = emptyList()
)

/** Texto do botão do alerta. null = só informa, não há o que fazer. */
fun AlertaCampo.acao(online: Boolean, perfil: PerfilTelas): String? = when (tipo) {
    TipoAlerta.CADASTRO_RECUSADO -> when (itens.size) {
        0 -> null
        1 -> "Corrigir na ficha"
        else -> "Ver cadastros"
    }
    TipoAlerta.ENVIO_FALHOU -> "Tentar de novo"
    TipoAlerta.PESAGEM_INCOMPLETA -> when {
        !perfil.pesagem -> null
        itens.size == 1 -> "Continuar pesagem"
        else -> "Ver estágios"
    }
    TipoAlerta.CARENCIA -> if (itens.size == 1) "Abrir ficha" else "Ver animais"
    TipoAlerta.EQUIPAMENTO -> "Conectar"
    TipoAlerta.AGUARDANDO_ENVIO -> if (online) "Enviar agora" else null
    TipoAlerta.SEM_INTERNET -> null
}

/** Quantos avisos cabem na tela inicial sem empurrar os atalhos para longe. */
const val MAXIMO_AVISOS_NO_INICIO = 2

/**
 * O que merece interromper na tela inicial. A carência fica de fora: dura semanas e a tela já
 * mostra o número dela; o que só informa também (as pílulas do topo dizem).
 */
fun List<AlertaCampo>.importantesParaInicio(): List<AlertaCampo> =
    filter { it.gravidade != Gravidade.INFO && it.tipo != TipoAlerta.CARENCIA }

/** "hoje", "ontem", "há 5 dias". [dia] é o começo do dia. */
fun haQuantosDias(dia: Long, agora: Long = System.currentTimeMillis()): String =
    when (val n = ((agora - dia) / 86_400_000L).toInt().coerceAtLeast(0)) {
        0 -> "Hoje"
        1 -> "Ontem"
        else -> "Há $n dias"
    }

private fun quantos(n: Int, um: String, varios: String) = if (n == 1) "1 $um" else "$n $varios"

/** Alertas que pedem alguma ação: é o número do selo no sino da tela inicial. */
fun List<AlertaCampo>.quePedemAtencao(): Int = count { it.gravidade != Gravidade.INFO }

fun List<AlertaCampo>.temCritico(): Boolean = any { it.gravidade == Gravidade.CRITICA }

/** "2025-12-31" -> "31/12/2025"; qualquer outra coisa volta como veio. */
fun String.dataCarenciaBr(): String = runCatching {
    val entrada = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(this)
    if (entrada == null) this else SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(entrada)
}.getOrDefault(this)

/** Aparelho que o usuário usa (está salvo) e não está conectado. */
fun equipamentoFora(disponivel: Boolean, enderecoSalvo: String?, estado: EstadoBastao): Boolean =
    disponivel && enderecoSalvo != null && estado.status != StatusBastao.CONECTADO

/**
 * Junta tudo o que o app tem a avisar, do mais grave para o menos grave. Um assunto = um alerta:
 * vários cadastros recusados, bastão e balança desligados etc. não viram vários cartões.
 */
fun montarAlertas(
    animais: List<Animal>,
    carencias: Map<String, String>,
    errosAnimais: Map<Long, String>,
    pendentesAnimais: Int,
    pendentesAplicacoes: Int,
    pendentesPesagens: Int,
    /** Transferências e edições da ficha. */
    pendentesMudancas: Int,
    online: Boolean,
    erroSincronizacao: String?,
    bastaoFora: Boolean,
    balancaFora: Boolean,
    /** Histórico: dele sai a pesagem de lote que ficou incompleta. */
    eventos: List<Evento> = emptyList()
): List<AlertaCampo> {
    val lista = buildList {
        if (errosAnimais.isNotEmpty()) {
            val porId = animais.associateBy { it.id }
            val itens = errosAnimais.mapNotNull { (id, motivo) -> porId[id]?.let { itemDe(it, motivo) } }
            val unico = itens.singleOrNull()?.takeIf { errosAnimais.size == 1 }
            add(
                AlertaCampo(
                    tipo = TipoAlerta.CADASTRO_RECUSADO,
                    titulo = if (unico != null) "Cadastro recusado: brinco ${unico.animal?.brinco}"
                    else quantos(errosAnimais.size, "cadastro recusado", "cadastros recusados"),
                    detalhe = unico?.texto ?: errosAnimais.values.singleOrNull()
                    ?: "A base não aceitou. Estão só neste celular até corrigir.",
                    gravidade = Gravidade.CRITICA,
                    itens = itens
                )
            )
        }
        // sem internet, a falha é só a falta de internet: o aviso dela já diz
        if (erroSincronizacao != null && online) {
            add(AlertaCampo(TipoAlerta.ENVIO_FALHOU, "O envio falhou", erroSincronizacao, Gravidade.CRITICA))
        }

        // estágios que começaram a ser pesados e ficou faltando animal
        val metades = lotesComPesagemIncompleta(animais, eventos)
        if (metades.isNotEmpty()) {
            val unica = metades.singleOrNull()
            add(
                AlertaCampo(
                    tipo = TipoAlerta.PESAGEM_INCOMPLETA,
                    titulo = quantos(metades.size, "pesagem pela metade", "pesagens pela metade"),
                    detalhe = if (unica != null) "${rotuloEstagio(unica.lote)}: ${unica.pesados} de ${unica.total} pesados."
                    else metades.joinToString(", ") { it.lote } + ".",
                    gravidade = Gravidade.ATENCAO,
                    itens = metades.map { u ->
                        ItemAlerta(
                            titulo = rotuloEstagio(u.lote),
                            texto = "${u.pesados} de ${u.total} pesados",
                            lote = u.lote,
                            quando = u.diaMillis
                        )
                    }
                )
            )
        }

        // o que libera primeiro vem antes; sem data, por último
        val emCarencia = animais
            .mapNotNull { a -> a.remotoId?.let { id -> carencias[id]?.let { ate -> a to ate } } }
            .sortedBy { (_, ate) -> ate.ifBlank { "9999" } }
        if (emCarencia.isNotEmpty()) {
            val unico = emCarencia.singleOrNull()?.first
            val primeira = emCarencia.first().second.takeIf { it.isNotBlank() }?.dataCarenciaBr()
            add(
                AlertaCampo(
                    tipo = TipoAlerta.CARENCIA,
                    titulo = if (unico != null) "Brinco ${unico.brinco} em carência" else "${emCarencia.size} animais em carência",
                    detalhe = "Não pode vender nem abater." + when {
                        primeira == null -> ""
                        unico != null -> " Vai até $primeira."
                        else -> " A mais curta vai até $primeira."
                    },
                    gravidade = Gravidade.ATENCAO,
                    itens = emCarencia.map { (a, ate) ->
                        itemDe(a, if (ate.isBlank()) "" else "Carência até ${ate.dataCarenciaBr()}")
                    }
                )
            )
        }

        val pendentes = pendentesAnimais + pendentesAplicacoes + pendentesPesagens + pendentesMudancas
        if (pendentes > 0) {
            val partes = listOfNotNull(
                pendentesAnimais.takeIf { it > 0 }?.let { quantos(it, "animal", "animais") },
                pendentesAplicacoes.takeIf { it > 0 }?.let { quantos(it, "aplicação", "aplicações") },
                pendentesPesagens.takeIf { it > 0 }?.let { quantos(it, "pesagem", "pesagens") },
                pendentesMudancas.takeIf { it > 0 }?.let { quantos(it, "mudança", "mudanças") }
            ).joinToString(", ")
            add(
                AlertaCampo(
                    TipoAlerta.AGUARDANDO_ENVIO,
                    "Esperando para enviar",
                    if (online) "$partes no celular." else "$partes no celular. Sobe sozinho quando a internet voltar.",
                    Gravidade.INFO
                )
            )
        } else if (!online) {
            add(
                AlertaCampo(
                    TipoAlerta.SEM_INTERNET,
                    "Sem internet",
                    "Pode trabalhar: tudo fica salvo no celular.",
                    Gravidade.INFO
                )
            )
        }

        // só informa: fora do curral é normal estar desligado, e a tela inicial já mostra
        if (bastaoFora || balancaFora) {
            add(
                AlertaCampo(
                    TipoAlerta.EQUIPAMENTO,
                    when {
                        bastaoFora && balancaFora -> "Bastão e balança desligados"
                        bastaoFora -> "Bastão desligado"
                        else -> "Balança desligada"
                    },
                    "Ligue e deixe perto do celular: conecta sozinho.",
                    Gravidade.INFO
                )
            )
        }
    }
    // sortedBy é estável: dentro da mesma gravidade a ordem acima é mantida
    return lista.sortedBy { it.gravidade.ordinal }
}

// ===================================================================== dispensar alertas

/**
 * Identifica um alerta para lembrar que o usuário o dispensou. Os alertas não ficam guardados: são
 * calculados a partir do estado do app. Então a identidade é o conteúdo:
 *  - alerta que pede ação: tipo + título + detalhe + animais. Se a situação muda (outro erro, mais
 *    animais em carência), a assinatura muda e o alerta volta a aparecer;
 *  - alerta só de informação ("sem internet", "esperando para enviar"): só tipo + título, para os
 *    números do texto mudando não o trazerem de volta toda hora.
 */
fun AlertaCampo.assinatura(): String =
    if (gravidade == Gravidade.INFO) "${tipo.name}|$titulo"
    else "${tipo.name}|$titulo|$detalhe|${itens.map { listOf(it.titulo, it.texto) }.hashCode()}"

/** Tira da lista os alertas que o peão dispensou. */
fun List<AlertaCampo>.semDispensados(dispensados: Set<String>): List<AlertaCampo> =
    if (dispensados.isEmpty()) this else filter { it.assinatura() !in dispensados }

/**
 * Esquece os dispensados cujo alerta acabou (o problema foi resolvido). Se o mesmo problema
 * voltar depois, o alerta aparece de novo em vez de continuar escondido para sempre.
 * [atuais] precisa ser a lista COMPLETA, antes de tirar os dispensados.
 */
fun Set<String>.soOsQueAindaExistem(atuais: List<AlertaCampo>): Set<String> {
    val existentes = atuais.mapTo(HashSet()) { it.assinatura() }
    return filterTo(HashSet()) { it in existentes }
}
