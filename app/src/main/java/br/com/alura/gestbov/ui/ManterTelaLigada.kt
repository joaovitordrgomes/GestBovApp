package br.com.alura.gestbov.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import br.com.alura.gestbov.ui.theme.Aparencia

/**
 * Enquanto esta tela está aberta, a tela do celular não apaga sozinha (no curral o peão não
 * toca no aparelho por minutos). Ao sair da tela, o comportamento normal volta.
 */
@Composable
fun ManterTelaLigada() {
    val view = LocalView.current
    val ligada = Aparencia.telaLigada // dá para desligar em Configurações
    DisposableEffect(view, ligada) {
        view.keepScreenOn = ligada
        onDispose { view.keepScreenOn = false }
    }
}
