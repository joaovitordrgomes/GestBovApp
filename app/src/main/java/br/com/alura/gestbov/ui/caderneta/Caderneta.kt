package br.com.alura.gestbov.ui.caderneta

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DangerBg
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.DarkGreen
import br.com.alura.gestbov.ui.theme.ForestGreen
import br.com.alura.gestbov.ui.theme.InfoBg
import br.com.alura.gestbov.ui.theme.InfoText
import br.com.alura.gestbov.ui.theme.Inter
import br.com.alura.gestbov.ui.theme.ModoTema
import br.com.alura.gestbov.ui.theme.Rubik
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import br.com.alura.gestbov.ui.theme.spLimitado

/*
 * Caderneta de curral: as peças comuns do GestBov 2 (guia do sistema, Etapa 2 dos desenhos).
 *
 *  - Brinco    -> o animal sempre aparece dentro da forma da orelha do brinco (assinatura).
 *  - Riscos    -> progresso do lote em riscos de cinco, como se conta gado na porteira.
 *  - Regua / LinhaCaderneta -> estrutura por linhas, sem caixas.
 *  - BotaoPrincipal (um por tela, embaixo, 72 dp) / BotaoSecundario (64 dp) / BotaoTexto (48 dp).
 *  - FaixaInferior -> resultado que sobe da beira da tela (salvo, confira, erro, informação).
 *
 * Raios com motivo: 2 dp barras e riscos · 8 dp campos e chips · 12 dp botões ·
 * 20 dp só nos cantos de cima da faixa · brinco: metade da largura em cima, 16% embaixo.
 */

/** Medidas fixas da grade (4 dp). */
object Grade {
    val margem = 20.dp
    val bloco = 16.dp
    val secao = 24.dp
    val alvoMinimo = 48.dp
    val botaoSecundario = 64.dp
    val botaoPrincipal = 72.dp
    val linha = 56.dp
}

/** Cor do brinco (identidade do animal), igual à da marca nos dois temas. */
val CorBrinco: Color get() = if (ModoTema.escuro) DarkGreen else ForestGreen

/** Cor da ação principal e do texto por cima dela. */
val CorAcao: Color get() = if (ModoTema.escuro) Color(0xFF6FCF86) else Color(0xFF2F6B3A)
val CorSobreAcao: Color get() = if (ModoTema.escuro) Color(0xFF0A2412) else Color.White

/** Riscos e pauta: o que já foi feito em verde do brinco, o que falta na cor da linha. */
private val CorRiscoFeito: Color get() = if (ModoTema.escuro) Color(0xFF6FCF86) else ForestGreen

/** Linha forte do topo da página (régua). */
val CorRegua: Color get() = TextPrimary

enum class EstadoBrinco { Esperando, Lido, Salvo, Confira }

/**
 * O brinco: forma da orelha com o furo em cima e o número embaixo.
 * [largura] define tudo: altura = 1,17 × largura, número = 38% da largura.
 */
@Composable
fun Brinco(
    numero: String,
    modifier: Modifier = Modifier,
    largura: Dp = 96.dp,
    estado: EstadoBrinco = EstadoBrinco.Lido,
    descricao: String? = null
) {
    val raioBaixo = 16
    val forma = RoundedCornerShape(
        topStartPercent = 50,
        topEndPercent = 50,
        bottomEndPercent = raioBaixo,
        bottomStartPercent = raioBaixo
    )
    val altura = largura * 1.17f
    val furo = maxOf(10.dp, largura * 0.15f)
    val tamanhoNumero = (largura.value * 0.38f)
    val texto = when (estado) {
        EstadoBrinco.Esperando -> TextSecondary
        EstadoBrinco.Confira -> WarningText
        else -> Color.White
    }
    val rotulo = descricao ?: when (estado) {
        EstadoBrinco.Esperando -> "Brinco ainda não lido"
        EstadoBrinco.Salvo -> "Brinco $numero, salvo"
        EstadoBrinco.Confira -> "Brinco $numero, confira"
        EstadoBrinco.Lido -> "Brinco $numero"
    }
    Box(
        modifier
            .size(width = largura, height = altura)
            .semantics { contentDescription = rotulo }
    ) {
        val base = Modifier.size(width = largura, height = altura)
        when (estado) {
            EstadoBrinco.Esperando -> Canvas(base) {
                val traco = 3.dp.toPx()
                val tracejado = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                val contorno = forma.createOutline(size, layoutDirection, this)
                drawOutline(
                    contorno,
                    color = texto,
                    style = Stroke(width = traco, pathEffect = tracejado)
                )
                drawCircle(
                    color = texto, radius = furo.toPx() / 2,
                    center = Offset(size.width / 2, largura.toPx() * 0.12f + furo.toPx() / 2),
                    style = Stroke(width = traco, pathEffect = tracejado)
                )
            }

            EstadoBrinco.Confira -> Box(
                base
                    .background(WarningBg, forma)
                    .border(2.dp, WarningText, forma)
            )

            else -> Box(base.background(CorBrinco, forma))
        }
        if (estado != EstadoBrinco.Esperando) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = largura * 0.12f)
                    .size(furo)
                    .background(Background, CircleShape)
            )
        }
        Text(
            numero,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = altura * 0.15f),
            style = TextStyle(
                fontFamily = Rubik,
                fontWeight = FontWeight.Bold,
                fontSize = spLimitado(tamanhoNumero, 1f)
            ),
            color = texto,
            maxLines = 1
        )
        if (estado == EstadoBrinco.Salvo) {
            val selo = maxOf(22.dp, largura * 0.32f)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = selo / 4, y = selo / 5)
                    .size(selo)
                    .background(SuccessText, CircleShape)
                    .border(3.dp, Background, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = Background,
                    modifier = Modifier.size(selo * 0.55f)
                )
            }
        }
    }
}

/**
 * Riscos de cinco: quatro riscos em pé e o quinto atravessado.
 * Os já feitos ficam no verde do brinco; os que faltam, na cor da linha.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Riscos(
    feitos: Int,
    total: Int,
    modifier: Modifier = Modifier,
    altura: Dp = 18.dp
) {
    val passo = altura * 0.2f
    val traco = maxOf(2.dp, altura * 0.11f)
    val feito = CorRiscoFeito
    val falta = Border
    FlowRow(
        modifier.semantics { contentDescription = "$feitos de $total" },
        horizontalArrangement = Arrangement.spacedBy(altura / 3),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        var i = 0
        while (i < total) {
            val n = minOf(5, total - i)
            val inicio = i
            Canvas(Modifier.size(width = passo * 3 + traco, height = altura)) {
                val p = passo.toPx()
                val t = traco.toPx()
                for (k in 0 until minOf(4, n)) {
                    val x = k * p + t / 2
                    drawLine(
                        color = if (inicio + k < feitos) feito else falta,
                        start = Offset(x, 0f), end = Offset(x, size.height),
                        strokeWidth = t, cap = StrokeCap.Round
                    )
                }
                if (n == 5) {
                    drawLine(
                        color = if (inicio + 5 <= feitos) feito else falta,
                        start = Offset(-t, size.height * 0.85f),
                        end = Offset(size.width + t, size.height * 0.15f),
                        strokeWidth = t,
                        cap = StrokeCap.Round
                    )
                }
            }
            i += 5
        }
    }
}

/** Linha forte de cima da página. */
@Composable
fun Regua(modifier: Modifier = Modifier, espessura: Dp = 2.dp) {
    HorizontalDivider(modifier, thickness = espessura, color = CorRegua)
}

/** Rótulo de seção: maiúsculas pequenas, cinza, com espaço entre letras. */
@Composable
fun Rotulo(texto: String, modifier: Modifier = Modifier) {
    Text(
        texto.uppercase(),
        modifier = modifier,
        style = TextStyle(
            fontFamily = Inter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            letterSpacing = 1.sp
        ),
        color = TextSecondary
    )
}

/**
 * Linha da caderneta: ícone (ou brinco) à esquerda, texto, e algo à direita.
 * Sem caixa: só a linha de baixo separa.
 */
@Composable
fun LinhaCaderneta(
    titulo: String,
    modifier: Modifier = Modifier,
    apoio: String? = null,
    alturaMinima: Dp = Grade.linha,
    linhaEmCima: Boolean = false,
    inicio: (@Composable () -> Unit)? = null,
    fim: (@Composable RowScope.() -> Unit)? = null,
    tituloForte: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    Column(modifier.fillMaxWidth()) {
        if (linhaEmCima) HorizontalDivider(color = Border)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = alturaMinima)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            inicio?.invoke()
            Column(Modifier.weight(1f)) {
                Text(
                    titulo,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = if (tituloForte) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 17.sp
                    ),
                    color = TextPrimary
                )
                if (apoio != null) {
                    Text(
                        apoio,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp
                        ),
                        color = TextSecondary
                    )
                }
            }
            fim?.invoke(this)
        }
        HorizontalDivider(color = Border)
    }
}

/** Ação principal da tela: uma só, embaixo, ao alcance do polegar. */
@Composable
fun BotaoPrincipal(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    comSeta: Boolean = true,
    altura: Dp = Grade.botaoPrincipal
) {
    Button(
        onClick = onClick,
        enabled = habilitado,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = altura),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = CorAcao, contentColor = CorSobreAcao),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp)
    ) {
        Text(
            texto,
            modifier = Modifier.weight(1f, fill = !comSeta),
            style = TextStyle(
                fontFamily = Rubik,
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (comSeta) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/** Ação de apoio (plano B): contorno verde, fundo da superfície. */
@Composable
fun BotaoSecundario(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icone: ImageVector? = null,
    corBorda: Color = CorAcao,
    altura: Dp = Grade.botaoSecundario,
    habilitado: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = habilitado,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = altura),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(2.dp, corBorda),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Surface,
            contentColor = TextPrimary
        )
    ) {
        if (icone != null) {
            Icon(
                icone,
                contentDescription = null,
                tint = AccentIcon,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            texto,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp
            )
        )
    }
}

/** Ação de texto (48 dp), para o que é raro. */
@Composable
fun BotaoTexto(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cor: Color = AccentText
) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = Grade.alvoMinimo)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            texto,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            ),
            color = cor
        )
    }
}

enum class TipoAviso { Salvo, Confira, Erro, Informacao }

private data class CoresAviso(val texto: Color, val fundo: Color, val icone: ImageVector)

private fun coresDe(tipo: TipoAviso): CoresAviso = when (tipo) {
    TipoAviso.Salvo -> CoresAviso(SuccessText, SuccessBg, Icons.Outlined.CheckCircle)
    TipoAviso.Confira -> CoresAviso(WarningText, WarningBg, Icons.Outlined.WarningAmber)
    TipoAviso.Erro -> CoresAviso(DangerText, DangerBg, Icons.Outlined.ErrorOutline)
    TipoAviso.Informacao -> CoresAviso(InfoText, InfoBg, Icons.Outlined.Info)
}

/**
 * Faixa que sobe da beira de baixo da tela: cor + ícone + texto curto.
 * O título usa a cor do tipo só quando é grande (24 sp); o texto corrido fica na cor do texto,
 * porque o amarelo da paleta não chega a 4,5:1 em letra pequena.
 */
@Composable
fun FaixaInferior(
    tipo: TipoAviso,
    titulo: String,
    modifier: Modifier = Modifier,
    texto: String? = null,
    tituloGrande: Boolean = tipo == TipoAviso.Confira || tipo == TipoAviso.Erro,
    /** false quando a faixa fica acima de outra coisa (o botão de baixo já cuida da barra do sistema). */
    comBarraDoSistema: Boolean = true,
    direita: (@Composable () -> Unit)? = null,
    acoes: (@Composable ColumnScope.() -> Unit)? = null
) {
    val c = coresDe(tipo)
    Column(
        modifier
            .fillMaxWidth()
            .background(c.fundo, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .semantics {
                liveRegion =
                    if (tipo == TipoAviso.Salvo || tipo == TipoAviso.Informacao) LiveRegionMode.Polite else LiveRegionMode.Assertive
            }
            .then(if (comBarraDoSistema) Modifier.navigationBarsPadding() else Modifier)
            .padding(
                start = Grade.margem,
                end = Grade.margem,
                top = 20.dp,
                bottom = if (comBarraDoSistema) 24.dp else 16.dp
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = if (texto == null) Alignment.CenterVertically else Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                c.icone,
                contentDescription = null,
                tint = c.texto,
                modifier = Modifier.size(30.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    titulo,
                    style = TextStyle(
                        fontFamily = Rubik,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (tituloGrande) 24.sp else 20.sp
                    ),
                    color = if (tituloGrande) c.texto else TextPrimary
                )
                if (texto != null) {
                    Text(
                        texto,
                        style = TextStyle(fontFamily = Inter, fontSize = 16.sp, lineHeight = 21.sp),
                        color = TextPrimary
                    )
                }
            }
            direita?.invoke()
        }
        acoes?.invoke(this)
    }
}

/** Aviso dentro da página (não sobe da beira): para dicas e estados que não param o trabalho. */
@Composable
fun AvisoNaPagina(tipo: TipoAviso, texto: String, modifier: Modifier = Modifier) {
    val c = coresDe(tipo)
    Row(
        modifier
            .fillMaxWidth()
            .background(c.fundo, RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(c.icone, contentDescription = null, tint = c.texto, modifier = Modifier.size(20.dp))
        Text(
            texto,
            style = TextStyle(fontFamily = Inter, fontSize = 15.sp, lineHeight = 20.sp),
            color = TextPrimary
        )
    }
}

/** Número grande com unidade ao lado (peso, contadores). */
@Composable
fun NumeroGrande(
    valor: String,
    unidade: String? = null,
    modifier: Modifier = Modifier,
    tamanho: Float = 124f,
    firme: Boolean = true,
    cor: Color = TextPrimary
) {
    Row(
        modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            valor,
            style = TextStyle(
                fontFamily = Rubik,
                fontWeight = if (firme) FontWeight.Bold else FontWeight.Normal,
                fontSize = spLimitado(tamanho, 1.13f),
                letterSpacing = (-2).sp,
                lineHeight = spLimitado(tamanho * 0.95f, 1.13f)
            ),
            color = cor,
            maxLines = 1
        )
        if (unidade != null) {
            Text(
                unidade,
                modifier = Modifier.padding(bottom = (tamanho * 0.12f).dp),
                style = TextStyle(
                    fontFamily = Rubik,
                    fontWeight = FontWeight.Medium,
                    fontSize = 28.sp
                ),
                color = TextSecondary
            )
        }
    }
}

/** Barra de 5 traços que enche enquanto o peso firma (0..5). */
@Composable
fun TracosFirmeza(cheios: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(5) { i ->
            Box(
                Modifier
                    .weight(1f)
                    .height(10.dp)
                    .background(if (i < cheios) CorRiscoFeito else Border, RoundedCornerShape(2.dp))
            )
        }
    }
}

/** Escolha entre poucas opções (chips quadrados de 8 dp). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Escolhas(
    opcoes: List<String>,
    selecionada: String?,
    onEscolher: (String) -> Unit,
    modifier: Modifier = Modifier,
    altura: Dp = 48.dp
) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        opcoes.forEach { op ->
            val sel = op == selecionada
            Box(
                Modifier
                    .heightIn(min = altura)
                    .background(if (sel) SuccessBg else Surface, RoundedCornerShape(8.dp))
                    .border(
                        if (sel) 2.dp else 1.dp,
                        if (sel) CorAcao else Border,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { onEscolher(op) }
                    .semantics { contentDescription = if (sel) "$op, escolhido" else op }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    op,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    ),
                    color = TextPrimary
                )
            }
        }
    }
}

/**
 * Seção numerada da caderneta (passo 1, 2, 3 de uma tela de campo): sem caixa nem sombra,
 * só a linha em cima, o número e o título. Substitui os antigos cartões com sombra.
 */
@Composable
fun SecaoCaderneta(
    numero: Int,
    titulo: String,
    subtitulo: String,
    modifier: Modifier = Modifier,
    acao: (@Composable () -> Unit)? = null,
    conteudo: @Composable () -> Unit
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        HorizontalDivider(color = Border)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                numero.toString(),
                style = TextStyle(
                    fontFamily = Rubik,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                ),
                color = AccentText
            )
            Column(Modifier.weight(1f)) {
                Text(
                    titulo,
                    style = TextStyle(
                        fontFamily = Rubik,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp
                    ),
                    color = TextPrimary
                )
                if (subtitulo.isNotBlank()) {
                    Text(
                        subtitulo,
                        style = TextStyle(fontFamily = Inter, fontSize = 14.sp),
                        color = TextSecondary
                    )
                }
            }
            acao?.invoke()
        }
        conteudo()
    }
}

/** Topo de uma página da caderneta: "Voltar", título grande, apoio e a régua. */
@Composable
fun CabecalhoPagina(
    titulo: String,
    subtitulo: String?,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .heightIn(min = Grade.alvoMinimo)
                .clickable(onClick = onVoltar)
                .semantics { contentDescription = "Voltar" },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "Voltar",
                style = TextStyle(
                    fontFamily = Rubik,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                ),
                color = TextPrimary
            )
        }
        Text(
            titulo,
            style = TextStyle(
                fontFamily = Rubik,
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp
            ),
            color = TextPrimary
        )
        if (!subtitulo.isNullOrBlank()) {
            Text(
                subtitulo,
                modifier = Modifier.padding(top = 2.dp),
                style = TextStyle(fontFamily = Inter, fontSize = 15.sp),
                color = TextSecondary
            )
        }
        Spacer(Modifier.height(12.dp))
        Regua()
    }
}

