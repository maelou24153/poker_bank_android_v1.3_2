package fr.poker.banque

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Une personne autour de la table. */
class Player(val id: String, val name: String, var chips: Long) {
    var bet: Long = 0          // mise du tour en cours
    var folded: Boolean = false
    var debt: Long = 0         // total emprunté à la banque
}

/**
 * La "banque" : jetons de chaque joueur, mises du tour, pot, dettes.
 * Les cartes restent physiques : l'appli ne gère que l'argent.
 * Pas d'ordre de passage : tout le monde peut miser, suivre ou se coucher à tout moment.
 */
class Game {
    private val players = LinkedHashMap<String, Player>()
    private val log = ArrayList<String>()
    private val sid = UUID.randomUUID().toString().take(6)
    private var lastRaiser: String = ""

    var startChips: Long = 1000
    var pot: Long = 0
        private set
    var version: Long = 0
        private set

    @Synchronized
    fun join(name: String): Player {
        val clean = name.trim().take(20).ifEmpty { "Joueur" }
        // même prénom = on retrouve le joueur (reconnexion après coupure)
        players.values.firstOrNull { it.name.equals(clean, ignoreCase = true) }?.let { return it }
        val p = Player(UUID.randomUUID().toString().take(8), clean, startChips)
        players[p.id] = p
        addLog("${p.name} rejoint la table (${p.chips} jetons)")
        return p
    }

    /** Miser ou relancer : [amount] jetons de plus dans le pot. */
    @Synchronized
    fun bet(id: String, amount: Long): String? {
        val p = players[id] ?: return "Joueur inconnu"
        if (p.folded) return "Tu es couché pour cette main"
        if (amount <= 0) return "Montant invalide"
        if (amount > p.chips) return "Pas assez de jetons"
        val before = currentBet()
        val total = p.bet + amount
        val allIn = amount == p.chips
        if (total < before && !allIn) {
            return "Il faut au moins ${before - p.bet} pour suivre (ou faire tapis)"
        }
        p.chips -= amount
        p.bet = total
        pot += amount
        val tapis = if (p.chips == 0L) " (TAPIS)" else ""
        when {
            total > before && before == 0L -> { lastRaiser = p.name; addLog("${p.name} mise $total$tapis") }
            total > before -> { lastRaiser = p.name; addLog("${p.name} relance à $total$tapis") }
            else -> addLog("${p.name} suit$tapis")
        }
        return null
    }

    /** Suivre : égaler la plus grosse mise du tour (ou check s'il n'y a rien à payer). */
    @Synchronized
    fun call(id: String): String? {
        val p = players[id] ?: return "Joueur inconnu"
        if (p.folded) return "Tu es couché pour cette main"
        val diff = currentBet() - p.bet
        if (diff <= 0) { addLog("${p.name} check"); return null }
        return bet(id, minOf(diff, p.chips))
    }

    /** Se coucher. Le joueur revient dans la partie quand l'hôte attribue le pot ("Gagnant"). */
    @Synchronized
    fun fold(id: String): String? {
        val p = players[id] ?: return "Joueur inconnu"
        if (p.folded) return null
        p.folded = true
        addLog("${p.name} se couche")
        return null
    }

    /** Nouveau tour d'enchères : les mises du tour repartent à zéro, le pot et les couchés restent. */
    @Synchronized
    fun nextRound() {
        players.values.forEach { it.bet = 0 }
        lastRaiser = ""
        addLog("Nouveau tour de mises")
    }

    /** Le pot est partagé à parts égales entre les gagnants. Fin de la main : plus personne n'est couché. */
    @Synchronized
    fun award(winnerIds: List<String>) {
        val winners = winnerIds.mapNotNull { players[it] }
        if (winners.isEmpty()) return
        payOut(winners)
    }

    /** Correction manuelle de la banque (recave, erreur...). */
    @Synchronized
    fun adjust(id: String, delta: Long) {
        val p = players[id] ?: return
        p.chips = maxOf(0L, p.chips + delta)
        addLog("Banque : ${p.name} ${if (delta >= 0) "+" else ""}$delta")
    }

    /** Prêt de la banque à un joueur sans jetons : il repart avec [amount] jetons et une dette du même montant. */
    @Synchronized
    fun lend(id: String, amount: Long): String? {
        val p = players[id] ?: return "Joueur inconnu"
        if (amount <= 0) return "Montant invalide"
        if (p.chips > 0) return "${p.name} a encore des jetons"
        p.chips += amount
        p.debt += amount
        addLog("${p.name} emprunte $amount à la banque (dette : ${p.debt})")
        return null
    }

    @Synchronized
    fun remove(id: String) {
        players.remove(id)?.let { addLog("${it.name} quitte la table") }
    }

    @Synchronized
    fun reset(chips: Long = startChips) {
        startChips = if (chips > 0) chips else startChips
        players.values.forEach { it.chips = startChips; it.debt = 0 }
        pot = 0
        resetHand()
        addLog("Nouvelle partie, chacun repart avec $startChips")
    }

    // ---------- interne ----------
    private fun currentBet(): Long = players.values.maxOfOrNull { it.bet } ?: 0

    private fun resetHand() {
        players.values.forEach { it.bet = 0; it.folded = false }
        lastRaiser = ""
    }

    private fun payOut(winners: List<Player>) {
        if (pot > 0) {
            val share = pot / winners.size
            val rest = pot - share * winners.size
            winners.forEachIndexed { i, w -> w.chips += share + (if (i == 0) rest else 0L) }
            val names = winners.joinToString(" + ") { it.name }
            addLog(if (winners.size == 1) "$names gagne $pot" else "$names se partagent $pot")
        }
        pot = 0
        resetHand()
    }

    private fun addLog(line: String) {
        log.add(0, line)
        if (log.size > 30) log.removeAt(log.size - 1)
        version++
    }

    @Synchronized
    fun toJson(): JSONObject {
        val arr = JSONArray()
        players.values.forEach {
            arr.put(JSONObject()
                .put("id", it.id).put("name", it.name).put("chips", it.chips)
                .put("bet", it.bet).put("folded", it.folded).put("debt", it.debt))
        }
        return JSONObject()
            .put("sid", sid).put("version", version)
            .put("players", arr).put("pot", pot).put("toCall", currentBet())
            .put("raiser", lastRaiser).put("startChips", startChips)
            .put("log", JSONArray(log))
    }
}
