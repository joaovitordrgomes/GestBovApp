package br.com.alura.gestbov.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alura.gestbov.api.AjustarEtapaRequest
import br.com.alura.gestbov.api.EtapaAgenda
import br.com.alura.gestbov.api.ItemSanitario
import br.com.alura.gestbov.api.PlanoResumo
import br.com.alura.gestbov.api.PrazoEtapa
import br.com.alura.gestbov.api.TratamentoRequest
import br.com.alura.gestbov.api.deDataParaMillis
import br.com.alura.gestbov.api.emOrdem
import br.com.alura.gestbov.api.paraDataApi
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningText
import java.util.Locale

/** Quantas etapas aparecem antes do "Ver todas". */
private const val ETAPAS_VISIVEIS = 4

/** Tudo o que a ficha precisa do plano sanitário. null na ficha = a base não tem planos: nada aparece. */
class PlanoNaFicha(
    val estado: EstadoPlanoAnimal,
    val planos: List<PlanoResumo>,
    /** Plano escolhido no cadastro, enquanto o animal ainda não subiu para a base. */
    val planoLocalId: String?,
    /** false = peão: aplica e marca como feito, mas não muda o plano. */
    val podeAjustar: Boolean,
    val onRecarregar: () -> Unit,
    /** planoId null = tirar do plano. */
    val onEscolher: (planoId: String?, substituir: Boolean, (String?) -> Unit) -> Unit,
    val onAjustar: (EtapaAgenda, AjustarEtapaRequest, (String?) -> Unit) -> Unit,
    val onTratamento: (TratamentoRequest, (String?) -> Unit) -> Unit,
    val onConcluir: (EtapaAgenda, (String?) -> Unit) -> Unit,
    /** Aplicação que cumpre uma etapa: a base recalcula a próxima data. */
    val onAplicar: (itemId: String, dose: Double, data: Long, obs: String?, etapaId: String, (String?) -> Unit) -> Unit
) {
    /** Etapas que uma aplicação pode cumprir. */
    val etapas: List<EtapaAgenda> get() = estado.plano?.etapas.orEmpty()
}

/** Liga a ficha do [animal] ao plano dele. null = a base não tem planos sanitários. */
@Composable
fun planoNaFicha(viewModel: GestBovViewModel, animal: Animal, cargo: String?): PlanoNaFicha? {
    val planos = viewModel.planosSanitarios
    val lista by planos.estado.collectAsStateWithLifecycle()
    val doAnimal by planos.doAnimal.collectAsStateWithLifecycle()
    LaunchedEffect(animal.id, animal.remotoId) { planos.carregar(animal) }
    if (!lista.disponivel) return null
    return PlanoNaFicha(
        estado = doAnimal.takeIf { it.animalId == animal.id } ?: EstadoPlanoAnimal(animal.id, carregando = true),
        planos = lista.planos,
        planoLocalId = animal.planoId,
        podeAjustar = perfilTelas(cargo) != PerfilTelas.CAMPO,
        onRecarregar = { planos.carregar(animal) },
        onEscolher = { planoId, substituir, resultado ->
            when {
                animal.remotoId == null -> viewModel.mudarPlanoNoCelular(animal.id, planoId, resultado)
                planoId == null -> planos.tirar(animal, resultado)
                else -> planos.escolher(animal, planoId, substituir, resultado)
            }
        },
        onAjustar = { etapa, ajuste, resultado -> planos.ajustar(animal, etapa, ajuste, resultado) },
        onTratamento = { tratamento, resultado -> planos.incluirTratamento(animal, tratamento, resultado) },
        onConcluir = { etapa, resultado -> planos.concluir(animal, etapa, resultado) },
        onAplicar = { itemId, dose, data, obs, etapaId, resultado ->
            viewModel.aplicarMedicamento(animal, itemId, dose, data, obs, resultado, etapaId)
        }
    )
}

// ===================================================================== cartão da ficha

@Composable
fun CardPlanoSanitario(
    plano: PlanoNaFicha,
    naBase: Boolean,
    onCarregarItens: ((Result<List<ItemSanitario>>) -> Unit) -> Unit,
    /** Abre a folha "Aplicar medicamento" já com o produto e a dose da etapa. */
    onAplicarEtapa: (EtapaAgenda) -> Unit,
    modifier: Modifier = Modifier
) {
    val hoje = remember { System.currentTimeMillis().paraDataApi() }
    var escolhendo by rememberSaveable { mutableStateOf(false) }
    var tratando by rememberSaveable { mutableStateOf(false) }
    var verTodas by rememberSaveable { mutableStateOf(false) }
    var ajustando by remember { mutableStateOf<EtapaAgenda?>(null) }
    var concluindo by remember { mutableStateOf<EtapaAgenda?>(null) }

    val atual = plano.estado.plano
    val nomePlano = if (naBase) atual?.planoNome
    else plano.planoLocalId?.let { id -> plano.planos.firstOrNull { it.id == id }?.nome ?: "Plano escolhido" }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Surface),
        border = BorderStroke(1.dp, Border)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "PLANO SANITÁRIO",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 0.5.sp,
                    color = AccentText
                )
                if (plano.estado.carregando) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = AccentIcon, strokeWidth = 2.dp)
                } else if (naBase) {
                    IconButton(onClick = plano.onRecarregar, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Outlined.Refresh, "Atualizar o plano",
                            tint = AccentIcon, modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            when {
                nomePlano != null ->
                    Text(nomePlano, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                // ainda não se sabe: não afirma que está sem plano
                naBase && atual == null -> {
                    if (plano.estado.erro == null) TextoMenor("Carregando o plano…")
                }
                else -> TextoMenor("Este animal não está em nenhum plano.")
            }
            if (!naBase && nomePlano != null) {
                TextoMenor("As datas aparecem quando o animal subir para a base.")
            }
            atual?.dieta?.let { dieta ->
                TextoMenor((if (atual.dietaSoDele) "Dieta só deste animal: " else "Dieta: ") + dieta)
            }
            plano.estado.erro?.let { erro ->
                val quando = plano.estado.vistoEm?.toDataTexto()
                TextoMenor(if (quando != null) "$erro Mostrando o que foi visto em $quando." else erro, WarningText)
            }

            if (naBase && atual != null) {
                val ordenadas = atual.etapas.emOrdem(hoje)
                val abertas = ordenadas.filter { it.ativa || it.situacao == "pausada" }
                val exibidas = if (verTodas) ordenadas else abertas.take(ETAPAS_VISIVEIS)
                exibidas.forEachIndexed { i, etapa ->
                    if (i > 0) HorizontalDivider(color = Border)
                    LinhaEtapa(
                        etapa = etapa,
                        hoje = hoje,
                        podeAjustar = plano.podeAjustar,
                        onFazer = { if (etapa.temProduto) onAplicarEtapa(etapa) else concluindo = etapa },
                        onAjustar = { ajustando = etapa }
                    )
                }
                if (verTodas || ordenadas.size > exibidas.size) {
                    TextButton(onClick = { verTodas = !verTodas }) {
                        Text(if (verTodas) "Ver menos" else "Ver todas (${ordenadas.size})", color = AccentText)
                    }
                }
            }

            // no celular (cadastro que ainda não subiu) o peão também escolhe, como no cadastro
            if (plano.podeAjustar || !naBase) {
                LinhaQuebravel {
                    if (!naBase || atual != null) {
                        OutlinedButton(onClick = { escolhendo = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(if (nomePlano == null) "Escolher plano" else "Trocar plano", color = AccentText)
                        }
                    }
                    if (naBase && plano.podeAjustar) {
                        OutlinedButton(onClick = { tratando = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Incluir tratamento", color = AccentText)
                        }
                    }
                }
            }
        }
    }

    if (escolhendo) {
        EscolherPlanoDialog(
            planos = plano.planos,
            atualId = if (naBase) atual?.planoId else plano.planoLocalId,
            nomeAtual = nomePlano,
            avisarTroca = naBase,
            onEscolher = plano.onEscolher,
            onFechar = { escolhendo = false }
        )
    }
    if (tratando) {
        TratamentoDialog(
            onCarregarItens = onCarregarItens,
            onSalvar = plano.onTratamento,
            onFechar = { tratando = false }
        )
    }
    ajustando?.let { etapa ->
        AjustarEtapaDialog(etapa, onSalvar = plano.onAjustar, onFechar = { ajustando = null })
    }
    concluindo?.let { etapa ->
        DialogoDeEnvio(
            titulo = "Marcar como feita?",
            botao = "Já fiz",
            podeEnviar = true,
            onEnviar = { resultado -> plano.onConcluir(etapa, resultado) },
            onFechar = { concluindo = null }
        ) {
            Text("${etapa.nome}, com a data de hoje.")
        }
    }
}

@Composable
private fun TextoMenor(texto: String, cor: Color = TextSecondary) {
    Text(texto, style = MaterialTheme.typography.bodySmall, color = cor)
}

@Composable
private fun LinhaEtapa(
    etapa: EtapaAgenda,
    hoje: String,
    podeAjustar: Boolean,
    onFazer: () -> Unit,
    onAjustar: () -> Unit
) {
    val prazo = etapa.prazo(hoje)
    val data = etapa.proximaData?.dataCarenciaBr().orEmpty()
    val (texto, cor) = when (prazo) {
        PrazoEtapa.ATRASADA -> "Atrasada: era para $data" to DangerText
        PrazoEtapa.HOJE -> "É para hoje" to WarningText
        PrazoEtapa.PROXIMA -> "Próxima: $data" to TextSecondary
        PrazoEtapa.SEM_DATA -> "Sem data: falta o nascimento do animal" to WarningText
        PrazoEtapa.PAUSADA -> "Pausada" to TextSecondary
        PrazoEtapa.CONCLUIDA -> "Concluída" to SuccessText
        PrazoEtapa.CANCELADA -> "Cancelada" to TextSecondary
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            etapa.nome,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = cor)
        val detalhe = listOfNotNull(
            etapa.itemNome?.takeIf { !it.equals(etapa.nome, ignoreCase = true) },
            etapa.dose?.let { "${it.doseTexto()} ${etapa.unidade.orEmpty()}".trim() },
            etapa.intervaloDias?.let { if (it == 1) "todo dia" else "a cada $it dias" },
            etapa.repeticoes?.let { "${etapa.feitas} de $it" },
            if (etapa.tratamento) "tratamento" else if (etapa.ajustada) "mudada neste animal" else null
        ).joinToString(" · ")
        if (detalhe.isNotEmpty()) TextoMenor(detalhe)
        etapa.observacao?.let { TextoMenor(it) }
        if (etapa.ativa || (podeAjustar && etapa.situacao == "pausada")) {
            LinhaQuebravel {
                if (etapa.ativa) {
                    OutlinedButton(onClick = onFazer, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(if (etapa.temProduto) "Aplicar" else "Marcar como feita", color = AccentText)
                    }
                }
                if (podeAjustar) {
                    TextButton(onClick = onAjustar, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Ajustar", color = AccentText)
                    }
                }
            }
        }
    }
}

// ===================================================================== diálogos

/** Diálogo que manda algo para a base: trava enquanto envia e mostra o motivo se ela recusar. */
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
                erro?.let { TextoMenor(it, MaterialTheme.colorScheme.error) }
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

@Composable
private fun EscolherPlanoDialog(
    planos: List<PlanoResumo>,
    atualId: String?,
    nomeAtual: String?,
    avisarTroca: Boolean,
    onEscolher: (String?, Boolean, (String?) -> Unit) -> Unit,
    onFechar: () -> Unit
) {
    var escolhido by rememberSaveable { mutableStateOf(atualId) }
    DialogoDeEnvio(
        titulo = "Plano sanitário",
        botao = "Salvar",
        podeEnviar = escolhido != atualId,
        onEnviar = { resultado -> onEscolher(escolhido, nomeAtual != null, resultado) },
        onFechar = onFechar
    ) {
        if (planos.isEmpty()) Text("A fazenda ainda não tem planos cadastrados.")
        planos.forEach { p ->
            ChipOpcao(p.nome, selecionado = escolhido == p.id, onClick = { escolhido = p.id })
        }
        if (atualId != null) {
            ChipOpcao("Sem plano", selecionado = escolhido == null, onClick = { escolhido = null })
        }
        if (avisarTroca && nomeAtual != null && escolhido != atualId) {
            TextoMenor(
                "O que falta fazer do plano \"$nomeAtual\" é cancelado. " +
                        "As aplicações já feitas e os tratamentos continuam.",
                WarningText
            )
        }
    }
}

@Composable
private fun AjustarEtapaDialog(
    etapa: EtapaAgenda,
    onSalvar: (EtapaAgenda, AjustarEtapaRequest, (String?) -> Unit) -> Unit,
    onFechar: () -> Unit
) {
    val dataAntes = remember(etapa.id) { etapa.proximaData?.deDataParaMillis()?.toDataTexto().orEmpty() }
    val doseAntes = remember(etapa.id) { etapa.dose?.doseTexto().orEmpty() }
    val intervaloAntes = remember(etapa.id) { etapa.intervaloDias?.toString().orEmpty() }
    var data by rememberSaveable(etapa.id) { mutableStateOf(dataAntes) }
    var dose by rememberSaveable(etapa.id) { mutableStateOf(doseAntes) }
    var intervalo by rememberSaveable(etapa.id) { mutableStateOf(intervaloAntes) }
    var situacao by rememberSaveable(etapa.id) { mutableStateOf(etapa.situacao) }
    var motivo by rememberSaveable(etapa.id) { mutableStateOf("") }

    val dataNova = data.toDataOrNull()
    val doseNova = dose.toDoseOrNull()
    val intervaloNovo = intervalo.trim().toIntOrNull()?.takeIf { it in 1..3650 }
    // vazio só vale se já era vazio: aqui não se apaga data, dose nem intervalo
    val dataRuim = data != dataAntes && dataNova == null
    val doseRuim = dose != doseAntes && doseNova == null
    val intervaloRuim = intervalo != intervaloAntes && intervaloNovo == null
    val mudou = data != dataAntes || dose != doseAntes || intervalo != intervaloAntes || situacao != etapa.situacao

    DialogoDeEnvio(
        titulo = "Ajustar ${etapa.nome}",
        botao = "Salvar",
        podeEnviar = mudou && motivo.isNotBlank() && !dataRuim && !doseRuim && !intervaloRuim,
        onEnviar = { resultado ->
            onSalvar(
                etapa,
                AjustarEtapaRequest(
                    motivo = motivo.trim(),
                    data = dataNova?.takeIf { data != dataAntes }?.paraDataApi(),
                    dose = doseNova?.takeIf { dose != doseAntes },
                    intervaloDias = intervaloNovo?.takeIf { intervalo != intervaloAntes },
                    situacao = situacao.takeIf { it != etapa.situacao }
                ),
                resultado
            )
        },
        onFechar = onFechar
    ) {
        TextoMenor("Muda só neste animal.")
        CampoData(
            valor = data,
            onChange = { data = it },
            rotulo = "Próxima data",
            isError = dataRuim,
            ajuda = if (dataRuim) "Use o formato dd/mm/aaaa." else null
        )
        if (etapa.temProduto) {
            CampoRotulado(
                valor = dose,
                onChange = { dose = it },
                rotulo = "Dose" + etapa.unidade?.let { " ($it)" }.orEmpty(),
                teclado = KeyboardType.Decimal,
                isError = doseRuim,
                ajuda = if (doseRuim) "Dose inválida: use só números (ex.: 2 ou 2,5)." else null
            )
        }
        if (etapa.intervaloDias != null) {
            CampoRotulado(
                valor = intervalo,
                onChange = { intervalo = it },
                rotulo = "Repetir a cada (dias)",
                teclado = KeyboardType.Number,
                isError = intervaloRuim,
                ajuda = if (intervaloRuim) "De 1 a 3650 dias." else null
            )
        }
        LinhaQuebravel {
            listOf("ativa" to "Ativa", "pausada" to "Pausada", "cancelada" to "Cancelar etapa").forEach { (valor, rotulo) ->
                ChipOpcao(rotulo, selecionado = situacao == valor, onClick = { situacao = valor })
            }
        }
        CampoRotulado(
            valor = motivo,
            onChange = { motivo = it },
            rotulo = "Motivo *",
            placeholder = "Ex.: animal doente"
        )
    }
}

@Composable
private fun TratamentoDialog(
    onCarregarItens: ((Result<List<ItemSanitario>>) -> Unit) -> Unit,
    onSalvar: (TratamentoRequest, (String?) -> Unit) -> Unit,
    onFechar: () -> Unit
) {
    var itens by remember { mutableStateOf<List<ItemSanitario>?>(null) }
    var item by remember { mutableStateOf<ItemSanitario?>(null) }
    var motivo by rememberSaveable { mutableStateOf("") }
    var dose by rememberSaveable { mutableStateOf("") }
    var data by rememberSaveable { mutableStateOf(System.currentTimeMillis().toDataTexto()) }
    var intervalo by rememberSaveable { mutableStateOf("") }
    var vezes by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { onCarregarItens { itens = it.getOrNull().orEmpty() } }

    val doseNum = dose.toDoseOrNull()
    val dataMs = data.toDataOrNull()
    val intervaloNum = intervalo.trim().toIntOrNull()?.takeIf { it in 1..3650 }
    val vezesNum = vezes.trim().toIntOrNull()?.takeIf { it in 1..1000 }
    // repetir exige os dois: sem o total, o tratamento não teria fim
    val repeticaoOk = (intervalo.isBlank() && vezes.isBlank()) || (intervaloNum != null && vezesNum != null)

    DialogoDeEnvio(
        titulo = "Incluir tratamento",
        botao = "Incluir",
        podeEnviar = motivo.isNotBlank() && item != null && doseNum != null && dataMs != null && repeticaoOk,
        onEnviar = { resultado ->
            val escolhido = item
            if (escolhido != null && doseNum != null && dataMs != null) {
                onSalvar(
                    TratamentoRequest(
                        nome = motivo.trim(),
                        motivo = motivo.trim(),
                        itemId = escolhido.id,
                        dose = doseNum,
                        data = dataMs.paraDataApi(),
                        intervaloDias = intervaloNum,
                        repeticoes = vezesNum
                    ),
                    resultado
                )
            }
        },
        onFechar = onFechar
    ) {
        TextoMenor("Só deste animal. As datas do plano não mudam. Depois de incluir, toque em Aplicar a cada dose.")
        CampoRotulado(
            valor = motivo,
            onChange = { motivo = it },
            rotulo = "O que ele tem? *",
            placeholder = "Ex.: bicheira"
        )
        val lista = itens
        when {
            lista == null -> TextoMenor("Carregando estoque…")
            lista.isEmpty() -> TextoMenor("Nenhum medicamento no estoque, ou sem internet para buscar.", WarningText)
            else -> SeletorItem(lista, item) { item = it }
        }
        CampoRotulado(
            valor = dose,
            onChange = { dose = it },
            rotulo = "Dose" + item?.unidadeAplicacao?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty() + " *",
            teclado = KeyboardType.Decimal,
            isError = dose.isNotBlank() && doseNum == null
        )
        CampoData(
            valor = data,
            onChange = { data = it },
            rotulo = "Primeira dose *",
            isError = data.isNotBlank() && dataMs == null
        )
        CampoRotulado(
            valor = intervalo,
            onChange = { intervalo = it },
            rotulo = "Repetir a cada (dias)",
            placeholder = "Vazio = uma vez só",
            teclado = KeyboardType.Number,
            isError = intervalo.isNotBlank() && intervaloNum == null
        )
        CampoRotulado(
            valor = vezes,
            onChange = { vezes = it },
            rotulo = "Quantas vezes no total",
            teclado = KeyboardType.Number,
            isError = !repeticaoOk,
            ajuda = if (!repeticaoOk) "Para repetir, preencha os dias e o total de vezes." else null
        )
    }
}

/** 5.0 -> "5"; 2.5 -> "2,5" (o mesmo formato que o campo de dose aceita). */
fun Double.doseTexto(): String =
    String.format(Locale.forLanguageTag("pt-BR"), "%.3f", this).trimEnd('0').trimEnd(',')
