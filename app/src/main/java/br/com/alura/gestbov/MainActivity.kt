package br.com.alura.gestbov

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alura.gestbov.api.UsuarioDto
import br.com.alura.gestbov.ui.AlertDialogPadrao
import br.com.alura.gestbov.ui.AlertasScreen
import br.com.alura.gestbov.ui.AnimaisScreen
import br.com.alura.gestbov.ui.AnotacoesCampoScreen
import br.com.alura.gestbov.ui.AparenciaDialog
import br.com.alura.gestbov.ui.AplicacaoManejoScreen
import br.com.alura.gestbov.ui.BotaoAjuda
import br.com.alura.gestbov.ui.CadastroAnimaisScreen
import br.com.alura.gestbov.ui.CentralCampoScreen
import br.com.alura.gestbov.ui.ConferenciaCurralScreen
import br.com.alura.gestbov.ui.DestinoTour
import br.com.alura.gestbov.ui.EstadoTour
import br.com.alura.gestbov.ui.FaixaConexao
import br.com.alura.gestbov.ui.FichaSanitaria
import br.com.alura.gestbov.ui.FichaScreen
import br.com.alura.gestbov.ui.GestBovViewModel
import br.com.alura.gestbov.ui.HistoricoScreen
import br.com.alura.gestbov.ui.LeituraAbreFicha
import br.com.alura.gestbov.ui.LocalTelaAtiva
import br.com.alura.gestbov.ui.LocalTour
import br.com.alura.gestbov.ui.MoverVariosScreen
import br.com.alura.gestbov.ui.PesagemScreen
import br.com.alura.gestbov.ui.TopicoAjuda
import br.com.alura.gestbov.ui.TourGuiado
import br.com.alura.gestbov.ui.TourPrimeiroUsoPrefs
import br.com.alura.gestbov.ui.assinatura
import br.com.alura.gestbov.ui.compartilharNoWhatsApp
import br.com.alura.gestbov.ui.importantesParaInicio
import br.com.alura.gestbov.ui.montarAlertas
import br.com.alura.gestbov.ui.observarToquesTour
import br.com.alura.gestbov.ui.quePedemAtencao
import br.com.alura.gestbov.ui.semDispensados
import br.com.alura.gestbov.ui.soOsQueAindaExistem
import br.com.alura.gestbov.ui.temCritico
import br.com.alura.gestbov.ui.textoWhatsApp
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.GestBovTheme
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.SurfaceSoft
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.logoFiltro
import br.com.alura.gestbov.ui.visivelComTeclado
import kotlinx.coroutines.delay

private enum class Tela { INICIAL, ANIMAIS, CADASTRO, FICHA, MANEJO, PESAGEM, CONFERENCIA, MOVER, ANOTACOES, HISTORICO, CENTRAL, ALERTAS, FOTOGRAFAR, CLASSIFICAR_FOTOS, VINCULAR, PAINEL, LOTE, PROTOCOLOS }

/** Profundidade da tela: entrar mais fundo desliza da direita, voltar desliza da esquerda. */
private val Tela.nivel: Int
    get() = when (this) {
        Tela.INICIAL -> 0
        Tela.ANIMAIS, Tela.MANEJO, Tela.PESAGEM, Tela.CONFERENCIA, Tela.MOVER, Tela.ANOTACOES, Tela.HISTORICO, Tela.CENTRAL, Tela.ALERTAS, Tela.FOTOGRAFAR, Tela.CLASSIFICAR_FOTOS, Tela.VINCULAR, Tela.PAINEL, Tela.PROTOCOLOS -> 1
        Tela.CADASTRO, Tela.FICHA, Tela.LOTE -> 2
    }

/** O atalho do início que leva a esta tela (null = não tem). */
private fun Tela.atalho(): br.com.alura.gestbov.ui.AtalhoInicio? = when (this) {
    Tela.PESAGEM -> br.com.alura.gestbov.ui.AtalhoInicio.PESAR
    Tela.MANEJO -> br.com.alura.gestbov.ui.AtalhoInicio.MANEJO
    Tela.CADASTRO -> br.com.alura.gestbov.ui.AtalhoInicio.CADASTRAR
    Tela.MOVER -> br.com.alura.gestbov.ui.AtalhoInicio.MOVER
    Tela.CONFERENCIA -> br.com.alura.gestbov.ui.AtalhoInicio.CONFERIR
    Tela.ANOTACOES -> br.com.alura.gestbov.ui.AtalhoInicio.ANOTAR
    Tela.VINCULAR -> br.com.alura.gestbov.ui.AtalhoInicio.VINCULAR
    Tela.FOTOGRAFAR -> br.com.alura.gestbov.ui.AtalhoInicio.FOTOGRAFAR
    else -> null
}

/** Tela real de cada parada do tour guiado. */
private fun DestinoTour.paraTela(): Tela = when (this) {
    DestinoTour.INICIAL -> Tela.INICIAL
    DestinoTour.ANIMAIS -> Tela.ANIMAIS
    DestinoTour.CADASTRO -> Tela.CADASTRO
    DestinoTour.MANEJO -> Tela.MANEJO
    DestinoTour.PESAGEM -> Tela.PESAGEM
    DestinoTour.HISTORICO -> Tela.HISTORICO
    DestinoTour.CENTRAL -> Tela.CENTRAL
}

/** Qual tutorial o botão "?" abre em cada tela. */
private fun Tela.paraAjuda(): TopicoAjuda = when (this) {
    Tela.INICIAL -> TopicoAjuda.INICIAL
    Tela.ANIMAIS -> TopicoAjuda.ANIMAIS
    Tela.CADASTRO -> TopicoAjuda.CADASTRO
    Tela.FICHA -> TopicoAjuda.FICHA
    Tela.MANEJO -> TopicoAjuda.MANEJO
    Tela.PESAGEM -> TopicoAjuda.PESAGEM
    Tela.CONFERENCIA -> TopicoAjuda.CONFERENCIA
    Tela.MOVER -> TopicoAjuda.MOVER
    Tela.ANOTACOES -> TopicoAjuda.ANOTACOES
    Tela.HISTORICO -> TopicoAjuda.HISTORICO
    Tela.CENTRAL -> TopicoAjuda.CENTRAL
    Tela.ALERTAS -> TopicoAjuda.ALERTAS
    Tela.FOTOGRAFAR -> TopicoAjuda.FOTOGRAFAR
    Tela.CLASSIFICAR_FOTOS -> TopicoAjuda.PESAGEM
    Tela.VINCULAR -> TopicoAjuda.VINCULAR
    Tela.PAINEL -> TopicoAjuda.PAINEL
    Tela.LOTE -> TopicoAjuda.LOTE
    Tela.PROTOCOLOS -> TopicoAjuda.PROTOCOLOS
}

class MainActivity : ComponentActivity() {

    private val viewModel: GestBovViewModel by viewModels()

    /** Atalho do ícone do app (pesagem, cadastro, anotação): abre essa tela quando houver sessão. */
    private var atalhoPendente by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_TELA)?.let { atalhoPendente = it }
    }

    override fun onStart() {
        super.onStart()
        br.com.alura.gestbov.ui.EstadoApp.emPrimeiroPlano = true
        // abriu o app: as recusas avisadas estão no histórico
        br.com.alura.gestbov.avisos.AvisosApp.limparRecusas(this)
        // voltou para o app: renova o login de 30 dias (no máximo a cada 6 h)
        viewModel.renovarLoginSeNecessario()
    }

    /**
     * Saiu do app (fechou, trocou de app ou bloqueou a tela) com algo ainda no celular: agenda
     * o envio em segundo plano, que roda quando houver internet (Configurações > Enviar com o
     * app fechado).
     */
    override fun onStop() {
        super.onStop()
        br.com.alura.gestbov.ui.EstadoApp.emPrimeiroPlano = false
        if (br.com.alura.gestbov.ui.theme.Aparencia.envioSegundoPlano && viewModel.pendentes.value > 0) {
            br.com.alura.gestbov.ui.EnvioSegundoPlano.agendar(this)
        }
        if (br.com.alura.gestbov.ui.theme.Aparencia.envioSegundoPlano && viewModel.pendentesFotos.value > 0) {
            br.com.alura.gestbov.ui.EnvioFotosSegundoPlano.agendar(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // aberto por um atalho do ícone (só na abertura; girar a tela não repete)
        if (savedInstanceState == null) atalhoPendente = intent?.getStringExtra(EXTRA_TELA)
        br.com.alura.gestbov.ui.theme.Aparencia.iniciar(this)
        br.com.alura.gestbov.ui.UsoAtalhos.iniciar(this)
        enableEdgeToEdge()
        setContent {
            GestBovTheme {
                val pronto by viewModel.pronto.collectAsStateWithLifecycle()
                val sessao by viewModel.sessao.collectAsStateWithLifecycle()
                val erroLogin by viewModel.erroLogin.collectAsStateWithLifecycle()
                val carregando by viewModel.carregando.collectAsStateWithLifecycle()
                val animais by viewModel.animais.collectAsStateWithLifecycle()
                val fornecedores by viewModel.fornecedores.collectAsStateWithLifecycle()
                val listasCadastro by viewModel.listasCadastro.collectAsStateWithLifecycle()
                val errosAnimais by viewModel.errosAnimais.collectAsStateWithLifecycle()
                val carencias by viewModel.carencias.collectAsStateWithLifecycle()
                // já calculados no ViewModel (fora da thread da tela): a tela só lê
                val resumoRebanho by viewModel.resumoRebanho.collectAsStateWithLifecycle()
                val resumoDia by viewModel.resumoDia.collectAsStateWithLifecycle()
                val ultimaPesagem by viewModel.ultimaPesagem.collectAsStateWithLifecycle()
                val indiceRebanho by viewModel.indiceRebanho.collectAsStateWithLifecycle()
                val nomesLotes by viewModel.nomesLotes.collectAsStateWithLifecycle()
                val nomesPastos by viewModel.nomesPastos.collectAsStateWithLifecycle()
                val historicoPorMes by viewModel.historicoPorMes.collectAsStateWithLifecycle()
                val eventos by viewModel.eventos.collectAsStateWithLifecycle()
                val compras by viewModel.compras.collectAsStateWithLifecycle()
                val comprasAtualizadas by viewModel.comprasAtualizadas.collectAsStateWithLifecycle()

                // Mantém a abertura por pelo menos 1,8s e também espera o ViewModel
                // terminar a inicialização antes de mostrar login ou tela principal.
                var splashMinimoConcluido by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(1800)
                    splashMinimoConcluido = true
                }
                val ctx = LocalContext.current

                var tela by rememberSaveable { mutableStateOf(Tela.INICIAL) }
                // O resumo das operações fica persistido no aparelho, não apenas em rememberSaveable.
                // Assim os cards continuam disponíveis depois de encerrar e abrir o aplicativo.
                // Por fazenda: outra conta no mesmo celular começa sem nada da anterior.
                val fazenda = sessao?.fazendaId
                val prefsOperacoes = remember(ctx, fazenda) {
                    br.com.alura.gestbov.data.PrefsDaFazenda.abrir(ctx, br.com.alura.gestbov.data.PrefsDaFazenda.OPERACOES, fazenda)
                }
                var quantidadePesagemAtiva by rememberSaveable(fazenda) {
                    mutableStateOf(prefsOperacoes.getInt("pesagem_quantidade", 0))
                }
                var detalhePesagemAtiva by rememberSaveable(fazenda) {
                    mutableStateOf(prefsOperacoes.getString("pesagem_detalhe", "").orEmpty())
                }
                var quantidadeManejoAtiva by rememberSaveable(fazenda) {
                    mutableStateOf(prefsOperacoes.getInt("manejo_quantidade", 0))
                }
                var detalheManejoAtiva by rememberSaveable(fazenda) {
                    mutableStateOf(prefsOperacoes.getString("manejo_detalhe", "").orEmpty())
                }
                // só existe no celular e some ao sair da conta
                val naoFinalizados = quantidadePesagemAtiva + quantidadeManejoAtiva
                val operacoesAtivas = buildList {
                    if (quantidadePesagemAtiva > 0) add(
                        OperacaoAtiva(
                            "Pesagem",
                            detalhePesagemAtiva,
                            quantidadePesagemAtiva
                        )
                    )
                    if (quantidadeManejoAtiva > 0) add(
                        OperacaoAtiva(
                            "Manejo sanitário",
                            detalheManejoAtiva,
                            quantidadeManejoAtiva
                        )
                    )
                }
                // RFID lido na lista que não existia: o cadastro abre já com ele
                var rfidNovo by rememberSaveable(fazenda) { mutableStateOf<String?>(null) }
                // brinco lido na tela inicial que a próxima tela (pesagem, mover, anotação) já usa
                var codigoParaTela by rememberSaveable(fazenda) { mutableStateOf<String?>(null) }
                // para onde o voltar do cadastro leva (a tela que pediu o cadastro)
                // estágio que a pesagem deve abrir ("Continuar pesagem" de um alerta)
                var loteParaPesagem by rememberSaveable(fazenda) { mutableStateOf<String?>(null) }
                var origemCadastro by rememberSaveable { mutableStateOf(Tela.ANIMAIS) }

                // "Cadastrar" de um aviso de brinco não cadastrado: volta para a mesma tela depois
                fun cadastrarVindoDe(origem: Tela): ((String) -> Unit)? =
                    if (sessao?.usuario != null && br.com.alura.gestbov.ui.perfilTelas(sessao?.usuario?.cargo).cadastrar) {
                        { codigo ->
                            rfidNovo = codigo; origemCadastro = origem; tela = Tela.CADASTRO
                        }
                    } else null
                // Atalho do ícone: espera o login (o cargo decide se a tela pode abrir)
                LaunchedEffect(atalhoPendente, sessao?.usuario?.id) {
                    val pedido = atalhoPendente ?: return@LaunchedEffect
                    val usuarioAtalho = sessao?.usuario ?: return@LaunchedEffect
                    val perfil = br.com.alura.gestbov.ui.perfilTelas(usuarioAtalho.cargo)
                    when (pedido) {
                        "pesagem" -> if (perfil.pesagem) tela = Tela.PESAGEM
                        "cadastro" -> if (perfil.cadastrar) {
                            rfidNovo = null
                            origemCadastro = Tela.INICIAL
                            tela = Tela.CADASTRO
                        }

                        "anotacao" -> if (perfil.anotacoes) tela = Tela.ANOTACOES
                    }
                    atalhoPendente = null
                }
                // id local (Room) do animal da ficha. Guarda o id, não o objeto: assim a
                // ficha sempre mostra a versão atual da lista (depois de editar, sincronizar...)
                var fichaId by rememberSaveable(fazenda) { mutableStateOf<Long?>(null) }
                // animal com o registro de morte aberto (a cópia: ele some da lista ao registrar)
                var animalMorte by remember(fazenda) { mutableStateOf<br.com.alura.gestbov.data.Animal?>(null) }
                // de onde a ficha foi aberta (o voltar leva para lá) e se deve abrir já na aplicação
                var origemFicha by rememberSaveable { mutableStateOf(Tela.ANIMAIS) }
                // painel: como os lotes estão juntados e qual está aberto
                var agruparLote by rememberSaveable { mutableStateOf(br.com.alura.gestbov.ui.AgruparLote.COMPRA) }
                var loteAberto by rememberSaveable(fazenda) { mutableStateOf<String?>(null) }
                var fichaAbrirAplicacao by rememberSaveable { mutableStateOf(false) }
                // "Corrigir" da faixa: a ficha abre já na edição, no campo do erro
                var fichaCorrigir by rememberSaveable { mutableStateOf(false) }
                var confirmarFecharApp by rememberSaveable { mutableStateOf(false) }
                // seletor de arquivo do "Restaurar backup" (em Aparência e uso)
                val escolherBackup = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.restaurarBackup(uri) { mensagem ->
                            android.widget.Toast.makeText(
                                ctx,
                                mensagem,
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
                var aparenciaAberta by rememberSaveable { mutableStateOf(false) }
                val ultimaSincronizacao by viewModel.ultimaSincronizacao.collectAsStateWithLifecycle()
                val ficha by viewModel.ficha.collectAsStateWithLifecycle()

                // Saiu (ou a sessão expirou): o próximo login começa na tela inicial.
                LaunchedEffect(sessao == null) {
                    if (sessao == null) tela = Tela.INICIAL
                }

                val usuario = sessao?.usuario

                // Primeira vez deste usuário no app: abre o tour guiado
                var tourAberto by rememberSaveable { mutableStateOf(false) }
                // peão: o que ele abre (por qualquer caminho) decide os atalhos grandes do início
                LaunchedEffect(tela) {
                    val cargo = sessao?.usuario?.cargo ?: return@LaunchedEffect
                    if (!tourAberto && br.com.alura.gestbov.ui.modoCampo(cargo)) {
                        tela.atalho()?.let(br.com.alura.gestbov.ui.UsoAtalhos::abriu)
                    }
                }
                // onde está cada elemento destacável (as telas se registram com Modifier.alvoTour)
                val estadoTour = remember { EstadoTour() }
                LaunchedEffect(usuario?.id, pronto, splashMinimoConcluido) {
                    val id = usuario?.id
                    if (id != null && pronto && splashMinimoConcluido &&
                        !TourPrimeiroUsoPrefs.jaViu(ctx, id)
                    ) {
                        tourAberto = true
                    } else if (id == null) {
                        tourAberto = false // saiu: o tour não passa para a próxima conta
                    }
                }

                // Entrou: reconecta sozinho ao último bastão usado (se houver e tiver permissão)
                LaunchedEffect(usuario != null) {
                    if (usuario != null) {
                        viewModel.bastao.conectarSalvo()
                        viewModel.balanca.conectarSalvo()
                    }
                }

                val online by viewModel.online.collectAsStateWithLifecycle()
                val pendentes by viewModel.pendentes.collectAsStateWithLifecycle()
                val pendentesAnimais by viewModel.pendentesAnimais.collectAsStateWithLifecycle()
                val pendentesAplicacoes by viewModel.pendentesAplicacoes.collectAsStateWithLifecycle()
                val pendentesPesagens by viewModel.pendentesPesagens.collectAsStateWithLifecycle()
                val pendentesTransferencias by viewModel.pendentesTransferencias.collectAsStateWithLifecycle()
                val pendentesEdicoes by viewModel.pendentesEdicoes.collectAsStateWithLifecycle()
                val pendentesMortes by viewModel.pendentesMortes.collectAsStateWithLifecycle()
                val pendentesFotos by viewModel.pendentesFotos.collectAsStateWithLifecycle()
                val fotosNoCelular by viewModel.fotosNoCelular.collectAsStateWithLifecycle()
                val ultimaFotoRebanho by viewModel.ultimaFotoRebanho.collectAsStateWithLifecycle()
                val enviando by viewModel.enviando.collectAsStateWithLifecycle()
                val erroEnvio by viewModel.erroEnvio.collectAsStateWithLifecycle()
                // selo do sino: alertas que pedem ação (a tela Alertas monta a mesma lista)
                val estadoBastaoAlerta by viewModel.bastao.estado.collectAsStateWithLifecycle()
                val estadoBalancaAlerta by viewModel.balanca.estado.collectAsStateWithLifecycle()
                val alertasTodos = remember(
                    animais,
                    carencias,
                    errosAnimais,
                    pendentesAnimais,
                    pendentesAplicacoes,
                    pendentesPesagens,
                    pendentesTransferencias,
                    pendentesEdicoes,
                    pendentesMortes,
                    online,
                    erroEnvio,
                    estadoBastaoAlerta,
                    estadoBalancaAlerta,
                    eventos
                ) {
                    montarAlertas(
                        animais, carencias, errosAnimais,
                        pendentesAnimais, pendentesAplicacoes, pendentesPesagens,
                        pendentesTransferencias + pendentesEdicoes + pendentesMortes,
                        online, erroEnvio,
                        bastaoFora = br.com.alura.gestbov.ui.equipamentoFora(
                            viewModel.bastao.disponivel, viewModel.bastao.enderecoSalvo, estadoBastaoAlerta
                        ),
                        balancaFora = br.com.alura.gestbov.ui.equipamentoFora(
                            viewModel.balanca.disponivel, viewModel.balanca.enderecoSalvo, estadoBalancaAlerta
                        ),
                        eventos = eventos
                    )
                }
                // Alertas que o peão dispensou (X ou arrastando): ficam guardados no celular, por fazenda.
                // O selo do sino e a tela de Alertas usam só os que continuam visíveis.
                val prefsAlertas = remember(ctx) {
                    ctx.getSharedPreferences(
                        "gestbov_alertas",
                        android.content.Context.MODE_PRIVATE
                    )
                }
                val chaveDispensados = "dispensados_" + (usuario?.fazenda?.id ?: "sem_fazenda")
                var dispensados by remember(chaveDispensados) {
                    mutableStateOf(
                        prefsAlertas.getStringSet(chaveDispensados, emptySet())?.toSet().orEmpty()
                    )
                }

                fun guardarDispensados(novo: Set<String>) {
                    dispensados = novo
                    prefsAlertas.edit().putStringSet(chaveDispensados, HashSet(novo)).apply()
                }

                val alertas =
                    remember(alertasTodos, dispensados) { alertasTodos.semDispensados(dispensados) }
                val ocultosAlertas = alertasTodos.size - alertas.size
                fun dispensarAlerta(alerta: br.com.alura.gestbov.ui.AlertaCampo) =
                    guardarDispensados(dispensados + alerta.assinatura())

                /** Abre o que uma linha do alerta aponta. [origem] = para onde a ficha volta. */
                fun abrirItemDoAlerta(item: br.com.alura.gestbov.ui.ItemAlerta, origem: Tela) {
                    val animalDoItem = item.animal
                    if (animalDoItem != null) {
                        fichaId = animalDoItem.id
                        origemFicha = origem
                        fichaAbrirAplicacao = false
                        tela = Tela.FICHA
                    } else if (item.lote != null) {
                        loteParaPesagem = item.lote
                        tela = Tela.PESAGEM
                    }
                }

                /** Leva para onde o alerta se resolve; com vários itens, para a lista em Alertas. */
                fun resolverAlerta(alerta: br.com.alura.gestbov.ui.AlertaCampo, origem: Tela) {
                    when (alerta.tipo) {
                        br.com.alura.gestbov.ui.TipoAlerta.CADASTRO_RECUSADO,
                        br.com.alura.gestbov.ui.TipoAlerta.CARENCIA,
                        br.com.alura.gestbov.ui.TipoAlerta.PESAGEM_INCOMPLETA -> {
                            val unico = alerta.itens.singleOrNull()
                            if (unico != null) abrirItemDoAlerta(unico, origem) else tela = Tela.ALERTAS
                        }

                        br.com.alura.gestbov.ui.TipoAlerta.EQUIPAMENTO -> tela = Tela.CENTRAL
                        br.com.alura.gestbov.ui.TipoAlerta.ENVIO_FALHOU,
                        br.com.alura.gestbov.ui.TipoAlerta.AGUARDANDO_ENVIO -> viewModel.sincronizar()

                        br.com.alura.gestbov.ui.TipoAlerta.SEM_INTERNET -> Unit
                    }
                }
                // Quando o problema some, o alerta dispensado é esquecido (se voltar, aparece de novo).
                // Só depois de uma sincronização desta sessão: antes disso as carências e o resto ainda
                // podem não ter carregado, e a lista vazia apagaria tudo o que o peão dispensou.
                val abriuEmAlertas = remember { System.currentTimeMillis() }
                LaunchedEffect(alertasTodos, enviando, ultimaSincronizacao) {
                    val sincronizou = (ultimaSincronizacao ?: 0L) >= abriuEmAlertas
                    if (sincronizou && !enviando) {
                        val restantes = dispensados.soOsQueAindaExistem(alertasTodos)
                        if (restantes.size != dispensados.size) guardarDispensados(restantes)
                    }
                }
                var confirmarSaida by rememberSaveable { mutableStateOf(false) }
                var confirmarExcluirErros by rememberSaveable { mutableStateOf(false) }
                val qtdComErro = errosAnimais.size
                // com o teclado aberto a faixa sai da frente
                val tecladoAberto = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                // O usuário pode fechar o aviso. Ele só volta se algo mudar (conexão, contagem
                // ou o motivo do erro); um erro que não some não fica na tela para sempre.
                var faixaFechada by rememberSaveable { mutableStateOf<String?>(null) }
                val chaveFaixa =
                    "$online|$pendentesAnimais|$pendentesAplicacoes|$pendentesPesagens|$pendentesTransferencias|$pendentesEdicoes|$pendentesMortes|${pendentesFotos > 0}|$erroEnvio"
                val mostrarFaixa = usuario != null && pronto && splashMinimoConcluido &&
                        (!online || pendentes > 0 || pendentesFotos > 0) && !tecladoAberto && faixaFechada != chaveFaixa && !tourAberto

                // barra de baixo: só nas telas "de abas" (não nas de trabalho, que têm o próprio botão)
                val abaAtual = when (tela) {
                    Tela.INICIAL -> br.com.alura.gestbov.ui.AbaNavegacao.INICIO
                    Tela.ANIMAIS -> br.com.alura.gestbov.ui.AbaNavegacao.ANIMAIS
                    Tela.ALERTAS -> br.com.alura.gestbov.ui.AbaNavegacao.ALERTAS
                    Tela.HISTORICO -> br.com.alura.gestbov.ui.AbaNavegacao.HISTORICO
                    else -> null
                }
                val mostrarBarra =
                    usuario != null && pronto && splashMinimoConcluido && abaAtual != null && !tecladoAberto
                val abas = usuario?.let {
                    br.com.alura.gestbov.ui.abasDoPerfil(
                        br.com.alura.gestbov.ui.perfilTelas(it.cargo)
                    )
                }.orEmpty()

                CompositionLocalProvider(LocalTour provides estadoTour) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                // o tour fica sabendo onde o usuário toca (sem atrapalhar o app)
                                .observarToquesTour(estadoTour)
                                // a faixa já ocupa a área dos botões do sistema: a tela não repete esse espaço
                                .then(
                                    if (mostrarFaixa || mostrarBarra) Modifier.consumeWindowInsets(
                                        WindowInsets.navigationBars
                                    )
                                    else Modifier
                                )
                        ) {
                            when {
                                !splashMinimoConcluido || !pronto -> SplashGestBovScreen()

                                usuario == null -> LoginScreen(
                                    erroLogin = erroLogin,
                                    carregando = carregando,
                                    onLoginClick = viewModel::login,
                                    onCampoEditado = viewModel::limparErro,
                                    onForgotPasswordClick = {
                                        android.widget.Toast.makeText(
                                            ctx,
                                            "Recuperação de senha será disponibilizada em breve. Entre em contato com o administrador da fazenda.",
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                                )

                                else -> AnimatedContent(
                                    targetState = tela,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Background),
                                    transitionSpec = {
                                        // indo para dentro (lista -> ficha) entra pela direita;
                                        // voltando, entra pela esquerda: o campeiro sente a direção
                                        val avancando = targetState.nivel >= initialState.nivel
                                        val lado = if (avancando) 1 else -1
                                        // curto: durante a animação as DUAS telas ficam montadas e
                                        // desenhadas; quanto menos dura, menos trabalho dobrado
                                        (fadeIn(tween(150)) + slideInHorizontally(tween(150)) { lado * it / 12 }) togetherWith
                                                fadeOut(tween(90))
                                    },
                                    label = "tela"
                                ) { telaAlvo ->
                                    // só a tela de destino trata leitura do bastão
                                    // durante o tour, o bastão não age (uma leitura tiraria o usuário do roteiro)
                                    CompositionLocalProvider(LocalTelaAtiva provides (telaAlvo == tela && !tourAberto)) {
                                        when (telaAlvo) {
                                            Tela.INICIAL -> {
                                                // voltar aqui fecha o app: com coisa só no celular, avisa antes
                                                BackHandler(enabled = pendentes > 0) {
                                                    confirmarFecharApp = true
                                                }
                                                // avisos (bastão/balança) bloqueados no Android: pergunta uma vez
                                                if (!tourAberto) br.com.alura.gestbov.ui.PedirNotificacoes()
                                                LaunchedEffect(Unit) { viewModel.protocolosSanitarios.atualizar() }
                                                val pendenciasProtocolo by viewModel.protocolosSanitarios.fazenda.collectAsStateWithLifecycle()
                                                val avisoProtocolos = remember(pendenciasProtocolo.pendencias, animais) {
                                                    br.com.alura.gestbov.ui.avisoDosProtocolos(pendenciasProtocolo.pendencias, animais)
                                                }
                                                TelaInicialScreen(
                                                    nomeUsuario = (usuario.name?.trim()
                                                        ?.takeIf { it.isNotEmpty() }
                                                        ?: usuario.email.substringBefore('@'))
                                                        .substringBefore(' '),
                                                    resumo = resumoRebanho,
                                                    onAbrirAnimais = { tela = Tela.ANIMAIS },
                                                    onAbrirManejo = { tela = Tela.MANEJO },
                                                    onAbrirPesagem = { tela = Tela.PESAGEM },
                                                    onAbrirConferencia = {
                                                        tela = Tela.CONFERENCIA
                                                    },
                                                    onAbrirMover = { tela = Tela.MOVER },
                                                    onAbrirAnotacoes = { tela = Tela.ANOTACOES },
                                                    onAbrirHistorico = { tela = Tela.HISTORICO },
                                                    onAbrirPainel = { tela = Tela.PAINEL },
                                                    avisoProtocolos = avisoProtocolos,
                                                    onAbrirProtocolos = { tela = Tela.PROTOCOLOS },
                                                    onAbrirCentral = { tela = Tela.CENTRAL },
                                                    onAbrirAlertas = { tela = Tela.ALERTAS },
                                                    pendentes = pendentes,
                                                    online = online,
                                                    ultimaSincronizacao = ultimaSincronizacao,
                                                    onSincronizar = viewModel::sincronizar,
                                                    sincronizando = enviando,
                                                    bastao = viewModel.bastao,
                                                    balanca = viewModel.balanca,
                                                    alertasPendentes = alertas.quePedemAtencao(),
                                                    alertasUrgentes = alertas.temCritico(),
                                                    avisos = alertas.importantesParaInicio(),
                                                    onResolverAviso = { resolverAlerta(it, Tela.INICIAL) },
                                                    onDispensarAviso = { dispensarAlerta(it) },
                                                    animais = animais,
                                                    onAbrirFicha = {
                                                        fichaId = it.id
                                                        origemFicha = Tela.INICIAL
                                                        fichaAbrirAplicacao = false
                                                        tela = Tela.FICHA
                                                    },
                                                    onAcaoAnimal = { acao, animal, codigo ->
                                                        when (acao) {
                                                            br.com.alura.gestbov.ui.AcaoAnimalLido.FICHA,
                                                            br.com.alura.gestbov.ui.AcaoAnimalLido.MANEJO -> {
                                                                fichaId = animal.id
                                                                origemFicha = Tela.INICIAL
                                                                // manejo de um animal só = a aplicação da ficha
                                                                fichaAbrirAplicacao =
                                                                    acao == br.com.alura.gestbov.ui.AcaoAnimalLido.MANEJO
                                                                tela = Tela.FICHA
                                                            }

                                                            br.com.alura.gestbov.ui.AcaoAnimalLido.PESAR -> {
                                                                codigoParaTela = codigo; tela =
                                                                    Tela.PESAGEM
                                                            }

                                                            br.com.alura.gestbov.ui.AcaoAnimalLido.MOVER -> {
                                                                codigoParaTela = codigo; tela =
                                                                    Tela.MOVER
                                                            }

                                                            br.com.alura.gestbov.ui.AcaoAnimalLido.ANOTACAO -> {
                                                                codigoParaTela = codigo; tela =
                                                                    Tela.ANOTACOES
                                                            }

                                                            br.com.alura.gestbov.ui.AcaoAnimalLido.MORTE ->
                                                                animalMorte = animal
                                                        }
                                                    },
                                                    onCadastrarComRfid = {
                                                        rfidNovo = it; origemCadastro =
                                                        Tela.INICIAL; tela = Tela.CADASTRO
                                                    },
                                                    onCadastrar = {
                                                        rfidNovo = null; origemCadastro =
                                                        Tela.INICIAL; tela = Tela.CADASTRO
                                                    },
                                                    onVincularRfid = {
                                                        codigoParaTela = it; tela = Tela.VINCULAR
                                                    },
                                                    onAbrirVincular = {
                                                        codigoParaTela = null; tela = Tela.VINCULAR
                                                    },
                                                    onAbrirAparencia = { aparenciaAberta = true },
                                                    resumoDia = resumoDia,
                                                    operacoesAtivas = operacoesAtivas,
                                                    perfil = br.com.alura.gestbov.ui.perfilTelas(
                                                        usuario.cargo
                                                    ),
                                                    carencias = carencias,
                                                    ultimaPesagem = ultimaPesagem,
                                                    eventos = eventos,
                                                    errosAnimais = errosAnimais,
                                                    anotacoesDe = viewModel::anotacoesDoAnimal,
                                                    fotografadosHoje = br.com.alura.gestbov.data.inicioDeHoje()
                                                        .let { hoje ->
                                                            animais.count {
                                                                (ultimaFotoRebanho["${it.fazendaId}|${it.id}"]
                                                                    ?: 0L) >= hoje
                                                            }
                                                        },
                                                    onAbrirFotografar = { tela = Tela.FOTOGRAFAR },
                                                    modoDesenvolvedor = usuario.ehDev(),
                                                    onAbrirClassificarFotos = {
                                                        tela = Tela.CLASSIFICAR_FOTOS
                                                    },
                                                    onCompartilharResumo = {
                                                        compartilharNoWhatsApp(
                                                            ctx,
                                                            resumoDia.textoWhatsApp(
                                                                fazenda = usuario.fazenda?.nome,
                                                                usuario = usuario.name?.trim()
                                                                    ?.takeIf { it.isNotEmpty() }
                                                                    ?: usuario.email
                                                            )
                                                        )
                                                    },
                                                )
                                                if (aparenciaAberta) {
                                                    AparenciaDialog(
                                                        onFechar = { aparenciaAberta = false },
                                                        loginValidoAte = sessao?.let {
                                                            br.com.alura.gestbov.data.validadeDoLogin(
                                                                it
                                                            )
                                                        },
                                                        podeVerComoCampo = br.com.alura.gestbov.ui.perfilDoCargo(
                                                            usuario.cargo
                                                        ) == br.com.alura.gestbov.ui.PerfilTelas.COMPLETO,
                                                        perfil = br.com.alura.gestbov.ui.perfilTelas(usuario.cargo),
                                                        bastao = viewModel.bastao,
                                                        balanca = viewModel.balanca,
                                                        onAbrirEquipamentos = {
                                                            aparenciaAberta = false; tela =
                                                            Tela.CENTRAL
                                                        },
                                                        onRestaurarBackup = {
                                                            aparenciaAberta = false
                                                            escolherBackup.launch(
                                                                arrayOf(
                                                                    "application/json",
                                                                    "application/octet-stream",
                                                                    "text/plain"
                                                                )
                                                            )
                                                        },
                                                        onSair = {
                                                            aparenciaAberta = false
                                                            // Mantém a proteção contra perder registros que ainda estão só no aparelho.
                                                            if (pendentes > 0 || naoFinalizados > 0 || !viewModel.logout()) confirmarSaida =
                                                                true
                                                        }
                                                    )
                                                }
                                                if (confirmarFecharApp) {
                                                    AlertDialogPadrao(
                                                        onDismissRequest = {
                                                            confirmarFecharApp = false
                                                        },
                                                        title = { Text("Fechar com dados não enviados?") },
                                                        text = {
                                                            Text(
                                                                (if (pendentes == 1) "1 registro ainda está só neste celular. "
                                                                else "$pendentes registros ainda estão só neste celular. ") +
                                                                        "Eles ficam guardados (e no backup em Downloads/GestBov), " +
                                                                        "mas só sobem para a base com o app aberto e internet." +
                                                                        (if (online) "" else "\n\nAgora você está sem internet.")
                                                            )
                                                        },
                                                        confirmButton = {
                                                            if (online) {
                                                                TextButton(onClick = {
                                                                    confirmarFecharApp = false
                                                                    viewModel.sincronizar()
                                                                }) {
                                                                    Text(
                                                                        "Enviar agora",
                                                                        color = AccentText
                                                                    )
                                                                }
                                                            } else {
                                                                TextButton(onClick = {
                                                                    confirmarFecharApp = false
                                                                }) {
                                                                    Text(
                                                                        "Continuar no app",
                                                                        color = AccentText
                                                                    )
                                                                }
                                                            }
                                                        },
                                                        dismissButton = {
                                                            TextButton(onClick = {
                                                                confirmarFecharApp = false
                                                                this@MainActivity.finish()
                                                            }) {
                                                                Text(
                                                                    "Fechar mesmo assim",
                                                                    color = TextSecondary
                                                                )
                                                            }
                                                        }
                                                    )
                                                }
                                                if (confirmarSaida) {
                                                    AlertDialogPadrao(
                                                        onDismissRequest = {
                                                            confirmarSaida = false
                                                        },
                                                        title = { Text("Dados ainda não enviados") },
                                                        text = {
                                                            Text(
                                                                br.com.alura.gestbov.ui.textoSairDaConta(
                                                                    pendentes,
                                                                    fotosNoCelular,
                                                                    naoFinalizados
                                                                )
                                                            )
                                                        },
                                                        confirmButton = {
                                                            TextButton(onClick = {
                                                                confirmarSaida = false
                                                                viewModel.logout(confirmado = true)
                                                                // a pesagem e o manejo abertos foram apagados junto
                                                                quantidadePesagemAtiva = 0
                                                                quantidadeManejoAtiva = 0
                                                                prefsOperacoes.edit().clear().apply()
                                                            }) {
                                                                Text(
                                                                    "Sair e apagar",
                                                                    color = MaterialTheme.colorScheme.error
                                                                )
                                                            }
                                                        },
                                                        dismissButton = {
                                                            TextButton(onClick = {
                                                                confirmarSaida = false
                                                            }) {
                                                                Text("Continuar no app")
                                                            }
                                                        }
                                                    )
                                                }
                                            }

                                            Tela.MANEJO -> {
                                                val lote by viewModel.lote.collectAsStateWithLifecycle()
                                                val itensDesatualizados by viewModel.itensDesatualizados.collectAsStateWithLifecycle()
                                                // Não sai no meio do envio (a aplicação segue no ViewModel, mas
                                                // o resultado precisa ser visto)
                                                BackHandler {
                                                    if (!lote.aplicando) tela = Tela.INICIAL
                                                }
                                                // Ao abrir: puxa o rebanho (pula se sincronizou há menos de 2 min)
                                                LaunchedEffect(Unit) { viewModel.sincronizarSeDesatualizado() }
                                                LaunchedEffect(Unit) { viewModel.carregarProtocolosManejo() }
                                                val protocolosManejo by viewModel.protocolosManejo.collectAsStateWithLifecycle()
                                                AplicacaoManejoScreen(
                                                    protocolos = protocolosManejo,
                                                    onCadastrarComRfid = cadastrarVindoDe(Tela.MANEJO),
                                                    animais = animais,
                                                    bastao = viewModel.bastao,
                                                    // produtos já cadastrados no estoque (mesma fonte da ficha)
                                                    onCarregarItens = viewModel::carregarItensSanitarios,
                                                    lote = lote,
                                                    online = online,
                                                    itensDesatualizados = itensDesatualizados,
                                                    carencias = carencias,
                                                    onSessaoAtualizada = { quantidade, detalhe ->
                                                        quantidadeManejoAtiva = quantidade
                                                        detalheManejoAtiva = detalhe
                                                        prefsOperacoes.edit()
                                                            .putInt("manejo_quantidade", quantidade)
                                                            .putString("manejo_detalhe", detalhe)
                                                            .apply()
                                                    },
                                                    onFinalizar = viewModel::aplicarEmLote,
                                                    onTentarNovamente = viewModel::tentarNovamenteLote,
                                                    onFecharLote = viewModel::fecharLote,
                                                    onConcluir = {
                                                        viewModel.fecharLote()
                                                        tela = Tela.INICIAL
                                                    },
                                                    onVoltar = { tela = Tela.INICIAL }
                                                )
                                            }

                                            Tela.PESAGEM -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                // Ao abrir: puxa o rebanho (pula se sincronizou há menos de 2 min)
                                                LaunchedEffect(Unit) { viewModel.sincronizarSeDesatualizado() }
                                                val fotosRascunho by viewModel.fotosRascunho.collectAsStateWithLifecycle()
                                                val fotosRecusadas by viewModel.fotosRecusadas.collectAsStateWithLifecycle()
                                                PesagemScreen(
                                                    fotos = br.com.alura.gestbov.ui.FotosDaPesagem(
                                                        rascunhos = fotosRascunho,
                                                        recusadas = fotosRecusadas,
                                                        arquivos = viewModel.arquivosFoto,
                                                        onTirada = viewModel::guardarFoto,
                                                        onDescartar = viewModel::descartarFoto,
                                                        onDescartarArquivo = viewModel::descartarArquivoFoto,
                                                        onManterSo = viewModel::manterFotosSo
                                                    ),
                                                    animais = animais,
                                                    bastao = viewModel.bastao,
                                                    balanca = viewModel.balanca,
                                                    codigoInicial = codigoParaTela,
                                                    onCodigoInicialUsado = {
                                                        codigoParaTela = null
                                                    },
                                                    loteInicial = loteParaPesagem,
                                                    onLoteInicialUsado = { loteParaPesagem = null },
                                                    onCadastrarComRfid = cadastrarVindoDe(Tela.PESAGEM),
                                                    onRegistrar = viewModel::registrarPesagem,
                                                    onVoltar = { tela = Tela.INICIAL },
                                                    eventos = eventos,
                                                    online = online,
                                                    onSessaoAtualizada = { quantidade, detalhe ->
                                                        quantidadePesagemAtiva = quantidade
                                                        detalhePesagemAtiva = detalhe
                                                        prefsOperacoes.edit()
                                                            .putInt(
                                                                "pesagem_quantidade",
                                                                quantidade
                                                            )
                                                            .putString("pesagem_detalhe", detalhe)
                                                            .apply()
                                                    },
                                                    modoDesenvolvedor = usuario?.cargo?.trim()
                                                        ?.equals(
                                                            "dev",
                                                            ignoreCase = true
                                                        ) == true ||
                                                            usuario?.cargo?.trim()?.equals(
                                                                "desenvolvedor",
                                                                ignoreCase = true
                                                            ) == true
                                                )
                                            }

                                            Tela.CONFERENCIA -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                // lotes já cadastrados na base (+ os que estão nos animais)
                                                LaunchedEffect(Unit) { viewModel.sincronizarSeDesatualizado() }
                                                ConferenciaCurralScreen(
                                                    animais = animais,
                                                    nomesLotes = nomesLotes,
                                                    bastao = viewModel.bastao,
                                                    // mesma transferência do "Mover animais": funciona sem internet (fila)
                                                    onMoverParaLote = { animal, lote, aoTerminar ->
                                                        viewModel.moverVarios(
                                                            listOf(animal),
                                                            br.com.alura.gestbov.data.DestinoMover(
                                                                lote = lote,
                                                                pasto = null
                                                            ),
                                                            { _, _ -> }
                                                        ) { r -> aoTerminar(r.falhas.firstOrNull()?.motivo) }
                                                    },
                                                    fazenda = usuario.fazenda?.nome,
                                                    usuario = usuario.name?.trim()
                                                        ?.takeIf { it.isNotEmpty() }
                                                        ?: usuario.email,
                                                    onVoltar = { tela = Tela.INICIAL }
                                                )
                                            }

                                            Tela.MOVER -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                // lotes e pastos atualizados antes de escolher o destino
                                                LaunchedEffect(Unit) { viewModel.sincronizarSeDesatualizado() }
                                                MoverVariosScreen(
                                                    animais = animais,
                                                    nomesLotes = nomesLotes,
                                                    nomesPastos = nomesPastos,
                                                    vinculos = viewModel.listasCadastro.collectAsStateWithLifecycle().value.vinculos,
                                                    bastao = viewModel.bastao,
                                                    online = online,
                                                    onMover = { lista, destino, aoAndar, aoTerminar ->
                                                        viewModel.moverVarios(
                                                            lista,
                                                            destino,
                                                            aoAndar,
                                                            aoTerminar
                                                        )
                                                    },
                                                    onDesfazer = { anteriores, aoAndar, aoTerminar ->
                                                        viewModel.desfazerTransferencia(
                                                            anteriores,
                                                            aoAndar,
                                                            aoTerminar
                                                        )
                                                    },
                                                    onVoltar = { tela = Tela.INICIAL },
                                                    codigoInicial = codigoParaTela,
                                                    onCodigoInicialUsado = { codigoParaTela = null }
                                                )
                                            }

                                            Tela.ANOTACOES -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                val anotacoesCampo by viewModel.anotacoesCampo.collectAsStateWithLifecycle()
                                                val pendentesAnotacoes by viewModel.pendentesAnotacoes.collectAsStateWithLifecycle()
                                                AnotacoesCampoScreen(
                                                    animais = animais,
                                                    anotacoes = anotacoesCampo,
                                                    pendentes = pendentesAnotacoes,
                                                    online = online,
                                                    bastao = viewModel.bastao,
                                                    onRegistrar = { escopo, animal, tipo, urgente, texto, aoTerminar ->
                                                        viewModel.registrarAnotacao(
                                                            escopo,
                                                            animal,
                                                            tipo,
                                                            urgente,
                                                            texto,
                                                            aoTerminar
                                                        )
                                                    },
                                                    codigoInicial = codigoParaTela,
                                                    onCodigoInicialUsado = {
                                                        codigoParaTela = null
                                                    },
                                                    onCadastrarComRfid = cadastrarVindoDe(Tela.ANOTACOES),
                                                    onExcluirPendente = viewModel::excluirAnotacaoPendente,
                                                    onTentarDeNovo = viewModel::tentarAnotacaoDeNovo,
                                                    onEnviar = { aoTerminar ->
                                                        viewModel.enviarAnotacoes(
                                                            aoTerminar
                                                        )
                                                    },
                                                    onVoltar = { tela = Tela.INICIAL },
                                                    eventos = eventos,
                                                    // atalho opcional: abre a ficha já na folha de aplicação
                                                    onAplicarTratamento = { animalId ->
                                                        fichaId = animalId
                                                        origemFicha = Tela.ANOTACOES
                                                        fichaAbrirAplicacao = true
                                                        tela = Tela.FICHA
                                                    }
                                                )
                                            }

                                            Tela.FOTOGRAFAR -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                br.com.alura.gestbov.ui.FotografarRebanhoScreen(
                                                    animais = animais,
                                                    bastao = viewModel.bastao,
                                                    ultimaFoto = ultimaFotoRebanho,
                                                    arquivos = viewModel.arquivosFoto,
                                                    onUsarFoto = viewModel::guardarFotoRebanho,
                                                    onDescartarArquivo = viewModel::descartarArquivoFoto,
                                                    onVoltar = { tela = Tela.INICIAL }
                                                )
                                            }

                                            Tela.VINCULAR -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                br.com.alura.gestbov.ui.VincularRfidScreen(
                                                    animais = animais,
                                                    bastao = viewModel.bastao,
                                                    // animal sem chip: rota associar-rfid (peão pode); troca/offline: edição da ficha
                                                    onVincular = { animal, rfid, aoTerminar ->
                                                        viewModel.vincularRfid(
                                                            animal,
                                                            rfid,
                                                            aoTerminar
                                                        )
                                                    },
                                                    onVoltar = { tela = Tela.INICIAL },
                                                    rfidInicial = codigoParaTela,
                                                    onRfidInicialUsado = { codigoParaTela = null }
                                                )
                                            }

                                            Tela.CLASSIFICAR_FOTOS -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                // só dev: quem não é volta para o início (cargo mudou, outra conta)
                                                if (!usuario.ehDev()) {
                                                    LaunchedEffect(Unit) { tela = Tela.INICIAL }
                                                } else {
                                                    br.com.alura.gestbov.ui.ClassificarFotosScreen(
                                                        onCarregar = viewModel::carregarFotosSemPosicao,
                                                        onMarcar = viewModel::marcarPosicaoFoto,
                                                        onVoltar = { tela = Tela.INICIAL }
                                                    )
                                                }
                                            }

                                            Tela.CENTRAL -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                CentralCampoScreen(
                                                    bastao = viewModel.bastao,
                                                    balanca = viewModel.balanca,
                                                    onVoltar = { tela = Tela.INICIAL },
                                                    modoDesenvolvedor = usuario?.cargo?.trim()?.lowercase() in
                                                            setOf("dev", "desenvolvedor")
                                                )
                                            }

                                            Tela.ALERTAS -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                AlertasScreen(
                                                    alertas = alertas,
                                                    ocultos = ocultosAlertas,
                                                    online = online,
                                                    perfil = br.com.alura.gestbov.ui.perfilTelas(usuario.cargo),
                                                    onResolver = { resolverAlerta(it, Tela.ALERTAS) },
                                                    onDispensar = { dispensarAlerta(it) },
                                                    onMostrarOcultos = { guardarDispensados(emptySet()) },
                                                    onAbrirItem = { abrirItemDoAlerta(it, Tela.ALERTAS) },
                                                    onVoltar = { tela = Tela.INICIAL }
                                                )
                                            }

                                            Tela.PROTOCOLOS -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                LaunchedEffect(Unit) { viewModel.protocolosSanitarios.atualizar() }
                                                val pendencias by viewModel.protocolosSanitarios.fazenda.collectAsStateWithLifecycle()
                                                val abrirFicha: (br.com.alura.gestbov.data.Animal) -> Unit = {
                                                    fichaId = it.id
                                                    origemFicha = Tela.PROTOCOLOS
                                                    fichaAbrirAplicacao = false
                                                    tela = Tela.FICHA
                                                }
                                                LeituraAbreFicha(
                                                    bastao = viewModel.bastao,
                                                    animais = animais,
                                                    onAbrirFicha = abrirFicha,
                                                    onCadastrarComRfid = {
                                                        rfidNovo = it; origemCadastro = Tela.PROTOCOLOS; tela = Tela.CADASTRO
                                                    }
                                                )
                                                br.com.alura.gestbov.ui.PendenciasScreen(
                                                    estado = pendencias,
                                                    animais = animais,
                                                    onAtualizar = { viewModel.protocolosSanitarios.atualizar(forcar = true) },
                                                    onAbrirFicha = abrirFicha,
                                                    onVoltar = { tela = Tela.INICIAL }
                                                )
                                            }

                                            Tela.PAINEL, Tela.LOTE -> {
                                                val noLote = telaAlvo == Tela.LOTE
                                                BackHandler { tela = if (noLote) Tela.PAINEL else Tela.INICIAL }
                                                LaunchedEffect(Unit) {
                                                    viewModel.painel.abrir()
                                                    viewModel.atualizarCompras()
                                                }
                                                LeituraAbreFicha(
                                                    bastao = viewModel.bastao,
                                                    animais = animais,
                                                    onAbrirFicha = {
                                                        fichaId = it.id
                                                        origemFicha = telaAlvo
                                                        fichaAbrirAplicacao = false
                                                        tela = Tela.FICHA
                                                    },
                                                    onCadastrarComRfid = {
                                                        rfidNovo = it; origemCadastro =
                                                        Tela.ANIMAIS; tela = Tela.CADASTRO
                                                    }
                                                )
                                                val estadoPainel by viewModel.painel.estado.collectAsStateWithLifecycle()
                                                val lotesDoPainel = remember(
                                                    estadoPainel.animais, estadoPainel.precoArroba,
                                                    estadoPainel.kgArroba, compras, agruparLote
                                                ) {
                                                    br.com.alura.gestbov.ui.agruparLotes(
                                                        estadoPainel.animais.orEmpty(), agruparLote, compras,
                                                        estadoPainel.precoArroba, estadoPainel.kgArroba
                                                    )
                                                }
                                                if (noLote) {
                                                    val porRemoto = remember(animais) { animais.associateBy { it.remotoId } }
                                                    br.com.alura.gestbov.ui.LoteDesempenhoScreen(
                                                        grupo = lotesDoPainel.firstOrNull { it.chave == loteAberto },
                                                        estado = estadoPainel,
                                                        eventos = eventos,
                                                        temFicha = { it.id != null && it.id in porRemoto },
                                                        onAbrirAnimal = { a ->
                                                            porRemoto[a.id]?.let {
                                                                fichaId = it.id
                                                                origemFicha = Tela.LOTE
                                                                fichaAbrirAplicacao = false
                                                                tela = Tela.FICHA
                                                            }
                                                        },
                                                        onPreco = viewModel.painel::definirPreco,
                                                        onAtualizar = viewModel.painel::atualizar,
                                                        onVoltar = { tela = Tela.PAINEL }
                                                    )
                                                } else br.com.alura.gestbov.ui.PainelScreen(
                                                    estado = estadoPainel,
                                                    lotes = lotesDoPainel,
                                                    agrupar = agruparLote,
                                                    onAgrupar = { agruparLote = it },
                                                    onPeriodo = viewModel.painel::mudarPeriodo,
                                                    onPreco = viewModel.painel::definirPreco,
                                                    onAtualizar = viewModel.painel::atualizar,
                                                    onAbrirLote = { loteAberto = it.chave; tela = Tela.LOTE },
                                                    onVoltar = { tela = Tela.INICIAL }
                                                )
                                            }

                                            Tela.HISTORICO -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                // bastão aqui também abre a ficha (antes a leitura era descartada)
                                                LeituraAbreFicha(
                                                    bastao = viewModel.bastao,
                                                    animais = animais,
                                                    onAbrirFicha = {
                                                        fichaId = it.id
                                                        origemFicha = Tela.HISTORICO
                                                        fichaAbrirAplicacao = false
                                                        tela = Tela.FICHA
                                                    },
                                                    onCadastrarComRfid = {
                                                        rfidNovo = it; origemCadastro =
                                                        Tela.ANIMAIS; tela = Tela.CADASTRO
                                                    }
                                                )
                                                val carregandoHistorico by viewModel.carregandoHistorico.collectAsStateWithLifecycle()
                                                HistoricoScreen(
                                                    eventos = eventos,
                                                    onVoltar = { tela = Tela.INICIAL },
                                                    carregando = carregandoHistorico || enviando,
                                                    porMesCache = historicoPorMes
                                                )
                                            }

                                            Tela.ANIMAIS -> {
                                                BackHandler { tela = Tela.INICIAL }
                                                // Ao abrir a lista: puxa o rebanho (pula se sincronizou há menos de 2 min)
                                                LaunchedEffect(Unit) { viewModel.sincronizarSeDesatualizado() }
                                                // ultimaPesagem (filtro "sem pesagem recente") já vem pronta do ViewModel
                                                AnimaisScreen(
                                                    podeCadastrar = br.com.alura.gestbov.ui.perfilTelas(
                                                        usuario.cargo
                                                    ).cadastrar,
                                                    animais = animais,
                                                    onVoltar = { tela = Tela.INICIAL },
                                                    onCadastrar = {
                                                        rfidNovo = null; origemCadastro =
                                                        Tela.ANIMAIS; tela = Tela.CADASTRO
                                                    },
                                                    onAbrirFicha = {
                                                        fichaId = it.id
                                                        origemFicha = Tela.ANIMAIS
                                                        fichaAbrirAplicacao = false
                                                        tela = Tela.FICHA
                                                    },
                                                    onAplicar = {
                                                        fichaId = it.id
                                                        origemFicha = Tela.ANIMAIS
                                                        fichaAbrirAplicacao = true
                                                        tela = Tela.FICHA
                                                    },
                                                    carregando = enviando,
                                                    nomeFazenda = usuario.fazenda?.nome,
                                                    bastao = viewModel.bastao,
                                                    onCadastrarComRfid = {
                                                        rfidNovo = it; origemCadastro =
                                                        Tela.ANIMAIS; tela = Tela.CADASTRO
                                                    },
                                                    onVincularRfid = {
                                                        codigoParaTela = it; tela = Tela.VINCULAR
                                                    },
                                                    carencias = carencias,
                                                    ultimaPesagem = ultimaPesagem,
                                                    errosEnvio = errosAnimais,
                                                )
                                            }

                                            Tela.FICHA -> {
                                                BackHandler { tela = origemFicha }
                                                val animal =
                                                    animais.firstOrNull { it.id == fichaId }
                                                if (animal == null) {
                                                    // excluído ou removido na sincronia: volta para a lista
                                                    // (lista vazia = ainda carregando do Room; espera)
                                                    LaunchedEffect(animais) {
                                                        if (animais.isNotEmpty()) tela =
                                                            Tela.ANIMAIS
                                                    }
                                                    Box(
                                                        Modifier
                                                            .fillMaxSize()
                                                            .background(Background)
                                                    )
                                                } else {
                                                    val anotacoesDoAnimal by remember(animal.id) {
                                                        viewModel.anotacoesDoAnimal(animal.id)
                                                    }.collectAsStateWithLifecycle(initialValue = emptyList())
                                                    FichaScreen(
                                                        animal = animal,
                                                        ficha = ficha.takeIf { it.animalId == animal.id }
                                                            ?: FichaSanitaria(
                                                                animalId = animal.id,
                                                                carregando = true
                                                            ),
                                                        animais = animais,
                                                        lotesExistentes = nomesLotes,
                                                        pastosExistentes = nomesPastos,
                                                        onVoltar = { tela = origemFicha },
                                                        abrirAplicacaoAoEntrar = fichaAbrirAplicacao,
                                                        onAplicacaoAberta = {
                                                            fichaAbrirAplicacao = false
                                                        },
                                                        onRecarregar = {
                                                            viewModel.carregarFicha(
                                                                animal
                                                            )
                                                        },
                                                        onForcarRecarga = {
                                                            viewModel.carregarFicha(
                                                                animal,
                                                                forcar = true
                                                            )
                                                        },
                                                        onSalvarEdicao = viewModel::salvarEdicao,
                                                        onExcluir = viewModel::excluirAnimal,
                                                        onRegistrarMorte = if (br.com.alura.gestbov.ui.perfilTelas(
                                                                usuario.cargo
                                                            ).registrarMorte
                                                        ) {
                                                            { animalMorte = animal }
                                                        } else null,
                                                        podeExcluir = usuario.podeExcluirAnimais(),
                                                        podeEditar = br.com.alura.gestbov.ui.perfilTelas(
                                                            usuario.cargo
                                                        ).editarFicha,
                                                        fornecedores = fornecedores,
                                                        onCadastrarFornecedor = viewModel::cadastrarFornecedor,
                                                        erroEnvio = errosAnimais[animal.id],
                                                        onCarregarItens = viewModel::carregarItensSanitarios,
                                                        onAplicar = { itemId, dose, data, obs, resultado ->
                                                            viewModel.aplicarMedicamento(
                                                                animal,
                                                                itemId,
                                                                dose,
                                                                data,
                                                                obs,
                                                                resultado
                                                            )
                                                        },
                                                        onAbrirOutro = { fichaId = it.id },
                                                        onCadastrarComRfid = {
                                                            rfidNovo = it; origemCadastro =
                                                            Tela.FICHA; tela = Tela.CADASTRO
                                                        },
                                                        bastao = viewModel.bastao,
                                                        corrigirAoEntrar = fichaCorrigir,
                                                        onCorrecaoAberta = {
                                                            fichaCorrigir = false
                                                        },
                                                        protocolosExistentes = listasCadastro.protocolos,
                                                        onEnviarSemProtocolo = {
                                                            viewModel.enviarSemProtocolo(
                                                                animal.id
                                                            )
                                                        },
                                                        eventosAnimal = eventos.filter {
                                                            it.brinco.equals(
                                                                animal.brinco,
                                                                ignoreCase = true
                                                            )
                                                        }
                                                            .sortedByDescending { it.dataHora },
                                                        anotacoes = anotacoesDoAnimal,
                                                        protocolos = br.com.alura.gestbov.ui.protocolosNaFicha(
                                                            viewModel,
                                                            animal,
                                                            usuario.cargo
                                                        )
                                                    )
                                                }
                                            }

                                            Tela.CADASTRO -> {
                                                BackHandler { tela = origemCadastro }
                                                // lotes, pastos e protocolos da base (e o que ficou guardado no aparelho)
                                                LaunchedEffect(Unit) { viewModel.atualizarListasCadastro() }
                                                CadastroAnimaisScreen(
                                                    faixasEstagio = listasCadastro.faixas,
                                                    brincosExistentes = indiceRebanho.brincos,
                                                    lotesExistentes = nomesLotes,
                                                    pastosExistentes = nomesPastos,
                                                    protocolosExistentes = listasCadastro.protocolos,
                                                    avisoProtocolos = listasCadastro.erroProtocolos,
                                                    onCarregarItensSanitarios = viewModel::carregarItensSanitarios,
                                                    onCadastrarProtocolo = viewModel::cadastrarProtocolo,
                                                    planosSanitarios = viewModel.planosSanitarios.estado
                                                        .collectAsStateWithLifecycle().value.planos,
                                                    onVoltar = { tela = origemCadastro },
                                                    podeDesfazerEnviado = usuario.podeExcluirAnimais(),
                                                    compras = compras,
                                                    comprasAtualizadas = comprasAtualizadas,
                                                    comprasNoCelular = remember(animais) {
                                                        animais.filter { it.remotoId == null && it.compraId != null }
                                                            .groupingBy { it.compraId!! }
                                                            .eachCount()
                                                    },
                                                    pesosChegadaPorCompra = remember(animais) {
                                                        animais.mapNotNull { a ->
                                                            val c =
                                                                a.compraId ?: return@mapNotNull null
                                                            val p = a.pesoEntrada
                                                                ?: return@mapNotNull null
                                                            c to p
                                                        }.groupBy({ it.first }, { it.second })
                                                    },
                                                    compraDoBrinco = remember(animais) {
                                                        animais.mapNotNull { a ->
                                                            a.compraId?.let {
                                                                a.brinco.trim().lowercase() to it
                                                            }
                                                        }.toMap()
                                                    },
                                                    comprasNoAparelho = remember(animais) {
                                                        animais.mapNotNull { it.compraId }
                                                            .groupingBy { it }.eachCount()
                                                    },
                                                    onAtualizarCompras = viewModel::atualizarCompras,
                                                    onAbrirFichaDoBrinco = { brinco ->
                                                        animais.firstOrNull {
                                                            it.brinco.trim().equals(
                                                                brinco.trim(),
                                                                ignoreCase = true
                                                            )
                                                        }?.let {
                                                            fichaId = it.id
                                                            origemFicha = Tela.ANIMAIS
                                                            fichaAbrirAplicacao = false
                                                            tela = Tela.FICHA
                                                        }
                                                    },
                                                    onSalvar = viewModel::cadastrarAnimais,
                                                    onDesfazerCadastro = viewModel::desfazerCadastroPorBrinco,
                                                    femeasExistentes = indiceRebanho.femeas,
                                                    machosExistentes = indiceRebanho.machos,
                                                    rfidsExistentes = indiceRebanho.rfids,
                                                    bastao = viewModel.bastao,
                                                    balanca = viewModel.balanca,
                                                    rfidInicial = rfidNovo,
                                                    fornecedores = fornecedores,
                                                    onCadastrarFornecedor = viewModel::cadastrarFornecedor,
                                                    modoDesenvolvedor = usuario?.cargo?.trim()
                                                        ?.equals(
                                                            "dev",
                                                            ignoreCase = true
                                                        ) == true ||
                                                            usuario?.cargo?.trim()?.equals(
                                                                "desenvolvedor",
                                                                ignoreCase = true
                                                            ) == true
                                                )
                                            }
                                        }
                                    }
                                } // when, CompositionLocalProvider, AnimatedContent
                            }
                            // Botão "?" em todas as telas (só depois do login, fora do teclado)
                            // (dá para tirar arrastando até a lixeira; Configurações traz de volta. No tour ele
                            // sempre aparece, porque um passo do tour aponta para ele)
                            if (usuario != null && pronto && splashMinimoConcluido &&
                                (br.com.alura.gestbov.ui.theme.Aparencia.botaoAjuda || tourAberto)
                            ) {
                                BotaoAjuda(
                                    topico = tela.paraAjuda(),
                                    visivel = !tecladoAberto,
                                    onRever = { tourAberto = true },
                                    podeRemover = !tourAberto
                                )
                            }
                            // Tour guiado de primeiro uso (uma vez por usuário; dá para rever pelo "?").
                            // Fica por último no Box: desenha por cima de tudo e segura os toques.
                            if (usuario != null && pronto && splashMinimoConcluido && tourAberto) {
                                TourGuiado(
                                    onIrPara = { destino ->
                                        val alvo = destino.paraTela()
                                        if (alvo == Tela.CADASTRO) {
                                            rfidNovo = null; origemCadastro = Tela.ANIMAIS
                                        }
                                        tela = alvo
                                    },
                                    onConcluir = {
                                        tourAberto = false
                                        TourPrimeiroUsoPrefs.marcarVisto(ctx, usuario.id)
                                    },
                                    perfil = br.com.alura.gestbov.ui.perfilTelas(usuario.cargo)
                                )
                            }
                        } // Box
                        if (mostrarFaixa) {
                            FaixaConexao(
                                modifier = if (mostrarBarra) Modifier.consumeWindowInsets(
                                    WindowInsets.navigationBars
                                ) else Modifier,
                                online = online,
                                pendentesAnimais = pendentesAnimais,
                                pendentesAplicacoes = pendentesAplicacoes,
                                pendentesPesagens = pendentesPesagens,
                                pendentesTransferencias = pendentesTransferencias,
                                pendentesEdicoes = pendentesEdicoes,
                                pendentesMortes = pendentesMortes,
                                pendentesFotos = pendentesFotos,
                                fotosSoNoWifi = !br.com.alura.gestbov.ui.theme.Aparencia.fotosDadosMoveis,
                                onEnviarAgora = viewModel::sincronizar,
                                erro = erroEnvio,
                                enviando = enviando,
                                onFechar = { faixaFechada = chaveFaixa },
                                animaisComErro = qtdComErro,
                                onExcluirComErro = { confirmarExcluirErros = true },
                                // cadastro e manejo têm trabalho em andamento na tela: não tira o usuário de lá
                                onCorrigir = if (tela == Tela.CADASTRO || tela == Tela.MANEJO || tela == Tela.PESAGEM || tela == Tela.CONFERENCIA || tela == Tela.MOVER || tela == Tela.ANOTACOES) null else {
                                    {
                                        errosAnimais.keys.firstOrNull()?.let { id ->
                                            if (tela != Tela.FICHA) origemFicha = tela
                                            fichaId = id
                                            fichaAbrirAplicacao = false
                                            fichaCorrigir = true
                                            tela = Tela.FICHA
                                        }
                                    }
                                }
                            )
                        }
                        if (mostrarBarra) {
                            br.com.alura.gestbov.ui.BarraNavegacao(
                                abas = abas,
                                atual = abaAtual,
                                alertas = alertas.quePedemAtencao(),
                                onEscolher = { aba ->
                                    tela = when (aba) {
                                        br.com.alura.gestbov.ui.AbaNavegacao.INICIO -> Tela.INICIAL
                                        br.com.alura.gestbov.ui.AbaNavegacao.ANIMAIS -> Tela.ANIMAIS
                                        br.com.alura.gestbov.ui.AbaNavegacao.PESAR -> Tela.PESAGEM
                                        br.com.alura.gestbov.ui.AbaNavegacao.MANEJO -> Tela.MANEJO
                                        br.com.alura.gestbov.ui.AbaNavegacao.ALERTAS -> Tela.ALERTAS
                                        br.com.alura.gestbov.ui.AbaNavegacao.HISTORICO -> Tela.HISTORICO
                                        br.com.alura.gestbov.ui.AbaNavegacao.ANOTAR -> Tela.ANOTACOES
                                    }
                                }
                            )
                        }
                        animalMorte?.let { alvo ->
                            br.com.alura.gestbov.ui.RegistrarMorteFluxo(
                                animal = alvo,
                                eventos = eventos,
                                onRegistrar = viewModel::registrarMorte,
                                onDesfazer = viewModel::desfazerMorte,
                                onFechar = { animalMorte = null }
                            )
                        }
                        if (confirmarExcluirErros && qtdComErro > 0) {
                            AlertDialogPadrao(
                                onDismissRequest = { confirmarExcluirErros = false },
                                title = {
                                    Text(if (qtdComErro == 1) "Excluir este animal?" else "Excluir $qtdComErro animais?")
                                },
                                text = {
                                    Text(
                                        "Os dados ${if (qtdComErro == 1) "dele" else "deles"} existem só neste celular " +
                                                "e a base recusou o envio. Ao excluir, eles serão PERDIDOS, junto com " +
                                                "as aplicações que ainda não subiram. Nada é apagado na base."
                                    )
                                },
                                confirmButton = {
                                    TextButton(onClick = {
                                        confirmarExcluirErros = false
                                        viewModel.descartarNaoEnviados()
                                    }) {
                                        Text("Excluir", color = MaterialTheme.colorScheme.error)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = {
                                        confirmarExcluirErros = false
                                    }) { Text("Cancelar") }
                                }
                            )
                        }
                    } // Column
                } // CompositionLocalProvider(LocalTour)
            }
        }
    }
}

@Composable
private fun SplashGestBovScreen() {
    var iniciarAnimacao by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(120)
        iniciarAnimacao = true
    }

    val logoAlpha by animateFloatAsState(
        targetValue = if (iniciarAnimacao) 1f else 0f,
        animationSpec = tween(durationMillis = 850),
        label = "logoAlpha"
    )
    val logoScale by animateFloatAsState(
        targetValue = if (iniciarAnimacao) 1f else 0.82f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 180f
        ),
        label = "logoScale"
    )
    val textoAlpha by animateFloatAsState(
        targetValue = if (iniciarAnimacao) 1f else 0f,
        animationSpec = tween(durationMillis = 700, delayMillis = 350),
        label = "textoAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "Logo GestBov",
                colorFilter = logoFiltro(),
                modifier = Modifier
                    .width(235.dp)
                    .height(205.dp)
                    .graphicsLayer {
                        alpha = logoAlpha
                        scaleX = logoScale
                        scaleY = logoScale
                    },
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(34.dp))

            CircularProgressIndicator(
                modifier = Modifier
                    .size(25.dp)
                    .graphicsLayer { alpha = textoAlpha },
                color = AccentIcon,
                strokeWidth = 2.5.dp
            )
        }
    }
}

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    erroLogin: String? = null,
    carregando: Boolean = false,
    onLoginClick: (email: String, password: String, keepSignedIn: Boolean) -> Unit = { _, _, _ -> },
    onCampoEditado: () -> Unit = {},
    onForgotPasswordClick: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
            .statusBarsPadding()
            .imePadding() // sobe junto com o teclado
    ) {
        // Área da logo: ocupa todo o espaço que sobrar
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "Logo GestBov",
                colorFilter = logoFiltro(),
                modifier = Modifier
                    .padding(top = 90.dp)
                    .width(210.dp)
                    .height(170.dp),
                contentScale = ContentScale.Fit
            )
        }

        // Card colado no rodapé
        CardLogin(
            erroLogin = erroLogin,
            carregando = carregando,
            onLoginClick = onLoginClick,
            onForgotPasswordClick = onForgotPasswordClick,
            onCampoEditado = onCampoEditado
        )
    }
}

@Composable
fun CardLogin(
    modifier: Modifier = Modifier,
    erroLogin: String? = null,
    carregando: Boolean = false,
    onLoginClick: (email: String, password: String, keepSignedIn: Boolean) -> Unit = { _, _, _ -> },
    onForgotPasswordClick: () -> Unit = {},
    onCampoEditado: () -> Unit = {}
) {
    var email by rememberSaveable { mutableStateOf("") }
    // remember (e não rememberSaveable): a senha não deve ir para o estado salvo da Activity
    var password by remember { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    // login vale 30 dias: já vem marcado (desmarcar = sai da conta ao fechar o app)
    var keepSignedIn by rememberSaveable { mutableStateOf(true) }
    // a última edição da senha passou do limite da API e foi recusada
    var senhaLongaDemais by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Surface,
        unfocusedContainerColor = Surface,
        focusedBorderColor = AccentIcon,
        unfocusedBorderColor = Border,
        focusedLabelColor = AccentIcon,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = AccentIcon,
        focusedLeadingIconColor = AccentIcon,
        unfocusedLeadingIconColor = AccentIcon,
        focusedTrailingIconColor = TextSecondary,
        unfocusedTrailingIconColor = TextSecondary,
        focusedPlaceholderColor = TextSecondary,
        unfocusedPlaceholderColor = TextSecondary
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 435.dp),
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        colors = CardDefaults.cardColors(
            containerColor = SurfaceSoft,
            contentColor = TextPrimary
        )
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 28.dp)
                .navigationBarsPadding() // não fica embaixo dos botões do sistema
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Entrar",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary
                )
                Text(
                    text = "Acesse sua conta para gerenciar o rebanho.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            Spacer(Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Email",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; onCampoEditado() },
                    modifier = Modifier
                        .visivelComTeclado()
                        .fillMaxWidth()
                        .heightIn(min = 64.dp),
                    placeholder = { Text("seu@email.com") },
                    leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    colors = fieldColors
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Senha",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        // a API aceita senha de até 72 bytes: o excesso é recusado, com aviso
                        senhaLongaDemais = it.toByteArray(Charsets.UTF_8).size > 72
                        if (!senhaLongaDemais) password = it
                        onCampoEditado()
                    },
                    modifier = Modifier
                        .visivelComTeclado()
                        .fillMaxWidth()
                        .heightIn(min = 64.dp),
                    placeholder = { Text("Digite sua senha") },
                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff
                                else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "Ocultar senha"
                                else "Mostrar senha"
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    isError = erroLogin != null || senhaLongaDemais,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!carregando && email.isNotBlank() && password.isNotBlank())
                                onLoginClick(email.trim(), password, keepSignedIn)
                        }
                    ),
                    colors = fieldColors
                )
                if (senhaLongaDemais) {
                    Text(
                        text = "A senha pode ter no máximo 72 caracteres.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (erroLogin != null) {
                    Text(
                        text = erroLogin,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Área inteira clicável (checkbox + texto)
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .toggleable(
                            value = keepSignedIn,
                            onValueChange = { keepSignedIn = it },
                            role = Role.Checkbox
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = keepSignedIn,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = PrimaryGreen,
                            uncheckedColor = TextSecondary,
                            checkmarkColor = OnBrand
                        )
                    )
                    Text(
                        text = "Manter conectado",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }

                TextButton(
                    onClick = onForgotPasswordClick,
                    colors = ButtonDefaults.textButtonColors(contentColor = AccentText)
                ) {
                    Text(
                        text = "Esqueci a senha?",
                        textDecoration = TextDecoration.Underline
                    )
                }
            }

            Button(
                onClick = { onLoginClick(email.trim(), password, keepSignedIn) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = email.isNotBlank() && password.isNotBlank() && !carregando,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = OnBrand,
                    disabledContainerColor = PrimaryGreen.copy(alpha = 0.4f),
                    disabledContentColor = OnBrand
                )
            ) {
                if (carregando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = OnBrand,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text("Entrar", style = MaterialTheme.typography.titleMedium)
                }
            }

            if (carregando) {
                Text(
                    text = "Conectando ao servidor… na primeira vez do dia pode levar até 1 minuto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun LoginScreenPreview() {
    GestBovTheme {
        LoginScreen()
    }
}

/**
 * Só admin e gerente excluem animais (operador, veterinário e pecuarista não veem o botão).
 * Cargo desconhecido ou ausente mantém o botão: quem decide de verdade é o servidor.
 */
private fun UsuarioDto.podeExcluirAnimais(): Boolean =
    when (cargo?.trim()?.lowercase()) {
        null, "", "admin", "gerente" -> true
        "operador", "veterinario", "pecuarista" -> false
        else -> true
    }

/** Junta nomes de várias fontes: sem vazios, sem repetir (maiúscula/minúscula) e em ordem. */
private fun List<String>.nomesUnicos(): List<String> =
    map { it.trim() }.filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

/** Extra dos atalhos do ícone (res/xml/shortcuts.xml): qual tela abrir. */
private const val EXTRA_TELA = "tela"

/** Cargo dev (ou "desenvolvedor"): vê as ferramentas de dev, como classificar fotos. */
private fun br.com.alura.gestbov.api.UsuarioDto?.ehDev(): Boolean {
    val cargo = this?.cargo?.trim() ?: return false
    return cargo.equals("dev", ignoreCase = true) || cargo.equals(
        "desenvolvedor",
        ignoreCase = true
    )
}
