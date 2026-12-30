package br.com.alura.gestbov.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alura.gestbov.api.DoseAplicada
import br.com.alura.gestbov.api.EtapaDoProtocolo
import br.com.alura.gestbov.api.ExecucaoRequest
import br.com.alura.gestbov.api.GrupoEtapa
import br.com.alura.gestbov.api.GrupoPendencia
import br.com.alura.gestbov.api.ItemDaEtapa
import br.com.alura.gestbov.api.PendenciaDaFazenda
import br.com.alura.gestbov.api.ProtocoloDoAnimal
import br.com.alura.gestbov.api.ProtocoloRemoto
import br.com.alura.gestbov.api.SituacaoEtapa
import br.com.alura.gestbov.api.emOrdem
import br.com.alura.gestbov.api.paraDataApi
import br.com.alura.gestbov.api.porEtapa
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.rotuloEstagio
import br.com.alura.gestbov.ui.caderneta.CabecalhoVerde
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningText
import java.time.LocalDate
import java.util.Locale

/** Quantas etapas de cada protocolo aparecem antes do "Ver todas". */
private const val ETAPAS_VISIVEIS = 3

private fun Animal.nasceuEm(): LocalDate? =
    dataNascimento?.let { runCatching { LocalDate.parse(it.paraDataApi()) }.getOrNull() }

/** As pendências como estão hoje (o guardado sem internet envelhece). */
fun List<PendenciaDaFazenda>.emHoje(animais: List<Animal>): List<PendenciaDaFazenda> {
    if (isEmpty()) return this
    val hoje = System.currentTimeMillis().paraDataApi()
    val nascimentos = animais.filter { it.remotoId != null }.associate { it.remotoId to it.nasceuEm() }
    return map { it.copy(etapa = it.etapa.em(hoje, nascimentos[it.animalId])) }
}

/** Frase do aviso da tela inicial ("12 para aplicar (3 atrasadas), 2 para decidir"). null = nada pede ação. */
fun avisoDosProtocolos(pendencias: List<PendenciaDaFazenda>, animais: List<Animal>): String? =
    pendencias.emHoje(animais).frase()

private fun List<PendenciaDaFazenda>.frase(): String? {
    val aplicar = count { it.etapa.situacao.grupo == GrupoEtapa.APLICAR }
    val atrasadas = count { it.etapa.situacao == SituacaoEtapa.ATRASADA }
    val decidir = count { it.etapa.situacao.grupo == GrupoEtapa.DECIDIR }
    return listOfNotNull(
        aplicar.takeIf { it > 0 }?.let {
            "$it para aplicar" + when (atrasadas) { 0 -> ""; 1 -> " (1 atrasada)"; else -> " ($atrasadas atrasadas)" }
        },
        decidir.takeIf { it > 0 }?.let { "$it para decidir" }
    ).joinToString(", ").ifEmpty { null }
}

// ===================================================================== ficha

/** O que a ficha precisa dos protocolos. null na ficha = a base não tem a função: nada aparece. */
class ProtocolosNaFicha(
    val estado: EstadoProtocolosAnimal,
    val nascimento: LocalDate?,
    /** false = peão: aplica, mas não dispensa, não marca data e não muda o protocolo. */
    val podeDecidir: Boolean,
    val onRecarregar: () -> Unit,
    val onListar: ((Result<List<ProtocoloRemoto>>) -> Unit) -> Unit,
    val onVincular: (protocoloId: String, (String?) -> Unit) -> Unit,
    val onEncerrar: (vinculoId: String, motivo: String, (String?) -> Unit) -> Unit,
    val onRegistrar: (vinculoId: String, ExecucaoRequest, chave: String, (String?) -> Unit) -> Unit,
    val novaChave: () -> String
)

/** Liga a ficha do [animal] aos protocolos dele. */
@Composable
fun protocolosNaFicha(viewModel: GestBovViewModel, animal: Animal, cargo: String?): ProtocolosNaFicha? {
    val protocolos = viewModel.protocolosSanitarios
    val fazenda by protocolos.fazenda.collectAsStateWithLifecycle()
    val doAnimal by protocolos.doAnimal.collectAsStateWithLifecycle()
    LaunchedEffect(animal.id, animal.remotoId, fazenda.disponivel) { protocolos.carregar(animal) }
    // o que só existe no celular ainda não tem vínculo na base
    if (!fazenda.disponivel || animal.remotoId == null) return null
    return ProtocolosNaFicha(
        estado = doAnimal.takeIf { it.animalId == animal.id } ?: EstadoProtocolosAnimal(animal.id, carregando = true),
        nascimento = animal.nasceuEm(),
        podeDecidir = perfilTelas(cargo) != PerfilTelas.CAMPO,
        onRecarregar = { protocolos.carregar(animal) },
        onListar = protocolos::listar,
        onVincular = { id, r -> protocolos.vincular(animal, id, r) },
        onEncerrar = { vinculo, motivo, r -> protocolos.encerrar(animal, vinculo, motivo, r) },
        onRegistrar = { vinculo, execucao, chave, r -> protocolos.registrar(animal, vinculo, execucao, chave, r) },
        novaChave = protocolos::novaChave
    )
}

@Composable
fun CardProtocolos(p: ProtocolosNaFicha, modifier: Modifier = Modifier) {
    val hoje = remember { System.currentTimeMillis().paraDataApi() }
    var vinculando by rememberSaveable { mutableStateOf(false) }
    var aplicando by remember { mutableStateOf<Pair<String, EtapaDoProtocolo>?>(null) }
    var decidindo by remember { mutableStateOf<Pair<String, EtapaDoProtocolo>?>(null) }
    var encerrando by remember { mutableStateOf<ProtocoloDoAnimal?>(null) }
    val lista = p.estado.protocolos

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Surface),
        border = BorderStroke(1.dp, Border)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "PROTOCOLOS",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 0.5.sp,
                    color = AccentText
                )
                if (p.estado.carregando) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = AccentIcon, strokeWidth = 2.dp)
                } else IconButton(onClick = p.onRecarregar, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Refresh, "Atualizar os protocolos", tint = AccentIcon, modifier = Modifier.size(18.dp))
                }
            }
            p.estado.erro?.let { erro ->
                val quando = p.estado.vistoEm?.toDataTexto()
                Menor(if (quando != null) "$erro Mostrando o que foi visto em $quando." else erro, WarningText)
            }
            when {
                lista == null -> if (p.estado.erro == null) Menor("Carregando…")
                lista.isEmpty() -> Menor("Este animal não está em nenhum protocolo.")
                else -> lista.forEachIndexed { i, protocolo ->
                    if (i > 0) HorizontalDivider(color = Border)
                    ProtocoloDaFicha(
                        protocolo, protocolo.etapas.map { it.em(hoje, p.nascimento) }, p.podeDecidir,
                        onAplicar = { aplicando = protocolo.id to it },
                        onDecidir = { decidindo = protocolo.id to it },
                        onEncerrar = { encerrando = protocolo }
                    )
                }
            }
            if (p.podeDecidir && lista != null) {
                OutlinedButton(onClick = { vinculando = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Pôr em um protocolo", color = AccentText)
                }
            }
        }
    }

    if (vinculando) VincularDialog(
        jaTem = lista.orEmpty().mapNotNull { it.protocoloId }.toSet(), onListar = p.onListar,
        onVincular = p.onVincular, onFechar = { vinculando = false }
    )
    aplicando?.let { (vinculo, etapa) ->
        val chave = remember(vinculo, etapa.id) { p.novaChave() }
        AplicarEtapaDialog(etapa, onRegistrar = { e, r -> p.onRegistrar(vinculo, e, chave, r) }, onFechar = { aplicando = null })
    }
    decidindo?.let { (vinculo, etapa) ->
        val chave = remember(vinculo, etapa.id) { p.novaChave() }
        DecidirEtapaDialog(etapa, onRegistrar = { e, r -> p.onRegistrar(vinculo, e, chave, r) }, onFechar = { decidindo = null })
    }
    encerrando?.let { protocolo ->
        var motivo by rememberSaveable(protocolo.id) { mutableStateOf("") }
        DialogoDeEnvio(
            titulo = "Tirar do protocolo ${protocolo.nome}?",
            botao = "Tirar",
            podeEnviar = motivo.isNotBlank(),
            onEnviar = { r -> p.onEncerrar(protocolo.id, motivo.trim(), r) },
            onFechar = { encerrando = null }
        ) {
            Menor("O que falta fazer deixa de aparecer. O que já foi aplicado continua no histórico.")
            CampoRotulado(valor = motivo, onChange = { motivo = it }, rotulo = "Motivo *")
        }
    }
}

@Composable
private fun ProtocoloDaFicha(
    protocolo: ProtocoloDoAnimal,
    etapas: List<EtapaDoProtocolo>,
    podeDecidir: Boolean,
    onAplicar: (EtapaDoProtocolo) -> Unit,
    onDecidir: (EtapaDoProtocolo) -> Unit,
    onEncerrar: () -> Unit
) {
    var verTodas by rememberSaveable(protocolo.id) { mutableStateOf(false) }
    val ordenadas = etapas.emOrdem()
    // o que pede ação aparece sempre; do resto, só as próximas
    val acao = ordenadas.filter { it.situacao.grupo == GrupoEtapa.APLICAR || it.situacao.grupo == GrupoEtapa.DECIDIR }
    val proximas = ordenadas.filter {
        it.situacao == SituacaoEtapa.PREVISTA || it.situacao == SituacaoEtapa.PROGRAMADA || it.situacao == SituacaoEtapa.DISPONIVEL
    }.sortedBy { it.prevista ?: "9999" }
    val exibidas = if (verTodas) etapas.sortedBy { it.ordem }
    else acao + proximas.take((ETAPAS_VISIVEIS - acao.size).coerceAtLeast(0))

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text(protocolo.nome, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            protocolo.inicio?.let { Menor("Desde ${it.dataCarenciaBr()}") }
        }
        if (exibidas.isEmpty()) Menor("Nada para fazer agora.", SuccessText)
        exibidas.forEach { etapa ->
            // etapa que ainda vem: as outras opções só no "Ver todas", para não encher a ficha
            LinhaEtapa(etapa, podeDecidir && (verTodas || etapa in acao), onAplicar = { onAplicar(etapa) }, onDecidir = { onDecidir(etapa) })
        }
        LinhaQuebravel {
            if (verTodas || etapas.size > exibidas.size) TextButton(onClick = { verTodas = !verTodas }) {
                Text(if (verTodas) "Ver menos" else "Ver todas (${etapas.size})", color = AccentText)
            }
            if (podeDecidir && verTodas) TextButton(onClick = onEncerrar) {
                Text("Tirar do protocolo", color = TextSecondary)
            }
        }
    }
}

private fun EtapaDoProtocolo.cor(): Color = when (situacao) {
    SituacaoEtapa.ATRASADA, SituacaoEtapa.FORA_DA_JANELA -> DangerText
    SituacaoEtapa.PENDENTE, SituacaoEtapa.INCOMPLETA -> WarningText
    else -> when (situacao.grupo) {
        GrupoEtapa.DECIDIR -> WarningText
        GrupoEtapa.RESOLVIDA -> SuccessText
        else -> TextSecondary
    }
}

private fun EtapaDoProtocolo.texto(): String {
    val dia = prevista?.dataCarenciaBr()
    return when (situacao) {
        SituacaoEtapa.ATRASADA -> "Atrasada" + (dia?.let { ": era para $it" } ?: "")
        SituacaoEtapa.PENDENTE -> "Para aplicar" + (limite?.let { " até ${it.dataCarenciaBr()}" } ?: "")
        SituacaoEtapa.INCOMPLETA -> "Faltou: " + itens.filter { it.falta }.joinToString(", ") { it.nome }
        SituacaoEtapa.PREVISTA, SituacaoEtapa.PROGRAMADA -> situacao.rotulo + (dia?.let { " para $it" } ?: "")
        SituacaoEtapa.SUSPENSA -> "Suspensa" + (dia?.let { " até $it" } ?: "")
        else -> situacao.rotulo
    }
}

private fun List<ItemDaEtapa>.texto(): String = joinToString(" · ") { i ->
    listOfNotNull(i.nome, i.dose?.let { "${it.doseTexto()} ${i.unidade.orEmpty()}".trim() }).joinToString(" ")
}

@Composable
private fun LinhaEtapa(etapa: EtapaDoProtocolo, podeDecidir: Boolean, onAplicar: () -> Unit, onDecidir: () -> Unit) {
    val emAberto = etapa.situacao.grupo != GrupoEtapa.RESOLVIDA &&
            etapa.situacao != SituacaoEtapa.NAO_SE_APLICA && etapa.situacao != SituacaoEtapa.ANTERIOR_AO_VINCULO
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(etapa.nome, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
        Text(etapa.texto(), style = MaterialTheme.typography.bodyMedium, color = etapa.cor())
        if (etapa.itens.isNotEmpty()) Menor(etapa.itens.texto())
        etapa.aviso?.takeIf { etapa.situacao.grupo == GrupoEtapa.DECIDIR || etapa.situacao == SituacaoEtapa.PROGRAMADA }
            ?.let { Menor(it, etapa.cor()) }
        if (etapa.podeAplicar || (podeDecidir && emAberto)) LinhaQuebravel {
            if (etapa.podeAplicar) OutlinedButton(onClick = onAplicar, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Aplicar", color = AccentText)
            }
            if (podeDecidir && emAberto) TextButton(onClick = onDecidir, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (etapa.situacao.grupo == GrupoEtapa.DECIDIR) "Decidir" else "Outra opção", color = AccentText)
            }
        }
    }
}

@Composable
private fun Menor(texto: String, cor: Color = TextSecondary) {
    Text(texto, style = MaterialTheme.typography.bodySmall, color = cor)
}

// ===================================================================== janelas

/** Janela que manda algo para a base: trava enquanto envia e mostra o motivo se ela recusar. */
@Composable
private fun DialogoDeEnvio(
    titulo: String,
    botao: String,
    podeEnviar: Boolean,
    onEnviar: ((String?) -> Unit) -> Unit,
    onFechar: () -> Unit,
    conteudo: @Composable () -> Unit
) {
    var enviando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    AlertDialogPadrao(
        onDismissRequest = { if (!enviando) onFechar() },
        title = { Text(titulo) },
        text = {
            Column(
                Modifier.imePadding().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                conteudo()
                erro?.let { Menor(it, MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = podeEnviar && !enviando,
                onClick = {
                    enviando = true
                    erro = null
                    onEnviar { motivo ->
                        enviando = false
                        if (motivo == null) onFechar() else erro = motivo
                    }
                }
            ) { Text(if (enviando) "Enviando…" else botao) }
        },
        dismissButton = {
            TextButton(enabled = !enviando, onClick = onFechar) { Text("Voltar", color = TextSecondary) }
        }
    )
}

/** Os produtos da etapa, todos marcados: acabou um deles, desmarca e a etapa fica incompleta. */
@Composable
private fun AplicarEtapaDialog(
    etapa: EtapaDoProtocolo,
    onRegistrar: (ExecucaoRequest, (String?) -> Unit) -> Unit,
    onFechar: () -> Unit
) {
    val itens = etapa.paraAplicar
    val doses = remember(etapa.id) { mutableStateListOf(*itens.map { it.dose?.doseTexto().orEmpty() }.toTypedArray()) }
    val marcados = remember(etapa.id) { mutableStateListOf(*Array(itens.size) { true }) }
    var data by rememberSaveable(etapa.id) { mutableStateOf(System.currentTimeMillis().toDataTexto()) }
    val dataMs = data.toDataOrNull()
    val dataRuim = dataMs == null || dataMs > System.currentTimeMillis()
    val aplicadas = itens.indices.filter { marcados[it] }.map { it to doses[it].toDoseOrNull() }

    DialogoDeEnvio(
        titulo = "Aplicar ${etapa.nome}",
        botao = "Já apliquei",
        podeEnviar = aplicadas.isNotEmpty() && aplicadas.all { it.second != null } && !dataRuim,
        onEnviar = { r ->
            if (dataMs != null) onRegistrar(
                ExecucaoRequest(
                    etapa.id, "realizada", dataMs.paraDataApi(),
                    itens = aplicadas.mapNotNull { (i, dose) -> dose?.let { DoseAplicada(itens[i].itemId, it) } }
                ), r
            )
        },
        onFechar = onFechar
    ) {
        itens.forEachIndexed { i, item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (itens.size > 1) Checkbox(checked = marcados[i], onCheckedChange = { marcados[i] = it })
                CampoRotulado(
                    valor = doses[i],
                    onChange = { doses[i] = it },
                    rotulo = item.nome + item.unidade?.let { " ($it)" }.orEmpty(),
                    teclado = KeyboardType.Decimal,
                    isError = marcados[i] && doses[i].toDoseOrNull() == null
                )
            }
        }
        if (marcados.any { !it }) Menor("O que ficou desmarcado continua faltando nesta etapa.", WarningText)
        CampoData(
            valor = data, onChange = { data = it }, rotulo = "Data", isError = dataRuim,
            ajuda = if (dataRuim) "Use dd/mm/aaaa, até hoje." else null
        )
    }
}

private enum class Decisao(val rotulo: String, val situacao: String) {
    FORA("Já foi feita", "externa"), MARCAR("Marcar outro dia", "programada"), DISPENSAR("Dispensar", "dispensada")
}

@Composable
private fun DecidirEtapaDialog(
    etapa: EtapaDoProtocolo,
    onRegistrar: (ExecucaoRequest, (String?) -> Unit) -> Unit,
    onFechar: () -> Unit
) {
    // passou da idade: marcar outro dia não resolve, só empurra
    val opcoes = Decisao.entries.filter { it != Decisao.MARCAR || etapa.situacao != SituacaoEtapa.FORA_DA_JANELA }
    var decisao by rememberSaveable(etapa.id) { mutableStateOf<Decisao?>(null) }
    var data by rememberSaveable(etapa.id) { mutableStateOf("") }
    var motivo by rememberSaveable(etapa.id) { mutableStateOf("") }
    val dataMs = data.toDataOrNull()
    val hoje = System.currentTimeMillis().paraDataApi()
    val dia = dataMs?.paraDataApi()
    val dataOk = when (decisao) {
        Decisao.FORA -> dia != null && dia <= hoje
        Decisao.MARCAR -> dia != null && dia >= hoje
        else -> true
    }
    DialogoDeEnvio(
        titulo = etapa.nome,
        botao = "Salvar",
        podeEnviar = decisao != null && dataOk && (decisao != Decisao.DISPENSAR || motivo.isNotBlank()),
        onEnviar = { r ->
            decisao?.let { d ->
                onRegistrar(
                    ExecucaoRequest(
                        etapa.id, d.situacao, if (d == Decisao.DISPENSAR) hoje else dia ?: hoje,
                        justificativa = motivo.trim().ifEmpty { null }
                    ), r
                )
            }
        },
        onFechar = onFechar
    ) {
        etapa.aviso?.let { Menor(it, etapa.cor()) }
        LinhaQuebravel {
            opcoes.forEach { d -> ChipOpcao(d.rotulo, selecionado = decisao == d, onClick = { decisao = d; data = "" }) }
        }
        when (decisao) {
            Decisao.FORA -> Menor("Aplicada fora do app. Não mexe no estoque.")
            Decisao.DISPENSAR -> Menor("Não vai ser feita neste animal.")
            else -> Unit
        }
        if (decisao == Decisao.FORA || decisao == Decisao.MARCAR) CampoData(
            valor = data, onChange = { data = it },
            rotulo = if (decisao == Decisao.FORA) "Feita em *" else "Fazer em *",
            isError = data.isNotBlank() && !dataOk,
            ajuda = if (data.isBlank() || dataOk) null else if (decisao == Decisao.FORA) "Use dd/mm/aaaa, até hoje." else "Use dd/mm/aaaa, de hoje em diante."
        )
        if (decisao != null) CampoRotulado(
            valor = motivo, onChange = { motivo = it },
            rotulo = if (decisao == Decisao.DISPENSAR) "Motivo *" else "Observação"
        )
    }
}

@Composable
private fun VincularDialog(
    jaTem: Set<String>,
    onListar: ((Result<List<ProtocoloRemoto>>) -> Unit) -> Unit,
    onVincular: (String, (String?) -> Unit) -> Unit,
    onFechar: () -> Unit
) {
    var lista by remember { mutableStateOf<Result<List<ProtocoloRemoto>>?>(null) }
    var escolhido by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { onListar { lista = it } }
    val livres = lista?.getOrNull()?.filter { it.id !in jaTem }
    DialogoDeEnvio(
        titulo = "Pôr em um protocolo",
        botao = "Pôr",
        podeEnviar = escolhido != null,
        onEnviar = { r -> escolhido?.let { onVincular(it, r) } },
        onFechar = onFechar
    ) {
        when {
            lista == null -> Menor("Carregando…")
            livres == null -> Menor("Não deu para buscar os protocolos. Confira a internet.", WarningText)
            livres.isEmpty() -> Menor("O animal já está em todos os protocolos da fazenda.")
            else -> livres.forEach { ChipOpcao(it.nome, selecionado = escolhido == it.id, onClick = { escolhido = it.id }) }
        }
        Menor("Começa a contar de hoje. Os protocolos em que ele já está continuam.")
    }
}

// ===================================================================== lista da fazenda

/** O que os protocolos pedem na fazenda toda, junto por etapa: é uma ida ao curral por etapa. */
@Composable
fun PendenciasScreen(
    estado: EstadoPendencias,
    animais: List<Animal>,
    onAtualizar: () -> Unit,
    onAbrirFicha: (Animal) -> Unit,
    onVoltar: () -> Unit
) {
    var decidir by rememberSaveable { mutableStateOf(false) }
    var aberto by rememberSaveable { mutableStateOf<String?>(null) }
    val pendencias = remember(estado.pendencias, animais) { estado.pendencias.emHoje(animais) }
    val porRemoto = remember(animais) { animais.filter { it.remotoId != null }.associateBy { it.remotoId } }
    val aplicar = remember(pendencias) { pendencias.porEtapa(GrupoEtapa.APLICAR) }
    val paraDecidir = remember(pendencias) { pendencias.porEtapa(GrupoEtapa.DECIDIR) }
    val grupos = if (decidir) paraDecidir else aplicar

    Column(Modifier.fillMaxSize().background(Background)) {
        CabecalhoVerde(
            titulo = "Protocolos",
            subtitulo = estado.vistoEm?.let { "Visto em ${it.toDataTexto()}" } ?: "O que fazer nos animais",
            onVoltar = onVoltar,
            direita = {
                IconButton(onClick = onAtualizar, enabled = !estado.carregando) {
                    if (estado.carregando) CircularProgressIndicator(Modifier.size(22.dp), color = OnBrand, strokeWidth = 2.5.dp)
                    else Icon(Icons.Outlined.Refresh, contentDescription = "Atualizar", tint = OnBrand)
                }
            }
        )
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 16.dp,
                bottom = 28.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "abas") {
                LinhaQuebravel {
                    ChipOpcao("Para aplicar (${aplicar.sumOf { it.pendencias.size }})", !decidir, onClick = { decidir = false; aberto = null })
                    ChipOpcao("Para decidir (${paraDecidir.sumOf { it.pendencias.size }})", decidir, onClick = { decidir = true; aberto = null })
                }
            }
            estado.erro?.let { item(key = "erro") { Menor("$it Mostrando o que já estava no celular.", WarningText) } }
            if (grupos.isEmpty() && !estado.carregando) item(key = "vazio") {
                Text(
                    if (decidir) "Nada para decidir." else "Nada para aplicar hoje.",
                    Modifier.padding(vertical = 24.dp), style = MaterialTheme.typography.bodyLarge, color = TextSecondary
                )
            }
            items(grupos, key = { it.chave }) { grupo ->
                CartaoGrupo(
                    grupo, aberto = aberto == grupo.chave, porRemoto = porRemoto,
                    onAlternar = { aberto = if (aberto == grupo.chave) null else grupo.chave }, onAbrirFicha = onAbrirFicha
                )
            }
        }
    }
}

@Composable
private fun CartaoGrupo(
    grupo: GrupoPendencia,
    aberto: Boolean,
    porRemoto: Map<String?, Animal>,
    onAlternar: () -> Unit,
    onAbrirFicha: (Animal) -> Unit
) {
    val n = grupo.pendencias.size
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Surface),
        border = BorderStroke(1.dp, Border)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onAlternar).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(grupo.etapa, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Menor(grupo.protocolo)
                if (grupo.itens.isNotEmpty()) Menor(grupo.itens.texto())
                val atrasadas = when (grupo.atrasadas) { 0 -> ""; 1 -> ", 1 atrasado"; else -> ", ${grupo.atrasadas} atrasados" }
                Text(
                    "$n ${if (n == 1) "animal" else "animais"}$atrasadas",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (grupo.atrasadas > 0) DangerText else WarningText
                )
            }
            Icon(
                if (aberto) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (aberto) "Fechar" else "Ver os animais", tint = AccentText
            )
        }
        if (aberto) grupo.pendencias.forEach { pendencia ->
            val animal = porRemoto[pendencia.animalId]
            HorizontalDivider(color = Border)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .then(if (animal != null) Modifier.clickable(role = Role.Button) { onAbrirFicha(animal) } else Modifier)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        listOfNotNull(pendencia.brinco, animal?.lote?.takeIf { it.isNotBlank() }?.let { rotuloEstagio(it) }).joinToString(" · "),
                        style = MaterialTheme.typography.titleSmall, color = TextPrimary
                    )
                    Menor(pendencia.etapa.texto(), pendencia.etapa.cor())
                }
                if (animal != null) Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = AccentIcon)
            }
        }
    }
}

/** 5.0 -> "5"; 2.5 -> "2,5" (o mesmo formato que o campo de dose aceita). */
fun Double.doseTexto(): String =
    String.format(Locale.forLanguageTag("pt-BR"), "%.3f", this).trimEnd('0').trimEnd(',')
