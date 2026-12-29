package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Aparencia
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary

/** Atalhos da tela inicial que o usuário pode tirar. O nome é o que fica guardado: não renomear. */
enum class AtalhoInicio(val rotulo: String) {
    PESAR("Pesar"),
    MANEJO("Vacinar ou tratar"),
    CADASTRAR("Cadastrar"),
    MOVER("Mover"),
    CONFERIR("Conferir curral"),
    ANOTAR("Anotar"),
    VINCULAR("Vincular chip"),
    FOTOGRAFAR("Fotografar"),
    HISTORICO("Histórico"),
    PAINEL("Painel e lucro");

    /** O cargo tem esta função? (quem não tem não vê nem o atalho nem a opção) */
    fun permitido(perfil: PerfilTelas): Boolean = when (this) {
        PESAR, FOTOGRAFAR -> perfil.pesagem
        MANEJO -> perfil.manejo
        CADASTRAR, VINCULAR -> perfil.cadastrar
        MOVER -> perfil.mover
        CONFERIR -> perfil.conferencia
        ANOTAR -> perfil.anotacoes
        HISTORICO -> perfil.historico
        PAINEL -> perfil.painel
    }

    val escolhido: Boolean get() = name !in Aparencia.atalhosEscondidos
}

/**
 * "Personalizar o app", nas Configurações: um grupo por assunto, um aberto por vez para a janela
 * não virar uma lista sem fim. Tudo vale na hora e fica guardado neste celular.
 */
@Composable
internal fun PersonalizacaoOpcoes(perfil: PerfilTelas) {
    var aberto by remember { mutableStateOf<String?>(null) }

    @Composable
    fun grupo(titulo: String, resumo: String, conteudo: @Composable () -> Unit) {
        LinhaExpandir(
            titulo = titulo,
            resumo = resumo,
            aberto = aberto == titulo,
            onMudar = { aberto = if (it) titulo else null }
        )
        if (aberto == titulo) {
            Column(Modifier.padding(start = 12.dp, bottom = 8.dp)) { conteudo() }
        }
        HorizontalDivider(color = Border)
    }

    Column {
        Text("Personalizar o app", style = MaterialTheme.typography.titleMedium, color = AccentText)
        Text(
            "Escolha como cada parte funciona neste celular.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        grupo("Tela inicial", "Alertas e quais atalhos aparecem") {
            if (perfil.alertas) LinhaSwitch(
                titulo = "Alertas importantes",
                descricao = "Cadastro recusado, envio com falha e pesagem pela metade aparecem no início.",
                marcado = Aparencia.avisosNoInicio,
                onMudar = Aparencia::definirAvisosNoInicio
            )
            AtalhoInicio.entries.filter { it.permitido(perfil) }.forEach { a ->
                LinhaSwitch(
                    titulo = a.rotulo,
                    descricao = when (a) {
                        AtalhoInicio.PESAR, AtalhoInicio.MANEJO -> "Sem o atalho, continua na barra de baixo."
                        AtalhoInicio.CADASTRAR -> "Sem o atalho, continua na lista de animais."
                        else -> "Sem o atalho, some da tela inicial até você ligar de novo aqui."
                    },
                    marcado = a.escolhido,
                    onMudar = { Aparencia.mostrarAtalho(a.name, it) }
                )
            }
        }

        if (perfil.cadastrar) grupo("Cadastro", "Tela curta, conferência e bastão") {
            LinhaSwitch(
                titulo = "Cadastro curto",
                descricao = "Do segundo animal em diante, mostra só brinco, RFID, peso e idade.",
                marcado = Aparencia.cadastroCurto,
                onMudar = Aparencia::definirCadastroCurto
            )
            LinhaSwitch(
                titulo = "Conferir antes de salvar",
                descricao = "Mostra os dados do animal e pede para confirmar. Desligado, o botão salva direto.",
                marcado = Aparencia.conferirAntesDeSalvar,
                onMudar = Aparencia::definirConferirAntesDeSalvar
            )
            LinhaSwitch(
                titulo = "Repetir a idade",
                descricao = "O próximo animal começa com a idade do anterior. Desligado, volta para " +
                        "${br.com.alura.gestbov.data.IDADE_PADRAO_MESES} meses.",
                marcado = Aparencia.manterIdade,
                onMudar = Aparencia::definirManterIdade
            )
            LinhaSwitch(
                titulo = "Salvar ao ler o bastão",
                descricao = "Com o brinco digitado, ler o chip salva o animal e abre o próximo.",
                marcado = Aparencia.salvarAoLerBastao,
                onMudar = Aparencia::definirSalvarAoLerBastao
            )
            if (Aparencia.salvarAoLerBastao) LinhaSwitch(
                titulo = "Esperar o peso da balança",
                descricao = "Com a balança ligada, só salva sozinho depois que o peso entrar. " +
                        "Desligado, salva na hora, mesmo sem peso.",
                marcado = Aparencia.esperarPesoBalanca,
                onMudar = Aparencia::definirEsperarPesoBalanca
            )
        }

        grupo("Manejo", "Último produto e tempo para desfazer") {
            LinhaSwitch(
                titulo = "Abrir com o último produto",
                descricao = "Já abre pronto para ler, com o produto e a dose da última vez. " +
                        "Desligado, abre na escolha do produto.",
                marcado = Aparencia.manejoResumido,
                onMudar = Aparencia::definirManejoResumido
            )
            Text(
                "Tempo para desfazer",
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Text(
                "Quanto tempo você tem para desfazer uma aplicação antes de gravar. Com luva, mais tempo ajuda.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Aparencia.OPCOES_SEGUNDOS_DESFAZER.forEach { s ->
                OpcaoTexto("$s segundos", selecionado = s == Aparencia.segundosDesfazer) {
                    Aparencia.definirSegundosDesfazer(s)
                }
            }
        }

        grupo("Anotações", "Envio para a base") {
            LinhaSwitch(
                titulo = "Enviar sozinho",
                descricao = "Com internet, a anotação sobe assim que você salva. Desligado, espera você tocar " +
                        "em Enviar ou a próxima sincronização.",
                marcado = Aparencia.enviarAnotacoesSozinho,
                onMudar = Aparencia::definirEnviarAnotacoesSozinho
            )
        }

        grupo("Som, voz e tela", "Bipe, vibração, microfone e tela acesa") {
            LinhaSwitch(
                titulo = "Bipe",
                descricao = "Som ao ler o bastão e ao pegar o peso.",
                marcado = Aparencia.somLeitura,
                onMudar = Aparencia::definirSomLeitura
            )
            LinhaSwitch(
                titulo = "Vibração",
                descricao = "Vibra ao ler o bastão, ao pegar o peso e ao salvar um animal.",
                marcado = Aparencia.vibrarLeitura,
                onMudar = Aparencia::definirVibrarLeitura
            )
            LinhaSwitch(
                titulo = "Botão do microfone",
                descricao = "O botão \"Falar\", dos comandos por voz.",
                marcado = Aparencia.botaoVoz,
                onMudar = Aparencia::definirBotaoVoz
            )
            LinhaSwitch(
                titulo = "Manter a tela acesa",
                descricao = "Na pesagem e no manejo, a tela não apaga sozinha. Desligado, economiza bateria.",
                marcado = Aparencia.telaLigada,
                onMudar = Aparencia::definirTelaLigada
            )
        }

        TextButton(
            onClick = Aparencia::restaurarPersonalizacao,
            modifier = Modifier.heightIn(min = 48.dp)
        ) { Text("Voltar a personalização ao padrão", color = AccentText) }
    }
}

/** Título que abre e fecha um grupo de opções. */
@Composable
internal fun LinhaExpandir(titulo: String, resumo: String, aberto: Boolean, onMudar: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = aberto, onValueChange = onMudar, role = Role.Button)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(resumo, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Icon(
            imageVector = if (aberto) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = if (aberto) "Fechar $titulo" else "Abrir $titulo",
            tint = AccentText
        )
    }
}
