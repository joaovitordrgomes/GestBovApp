package br.com.alura.gestbov.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class ManejoAbertoTest {
    private val guardado = HashMap<String, Any?>()

    /** SharedPreferences em memória: outro [ManejoAberto] com ela é o app aberto de novo. */
    private val prefs: SharedPreferences by lazy {
        lateinit var editor: Any
        fun <T> falso(c: Class<T>, f: (String, List<Any?>) -> Any?): T = c.cast(
            Proxy.newProxyInstance(c.classLoader, arrayOf(c)) { _, m, a -> f(m.name, a?.toList().orEmpty()) }
        )!!
        editor = falso(SharedPreferences.Editor::class.java) { nome, a ->
            when {
                nome.startsWith("put") -> { guardado[a[0] as String] = a[1]; editor }
                nome == "remove" -> { guardado.remove(a[0]); editor }
                nome == "commit" -> true
                else -> null
            }
        }
        falso(SharedPreferences::class.java) { nome, a ->
            if (nome == "edit") editor else guardado[a[0]] ?: a[1]
        }
    }

    private fun app() = ManejoAberto(prefs)

    @Test
    fun appFechouNoMeio_soVoltamOsQueFaltam() {
        app().marcarAplicado("982000476402432", "24")
        app().marcarAplicado(null, " a7 ")
        val lidos = listOf("982000476402432", "24", "A7", "982000476402419", "30")
        assertEquals(listOf("982000476402419", "30"), lidos.filterNot { app().jaAplicado(it) })
    }

    @Test
    fun mesmaAplicacaoMesmaChave() {
        val chave = app().chaveDe(1, "2026-12-30|vacina|2.0")
        assertEquals(chave, app().chaveDe(1, "2026-12-30|vacina|2.0")) // app aberto de novo
        assertNotEquals(chave, app().chaveDe(2, "2026-12-30|vacina|2.0")) // outro boi
        assertNotEquals(chave, app().chaveDe(1, "2026-12-31|vacina|2.0")) // dose do dia seguinte
        assertEquals(16, chave.length)
    }

    @Test
    fun terminou_oProximoManejoComecaDoZero() {
        val chave = app().chaveDe(1, "x")
        app().marcarAplicado("982000476402432", "24")
        guardado["dose"] = "2"
        app().terminar()
        assertFalse(app().jaAplicado("24"))
        assertNotEquals(chave, app().chaveDe(1, "x")) // aplicar de novo de propósito vale
        assertTrue("dose" in guardado) // o padrão da última aplicação continua
    }
}
