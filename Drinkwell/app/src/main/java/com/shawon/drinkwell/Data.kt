package com.shawon.drinkwell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDateTime

data class Tx(val recharge: Boolean, val amount: Double, val prev: Double, val cur: Double,
              val time: LocalDateTime, val ref: String, val liters: Int = 0)

/** Plug the real, authorized Drinkwell backend in here (HTTPS + token in Keystore). */
interface DrinkwellApi {
    suspend fun balance(): Double
    suspend fun history(): List<Tx>
}

/** DEMO DATA ONLY. Replace with a real implementation once official API access exists. */
object DemoApi : DrinkwellApi {
    val txs: List<Tx> by lazy {
        var b = 150.0; var seed = 7L
        val out = mutableListOf<Tx>()
        val now = LocalDateTime.now()
        for (d in 44 downTo 0) for (k in 0..1) {
            seed = (seed * 9301 + 49297) % 233280
            val x = seed / 233280.0
            val t = now.minusDays(d.toLong()).minusMinutes(k * 90L + 60)
            if (d % 9 == 0 && k == 0) {
                val a = listOf(200.0, 300.0, 500.0)[(x * 3).toInt()]
                out.add(Tx(true, a, b, b + a, t, "DW-RC-${1000 + out.size}")); b += a
            } else if (x > 0.35 && b > 20) {
                val l = 10 + (x * 20).toInt()
                val c = Math.round(l * 0.6 * 100) / 100.0
                val nb = Math.round((b - c) * 100) / 100.0
                out.add(Tx(false, -c, b, nb, t, "DW-WC-${1000 + out.size}", l)); b = nb
            }
        }
        out.reversed()
    }
    override suspend fun balance() = txs.first().cur
    override suspend fun history() = txs
}

/** NFC state shown on the Scan screen. */
class NfcState {
    var available by mutableStateOf(true)
    var enabled by mutableStateOf(true)
    var status by mutableStateOf("ready") // ready | scan | ok | fail
    var uid by mutableStateOf("")
    var tech by mutableStateOf("")
}

/** Reads only publicly available tag identifiers. No access-control bypass. */
object CardReader {
    fun mask(id: ByteArray): String =
        id.mapIndexed { i, b -> if (i == 0 || i >= id.size - 1) "%02X".format(b) else "••" }.joinToString(":")
}
