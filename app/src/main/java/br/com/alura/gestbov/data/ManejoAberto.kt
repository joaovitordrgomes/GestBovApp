package br.com.alura.gestbov.data

import android.content.SharedPreferences
import java.util.UUID

/**
 * O manejo que ainda não terminou, guardado no celular (prefs "gestbov_manejo").
 *
 * Se o app fechava no meio do envio, ou logo depois dele com a tela apagada, a lista inteira
 * voltava como "em andamento" e finalizar de novo lançava o remédio duas vezes. Por isso:
 *  - cada animal aplicado é marcado na hora ([marcarAplicado]) e não volta para a lista;
 *  - a chave da aplicação é sempre a mesma para o mesmo animal, produto e dia ([chaveDe]): se o app
 *    fechar entre a base gravar e a marca, o reenvio é reconhecido e não duplica.
 */
class ManejoAberto(private val prefs: SharedPreferences) {

    /** [aplicacao] = o que muda a aplicação (dia, produto, dose, via, lote do produto). Mudou = outra chave. */
    fun chaveDe(animalId: Long, aplicacao: String): String {
        val guardado = prefs.getString(ENVIO, null)?.split('\n', limit = 2)
        val id = guardado?.takeIf { it.size == 2 && it[1] == aplicacao }?.first()
            ?: UUID.randomUUID().toString().also { prefs.edit().putString(ENVIO, "$it\n$aplicacao").commit() }
        return UUID.nameUUIDFromBytes("$id|$animalId".toByteArray()).toString().replace("-", "").take(16)
    }

    fun marcarAplicado(rfid: String?, brinco: String) {
        val codigos = listOfNotNull(rfid, brinco).map { it.normal() }.filter { it.isNotEmpty() }
        prefs.edit().putStringSet(APLICADOS, aplicados() + codigos).commit()
    }

    private fun aplicados(): Set<String> = prefs.getStringSet(APLICADOS, null).orEmpty().toSet()

    /** Este código lido (RFID ou brinco) já foi aplicado neste manejo? */
    fun jaAplicado(codigo: String): Boolean = codigo.normal() in aplicados()

    /** Acabou (ou saiu da conta): não sobra nada para continuar. */
    fun terminar() {
        prefs.edit().apply { CHAVES.forEach { remove(it) } }.commit()
    }

    private fun String.normal() = trim().uppercase()

    companion object {
        const val APLICADOS = "sessaoAplicados"
        private const val ENVIO = "sessaoEnvio"
        private val CHAVES = listOf(
            "sessaoLeituras", "sessaoLote", "sessaoItemId", "sessaoFiltro", "sessaoDose", "sessaoVia",
            "sessaoLoteProduto", APLICADOS, ENVIO
        )
    }
}
