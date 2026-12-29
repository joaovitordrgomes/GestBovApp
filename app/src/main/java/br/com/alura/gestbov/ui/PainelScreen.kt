package br.com.alura.gestbov.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.api.AnimalContasDto
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.TipoEvento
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
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import java.text.SimpleDateFormat
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val PT: Locale = Locale.forLanguageTag("pt-BR")

/** "R$ 12.345" / "-R$ 300". */
internal fun reais(v: Double, casas: Int = 0): String =
    (if (v < 0 && abs(v) >= 0.5) "-" else "") + "R$ " + String.format(PT, "%,.${casas}f", abs(v))

/** Com o sinal escrito: a cor sozinha não diz a quem não a distingue. */
internal fun reaisComSinal(v: Double): String = if (v >= 0.5) "+" + reais(v) else reais(v)

/** Para espaço apertado: "R$ 748,2 mi". Abaixo de 1 milhão, o valor inteiro. */
internal fun reaisCurto(v: Double): String {
    val (parte, nome) = when {
        abs(v) >= 1e9 -> v / 1e9 to "bi"
        abs(v) >= 1e6 -> v / 1e6 to "mi"
        else -> return reais(v)
    }
    return "${reais(parte, 1)} $nome"
}

private fun reaisCurtoComSinal(v: Double) = (if (v >= 0.5) "+" else "") + reaisCurto(v)

internal fun corDoResultado(v: Double?): Color = when {
    v == null || abs(v) < 0.5 -> TextPrimary
    v > 0 -> SuccessText
    else -> DangerText
}

private fun kg(v: Double) = String.format(PT, "%,.0f kg", v)

/** Quantos lotes aparecem antes do "Ver todos". */
private const val LOTES_A_VISTA = 5

// ============================================================================ painel

@Composable
fun PainelScreen(
    estado: EstadoPainel,
    lotes: List<GrupoLote>,
    agrupar: AgruparLote,
    onAgrupar: (AgruparLote) -> Unit,
    onPeriodo: (PeriodoPainel) -> Unit,
    onPreco: (Double?) -> Unit,
    onAtualizar: () -> Unit,
    onAbrirLote: (GrupoLote) -> Unit,
    onVoltar: () -> Unit
) {
    var editandoPreco by rememberSaveable { mutableStateOf(false) }
    var todosLotes by rememberSaveable { mutableStateOf(false) }
    val painel = estado.painel
    val rebanho = remember(estado.animais, estado.precoArroba, estado.kgArroba) {
        estado.animais?.filter { it.ativo() }?.let { calcularContas(it, estado.precoArroba, estado.kgArroba) }
    }

    Column(Modifier.fillMaxSize().background(Background)) {
        CabecalhoVerde(
            titulo = "Painel",
            subtitulo = estado.quandoAtualizou(),
            onVoltar = onVoltar,
            direita = { BotaoAtualizar(estado.carregando, onAtualizar) }
        )
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = margens(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            estado.erro?.let { item(key = "erro") { Aviso(if (painel == null) it else "$it Mostrando os últimos dados.") } }
            if (painel == null || rebanho == null) {
                if (estado.carregando) item(key = "carregando") { EsqueletoCartoes(5) }
                return@LazyColumn
            }

            // ------------------------------------------------------- se vendesse hoje
            item(key = "hoje") {
                if (estado.veValores) CartaoPainel("Se vendesse o rebanho hoje") {
                    ResultadoGrande(rebanho.resultado, rebanho.margem)
                    LinhaPreco(estado, onEditar = { editandoPreco = true })
                    HorizontalDivider(color = Border)
                    LinhaValor("Vale hoje", rebanho.valorHoje?.let { reais(it) } ?: "—")
                    LinhaValor("Custou até agora", reais(rebanho.custo))
                    AvisosDaConta(rebanho)
                } else Aviso("Seu cargo não vê os valores em R$. Aqui aparece só o ganho de peso.")
            }

            // ------------------------------------------------------- lotes
            item(key = "lotes") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Lotes", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    LinhaQuebravel(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AgruparLote.entries.forEach {
                            ChipOpcao(it.rotulo, it == agrupar, { onAgrupar(it) })
                        }
                    }
                }
            }
            if (lotes.isEmpty()) item(key = "semLotes") {
                Text("Nenhum animal na base ainda.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            items(if (todosLotes) lotes else lotes.take(LOTES_A_VISTA), key = { it.chave }) { g ->
                CartaoLote(g, estado.veValores) { onAbrirLote(g) }
            }
            if (lotes.size > LOTES_A_VISTA) item(key = "verTodos") {
                TextButton(onClick = { todosLotes = !todosLotes }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (todosLotes) "Mostrar menos" else "Ver todos os lotes (${lotes.size})", color = AccentText)
                }
            }

            // ------------------------------------------------------- período
            item(key = "periodo") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("No período", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    LinhaQuebravel(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PeriodoPainel.entries.forEach {
                            ChipOpcao(it.rotulo, it == estado.periodo, { onPeriodo(it) })
                        }
                    }
                }
            }
            // sem internet, trocar o período não pode mostrar os números do período anterior
            if (painel.periodo != null && painel.periodo != estado.periodo.codigo) {
                item(key = "outroPeriodo") {
                    if (estado.carregando) EsqueletoCartoes(2)
                    else Nota("Os números deste período só aparecem com internet.")
                }
                return@LazyColumn
            }
            item(key = "ganho") {
                CartaoPainel("Ganho de peso") {
                    if (painel.gmdMedio == null) {
                        Text("Nenhuma pesagem no período.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    } else {
                        Numeros(
                            "Por dia" to textoGmd(painel.gmdMedio).removeSuffix(" kg/dia") + " kg",
                            "Total" to (painel.ganhoKg?.let(::kg) ?: "—"),
                            "Arrobas" to (painel.arrobas?.let { String.format(PT, "%,.1f @", it) } ?: "—")
                        )
                        GraficoLinha(
                            painel.gmdMensal.orEmpty().map { PontoGrafico(rotuloMes(it.mes), it.gmd) },
                            formatar = ::textoGmd,
                            descricao = "Ganho por dia em cada mês"
                        )
                        painel.animaisComGmd?.let {
                            Nota("${textoAnimais(it)} com pesagem no período.")
                        }
                    }
                }
            }
            if (estado.veValores) item(key = "dinheiro") {
                CartaoPainel("Dinheiro que entrou e saiu") {
                    Numeros(
                        "Recebeu" to reaisCurto(painel.receita ?: 0.0),
                        "Gastou" to reaisCurto(painel.custo ?: 0.0),
                        "Saldo" to reaisCurtoComSinal(painel.resultado ?: 0.0)
                    )
                    GraficoBarras(
                        painel.receitaCustoMensal.orEmpty().map {
                            ParDeBarras(rotuloMes(it.mes), it.receita ?: 0.0, it.custo ?: 0.0)
                        },
                        nomes = "Recebeu" to "Gastou",
                        cores = AccentIcon to WarningText,
                        formatar = { reais(it) }
                    )
                    Nota("Aqui o remédio conta quando entra no estoque. Nos lotes, só quando é aplicado.")
                }
            }
        }
    }

    if (editandoPreco) DialogoPreco(
        estado,
        onFechar = { editandoPreco = false },
        onSalvar = { onPreco(it); editandoPreco = false }
    )
}

@Composable
private fun CartaoLote(g: GrupoLote, veValores: Boolean, onClick: () -> Unit) {
    val c = g.contas
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Surface),
        border = BorderStroke(1.dp, Border)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(g.titulo, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                g.apoio?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
                Text(
                    listOfNotNull(textoAnimais(c.total), c.gmd?.let { textoGmd(it) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (veValores) Column(horizontalAlignment = Alignment.End) {
                Text(
                    c.resultado?.let { reaisCurtoComSinal(it) } ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                    color = corDoResultado(c.resultado)
                )
                Text(
                    when {
                        c.naConta == 0 -> "sem custo lançado"
                        c.resultado == null -> "sem preço da @"
                        c.naConta < c.total -> "${c.naConta} de ${c.total} na conta"
                        c.resultado!! < 0 -> "prejuízo"
                        else -> "lucro"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = AccentIcon, modifier = Modifier.size(20.dp))
        }
    }
}

// ============================================================================ lote

@Composable
fun LoteDesempenhoScreen(
    grupo: GrupoLote?,
    estado: EstadoPainel,
    eventos: List<Evento>,
    /** Só o que está no rebanho do celular abre a ficha (vendido e morto não ficam nele). */
    temFicha: (AnimalContasDto) -> Boolean,
    onAbrirAnimal: (AnimalContasDto) -> Unit,
    onPreco: (Double?) -> Unit,
    onAtualizar: () -> Unit,
    onVoltar: () -> Unit
) {
    var editandoPreco by rememberSaveable { mutableStateOf(false) }
    val curva = remember(grupo?.animais, eventos) {
        val doLote = grupo?.animais.orEmpty()
        val brincos = doLote.mapNotNull { it.brinco?.trim()?.lowercase() }.toHashSet()
        val porBrinco = eventos.asSequence()
            .filter { it.tipo == TipoEvento.PESAGEM }
            .groupBy { it.brinco.trim().lowercase() }
            .filterKeys { it in brincos }
        curvaDePeso(doLote, porBrinco)
    }

    Column(Modifier.fillMaxSize().background(Background)) {
        CabecalhoVerde(
            titulo = grupo?.titulo ?: "Lote",
            subtitulo = grupo?.apoio ?: estado.quandoAtualizou(),
            onVoltar = onVoltar,
            direita = { BotaoAtualizar(estado.carregando, onAtualizar) }
        )
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = margens(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            estado.erro?.let { item(key = "erro") { Aviso(if (grupo == null) it else "$it Mostrando os últimos dados.") } }
            if (grupo == null) {
                item(key = "vazio") {
                    if (estado.carregando) EsqueletoCartoes(4)
                    else Text("Este lote não tem mais animais.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                return@LazyColumn
            }
            val c = grupo.contas

            // ------------------------------------------------------- a conta
            if (estado.veValores) item(key = "conta") {
                CartaoPainel(if (c.ativos > 0) "Resultado se vender hoje" else "Resultado do lote") {
                    if (c.naConta == 0) {
                        Text(
                            "Nenhum animal deste lote tem valor de compra lançado. Coloque a compra no site para ver o lucro.",
                            style = MaterialTheme.typography.bodyMedium, color = TextSecondary
                        )
                    } else {
                        ResultadoGrande(c.resultado, c.margem)
                        if (c.ativos > 0) LinhaPreco(estado, onEditar = { editandoPreco = true })
                        HorizontalDivider(color = Border)
                        val n = c.naConta
                        LinhaValor("Compra dos animais", reais(c.compra), porCabeca(c.compra, n))
                        LinhaValor("Remédio e vacina", reais(c.remedio), porCabeca(c.remedio, n))
                        LinhaValor("Gastou no total", reais(c.custo), porCabeca(c.custo, n), forte = true)
                        HorizontalDivider(color = Border)
                        if (c.vendidos > 0) LinhaValor("Já recebeu das vendas", reais(c.recebido), textoAnimais(c.vendidos))
                        if (c.ativos > 0) LinhaValor(
                            "Vale hoje no pasto", c.valorHoje?.let { reais(it) } ?: "—", textoAnimais(c.ativos)
                        )
                        c.arrobaDeEmpate?.let {
                            HorizontalDivider(color = Border)
                            LinhaValor("Preço da @ que só empata", reais(it, 2), "abaixo disso, o que está no pasto dá prejuízo")
                        }
                    }
                    AvisosDaConta(c)
                    Nota("Compra já com frete e comissão. Comida e outros gastos ainda não entram.")
                }
            }

            // ------------------------------------------------------- peso
            item(key = "peso") {
                CartaoPainel("Ganho de peso") {
                    Numeros(
                        "Chegou com" to (c.pesoChegada?.let(::kg) ?: "—"),
                        "Hoje" to (c.pesoHoje?.let(::kg) ?: "—"),
                        "Ganhou" to (c.ganhoMedio?.let { String.format(PT, "%+,.0f kg", it) } ?: "—")
                    )
                    Numeros(
                        "Por dia" to (c.gmd?.let { textoGmd(it).removeSuffix(" kg/dia") + " kg" } ?: "—"),
                        "Dias na fazenda" to (c.diasMedio?.toString() ?: "—"),
                        "Lote todo" to (c.ganhoTotal?.let { String.format(PT, "%+,.1f @", it / estado.kgArroba) } ?: "—")
                    )
                    val formato = remember { DateTimeFormatter.ofPattern("dd/MM/yy") }
                    if (curva.size >= 3) {
                        Text("Peso médio", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                        GraficoLinha(
                            curva.map { PontoGrafico(it.dia.format(formato), it.kg) },
                            formatar = ::kg,
                            descricao = "Peso médio do lote"
                        )
                    }
                    Nota(
                        if (c.comGanho == 0) "Nenhum animal foi pesado depois de chegar."
                        else "Média por animal, de ${c.comGanho} de ${c.total} com pesagem depois da chegada."
                    )
                }
            }

            // ------------------------------------------------------- situação
            item(key = "situacao") {
                CartaoPainel("Animais") {
                    Numeros(
                        "No pasto" to c.ativos.toString(),
                        "Vendidos" to c.vendidos.toString(),
                        "Mortos ou descarte" to c.perdidos.toString()
                    )
                }
            }

            // ------------------------------------------------------- quem ganha mais
            val porGanho = grupo.animais.filter { it.gmdTotal != null }.sortedByDescending { it.gmdTotal }
            if (porGanho.size >= 2) {
                val n = minOf(5, porGanho.size / 2)
                item(key = "melhores") {
                    ListaDeAnimais("Quem mais ganha peso", porGanho.take(n), temFicha, onAbrirAnimal)
                }
                item(key = "piores") {
                    ListaDeAnimais("Quem menos ganha peso", porGanho.takeLast(n).reversed(), temFicha, onAbrirAnimal)
                }
            }
        }
    }

    if (editandoPreco) DialogoPreco(
        estado,
        onFechar = { editandoPreco = false },
        onSalvar = { onPreco(it); editandoPreco = false }
    )
}

@Composable
private fun ListaDeAnimais(
    titulo: String,
    animais: List<AnimalContasDto>,
    temFicha: (AnimalContasDto) -> Boolean,
    onAbrir: (AnimalContasDto) -> Unit
) {
    CartaoPainel(titulo) {
        Column {
            animais.forEachIndexed { i, a ->
                if (i > 0) HorizontalDivider(color = Border)
                val abre = temFicha(a)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .then(if (abre) Modifier.clickable { onAbrir(a) } else Modifier)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(a.brinco.orEmpty(), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            listOfNotNull(
                                a.pesoAtual?.let(::kg),
                                a.status?.takeIf { !a.ativo() }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = TextSecondary
                        )
                    }
                    Text(textoGmd(a.gmdTotal!!), style = MaterialTheme.typography.titleSmall, color = corDoResultado(a.gmdTotal * 100))
                    if (abre) Icon(
                        Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null,
                        tint = AccentIcon, modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

// ============================================================================ peças

@Composable
private fun margens() = PaddingValues(
    start = 16.dp, end = 16.dp, top = 16.dp,
    bottom = 28.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
)

private fun EstadoPainel.quandoAtualizou(): String = when {
    carregando && em == null -> "Buscando na base…"
    em == null -> "Rebanho e dinheiro"
    else -> "Atualizado em " + SimpleDateFormat("dd/MM 'às' HH:mm", PT).format(Date(em))
}

private fun porCabeca(total: Double, n: Int): String? =
    if (n > 0 && total > 0) "${reais(total / n)} por animal" else null

@Composable
private fun BotaoAtualizar(carregando: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = !carregando) {
        if (carregando) CircularProgressIndicator(Modifier.size(22.dp), color = OnBrand, strokeWidth = 2.5.dp)
        else Icon(Icons.Outlined.Refresh, contentDescription = "Atualizar", tint = OnBrand)
    }
}

@Composable
private fun CartaoPainel(titulo: String, conteudo: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Surface),
        border = BorderStroke(1.dp, Border)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, color = AccentText)
            conteudo()
        }
    }
}

@Composable
private fun ResultadoGrande(resultado: Double?, margem: Double?) {
    if (resultado == null) {
        Text("Coloque o preço da @ para ver o resultado.", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
        return
    }
    Column {
        // valor de milhões não cabe numa linha com a letra desse tamanho
        Text(if (abs(resultado) >= 1e7) reaisCurtoComSinal(resultado) else reaisComSinal(resultado), style = MaterialTheme.typography.displayMedium, color = corDoResultado(resultado))
        Text(
            (if (resultado < 0) "de prejuízo" else "de lucro") +
                    (margem?.let { String.format(PT, " · %+.1f%% sobre o que gastou", it) } ?: ""),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}

@Composable
private fun LinhaPreco(estado: EstadoPainel, onEditar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Mudar o preço da @", onClick = onEditar),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                estado.precoArroba?.let { "@ a ${reais(it, 2)}" } ?: "Preço da @ não cadastrado",
                style = MaterialTheme.typography.titleSmall, color = TextPrimary
            )
            Text(
                when {
                    estado.precoDigitado != null -> "Preço digitado neste celular"
                    estado.precoArroba != null -> "Preço cadastrado na fazenda"
                    else -> "Toque para colocar"
                },
                style = MaterialTheme.typography.bodySmall, color = TextSecondary
            )
        }
        Icon(Icons.Outlined.Edit, contentDescription = null, tint = AccentIcon, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun LinhaValor(rotulo: String, valor: String, apoio: String? = null, forte: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                rotulo,
                style = if (forte) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
            apoio?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
        }
        Text(valor, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
    }
}

@Composable
private fun Numeros(vararg itens: Pair<String, String>) {
    LinhaOuColuna(espaco = 10.dp) {
        itens.forEach { (rotulo, valor) ->
            Column(Modifier.parte()) {
                Text(valor, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(rotulo, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

/** Por que a conta pode estar incompleta: um valor parcial nunca pode parecer total. */
@Composable
private fun AvisosDaConta(c: ContasLote) {
    val avisos = listOfNotNull(
        c.semCusto.takeIf { it > 0 }?.let { "${textoAnimais(it)} sem valor de compra ${if (it == 1) "ficou" else "ficaram"} fora da conta." },
        c.semValor.takeIf { it > 0 }?.let { "${textoAnimais(it)} sem peso ou sem valor de venda ${if (it == 1) "ficou" else "ficaram"} fora da conta." },
        c.remedioSemPreco.takeIf { it > 0 }?.let { "${textoAnimais(it)} com remédio sem preço no estoque: o gasto real é maior." }
    )
    if (avisos.isNotEmpty()) Aviso(avisos.joinToString("\n"))
}

@Composable
private fun Aviso(texto: String) {
    Text(
        texto,
        Modifier.fillMaxWidth().background(WarningBg, RoundedCornerShape(12.dp)).padding(12.dp),
        style = MaterialTheme.typography.bodySmall,
        color = WarningText
    )
}

@Composable
private fun Nota(texto: String) {
    Text(texto, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
}

@Composable
private fun DialogoPreco(estado: EstadoPainel, onFechar: () -> Unit, onSalvar: (Double?) -> Unit) {
    var texto by rememberSaveable {
        mutableStateOf(estado.precoArroba?.let { String.format(PT, "%.2f", it) }.orEmpty())
    }
    val valor = texto.trim().replace(".", if ("," in texto) "" else ".").replace(',', '.')
        .toDoubleOrNull()?.takeIf { it > 0 && it < 10_000 }
    AlertDialogPadrao(
        onDismissRequest = onFechar,
        title = { Text("Preço da @") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { novo -> texto = novo.filter { it.isDigit() || it == ',' || it == '.' }.take(9) },
                    label = { Text("R$ por @") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = gestbovFieldColors()
                )
                Text(
                    "Vale só neste celular, para simular. O preço da fazenda no site não muda.",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSalvar(valor) }, enabled = valor != null) { Text("Usar este preço") }
        },
        dismissButton = {
            if (estado.precoDigitado != null) TextButton(onClick = { onSalvar(null) }) { Text("Usar o da fazenda") }
            else TextButton(onClick = onFechar) { Text("Cancelar") }
        }
    )
}
