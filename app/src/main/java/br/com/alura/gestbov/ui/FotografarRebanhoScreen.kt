@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package br.com.alura.gestbov.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.ArquivosFoto
import br.com.alura.gestbov.data.acharAnimalPorCodigo
import br.com.alura.gestbov.data.animalPeloBrinco
import br.com.alura.gestbov.data.inicioDeHoje
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DangerBg
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.spLimitado
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Dias sem foto para o animal entrar em "Faltam fotografar". */
const val DIAS_SEM_FOTO = 30

/** Quantos aparecem em "Faltam fotografar" (o resto: use o bastão, a voz ou a busca). */
private const val MAXIMO_FALTAM = 40

/**
 * Fotografar o rebanho para treinar a estimativa de peso. A foto não precisa ser tirada na
 * balança: vai ligada só ao animal (pelo brinco), com a data. A base junta cada foto com a
 * pesagem mais próxima do animal (GET /animais/fotos/treino, docs/fotos.md). Assim dá para
 * fotografar no pasto, no corredor ou no curral, quando der.
 *
 * Fluxo: passa o bastão, fala "brinco 422" ou digita -> câmera abre -> "Usar foto".
 */
@Composable
fun FotografarRebanhoScreen(
    animais: List<Animal>,
    bastao: BastaoBluetooth?,
    /** "fazenda|animalId" -> última foto do animal neste celular. */
    ultimaFoto: Map<String, Long>,
    arquivos: ArquivosFoto,
    /** Grava a foto conferida. O retorno é null (deu certo) ou o motivo de não ter gravado. */
    onUsarFoto: (Animal, FotoTirada, (String?) -> Unit) -> Unit,
    onDescartarArquivo: (String) -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contexto = LocalContext.current
    val temCamera = remember { contexto.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    val fala = rememberFalaPesagem()
    val som = rememberFeedbackLeitura()
    var busca by rememberSaveable { mutableStateOf("") }
    var aviso by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // texto, é erro?
    var pedindoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var fotografandoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var revisando by rememberSaveable(stateSaver = FotoRebanhoSaver) { mutableStateOf<Pair<Long, FotoTirada>?>(null) }

    fun animal(id: Long?) = animais.firstOrNull { it.id == id }
    fun ultima(a: Animal): Long? = ultimaFoto["${a.fazendaId}|${a.id}"]
    fun soletrar(n: String) = n.toCharArray().joinToString(" ")

    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            fotografandoId = pedindoId
        } else {
            val activity = contexto.activityDaCamera()
            val perguntaDeNovo = activity != null &&
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            aviso = (if (perguntaDeNovo) "Sem a permissão da câmera não dá para tirar foto."
            else "A câmera está bloqueada para o GestBov. Libere em Configurações do Android > Apps > GestBov > Permissões.") to true
            if (!perguntaDeNovo) {
                runCatching {
                    contexto.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
        pedindoId = null
    }

    fun abrirCamera(a: Animal) {
        aviso = null
        if (!temCamera) {
            aviso = "Este celular não tem câmera." to true
            return
        }
        val permitida = ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        if (permitida) fotografandoId = a.id
        else {
            pedindoId = a.id
            permissao.launch(Manifest.permission.CAMERA)
        }
    }

    /** Bastão ou brinco digitado/falado: acha o animal e abre a câmera. */
    fun escolher(codigo: String, peloBastao: Boolean): Animal? {
        val c = codigo.trim()
        if (c.isEmpty() || fotografandoId != null || revisando != null) return null
        val a = if (peloBastao) acharAnimalPorCodigo(animais, c) else animalPeloBrinco(animais, c)
        if (a == null) {
            aviso = (if (peloBastao) "O chip $c não é de nenhum animal cadastrado." else "O brinco $c não está cadastrado.") to true
            return null
        }
        busca = ""
        abrirCamera(a)
        return a
    }

    OuvirBastao(bastao = bastao, jaCadastrado = { acharAnimalPorCodigo(animais, it) != null }) { codigo ->
        if (escolher(codigo, peloBastao = true) == null && fotografandoId == null && revisando == null) {
            fala.falar("Chip não cadastrado.")
        }
    }

    // ------------------------------------------------------------------ comando por voz
    val voz = rememberVozDaTela(
        acoes = AcoesVoz(
            exemplo = "brinco 422",
            brinco = { n ->
                when {
                    revisando != null -> RespostaVoz.Erro("Diga confirmar para usar a foto, ou cancelar.")
                    else -> {
                        val a = escolher(n, peloBastao = false)
                        if (a == null) RespostaVoz.Erro("O brinco ${soletrar(n)} não está cadastrado.")
                        else RespostaVoz.Ok("Brinco ${soletrar(a.brinco)}. Pode fotografar.")
                    }
                }
            },
            confirmar = {
                val r = revisando
                val a = r?.let { animal(it.first) }
                if (r == null || a == null) RespostaVoz.Erro("Não tem foto para confirmar.")
                else {
                    revisando = null
                    onUsarFoto(a, r.second) { erro ->
                        aviso = if (erro == null) "Foto do brinco ${a.brinco} guardada. Ela sobe sozinha." to false else erro to true
                    }
                    RespostaVoz.Ok("Foto guardada. Pode passar o próximo.")
                }
            },
            cancelar = {
                val r = revisando
                if (r != null) {
                    onDescartarArquivo("${r.second.chave}.jpg")
                    revisando = null
                    RespostaVoz.Ok("Foto descartada.")
                } else RespostaVoz.Ok()
            }
        ),
        mostrar = { texto, erro -> aviso = texto to erro }
    )

    val hoje = inicioDeHoje()
    val corte = System.currentTimeMillis() - DIAS_SEM_FOTO * 24L * 60 * 60 * 1000
    val digitos = busca.filter { it.isDigit() }
    val fotografadosHoje = animais.filter { (ultima(it) ?: 0L) >= hoje }.sortedByDescending { ultima(it) }
    // nunca fotografados (neste celular) primeiro; depois a foto mais antiga
    val faltam = animais
        .filter { (ultima(it) ?: 0L) < corte }
        .filter { digitos.isEmpty() || brincoTerminaCom(it.brinco, digitos) }
        .sortedWith(compareBy<Animal> { ultima(it) ?: 0L }.thenBy { it.brinco.padStart(12, '0') })

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        floatingActionButton = { BotaoVoz(voz) },
        topBar = {
            CabecalhoManejo(
                titulo = "Fotografar rebanho",
                subtitulo = "Fotos para a IA",
                aplicados = fotografadosHoje.size,
                onVoltar = onVoltar,
                rotuloContador = "hoje"
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "Passe o bastão, fale ou digite o brinco: a câmera abre. Fotografe de lado, com o animal " +
                            "inteiro na foto, a uns 5 metros. Não precisa ser na balança: a foto vai ligada ao " +
                            "animal e a base junta com a pesagem mais perto da data.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            aviso?.let { (texto, erro) ->
                item {
                    Text(
                        texto,
                        modifier = Modifier.fillMaxWidth()
                            .background(if (erro) DangerBg else SageSurface, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (erro) DangerText else SuccessText
                    )
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = busca,
                        onValueChange = { busca = it.take(12) },
                        modifier = Modifier.visivelComTeclado().weight(1f).heightIn(min = 60.dp),
                        singleLine = true,
                        label = { Text("Brinco") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { escolher(busca, peloBastao = false) }),
                        colors = gestbovFieldColors()
                    )
                    Button(
                        onClick = { escolher(busca, peloBastao = false) },
                        enabled = busca.isNotBlank(),
                        modifier = Modifier.heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text("  Fotografar")
                    }
                }
            }

            if (fotografadosHoje.isNotEmpty()) {
                item { Titulo("Fotografados hoje (${fotografadosHoje.size})") }
                items(fotografadosHoje, key = { "h_${it.id}" }) { a ->
                    LinhaAnimalFoto(a, ultima(a), maisUma = true) { abrirCamera(a) }
                }
            }

            item {
                Titulo(
                    if (faltam.isEmpty()) "Todos com foto nos últimos $DIAS_SEM_FOTO dias"
                    else "Faltam fotografar (${faltam.size})"
                )
            }
            if (faltam.isNotEmpty()) {
                item {
                    Text(
                        "Sem foto neste celular há mais de $DIAS_SEM_FOTO dias. Digite o final do brinco para filtrar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            items(faltam.take(MAXIMO_FALTAM), key = { "f_${it.id}" }) { a ->
                LinhaAnimalFoto(a, ultima(a), maisUma = false) { abrirCamera(a) }
            }
            if (faltam.size > MAXIMO_FALTAM) {
                item {
                    Text(
                        "E mais ${faltam.size - MAXIMO_FALTAM}. Use o bastão ou a busca.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }

    animal(fotografandoId)?.let { a ->
        CameraFotoDialog(
            titulo = "Brinco ${a.brinco}",
            arquivos = arquivos,
            onTirada = { foto ->
                fotografandoId = null
                revisando = a.id to foto
                som.aviso()
            },
            onFechar = { fotografandoId = null }
        )
    }

    revisando?.let { (id, foto) ->
        val a = animal(id)
        val nome = "${foto.chave}.jpg"
        if (a == null) {
            LaunchedEffect(nome) {
                kotlinx.coroutines.delay(3_000) // app reaberto: a lista ainda pode estar carregando
                if (animal(id) == null) {
                    onDescartarArquivo(nome)
                    revisando = null
                    aviso = "Esse animal não está mais no rebanho: a foto foi descartada." to true
                }
            }
            return@let
        }
        RevisaoFotoDialog(
            titulo = "Brinco ${a.brinco}",
            nomeArquivo = nome,
            arquivos = arquivos,
            onUsar = {
                revisando = null
                onUsarFoto(a, foto) { erro ->
                    aviso = if (erro == null) "Foto do brinco ${a.brinco} guardada. Ela sobe sozinha." to false
                    else erro to true
                    if (erro == null) som.cadastrado() else som.erro()
                }
            },
            onTirarDeNovo = {
                onDescartarArquivo(nome)
                revisando = null
                fotografandoId = a.id
            },
            onDescartar = {
                onDescartarArquivo(nome)
                revisando = null
            }
        )
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(texto, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.padding(top = 6.dp))
}

/** Linha grande (de luva): brinco, estágio, quando foi a última foto. */
@Composable
private fun LinhaAnimalFoto(a: Animal, ultima: Long?, maisUma: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .background(Surface, forma)
            .border(1.dp, Border, forma)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Brinco ${a.brinco}",
                fontSize = spLimitado(22f),
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                listOfNotNull(
                    a.lote.trim().ifEmpty { null }?.let { br.com.alura.gestbov.data.rotuloEstagio(it) },
                    when {
                        ultima == null -> "nunca fotografado"
                        maisUma -> "foto às ${HORA_FOTO.format(Date(ultima))}"
                        else -> "última foto em ${DATA_FOTO.format(Date(ultima))}"
                    }
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
        Text(if (maisUma) "+ foto" else "", style = MaterialTheme.typography.titleSmall, color = AccentText)
        Icon(Icons.Outlined.PhotoCamera, contentDescription = "Tirar foto", tint = AccentText, modifier = Modifier.size(30.dp))
    }
}

/** A foto em conferência: id do animal, chave, hora e inclinação (sobrevive ao giro). */
private val FotoRebanhoSaver = listSaver<Pair<Long, FotoTirada>?, Any?>(
    save = { r ->
        if (r == null) emptyList()
        else listOf(r.first, r.second.chave, r.second.tiradaEm, r.second.inclinacao?.inclinacao, r.second.inclinacao?.rotacao)
    },
    restore = { v ->
        if (v.isEmpty()) null
        else {
            val inclinacao = (v[3] as Double?)?.let { InclinacaoFoto(it, v[4] as Double?) }
            (v[0] as Long) to FotoTirada(v[1] as String, v[2] as Long, inclinacao)
        }
    }
)

private val HORA_FOTO = SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR"))
private val DATA_FOTO = SimpleDateFormat("dd/MM", Locale.forLanguageTag("pt-BR"))
