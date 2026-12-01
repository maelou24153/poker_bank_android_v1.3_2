package fr.poker.banque

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * La table vit ici (et non dans l'Activity) : le serveur et la partie
 * survivent donc à la rotation de l'écran et aux changements d'écran de l'appli.
 */
object Table {
    const val PORT = 8080
    val game = Game()
    private var server: PokerServer? = null

    fun isRunning(): Boolean = server?.isAlive == true

    /** Démarre le serveur s'il ne tourne pas. Retourne un message d'erreur ou null. */
    @Synchronized
    fun start(context: Context): String? {
        if (isRunning()) return null
        val s = PokerServer(context.applicationContext, game, PORT)
        return try {
            s.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
            server = s
            null
        } catch (e: Exception) {
            e.message ?: "erreur"
        }
    }

    @Synchronized
    fun stop() {
        server?.stop()
        server = null
    }

    /** Toutes les adresses IPv4 locales : Wi-Fi, point d'accès (192.168.43.1...), Ethernet. */
    fun localAddresses(): List<String> = try {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .mapNotNull { it.hostAddress }
            .filter { it.isNotEmpty() }
    } catch (e: Exception) {
        emptyList()
    }
}
