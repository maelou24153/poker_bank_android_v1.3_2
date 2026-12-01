package fr.poker.banque

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serveur HTTP embarqué dans le téléphone hôte.
 * Page des joueurs (assets/player.html) : racine du site, avec l'API sous /api/.
 * Page de l'hôte (assets/host.html) : adresse /host, avec l'API sous /admin/.
 * Les routes /host et /admin/ ne répondent QU'À ce téléphone (127.0.0.1) :
 * un joueur ne peut donc pas tricher avec la banque.
 */
class PokerServer(private val context: Context, private val game: Game, port: Int) :
    NanoHTTPD(port) {

    override fun serve(session: IHTTPSession): Response {
        val p = session.parms
        val uri = session.uri
        return try {
            when (uri) {
                "/", "/index.html" -> html(readAsset("player.html"))
                "/host" -> if (isHost(session)) html(readAsset("host.html")) else forbidden()
                "/api/state" -> json(game.toJson())
                "/api/join" -> {
                    val pl = game.join(p["name"] ?: "")
                    json(JSONObject().put("id", pl.id).put("name", pl.name))
                }
                "/api/bet" -> result(game.bet(p["id"] ?: "", (p["amount"] ?: "0").toLongOrNull() ?: 0))
                "/api/call" -> result(game.call(p["id"] ?: ""))
                "/api/fold" -> result(game.fold(p["id"] ?: ""))
                else ->
                    if (uri.startsWith("/admin/")) {
                        if (isHost(session)) admin(uri.removePrefix("/admin/"), p) else forbidden()
                    } else {
                        newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "404")
                    }
            }
        } catch (e: Exception) {
            newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, e.message ?: "erreur")
        }
    }

    private fun admin(cmd: String, p: Map<String, String>): Response {
        val id = p["id"] ?: ""
        val n = p["amount"]?.toLongOrNull() ?: 0L
        return when (cmd) {
            "info" -> json(
                JSONObject()
                    .put("addresses", JSONArray(Table.localAddresses()))
                    .put("port", listeningPort)
                    .put("startChips", game.startChips)
            )
            "award" -> {
                game.award((p["ids"] ?: "").split(",").filter { it.isNotBlank() })
                result(null)
            }
            "adjust" -> {
                game.adjust(id, p["delta"]?.toLongOrNull() ?: 0L)
                result(null)
            }
            "lend" -> result(game.lend(id, n))
            "remove" -> {
                game.remove(id)
                result(null)
            }
            "nextround" -> {
                game.nextRound()
                result(null)
            }
            "reset" -> {
                game.reset(p["chips"]?.toLongOrNull() ?: game.startChips)
                result(null)
            }
            else -> newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "404")
        }
    }

    private fun isHost(s: IHTTPSession): Boolean {
        val ip = s.remoteIpAddress ?: return false
        return ip.startsWith("127.") || ip == "0:0:0:0:0:0:0:1" || ip == "::1"
    }

    private fun forbidden() =
        newFixedLengthResponse(Response.Status.FORBIDDEN, MIME_PLAINTEXT, "Réservé au téléphone hôte")

    private fun readAsset(name: String) =
        context.assets.open(name).bufferedReader().use { it.readText() }

    private fun html(s: String) =
        newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", s)
            .also { it.addHeader("Cache-Control", "no-store") }

    private fun json(o: JSONObject) =
        newFixedLengthResponse(Response.Status.OK, "application/json; charset=utf-8", o.toString())
            .also { it.addHeader("Cache-Control", "no-store") }

    private fun result(error: String?) =
        json(JSONObject().put("ok", error == null).put("error", error ?: ""))
}
