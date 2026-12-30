package br.com.alura.gestbov.ui

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alura.gestbov.balanca.BalancaBluetooth
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.Resultado
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.bastao.TipoAparelho
import br.com.alura.gestbov.bastao.TrechoRecebido
import br.com.alura.gestbov.bastao.diagnosticar
import br.com.alura.gestbov.bastao.textoDoTeste
import br.com.alura.gestbov.ui.caderneta.BotaoPrincipal
import br.com.alura.gestbov.ui.caderneta.CabecalhoVerde
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Bastão ou balança de outra marca: conecta, mostra o que chega e diz se funciona no app.
 * Não grava peso nem abre animal; o resultado pode ser enviado para adaptar o app.
 */
@Composable
fun TestarAparelhoScreen(
    bastao: BastaoBluetooth,
    balanca: BalancaBluetooth,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier
) {
    ManterTelaLigada()
    var tipo by rememberSaveable { mutableStateOf(TipoAparelho.BASTAO) }
    val ehBalanca = tipo == TipoAparelho.BALANCA
    val captura = if (ehBalanca) balanca.captura else bastao.captura
    val estado by (if (ehBalanca) balanca.estado else bastao.estado).collectAsStateWithLifecycle()
    val recebido by captura.recebido.collectAsStateWithLifecycle()

    DisposableEffect(captura) {
        captura.ligar()
        onDispose { captura.desligar() }
    }

    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            agora = System.currentTimeMillis()
        }
    }
    // outro aparelho conectado: o que veio do anterior não conta
    val endereco = if (ehBalanca) balanca.enderecoSalvo else bastao.enderecoSalvo
    var enderecoAnterior by remember(tipo) { mutableStateOf(endereco) }
    LaunchedEffect(endereco, estado.nome) {
        if (endereco != enderecoAnterior) captura.limpar()
        enderecoAnterior = endereco
    }
    val desde = remember(tipo, endereco, estado.status) { System.currentTimeMillis() }
    val soBle = remember(tipo, endereco, estado.status) {
        if (ehBalanca) balanca.salvoSoBle() else bastao.salvoSoBle()
    }
    val d = diagnosticar(tipo, estado.status, recebido, desde, agora, soBle)

    // com o Bluetooth desligado o Android não diz o nome e vem o endereço, que não serve para ninguém
    val nome = estado.nome?.takeIf { it != endereco }

    val contexto = LocalContext.current
    val hora = remember { SimpleDateFormat("HH:mm:ss", Locale.forLanguageTag("pt-BR")) }

    fun enviar() {
        val versao = runCatching {
            contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName
        }.getOrNull() ?: "?"
        val texto = textoDoTeste(
            tipo, nome, d, recebido,
            celular = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}",
            versaoApp = versao
        ) { hora.format(Date(it)) }
        val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
        runCatching { contexto.startActivity(Intent.createChooser(envio, "Enviar resultado do teste")) }
    }

    Column(modifier.fillMaxSize().background(Background)) {
        CabecalhoVerde(titulo = "Testar aparelho", subtitulo = "Veja se outra marca funciona no app", onVoltar = onVoltar)

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OpcaoTipo("Bastão", !ehBalanca, Modifier.weight(1f)) { tipo = TipoAparelho.BASTAO }
                    OpcaoTipo("Balança", ehBalanca, Modifier.weight(1f)) { tipo = TipoAparelho.BALANCA }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Aparelho", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            nome ?: if (endereco != null) "O último que você usou" else "Toque ao lado para conectar",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (estado.status == StatusBastao.CONECTADO) SuccessText else TextSecondary
                        )
                    }
                    if (ehBalanca) BotaoBalanca(balanca) else BotaoBastao(bastao)
                }
            }
            item {
                val (fundo, cor) = when (d.resultado) {
                    Resultado.FUNCIONA -> SuccessBg to SuccessText
                    Resultado.ATENCAO, Resultado.NAO_ENTENDEU -> WarningBg to WarningText
                    Resultado.ESPERANDO -> Surface to TextPrimary
                }
                val forma = RoundedCornerShape(14.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(fundo, forma)
                        .border(1.dp, if (fundo == Surface) Border else fundo, forma)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(d.titulo, style = MaterialTheme.typography.titleMedium, color = cor)
                    Text(d.explicacao, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }
            }
            if (recebido.ultimoEm != null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "O que está chegando",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        TextButton(onClick = { captura.limpar() }) { Text("Limpar", color = AccentText) }
                    }
                }
                if (recebido.sobra.isNotEmpty() && recebido.trechos.isEmpty()) item {
                    LinhaRecebida(TrechoRecebido(recebido.sobra, null, 1, recebido.ultimoEm ?: agora, false))
                }
                items(recebido.trechos.take(10)) { LinhaRecebida(it) }
            }
        }

        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
            BotaoPrincipal(
                texto = "Enviar resultado",
                onClick = ::enviar,
                habilitado = d.resultado != Resultado.ESPERANDO,
                comSeta = false
            )
        }
    }
}

@Composable
private fun OpcaoTipo(texto: String, escolhido: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(12.dp)
    Row(
        modifier
            .heightIn(min = 52.dp)
            .background(if (escolhido) PrimaryGreen else Surface, forma)
            .border(1.dp, if (escolhido) PrimaryGreen else Border, forma)
            .selectable(selected = escolhido, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(texto, style = MaterialTheme.typography.titleSmall, color = if (escolhido) OnBrand else TextPrimary)
    }
}

@Composable
private fun LinhaRecebida(t: TrechoRecebido) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            t.texto + if (t.vezes > 1) "  (${t.vezes} vezes)" else "",
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = TextPrimary
        )
        Text(
            t.entendido?.let { "O app leu $it" } ?: "O app não entendeu",
            style = MaterialTheme.typography.bodySmall,
            color = if (t.entendido != null) SuccessText else WarningText
        )
        HorizontalDivider(Modifier.padding(top = 8.dp), color = Border)
    }
}
