package br.com.alura.gestbov.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.TimeZone

/** Quantos atalhos grandes o peão vê; o resto fica em "Mais". */
const val ATALHOS_PRINCIPAIS = 4

/** Só o uso recente conta: quem mudou de serviço vê a tela mudar junto. */
private const val DIAS_DE_USO = 30L

/** Enquanto o app não conhece o peão, estes vêm na frente (e ganham no empate). */
private val PADRAO_DO_PEAO = listOf(
    AtalhoInicio.PESAR, AtalhoInicio.MANEJO, AtalhoInicio.CADASTRAR, AtalhoInicio.MOVER
)

/** Dia do calendário do celular, contado desde 1970. */
fun diaLocal(millis: Long, fuso: TimeZone = TimeZone.getDefault()): Long =
    Math.floorDiv(millis + fuso.getOffset(millis), 86_400_000L)

/**
 * Os atalhos em destaque: os usados em mais dias diferentes. [uso] tem uma linha "dia:ATALHO" por
 * dia em que ele foi aberto.
 *
 * O uso de hoje só vale amanhã, para o botão não trocar de lugar no meio do serviço. A ordem na
 * tela é sempre a de [candidatos], e não a do ranking, pelo mesmo motivo.
 *
 * Sobrando um só para o "Mais", mostra todos: esconder um botão atrás de outro não ajuda.
 */
fun atalhosPrincipais(candidatos: List<AtalhoInicio>, uso: Set<String>, hoje: Long): List<AtalhoInicio> {
    if (candidatos.size <= ATALHOS_PRINCIPAIS + 1) return candidatos
    fun pontos(a: AtalhoInicio): Int {
        val dias = uso.count { linha ->
            val dia = linha.substringBefore(':').toLongOrNull()
            dia != null && dia < hoje && dia >= hoje - DIAS_DE_USO && linha.substringAfter(':') == a.name
        }
        return dias + if (a in PADRAO_DO_PEAO) 1 else 0
    }
    val escolhidos = candidatos
        .sortedWith(compareByDescending<AtalhoInicio> { pontos(it) }.thenBy { if (it in PADRAO_DO_PEAO) 0 else 1 })
        .take(ATALHOS_PRINCIPAIS)
        .toSet()
    return candidatos.filter { it in escolhidos }
}

/** Junta a abertura de hoje e joga fora o que já não conta. */
fun registrarUso(uso: Set<String>, atalho: AtalhoInicio, hoje: Long): Set<String> =
    uso.filterTo(mutableSetOf()) { (it.substringBefore(':').toLongOrNull() ?: 0L) >= hoje - DIAS_DE_USO }
        .apply { add("$hoje:${atalho.name}") }

/** O que o peão abre, guardado neste celular (sobrevive a fechar o app). */
object UsoAtalhos {
    private var prefs: SharedPreferences? = null

    var uso by mutableStateOf(emptySet<String>())
        private set

    /** Chamar no onCreate da Activity, antes do setContent. */
    fun iniciar(contexto: Context) {
        if (prefs != null) return
        val p = contexto.applicationContext.getSharedPreferences("gestbov_uso_atalhos", Context.MODE_PRIVATE)
        prefs = p
        // cópia: o conjunto que o Android devolve não pode ser guardado nem alterado
        uso = p.getStringSet("uso", null)?.toSet() ?: emptySet()
    }

    fun abriu(atalho: AtalhoInicio) {
        val novo = registrarUso(uso, atalho, diaLocal(System.currentTimeMillis()))
        if (novo == uso) return
        uso = novo
        prefs?.edit()?.putStringSet("uso", novo)?.apply()
    }
}
